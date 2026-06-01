package com.market.util;

import com.market.model.*;
import com.market.viewmodel.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import com.market.util.ReportDataHelper;
import com.market.util.ReportDataHelper.DayData;

/**
 * تصدير التقارير — HTML قابل للطباعة كـ PDF
 * يعكس بالضبط ما تعرضه كل صفحة في الواجهة
 */
public class ReportExporter {

    public enum Period { DAY, WEEK, MONTH, YEAR }

    private static LocalDate periodStart(Period p) {
        LocalDate now = LocalDate.now();
        return switch (p) {
            case DAY   -> now;
            case WEEK  -> now.minusDays(6);
            case MONTH -> now.withDayOfMonth(1);
            case YEAR  -> now.withDayOfYear(1);
        };
    }

    private static String periodLabel(Period p) {
        return switch (p) {
            case DAY   -> "اليوم — " + LocalDate.now();
            case WEEK  -> "هذا الأسبوع";
            case MONTH -> "الشهر الحالي — " + LocalDate.now().toString().substring(0, 7);
            case YEAR  -> "سنة " + LocalDate.now().getYear();
        };
    }

    private static String periodText(Period p) {
        return switch (p) {
            case DAY   -> "اليوم";
            case WEEK  -> "الأسبوع";
            case MONTH -> "الشهر";
            case YEAR  -> "السنة";
        };
    }

    // ══════════════════════════════════════════════════════════════
    //  تقرير تاجر الجملة — يعكس WholesalerReportPages.reportsPage()
    // ══════════════════════════════════════════════════════════════
    public static void exportWholesalerReport(String uid, String wName) throws IOException {
        exportWholesalerReport(uid, wName, Period.MONTH);
    }

    public static void exportWholesalerReport(String uid, String wName, Period period) throws IOException {
        WholesalerViewModel vm = new WholesalerViewModel(uid, wName);

        LocalDate now      = LocalDate.now();
        LocalDate fromDate = switch (period) {
            case DAY   -> now;
            case WEEK  -> now.minusDays(6);
            case YEAR  -> now.withDayOfYear(1);
            default    -> now.withDayOfMonth(1);
        };
        final LocalDate fFrom = fromDate;
        String pLbl = switch (period) {
            case DAY  -> "اليوم";
            case WEEK -> "هذا الأسبوع";
            case YEAR -> "هذه السنة";
            default   -> "هذا الشهر";
        };
        // نفس period string التي تستخدمه الواجهة
        String periodStr = switch (period) {
            case DAY  -> "اليوم";
            case WEEK -> "الأسبوع";
            case YEAR -> "السنة";
            default   -> "الشهر";
        };

        // ── نفس منطق buildBody في WholesalerReportPages ──────────
        // مبيعات الفترة: نفس الفلتر المستخدم في الواجهة
        double periodSales = SharedData.invoices.stream()
            .filter(i -> i.type.equals("بيع") && i.fromName.equals(wName))
            .filter(i -> { try {
                String d = (i.date != null && i.date.length() > 10) ? i.date.substring(0, 10) : i.date;
                return d != null && !LocalDate.parse(d).isBefore(fFrom);
            } catch (Exception e) { return false; } })
            .mapToDouble(i -> i.amount).sum();

        long periodOrders = SharedData.orders.stream()
            .filter(o -> o.wholesalerName.equals(wName))
            .filter(o -> { try {
                String d = (o.date != null && o.date.length() > 10) ? o.date.substring(0, 10) : o.date;
                return d != null && !LocalDate.parse(d).isBefore(fFrom);
            } catch (Exception e) { return false; } })
            .count();

        double totalSales     = vm.getTotalSales();
        double myProfit       = vm.getMyProfit();
        long   pendingOrders  = vm.getPendingOrdersCount();
        long   shipCount      = vm.getShipmentCount();
        long   pendingDrivers = vm.getPendingInvoices().size();
        long   productCount   = vm.getProductCount();

        // ✅ إصلاح: نجلب todaySales وyesterdaySales من ReportDataHelper مباشرة
        // لضمان توافقها 100% مع ما يظهر في Dashboard
        double todaySales     = ReportDataHelper.getTodaySales(wName);
        double yesterdaySales = ReportDataHelper.getYesterdaySales(wName);

        System.out.println("[ReportExporter] exportWholesalerReport — wName=" + wName
            + " | period=" + periodStr + " | invoices=" + SharedData.invoices.size()
            + " | orders=" + SharedData.orders.size());

        // ── أداء العملاء (نفس getRetailerStats) ──────────────
        Map<String, double[]> retailerStats = vm.getRetailerStats();
        List<Map.Entry<String, double[]>> sortedRetailers = new ArrayList<>(retailerStats.entrySet());
        sortedRetailers.sort((a, b) -> Double.compare(b.getValue()[0], a.getValue()[0]));

        // ── المنتجات الأكثر مبيعاً (نفس getTopProducts) ──────
        Map<String, long[]> topProdsMap = vm.getTopProducts();
        List<Map.Entry<String, long[]>> topProds = new ArrayList<>(topProdsMap.entrySet());
        topProds.sort((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]));

        // ── المنتجات الراكدة (نفس getStagnantProducts) ────────
        List<Product> stagnantProds = vm.getStagnantProducts();

        // ── بناء HTML ─────────────────────────────────────────
        StringBuilder html = new StringBuilder();
        html.append(htmlHead("تقرير تاجر الجملة - " + wName));
        html.append(htmlPageHeader("تقرير تاجر الجملة", wName, "تاجر الجملة", periodLabel(period)));

