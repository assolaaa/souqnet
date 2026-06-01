package com.market.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.market.sync.RemoteRepository.SyncResult;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.market.config.AppConfig;
import com.market.db.*;
import com.market.model.*;
import com.market.util.SharedData;
import javafx.application.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * SyncService — محرك المزامنة
 *
 * Architecture المُصحَّحة:
 *   Supabase = المصدر الحقيقي الرئيسي
 *   SQLite   = Cache مؤقت للـ Offline فقط
 *
 * المنطق الجديد:
 *  1. عند تشغيل التطبيق: يجلب من Supabase أولاً (إذا كان الإنترنت متاحاً)
 *     ثم يُحدِّث SQLite كـ Cache
 *  2. إذا لم يكن هناك إنترنت: يحمل من SQLite كـ Fallback
 *  3. عند الكتابة: يحفظ مباشرة في Supabase أولاً (إذا أونلاين)
 *     ثم يحفظ محلياً كـ Cache (sync_status=synced أو pending)
 *  4. دورياً: PUSH البيانات المعلقة، ثم PULL التحديثات
 *  5. Real-time polling: كل 30 ثانية يجلب الأسواق للتأكد من التحديثات
 */
public final class SyncService {

    private static final Logger log = LoggerFactory.getLogger(SyncService.class);

    private static final SyncService INSTANCE = new SyncService();
    public static SyncService getInstance() { return INSTANCE; }

    // Local repos
    private final LocalMarketRepository   localMarkets   = new LocalMarketRepository();
    private final LocalUserRepository     localUsers     = new LocalUserRepository();
    private final LocalProductRepository  localProducts  = new LocalProductRepository();
    private final LocalOrderRepository    localOrders    = new LocalOrderRepository();
    private final LocalInvoiceRepository  localInvoices  = new LocalInvoiceRepository();
    private final LocalShipmentRepository localShipments = new LocalShipmentRepository();

    private ScheduledExecutorService scheduler;
    private volatile boolean syncing = false;

    // Listeners لتحديث الـ UI بحالة المزامنة
    private final List<SyncStatusListener> listeners = new CopyOnWriteArrayList<>();

    // Listeners لتحديث الأسواق فوراً عند تغيرها
    private final List<Consumer<List<Market>>> marketsChangeListeners = new CopyOnWriteArrayList<>();

    // ✅ FIX: Listeners لتحديث المنتجات فوراً عند وصول بيانات من Supabase
    private final List<Runnable> productsChangeListeners = new CopyOnWriteArrayList<>();

    public interface SyncStatusListener {
        void onSyncStarted();
        void onSyncCompleted(int pushed, int pulled);
        void onSyncFailed(String reason);
    }

    private SyncService() {}

    // ══════════════════════════════════════════════════════════
    //  تهيئة وتشغيل
    // ══════════════════════════════════════════════════════════

    /**
     * يُستدعى عند بدء التطبيق:
     * 1. يحاول جلب البيانات من Supabase أولاً (Supabase-First)
     * 2. إذا فشل أو لا يوجد إنترنت: يحمل من SQLite
     * 3. يبدأ المزامنة الدورية
     */
    public void init() {
        // أولاً: حمّل من SQLite كـ Fallback فوري (لضمان وجود بيانات عند بدء التطبيق)
        loadLocalDataIntoMemory();

        // ثانياً: ابدأ جلب البيانات من Supabase في الخلفية فوراً
        CompletableFuture.runAsync(() -> {
            boolean online = checkOnlineSafe();
            if (online) {
                log.info("Online at startup — fetching fresh data from Supabase...");
                runSync();
            } else {
                log.info("Offline at startup — using local SQLite cache.");
            }
        });

        startPeriodicSync();

        // استمع لتغير حالة الإنترنت — عند العودة أونلاين، ابدأ المزامنة فوراً
        InternetChecker.getInstance().addListener(online -> {
            if (online) {
                log.info("Internet restored — triggering immediate sync...");
                triggerSync();
            }
        });
        InternetChecker.getInstance().start();
    }

    /** تحميل البيانات من SQLite إلى الذاكرة (Fallback فقط) */
    public void loadLocalDataIntoMemory() {
        log.info("Loading local SQLite cache into memory (fallback)...");

        Market.DB.clear();
        Market.DB.addAll(localMarkets.loadAll());

        UserAccount.DB.clear();
        UserAccount.DB.addAll(localUsers.loadAll());

        SharedData.products.clear();
        SharedData.products.addAll(localProducts.loadAll());

        SharedData.orders.clear();
        SharedData.orders.addAll(localOrders.loadAll());

        SharedData.invoices.clear();
        SharedData.invoices.addAll(localInvoices.loadAll());

        SharedData.shipments.clear();
        SharedData.shipments.addAll(localShipments.loadAll());

        // تحميل الإعدادات
        String sp = localMarkets.getSetting("special_price");
        if (sp != null) try { SharedData.globalSpecialPrice = Double.parseDouble(sp); } catch (Exception ignored) {}
        String lst = localMarkets.getSetting("low_stock_threshold");
        if (lst != null) try { SharedData.lowStockThreshold = Integer.parseInt(lst); } catch (Exception ignored) {}

        log.info("SQLite cache loaded: {} markets, {} users, {} products, {} orders",
            Market.DB.size(), UserAccount.DB.size(), SharedData.products.size(), SharedData.orders.size());
    }

    // ══════════════════════════════════════════════════════════
    //  المزامنة الدورية
    // ══════════════════════════════════════════════════════════

