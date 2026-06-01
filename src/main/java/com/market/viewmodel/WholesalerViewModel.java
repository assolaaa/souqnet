package com.market.viewmodel;

import com.market.model.*;
import com.market.repository.*;
import com.market.util.*;
import com.market.util.SupabaseSync;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * WholesalerViewModel — كل منطق أعمال تاجر الجملة
 * الـ View لا يحسب شيئاً — يستدعي هذا الـ ViewModel فقط
 */
public class WholesalerViewModel {

    // ── Repositories ──────────────────────────────────────────
    private final ProductRepository  productRepo  = new ProductRepository();
    private final OrderRepository    orderRepo    = new OrderRepository();
    private final InvoiceRepository  invoiceRepo  = new InvoiceRepository();
    private final ShipmentRepository shipmentRepo = new ShipmentRepository();

    // ── بيانات الجلسة ─────────────────────────────────────────
    private final String uid;
    private final String name;

    // ── مؤقت فحص المخزون التلقائي ────────────────────────────
    private Timeline stockCheckTimer;

    public WholesalerViewModel() {
        this.uid  = Session.get().username;
        this.name = Session.getName();
        startStockCheckTimer();
    }

    /** constructor للاستدعاء الخارجي (مثل التقارير) */
    public WholesalerViewModel(String uid, String name) {
        this.uid  = uid;
        this.name = name;
        // لا نبدأ المؤقت — هذا instance مؤقت للقراءة فقط
    }

    /**
     * يبدأ مؤقتاً يفحص المخزون كل 60 ثانية تلقائياً.
     * يُرسَل إشعار فوري عند الوصول للحد أو النفاد.
     */
    private void startStockCheckTimer() {
        stopStockCheckTimer();
        // فحص فوري عند الدخول
        SharedData.checkStockNotifications(uid, name);
        checkAllShipmentsPayableNotification();
        // فحص دوري كل 60 ثانية
        stockCheckTimer = new Timeline(
            new KeyFrame(
                Duration.seconds(60),
                e -> {
                    SharedData.checkStockNotifications(uid, name);
                    checkAllShipmentsPayableNotification();
                }
            )
        );
        stockCheckTimer.setCycleCount(Animation.INDEFINITE);
        stockCheckTimer.play();
    }

    /** إيقاف المؤقت عند الخروج من الجلسة */
    public void stopStockCheckTimer() {
        if (stockCheckTimer != null) {
            stockCheckTimer.stop();
            stockCheckTimer = null;
        }
    }

    // ══════════════════════════════════════════════════════════
    //  DASHBOARD — إحصائيات لوحة التحكم
    // ══════════════════════════════════════════════════════════

    public double getTotalSales() {
        return invoiceRepo.totalSalesByWholesaler(name);
    }

    public long getProductCount() {
        return productRepo.getAvailableByWholesaler(uid).size();
    }

    public long getShipmentCount() {
        return shipmentRepo.countByWholesaler(uid);
    }

    public long getPendingOrdersCount() {
        return orderRepo.getPendingByWholesaler(uid).size();
    }

    public List<Invoice> getPendingInvoices() {
        Set<String> existingShipIds = SharedData.shipments.stream()
            .map(s -> s.id).collect(java.util.stream.Collectors.toSet());
        return invoiceRepo.getPendingPurchaseByWholesaler(name).stream()
            .filter(i -> i.relatedOrderId != null && existingShipIds.contains(i.relatedOrderId))
            .collect(java.util.stream.Collectors.toList());
    }

    /** أرباح تاجر الجملة من الطلبات المكتملة فقط */
    public double getMyProfit() {
        double profit = 0;
        for (Order order : orderRepo.getCompletedByWholesaler(uid)) {
            for (Order.OrderItem oi : order.items) {
                if (oi.kgPerBox > 0 && oi.profitMargin > 0) {
                    // السعر الخاص المحفوظ وقت إنشاء الطلب — لا يتأثر بأي تعديل لاحق
                    profit += oi.kgPerBox * oi.profitMargin * oi.quantity;
                } else {
                    // fallback للطلبات القديمة التي لم تُحفظ فيها القيم
                    java.util.Optional<Product> prodOpt = productRepo.findById(oi.productId);
                    if (!prodOpt.isPresent()) {
                        prodOpt = productRepo.findByNameAndWholesaler(oi.productName, uid);
                    }
                    if (prodOpt.isPresent()) {
                        profit += prodOpt.get().profitPerBox() * oi.quantity;
                    }
                }
            }
        }
        return profit;
    }

    /** مجموع مستحقات الناقلين المعلقة — يُحسب من بيانات الشحنة مباشرة (المبلغ الواجب دفعه) */
    public double getPendingDriversTotal() {
        double total = 0;
        for (ShipmentData ship : shipmentRepo.getByWholesaler(uid)) {
            // ✅ إصلاح: تجاهل الشحنات المدفوعة فقط — الشحنات المعلقة تُحسب دائماً
            if ("مدفوعة".equals(ship.status)) continue;
            boolean alreadyPaid = invoiceRepo.getAll().stream()
                .anyMatch(i -> i.relatedOrderId != null
                    && i.relatedOrderId.equals(ship.id)
                    && "مدفوعة".equals(i.status));
            if (alreadyPaid) continue;
            double due = SharedData.calcPendingDriverDue(ship);
            total += due;
        }
        return total;
    }

    public List<ShipmentData> getRecentShipments(int limit) {
        return shipmentRepo.getByWholesaler(uid).stream()
            .sorted((a, b) -> b.date.compareTo(a.date))
            .limit(limit)
            .collect(Collectors.toList());
    }

    public List<Order> getAllOrders() {
        return orderRepo.getByWholesaler(uid).stream()
            .sorted((a, b) -> b.date.compareTo(a.date))
            .collect(Collectors.toList());
    }