        // KPI صف 1
        html.append(kpiSection(new String[][]{
            {"💰 مبيعات " + pLbl,   fmt(periodSales)},
            {"📈 إجمالي المبيعات",   fmt(totalSales)},
            {"💵 أرباحي الصافية",    fmt(myProfit)},
            {"🛒 طلبات " + pLbl,    String.valueOf(periodOrders)}
        }));
        // KPI صف 2
        html.append(kpiSection(new String[][]{
            {"📋 طلبات معلقة",    String.valueOf(pendingOrders)},
            {"🚚 الشحنات",        String.valueOf(shipCount)},
            {"💳 فواتير ناقلين",  String.valueOf(pendingDrivers)},
            {"📦 منتجاتي",        String.valueOf(productCount)}
        }));

        // مقارنة اليوم بالأمس
        html.append(compareSection("📊 اليوم مقارنةً بالأمس",
            "اليوم", todaySales, "أمس", yesterdaySales));

        // أداء العملاء
        List<String[]> retailerRows = new ArrayList<>();
        for (int i = 0; i < sortedRetailers.size(); i++) {
            Map.Entry<String, double[]> e = sortedRetailers.get(i);
            String medal = i == 0 ? "🥇" : i == 1 ? "🥈" : i == 2 ? "🥉" : (i + 1) + ".";
            retailerRows.add(new String[]{medal + " " + e.getKey(),
                fmt(e.getValue()[1]), fmt(e.getValue()[0]), String.format("%.0f", e.getValue()[2])});
        }
        html.append(htmlTable("🌟 أداء عملائي — تجار التجزئة",
            new String[]{"اسم التاجر", "هذا الشهر", "الإجمالي", "الطلبات"}, retailerRows));

        // المنتجات الأكثر مبيعاً
        List<String[]> topProdRows = topProds.stream().limit(8)
            .map(e -> new String[]{e.getKey(), e.getValue()[0] + " صندوق"})
            .collect(Collectors.toList());
        html.append(htmlTable("🏆 المنتجات الأكثر مبيعاً",
            new String[]{"المنتج", "الكمية"}, topProdRows));

        // المنتجات الراكدة
        if (stagnantProds.isEmpty()) {
            html.append(infoBox("✅ جميع المنتجات تُباع بانتظام", "#00e5a0"));
        } else {
            List<String[]> stagnantRows = stagnantProds.stream()
                .map(p -> new String[]{"📦 " + p.name, p.quantity + " صندوق"})
                .collect(Collectors.toList());
            html.append(htmlTable("🔴 منتجات لم تُبع منذ 7 أيام",
                new String[]{"المنتج", "الكمية المتبقية"}, stagnantRows));
        }

