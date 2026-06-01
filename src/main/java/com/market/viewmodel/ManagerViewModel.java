package com.market.viewmodel;

import com.market.model.*;
import com.market.repository.*;
import com.market.util.*;
import com.market.util.SupabaseSync;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ManagerViewModel — كل منطق أعمال المدير
 */
public class ManagerViewModel {

    private final ProductRepository  productRepo  = new ProductRepository();
    private final OrderRepository    orderRepo    = new OrderRepository();
    private final InvoiceRepository  invoiceRepo  = new InvoiceRepository();
    private final ShipmentRepository shipmentRepo = new ShipmentRepository();

    // ══════════════════════════════════════════════════════════
    //  DASHBOARD
    // ══════════════════════════════════════════════════════════

    public double getTotalSales() {
        return SharedData.invoices.stream()
            .filter(i -> i.type.equals("بيع")).mapToDouble(i -> i.amount).sum();
    }

    public long getTotalOrders()   { return orderRepo.countAll(); }
    public long getTotalShipments(){ return shipmentRepo.countAll(); }
    public long getTotalProducts() { return productRepo.countAvailable(); }

    /** ✅ جديد: إجمالي عدد الفواتير */
    public long getTotalInvoices() { return invoiceRepo.countAll(); }

    public long getTotalUsers() {
        return marketUsers().count();
    }
    public double getSpecialPrice() { return SharedData.globalSpecialPrice; }

    public double getConversionRate() {
        long total = orderRepo.countAll();
        if (total == 0) return 0;
        return orderRepo.countCompleted() * 100.0 / total;
    }

    public double calcMarketHealth() {
        long total     = orderRepo.countAll();
        long done      = orderRepo.countCompleted();
        long invAll    = invoiceRepo.countAll();
        long invPaid   = invoiceRepo.countPaid();
        long prodAll   = SharedData.products.size();
        long prodAvail = productRepo.countAvailable();
        double r1 = total   == 0 ? 100 : (done    * 100.0 / total);
        double r2 = invAll  == 0 ? 100 : (invPaid * 100.0 / invAll);
        double r3 = prodAll == 0 ? 100 : (prodAvail * 100.0 / prodAll);
        return Math.min(100, r1 * 0.40 + r2 * 0.40 + r3 * 0.20);
    }

    public double getSalesToday() {
        String today = LocalDate.now().toString();
        return SharedData.invoices.stream()
            .filter(i -> i.type.equals("بيع") && i.date != null && i.date.startsWith(today))
            .mapToDouble(i -> i.amount).sum();
    }

    public double getSalesYesterday() {
        String yesterday = LocalDate.now().minusDays(1).toString();
        return SharedData.invoices.stream()
            .filter(i -> i.type.equals("بيع") && i.date != null && i.date.startsWith(yesterday))
            .mapToDouble(i -> i.amount).sum();
    }

    public long getOrdersToday() {
        String today = LocalDate.now().toString();
        return SharedData.orders.stream().filter(o -> o.date != null && o.date.startsWith(today)).count();
    }

    public long getOrdersYesterday() {
        String yesterday = LocalDate.now().minusDays(1).toString();
        return SharedData.orders.stream()
            .filter(o -> o.date != null && o.date.startsWith(yesterday)).count();
    }

    // ✅ مصدر موحد: جميع دوال العدّ تمر من هنا — فقط مستخدمو هذا السوق
    private java.util.stream.Stream<UserAccount> marketUsers() {
        com.market.model.Market myMarket =
            com.market.model.Market.findByManager(com.market.util.Session.get().username);
        String myMarketId = myMarket != null ? myMarket.id : "";
        return UserAccount.DB.stream()
            .filter(u -> !u.role.equals("manager"))
            .filter(u -> !u.isDisabled)
            .filter(u -> myMarketId.isEmpty() || isUserInMarket(u, myMarketId));
    }

    public long getActiveUsers() {
        return marketUsers().filter(UserAccount::isOnline).count();
    }

    public long getInactiveUsers() {
        return marketUsers().filter(u -> !u.isOnline()).count();
    }

    public long getWholesalerCount() {
        return marketUsers().filter(u -> u.role.equals("wholesaler")).count();
    }

    public long getRetailerCount() {
        return marketUsers().filter(u -> u.role.equals("retailer")).count();
    }

    public long getDriverCount() {
        return marketUsers().filter(u -> u.role.equals("driver")).count();
    }

