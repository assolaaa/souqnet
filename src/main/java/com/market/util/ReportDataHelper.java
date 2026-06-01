package com.market.util;

import com.market.model.Invoice;
import com.market.model.Order;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * ReportDataHelper — المصدر الموحّد لبيانات التقارير
 *
 * ✅ يجلب البيانات مباشرة من SharedData (لا cache، لا نسخة قديمة)
 * ✅ يفلتر الطلبات المكتملة فقط
 * ✅ يعالج كل صيغ التاريخ (yyyy-MM-dd و timestamps)
 * ✅ يسجّل console logs لكل خطوة للتتبع
 */
public class ReportDataHelper {

    // ═══════════════════════════════════════════════════════════
    //  فلترة التاريخ
    // ═══════════════════════════════════════════════════════════

    /**
     * يُعيد أول 10 أحرف من أي صيغة تاريخ (yyyy-MM-dd أو timestamp)
     */
    public static String toDateStr(String rawDate) {
        if (rawDate == null || rawDate.length() < 10) return "";
        return rawDate.substring(0, 10);
    }

    /**
     * يتحقق من أن التاريخ ضمن نطاق [from, to]
     */
    public static boolean isInRange(String rawDate, LocalDate from, LocalDate to) {
        try {
            String ds = toDateStr(rawDate);
            if (ds.isEmpty()) return false;
            LocalDate d = LocalDate.parse(ds);
            return !d.isBefore(from) && !d.isAfter(to);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * يتحقق من أن التاريخ >= from
     */
    public static boolean isOnOrAfter(String rawDate, LocalDate from) {
        try {
            String ds = toDateStr(rawDate);
            if (ds.isEmpty()) return false;
            return !LocalDate.parse(ds).isBefore(from);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * يتحقق من أن التاريخ يبدأ بالسلسلة المعطاة (yyyy-MM-dd أو yyyy-MM)
     */
    public static boolean startsWith(String rawDate, String prefix) {
        if (rawDate == null || prefix == null) return false;
        return rawDate.startsWith(prefix);
    }

    // ═══════════════════════════════════════════════════════════
    //  جلب الفواتير من SharedData مباشرة (لا cache)
    // ═══════════════════════════════════════════════════════════

    /**
     * فواتير البيع لتاجر جملة معين — مباشرة من SharedData
     */
    public static List<Invoice> getSalesInvoices(String wholesalerName) {
        List<Invoice> result = SharedData.invoices.stream()
            .filter(i -> "بيع".equals(i.type) && wholesalerName.equals(i.fromName))
            .collect(Collectors.toList());

        System.out.println("[ReportDataHelper] getSalesInvoices('" + wholesalerName + "')"
            + " → " + result.size() + " فاتورة من أصل " + SharedData.invoices.size());
        return result;
    }

    /**
     * كل فواتير البيع في النظام
     */
    public static List<Invoice> getAllSalesInvoices() {
        List<Invoice> result = SharedData.invoices.stream()
            .filter(i -> "بيع".equals(i.type))
            .collect(Collectors.toList());

        System.out.println("[ReportDataHelper] getAllSalesInvoices()"
            + " → " + result.size() + " من " + SharedData.invoices.size());
        return result;
    }

    /**
     * الطلبات المكتملة فقط لتاجر جملة
     */
    public static List<Order> getCompletedOrders(String wholesalerId) {
        List<Order> allOrders = SharedData.orders.stream()
            .filter(o -> wholesalerId.equals(o.wholesalerId))
            .collect(Collectors.toList());

        List<Order> completed = allOrders.stream()
            .filter(o -> "مكتمل".equals(o.status))
            .collect(Collectors.toList());

        System.out.println("[ReportDataHelper] getCompletedOrders('" + wholesalerId + "')"
            + " → " + completed.size() + " مكتمل من أصل " + allOrders.size());
        return completed;
    }

    // ═══════════════════════════════════════════════════════════
    //  بيانات الرسم البياني (آخر 7 أيام) — المصدر الموحّد
    // ═══════════════════════════════════════════════════════════

    /**
     * يحسب مبيعات كل يوم من آخر 7 أيام لتاجر جملة معين.
     *
     * يُستخدَم في Dashboard و PDF على حدٍّ سواء
     * → ضمان 100% توافق القيم بين الواجهتين
     *
     * @return قائمة من [تسمية_اليوم, قيمة_المبيعات, تاريخ_yyyy-MM-dd]
     */
    public static List<DayData> getLast7DaysSales(String wholesalerName) {
        LocalDate today = LocalDate.now();
        List<Invoice> sales = getSalesInvoices(wholesalerName);

        System.out.println("[ReportDataHelper] getLast7DaysSales — اليوم: " + today);

        List<DayData> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            String dayStr = day.toString(); // yyyy-MM-dd

            double total = sales.stream()
                .filter(iv -> iv.date != null && iv.date.startsWith(dayStr))
                .mapToDouble(iv -> iv.amount)
                .sum();

            String label = day.getDayOfMonth() + "/" + day.getMonthValue();
            result.add(new DayData(label, dayStr, total));

            System.out.println("  [يوم " + dayStr + "] label=" + label + " → " + total + " دج");
        }

        double totalAll = result.stream().mapToDouble(d -> d.value).sum();
        System.out.println("[ReportDataHelper] getLast7DaysSales — المجموع الكلي: " + totalAll + " دج");
        return result;
    }

    /**
     * آخر 7 أيام لكل الفواتير (للمدير)
     */
    public static List<DayData> getLast7DaysSalesAll() {
        LocalDate today = LocalDate.now();
        List<Invoice> sales = getAllSalesInvoices();

        System.out.println("[ReportDataHelper] getLast7DaysSalesAll — اليوم: " + today
            + " | إجمالي فواتير البيع: " + sales.size());

        List<DayData> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            String dayStr = day.toString();
            double total = sales.stream()
                .filter(iv -> iv.date != null && iv.date.startsWith(dayStr))
                .mapToDouble(iv -> iv.amount).sum();
            String label = day.getDayOfMonth() + "/" + day.getMonthValue();
            result.add(new DayData(label, dayStr, total));
            System.out.println("  [يوم " + dayStr + "] → " + total + " دج");
        }
        return result;
    }

    // ═══════════════════════════════════════════════════════════
    //  مبيعات اليوم والأمس
    // ═══════════════════════════════════════════════════════════

    public static double getTodaySales(String wholesalerName) {
        String today = LocalDate.now().toString();
        double val = getSalesInvoices(wholesalerName).stream()
            .filter(i -> i.date != null && i.date.startsWith(today))
            .mapToDouble(i -> i.amount).sum();
        System.out.println("[ReportDataHelper] getTodaySales('" + wholesalerName + "') → " + val);
        return val;
    }

    public static double getYesterdaySales(String wholesalerName) {
        String yesterday = LocalDate.now().minusDays(1).toString();
        double val = getSalesInvoices(wholesalerName).stream()
            .filter(i -> i.date != null && i.date.startsWith(yesterday))
            .mapToDouble(i -> i.amount).sum();
        System.out.println("[ReportDataHelper] getYesterdaySales('" + wholesalerName + "') → " + val);
        return val;
    }

    // ═══════════════════════════════════════════════════════════
    //  Data class
    // ═══════════════════════════════════════════════════════════

    public static class DayData {
        public final String label;     // "17/5"
        public final String dateStr;   // "2026-05-17"
        public final double value;     // المبيعات بالدج

        public DayData(String label, String dateStr, double value) {
            this.label   = label;
            this.dateStr = dateStr;
            this.value   = value;
        }
    }
}
