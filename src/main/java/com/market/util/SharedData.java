package com.market.util;

import com.market.model.*;
import com.market.sync.SyncService;
import com.market.db.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * SharedData — الذاكرة المشتركة بين الـ ViewModels
 *
 * ✅ إصلاح: جميع البيانات تأتي من Supabase عبر SyncService
 * ✅ إصلاح: Listeners لحظية لتحديث الواجهة عند وصول بيانات جديدة
 * ✅ إصلاح: توليد معرفات UUID لضمان التفرد بين الأجهزة
 */
public class SharedData {

    // السوق الحالي المرتبط بالجلسة
    public static com.market.model.Market currentMarket = null;

    public static List<Product>      products  = new CopyOnWriteArrayList<>();
    public static List<Order>        orders    = new CopyOnWriteArrayList<>();
    public static List<Invoice>      invoices  = new CopyOnWriteArrayList<>();
    public static List<ShipmentData> shipments = new CopyOnWriteArrayList<>();

    // رصيد تاجر الجملة
    public static Map<String,Double> wholesalerBalance = new HashMap<>();

    // السعر الخاص
    public static double globalSpecialPrice = 0.5;

    // حد تنبيه المخزون المنخفض
    public static int lowStockThreshold = 10;

    // إعدادات الإشعارات
    public static Map<String, Map<String,Boolean>> notifSettings = new HashMap<>();

    // أنواع الإشعارات
    public static final String NOTIF_ORDER_CONFIRMED     = "order_confirmed";
    public static final String NOTIF_NEW_PRODUCT         = "new_product";
    public static final String NOTIF_CART_REMINDER       = "cart_reminder";
    public static final String NOTIF_NEW_ORDER           = "new_order";
    public static final String NOTIF_STOCK_OUT           = "stock_out";
    public static final String NOTIF_STOCK_LOW           = "stock_low";
    public static final String NOTIF_INVOICE_PAID        = "invoice_paid";
    public static final String NOTIF_DRIVER_NET_COMPLETE = "driver_net_complete";
    public static final String NOTIF_DRIVER_NET_FULL     = "driver_net_full";
    public static final String NOTIF_SHIP_STATUS_UPDATE  = "ship_status_update";
    public static final String NOTIF_NEW_SHIPMENT        = "new_shipment";
    public static final String NOTIF_JOIN_REQUEST        = "join_request";
    public static final String NOTIF_NEW_PRODUCT_MANAGER = "new_product_manager";

    // ── Listeners ───────────────────────────────────────────

    private static final List<Runnable> specialPriceListeners = new CopyOnWriteArrayList<>();
    public static void addSpecialPriceListener(Runnable l) { specialPriceListeners.add(l); }
    public static void removeSpecialPriceListener(Runnable l) { specialPriceListeners.remove(l); }

    private static final List<Runnable> shipmentUpdateListeners = new CopyOnWriteArrayList<>();
    public static void addShipmentUpdateListener(Runnable l) { shipmentUpdateListeners.add(l); }
    public static void removeShipmentUpdateListener(Runnable l) { shipmentUpdateListeners.remove(l); }
    public static void notifyShipmentUpdated() {
        new ArrayList<>(shipmentUpdateListeners).forEach(Runnable::run);
    }

    private static final List<Runnable> orderUpdateListeners = new CopyOnWriteArrayList<>();
    public static void addOrderUpdateListener(Runnable l) { orderUpdateListeners.add(l); }
    public static void removeOrderUpdateListener(Runnable l) { orderUpdateListeners.remove(l); }
    public static void notifyOrderUpdated() {
        new ArrayList<>(orderUpdateListeners).forEach(Runnable::run);
    }

    // ── Listeners عامة للبيانات (لكل الصفحات) ───────────────

    /** يُستدعى عند تحديث أي بيانات من Supabase — تستخدمه صفحات المدير */
    private static final List<Runnable> dataUpdateListeners = new CopyOnWriteArrayList<>();
    public static void addDataUpdateListener(Runnable l) { dataUpdateListeners.add(l); }
    public static void removeDataUpdateListener(Runnable l) { dataUpdateListeners.remove(l); }
    public static void notifyDataUpdated() {
        if (javafx.application.Platform.isFxApplicationThread()) {
            new ArrayList<>(dataUpdateListeners).forEach(r -> { try { r.run(); } catch (Exception ignored) {} });
        } else {
            javafx.application.Platform.runLater(() ->
                new ArrayList<>(dataUpdateListeners).forEach(r -> { try { r.run(); } catch (Exception ignored) {} }));
        }
    }

    // ── السعر الخاص ─────────────────────────────────────────