        html.append(htmlFooter());
        openPreview(html.toString(), "تقرير_جملة_" + wName);
    }

    // ══════════════════════════════════════════════════════════════
    //  تقرير الناقل — يعكس DriverPages.buildReportsContent()
    // ══════════════════════════════════════════════════════════════
    public static void exportDriverReport(String driverId, String driverName) throws IOException {
        exportDriverReport(driverId, driverName, Period.MONTH);
    }

    public static void exportDriverReport(String driverId, String driverName, Period period) throws IOException {
        DriverViewModel vm = new DriverViewModel(driverId, driverName);

        LocalDate now      = LocalDate.now();
        LocalDate fromDate = switch (period) {
            case DAY   -> now;
            case WEEK  -> now.minusDays(6);
            case YEAR  -> now.withDayOfYear(1);
            default    -> now.withDayOfMonth(1);
        };
        final LocalDate fFrom = fromDate;
        String pLbl = switch (period) {
            case DAY  -> "اليوم";
            case WEEK -> "هذا الأسبوع";
            case YEAR -> "هذه السنة";
            default   -> "هذا الشهر";
        };

        // ── KPIs الرئيسية (نفس ما تعرضه الصفحة) ──────────────
        List<Invoice> myInvoices = SharedData.invoices.stream()
            .filter(i -> i.type.equals("شراء") &&
                        (driverId.equals(i.driverId) || i.toName.equals(driverName)))
            .collect(Collectors.toList());

        long   totalCount  = myInvoices.size();
        long   paidCount   = myInvoices.stream().filter(i -> i.status.equals("مدفوعة")).count();
        long   pendCount   = myInvoices.stream().filter(i -> i.status.equals("معلقة")).count();
        double totalEarned = myInvoices.stream()
            .filter(i -> i.status.equals("مدفوعة")).mapToDouble(i -> {
                ShipmentData s = SharedData.shipments.stream()
                    .filter(sh -> sh.id.equals(i.relatedOrderId)).findFirst().orElse(null);
                return s != null ? SharedData.calcDriverDue(s) : i.amount;
            }).sum();
        double pendingNet  = vm.getPendingEstimated();
        long   shipCount   = SharedData.shipments.stream()
            .filter(s -> s.driverName.equals(driverName)).count();

        // ── ملخص الفترة (نفس ما تعرضه dynamicContent) ────────
        double periodEarnings = vm.getEarningsInPeriod(fFrom, now);
        long   periodPaid = myInvoices.stream()
            .filter(i -> i.status.equals("مدفوعة"))
            .filter(i -> {
                try {
                    LocalDate d = LocalDate.parse(dateStr10(i.date));
                    return !d.isBefore(fFrom) && !d.isAfter(now);
                } catch (Exception e) { return false; }
            }).count();

        // ── تعاملاتي مع تجار الجملة (نفس getEarningsByWholesaler) ──
        Map<String, double[]> wStats = vm.getEarningsByWholesaler();

        // ── آخر الفواتير المدفوعة (5) ──────────────────────────
        List<Invoice> recentPaid = myInvoices.stream()
            .filter(i -> i.status.equals("مدفوعة"))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .limit(5).collect(Collectors.toList());

        // ── بناء HTML ─────────────────────────────────────────
        StringBuilder html = new StringBuilder();
        html.append(htmlHead("تقرير الناقل - " + driverName));
        html.append(htmlPageHeader("تقرير الناقل", driverName, "ناقل", periodLabel(period)));

        // KPIs الرئيسية
        html.append(kpiSection(new String[][]{
            {"🧾 إجمالي الفواتير", String.valueOf(totalCount)},
            {"✅ مدفوعة",          String.valueOf(paidCount)},
            {"⏳ معلقة",           String.valueOf(pendCount)},
            {"💰 مجموع أرباحي",   String.format("%.2f دج", totalEarned)},
            {"💵 صافي معلق",      String.format("%.2f دج", pendingNet)},
            {"🚛 شحناتي",         String.valueOf(shipCount)}
        }));

        // ملخص الفترة
        html.append(kpiSection(new String[][]{
            {"💰 الأرباح في " + pLbl, String.format("%.2f دج", periodEarnings)},
            {"✅ فواتير مدفوعة في " + pLbl, String.valueOf(periodPaid)}
        }));

        // تعاملاتي مع تجار الجملة
        if (!wStats.isEmpty()) {
            List<String[]> wRows = new ArrayList<>();
            for (Map.Entry<String, double[]> e : wStats.entrySet()) {
                wRows.add(new String[]{"🏪 " + e.getKey(),
                    (int) e.getValue()[1] + " شحنة",
                    String.format("%.2f دج", e.getValue()[0])});
            }
            html.append(htmlTable("🏪 تعاملاتي مع تجار الجملة",
                new String[]{"تاجر الجملة", "عدد الشحنات", "💰 المحصّل"}, wRows));
        }

        // آخر الفواتير المدفوعة
        if (!recentPaid.isEmpty()) {
            List<String[]> invRows = recentPaid.stream()
                .map(i -> new String[]{i.id, "من: " + i.fromName, i.date, String.format("%.2f دج", i.amount), i.status})
                .collect(Collectors.toList());
            html.append(htmlTable("🧾 آخر الفواتير المدفوعة",
                new String[]{"رقم الفاتورة", "التاجر", "التاريخ", "المبلغ", "الحالة"}, invRows));
        }

        html.append(htmlFooter());
        openPreview(html.toString(), "تقرير_ناقل_" + driverName);
    }

    // ══════════════════════════════════════════════════════════════
    //  تقرير تاجر التجزئة — يعكس RetailerPages.reportsPage()
    // ══════════════════════════════════════════════════════════════
    public static void exportRetailerReport(String uid, String rName) throws IOException {
        exportRetailerReport(uid, rName, Period.MONTH);
    }

    public static void exportRetailerReport(String uid, String rName, Period period) throws IOException {
        LocalDate now      = LocalDate.now();
        LocalDate fromDate = switch (period) {
            case DAY   -> now;
            case WEEK  -> now.minusDays(6);
            case YEAR  -> now.withDayOfYear(1);
            default    -> now.withDayOfMonth(1);
        };
        final LocalDate fFrom = fromDate;
        String pLbl = switch (period) {
            case DAY  -> "اليوم";
            case WEEK -> "هذا الأسبوع";
            case YEAR -> "هذه السنة";
            default   -> "هذا الشهر";
        };

        // ── بيانات (نفس ما تستخدمه الصفحة) ───────────────────
        List<Invoice> myInvoices = SharedData.invoices.stream()
            .filter(i -> i.toName.equals(rName) || i.fromName.equals(rName))
            .collect(Collectors.toList());
        List<Order> myOrders = SharedData.orders.stream()
            .filter(o -> o.retailerId.equals(uid) || o.retailerName.equals(rName))
            .collect(Collectors.toList());

        double periodSpent = myInvoices.stream()
            .filter(i -> { try { return !LocalDate.parse(dateStr10(i.date)).isBefore(fFrom); } catch (Exception e) { return false; } })
            .mapToDouble(i -> i.amount).sum();
        double totalSpent = myInvoices.stream().mapToDouble(i -> i.amount).sum();
        long periodOrders = myOrders.stream()
            .filter(o -> { try { return !LocalDate.parse(dateStr10(o.date)).isBefore(fFrom); } catch (Exception e) { return false; } })
            .count();
        long completedOrders = myOrders.stream().filter(o -> o.status.equals("مكتمل")).count();
        long pendingOrders   = myOrders.stream().filter(o -> !o.status.equals("مكتمل")).count();
        long distinctProds   = myOrders.stream().flatMap(o -> o.items.stream())
            .map(i -> i.productName).distinct().count();

        // ── أكثر تجار الجملة تعاملاً (مفلتر بالفترة) ─────────
        List<Order> periodOrdersFiltered = myOrders.stream()
            .filter(o -> { try { return !LocalDate.parse(dateStr10(o.date)).isBefore(fFrom); } catch (Exception e) { return false; } })
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());

        Map<String, Double> wTotals = new LinkedHashMap<>();
        for (Order o : periodOrdersFiltered) wTotals.merge(o.wholesalerName, o.totalAmount, Double::sum);
        List<Map.Entry<String, Double>> topW = new ArrayList<>(wTotals.entrySet());
        topW.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        // ── بناء HTML ─────────────────────────────────────────
        StringBuilder html = new StringBuilder();
        html.append(htmlHead("تقرير تاجر التجزئة - " + rName));
        html.append(htmlPageHeader("تقرير مشترياتي", rName, "تاجر التجزئة", periodLabel(period)));

        // KPI صف 1
        html.append(kpiSection(new String[][]{
            {"💰 مشتريات " + pLbl,    fmt(periodSpent)},
            {"📈 إجمالي مشترياتي",    fmt(totalSpent)},
            {"🛒 طلبات " + pLbl,      String.valueOf(periodOrders)}
        }));
        // KPI صف 2
        html.append(kpiSection(new String[][]{
            {"✅ طلبات مكتملة",   String.valueOf(completedOrders)},
            {"⏳ طلبات معلقة",    String.valueOf(pendingOrders)},
            {"🧾 إجمالي فواتيري", String.valueOf(myInvoices.size())},
            {"📦 منتجات اشتريتها", String.valueOf(distinctProds)}
        }));

        // أكثر تجار الجملة تعاملاً
        if (!topW.isEmpty()) {
            List<String[]> wRows = new ArrayList<>();
            for (int i = 0; i < Math.min(5, topW.size()); i++) {
                Map.Entry<String, Double> e = topW.get(i);
                wRows.add(new String[]{"#" + (i + 1), e.getKey(), fmt(e.getValue())});
            }
            html.append(htmlTable("🏪 تجار الجملة الأكثر تعاملاً — " + pLbl,
                new String[]{"#", "التاجر", "الإجمالي"}, wRows));
        }

        // طلباتي في الفترة
        if (!periodOrdersFiltered.isEmpty()) {
            List<String[]> orderRows = periodOrdersFiltered.stream()
                .map(o -> new String[]{o.id, "🏪 " + o.wholesalerName, o.date,
                    o.itemsSummary(), fmt(o.totalAmount), o.status})
                .collect(Collectors.toList());
            html.append(htmlTable("🧾 طلباتي — " + pLbl,
                new String[]{"رقم الطلب", "تاجر الجملة", "التاريخ", "المنتجات", "المبلغ", "الحالة"},
                orderRows));
        } else {
            html.append(infoBox("لا توجد طلبات في هذه الفترة", "#94a3b8"));
        }

        html.append(htmlFooter());
        openPreview(html.toString(), "تقرير_تجزئة_" + rName);
    }

    // ══════════════════════════════════════════════════════════════
    //  تقرير المدير — يعكس ManagerView.reportsPage()
    // ══════════════════════════════════════════════════════════════
    public static void exportManagerReport() throws IOException {
        exportManagerReport(Period.MONTH);
    }

    public static void exportManagerReport(Period period) throws IOException {
        ManagerViewModel vm = new ManagerViewModel();
        String activePeriod = periodText(period);

        double periodSales   = vm.getSalesByPeriod(activePeriod);
        long   periodOrders  = vm.getOrdersByPeriod(activePeriod);
        long   periodShips   = vm.getShipmentsByPeriod(activePeriod);
        double totalSales    = vm.getTotalSales();
        long   totalOrders   = vm.getTotalOrders();
        long   totalShips    = vm.getTotalShipments();
        long   totalProds    = vm.getTotalProducts();
        long   totalUsers    = vm.getTotalUsers();
        double conversion    = vm.getConversionRate();
        double health        = vm.calcMarketHealth();
        double todaySales    = vm.getSalesToday();
        double yestSales     = vm.getSalesYesterday();
        long   todayOrders   = vm.getOrdersToday();
        long   yestOrders    = vm.getOrdersYesterday();
        long   wholesale     = vm.getWholesalerCount();
        long   retailers     = vm.getRetailerCount();
        long   drivers       = vm.getDriverCount();
        long   activeUsers   = vm.getActiveUsers();

        // أفضل تجار الجملة
        Map<String, Double> wholeSales = vm.getWholesalerSalesByPeriod(activePeriod);
        List<Map.Entry<String, Double>> topW = new ArrayList<>();
        if (wholeSales != null) topW.addAll(wholeSales.entrySet());
        topW.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        double totalW = topW.stream().mapToDouble(Map.Entry::getValue).sum();

        // أكثر تجار التجزئة شراءً
        Map<String, Double> retailerMap = vm.getRetailerOrderCountsByPeriod(activePeriod);
        List<Map.Entry<String, Double>> topR = new ArrayList<>();
        if (retailerMap != null) topR.addAll(retailerMap.entrySet());
        topR.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        // توزيع المنتجات
        Map<String, Long> prodTypes = vm.getProductCountByType();

        // ── بناء HTML ─────────────────────────────────────────
        StringBuilder html = new StringBuilder();
        html.append(htmlHead("تقرير المدير الشامل"));
        html.append(htmlPageHeader("تقرير السوق الشامل", "المدير", "مدير النظام", periodLabel(period)));

        String pLabel = switch (period) {
            case DAY  -> "اليوم";
            case WEEK -> "هذا الأسبوع";
            case YEAR -> "هذه السنة";
            default   -> "هذا الشهر";
        };

        // إحصائيات الفترة
        html.append("<div style='padding:12px 24px;'><b style='color:#1a3a5c;font-size:14px;'>📅 إحصائيات " + esc(pLabel) + "</b></div>\n");
        html.append(kpiSection(new String[][]{
            {"💰 مبيعات " + pLabel,        fmt(periodSales)},
            {"🧾 طلبات " + pLabel,         String.valueOf(periodOrders)},
            {"🚚 شحنات " + pLabel,         String.valueOf(periodShips)},
            {"📈 معدل التحويل",             String.format("%.1f%%", conversion)}
        }));

        // الإجماليات
        html.append("<div style='padding:12px 24px;'><b style='color:#1a3a5c;font-size:14px;'>📊 الإجماليات الكاملة</b></div>\n");
        html.append(kpiSection(new String[][]{
            {"💵 إجمالي كل المبيعات", fmt(totalSales)},
            {"👥 المستخدمون",          activeUsers + "/" + totalUsers},
            {"🥦 المنتجات المتاحة",    String.valueOf(totalProds)},
            {"❤ صحة السوق",           String.format("%.1f%%", health)}
        }));

        // مقارنة اليوم بالأمس
        html.append(compareSection("📊 اليوم مقارنةً بالأمس",
            "مبيعات اليوم", todaySales, "أمس", yestSales));

        // توزيع المستخدمين
        html.append(kpiSection(new String[][]{
            {"🏪 تجار الجملة",    String.valueOf(wholesale)},
            {"🛒 تجار التجزئة",  String.valueOf(retailers)},
            {"🚚 الناقلون",      String.valueOf(drivers)},
            {"✅ نشطون",          String.valueOf(activeUsers)}
        }));

        // أفضل تجار الجملة
        if (!topW.isEmpty()) {
            List<String[]> wRows = new ArrayList<>();
            int rk = 1;
            for (Map.Entry<String, Double> e : topW) {
                String medal = rk == 1 ? "🥇" : rk == 2 ? "🥈" : rk == 3 ? "🥉" : rk + ".";
                double pct = totalW > 0 ? e.getValue() / totalW * 100 : 0;
                wRows.add(new String[]{medal + " " + e.getKey(),
                    String.format("%.0f%%", pct), fmt(e.getValue())});
                rk++;
            }
            html.append(htmlTable("🏪 أفضل تجار الجملة — " + pLabel,
                new String[]{"التاجر", "النسبة", "إجمالي مبيعاته"}, wRows));
        }

        // أكثر تجار التجزئة شراءً
        if (!topR.isEmpty()) {
            List<String[]> rRows = new ArrayList<>();
            int rk = 1;
            for (Map.Entry<String, Double> e : topR) {
                String medal = rk == 1 ? "🥇" : rk == 2 ? "🥈" : rk == 3 ? "🥉" : rk + ".";
                rRows.add(new String[]{medal + " " + e.getKey(),
                    String.format("%.0f طلب", e.getValue())});
                rk++;
            }
            html.append(htmlTable("🌟 أكثر تجار التجزئة شراءً — " + pLabel,
                new String[]{"التاجر", "عدد الطلبات"}, rRows));
        }

        // توزيع المنتجات حسب النوع
        if (prodTypes != null && !prodTypes.isEmpty()) {
            long totalPT = prodTypes.values().stream().mapToLong(Long::longValue).sum();
            List<String[]> ptRows = new ArrayList<>();
            for (Map.Entry<String, Long> e : prodTypes.entrySet()) {
                double pct = totalPT > 0 ? e.getValue() * 100.0 / totalPT : 0;
                ptRows.add(new String[]{e.getKey(),
                    e.getValue() + " منتج", String.format("%.0f%%", pct)});
            }
            html.append(htmlTable("📦 توزيع المنتجات حسب النوع",
                new String[]{"النوع", "العدد", "النسبة"}, ptRows));
        }

        html.append(htmlFooter());
        openPreview(html.toString(), "تقرير_المدير");
    }

    // ══════════════════════════════════════════════════════════════
    //  مكوّنات HTML
    // ══════════════════════════════════════════════════════════════
    private static String htmlHead(String title) {
        return "<!DOCTYPE html>\n<html lang=\"ar\">\n<head>\n" +
               "<meta charset=\"UTF-8\">\n" +
               "<title>" + esc(title) + "</title>\n" +
               "<style>\n" +
               "  * { box-sizing: border-box; margin: 0; padding: 0; }\n" +
               "  body { font-family: 'Segoe UI','Arial','Tahoma',sans-serif;\n" +
               "    background:#f0f4f8; color:#1a202c; direction:rtl; font-size:14px;\n" +
               "    -webkit-print-color-adjust:exact; print-color-adjust:exact; }\n" +
               "  .page { max-width:960px; margin:28px auto; background:#fff;\n" +
               "    box-shadow:0 4px 24px rgba(0,0,0,.1); }\n" +
               "  .rpt-hdr { background:#1a3a5c; color:#fff; padding:26px 34px 22px 34px; }\n" +
               "  .mkt-name { font-size:12px; color:#a8c4e0; margin-bottom:5px; }\n" +
               "  .rpt-title { font-size:22px; font-weight:bold; color:#fff; margin-bottom:14px;\n" +
               "    border-bottom:1px solid rgba(255,255,255,.18); padding-bottom:12px; }\n" +
               "  .rpt-meta { display:flex; gap:24px; flex-wrap:wrap; }\n" +
               "  .meta-item .ml { font-size:10px; color:#7fa8c9; margin-bottom:2px; }\n" +
               "  .meta-item .mv { font-size:13px; font-weight:bold; color:#fff; }\n" +
               "  .period-row { margin-top:10px; }\n" +
               "  .period-badge { display:inline-block; background:rgba(255,255,255,.12);\n" +
               "    padding:4px 14px; border-radius:20px; font-size:12px; color:#d4e8ff; }\n" +
               "  .kpis { display:grid; grid-template-columns:repeat(4,1fr); gap:0;\n" +
               "    border-bottom:2px solid #e2e8f0; }\n" +
               "  .kpi { padding:16px 18px; border-left:1px solid #e2e8f0; }\n" +
               "  .kpi:last-child { border-left:none; }\n" +
               "  .kpi-val { font-size:18px; font-weight:bold; color:#1a3a5c; margin-bottom:4px; }\n" +
               "  .kpi-lbl { font-size:11px; color:#64748b; }\n" +
               "  .section { padding:20px 28px; border-bottom:1px solid #e2e8f0; }\n" +
               "  .sec-h { font-size:14px; font-weight:bold; color:#1a3a5c;\n" +
               "    background:#e8f0fa; padding:6px 14px; border-radius:4px;\n" +
               "    border-right:3px solid #1a3a5c; display:inline-block; margin-bottom:14px; }\n" +
               "  table { width:100%; border-collapse:collapse; font-size:13px; }\n" +
               "  thead tr { background:#f1f5f9; }\n" +
               "  th { padding:9px 12px; text-align:right; font-size:11px;\n" +
               "       font-weight:bold; color:#64748b; border-bottom:2px solid #e2e8f0; }\n" +
               "  td { padding:9px 12px; border-bottom:1px solid #f1f5f9; color:#334155; }\n" +
               "  tbody tr:nth-child(even) td { background:#f8fafc; }\n" +
               "  tbody tr:last-child td { border-bottom:none; }\n" +
               "  td.num { font-weight:bold; color:#1a3a5c; }\n" +
               "  .bars { padding:8px 0; }\n" +
               "  .bar-row { display:flex; align-items:center; gap:10px; margin-bottom:8px; }\n" +
               "  .bar-lbl { width:60px; text-align:left; color:#64748b; font-size:11px; direction:ltr; }\n" +
               "  .bar-out { flex:1; background:#f1f5f9; border-radius:5px; height:22px; overflow:hidden; }\n" +
               "  .bar-in  { height:100%; background:#1a3a5c; border-radius:5px; }\n" +
               "  .bar-val { width:120px; text-align:right; font-weight:bold;\n" +
               "    color:#1a3a5c; font-size:12px; }\n" +
               "  .cmp { display:flex; gap:16px; flex-wrap:wrap; }\n" +
               "  .cmp-cell { flex:1; padding:16px 18px; border-radius:10px;\n" +
               "    border:1px solid #e2e8f0; min-width:140px; }\n" +
               "  .cmp-lbl { font-size:11px; color:#64748b; margin-bottom:6px; }\n" +
               "  .cmp-val { font-size:20px; font-weight:bold; color:#1a3a5c; }\n" +
               "  .cmp-diff-up   { font-size:12px; color:#059669; font-weight:bold; margin-top:4px; }\n" +
               "  .cmp-diff-down { font-size:12px; color:#dc2626; font-weight:bold; margin-top:4px; }\n" +
               "  .info-box { padding:12px 18px; border-radius:8px; font-size:13px;\n" +
               "    margin:4px 0; font-weight:bold; }\n" +
               "  .s-paid { color:#065f46; background:#d1fae5; padding:2px 8px;\n" +
               "    border-radius:4px; font-size:11px; }\n" +
               "  .s-pend { color:#92400e; background:#fef3c7; padding:2px 8px;\n" +
               "    border-radius:4px; font-size:11px; }\n" +
               "  .s-comp { color:#065f46; background:#d1fae5; padding:2px 8px;\n" +
               "    border-radius:4px; font-size:11px; }\n" +
               "  .s-wait { color:#92400e; background:#fef3c7; padding:2px 8px;\n" +
               "    border-radius:4px; font-size:11px; }\n" +
               "  .s-canc { color:#991b1b; background:#fee2e2; padding:2px 8px;\n" +
               "    border-radius:4px; font-size:11px; }\n" +
               "  .rpt-ftr { text-align:center; padding:14px 34px;\n" +
               "    color:#94a3b8; font-size:11px; background:#f8fafc;\n" +
               "    border-top:1px solid #e2e8f0; }\n" +
               "  @media print {\n" +
               "    body { background:white; }\n" +
               "    .page { box-shadow:none; margin:0; }\n" +
               "    .rpt-hdr { -webkit-print-color-adjust:exact; print-color-adjust:exact; }\n" +
               "    .section { page-break-inside:avoid; }\n" +
               "  }\n" +
               "  @page { margin:10mm 8mm; size:A4; }\n" +
               "</style>\n</head>\n";
    }

    private static String htmlPageHeader(String title, String name, String role, String period) {
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String mkt = SharedData.currentMarket != null ? SharedData.currentMarket.name : "SouqNet";
        String loc = SharedData.currentMarket != null
            ? SharedData.currentMarket.wilaya + " / " + SharedData.currentMarket.city : "";

        return "<div class='page'>\n" +
               "<div class='rpt-hdr'>\n" +
               "  <div class='mkt-name'>" + esc(mkt) +
               (loc.isEmpty() ? "" : "  &mdash;  " + esc(loc)) + "</div>\n" +
               "  <div class='rpt-title'>" + esc(title) + "</div>\n" +
               "  <div class='rpt-meta'>\n" +
               "    <div class='meta-item'><div class='ml'>" + esc(role) + "</div><div class='mv'>" + esc(name) + "</div></div>\n" +
               "    <div class='meta-item'><div class='ml'>تاريخ التصدير</div><div class='mv'>" + now + "</div></div>\n" +
               "  </div>\n" +
               "  <div class='period-row'><span class='period-badge'>الفترة: " + esc(period) + "</span></div>\n" +
               "</div>\n";
    }

    private static String kpiSection(String[][] kpis) {
        // تكيّف الـ grid مع عدد العناصر
        int cols = Math.min(kpis.length, 4);
        StringBuilder sb = new StringBuilder(
            "<div class='kpis' style='grid-template-columns:repeat(" + cols + ",1fr);'>\n");
        for (String[] k : kpis) {
            sb.append("  <div class='kpi'>")
              .append("<div class='kpi-val'>").append(esc(k[1])).append("</div>")
              .append("<div class='kpi-lbl'>").append(esc(k[0])).append("</div>")
              .append("</div>\n");
        }
        return sb.append("</div>\n").toString();
    }

    private static String compareSection(String sectionTitle, String label1, double val1,
                                          String label2, double val2) {
        boolean up = val1 >= val2;
        double diff = Math.abs(val1 - val2);
        return "<div class='section'>\n" +
               "<span class='sec-h'>" + esc(sectionTitle) + "</span>\n" +
               "<div class='cmp'>\n" +
               "  <div class='cmp-cell' style='border-color:#00e5a044;background:#00e5a008;'>\n" +
               "    <div class='cmp-lbl'>" + esc(label1) + "</div>\n" +
               "    <div class='cmp-val' style='color:#059669;'>" + fmt(val1) + "</div>\n" +
               "  </div>\n" +
               "  <div class='cmp-cell'>\n" +
               "    <div class='cmp-lbl'>" + esc(label2) + "</div>\n" +
               "    <div class='cmp-val'>" + fmt(val2) + "</div>\n" +
               "  </div>\n" +
               "  <div class='cmp-cell' style='border-color:" + (up ? "#00e5a044" : "#dc262644") +
               ";background:" + (up ? "#00e5a008" : "#dc26260a") + ";'>\n" +
               "    <div class='cmp-lbl'>الفرق</div>\n" +
               "    <div class='cmp-val' style='color:" + (up ? "#059669" : "#dc2626") + ";'>" +
               (up ? "▲ +" : "▼ -") + fmt(diff) + "</div>\n" +
               "  </div>\n" +
               "</div></div>\n";
    }

    private static String barChart(List<String[]> data, String chartTitle) {
        // ✅ إصلاح: نتحقق أولاً هل كل القيم صفر أم لا
        double maxV = data.stream()
            .mapToDouble(r -> { try { return Double.parseDouble(r[1]); } catch (Exception e) { return 0; }})
            .max().orElse(0);

        // إذا كانت كل القيم صفراً نعرض رسالة بدلاً من أشرطة فارغة
        if (maxV <= 0) {
            System.out.println("[ReportExporter] barChart: كل القيم صفر — عرض رسالة بدلاً من الرسم");
            return "<div class='section'>\n" +
                   "<span class='sec-h'>" + esc(chartTitle) + "</span>\n" +
                   "<div style='color:#94a3b8;font-size:13px;padding:16px 0;'>لا توجد مبيعات في هذه الفترة</div>\n" +
                   "</div>\n";
        }
        final double fmax = maxV;

        StringBuilder sb = new StringBuilder("<div class='section'>\n");
        sb.append("<span class='sec-h'>").append(esc(chartTitle)).append("</span>\n");
        sb.append("<div class='bars'>\n");
        for (String[] row : data) {
            double v = 0; try { v = Double.parseDouble(row[1]); } catch (Exception ignored) {}

            // ✅ إصلاح: أشرطة القيم الصفرية تظهر كخط رفيع مع نص "0 دج"
            // أشرطة القيم الحقيقية تظهر بنسبة صحيحة
            int pct = (int)(v / fmax * 100);
            if (pct < 2 && v > 0) pct = 2; // حد أدنى مرئي للقيم الصغيرة جداً

            String barStyle = pct == 0
                ? "width:2%;background:#e2e8f0;"   // شريط رمادي خفيف للصفر
                : "width:" + pct + "%;";

            sb.append("  <div class='bar-row'>")
              .append("<span class='bar-lbl'>").append(esc(row[0])).append("</span>")
              .append("<div class='bar-out'><div class='bar-in' style='").append(barStyle).append("'></div></div>")
              .append("<span class='bar-val'>").append(String.format("%.0f دج", v)).append("</span>")
              .append("</div>\n");
        }
        return sb.append("</div></div>\n").toString();
    }

    private static String htmlTable(String tableTitle, String[] headers, List<String[]> rows) {
        StringBuilder sb = new StringBuilder("<div class='section'>\n");
        sb.append("<span class='sec-h'>").append(esc(tableTitle)).append("</span>\n");
        if (rows.isEmpty()) {
            sb.append("<p style='color:#94a3b8;font-size:13px;'>لا توجد بيانات</p>\n");
        } else {
            sb.append("<table>\n<thead><tr>");
            for (String h : headers) sb.append("<th>").append(esc(h)).append("</th>");
            sb.append("</tr></thead>\n<tbody>\n");
            for (String[] row : rows) {
                sb.append("<tr>");
                for (String cell : row) {
                    String cls = "";
                    String display;
                    if (cell.equals("مدفوعة"))      display = "<span class='s-paid'>مدفوعة</span>";
                    else if (cell.equals("معلقة"))   display = "<span class='s-pend'>معلقة</span>";
                    else if (cell.equals("مكتمل"))   display = "<span class='s-comp'>✅ مكتمل</span>";
                    else if (cell.equals("قيد الانتظار")) display = "<span class='s-wait'>⏳ قيد الانتظار</span>";
                    else if (cell.equals("ملغي"))    display = "<span class='s-canc'>❌ ملغي</span>";
                    else {
                        display = esc(cell);
                        try { Double.parseDouble(cell.replace(" دج","").replace(",","")); cls = " class='num'"; } catch (Exception ignored) {}
                    }
                    sb.append("<td").append(cls).append(">").append(display).append("</td>");
                }
                sb.append("</tr>\n");
            }
            sb.append("</tbody>\n</table>\n");
        }
        return sb.append("</div>\n").toString();
    }

    private static String infoBox(String msg, String color) {
        return "<div class='section'><div class='info-box' style='background:" + color + "22;" +
               "color:" + color + ";border:1px solid " + color + "55;'>" + esc(msg) + "</div></div>\n";
    }

    private static String htmlFooter() {
        String mkt = SharedData.currentMarket != null ? SharedData.currentMarket.name : "SouqNet";
        return "<div class='rpt-ftr'>" + esc(mkt) +
               " | اضغط Ctrl+P لحفظ التقرير كـ PDF</div>\n" +
               "</div>\n";
    }

    // ══════════════════════════════════════════════════════════════
    //  نافذة المعاينة
    // ══════════════════════════════════════════════════════════════
    private static void openPreview(String html, String baseName) {
        // ✅ إصلاح: نتأكد أننا على FX thread وأن HTML حُدِّث للتو
        javafx.application.Platform.runLater(() -> showPreviewWindow(html, baseName));
    }

    private static void showPreviewWindow(String html, String baseName) {
        javafx.stage.Stage stage = new javafx.stage.Stage();
        stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        stage.setTitle("معاينة التقرير — " + baseName);
        stage.setWidth(1060); stage.setHeight(800);
        stage.setMinWidth(780); stage.setMinHeight(560);

        javafx.scene.web.WebView webView = new javafx.scene.web.WebView();
        javafx.scene.web.WebEngine engine = webView.getEngine();

        javafx.scene.control.Button printBtn = new javafx.scene.control.Button("طباعة / حفظ PDF");
        printBtn.setStyle(btnSt("#1a3a5c", "white")); printBtn.setDisable(true);

        javafx.scene.control.Button closeBtn = new javafx.scene.control.Button("إغلاق");
        closeBtn.setStyle(btnSt("#f1f5f9", "#475569") +
            "-fx-border-color:#cbd5e1;-fx-border-radius:6;-fx-border-width:1;");

        javafx.scene.control.Label statusLbl = new javafx.scene.control.Label("جاري التحميل...");
        statusLbl.setStyle("-fx-font-size:11px;-fx-text-fill:#94a3b8;");

        javafx.scene.control.Label titleLbl = new javafx.scene.control.Label(baseName);
        titleLbl.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:#334155;");

        javafx.scene.layout.Region sp = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(sp, javafx.scene.layout.Priority.ALWAYS);

        javafx.scene.layout.HBox toolbar = new javafx.scene.layout.HBox(10,
            titleLbl, statusLbl, sp, printBtn, closeBtn);
        toolbar.setStyle("-fx-background-color:#fff;-fx-padding:12 20;" +
                         "-fx-border-color:#e2e8f0;-fx-border-width:0 0 1.5 0;");
        toolbar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        javafx.scene.layout.VBox root = new javafx.scene.layout.VBox(toolbar, webView);
        javafx.scene.layout.VBox.setVgrow(webView, javafx.scene.layout.Priority.ALWAYS);
        stage.setScene(new javafx.scene.Scene(root));

        engine.getLoadWorker().stateProperty().addListener((o, ov, nv) -> {
            if (nv == javafx.concurrent.Worker.State.SUCCEEDED) {
                printBtn.setDisable(false);
                statusLbl.setText("جاهز");
                statusLbl.setStyle("-fx-font-size:11px;-fx-text-fill:#059669;");
            }
        });

        printBtn.setOnAction(ev -> {
            javafx.print.PrinterJob job = javafx.print.PrinterJob.createPrinterJob();
            if (job != null) {
                javafx.print.PageLayout pl = job.getPrinter().createPageLayout(
                    javafx.print.Paper.A4, javafx.print.PageOrientation.PORTRAIT,
                    javafx.print.Printer.MarginType.DEFAULT);
                job.getJobSettings().setPageLayout(pl);
                if (job.showPrintDialog(stage)) {
                    engine.print(job);
                    job.endJob();
                }
            }
        });

        closeBtn.setOnAction(ev -> stage.close());
        // تحميل HTML بترميز UTF-8 صريح عبر data URI لتفادي مشكلة الاستفهامات
        String encoded = java.util.Base64.getEncoder()
            .encodeToString(html.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        engine.load("data:text/html;charset=utf-8;base64," + encoded);
        stage.show();
    }

    private static String btnSt(String bg, String fg) {
        return "-fx-background-color:" + bg + ";-fx-text-fill:" + fg + ";" +
               "-fx-font-size:13px;-fx-font-weight:bold;" +
               "-fx-background-radius:6;-fx-padding:9 18;-fx-cursor:hand;";
    }

    public static String getOutputDirPath() {
        return Path.of(System.getProperty("user.home"), "سوق_التقارير").toAbsolutePath().toString();
    }

    private static Path getOutputDir() throws IOException {
        Path dir = Path.of(System.getProperty("user.home"), "سوق_التقارير");
        if (!Files.exists(dir)) Files.createDirectories(dir);
        return dir;
    }

    /** يُعيد أول 10 أحرف من التاريخ (yyyy-MM-dd) للتعامل مع timestamps */
    private static String dateStr10(String date) {
        if (date == null || date.length() < 10) return "";
        return date.substring(0, 10);
    }

    private static String fmt(double v) { return String.format("%.2f دج", v); }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                .replace("\"","&quot;").replace("'","&#39;");
    }
}