    private void startPeriodicSync() {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sync-service");
            t.setDaemon(true);
            return t;
        });

        // مزامنة كاملة دورية
        scheduler.scheduleWithFixedDelay(
            this::triggerSync,
            AppConfig.SYNC_INTERVAL_SECONDS,
            AppConfig.SYNC_INTERVAL_SECONDS,
            TimeUnit.SECONDS
        );

        // Real-time polling للأسواق كل 30 ثانية
        scheduler.scheduleWithFixedDelay(
            this::pollMarketsRealtime,
            30, 30, TimeUnit.SECONDS
        );

        // ✅ إصلاح: Real-time polling للمنتجات كل 8 ثوانٍ (كان 30 — بطيء جداً)
        scheduler.scheduleWithFixedDelay(
            this::pollProductsRealtime,
            8, 8, TimeUnit.SECONDS
        );

        // ✅ إصلاح: Real-time polling للمستخدمين كل 20 ثانية (كان 45 — بطيء)
        scheduler.scheduleWithFixedDelay(
            this::pollUsersRealtime,
            20, 20, TimeUnit.SECONDS
        );

        // ✅ جديد: Real-time polling للطلبات كل 15 ثانية (يحل مشكلة اختلاف عدد الطلبات)
        scheduler.scheduleWithFixedDelay(
            this::pollOrdersRealtime,
            15, 15, TimeUnit.SECONDS
        );

        // ✅ جديد: Real-time polling للفواتير كل 20 ثانية
        scheduler.scheduleWithFixedDelay(
            this::pollInvoicesRealtime,
            20, 20, TimeUnit.SECONDS
        );

        // ✅ جديد: Real-time polling للشحنات كل 20 ثانية
        scheduler.scheduleWithFixedDelay(
            this::pollShipmentsRealtime,
            20, 20, TimeUnit.SECONDS
        );

        // ✅ Heartbeat: تحديث last_login كل 3 دقائق لإبقاء المستخدم "نشطاً"
        scheduler.scheduleWithFixedDelay(
            this::heartbeat,
            30, 180, TimeUnit.SECONDS
        );

        log.info("SyncService started: full sync every {}s, products polling every 8s",
            AppConfig.SYNC_INTERVAL_SECONDS);
    }

    /**
     * Polling خفيف للأسواق فقط — يعمل كل 30 ثانية
     * هدفه: اكتشاف الأسواق الجديدة/المعدلة/المحذوفة فوراً لجميع المستخدمين
     */
    private void pollMarketsRealtime() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                SyncResult sr = RemoteRepository.get("markets?select=*")
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                JsonNode rows = sr.data();
                if (!rows.isArray() || !sr.isSuccess()) return;

                List<Market> fetched = new ArrayList<>();
                Set<String> remoteIds = new HashSet<>();
                for (JsonNode row : rows) {
                    Market m = parseMarket(row);
                    localMarkets.upsertFromRemote(m);
                    remoteIds.add(m.id);
                    fetched.add(m);
                }

                // حذف الأسواق المحلية غير الموجودة في السيرفر
                if (!remoteIds.isEmpty()) {
                    for (String lid : localMarkets.getAllIds())
                        if (!remoteIds.contains(lid)) localMarkets.deleteById(lid);
                }

                // تحديث Market.DB إذا تغير شيء
                boolean changed = hasMarketsChanged(fetched);
                if (changed) {
                    log.info("pollMarketsRealtime: {} markets updated", fetched.size());
                    Platform.runLater(() -> {
                        Market.DB.clear();
                        Market.DB.addAll(fetched);
                        notifyMarketsChanged(fetched);
                    });
                }
            } catch (Exception e) {
                log.debug("pollMarketsRealtime failed (non-critical): {}", e.getMessage());
            }
        });
    }

    /** يتحقق إذا تغير عدد أو محتوى الأسواق */
    private boolean hasMarketsChanged(List<Market> newMarkets) {
        if (newMarkets.size() != Market.DB.size()) return true;
        Set<String> currentIds = new HashSet<>();
        for (Market m : Market.DB) currentIds.add(m.id + "|" + m.name + "|" + m.wilaya);
        for (Market m : newMarkets) {
            if (!currentIds.contains(m.id + "|" + m.name + "|" + m.wilaya)) return true;
        }
        return false;
    }

    public void stop() {
        if (scheduler != null) scheduler.shutdownNow();
        InternetChecker.getInstance().stop();
    }

    // ✅ جديد: مزامنة فورية للمنتجات فقط — يُستدعى مباشرة بعد إضافة منتج جديد
    public void triggerProductsSync() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                // أولاً: ارفع المنتجات المعلقة
                pushProducts();
                // ثانياً: اجلب التحديثات فوراً
                pollProductsRealtime();
                log.info("triggerProductsSync: immediate push+pull completed");
            } catch (Exception e) {
                log.debug("triggerProductsSync failed: {}", e.getMessage());
            }
        });
    }

    /**
     * مزامنة فورية للفواتير: push ثم pull
     * ✅ إصلاح: يُستدعى مباشرة بعد إنشاء فاتورة جديدة لضمان وصولها إلى Supabase
     * قبل أن تشتغل دورة pollInvoicesRealtime وتحذفها محلياً
     */
    public void triggerInvoicesSync() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                pushInvoices();
                pollInvoicesRealtime();
                log.info("triggerInvoicesSync: immediate push+pull completed");
            } catch (Exception e) {
                log.debug("triggerInvoicesSync failed: {}", e.getMessage());
            }
        });
    }

    /**
     * مزامنة فورية للطلبات: push ثم pull
     * ✅ إصلاح: يُستدعى مباشرة بعد قبول/رفع طلب لضمان وصول التغيير إلى Supabase
     * قبل أن تشتغل دورة pullOrders وتُعيد الحالة القديمة
     */
    public void triggerOrdersSync() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                pushOrders();
                pullOrders();
                log.info("triggerOrdersSync: immediate push+pull completed");
            } catch (Exception e) {
                log.debug("triggerOrdersSync failed: {}", e.getMessage());
            }
        });
    }

    /**
     * مزامنة فورية للشحنات: push ثم pull
     * ✅ إصلاح: يُستدعى بعد تعديل السعر الخاص لضمان الحفظ الفوري
     */
    public void triggerShipmentsSync() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                pushShipments();
                pullShipments();
                log.info("triggerShipmentsSync: immediate push+pull completed");
            } catch (Exception e) {
                log.debug("triggerShipmentsSync failed: {}", e.getMessage());
            }
        });
    }

    /** تشغيل مزامنة كاملة الآن */
    public CompletableFuture<Void> triggerSync() {
        if (syncing) {
            log.debug("Sync already in progress, skipping.");
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(() -> {
            boolean online = InternetChecker.getInstance().isOnline();
            if (!online) {
                online = checkOnlineSafe();
            }
            if (!online) {
                log.debug("Sync skipped — offline.");
                return;
            }
            runSync();
        });
    }

    // ══════════════════════════════════════════════════════════
    //  PUSH — رفع البيانات المحلية المعلقة إلى Supabase
    // ══════════════════════════════════════════════════════════

    private void runSync() {
        syncing = true;
        notifyStarted();
        int pushed = 0, pulled = 0;
        try {
            pushed += pushMarkets();
            pushed += pushUsers();
            pushed += pushProducts();
            pushed += pushOrders();
            pushed += pushInvoices();
            pushed += pushShipments();

            pulled += pullAndMergeAll();

            notifyCompleted(pushed, pulled);
            log.info("Full sync completed: pushed={}, pulled={}", pushed, pulled);
        } catch (Exception e) {
            log.error("Sync failed", e);
            notifyFailed(e.getMessage());
        } finally {
            syncing = false;
        }
    }

    private int pushMarkets() {
        int count = 0;
        for (Market m : localMarkets.getPendingSync()) {
            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("id", m.id);
                body.put("name", m.name);
                body.put("wilaya", m.wilaya);
                body.put("city", m.city);
                body.put("manager_id", m.managerId);
                SyncResult res = RemoteRepository.upsert("markets", body).get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (res.isSuccess()) {
                    localMarkets.markSynced(m.id); count++;
                } else {
                    log.error("Push market {} failed — HTTP {}: {}", m.id, res.status(), res.data());
                    localMarkets.markFailed(m.id);
                }
            } catch (Exception e) {
                log.error("Push market {} failed: {}", m.id, e.getMessage());
                localMarkets.markFailed(m.id);
            }
        }
        return count;
    }

    private int pushUsers() {
        int count = 0;
        for (UserAccount u : localUsers.getPendingSync()) {
            try {
                ObjectNode body = buildUserBody(u);
                SyncResult res = RemoteRepository.upsert("users", body, "username").get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (res.isSuccess()) { localUsers.markSynced(u.username); count++; }
                else localUsers.markFailed(u.username);
            } catch (Exception e) {
                log.error("Push user {} failed: {}", u.username, e.getMessage());
                localUsers.markFailed(u.username);
            }
        }
        return count;
    }

    private ObjectNode buildUserBody(UserAccount u) {
        ObjectNode body = RemoteRepository.obj();
        body.put("username", u.username);
        body.put("password", u.password);
        body.put("full_name", u.fullName);
        body.put("role", u.role);
        body.put("market_id", u.marketId);
        body.put("phone", u.phone);
        body.put("email", u.email);
        body.put("join_status", u.joinStatus);
        body.put("join_market_id", u.joinMarketId);
        body.put("is_disabled", u.isDisabled);
        if (u.lastLogin != null) body.put("last_login", u.lastLogin.toString());
        return body;
    }

    private int pushProducts() {
        int count = 0;
        for (Product p : localProducts.getPendingSync()) {
            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("id", p.id);
                body.put("name", p.name);
                body.put("type", p.type);
                body.put("wholesaler_id", p.wholesalerId);
                body.put("wholesaler_name", p.wholesalerName);
                body.put("price", p.price);
                body.put("profit_margin", p.profitMargin);
                body.put("quantity", p.quantity);
                body.put("reserved_quantity", p.reservedQuantity);
                body.put("kg_per_box", p.kgPerBox);
                body.put("box_type", p.boxType);
                body.put("shipment_id", p.shipmentId);
                body.put("market_id", p.marketId);
                body.put("deleted", p.deleted);
                SyncResult res = RemoteRepository.upsert("products", body).get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (res.isSuccess()) { localProducts.markSynced(p.id); count++; }
                else localProducts.markFailed(p.id);
            } catch (Exception e) {
                log.error("Push product {} failed: {}", p.id, e.getMessage());
                localProducts.markFailed(p.id);
            }
        }
        return count;
    }

    private int pushOrders() {
        int count = 0;
        // ✅ إصلاح: أولاً نُرسل طلبات الحذف إلى Supabase ثم نحذفها من SQLite
        for (String deletedId : localOrders.getPendingDeleteIds()) {
            try {
                SyncResult res = RemoteRepository.delete("orders?id=eq." + deletedId).get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (res.isSuccess()) {
                    localOrders.hardDelete(deletedId);
                    log.info("pushOrders: deleted order {} from Supabase and SQLite", deletedId);
                    count++;
                } else {
                    log.warn("pushOrders: failed to delete order {} from Supabase, will retry", deletedId);
                }
            } catch (Exception e) {
                log.error("Push delete order {} failed: {}", deletedId, e.getMessage());
            }
        }
        for (Order o : localOrders.getPendingSync()) {
            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("id", o.id);
                body.put("retailer_id", o.retailerId);
                body.put("retailer_name", o.retailerName);
                body.put("wholesaler_id", o.wholesalerId);
                body.put("wholesaler_name", o.wholesalerName);
                body.put("status", o.status);
                body.put("date", o.date);
                body.put("total_amount", o.totalAmount);
                if (o.createdAt != null) body.put("created_at", o.createdAt.toString());
                var arr = RemoteRepository.JSON.createArrayNode();
                for (Order.OrderItem it : o.items) {
                    var itNode = RemoteRepository.obj();
                    itNode.put("product_id", it.productId);
                    itNode.put("product_name", it.productName);
                    itNode.put("product_type", it.productType != null ? it.productType : "");
                    itNode.put("price", it.price);
                    itNode.put("quantity", it.quantity);
                    itNode.put("profit_margin", it.profitMargin);
                    itNode.put("kg_per_box", it.kgPerBox);
                    arr.add(itNode);
                }
                body.set("items", arr);
                SyncResult res = RemoteRepository.upsert("orders", body).get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (res.isSuccess()) { localOrders.markSynced(o.id); count++; }
                else localOrders.markFailed(o.id);
            } catch (Exception e) {
                log.error("Push order {} failed: {}", o.id, e.getMessage());
                localOrders.markFailed(o.id);
            }
        }
        return count;
    }

    private int pushInvoices() {
        int count = 0;
        for (Invoice inv : localInvoices.getPendingSync()) {
            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("id", inv.id);
                body.put("type", inv.type);
                body.put("from_name", inv.fromName);
                body.put("to_name", inv.toName);
                body.put("amount", inv.amount);
                body.put("status", inv.status);
                body.put("date", inv.date);
                body.put("related_order_id", inv.relatedOrderId != null ? inv.relatedOrderId : "");
                body.put("driver_id", inv.driverId != null ? inv.driverId : "");
                SyncResult res = RemoteRepository.upsert("invoices", body).get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (res.isSuccess()) { localInvoices.markSynced(inv.id); count++; }
                else localInvoices.markFailed(inv.id);
            } catch (Exception e) {
                log.error("Push invoice {} failed: {}", inv.id, e.getMessage());
                localInvoices.markFailed(inv.id);
            }
        }
        return count;
    }

    private int pushShipments() {
        int count = 0;
        // ── أولاً: رفع الحذوفات إلى Supabase ─────────────────────
        for (String deletedId : localShipments.getPendingDeletes()) {
            try {
                SyncResult res = RemoteRepository.delete("shipments?id=eq." + deletedId)
                        .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (res.isSuccess()) {
                    // بعد الرفع الناجح نحذف الصف محلياً نهائياً
                    localShipments.hardDelete(deletedId);
                    log.info("pushShipments: deleted shipment {} from Supabase", deletedId);
                    count++;
                } else {
                    localShipments.markFailed(deletedId);
                }
            } catch (Exception e) {
                log.error("Push delete shipment {} failed: {}", deletedId, e.getMessage());
                localShipments.markFailed(deletedId);
            }
        }
        // ── ثانياً: رفع التحديثات والإضافات ──────────────────────
        for (ShipmentData s : localShipments.getPendingSync()) {
            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("id", s.id);
                body.put("wholesaler_id", s.wholesalerId);
                body.put("wholesaler_name", s.wholesalerName);
                body.put("driver_id", s.driverId);
                body.put("driver_name", s.driverName);
                body.put("driver_phone", s.driverPhone != null ? s.driverPhone : "");
                body.put("unloading_cost", s.unloadingCost);
                body.put("market_tax", s.marketTax);
                body.put("profit_margin_per_kg", s.profitMarginPerKg);
                body.put("total_amount", s.totalAmount);
                body.put("driver_net", s.driverNet);
                body.put("status", s.status);
                body.put("date", s.date);
                SyncResult res = RemoteRepository.upsert("shipments", body).get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (res.isSuccess()) {
                    // ✅ حفظ بنود الشحنة في Supabase (حذف القديم + إضافة الجديد)
                    pushShipmentItems(s);
                    localShipments.markSynced(s.id);
                    count++;
                } else {
                    localShipments.markFailed(s.id);
                }
            } catch (Exception e) {
                log.error("Push shipment {} failed: {}", s.id, e.getMessage());
                localShipments.markFailed(s.id);
            }
        }
        return count;
    }

    /** ✅ جديد: رفع بنود الشحنة إلى Supabase (حذف القديم + إدراج الجديد) */
    private void pushShipmentItems(ShipmentData s) {
        try {
            // حذف البنود القديمة أولاً
            RemoteRepository.delete("shipment_items?shipment_id=eq." + s.id)
                .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
            // إدراج البنود الجديدة
            for (ShipmentData.ShipmentItem item : s.items) {
                ObjectNode itemBody = RemoteRepository.obj();
                itemBody.put("shipment_id",  s.id);
                itemBody.put("product_name", item.productName);
                itemBody.put("category",     item.category != null ? item.category : "");
                itemBody.put("box_type",     item.boxType  != null ? item.boxType  : "صندوق كبير");
                itemBody.put("quantity",     item.quantity);
                itemBody.put("price_per_kg", item.pricePerKg);
                itemBody.put("kg_per_box",   item.kgPerBox);
                RemoteRepository.post("shipment_items", itemBody)
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
            }
            // حذف تاريخ السعر القديم وإدراج الجديد
            RemoteRepository.delete("shipment_price_history?shipment_id=eq." + s.id)
                .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
            for (double[] entry : s.specialPriceHistory) {
                ObjectNode histBody = RemoteRepository.obj();
                histBody.put("shipment_id",  s.id);
                histBody.put("price_per_kg", entry[0]);
                histBody.put("kg_amount",    entry[1]);
                RemoteRepository.post("shipment_price_history", histBody)
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            log.error("pushShipmentItems for {} failed: {}", s.id, e.getMessage());
        }
    }

    /**
     * ✅ جديد: Polling للمنتجات كل 30 ثانية
     * يضمن أن كل الأجهزة ترى المنتجات المضافة من الحاسوب الآخر
     */
    private void pollProductsRealtime() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                SyncResult sr = RemoteRepository.get("products?select=*")
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (!sr.isSuccess() || !sr.data().isArray()) return;

                List<Product> remote = new ArrayList<>();
                for (JsonNode row : sr.data()) {
                    Product p = new Product(
                        row.path("id").asText(),
                        row.path("name").asText(),
                        row.path("type").asText(""),
                        row.path("price").asDouble(0),
                        row.path("quantity").asInt(0),
                        row.path("wholesaler_id").asText(""),
                        row.path("wholesaler_name").asText("")
                    );
                    p.profitMargin     = row.path("profit_margin").asDouble(0);
                    p.reservedQuantity = row.path("reserved_quantity").asInt(0);
                    p.kgPerBox         = row.path("kg_per_box").asInt(20);
                    p.boxType          = row.path("box_type").asText("صندوق كبير");
                    p.shipmentId       = row.path("shipment_id").asText("");
                    p.marketId         = row.path("market_id").asText("");
                    p.deleted          = row.path("deleted").asBoolean(false);
                    localProducts.upsertFromRemote(p);
                    remote.add(p);
                }

                boolean changed = remote.size() != SharedData.products.size() ||
                    remote.stream().anyMatch(rp -> SharedData.products.stream()
                        .noneMatch(lp -> lp.id.equals(rp.id)
                            && lp.quantity == rp.quantity
                            && lp.reservedQuantity == rp.reservedQuantity
                            && lp.deleted == rp.deleted
                            && lp.name.equals(rp.name)
                            && Double.compare(lp.price, rp.price) == 0
                            && Double.compare(lp.profitMargin, rp.profitMargin) == 0
                            && lp.kgPerBox == rp.kgPerBox
                            && lp.boxType.equals(rp.boxType)));

                // ✅ حذف المنتجات المحلية المختفية من Supabase (حُذفت فعلياً)
                java.util.Set<String> remotePollIds = remote.stream()
                    .map(p -> p.id).collect(java.util.stream.Collectors.toSet());
                java.util.Set<String> pendingPollIds = localProducts.getPendingSync().stream()
                    .map(p -> p.id).collect(java.util.stream.Collectors.toSet());
                for (Product lp : localProducts.loadAll()) {
                    if (!remotePollIds.contains(lp.id) && !pendingPollIds.contains(lp.id) && !lp.deleted) {
                        localProducts.softDelete(lp.id);
                        changed = true; // نجبر التحديث في الواجهة
                        log.info("pollProductsRealtime: product {} missing from Supabase — marked deleted", lp.id);
                    }
                }

                if (changed) {
                    // ✅ جمع IDs المنتجات المعلقة قبل runLater
                    java.util.Set<String> pendingInPoll = localProducts.getPendingSync().stream()
                        .map(p -> p.id).collect(java.util.stream.Collectors.toSet());
                    Platform.runLater(() -> {
                        // ✅ للمنتجات المعلقة: نحتفظ بكائنها من الذاكرة (reservedQuantity الجديد)
                        java.util.Map<String, Product> inMemory = new java.util.HashMap<>();
                        for (Product mp : SharedData.products)
                            if (pendingInPoll.contains(mp.id)) inMemory.put(mp.id, mp);

                        SharedData.products.clear();
                        for (Product dp : localProducts.loadAll()) {
                            if (inMemory.containsKey(dp.id))
                                SharedData.products.add(inMemory.get(dp.id)); // الكائن المعلق من الذاكرة
                            else
                                SharedData.products.add(dp);
                        }
                        notifyProductsChanged();
                        SharedData.notifyDataUpdated();
                        log.info("pollProductsRealtime: updated {} products", remote.size());
                    });
                }
            } catch (Exception e) {
                log.debug("pollProductsRealtime failed: {}", e.getMessage());
            }
        });
    }

    /**
     * ✅ جديد: Polling للمستخدمين كل 45 ثانية
     * يضمن أن المدير يرى كل طلبات الانضمام الجديدة فوراً
     */
    private void pollUsersRealtime() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                SyncResult sr = RemoteRepository.get("users?select=*")
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (!sr.isSuccess() || !sr.data().isArray()) return;

                boolean changed = false;
                for (JsonNode row : sr.data()) {
                    UserAccount u = new UserAccount(
                        row.path("username").asText(),
                        row.path("password").asText(),
                        row.path("full_name").asText(),
                        row.path("role").asText()
                    );
                    u.marketId     = row.path("market_id").asText("");
                    u.phone        = row.path("phone").asText("");
                    u.email        = row.path("email").asText("");
                    u.joinStatus   = row.path("join_status").asText("");
                    u.joinMarketId = row.path("join_market_id").asText("");
                    u.isDisabled   = row.path("is_disabled").asBoolean(false);

                    // ✅ إصلاح حاسم: قراءة last_login من Supabase لحساب Online/Offline
                    String ll = row.path("last_login").asText(null);
                    if (ll != null && !ll.isEmpty()) {
                        try { u.lastLogin = java.time.LocalDateTime.parse(ll.replace(" ", "T").substring(0, 19)); }
                        catch (Exception ignored) {}
                    }

                    // ✅ إصلاح: تحقق هل تغيرت البيانات فعلاً (حالة نشط/غير نشط تتغير عبر last_login)
                    UserAccount existing = UserAccount.DB.stream()
                        .filter(x -> x.username.equals(u.username)).findFirst().orElse(null);
                    if (existing == null
                        || existing.isDisabled != u.isDisabled
                        || !java.util.Objects.equals(existing.lastLogin, u.lastLogin)
                        || !existing.joinStatus.equals(u.joinStatus)
                        || !existing.marketId.equals(u.marketId)) {
                        changed = true;
                    }
                    localUsers.upsertFromRemote(u);
                }

                // ✅ إصلاح: أعد تحميل حتى لو تغير last_login دون تغيير العدد
                if (changed || UserAccount.DB.size() != sr.data().size()) {
                    Platform.runLater(() -> {
                        UserAccount.DB.clear();
                        UserAccount.DB.addAll(localUsers.loadAll());
                        SharedData.notifyDataUpdated();
                        log.info("pollUsersRealtime: refreshed {} users", UserAccount.DB.size());
                    });
                }
            } catch (Exception e) {
                log.debug("pollUsersRealtime failed: {}", e.getMessage());
            }
        });
    }

    // ✅ جديد: polling للطلبات كل 15 ثانية
    private void pollOrdersRealtime() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                SyncResult sr = RemoteRepository.get("orders?select=*")
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (!sr.isSuccess() || !sr.data().isArray()) return;

                int remoteSz = sr.data().size();
                // ✅ إصلاح: نضيف عدد الطلبات المجدولة للحذف لأنها لا تزال في Supabase
                int pendingDeleteCount = localOrders.getPendingDeleteIds().size();
                boolean changed = remoteSz != (SharedData.orders.size() + pendingDeleteCount);

                if (!changed) {
                    // تحقق عميق: هل تغيرت حالة أي طلب؟
                    for (JsonNode row : sr.data()) {
                        String id = row.path("id").asText();
                        String status = row.path("status").asText("");
                        boolean found = SharedData.orders.stream()
                            .anyMatch(o -> o.id.equals(id) && o.status.equals(status));
                        if (!found) { changed = true; break; }
                    }
                }

                if (changed) {
                    for (JsonNode row : sr.data()) {
                        // upsert في SQLite (pullOrders يفعل هذا بالكامل)
                    }
                    // أعد جلب الطلبات كاملاً من Supabase
                    pullOrders();
                    // notifyOrderUpdated و notifyDataUpdated يُستدعيان داخل pullOrders بعد الإصلاح
                    log.info("pollOrdersRealtime: orders changed, reloaded {} orders", SharedData.orders.size());
                }
            } catch (Exception e) {
                log.debug("pollOrdersRealtime failed: {}", e.getMessage());
            }
        });
    }

    // ✅ جديد: polling للفواتير كل 20 ثانية
    private void pollInvoicesRealtime() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                SyncResult sr = RemoteRepository.get("invoices?select=id,status&order=id.desc&limit=200")
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (!sr.isSuccess() || !sr.data().isArray()) return;

                int remoteSz = sr.data().size();
                boolean changed = remoteSz != SharedData.invoices.size();

                if (!changed) {
                    for (JsonNode row : sr.data()) {
                        String id = row.path("id").asText();
                        String status = row.path("status").asText("");
                        boolean found = SharedData.invoices.stream()
                            .anyMatch(i -> i.id.equals(id) && i.status.equals(status));
                        if (!found) { changed = true; break; }
                    }
                }

                if (changed) {
                    pullInvoices();
                    Platform.runLater(() -> SharedData.notifyDataUpdated());
                    log.info("pollInvoicesRealtime: invoices changed, reloaded {}", SharedData.invoices.size());
                }
            } catch (Exception e) {
                log.debug("pollInvoicesRealtime failed: {}", e.getMessage());
            }
        });
    }

    // ✅ جديد: polling للشحنات كل 20 ثانية
    private void pollShipmentsRealtime() {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                SyncResult sr = RemoteRepository.get("shipments?select=id,status,date&order=date.desc&limit=100")
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                if (!sr.isSuccess() || !sr.data().isArray()) return;

                int remoteSz = sr.data().size();
                boolean changed = remoteSz != SharedData.shipments.size();

                if (!changed) {
                    for (JsonNode row : sr.data()) {
                        String id = row.path("id").asText();
                        String status = row.path("status").asText("");
                        boolean found = SharedData.shipments.stream()
                            .anyMatch(s -> s.id.equals(id) && s.status.equals(status));
                        if (!found) { changed = true; break; }
                    }
                }

                if (changed) {
                    pullShipments();
                    // notifyShipmentUpdated و notifyDataUpdated يُستدعيان داخل pullShipments
                    log.info("pollShipmentsRealtime: shipments changed, reloaded {}", SharedData.shipments.size());
                }
            } catch (Exception e) {
                log.debug("pollShipmentsRealtime failed: {}", e.getMessage());
            }
        });
    }

    // ══════════════════════════════════════════════════════════
    //  PULL — جلب البيانات من Supabase (المصدر الرئيسي)
    // ══════════════════════════════════════════════════════════

    private int pullAndMergeAll() {
        int count = 0;
        try { count += pullMarkets(); } catch (Exception e) { log.error("Pull markets failed", e); }
        try { count += pullUsers(); } catch (Exception e) { log.error("Pull users failed", e); }
        try { count += pullProducts(); } catch (Exception e) { log.error("Pull products failed", e); }
        try { count += pullOrders(); } catch (Exception e) { log.error("Pull orders failed", e); }
        try { count += pullShipments(); } catch (Exception e) { log.error("Pull shipments failed", e); }
        try { count += pullInvoices(); } catch (Exception e) { log.error("Pull invoices failed", e); }
        return count;
    }

    private int pullProducts() throws Exception {
        SyncResult _sr = RemoteRepository.get("products?select=*").get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
        if (!_sr.isSuccess()) return 0;
        JsonNode rows = _sr.data();
        if (!rows.isArray()) return 0;
        int count = 0;
        List<Product> remote = new ArrayList<>();
        for (JsonNode row : rows) {
            Product p = new Product(
                row.path("id").asText(),
                row.path("name").asText(),
                row.path("type").asText(""),
                row.path("price").asDouble(0),
                row.path("quantity").asInt(0),
                row.path("wholesaler_id").asText(""),
                row.path("wholesaler_name").asText("")
            );
            p.profitMargin     = row.path("profit_margin").asDouble(0);
            p.reservedQuantity = row.path("reserved_quantity").asInt(0);
            p.kgPerBox         = row.path("kg_per_box").asInt(20);
            p.boxType          = row.path("box_type").asText("صندوق كبير");
            p.shipmentId       = row.path("shipment_id").asText("");
            p.marketId         = row.path("market_id").asText("");
            p.deleted          = row.path("deleted").asBoolean(false);
            localProducts.upsertFromRemote(p);
            remote.add(p);
            count++;
        }
        // ✅ حذف المنتجات المحلية غير الموجودة في Supabase (حُذفت فعلياً من السيرفر)
        java.util.Set<String> remoteProdIds = remote.stream()
            .map(p -> p.id).collect(java.util.stream.Collectors.toSet());
        java.util.Set<String> pendingProdIds = localProducts.getPendingSync().stream()
            .map(p -> p.id).collect(java.util.stream.Collectors.toSet());
        // لا نلمس المنتجات المعلقة (لم تُرفع بعد)
        // نحذف فقط المنتجات التي اختفت من Supabase تماماً وليست معلقة
        java.util.List<Product> allLocal = localProducts.loadAll();
        for (Product lp : allLocal) {
            if (!remoteProdIds.contains(lp.id) && !pendingProdIds.contains(lp.id)) {
                localProducts.softDelete(lp.id); // mark deleted locally to match remote state
                log.info("pullProducts: product {} missing from Supabase — marked deleted locally", lp.id);
            }
        }
        // ✅ جمع IDs المنتجات المعلقة قبل runLater
        java.util.Set<String> pendingProdPull = localProducts.getPendingSync().stream()
            .map(p -> p.id).collect(java.util.stream.Collectors.toSet());
        Platform.runLater(() -> {
            // ✅ للمنتجات المعلقة: نحتفظ بكائنها من الذاكرة (reservedQuantity الجديد)
            java.util.Map<String, Product> inMemoryPull = new java.util.HashMap<>();
            for (Product mp : SharedData.products)
                if (pendingProdPull.contains(mp.id)) inMemoryPull.put(mp.id, mp);

            SharedData.products.clear();
            for (Product dp : localProducts.loadAll()) {
                if (inMemoryPull.containsKey(dp.id))
                    SharedData.products.add(inMemoryPull.get(dp.id));
                else
                    SharedData.products.add(dp);
            }
            notifyProductsChanged();
            SharedData.notifyDataUpdated(); // ✅ تحديث صفحة المدير وكل الصفحات فورياً
        });
        return count;
    }

    private int pullOrders() throws Exception {
        SyncResult _sr = RemoteRepository.get("orders?select=*").get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
        if (!_sr.isSuccess()) return 0;
        JsonNode rows = _sr.data();
        if (!rows.isArray()) return 0;
        int count = 0;
        // جمع IDs الطلبات القادمة من Supabase
        java.util.Set<String> remoteIds = new java.util.HashSet<>();
        for (JsonNode row : rows) {
            Order o = new Order(
                row.path("id").asText(),
                row.path("retailer_id").asText(),
                row.path("retailer_name").asText(),
                row.path("wholesaler_id").asText(),
                row.path("wholesaler_name").asText()
            );
            o.status      = row.path("status").asText("قيد الانتظار");
            o.date        = row.path("date").asText("");
            o.totalAmount = row.path("total_amount").asDouble(0);
            String ca = row.path("created_at").asText(null);
            if (ca != null && !ca.isEmpty()) try { o.createdAt = LocalDateTime.parse(ca); } catch (DateTimeParseException ignored) {}
            JsonNode itemsNode = row.path("items");
            if (itemsNode.isArray()) {
                for (JsonNode it : itemsNode) {
                    Order.OrderItem item = new Order.OrderItem(
                        it.path("product_id").asText(),
                        it.path("product_name").asText(),
                        it.path("product_type").asText(""),
                        it.path("price").asDouble(0),
                        it.path("quantity").asInt(0),
                        it.path("profit_margin").asDouble(0),
                        it.path("kg_per_box").asInt(20)
                    );
                    o.items.add(item);
                }
            }
            localOrders.upsertFromRemote(o);
            remoteIds.add(o.id);
            count++;
        }
        // ✅ إصلاح: لا نحذف الطلبات التي لم تُرفع بعد إلى Supabase (sync_status='pending'/'failed')
        // ولا نُعيد إدراج الطلبات المجدولة للحذف (deleted=1)
        java.util.Set<String> pendingDeleteIds = new java.util.HashSet<>(localOrders.getPendingDeleteIds());
        java.util.Set<String> pendingOrderIds = localOrders.getPendingSync().stream()
            .map(o -> o.id).collect(java.util.stream.Collectors.toSet());
        // منع upsertFromRemote من إعادة إنشاء الطلبات المحذوفة ناعماً
        // (لا حاجة لإجراء إضافي — upsertFromRemote لا يُعيد ضبط deleted=0)
        for (Order local : localOrders.loadAll()) {
            if (!remoteIds.contains(local.id) && !pendingOrderIds.contains(local.id) && !pendingDeleteIds.contains(local.id)) {
                localOrders.hardDelete(local.id);
                log.info("pullOrders: removed orphan local order {}", local.id);
            }
        }
        Platform.runLater(() -> {
            // ✅ إصلاح: لا نستبدل الطلبات التي لم تُرفع بعد (sync_status='pending')
            // لأن pullOrders يجلب الحالة القديمة من Supabase قبل وصول التغيير
            java.util.Set<String> pendingIds = new java.util.HashSet<>(pendingOrderIds);
            java.util.List<Order> fromDb = localOrders.loadAll();
            // احتفظ بالكائنات المعلقة من الذاكرة (لها الحالة الجديدة)
            java.util.List<Order> merged = new java.util.ArrayList<>();
            for (Order o : fromDb) {
                if (pendingIds.contains(o.id)) {
                    // استخدم الكائن الموجود في الذاكرة (حالته محدَّثة)
                    SharedData.orders.stream().filter(m -> m.id.equals(o.id))
                        .findFirst().ifPresentOrElse(merged::add, () -> merged.add(o));
                } else {
                    merged.add(o);
                }
            }
            SharedData.orders.clear(); SharedData.orders.addAll(merged);
            SharedData.notifyOrderUpdated();
            SharedData.notifyDataUpdated();
        });
        return count;
    }

    private int pullUsers() throws Exception {
        SyncResult _sr = RemoteRepository.get("users?select=*").get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
        if (!_sr.isSuccess()) return 0;
        JsonNode rows = _sr.data();
        if (!rows.isArray()) return 0;
        int count = 0;
        for (JsonNode row : rows) {
            UserAccount u = new UserAccount(
                row.path("username").asText(),
                row.path("password").asText(),
                row.path("full_name").asText(),
                row.path("role").asText()
            );
            u.marketId     = row.path("market_id").asText("");
            u.phone        = row.path("phone").asText("");
            u.email        = row.path("email").asText("");
            u.joinStatus   = row.path("join_status").asText("");
            u.joinMarketId = row.path("join_market_id").asText("");
            u.isDisabled   = row.path("is_disabled").asBoolean(false);
            // ✅ إصلاح حاسم: قراءة last_login من Supabase
            String ll = row.path("last_login").asText(null);
            if (ll != null && !ll.isEmpty()) {
                try { u.lastLogin = java.time.LocalDateTime.parse(ll.replace(" ", "T").substring(0, 19)); }
                catch (Exception ignored) {}
            }
            localUsers.upsertFromRemote(u);
            count++;
        }
        Platform.runLater(() -> {
            UserAccount.DB.clear();
            UserAccount.DB.addAll(localUsers.loadAll());
            SharedData.notifyDataUpdated();
        });
        return count;
    }

    private int pullMarkets() throws Exception {
        SyncResult _sr = RemoteRepository.get("markets?select=*").get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
        if (!_sr.isSuccess()) {
            log.warn("pullMarkets: HTTP {} — keeping local cache", _sr.status());
            return 0;
        }
        JsonNode rows = _sr.data();
        if (!rows.isArray()) return 0;

        Set<String> remoteIds = new HashSet<>();
        List<Market> fetched = new ArrayList<>();
        int count = 0;
        for (JsonNode row : rows) {
            Market m = parseMarket(row);
            localMarkets.upsertFromRemote(m);
            remoteIds.add(m.id);
            fetched.add(m);
            count++;
        }

        // حذف الأسواق المحلية غير الموجودة في السيرفر
        if (!remoteIds.isEmpty()) {
            for (String localId : localMarkets.getAllIds()) {
                if (!remoteIds.contains(localId)) {
                    log.info("pullMarkets: market {} deleted remotely — removing locally", localId);
                    localMarkets.deleteById(localId);
                }
            }
        } else {
            log.warn("pullMarkets: remote returned 0 markets — skipping local deletion");
        }

        Platform.runLater(() -> {
            Market.DB.clear();
            Market.DB.addAll(fetched);
            notifyMarketsChanged(fetched);
        });
        return count;
    }

    private int pullShipments() throws Exception {
        // ✅ جلب الشحنات مع بنودها وتاريخ السعر من Supabase
        SyncResult _sr = RemoteRepository.get("shipments?select=*,shipment_items(*),shipment_price_history(*)")
            .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
        if (!_sr.isSuccess()) return 0;
        JsonNode rows = _sr.data();
        if (!rows.isArray()) return 0;
        int count = 0;
        for (JsonNode row : rows) {
            ShipmentData s = new ShipmentData(
                row.path("id").asText(),
                row.path("wholesaler_id").asText(),
                row.path("wholesaler_name").asText(),
                row.path("driver_id").asText(),
                row.path("driver_name").asText(),
                row.path("unloading_cost").asDouble(0),
                row.path("market_tax").asDouble(0)
            );
            s.driverPhone       = row.path("driver_phone").asText("");
            s.profitMarginPerKg = row.path("profit_margin_per_kg").asDouble(0);
            s.totalAmount       = row.path("total_amount").asDouble(0);
            s.driverNet         = row.path("driver_net").asDouble(0);
            s.status            = row.path("status").asText("معلقة");
            s.date              = row.path("date").asText("");
            // ✅ تحميل بنود الشحنة من Supabase
            JsonNode itemsNode = row.path("shipment_items");
            if (itemsNode.isArray()) {
                for (JsonNode it : itemsNode) {
                    s.items.add(new ShipmentData.ShipmentItem(
                        it.path("product_name").asText(""),
                        it.path("category").asText(""),
                        it.path("box_type").asText("صندوق كبير"),
                        it.path("quantity").asDouble(0),
                        it.path("price_per_kg").asDouble(0),
                        it.path("kg_per_box").asInt(20)
                    ));
                }
            }
            // ✅ تحميل تاريخ السعر الخاص من Supabase
            JsonNode histNode = row.path("shipment_price_history");
            if (histNode.isArray()) {
                for (JsonNode h : histNode) {
                    s.specialPriceHistory.add(new double[]{
                        h.path("price_per_kg").asDouble(0),
                        h.path("kg_amount").asDouble(0)
                    });
                }
            }
            localShipments.upsertFromRemote(s);
            count++;
        }
        // حذف الشحنات المحلية غير الموجودة في Supabase (حُذفت من السيرفر)
        // ⚠️ نتحقق من sync_status مباشرةً من SQLite — أي شيء بغير 'synced' محمي من الحذف
        java.util.Set<String> remoteShipIds = new java.util.HashSet<>();
        for (JsonNode row : rows) remoteShipIds.add(row.path("id").asText());
        for (ShipmentData local : localShipments.loadAll()) {
            if (!remoteShipIds.contains(local.id)) {
                // هل sync_status = synced ؟ فقط الشحنات المُزامنة فعلاً تُحذف
                // الشحنات pending/failed = لم تُرفع بعد → لا نحذفها أبداً
                // نستعلم مباشرةً من SQLite لتجنب race condition مع getPendingSync()
                try (java.sql.PreparedStatement chk = com.market.db.DatabaseManager.getConnection()
                        .prepareStatement("SELECT sync_status, deleted FROM shipments WHERE id=?")) {
                    chk.setString(1, local.id);
                    try (java.sql.ResultSet rs = chk.executeQuery()) {
                        if (rs.next()) {
                            String ss = rs.getString("sync_status");
                            int del = rs.getInt("deleted");
                            // شحنة محذوفة ناعماً ولم تُرفع بعد — لا تحذفها محلياً
                            if (del == 1) {
                                log.debug("pullShipments: shipment {} is pending delete locally — skipping", local.id);
                            } else if ("synced".equals(ss)) {
                                localShipments.hardDelete(local.id);
                                log.info("pullShipments: shipment {} was synced+deleted remotely — removing locally", local.id);
                            } else {
                                log.debug("pullShipments: shipment {} not in remote but sync_status={} — keeping locally", local.id, ss);
                            }
                        }
                    }
                } catch (java.sql.SQLException ex) {
                    log.warn("pullShipments: could not check sync_status for {}: {}", local.id, ex.getMessage());
                }
            }
        }
        // جمع IDs الشحنات المعلقة للاستخدام في runLater
        java.util.Set<String> pendingShipIds = localShipments.getPendingSync().stream()
            .map(s -> s.id).collect(java.util.stream.Collectors.toSet());
        Platform.runLater(() -> {
            // ✅ إصلاح: لا نستبدل الشحنات المعلقة (profitMarginPerKg قد تغيّر ولم يُرفع بعد)
            java.util.List<ShipmentData> fromDb = localShipments.loadAll();
            java.util.List<ShipmentData> merged = new java.util.ArrayList<>();
            for (ShipmentData s : fromDb) {
                if (pendingShipIds.contains(s.id)) {
                    // استخدم الكائن الموجود في الذاكرة (فيه التغييرات الجديدة)
                    SharedData.shipments.stream().filter(m -> m.id.equals(s.id))
                        .findFirst().ifPresentOrElse(merged::add, () -> merged.add(s));
                } else {
                    merged.add(s);
                }
            }
            SharedData.shipments.clear(); SharedData.shipments.addAll(merged);
            SharedData.notifyShipmentUpdated();
            SharedData.notifyDataUpdated();
        });
        return count;
    }

    private int pullInvoices() throws Exception {
        SyncResult _sr = RemoteRepository.get("invoices?select=*").get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
        if (!_sr.isSuccess()) return 0;
        JsonNode rows = _sr.data();
        if (!rows.isArray()) return 0;
        int count = 0;
        java.util.Set<String> remoteInvIds = new java.util.HashSet<>();
        for (JsonNode row : rows) {
            Invoice inv = new Invoice(
                row.path("id").asText(),
                row.path("type").asText(),
                row.path("from_name").asText(),
                row.path("to_name").asText(),
                row.path("amount").asDouble(0),
                row.path("related_order_id").asText("")
            );
            inv.status   = row.path("status").asText("معلقة");
            inv.date     = row.path("date").asText("");
            inv.driverId = row.path("driver_id").asText("");
            localInvoices.upsertFromRemote(inv);
            remoteInvIds.add(inv.id);
            count++;
        }
        // حماية: لا نحذف الفواتير التي لم تُرفع بعد (sync_status != 'synced')
        // نتحقق مباشرةً من SQLite لتجنب race condition
        for (Invoice local : localInvoices.loadAll()) {
            if (!remoteInvIds.contains(local.id)) {
                try (java.sql.PreparedStatement chk = com.market.db.DatabaseManager.getConnection()
                        .prepareStatement("SELECT sync_status FROM invoices WHERE id=?")) {
                    chk.setString(1, local.id);
                    try (java.sql.ResultSet rs = chk.executeQuery()) {
                        if (rs.next()) {
                            String ss = rs.getString("sync_status");
                            if ("synced".equals(ss)) {
                                localInvoices.delete(local.id);
                                log.info("pullInvoices: invoice {} was synced+not in remote — removing locally", local.id);
                            } else {
                                log.debug("pullInvoices: invoice {} not in remote but sync_status={} — keeping", local.id, ss);
                            }
                        }
                    }
                } catch (java.sql.SQLException ex) {
                    log.warn("pullInvoices: could not check sync_status for {}: {}", local.id, ex.getMessage());
                }
            }
        }
        Platform.runLater(() -> {
            SharedData.invoices.clear();
            SharedData.invoices.addAll(localInvoices.loadAll());
            SharedData.notifyDataUpdated();
        });
        return count;
    }

    // ══════════════════════════════════════════════════════════
    //  Supabase-First Operations
    //  هذه الدوال تحفظ في Supabase أولاً ثم تُحدِّث الـ Cache
    // ══════════════════════════════════════════════════════════

    /**
     * حفظ سوق جديد — يكتب في Supabase أولاً (إذا أونلاين)
     * ثم يحفظ محلياً ويُحدِّث Market.DB
     * @return CompletableFuture<Boolean> true إذا نجح الحفظ في Supabase
     */
    public CompletableFuture<Boolean> saveMarketToSupabase(Market m) {
        // حفظ محلي فوري (pending)
        localMarkets.insert(m);
        if (!Market.DB.contains(m)) {
            Platform.runLater(() -> Market.DB.add(m));
        }

        return CompletableFuture.supplyAsync(() -> {
            boolean online = InternetChecker.getInstance().isOnline();
            if (!online) online = checkOnlineSafe();

            if (!online) {
                log.warn("saveMarketToSupabase: offline — saved locally as pending");
                return false;
            }

            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("id", m.id);
                body.put("name", m.name);
                body.put("wilaya", m.wilaya);
                body.put("city", m.city);
                body.put("manager_id", m.managerId);

                SyncResult res = RemoteRepository.upsert("markets", body)
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);

                if (res.isSuccess()) {
                    localMarkets.markSynced(m.id);
                    log.info("saveMarketToSupabase: market {} saved successfully", m.id);
                    // بعد الحفظ: جلب كل الأسواق لضمان التزامن
                    pullMarketsNow();
                    return true;
                } else {
                    log.error("saveMarketToSupabase: HTTP {} for market {}", res.status(), m.id);
                    localMarkets.markFailed(m.id);
                    return false;
                }
            } catch (Exception e) {
                log.error("saveMarketToSupabase failed: {}", e.getMessage());
                localMarkets.markFailed(m.id);
                return false;
            }
        });
    }

    /**
     * تعديل سوق — يُحدِّث Supabase أولاً
     */
    public CompletableFuture<Boolean> updateMarketInSupabase(Market m) {
        // تحديث محلي فوري
        localMarkets.update(m);
        Platform.runLater(() -> {
            Market.DB.removeIf(x -> x.id.equals(m.id));
            Market.DB.add(m);
        });

        return CompletableFuture.supplyAsync(() -> {
            boolean online = InternetChecker.getInstance().isOnline();
            if (!online) online = checkOnlineSafe();
            if (!online) return false;

            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("id", m.id);
                body.put("name", m.name);
                body.put("wilaya", m.wilaya);
                body.put("city", m.city);
                body.put("manager_id", m.managerId);

                SyncResult res = RemoteRepository.upsert("markets", body)
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);

                if (res.isSuccess()) {
                    localMarkets.markSynced(m.id);
                    pullMarketsNow();
                    return true;
                }
                localMarkets.markFailed(m.id);
                return false;
            } catch (Exception e) {
                log.error("updateMarketInSupabase failed: {}", e.getMessage());
                return false;
            }
        });
    }

    /**
     * حذف سوق — يحذف من Supabase أولاً
     */
    public CompletableFuture<Boolean> deleteMarketFromSupabase(String marketId) {
        return CompletableFuture.supplyAsync(() -> {
            boolean online = InternetChecker.getInstance().isOnline();
            if (!online) online = checkOnlineSafe();
            if (!online) {
                log.warn("deleteMarketFromSupabase: offline — cannot delete");
                return false;
            }

            try {
                SyncResult res = RemoteRepository.delete("markets?id=eq." + marketId)
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);

                if (res.isSuccess()) {
                    localMarkets.deleteById(marketId);
                    Platform.runLater(() -> Market.DB.removeIf(m -> m.id.equals(marketId)));
                    log.info("deleteMarketFromSupabase: market {} deleted", marketId);
                    return true;
                }
                log.error("deleteMarketFromSupabase: HTTP {} for {}", res.status(), marketId);
                return false;
            } catch (Exception e) {
                log.error("deleteMarketFromSupabase failed: {}", e.getMessage());
                return false;
            }
        });
    }

    /**
     * جلب الأسواق — يُعيد الـ Cache المحلي فوراً،
     * ثم يجلب من Supabase في الخلفية ويُحدِّث Market.DB
     *
     * لا يُجمِّد الـ UI أبداً — المستخدم يرى البيانات المحلية أولاً (< 50ms)
     * ثم تتحدث الصفحة تلقائياً عبر marketsChangeListeners
     */
    public CompletableFuture<List<Market>> fetchMarketsFromSupabase() {
        // أعد الـ Cache المحلي فوراً (بدون انتظار)
        List<Market> localSnapshot = new ArrayList<>(Market.DB);

        // اجلب من Supabase في الخلفية وحدِّث الـ UI بعد ذلك
        CompletableFuture.runAsync(() -> {
            boolean online = InternetChecker.getInstance().isOnlineNonBlocking();
            if (!online) {
                // فحص سريع مع timeout 4 ثوانٍ
                online = checkOnlineSafe();
            }

            if (!online) {
                log.info("fetchMarketsFromSupabase: offline — serving {} cached markets", Market.DB.size());
                return;
            }

            try {
                SyncResult sr = RemoteRepository.get("markets?select=*")
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);

                if (!sr.isSuccess() || !sr.data().isArray()) {
                    log.warn("fetchMarketsFromSupabase: bad response (HTTP {}) — keeping cache", sr.status());
                    return;
                }

                List<Market> fetched = new ArrayList<>();
                Set<String> remoteIds = new HashSet<>();

                for (JsonNode row : sr.data()) {
                    Market m = parseMarket(row);
                    localMarkets.upsertFromRemote(m);
                    remoteIds.add(m.id);
                    fetched.add(m);
                }

                // تحديث SQLite Cache
                if (!remoteIds.isEmpty()) {
                    for (String lid : localMarkets.getAllIds())
                        if (!remoteIds.contains(lid)) localMarkets.deleteById(lid);
                }

                // تحديث Market.DB في UI Thread وإعلام المستمعين
                Platform.runLater(() -> {
                    Market.DB.clear();
                    Market.DB.addAll(fetched);
                    notifyMarketsChanged(fetched);
                });

                log.info("fetchMarketsFromSupabase: {} markets fetched from Supabase", fetched.size());

            } catch (Exception e) {
                log.error("fetchMarketsFromSupabase background fetch failed: {}", e.getMessage());
                // الـ Cache المحلي يبقى كما هو — لا شيء يتكسّر
            }
        });

        // أعد الـ Cache المحلي فوراً (الـ UI لا ينتظر Supabase)
        return CompletableFuture.completedFuture(localSnapshot);
    }

    /**
     * pullMarketsNow — للتوافق مع الكود القديم
     * يستدعي fetchMarketsFromSupabase ولا يُعيد شيئاً
     */
    public CompletableFuture<Void> pullMarketsNow() {
        return fetchMarketsFromSupabase().thenAccept(markets ->
            log.debug("pullMarketsNow completed: {} markets", markets.size())
        );
    }

    // ══════════════════════════════════════════════════════════
    //  Helpers
    // ══════════════════════════════════════════════════════════

    /**
     * فحص الإنترنت بأمان مع حدّ أقصى 5 ثوانٍ.
     * لا يُجمِّد الـ Thread إلى ما لا نهاية.
     */
    private boolean checkOnlineSafe() {
        try {
            return InternetChecker.getInstance().checkNow()
                .get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("checkOnlineSafe timed out — assuming offline");
            return false;
        }
    }

    private Market parseMarket(JsonNode row) {
        return new Market(
            row.path("id").asText(),
            row.path("name").asText(),
            row.path("wilaya").asText(),
            row.path("city").asText(),
            row.path("manager_id").asText()
        );
    }

    // ══════════════════════════════════════════════════════════
    //  Markets Change Listeners — لتحديث الـ UI فوراً
    // ══════════════════════════════════════════════════════════

    public void addMarketsChangeListener(Consumer<List<Market>> listener) {
        marketsChangeListeners.add(listener);
    }

    public void removeMarketsChangeListener(Consumer<List<Market>> listener) {
        marketsChangeListeners.remove(listener);
    }

    private void notifyMarketsChanged(List<Market> markets) {
        marketsChangeListeners.forEach(l -> {
            try { l.accept(markets); } catch (Exception e) {
                log.debug("marketsChangeListener error: {}", e.getMessage());
            }
        });
    }

    // ✅ FIX: Products Listeners API
    public void addProductsChangeListener(Runnable listener) {
        productsChangeListeners.add(listener);
    }

    public void removeProductsChangeListener(Runnable listener) {
        productsChangeListeners.remove(listener);
    }

    private void notifyProductsChanged() {
        productsChangeListeners.forEach(l -> {
            try { l.run(); } catch (Exception e) {
                log.debug("productsChangeListener error: {}", e.getMessage());
            }
        });
    }

    // ══════════════════════════════════════════════════════════
    //  Status
    // ══════════════════════════════════════════════════════════

    public boolean isSyncing() { return syncing; }
    public boolean isOnline() { return InternetChecker.getInstance().isOnline(); }

    public void addListener(SyncStatusListener l) { listeners.add(l); }
    public void removeListener(SyncStatusListener l) { listeners.remove(l); }

    private void notifyStarted() {
        Platform.runLater(() -> listeners.forEach(SyncStatusListener::onSyncStarted));
    }
    private void notifyCompleted(int pushed, int pulled) {
        Platform.runLater(() -> listeners.forEach(l -> l.onSyncCompleted(pushed, pulled)));
    }
    private void notifyFailed(String reason) {
        Platform.runLater(() -> listeners.forEach(l -> l.onSyncFailed(reason)));
    }

    // ══════════════════════════════════════════════════════════
    //  Accessors
    // ══════════════════════════════════════════════════════════

    public LocalProductRepository products()  { return localProducts; }
    public LocalOrderRepository orders()      { return localOrders; }
    public LocalInvoiceRepository invoices()  { return localInvoices; }
    public LocalShipmentRepository shipments(){ return localShipments; }
    public LocalMarketRepository markets()    { return localMarkets; }

    /**
     * ✅ Heartbeat — يُشغَّل كل 3 دقائق لتحديث last_login للمستخدم الحالي
     * يضمن بقاء المستخدم "نشطاً" طالما التطبيق مفتوح
     */
    private void heartbeat() {
        try {
            com.market.model.UserAccount session = com.market.util.Session.get();
            if (session == null || session.username == null || session.username.isEmpty()) return;
            String username = session.username;
            // تحديث محلي فوري
            UserAccount u = UserAccount.DB.stream()
                .filter(x -> x.username.equals(username)).findFirst().orElse(null);
            if (u == null) return;
            u.lastLogin = java.time.LocalDateTime.now();
            localUsers.updateLastLogin(username);
            // رفع إلى Supabase في الخلفية
            if (InternetChecker.getInstance().isOnline()) {
                CompletableFuture.runAsync(() -> {
                    try {
                        ObjectNode body = RemoteRepository.obj();
                        body.put("username", username);
                        body.put("last_login", java.time.LocalDateTime.now().toString());
                        RemoteRepository.upsert("users", body, "username")
                            .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                        log.debug("heartbeat: last_login updated for {}", username);
                    } catch (Exception e) {
                        log.debug("heartbeat push failed for {}: {}", username, e.getMessage());
                    }
                });
            }
            // إشعار الواجهة بتحديث حالة النشاط
            javafx.application.Platform.runLater(SharedData::notifyDataUpdated);
        } catch (Exception e) {
            log.debug("heartbeat error: {}", e.getMessage());
        }
    }

    /**
     * ✅ إصلاح حاسم: تحديث last_login فورياً في Supabase (لا تنتظر دورة الـ push)
     * يُستدعى عند كل تسجيل دخول لضمان حساب Online/Offline بدقة على جميع الأجهزة
     */
    public LocalUserRepository users() { return localUsers; }

    public void updateLastLoginImmediate(String username) {
        // 1. حفظ محلي فوري
        localUsers.updateLastLogin(username);
        // 2. رفع فوري إلى Supabase في الخلفية
        if (InternetChecker.getInstance().isOnline()) {
            CompletableFuture.runAsync(() -> {
                try {
                    UserAccount u = UserAccount.DB.stream()
                        .filter(x -> x.username.equals(username)).findFirst().orElse(null);
                    if (u == null) return;
                    ObjectNode body = RemoteRepository.obj();
                    body.put("username", username);
                    body.put("last_login", java.time.LocalDateTime.now().toString());
                    RemoteRepository.upsert("users", body, "username")
                        .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
                    localUsers.markSynced(username);
                    log.info("updateLastLoginImmediate: pushed last_login for {}", username);
                } catch (Exception e) {
                    log.warn("updateLastLoginImmediate push failed for {}: {}", username, e.getMessage());
                }
            });
        }
    }
}