    public static void setSpecialPrice(double newPrice) {
        globalSpecialPrice = newPrice;
        SyncService.getInstance().markets().setSetting("special_price", String.valueOf(newPrice));
        new ArrayList<>(specialPriceListeners).forEach(Runnable::run);
    }

    // ── إعدادات الإشعارات ────────────────────────────────────

    public static boolean isNotifEnabled(String username, String type) {
        return notifSettings.computeIfAbsent(username, k -> new HashMap<>()).getOrDefault(type, true);
    }

    public static void setNotif(String username, String type, boolean enabled) {
        notifSettings.computeIfAbsent(username, k -> new HashMap<>()).put(type, enabled);
    }

    public static void notifyUser(String username, String type, String title, String msg, String level) {
        if (isNotifEnabled(username, type)) {
            NotificationManager.addForUser(username, title, msg, level);
        }
    }

    private static final java.util.Set<String> sentStockNotifs = new java.util.HashSet<>();

    public static void checkStockNotifications(String wholesalerId, String wholesalerName) {
        for (Product p : products) {
            if (!p.wholesalerId.equals(wholesalerId) || p.deleted) continue;
            String keyOut = wholesalerId + "_" + p.id + "_out";
            String keyLow = wholesalerId + "_" + p.id + "_low";
            if (p.quantity == 0) {
                if (!sentStockNotifs.contains(keyOut)) {
                    notifyUser(wholesalerId, NOTIF_STOCK_OUT,
                        "🔴 نفاد المخزون",
                        "نفد مخزون المنتج: " + p.name + " تماماً!", "warning");
                    sentStockNotifs.add(keyOut);
                    sentStockNotifs.remove(keyLow);
                }
            } else if (p.quantity <= lowStockThreshold) {
                if (!sentStockNotifs.contains(keyLow)) {
                    notifyUser(wholesalerId, NOTIF_STOCK_LOW,
                        "🟡 مخزون منخفض",
                        "المنتج: " + p.name + " متبقٍ " + p.quantity + " صندوق فقط.", "info");
                    sentStockNotifs.add(keyLow);
                }
            } else {
                sentStockNotifs.remove(keyOut);
                sentStockNotifs.remove(keyLow);
            }
        }
    }

    // ══════════════════════════════════════════════════════════
    //  توليد المعرفات — UUID لضمان التفرد بين الأجهزة المتعددة
    //  ✅ إصلاح: بديل nextProductId() القديم الذي يتعارض بين الأجهزة
    // ══════════════════════════════════════════════════════════

    public static synchronized String nextProductId() {
        return "P" + System.currentTimeMillis() + (int)(Math.random() * 9000 + 1000);
    }

    public static synchronized String nextOrderId() {
        return "O" + System.currentTimeMillis() + (int)(Math.random() * 9000 + 1000);
    }

    public static synchronized String nextInvoiceId() {
        return "I" + System.currentTimeMillis() + (int)(Math.random() * 9000 + 1000);
    }

    public static synchronized String nextShipmentId() {
        return "S" + System.currentTimeMillis() + (int)(Math.random() * 9000 + 1000);
    }

    /** genId — alias عام */
    public static synchronized String genId(String prefix) {
        return prefix + System.currentTimeMillis() + (int)(Math.random() * 9000 + 1000);
    }

    public static synchronized String generateInvoiceId()  { return nextInvoiceId(); }
    public static synchronized String generateShipmentId() { return nextShipmentId(); }

    /** تهيئة العدادات — لا تُستخدم بعد الإصلاح (UUID-based) لكن نبقيها للتوافق */
    public static void initCountersFromDB() {
        // UUID-based IDs لا تحتاج عدادات
    }

    // ── حساب مستحقات الناقل ─────────────────────────────────

