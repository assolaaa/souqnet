package com.market.viewmodel;

import com.market.model.*;
import com.market.repository.*;
import com.market.util.*;
import com.market.util.SupabaseSync;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * DriverViewModel — منطق أعمال الناقل
 */
public class DriverViewModel {

    private final InvoiceRepository  invoiceRepo  = new InvoiceRepository();
    private final ShipmentRepository shipmentRepo = new ShipmentRepository();

    private final String uid;
    private final String name;

    public DriverViewModel() {
        this.uid  = Session.get().username;
        this.name = Session.getName();
    }

    /** constructor للاستدعاء الخارجي (مثل التقارير) */
    public DriverViewModel(String uid, String name) {
        this.uid  = uid;
        this.name = name;
    }

    // ══════════════════════════════════════════════════════════
    //  INVOICES — فواتيري
    // ══════════════════════════════════════════════════════════

    public List<Invoice> getMyInvoices() {
        return invoiceRepo.getByDriver(uid).stream()
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public double getTotalEarned() {
        return invoiceRepo.getByDriver(uid).stream()
            .filter(i -> i.status.equals("مدفوعة")).mapToDouble(i -> {
                ShipmentData s = SharedData.shipments.stream()
                    .filter(sh -> sh.id.equals(i.relatedOrderId)).findFirst().orElse(null);
                return s != null ? SharedData.calcDriverDue(s) : i.amount;
            }).sum();
    }

    public double getPendingAmount() {
        return invoiceRepo.getByDriver(uid).stream()
            .filter(i -> !i.status.equals("مدفوعة")).mapToDouble(i -> i.amount).sum();
    }

    public long getPaidCount() {
        return invoiceRepo.getByDriver(uid).stream()
            .filter(i -> i.status.equals("مدفوعة")).count();
    }

    public long getPendingCount() {
        return invoiceRepo.getByDriver(uid).stream()
            .filter(i -> !i.status.equals("مدفوعة")).count();
    }

    /** الحصول على تفاصيل الشحنة المرتبطة بالفاتورة */
    public Optional<ShipmentData> getShipmentForInvoice(Invoice inv) {
        return shipmentRepo.findById(inv.relatedOrderId != null ? inv.relatedOrderId : "");
    }

    // ══════════════════════════════════════════════════════════
    //  WHOLESALERS — تجار الجملة الذين عملت معهم
    // ══════════════════════════════════════════════════════════

    public List<ShipmentData> getMyShipments() {
        return shipmentRepo.getByDriver(uid).stream()
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    /** ملخص لكل تاجر جملة عملت معه */
    public Map<String, double[]> getWholesalerSummary() {
        // [0]=عدد الشحنات [1]=إجمالي المكتسب
        Map<String, double[]> summary = new LinkedHashMap<>();
        for (ShipmentData s : shipmentRepo.getByDriver(uid)) {
            summary.computeIfAbsent(s.wholesalerName, k -> new double[]{0, 0});
            summary.get(s.wholesalerName)[0]++;
        }
        for (Invoice inv : invoiceRepo.getByDriver(uid)) {
            if (inv.status.equals("مدفوعة")) {
                // ربط بالشحنة لمعرفة اسم تاجر الجملة
                shipmentRepo.findById(inv.relatedOrderId != null ? inv.relatedOrderId : "")
                    .ifPresent(s -> {
                        summary.computeIfAbsent(s.wholesalerName, k -> new double[]{0, 0});
                        double net = SharedData.calcDriverDue(s);
                        summary.get(s.wholesalerName)[1] += net;
                    });
            }
        }
        return summary;
    }

    public String getUid()  { return uid;  }
    public String getName() { return name; }

    // ══════════════════════════════════════════════════════════
    //  تحديث البيانات من قاعدة البيانات
    // ══════════════════════════════════════════════════════════

    /** تحديث الفواتير والشحنات من Supabase — يُستدعى عند فتح صفحة التقارير */
    public CompletableFuture<Void> refreshFromDB() {
        return CompletableFuture.completedFuture(null);
        }

    // ══════════════════════════════════════════════════════════
    //  بيانات التقارير
    // ══════════════════════════════════════════════════════════

    /** أرباح الناقل في فترة زمنية معينة */
    public double getEarningsInPeriod(java.time.LocalDate from, java.time.LocalDate to) {
        return invoiceRepo.getByDriver(uid).stream()
            .filter(i -> i.status.equals("مدفوعة"))
            .filter(i -> {
                try {
                    String ds = i.date != null && i.date.length() > 10 ? i.date.substring(0, 10) : i.date;
                    java.time.LocalDate d = java.time.LocalDate.parse(ds);
                    return !d.isBefore(from) && !d.isAfter(to);
                } catch (Exception e) { return false; }
            })
            .mapToDouble(i -> {
                ShipmentData s = SharedData.shipments.stream()
                    .filter(sh -> sh.id.equals(i.relatedOrderId)).findFirst().orElse(null);
                return s != null ? SharedData.calcDriverDue(s) : i.amount;
            }).sum();
    }

    /** أرباح الناقل لكل شهر — آخر 6 أشهر */
    public List<double[]> getMonthlyEarnings() {
        List<double[]> result = new ArrayList<>();
        java.time.LocalDate now = java.time.LocalDate.now();
        for (int i = 5; i >= 0; i--) {
            java.time.LocalDate monthStart = now.minusMonths(i).withDayOfMonth(1);
            java.time.LocalDate monthEnd   = monthStart.plusMonths(1).minusDays(1);
            String monthLabel = monthStart.toString().substring(0, 7);
            double earnings = getEarningsInPeriod(monthStart, monthEnd);
            result.add(new double[]{Double.parseDouble(monthLabel.replace("-", ".")), earnings});
        }
        return result;
    }

    /** أرباح الناقل لكل أسبوع — آخر 7 أيام */
    public List<double[]> getDailyEarnings7Days() {
        List<double[]> result = new ArrayList<>();
        java.time.LocalDate now = java.time.LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            java.time.LocalDate day = now.minusDays(i);
            double v = invoiceRepo.getByDriver(uid).stream()
                .filter(iv -> iv.status.equals("مدفوعة") && iv.date != null && iv.date.startsWith(day.toString()))
                .mapToDouble(iv -> {
                    ShipmentData s = SharedData.shipments.stream()
                        .filter(sh -> sh.id.equals(iv.relatedOrderId)).findFirst().orElse(null);
                    return s != null ? SharedData.calcDriverDue(s) : iv.amount;
                }).sum();
            result.add(new double[]{i, v});
        }
        return result;
    }

    /** إجمالي الصافي المقدّر للفواتير المعلقة */
    public double getPendingEstimated() {
        double total = 0;
        for (Invoice inv : invoiceRepo.getByDriver(uid)) {
            if (inv.status.equals("معلقة")) {
                ShipmentData ship = shipmentRepo.findById(
                    inv.relatedOrderId != null ? inv.relatedOrderId : "").orElse(null);
                total += SharedData.calcDriverNet(ship);
            }
        }
        return total;
    }

    /** ملخص أرباح الناقل حسب تاجر الجملة */
    public Map<String, double[]> getEarningsByWholesaler() {
        Map<String, double[]> result = new LinkedHashMap<>();
        for (ShipmentData s : shipmentRepo.getByDriver(uid)) {
            result.computeIfAbsent(s.wholesalerName, k -> new double[]{0, 0, 0});
            result.get(s.wholesalerName)[1]++; // عدد الشحنات
            // الأرباح المدفوعة لهذا التاجر
            invoiceRepo.getByDriver(uid).stream()
                .filter(inv -> inv.status.equals("مدفوعة") && inv.fromName.equals(s.wholesalerName)
                            && inv.relatedOrderId.equals(s.id))
                .forEach(inv -> result.get(s.wholesalerName)[0] += SharedData.calcDriverDue(s));
            // الصافي المتوقع للشحنات المعلقة
            invoiceRepo.getByDriver(uid).stream()
                .filter(inv -> inv.status.equals("معلقة") && inv.relatedOrderId.equals(s.id))
                .forEach(inv -> result.get(s.wholesalerName)[2] += SharedData.calcDriverNet(s));
        }
        return result;
    }

    /** المنتجات التي نقلها الناقل — إجمالي الكغ والصناديق */
    public Map<String, double[]> getProductStats() {
        Map<String, double[]> result = new LinkedHashMap<>();
        for (ShipmentData s : shipmentRepo.getByDriver(uid)) {
            for (ShipmentData.ShipmentItem item : s.items) {
                result.computeIfAbsent(item.productName, k -> new double[]{0, 0});
                result.get(item.productName)[0] += item.quantity;      // صناديق
                result.get(item.productName)[1] += item.totalKg();     // كغ
            }
        }
        return result;
    }
}