    public List<Order> getRecentOrders(int limit) {
        return SharedData.orders.stream()
            .sorted((a, b) -> {
                // ترتيب من الأحدث إلى الأقدم بـ createdAt ثم id كبديل
                if (a.createdAt != null && b.createdAt != null) return b.createdAt.compareTo(a.createdAt);
                if (a.createdAt != null) return -1;
                if (b.createdAt != null) return 1;
                return b.id.compareTo(a.id);
            })
            .limit(limit).collect(Collectors.toList());
    }

    public List<Invoice> getRecentInvoices(int limit) {
        return SharedData.invoices.stream()
            .sorted((a, b) -> b.id.compareTo(a.id))
            .limit(limit).collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════
    //  PRODUCTS
    // ══════════════════════════════════════════════════════════

    /**
     * ✅ إصلاح: يُصفّي المنتجات بحسب سوق المدير الحالي
     * المدير يرى فقط منتجات السوق التابع له
     */
    public List<Product> getFilteredProducts(String statusFilter, String keyword) {
        // جلب معرّف سوق المدير الحالي
        com.market.model.Market myMarket =
            com.market.model.Market.findByManager(com.market.util.Session.get().username);
        String myMarketId = myMarket != null ? myMarket.id : "";

        return SharedData.products.stream()
            .filter(p -> !p.deleted)
            .filter(p -> p.availableQuantity() > 0)
            // ✅ إصلاح: يرى المدير منتجات سوقه فقط
            .filter(p -> myMarketId.isEmpty() || myMarketId.equals(p.marketId))
            .filter(p -> statusFilter.equals("الكل") || p.statusLabel().equals(statusFilter))
            .filter(p -> keyword.isEmpty()
                || p.name.toLowerCase().contains(keyword)
                || p.wholesalerName.toLowerCase().contains(keyword))
            .sorted(Comparator.comparing(p -> p.name))
            .collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════
    //  USERS
    // ══════════════════════════════════════════════════════════

    /**
     * ✅ إصلاح: المدير يرى فقط مستخدمي سوقه
     * - تجار الجملة والناقلين: من خلال joinMarketId أو marketId
     * - تجار التجزئة: من خلال marketId
     */
    public List<UserAccount> getFilteredUsers(String roleFilter, String statusFilter, String keyword) {
        com.market.model.Market myMarket =
            com.market.model.Market.findByManager(com.market.util.Session.get().username);
        String myMarketId = myMarket != null ? myMarket.id : "";

        return UserAccount.DB.stream()
            .filter(u -> !u.role.equals("manager"))
            .filter(u -> !u.isDisabled)                              // ✅ استثناء المحذوفين
            // ✅ إصلاح: تصفية حسب سوق المدير
            .filter(u -> myMarketId.isEmpty() || isUserInMarket(u, myMarketId))
            .filter(u -> roleFilter.equals("الكل")
                || (roleFilter.equals("تاجر جملة")   && u.role.equals("wholesaler"))
                || (roleFilter.equals("تاجر تجزئة") && u.role.equals("retailer"))
                || (roleFilter.equals("ناقل")         && u.role.equals("driver")))
            .filter(u -> statusFilter.equals("الكل")
                || (statusFilter.equals("نشط")     && u.isOnline())
                || (statusFilter.equals("غير نشط") && !u.isOnline()))
            .filter(u -> keyword.isEmpty()
                || u.fullName.toLowerCase().contains(keyword)
                || u.username.toLowerCase().contains(keyword))
            .sorted((a, b) -> {
                if (a.lastLogin == null && b.lastLogin == null) return 0;
                if (a.lastLogin == null) return 1;
                if (b.lastLogin == null) return -1;
                return b.lastLogin.compareTo(a.lastLogin);
            })
            .collect(Collectors.toList());
    }

    /**
     * ✅ هل المستخدم ينتمي لسوق معين؟
     * - تاجر جملة / ناقل: بحسب marketId أو joinMarketId
     * - تاجر تجزئة: بحسب marketId
     */
    private boolean isUserInMarket(UserAccount u, String marketId) {
        if (marketId == null || marketId.isEmpty()) return true;
        // يُعرض فقط من كان market_id أو join_market_id مطابقاً لسوق المدير
        return marketId.equals(u.marketId) || marketId.equals(u.joinMarketId);
    }


    // ══════════════════════════════════════════════════════════
    //  SPECIAL PRICE
    // ══════════════════════════════════════════════════════════

    public void updateSpecialPrice(double newPrice) {
        double oldPrice = SharedData.globalSpecialPrice;
        SharedData.setSpecialPrice(newPrice);

        // ── 1. المنتجات غير المقفولة (غير مرتبطة بطلبات مكتملة) ──
        Set<String> lockedIds = new HashSet<>();
        SharedData.orders.stream()
            .filter(o -> o.status.equals("مكتمل"))
            .forEach(o -> o.items.forEach(oi -> lockedIds.add(oi.productId)));

        SharedData.products.stream()
            .filter(p -> !lockedIds.contains(p.id))
            .forEach(p -> p.profitMargin = newPrice);

        // ── 2. تحديث بنود الطلبات المعلقة ──────────────────────
        SharedData.orders.stream()
            .filter(o -> o.status.equals("قيد الانتظار"))
            .forEach(o -> {
                for (Order.OrderItem oi : o.items) {
                    SharedData.products.stream()
                        .filter(p -> p.id.equals(oi.productId))
                        .findFirst()
                        .ifPresent(p -> {
                            oi.profitMargin = newPrice; // ✅ تحديث هامش الربح بالسعر الجديد
                            p.profitMargin  = newPrice; // ✅ تحديث المنتج أيضاً
                            oi.price = p.retailPrice(); // إعادة حساب سعر التجزئة
                        });
                }
                o.calcTotal();
            });

        // ── 3. تحديث profitMarginPerKg في الشحنات غير المدفوعة ──
        // + تسجيل تاريخ السعر (الكغ المتبقية غير المباعة تنتقل للسعر الجديد)
        Set<String> paidShipmentIds = new HashSet<>();
        SharedData.invoices.stream()
            .filter(i -> "مدفوعة".equals(i.status) && "شراء".equals(i.type))
            .forEach(i -> paidShipmentIds.add(i.relatedOrderId));

        for (com.market.model.ShipmentData ship : SharedData.shipments) {
            if (paidShipmentIds.contains(ship.id)) continue; // مدفوعة — لا تُمس
            if (Math.abs(ship.profitMarginPerKg - newPrice) < 0.001) continue; // لم يتغير

            // احسب الكغ غير المباعة لهذه الشحنة لتسجيلها بالسعر القديم أولاً
            double totalKg = ship.items.stream()
                .mapToDouble(com.market.model.ShipmentData.ShipmentItem::totalKg).sum();
            Set<String> shipProductIds = new HashSet<>();
            SharedData.products.stream()
                .filter(p -> ship.id.equals(p.shipmentId))
                .forEach(p -> shipProductIds.add(p.id));
            double soldKg = SharedData.orders.stream()
                .filter(o -> "مكتمل".equals(o.status))
                .flatMap(o -> o.items.stream())
                .filter(oi -> shipProductIds.contains(oi.productId))
                .mapToDouble(oi -> oi.quantity * (double) oi.kgPerBox) // ✅ kgPerBox من الطلب مباشرة
                .sum();
            double remainingKg = totalKg - soldKg;

            // سجّل الكغ غير المباعة بالسعر القديم (إن لم يُسجَّل بعد)
            if (remainingKg > 0 && ship.profitMarginPerKg > 0) {
                // إزالة الكغ المكررة: إذا كان آخر سجل بنفس السعر القديم نزيل ونعيد بالصحيح
                ship.recordPriceChange(ship.profitMarginPerKg, remainingKg);
            }
            ship.profitMarginPerKg = newPrice;
        }

        ManagerNotifStore.add("💲", "تحديث السعر الخاص",
            String.format("تم تغيير السعر من %.2f إلى %.2f دج/كغ", oldPrice, newPrice), "info");

        // ── حفظ في Supabase ────────────────────────────────────
        SupabaseSync.saveSpecialPrice(newPrice);
    }

    // ══════════════════════════════════════════════════════════
    //  ORDERS (مراقبة فقط)
    // ══════════════════════════════════════════════════════════

    public List<Order> getFilteredOrders(String statusFilter, String keyword) {
        return SharedData.orders.stream()
            .filter(o -> statusFilter.equals("الكل") || o.status.equals(statusFilter))
            .filter(o -> keyword.isEmpty()
                || o.id.toLowerCase().contains(keyword)
                || o.retailerName.toLowerCase().contains(keyword))
            .sorted((a, b) -> b.createdAt.compareTo(a.createdAt))
            .collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════
    //  INVOICES (مراقبة فقط)
    // ══════════════════════════════════════════════════════════

    public List<Invoice> getFilteredInvoices(String typeFilter, String statusFilter, String keyword) {
        return SharedData.invoices.stream()
            .filter(i -> typeFilter.equals("الكل") || i.type.equals(typeFilter))
            .filter(i -> {
                if (statusFilter.equals("الكل"))       return true;
                if (statusFilter.equals("مدفوعة"))     return i.status.equals("مدفوعة");
                return !i.status.equals("مدفوعة");
            })
            .filter(i -> keyword.isEmpty() || i.id.toLowerCase().contains(keyword)
                || i.fromName.toLowerCase().contains(keyword))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════
    //  REPORTS
    // ══════════════════════════════════════════════════════════

    /** مبيعات حسب الفترة */
    public double getSalesByPeriod(String period) {
        return SharedData.invoices.stream()
            .filter(i -> i.type.equals("بيع") && isInPeriod(i.date, period))
            .mapToDouble(i -> i.amount).sum();
    }

    /** عدد الطلبات حسب الفترة */
    public long getOrdersByPeriod(String period) {
        return SharedData.orders.stream()
            .filter(o -> isInPeriod(o.date, period)).count();
    }

    /** عدد الشحنات حسب الفترة */
    public long getShipmentsByPeriod(String period) {
        return SharedData.shipments.stream()
            .filter(s -> isInPeriod(s.date, period)).count();
    }

    /** مبيعات كل تاجر جملة حسب الفترة */
    public java.util.Map<String, Double> getWholesalerSalesByPeriod(String period) {
        java.util.Map<String, Double> map = new java.util.LinkedHashMap<>();
        for (com.market.model.Invoice inv : SharedData.invoices) {
            if (!"بيع".equals(inv.type)) continue;
            if (!isInPeriod(inv.date, period)) continue;
            map.merge(inv.fromName, inv.amount, Double::sum);
        }
        return map;
    }

    /** عدد طلبات كل تاجر تجزئة حسب الفترة */
    public java.util.Map<String, Double> getRetailerOrderCountsByPeriod(String period) {
        java.util.Map<String, Double> map = new java.util.LinkedHashMap<>();
        for (com.market.model.Order o : SharedData.orders) {
            if (!isInPeriod(o.date, period)) continue;
            map.merge(o.retailerName, 1.0, Double::sum);
        }
        return map;
    }

    /** أعمدة المبيعات حسب الفترة */
    public List<Double> getSalesChartByPeriod(String period) {
        List<Double> result = new ArrayList<>();
        switch (period) {
            case "الأسبوع" -> {
                // ✅ إصلاح: آخر 7 أيام حقيقية يوماً بيوم
                for (int i = 6; i >= 0; i--) {
                    String d = LocalDate.now().minusDays(i).toString();
                    double v = SharedData.invoices.stream()
                        .filter(iv -> iv.type.equals("بيع") && iv.date != null && iv.date.startsWith(d))
                        .mapToDouble(iv -> iv.amount).sum();
                    System.out.println("[ManagerViewModel] chart يوم " + d + " → " + v);
                    result.add(v);
                }
            }
            case "السنة" -> {
                for (int i = 11; i >= 0; i--) {
                    String m = LocalDate.now().minusMonths(i).toString().substring(0, 7);
                    result.add(SharedData.invoices.stream()
                        .filter(iv -> iv.type.equals("بيع") && iv.date != null && iv.date.startsWith(m))
                        .mapToDouble(iv -> iv.amount).sum());
                }
            }
            case "اليوم" -> {
                // ✅ إصلاح: بدلاً من تقسيم مبيعات اليوم على 6 نقاط وهمية
                // نعرض آخر 7 أيام (أوضح وأصدق)
                for (int i = 6; i >= 0; i--) {
                    String d = LocalDate.now().minusDays(i).toString();
                    double v = SharedData.invoices.stream()
                        .filter(iv -> iv.type.equals("بيع") && iv.date != null && iv.date.startsWith(d))
                        .mapToDouble(iv -> iv.amount).sum();
                    System.out.println("[ManagerViewModel] chart (اليوم→7أيام) يوم " + d + " → " + v);
                    result.add(v);
                }
            }
            default -> { // الشهر
                for (int i = 5; i >= 0; i--) {
                    String m = LocalDate.now().minusMonths(i).toString().substring(0, 7);
                    result.add(SharedData.invoices.stream()
                        .filter(iv -> iv.type.equals("بيع") && iv.date != null && iv.date.startsWith(m))
                        .mapToDouble(iv -> iv.amount).sum());
                }
            }
        }
        return result;
    }

    /** تسميات المحور X حسب الفترة */
    public List<String> getChartLabelsByPeriod(String period) {
        List<String> labels = new ArrayList<>();
        switch (period) {
            case "الأسبوع", "اليوم" -> {
                // ✅ إصلاح: آخر 7 أيام بتسميات تاريخية حقيقية (مطابق لـ ReportDataHelper)
                for (int i = 6; i >= 0; i--) {
                    LocalDate d = LocalDate.now().minusDays(i);
                    labels.add(d.getDayOfMonth() + "/" + d.getMonthValue());
                }
            }
            case "السنة" -> {
                for (int i = 11; i >= 0; i--)
                    labels.add(LocalDate.now().minusMonths(i).toString().substring(5, 7));
            }
            default -> { // الشهر
                for (int i = 5; i >= 0; i--)
                    labels.add(LocalDate.now().minusMonths(i).toString().substring(5, 7));
            }
        }
        return labels;
    }

    private boolean isInPeriod(String dateStr, String period) {
        if (dateStr == null || dateStr.isEmpty()) return false;
        try {
            LocalDate date = LocalDate.parse(dateStr.length() > 10 ? dateStr.substring(0, 10) : dateStr);
            LocalDate today = LocalDate.now();
            return switch (period) {
                case "اليوم"   -> date.equals(today);
                case "الأسبوع" -> !date.isBefore(today.minusDays(6));
                case "السنة"   -> !date.isBefore(today.minusDays(364));
                default        -> !date.isBefore(today.minusDays(29));
            };
        } catch (Exception e2) { return false; }
    }

    public List<Double> getSalesLast6Months() {
        List<Double> result = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            String m = LocalDate.now().minusMonths(i).toString().substring(0, 7);
            double v = SharedData.invoices.stream()
                .filter(iv -> iv.type.equals("بيع") && iv.date != null && iv.date.startsWith(m))
                .mapToDouble(iv -> iv.amount).sum();
            result.add(v);
        }
        return result;
    }

    public List<Double> getSalesLast7Days() {
        List<Double> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String d = LocalDate.now().minusDays(i).toString();
            double v = SharedData.invoices.stream()
                .filter(iv -> iv.type.equals("بيع") && iv.date != null && iv.date.startsWith(d))
                .mapToDouble(iv -> iv.amount).sum();
            result.add(v);
        }
        return result;
    }

    // ══════════════════════════════════════════════════════════
    //  SETTINGS
    // ══════════════════════════════════════════════════════════

    public void updateManagerName(String newName) {
        if (!newName.trim().isEmpty()) {
            Session.get().fullName = newName.trim();
            ManagerNotifStore.add("🧑", "تعديل الحساب",
                "تم تعديل اسم المدير إلى: " + newName.trim(), "info");
        }
    }

    public void updateLowStockThreshold(int val) {
        SharedData.lowStockThreshold = val;
        ManagerNotifStore.add("📦", "تعديل إعدادات السوق",
            "تم تعيين حد المخزون المنخفض إلى " + val + " صندوق", "info");
        // ── حفظ في Supabase ────────────────────────────────────
        SupabaseSync.saveLowStockThreshold(val);
    }

    // ══════════════════════════════════════════════════════════
    //  DELETE USER
    // ══════════════════════════════════════════════════════════

    /**
     * تعطيل حساب مستخدم نهائياً (لا يمكنه الدخول مرة أخرى)
     * البيانات المرتبطة تُحفظ للمراجعة ولا تُحذف
     */
    public void disableUser(UserAccount user) {
        user.isDisabled = true;
        user.joinStatus = "rejected"; // يمنع أي مسار دخول بديل
        SupabaseSync.deleteUser(user.username);
        ManagerNotifStore.add("🗑", "تعطيل مستخدم",
            "تم تعطيل حساب: " + user.fullName + " (" + user.roleAr() + ")", "info");
    }

    /** إجمالي مبيعات كل تاجر جملة */
    public java.util.Map<String, Double> getWholesalerSales() {
        java.util.Map<String, Double> map = new java.util.LinkedHashMap<>();
        for (com.market.model.Invoice inv : SharedData.invoices) {
            if (!"بيع".equals(inv.type)) continue;
            map.merge(inv.fromName, inv.amount, Double::sum);
        }
        return map;
    }

    /** عدد طلبات كل تاجر تجزئة */
    public java.util.Map<String, Double> getRetailerOrderCounts() {
        java.util.Map<String, Double> map = new java.util.LinkedHashMap<>();
        for (com.market.model.Order o : SharedData.orders) {
            map.merge(o.retailerName, 1.0, Double::sum);
        }
        return map;
    }

    /** عدد المنتجات حسب النوع */
    public java.util.Map<String, Long> getProductCountByType() {
        java.util.Map<String, Long> map = new java.util.LinkedHashMap<>();
        for (com.market.model.Product p : SharedData.products) {
            String type = (p.type == null || p.type.isEmpty()) ? "أخرى" : p.type;
            map.merge(type, 1L, Long::sum);
        }
        return map;
    }
}