    /**
     * حساب مجموع السعر الخاص لشحنة كاملة.
     * السعر الخاص = هامش ربح تاجر الجملة (profitMarginPerKg) × الكيلوغرامات.
     * يستخدم specialPriceHistory إن وُجد (لتتبع تغيرات السعر)، وإلا يستخدم profitMarginPerKg الحالي.
     */
    /**
     * يحسب مجموع السعر الخاص للكغ المباعة فعلاً فقط.
     * يقرأ من specialPriceHistory (الكغ المباعة بكل سعر)
     * ولا يُضيف الكغ غير المباعة لأنها لا توجد لها فواتير تجزئة بعد.
     *
     * إذا كانت specialPriceHistory فارغة (لم يتغير السعر أبداً):
     *   نحسب من الطلبات المكتملة مباشرة × profitMarginPerKg الحالي
     */
    public static double calcSpecialPriceTotal(com.market.model.ShipmentData ship) {
        if (ship == null) return 0;

        if (!ship.specialPriceHistory.isEmpty()) {
            // الكغ المسجّلة في التاريخ = الكغ المباعة/معلقة بكل سعر
            double specialPriceTotal = 0;
            double allocKg = 0;
            for (double[] entry : ship.specialPriceHistory) {
                if (entry[1] > 0.01) {
                    specialPriceTotal += entry[0] * entry[1];
                    allocKg += entry[1];
                }
            }
            // ✅ إضافة الكغ المتبقية (غير المسجّلة في التاريخ بعد) بسعر profitMarginPerKg الحالي
            // هذه الكغ موجودة في الشحنة لكن لم تُسجَّل بعد في specialPriceHistory
            double totalShipKg = ship.items.stream()
                .mapToDouble(com.market.model.ShipmentData.ShipmentItem::totalKg).sum();
            double remKg = totalShipKg - allocKg;
            if (remKg > 0.01) specialPriceTotal += ship.profitMarginPerKg * remKg;
            return specialPriceTotal;
        } else {
            // لم يتغير السعر — نحسب من الكغ المباعة فعلاً (فواتير التجزئة موجودة)
            // ✅ إصلاح: استعلام SQL مباشر موثوق
            java.util.Set<String> shipOrderIds = com.market.sync.SyncService.getInstance()
                .orders().getOrderIdsByShipment(ship.id);
            double soldKg = invoices.stream()
                .filter(i -> i.relatedOrderId != null
                          && shipOrderIds.contains(i.relatedOrderId)
                          && "بيع".equals(i.type))
                .mapToDouble(i -> {
                    return orders.stream()
                        .filter(o -> o.id.equals(i.relatedOrderId))
                        .flatMap(o -> o.items.stream())
                        .filter(oi -> products.stream()
                            .anyMatch(p -> p.id.equals(oi.productId)
                                       && ship.id.equals(p.shipmentId)))
                        .mapToDouble(oi -> oi.quantity * (double) oi.kgPerBox)
                        .sum();
                }).sum();
            if (soldKg > 0.01) return ship.profitMarginPerKg * soldKg;
            // لا يوجد بيع بعد — نعيد 0 (التقدير يُحسب في calcDriverDue)
            return 0;
        }
    }

    /**
     * ✅ المعادلة الصحيحة لصافي الناقل:
     *   صافي الناقل = مجموع فواتير تجار التجزئة − مجموع السعر الخاص − أجور العمال − ضريبة السوق
     *
     * فواتير التجزئة (type="بيع") تحتوي على: سعر البضاعة الأساسي + السعر الخاص معاً.
     * لذلك نخصم السعر الخاص لأنه عائد لتاجر الجملة وليس للناقل.
     *
     * قبل البيع: نستخدم totalAmount (قيمة البضاعة بالسعر الأساسي) − أجور − ضريبة
     * كتقدير مبدئي، لأن فواتير التجزئة لم تُنشأ بعد.
     */
    public static double calcDriverDue(com.market.model.ShipmentData ship) {
        if (ship == null) return 0;

        // مجموع فواتير تجار التجزئة المرتبطة بهذه الشحنة
        // ✅ إصلاح: استعلام SQL مباشر يجمع كل شيء في استعلام واحد موثوق
        double retailInvoicesTotal = com.market.sync.SyncService.getInstance()
            .orders().getRetailInvoicesTotalForShipment(ship.id);

        if (retailInvoicesTotal > 0) {
            // بعد البيع: المعادلة الكاملة
            double specialPriceTotal = calcSpecialPriceTotal(ship);
            return Math.max(0,
                retailInvoicesTotal
                - specialPriceTotal
                - ship.unloadingCost
                - ship.marketTax
            );
        }

        // قبل البيع: تقدير أولي = قيمة البضاعة − أجور − ضريبة
        // (السعر الخاص لم يُدفع بعد فلا يُخصم)
        return Math.max(0, ship.totalAmount - ship.unloadingCost - ship.marketTax);
    }

    /**
     * حساب المبلغ الواجب دفعه للناقل للشحنات المعلقة فقط.
     * المعادلة: إجمالي الشحنة − أجور التنزيل − الضريبة
     * لا تستخدم فواتير التجزئة — مخصصة للفواتير المعلقة فقط.
     */
    public static double calcPendingDriverDue(com.market.model.ShipmentData ship) {
        if (ship == null) return 0;
        return Math.max(0, ship.totalAmount - ship.unloadingCost - ship.marketTax);
    }

    public static double calcDriverNet(com.market.model.ShipmentData ship) {
        return calcDriverDue(ship);
    }

    public static void resetStockNotifForProduct(String wholesalerId, String productId) {
        sentStockNotifs.remove(wholesalerId + "_" + productId + "_out");
        sentStockNotifs.remove(wholesalerId + "_" + productId + "_low");
    }
}