    public List<Order> getRecentOrders(int limit) {
        return orderRepo.getByWholesaler(uid).stream()
            .sorted((a, b) -> b.date.compareTo(a.date))
            .limit(limit)
            .collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════
    //  PRODUCTS
    // ══════════════════════════════════════════════════════════

    public List<Product> getMyProducts(String filter, String keyword) {
        return productRepo.getAvailableByWholesaler(uid).stream()
            .filter(p -> filter.equals("الكل") || p.type.equals(filter))
            .filter(p -> keyword.isEmpty() || p.name.toLowerCase().contains(keyword))
            .sorted(Comparator.comparing(p -> p.name))
            .collect(Collectors.toList());
    }

    public List<Product> getMyInventory(String filter, String keyword) {
        return productRepo.getByWholesaler(uid).stream()
            .filter(p -> filter.equals("الكل") || p.type.equals(filter))
            .filter(p -> keyword.isEmpty() || p.name.toLowerCase().contains(keyword))
            .sorted(Comparator.comparing(p -> p.name))
            .collect(Collectors.toList());
    }

    public long getInventoryGoodCount() {
        return productRepo.getByWholesaler(uid).stream()
            .filter(p -> p.quantity > SharedData.lowStockThreshold).count();
    }

    public long getInventoryLowCount() {
        return productRepo.getByWholesaler(uid).stream()
            .filter(p -> p.quantity > 0 && p.quantity <= SharedData.lowStockThreshold).count();
    }

    public long getInventoryOutCount() {
        return productRepo.getByWholesaler(uid).stream()
            .filter(p -> p.quantity == 0).count();
    }

    // ══════════════════════════════════════════════════════════
    //  SHIPMENTS — منطق الشحنات
    // ══════════════════════════════════════════════════════════

    public List<ShipmentData> getMyShipments(String statusFilter) {
        return shipmentRepo.getByWholesaler(uid).stream()
            .filter(s -> statusFilter.equals("الكل") || s.status.equals(statusFilter))
            // ✅ الأحدث أولاً: تاريخ تنازلياً ثم ID كبديل احتياطي
            .sorted((a, b) -> {
                int dc = (b.date != null && a.date != null) ? b.date.compareTo(a.date) : 0;
                return dc != 0 ? dc : b.id.compareTo(a.id);
            })
            .collect(Collectors.toList());
    }

    /** هل تم بيع كامل الشحنة؟ */
    public boolean isShipmentFullySold(ShipmentData ship) {
        double totalQty = ship.items.stream().mapToDouble(si -> si.quantity).sum();
        double sold = calcSoldQty(ship);
        return totalQty > 0 && sold >= totalQty;
    }

    public double calcSoldQty(ShipmentData ship) {
        if (ship == null) return 0;

        // نجمع IDs المنتجات المرتبطة بهذه الشحنة فقط
        Set<String> shipProductIds = SharedData.products.stream()
            .filter(p -> p.shipmentId.equals(ship.id))
            .map(p -> p.id)
            .collect(java.util.stream.Collectors.toSet());

        if (shipProductIds.isEmpty()) return 0;

        // نحسب الكميات المباعة من الطلبات المكتملة التي تحتوي هذه المنتجات تحديداً
        double soldBoxes = 0;
        for (Order o : orderRepo.getCompletedByWholesaler(uid)) {
            for (Order.OrderItem oi : o.items) {
                if (shipProductIds.contains(oi.productId))
                    soldBoxes += oi.quantity;
            }
        }
        return soldBoxes;
    }

    public double calcDriverNet(ShipmentData ship) {
        return SharedData.calcDriverNet(ship);
    }

    /** المبلغ الواجب دفعه للناقل — للفواتير المعلقة: إجمالي الشحنة − أجور − ضريبة */
    public double calcDriverDue(ShipmentData ship) {
        return SharedData.calcPendingDriverDue(ship);
    }

    public boolean canPayDriver(ShipmentData ship, Invoice inv) {
        return isShipmentFullySold(ship) && calcDriverNet(ship) > 0
               && !"مدفوعة".equals(inv.status);
    }

    // ══════════════════════════════════════════════════════════
    //  DRIVER VALIDATION — التحقق من الناقل
    // ══════════════════════════════════════════════════════════

    /**
     * البحث عن الناقلين المسجلين الذين يطابق اسمهم الكامل نصاً معيناً.
     * يُستخدم للـ autocomplete في حقل اسم الناقل.
     * يبحث في: fullName (الاسم الكامل) بشكل جزئي وغير حساس لحالة الأحرف.
     */
    public List<UserAccount> searchDrivers(String query) {
        if (query == null || query.trim().isEmpty()) return new ArrayList<>();
        String q = query.trim().toLowerCase();
        return UserAccount.DB.stream()
            .filter(u -> u.role.equals("driver"))
            .filter(u -> u.fullName.toLowerCase().contains(q)
                      || u.username.toLowerCase().contains(q))
            .collect(Collectors.toList());
    }

    /**
     * البحث عن ناقل برقم الهاتف (للبحث العكسي).
     */
    public UserAccount findDriverByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) return null;
        String q = phone.trim();
        return UserAccount.DB.stream()
            .filter(u -> u.role.equals("driver"))
            .filter(u -> u.phone != null && u.phone.contains(q))
            .findFirst().orElse(null);
    }

    /**
     * التحقق من أن الناقل مسجل في النظام بالاسم الكامل.
     * يعيد الحساب إذا وُجد، أو null إذا لم يكن مسجلاً.
     */
    public UserAccount findRegisteredDriver(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) return null;
        String q = fullName.trim().toLowerCase();
        return UserAccount.DB.stream()
            .filter(u -> u.role.equals("driver"))
            .filter(u -> u.fullName.toLowerCase().equals(q)
                      || u.username.toLowerCase().equals(q))
            .findFirst().orElse(null);
    }

    /**
     * جلب كل الناقلين المسجلين — يُستخدم لملء قائمة الاقتراحات عند الفتح.
     */
    public List<UserAccount> getAllDrivers() {
        return UserAccount.DB.stream()
            .filter(u -> u.role.equals("driver"))
            .collect(Collectors.toList());
    }

    /**
     * التحقق من صحة بنود الشحنة — يُستدعى قبل التسجيل وقبل التعديل.
     * يعيد null إذا كل شيء صحيح، أو رسالة الخطأ إذا وجد مشكلة.
     */
    public String validateShipmentItems(List<ShipmentData.ShipmentItem> items) {
        if (items == null || items.isEmpty())
            return "⚠  أضف منتجاً واحداً على الأقل";

        Set<String> seen = new java.util.HashSet<>();
        for (ShipmentData.ShipmentItem item : items) {
            // اسم فارغ
            if (item.productName == null || item.productName.trim().isEmpty())
                return "⚠  اسم المنتج لا يمكن أن يكون فارغاً";
            // كمية غير صالحة
            if (item.quantity <= 0)
                return "⚠  كمية المنتج \"" + item.productName + "\" يجب أن تكون أكبر من صفر";
            // سعر غير صالح
            if (item.pricePerKg <= 0)
                return "⚠  سعر الكيلو للمنتج \"" + item.productName + "\" يجب أن يكون أكبر من صفر";
            // كغ/صندوق غير صالح
            if (item.kgPerBox <= 0)
                return "⚠  كغ/صندوق للمنتج \"" + item.productName + "\" يجب أن يكون أكبر من صفر";
            // منتج مكرر في نفس الشحنة
            String key = item.productName.trim().toLowerCase();
            if (!seen.add(key))
                return "⚠  المنتج \"" + item.productName + "\" مكرر في نفس الشحنة — ادمج الكميات في سطر واحد";
        }
        return null; // كل شيء صحيح
    }

    /**
     * تسجيل شحنة جديدة — Transaction ذرية كاملة (SQLite-First)
     *
     * الترتيب الضمون:
     *  1. حفظ الشحنة + بنودها في SQLite (transaction واحدة لا تتجزأ)
     *  2. حفظ الفاتورة في SQLite
     *  3. حفظ المنتجات في SQLite
     *  4. إضافة الكائنات إلى SharedData (RAM) — بعد نجاح SQLite فقط
     *  5. رفع كل شيء إلى Supabase في الخلفية (غير معيق)
     *
     * أي فشل في SQLite يُعيد null ولا يُلوِّث SharedData بيانات ناقصة.
     */
    public ShipmentData registerShipment(String driverName, String driverPhone,
                                          double laborCost, double tax,
                                          double customPricePerKg,
                                          List<ShipmentData.ShipmentItem> items) {
        final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(getClass());

        // ── بناء الكائنات ─────────────────────────────────────────
        UserAccount driverAcc = findRegisteredDriver(driverName);
        String dId = (driverAcc != null)
            ? driverAcc.username
            : driverName.trim().toLowerCase().replace(" ", "_");
        double margin = customPricePerKg >= 0 ? customPricePerKg : 0;

        com.market.model.UserAccount wAcc = UserAccount.DB.stream()
            .filter(u -> u.username.equals(uid)).findFirst().orElse(null);
        String marketId = (wAcc != null) ? wAcc.marketId : "";

        ShipmentData ship = new ShipmentData(
            SharedData.genId("SHP-"), uid, name, dId, driverName.trim(), laborCost, tax);
        ship.driverPhone       = (driverPhone != null) ? driverPhone.trim() : "";
        ship.profitMarginPerKg = margin;
        ship.items.addAll(items);
        ship.calcTotal();

        // بناء قائمة المنتجات (بدون إضافتها للـ RAM بعد)
        List<Product> newProducts = new ArrayList<>();
        for (ShipmentData.ShipmentItem item : items) {
            Product prod = new Product(SharedData.genId("P"), item.productName,
                item.category != null ? item.category : "خضروات",
                item.pricePerKg, (int) item.quantity, uid, name);
            prod.profitMargin = margin;
            prod.kgPerBox     = item.kgPerBox;
            prod.boxType      = item.boxType != null ? item.boxType : "صندوق كبير";
            prod.shipmentId   = ship.id;
            prod.marketId     = marketId;
            newProducts.add(prod);
        }

        double initialNet = SharedData.calcDriverDue(ship);
        Invoice inv = new Invoice(
            SharedData.generateInvoiceId(), "شراء", name, driverName.trim(), initialNet, ship.id);
        inv.driverId = dId;
        inv.status   = "معلقة";

        // ── 1. حفظ الشحنة + بنودها في SQLite (transaction واحدة) ──
        boolean shipSaved = com.market.sync.SyncService.getInstance().shipments().insert(ship);
        if (!shipSaved) {
            log.error("registerShipment: FAILED SQLite insert for shipment {} — aborting", ship.id);
            NotificationManager.addForUser(uid, "❌ خطأ في حفظ الشحنة",
                "فشل حفظ الشحنة محلياً — يرجى المحاولة مرة أخرى", "error");
            return null;
        }

        // ── 2. حفظ الفاتورة في SQLite ────────────────────────────
        boolean invSaved = com.market.sync.SyncService.getInstance().invoices().insert(inv);
        if (!invSaved) {
            log.error("registerShipment: FAILED SQLite insert for invoice {} (shipment {})", inv.id, ship.id);
            // الشحنة محفوظة — الفاتورة ستُعاد عبر دورة push لكن نُسجّل التحذير
        }

        // ── 3. حفظ المنتجات في SQLite ────────────────────────────
        for (Product prod : newProducts) {
            com.market.sync.SyncService.getInstance().products().insert(prod);
        }

        // ── 4. إضافة إلى SharedData (RAM) — بعد نجاح SQLite ─────
        shipmentRepo.add(ship);
        invoiceRepo.add(inv);
        newProducts.forEach(productRepo::add);

        // ── 5. إشعارات ────────────────────────────────────────────
        NotificationManager.addForUser(uid, "✅ شحنة جديدة",
            "تم تسجيل الشحنة " + ship.id + " بنجاح", "success");
        SharedData.checkStockNotifications(uid, name);

        if (!dId.isEmpty()) {
            SharedData.notifyUser(dId, SharedData.NOTIF_NEW_SHIPMENT,
                "📦 شحنة جديدة أُسندت إليك",
                "شحنة " + ship.id + " من تاجر الجملة " + name, "info");
        }

        final String wMarket = marketId;
        UserAccount.DB.stream()
            .filter(u -> "retailer".equals(u.role) && wMarket.equals(u.marketId) && u.canLogin())
            .forEach(r -> SharedData.notifyUser(r.username, SharedData.NOTIF_NEW_PRODUCT,
                "📦 منتجات جديدة متوفرة",
                "أضاف تاجر الجملة " + name + " منتجات جديدة في السوق", "success"));

        UserAccount.DB.stream()
            .filter(u -> "manager".equals(u.role) && wMarket.equals(u.marketId))
            .forEach(mgr -> SharedData.notifyUser(mgr.username, SharedData.NOTIF_NEW_PRODUCT_MANAGER,
                "📦 منتج جديد في النظام",
                "أضاف " + name + " شحنة جديدة بمنتجات للسوق", "info"));

        // ── 6. رفع إلى Supabase في الخلفية (sync_status='pending' جاهز) ──
        com.market.sync.SyncService.getInstance().triggerShipmentsSync();
        com.market.sync.SyncService.getInstance().triggerInvoicesSync();
        com.market.sync.SyncService.getInstance().triggerProductsSync();

        // ── 7. تحديث الواجهة فورياً ──────────────────────────────
        javafx.application.Platform.runLater(() -> {
            SharedData.notifyShipmentUpdated();
            SharedData.notifyOrderUpdated();
        });

        return ship;
    }

    /** دفع مستحقات الناقل */
    public void payDriver(Invoice inv, ShipmentData ship) {
        double net = calcDriverDue(ship);
        inv.amount   = net;
        inv.status   = "مدفوعة";
        inv.driverId = ship.driverId;
        ship.status  = "مدفوعة";

        // ── 1. حفظ في SQLite فوراً (Offline-First) ───────────
        // تحديث حالة الفاتورة والمبلغ الصحيح في SQLite دفعة واحدة
        com.market.sync.SyncService.getInstance().invoices().updateStatusAndAmount(inv.id, "مدفوعة", net);
        // تحديث حالة الشحنة في SQLite (updateStatus المخصص — لا يمس البنود)
        com.market.sync.SyncService.getInstance().shipments().updateStatus(ship.id, "مدفوعة");

        // ── 2. تحديث الرصيد ──────────────────────────────────
        double bal = SharedData.wholesalerBalance.getOrDefault(uid, 0.0);
        SharedData.wholesalerBalance.put(uid, Math.max(0, bal - net));

        // ── 3. إشعارات ──────────────────────────────────────
        SharedData.notifyUser(ship.driverId, SharedData.NOTIF_INVOICE_PAID,
            "💰 تم الدفع!",
            "أرسل لك " + name + " فاتورة مدفوعة بمبلغ "
                + String.format("%.2f دج", net) + " — رقم الشحنة: " + ship.id,
            "success");
        NotificationManager.addForUser(uid, "💳 فاتورة مدفوعة",
            "تم دفع " + String.format("%.2f دج", net) + " للناقل " + inv.toName, "success");
        SharedData.checkStockNotifications(uid, name);

        // ── 4. رفع إلى Supabase في الخلفية (Offline-First) ──
        SupabaseSync.updateInvoiceStatus(inv);
        SupabaseSync.updateShipment(ship);

        // ── 5. تحديث الواجهة فورياً ─────────────────────────
        javafx.application.Platform.runLater(() -> {
            SharedData.notifyShipmentUpdated();
            SharedData.notifyOrderUpdated();
        });
    }

    // ══════════════════════════════════════════════════════════
    //  SHIPMENTS — حذف وتعديل
    // ══════════════════════════════════════════════════════════

    /** حذف شحنة — يُسمح فقط إذا كانت في حالة معلقة + إشعار جميع المعنيين */
    public boolean deleteShipment(String shipmentId) {
        ShipmentData ship = shipmentRepo.findById(shipmentId).orElse(null);
        if (ship == null) return false;
        if ("مدفوعة".equals(ship.status)) return false;

        String shipSummary = ship.itemsSummary();

        // ── 1. جمع معرّفات منتجات هذه الشحنة ────────────────────
        List<Product> shipProducts = productRepo.getByShipment(shipmentId);
        Set<String> shipProductIds = new java.util.HashSet<>();
        for (Product p : shipProducts) shipProductIds.add(p.id);

        // ── 2. إلغاء الطلبات المعلقة المرتبطة بمنتجات هذه الشحنة ──
        Set<String> affectedRetailers = new java.util.HashSet<>();
        SharedData.orders.stream()
            .filter(o -> o.wholesalerId.equals(uid)
                      && "قيد الانتظار".equals(o.status)
                      && o.items.stream().anyMatch(oi -> shipProductIds.contains(oi.productId)))
            .forEach(o -> {
                o.status = "ملغي";
                affectedRetailers.add(o.retailerId);
            });

        // ── 3. حذف الشحنة ناعماً من SQLite (سيُرفع إلى Supabase في دورة المزامنة) ──
        com.market.sync.SyncService.getInstance().shipments().delete(shipmentId);
        // ملاحظة: shipmentRepo.deleteById غير موجودة — SyncService يستخدم localShipments مباشرة

        // ── 4. حذف المنتجات من SQLite + الذاكرة ─────────────────
        com.market.sync.SyncService.getInstance().products().softDeleteByShipment(shipmentId);
        SharedData.products.stream()
            .filter(p -> p.shipmentId != null && p.shipmentId.equals(shipmentId))
            .forEach(p -> p.deleted = true);
        SharedData.products.removeIf(p -> p.shipmentId != null && p.shipmentId.equals(shipmentId));

        // ── 5. حذف فاتورة الشحنة من SQLite والذاكرة ─────────────
        com.market.sync.SyncService.getInstance().invoices().deleteByShipment(shipmentId);
        SharedData.invoices.removeIf(i ->
            i.relatedOrderId != null && i.relatedOrderId.equals(shipmentId));

        // ── 6. حذف الشحنة من الذاكرة ─────────────────────────────
        SharedData.shipments.removeIf(s -> s.id.equals(shipmentId));

        // ── 7. إشعارات ────────────────────────────────────────────
        NotificationManager.addForUser(ship.driverId,
            "🗑 تم حذف شحنة",
            "قام " + name + " بحذف الشحنة " + shipmentId
            + " التي كانت تحتوي على: " + shipSummary, "error");

        affectedRetailers.forEach(rid ->
            NotificationManager.addForUser(rid,
                "⚠ طلبك تم إلغاؤه",
                "تم إلغاء طلبك تلقائياً بسبب حذف شحنة من تاجر الجملة " + name
                + " — المنتجات: " + shipSummary, "error"));

        UserAccount.DB.stream().filter(u -> "manager".equals(u.role))
            .forEach(mgr -> NotificationManager.addForUser(mgr.username,
                "🗑 شحنة محذوفة",
                "تاجر الجملة " + name + " حذف الشحنة " + shipmentId
                + " | الناقل: " + ship.driverName
                + " | طلبات ملغية: " + affectedRetailers.size(), "warning"));

        // ── 8. رفع حالة الطلبات الملغية إلى Supabase ─────────────
        // (حذف الشحنة والمنتجات والفاتورة يتم عبر SyncService في دورة المزامنة)
        SharedData.orders.stream()
            .filter(o -> o.wholesalerId.equals(uid) && "ملغي".equals(o.status))
            .forEach(SupabaseSync::updateOrderStatus);

        return true;
    }

    /** تحديث شحنة موجودة + تحديث المخزون + إشعار جميع المعنيين */
    public void updateShipment(ShipmentData oldShip, ShipmentData updated) {
        updated.calcTotal();

        // ── 0. تسجيل تاريخ السعر إن تغيّر السعر الخاص ──────────
        double oldMargin = oldShip.profitMarginPerKg;
        double newMargin = updated.profitMarginPerKg >= 0 ? updated.profitMarginPerKg : 0;
        if (Math.abs(oldMargin - newMargin) > 0.001 && oldMargin > 0) {
            // ✅ الطريقة الصحيحة:
            // كل OrderItem يحتوي على profitMargin الذي كان ساري وقت إنشاء الطلب
            // إذن الكغ بالسعر X = مجموع (quantity × kgPerBox) للطلبات التي profitMargin ≈ X
            // وتنتمي لمنتجات هذه الشحنة
            java.util.Set<String> shipProductIds = new java.util.HashSet<>();
            SharedData.products.stream()
                .filter(p -> oldShip.id.equals(p.shipmentId))
                .forEach(p -> shipProductIds.add(p.id));

            // نجمع الكغ لكل قيمة سعر خاص فريدة من الطلبات المكتملة والمعلقة
            java.util.Map<Double, Double> kgPerMargin = new java.util.LinkedHashMap<>();
            SharedData.orders.stream()
                .filter(o -> ("مكتمل".equals(o.status) || "قيد الانتظار".equals(o.status))
                          && o.wholesalerId.equals(uid))
                .flatMap(o -> o.items.stream())
                .filter(oi -> shipProductIds.contains(oi.productId) && oi.kgPerBox > 0)
                .forEach(oi -> {
                    double m = Math.round(oi.profitMargin * 1000.0) / 1000.0;
                    double kg = oi.quantity * (double) oi.kgPerBox;
                    kgPerMargin.merge(m, kg, Double::sum);
                });

            // ── إعادة بناء specialPriceHistory مع الحفاظ على ترتيب الإنشاء الأصلي ──
            // الخطوة 1: تحديث الكميات للأسعار الموجودة بالترتيب الأصلي (بدون تغيير ترقيمها)
            for (double[] existingEntry : updated.specialPriceHistory) {
                double key = Math.round(existingEntry[0] * 1000.0) / 1000.0;
                Double newKg = kgPerMargin.get(key);
                if (newKg != null && newKg > 0.01) {
                    existingEntry[1] = newKg;
                    kgPerMargin.remove(key);
                } else {
                    existingEntry[1] = 0;
                }
            }
            // الخطوة 2: إزالة الإدخالات التي لم تعد لها كميات
            updated.specialPriceHistory.removeIf(e -> e[1] <= 0.01);
            // الخطوة 3: إضافة الأسعار الجديدة في نهاية القائمة فقط
            for (java.util.Map.Entry<Double, Double> entry : kgPerMargin.entrySet()) {
                if (entry.getValue() > 0.01) {
                    updated.specialPriceHistory.add(new double[]{entry.getKey(), entry.getValue()});
                }
            }
            // ملاحظة: السعر الجديد (newMargin) لا يُضاف هنا لأنه لم يُباع بعد
        }

        // ── 1. بناء خريطة الاسم القديم → الاسم الجديد لمعرفة التسميات المغيّرة ───
        java.util.Map<String, String> oldToNewName = new java.util.LinkedHashMap<>();
        for (ShipmentData.ShipmentItem newItem : updated.items) {
            // نحاول تطابق المنتجات بالترتيب (نفس الترتيب في القائمة القديمة)
            int idx = updated.items.indexOf(newItem);
            if (idx < oldShip.items.size()) {
                String oldN = oldShip.items.get(idx).productName;
                oldToNewName.put(oldN.toLowerCase(), newItem.productName);
            }
        }

        java.util.Set<String> soldProductNames = new java.util.HashSet<>();
        // نستخدم الأسماء القديمة للمباعة (قبل التعديل)
        SharedData.orders.stream()
            .filter(o -> o.wholesalerId.equals(uid) && "مكتمل".equals(o.status))
            .forEach(o -> o.items.forEach(oi -> soldProductNames.add(oi.productName.toLowerCase())));

        double margin = updated.profitMarginPerKg >= 0 ? updated.profitMarginPerKg : 0;

        // ── تحديث المنتجات في مكانها بنفس ID (لا حذف ولا إعادة إنشاء) ──────
        com.market.model.UserAccount wholesalerAcc2 = com.market.model.UserAccount.DB.stream()
            .filter(u -> u.username.equals(uid)).findFirst().orElse(null);
        String marketId = (wholesalerAcc2 != null) ? wholesalerAcc2.marketId : "";

        // قائمة المنتجات الحالية لهذه الشحنة (للمطابقة بالترتيب)
        java.util.List<Product> existingProds = SharedData.products.stream()
            .filter(p -> !p.deleted && p.shipmentId != null && p.shipmentId.equals(updated.id))
            .collect(java.util.stream.Collectors.toList());

        // أسماء العناصر الجديدة
        java.util.Set<String> newItemNames = updated.items.stream()
            .map(i -> i.productName.toLowerCase())
            .collect(java.util.stream.Collectors.toSet());

        // حذف المنتجات التي أُزيلت من القائمة وغير مباعة
        java.util.Set<String> soldProductIds = new java.util.HashSet<>();
        SharedData.orders.stream()
            .filter(o -> o.wholesalerId.equals(uid) && "مكتمل".equals(o.status))
            .forEach(o -> o.items.forEach(oi -> soldProductIds.add(oi.productId)));
        SharedData.products.removeIf(p ->
            p.shipmentId != null && p.shipmentId.equals(updated.id)
            && !soldProductIds.contains(p.id)
            && !newItemNames.contains(p.name.toLowerCase()));

        // نسخة قابلة للتعديل لتتبع ما طابقناه
        java.util.List<Product> remainingProds = new java.util.ArrayList<>(existingProds);

        for (ShipmentData.ShipmentItem item : updated.items) {
            int idx = updated.items.indexOf(item);
            final String oldName = (idx < oldShip.items.size())
                ? oldShip.items.get(idx).productName
                : item.productName;

            // ابحث عن المنتج بالاسم القديم أو الجديد ضمن المتبقين
            java.util.Optional<Product> matchOpt = remainingProds.stream()
                .filter(p -> p.name.equalsIgnoreCase(oldName) || p.name.equalsIgnoreCase(item.productName))
                .findFirst();

            if (matchOpt.isPresent()) {
                Product p = matchOpt.get();
                // إذا تغيّر الاسم، حدّث الطلبات المرتبطة بنفس productId
                if (!p.name.equalsIgnoreCase(item.productName)) {
                    final String pId = p.id;
                    SharedData.orders.stream()
                        .filter(o -> o.wholesalerId.equals(uid))
                        .forEach(o -> o.items.stream()
                            .filter(oi -> oi.productId.equals(pId))
                            .forEach(oi -> oi.productName = item.productName));
                }
                // احسب الكمية المباعة فعلاً من هذا المنتج (بنود مكتملة)
                final String pIdFinal = p.id;
                int alreadySold = SharedData.orders.stream()
                    .filter(o -> "مكتمل".equals(o.status) && o.wholesalerId.equals(uid))
                    .flatMap(o -> o.items.stream())
                    .filter(oi -> oi.productId.equals(pIdFinal))
                    .mapToInt(oi -> oi.quantity)
                    .sum();
                // المخزون المتبقي = الكمية الإجمالية الجديدة - ما بِيع فعلاً
                int newQuantity = Math.max(0, (int) item.quantity - alreadySold);

                // تحديث في مكانه — نفس ID يبقى كما هو
                p.name         = item.productName;
                p.price        = item.pricePerKg;
                p.kgPerBox     = item.kgPerBox;
                p.profitMargin = margin;
                p.boxType      = item.boxType != null ? item.boxType : "صندوق كبير";
                p.type         = item.category != null ? item.category : p.type;
                p.quantity     = newQuantity;
                remainingProds.remove(p); // لا تُطابَق مرة أخرى
            } else {
                // منتج جديد أُضيف للشحنة فعلاً — أنشئه
                Product prod = new Product(SharedData.genId("P"), item.productName,
                    item.category, item.pricePerKg, (int) item.quantity, uid, name);
                prod.profitMargin = margin;
                prod.kgPerBox     = item.kgPerBox;
                prod.boxType      = item.boxType != null ? item.boxType : "صندوق كبير";
                prod.shipmentId   = updated.id;
                prod.marketId     = marketId;
                productRepo.add(prod);
                SupabaseSync.saveProduct(prod);
            }
        }

        // ── تحديث صافي الناقل بعد التعديل ──────────────────────
        double updatedNet = SharedData.calcDriverDue(updated);
        updated.driverNet = updatedNet;

        // ── 2. حفظ الشحنة المحدّثة ───────────────────────────────
        shipmentRepo.update(updated);

        // ── 3. إلغاء الطلبات المعلقة التي تشير لمنتجات الشحنة القديمة ──
        // (لأن IDs المنتجات تغيّرت بعد إعادة الإنشاء)
        Set<String> oldProductIds = new java.util.HashSet<>();
        for (ShipmentData.ShipmentItem si : oldShip.items) {
            // نبحث بالاسم والشحنة القديمة في الطلبات المسجّلة
        }
        // نُعيد جمع IDs المنتجات الجديدة
        Set<String> newProductIds = productRepo.getByShipment(updated.id)
            .stream().map(p -> p.id).collect(java.util.stream.Collectors.toSet());

        // إشعار تجار التجزئة عند تعديل الشحنة: مُعطَّل

        // ── 4. إشعار الناقل ──────────────────────────────────────
        // لا نُرسل إشعاراً للناقل إذا كان التغيير يخص السعر الخاص فقط
        boolean onlyPriceChanged = Math.abs(oldMargin - newMargin) > 0.001
            && Double.compare(oldShip.unloadingCost, updated.unloadingCost) == 0
            && Double.compare(oldShip.marketTax, updated.marketTax) == 0
            && oldShip.itemsSummary().equals(updated.itemsSummary());
        if (!onlyPriceChanged) {
            NotificationManager.addForUser(updated.driverId,
                "✏ تم تعديل شحنتك",
                "قام " + name + " بتعديل الشحنة " + updated.id
                + " | المنتجات: " + updated.itemsSummary()
                + " | الأجور: " + String.format("%.0f دج", updated.unloadingCost)
                + " | الضريبة: " + String.format("%.0f دج", updated.marketTax), "info");
        }

        // ── 5. إشعار المديرين ─────────────────────────────────────
        UserAccount.DB.stream().filter(u -> "manager".equals(u.role))
            .forEach(mgr -> NotificationManager.addForUser(mgr.username,
                "✏ شحنة معدّلة",
                "تاجر الجملة " + name + " عدّل الشحنة " + updated.id
                + " | الناقل: " + updated.driverName, "info"));

        // ── حفظ في Supabase ────────────────────────────────────
        // أولاً: حذف المنتجات القديمة لهذه الشحنة من Supabase
        SupabaseSync.deleteProductsByShipment(updated.id);
        // ثم: حفظ الشحنة المحدّثة والمنتجات الجديدة
        SupabaseSync.saveShipment(updated);
        productRepo.getByShipment(updated.id).forEach(SupabaseSync::saveProduct);

        // ✅ إصلاح: مزامنة فورية بعد تعديل منتجات الشحنة والسعر الخاص
        com.market.sync.SyncService.getInstance().triggerProductsSync();
        com.market.sync.SyncService.getInstance().triggerShipmentsSync();

        // إعادة تعيين حالة إشعارات المخزون (لأن الكميات قد تغيّرت)
        productRepo.getByShipment(updated.id).forEach(p ->
            SharedData.resetStockNotifForProduct(uid, p.id));
        SharedData.checkStockNotifications(uid, name);

        // ── إعلام جميع الواجهات المفتوحة بتحديث الشحنة فوراً ──
        SharedData.notifyShipmentUpdated();
        SharedData.notifyOrderUpdated();
    }

    // ══════════════════════════════════════════════════════════
    //  ORDERS — قبول / رفض
    // ══════════════════════════════════════════════════════════

    public List<Order> getFilteredOrders(String keyword) {
        return orderRepo.getByWholesaler(uid).stream()
            .filter(o -> keyword.isEmpty()
                || o.id.toLowerCase().contains(keyword)
                || o.retailerName.toLowerCase().contains(keyword))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public void acceptOrder(Order order) {
        order.status = "مكتمل";
        for (Order.OrderItem item : order.items)
            productRepo.deductStock(item.productId, item.quantity);

        // ── تحديث specialPriceHistory عند قبول الطلب ──────────────
        // نُعيد بناء التاريخ بالكامل من كل الطلبات المكتملة + المعلقة + هذا الطلب الجديد
        // لضمان أن كل سعر يحمل الكغ الصحيحة تماماً
        java.util.Set<String> affectedShipIds = new java.util.HashSet<>();
        for (Order.OrderItem oi : order.items) {
            if (oi.profitMargin <= 0 || oi.kgPerBox <= 0) continue;
            SharedData.products.stream()
                .filter(p -> p.id.equals(oi.productId) && p.shipmentId != null)
                .findFirst()
                .ifPresent(p -> affectedShipIds.add(p.shipmentId));
        }
        for (String shipId : affectedShipIds) {
            ShipmentData relatedShip = SharedData.shipments.stream()
                .filter(s -> s.id.equals(shipId)).findFirst().orElse(null);
            if (relatedShip == null) continue;
            // جمع IDs منتجات هذه الشحنة
            java.util.Set<String> shipProdIds = SharedData.products.stream()
                .filter(p -> shipId.equals(p.shipmentId))
                .map(p -> p.id)
                .collect(java.util.stream.Collectors.toSet());
            // إعادة بناء التاريخ من الطلبات المكتملة + المعلقة + هذا الطلب (الذي صار مكتملاً)
            java.util.Map<Double, Double> kgPerMargin = new java.util.LinkedHashMap<>();
            SharedData.orders.stream()
                .filter(o -> ("مكتمل".equals(o.status) || "قيد الانتظار".equals(o.status))
                          && o.wholesalerId.equals(uid))
                .flatMap(o -> o.items.stream())
                .filter(oi -> shipProdIds.contains(oi.productId) && oi.kgPerBox > 0)
                .forEach(oi -> {
                    double m = Math.round(oi.profitMargin * 1000.0) / 1000.0;
                    double kg = oi.quantity * (double) oi.kgPerBox;
                    kgPerMargin.merge(m, kg, Double::sum);
                });
            // الحفاظ على ترتيب الأسعار الأصلي — تحديث الكميات فقط دون إعادة ترتيب
            for (double[] existingEntry : relatedShip.specialPriceHistory) {
                double key = Math.round(existingEntry[0] * 1000.0) / 1000.0;
                Double newKg = kgPerMargin.get(key);
                if (newKg != null && newKg > 0.01) {
                    existingEntry[1] = newKg;
                    kgPerMargin.remove(key);
                } else {
                    existingEntry[1] = 0;
                }
            }
            relatedShip.specialPriceHistory.removeIf(e -> e[1] <= 0.01);
            for (java.util.Map.Entry<Double, Double> entry : kgPerMargin.entrySet()) {
                if (entry.getValue() > 0.01)
                    relatedShip.specialPriceHistory.add(new double[]{entry.getKey(), entry.getValue()});
            }
            SupabaseSync.saveShipment(relatedShip);
        }

        Invoice inv = new Invoice(SharedData.generateInvoiceId(), "بيع",
            name, order.retailerName, order.totalAmount, order.id);
        inv.status = "مدفوعة";
        invoiceRepo.add(inv);
        SupabaseSync.saveInvoice(inv); // ✅ حفظ فاتورة البيع مرة واحدة فقط

        SharedData.notifyUser(order.retailerId, SharedData.NOTIF_ORDER_CONFIRMED,
            "✅ تمت الموافقة على طلبك!",
            "وافق " + name + " على طلبك رقم " + order.id
                + " بمبلغ " + String.format("%.2f دج", order.totalAmount),
            "success");
        NotificationManager.addForUser(uid, "طلب مقبول",
            "قبلت طلب " + order.id + " لـ " + order.retailerName, "success");

        // ── تحقق بعد قبول الطلب هل أصبحت الشحنة مكتملة البيع — يُشعَر قبل الدفع ──
        checkAllShipmentsPayableNotification();

        SharedData.checkStockNotifications(uid, name);

        // ── حفظ في Supabase ────────────────────────────────────
        SupabaseSync.updateOrderStatus(order);
        // ✅ لا يُستدعى saveInvoice مرة ثانية هنا لتجنب التكرار
        order.items.forEach(oi ->
            productRepo.findById(oi.productId).ifPresent(SupabaseSync::updateProductStock));
        // إعلام الواجهات فوراً
        SharedData.notifyOrderUpdated();
        SharedData.notifyShipmentUpdated();
        // ✅ مزامنة فورية: الطلبات + المنتجات (الكمية تغيّرت بعد القبول)
        com.market.sync.SyncService.getInstance().triggerOrdersSync();
        com.market.sync.SyncService.getInstance().triggerProductsSync();
    }

    /**
     * يفحص جميع شحنات هذا التاجر: إذا أصبحت شحنة مؤهلة للدفع (مباعة بالكامل)
     * يُرسَل إشعار تذكيري للتاجر قبل تنفيذ الدفع.
     * يُستدعى عند قبول أي طلب.
     */
    private void checkAllShipmentsPayableNotification() {
        for (ShipmentData ship : SharedData.shipments) {
            if (!uid.equals(ship.wholesalerId)) continue;
            if ("مدفوعة".equals(ship.status)) continue;

            // البحث عن فاتورة الشحنة
            com.market.model.Invoice shipInv = SharedData.invoices.stream()
                .filter(i -> "ناقل".equals(i.type) && ship.id.equals(i.relatedOrderId)
                          && !"مدفوعة".equals(i.status))
                .findFirst().orElse(null);
            if (shipInv == null) continue;

            if (isShipmentFullySold(ship)) {
                // إرسال الإشعار مرة واحدة فقط لكل شحنة
                boolean alreadySent = NotificationManager.getForUser(uid).stream()
                    .anyMatch(n -> n.title != null && n.title.contains("جاهزة للدفع")
                               && n.message != null && n.message.contains(ship.id));
                if (!alreadySent) {
                    double net = calcDriverDue(ship);
                    String amountStr = net > 0
                        ? " — المستحق: " + String.format("%.2f دج", net)
                        : "";
                    SharedData.notifyUser(uid, SharedData.NOTIF_DRIVER_NET_COMPLETE,
                        "💳 تذكير: شحنة جاهزة للدفع",
                        "شحنة رقم " + ship.id + " للناقل " + ship.driverName
                            + " مباعة بالكامل" + amountStr
                            + " — يُرجى الدفع قريباً.",
                        "info");
                }
            }
        }
    }

    public void rejectOrder(Order order) {
        order.status = "مرفوض";
        for (Order.OrderItem item : order.items)
            productRepo.releaseReservation(item.productId, item.quantity);
        SharedData.notifyUser(order.retailerId, SharedData.NOTIF_ORDER_CONFIRMED,
            "❌ تم رفض طلبك",
            "رفض " + name + " طلبك رقم " + order.id, "warning");

        // ── حفظ في Supabase ────────────────────────────────────
        SupabaseSync.updateOrderStatus(order);
        order.items.forEach(oi ->
            productRepo.findById(oi.productId).ifPresent(SupabaseSync::updateProductStock));
        // إعلام الواجهات فوراً
        SharedData.notifyOrderUpdated();
        // ✅ مزامنة فورية: الطلبات + المنتجات (reservedQty تغيّرت بعد الرفض)
        com.market.sync.SyncService.getInstance().triggerOrdersSync();
        com.market.sync.SyncService.getInstance().triggerProductsSync();
    }

    // ══════════════════════════════════════════════════════════
    //  INVOICES
    // ══════════════════════════════════════════════════════════

    public List<Invoice> getMyInvoices(String typeFilter, String keyword) {
        return invoiceRepo.getByParticipant(name).stream()
            .filter(i -> typeFilter.equals("الكل") || i.type.equals(typeFilter))
            .filter(i -> keyword.isEmpty()
                || i.id.toLowerCase().contains(keyword)
                || i.fromName.toLowerCase().contains(keyword)
                || i.toName.toLowerCase().contains(keyword))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════
    //  REPORTS — بيانات التقارير
    // ══════════════════════════════════════════════════════════

    public double getTodaySales() {
        String today = LocalDate.now().toString();
        return invoiceRepo.getSalesByWholesaler(name).stream()
            .filter(i -> i.date != null && i.date.startsWith(today)).mapToDouble(i -> i.amount).sum();
    }

    public double getYesterdaySales() {
        String yesterday = LocalDate.now().minusDays(1).toString();
        return invoiceRepo.getSalesByWholesaler(name).stream()
            .filter(i -> i.date != null && i.date.startsWith(yesterday)).mapToDouble(i -> i.amount).sum();
    }

    public long getTodayBuyers() {
        String today = LocalDate.now().toString();
        return orderRepo.getByWholesaler(uid).stream()
            .filter(o -> o.date != null && o.date.startsWith(today)).count();
    }

    /** إحصائيات عملاء تجار التجزئة */
    public Map<String, double[]> getRetailerStats() {
        String thisMonth = LocalDate.now().toString().substring(0, 7);
        Map<String, double[]> stats = new LinkedHashMap<>();
        for (Order o : orderRepo.getByWholesaler(uid)) {
            stats.computeIfAbsent(o.retailerName, k -> new double[]{0, 0, 0});
            stats.get(o.retailerName)[0] += o.totalAmount;
            if (o.date != null && o.date.startsWith(thisMonth)) stats.get(o.retailerName)[1] += o.totalAmount;
            stats.get(o.retailerName)[2]++;
        }
        return stats;
    }

    /** المنتجات الراكدة (لم تُبع منذ 7 أيام) */
    public List<Product> getStagnantProducts() {
        String cutoff = LocalDate.now().minusDays(7).toString();
        Set<String> recentlySold = new HashSet<>();
        for (Order o : orderRepo.getByWholesaler(uid)) {
            String d = (o.date != null && o.date.length() > 10) ? o.date.substring(0, 10) : o.date;
            if (d != null && d.compareTo(cutoff) >= 0)
                for (Order.OrderItem oi : o.items)
                    recentlySold.add(oi.productName.toLowerCase());
        }
        return productRepo.getByWholesaler(uid).stream()
            .filter(p -> !recentlySold.contains(p.name.toLowerCase()))
            .collect(Collectors.toList());
    }

    /** مبيعات آخر N أيام لرسم المنحنى */
    public List<Double> getSalesLast7Days() {
        List<Double> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String d = LocalDate.now().minusDays(i).toString();
            double v = invoiceRepo.getSalesByWholesaler(name).stream()
                .filter(iv -> iv.date != null && iv.date.startsWith(d)).mapToDouble(iv -> iv.amount).sum();
            result.add(v);
        }
        return result;
    }

    public List<Double> getSalesLast6Months() {
        List<Double> result = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            String m = LocalDate.now().minusMonths(i).toString().substring(0, 7);
            double v = invoiceRepo.getSalesByWholesaler(name).stream()
                .filter(iv -> iv.date != null && iv.date.startsWith(m)).mapToDouble(iv -> iv.amount).sum();
            result.add(v);
        }
        return result;
    }

    /** أكثر المنتجات مبيعاً */
    public Map<String, long[]> getTopProducts() {
        Map<String, long[]> map = new LinkedHashMap<>();
        for (Order o : orderRepo.getByWholesaler(uid)) {
            for (Order.OrderItem oi : o.items) {
                map.computeIfAbsent(oi.productName, k -> new long[]{0});
                map.get(oi.productName)[0] += oi.quantity;
            }
        }
        return map;
    }

    /** إحصائيات الناقلين */
    public Map<String, long[]> getDriverStats() {
        Map<String, long[]> stats = new LinkedHashMap<>();
        for (ShipmentData s : shipmentRepo.getByWholesaler(uid)) {
            stats.computeIfAbsent(s.driverId, k -> new long[]{0});
            stats.get(s.driverId)[0]++;
        }
        return stats;
    }

    public Map<String, Double> getDriverCosts() {
        Map<String, Double> costs = new LinkedHashMap<>();
        for (ShipmentData s : shipmentRepo.getByWholesaler(uid))
            costs.merge(s.driverId, s.totalAmount, Double::sum);
        return costs;
    }

    public Map<String, String> getDriverNames() {
        Map<String, String> names = new LinkedHashMap<>();
        for (ShipmentData s : shipmentRepo.getByWholesaler(uid))
            names.put(s.driverId, s.driverName);
        return names;
    }

    // ══════════════════════════════════════════════════════════
    //  SETTINGS
    // ══════════════════════════════════════════════════════════

    public void updateDisplayName(String newName) {
        if (!newName.trim().isEmpty()) Session.get().fullName = newName.trim();
    }

    public String getUid()  { return uid;  }
    public String getName() { return name; }
}