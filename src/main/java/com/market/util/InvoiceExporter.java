package com.market.util;

import com.market.model.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * تصدير الفواتير — HTML + PrinterJob
 *
 * إصلاحات:
 * 1) فاتورة شراء تاجر الجملة: تجلب ShipmentData إذا لم يكن هناك Order مرتبط
 * 2) مشكلة الخط عند PDF: استخدام CSS font-face محلي (system-ui / Arabic fallback)
 *    بدلاً من Google Fonts الذي يحتاج إنترنت وقت الطباعة
 * 3) زر الإغلاق والطباعة بنص عربي فقط (لا Emoji)
 */
public class InvoiceExporter {

    // ══════════════════════════════════════════════════════════
    //  دوال التصدير العامة
    // ══════════════════════════════════════════════════════════

    /** فاتورة الناقل */
    public static void exportDriverInvoice(Invoice inv, ShipmentData ship) {
        String title = "فاتورة الناقل";
        StringBuilder html = new StringBuilder();
        html.append(htmlHead(title));
        html.append("<body dir='rtl'>\n<div class='page'>\n");
        html.append(pageHeader(title, inv));

        if (ship != null) {
            // ── قسم 1: تفاصيل المنتج (الشحنة) ────────────────────
            html.append("<div class='section'>\n");
            html.append("<div class='sec-title'><span class='badge'>تفاصيل المنتجات</span>");
            html.append("<span class='sec-sub'>").append(esc(ship.id)).append("</span></div>\n");
            html.append("<table>\n<thead><tr>");
            html.append("<th>المنتج</th><th>نوع الصندوق</th><th>الصناديق</th><th>الكمية (كغ)</th><th>سعر الكغ</th><th>الإجمالي</th>");
            html.append("</tr></thead>\n<tbody>\n");
            for (ShipmentData.ShipmentItem item : ship.items) {
                html.append("<tr>")
                    .append("<td>").append(esc(item.productName)).append("</td>")
                    .append("<td>").append(esc(item.boxType != null ? item.boxType : "صندوق كبير")).append("</td>")
                    .append("<td>").append((int) item.quantity).append(" صندوق</td>")
                    .append("<td>").append((int) item.totalKg()).append(" كغ</td>")
                    .append("<td>").append(fmt(item.pricePerKg)).append("</td>")
                    .append("<td class='amt'>").append(fmt(item.total())).append("</td>")
                    .append("</tr>\n");
            }
            html.append("</tbody>\n</table>\n</div>\n");

            // ── قسم 2: تفاصيل الحساب ──
            double totalKg    = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::totalKg).sum();
            double itemsTotal = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::total).sum();

            // مجموع السعر الخاص الكلي (بدون تفصيل)
            List<double[]> priceSegments = buildPriceSegments(ship, totalKg);
            double totalSpecialPrice = priceSegments.stream()
                .mapToDouble(seg -> seg[0] * seg[1])
                .sum();

            html.append("<div class='section'>\n");
            html.append("<div class='sec-title'><span class='badge'>تفاصيل الحساب</span></div>\n");
            html.append("<div class='calc'>\n");
            html.append(calcRow("مجموع فواتير تجار التجزئة", fmt(itemsTotal), false));
            html.append(calcRow("السعر الخاص", "- " + fmt(totalSpecialPrice), true));
            html.append(calcRow("أجور العمال", "- " + fmt(ship.unloadingCost), true));
            html.append(calcRow("ضريبة السوق", "- " + fmt(ship.marketTax), true));
            html.append("</div>\n</div>\n");
        }

        html.append(totalRow("صافي الناقل", inv.amount, "green"));
        html.append(statusBadge(inv.status));
        html.append(pageFooter());
        html.append("</div>\n</body></html>");
        openWindow(html.toString(), "فاتورة الناقل - " + inv.id);
    }

    /**
     * بناء شرائح السعر الخاص للفاتورة.
     * يدمج تاريخ الأسعار مع السعر الحالي للكغ المتبقية.
     */
    private static java.util.List<double[]> buildPriceSegments(ShipmentData ship, double totalKg) {
        // دمج السجلات بنفس السعر أولاً
        java.util.LinkedHashMap<Double, Double> merged = new java.util.LinkedHashMap<>();
        for (double[] entry : ship.specialPriceHistory) {
            double key = Math.round(entry[0] * 1000.0) / 1000.0;
            merged.merge(key, entry[1], Double::sum);
        }
        java.util.List<double[]> segments = new java.util.ArrayList<>();
        double allocatedKg = 0;
        for (java.util.Map.Entry<Double, Double> me : merged.entrySet()) {
            double kg = Math.min(me.getValue(), totalKg - allocatedKg);
            if (kg > 0.01) {
                segments.add(new double[]{me.getKey(), kg});
                allocatedKg += kg;
            } else if (me.getValue() <= 0.01) {
                segments.add(new double[]{me.getKey(), 0});
            }
        }
        double remaining = totalKg - allocatedKg;
        if (remaining > 0.01 && ship.profitMarginPerKg > 0) {
            segments.add(new double[]{ship.profitMarginPerKg, remaining});
        } else if (segments.isEmpty() && ship.profitMarginPerKg > 0) {
            segments.add(new double[]{ship.profitMarginPerKg, totalKg});
        }
        return segments;
    }

    /** فاتورة تاجر التجزئة */
    public static void exportRetailerInvoice(Invoice inv, Order order) {
        String title = "فاتورة تاجر التجزئة";
        StringBuilder html = new StringBuilder();
        html.append(htmlHead(title));
        html.append("<body dir='rtl'>\n<div class='page'>\n");
        html.append(pageHeader(title, inv));

        if (order != null && !order.items.isEmpty()) {
            html.append("<div class='section'>\n");
            html.append("<div class='sec-title'><span class='badge'>تفاصيل المنتجات</span></div>\n");
            html.append("<table>\n<thead><tr>");
            html.append("<th>المنتج</th><th>سعر الكيلو</th><th>الكمية</th><th>الإجمالي</th>");
            html.append("</tr></thead>\n<tbody>\n");
            for (Order.OrderItem item : order.items) {
                html.append("<tr>")
                    .append("<td>").append(esc(item.productName)).append("</td>")
                    .append("<td>").append(fmt(item.price)).append("</td>")
                    .append("<td>").append(item.quantity).append(" صندوق</td>")
                    .append("<td class='amt'>").append(fmt(item.price * item.quantity)).append("</td>")
                    .append("</tr>\n");
            }
            html.append("</tbody>\n</table>\n</div>\n");
        }

        html.append(totalRow("الإجمالي", inv.amount, "blue"));
        html.append(statusBadge(inv.status));
        html.append(pageFooter());
        html.append("</div>\n</body></html>");
        openWindow(html.toString(), "فاتورة تجزئة - " + inv.id);
    }

    /**
     * فاتورة تاجر الجملة — فواتير الشراء بتفاصيل كاملة مثل فاتورة الناقل
     */
    public static void exportWholesalerInvoice(Invoice inv, Order order) {
        String title = "فاتورة تاجر الجملة";
        StringBuilder html = new StringBuilder();
        html.append(htmlHead(title));
        html.append("<body dir='rtl'>\n<div class='page'>\n");
        html.append(pageHeader(title, inv));

        if (order != null && !order.items.isEmpty()) {
            // ── فاتورة بيع — عرض بنود الطلب ────────────────────────────
            html.append("<div class='section'>\n");
            html.append("<div class='sec-title'><span class='badge'>تفاصيل الطلب</span></div>\n");
            html.append("<table>\n<thead><tr>");
            html.append("<th>المنتج</th><th>سعر الصندوق</th><th>الكمية</th><th>الإجمالي</th>");
            html.append("</tr></thead>\n<tbody>\n");
            for (Order.OrderItem item : order.items) {
                html.append("<tr>")
                    .append("<td>").append(esc(item.productName)).append("</td>")
                    .append("<td>").append(fmt(item.price)).append("</td>")
                    .append("<td>").append(item.quantity).append(" صندوق</td>")
                    .append("<td class='amt'>").append(fmt(item.price * item.quantity)).append("</td>")
                    .append("</tr>\n");
            }
            html.append("</tbody>\n</table>\n</div>\n");
            html.append(totalRow("الإجمالي", inv.amount, "purple"));

        } else if (inv.type.equals("شراء") && inv.relatedOrderId != null) {
            // ── فاتورة شراء — تفاصيل كاملة من ShipmentData ─────────────
            ShipmentData ship = SharedData.shipments.stream()
                .filter(s -> s.id.equals(inv.relatedOrderId)).findFirst().orElse(null);

            if (ship != null && !ship.items.isEmpty()) {

                // ── قسم 1: معلومات الشحنة والناقل ───────────────────────
                html.append("<div class='section'>\n");
                html.append("<div class='sec-title'><span class='badge'>معلومات الشحنة</span>");
                html.append("<span class='sec-sub'>").append(esc(ship.id)).append("</span></div>\n");
                html.append("<div class='info-grid'>\n");
                html.append(infoCell("الناقل", ship.driverName != null ? ship.driverName : "—"));
                html.append(infoCell("هاتف الناقل", ship.driverPhone != null && !ship.driverPhone.isEmpty() ? ship.driverPhone : "—"));
                html.append(infoCell("تاريخ الشحنة", ship.date != null ? ship.date : "—"));
                html.append(infoCell("الحالة", ship.status != null ? ship.status : "—"));
                html.append("</div>\n</div>\n");

                // ── قسم 2: تفاصيل المنتجات ───────────────────────────────
                html.append("<div class='section'>\n");
                html.append("<div class='sec-title'><span class='badge'>تفاصيل المنتجات</span></div>\n");
                html.append("<table>\n<thead><tr>");
                html.append("<th>المنتج</th><th>نوع الصندوق</th><th>الصناديق</th><th>الكمية (كغ)</th><th>سعر الكغ</th><th>الإجمالي</th>");
                html.append("</tr></thead>\n<tbody>\n");
                for (ShipmentData.ShipmentItem item : ship.items) {
                    html.append("<tr>")
                        .append("<td>").append(esc(item.productName)).append("</td>")
                        .append("<td>").append(esc(item.boxType != null ? item.boxType : "صندوق كبير")).append("</td>")
                        .append("<td>").append((int) item.quantity).append(" صندوق</td>")
                        .append("<td>").append((int) item.totalKg()).append(" كغ</td>")
                        .append("<td>").append(fmt(item.pricePerKg)).append("</td>")
                        .append("<td class='amt'>").append(fmt(item.total())).append("</td>")
                        .append("</tr>\n");
                }
                html.append("</tbody>\n</table>\n</div>\n");

                // ── قسم 3: تفاصيل الحساب (ما يظهر في الفاتورة فقط) ──
                double totalKg    = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::totalKg).sum();
                double itemsTotal = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::total).sum();

                html.append("<div class='section'>\n");
                html.append("<div class='sec-title'><span class='badge'>تفاصيل الحساب</span></div>\n");
                html.append("<div class='calc'>\n");
                html.append(calcRow("قيمة البضاعة الإجمالية", fmt(itemsTotal), false));

                // ── تفصيل السعر الخاص حسب تغيراته ───────────────────────
                List<double[]> priceSegments = buildPriceSegments(ship, totalKg);
                // فلترة السجلات الفعلية (كغ > 0) للعرض
                java.util.List<double[]> visibleSegments = priceSegments.stream()
                    .filter(s -> s[1] > 0.01)
                    .collect(java.util.stream.Collectors.toList());
                if (visibleSegments.size() == 1) {
                    double segAmt = visibleSegments.get(0)[0] * visibleSegments.get(0)[1];
                    html.append(calcRow(
                        "السعر الخاص (" + String.format("%.2f", visibleSegments.get(0)[0])
                            + " × " + (int) visibleSegments.get(0)[1] + " كغ)",
                        "- " + fmt(segAmt), true));
                } else {
                    int idx = 1;
                    for (double[] seg : priceSegments) {
                        if (seg[1] <= 0.01) {
                            // سعر بدون مبيعات — يُعرض بدون خصم
                            html.append(calcRow(
                                "السعر الخاص " + idx + " (" + String.format("%.2f", seg[0]) + " دج/كغ × 0 كغ)",
                                "- 0.00 دج", true));
                        } else {
                            double segAmt = seg[0] * seg[1];
                            html.append(calcRow(
                                "السعر الخاص " + idx + " (" + String.format("%.2f", seg[0])
                                    + " × " + (int) seg[1] + " كغ)",
                                "- " + fmt(segAmt), true));
                        }
                        idx++;
                    }
                }

                html.append(calcRow("أجور العمال", "- " + fmt(ship.unloadingCost), true));
                html.append(calcRow("ضريبة السوق", "- " + fmt(ship.marketTax), true));
                html.append("</div>\n</div>\n");
            }

            html.append(totalRow("صافي تاجر الجملة", inv.amount, "purple"));

        } else {
            // فاتورة بدون تفاصيل
            html.append(totalRow("الإجمالي", inv.amount, "purple"));
        }

        html.append(statusBadge(inv.status));
        html.append(pageFooter());
        html.append("</div>\n</body></html>");
        openWindow(html.toString(), "فاتورة جملة - " + inv.id);
    }

    /** خلية معلومات في شبكة info-grid */
    private static String infoCell(String label, String value) {
        return "<div class='info-cell'>" +
               "<div class='meta-lbl'>" + esc(label) + "</div>" +
               "<div class='info-val'>" + esc(value) + "</div>" +
               "</div>\n";
    }

    /** فاتورة المدير — يوجّه تلقائياً حسب نوع الفاتورة */
    public static void exportManagerInvoice(Invoice inv) {
        Order        order = SharedData.orders.stream()
            .filter(o -> o.id.equals(inv.relatedOrderId)).findFirst().orElse(null);
        ShipmentData ship  = SharedData.shipments.stream()
            .filter(s -> s.id.equals(inv.relatedOrderId)).findFirst().orElse(null);

        if (inv.type.equals("شراء") && ship != null) {
            exportDriverInvoice(inv, ship);
        } else if (order != null) {
            exportWholesalerInvoice(inv, order);
        } else {
            // فاتورة بدون تفاصيل
            String title = "فاتورة";
            StringBuilder html = new StringBuilder();
            html.append(htmlHead(title));
            html.append("<body dir='rtl'>\n<div class='page'>\n");
            html.append(pageHeader(title, inv));
            html.append(totalRow("الإجمالي", inv.amount, "blue"));
            html.append(statusBadge(inv.status));
            html.append(pageFooter());
            html.append("</div>\n</body></html>");
            openWindow(html.toString(), "فاتورة - " + inv.id);
        }
    }

    // ══════════════════════════════════════════════════════════
    //  HTML — رأس الصفحة (المشكلة 2: لا Google Fonts)
    // ══════════════════════════════════════════════════════════
    private static String htmlHead(String title) {
        return "<!DOCTYPE html>\n" +
               "<html lang=\"ar\">\n" +
               "<head>\n" +
               "<meta charset=\"UTF-8\">\n" +
               "<title>" + esc(title) + "</title>\n" +
               "<style>\n" +
               // المشكلة 2: استخدام خطوط النظام المحلية فقط — لا Google Fonts
               "  * { box-sizing: border-box; margin: 0; padding: 0; }\n" +
               "  body {\n" +
               "    font-family: 'Segoe UI', 'Arial', 'Tahoma', sans-serif;\n" +
               "    background: #f0f4f8;\n" +
               "    color: #1a202c;\n" +
               "    direction: rtl;\n" +
               "    font-size: 14px;\n" +
               "    -webkit-print-color-adjust: exact;\n" +
               "    print-color-adjust: exact;\n" +
               "  }\n" +
               "  .page { max-width: 760px; margin: 28px auto; background: #fff; box-shadow: 0 4px 24px rgba(0,0,0,0.10); }\n" +
               // رأس الفاتورة
               "  .inv-hdr { background: #1a3a5c; color: #fff; padding: 26px 34px 22px 34px; }\n" +
               "  .mkt-name { font-size: 12px; color: #a8c4e0; margin-bottom: 5px; }\n" +
               "  .inv-title { font-size: 22px; font-weight: bold; color: #fff; margin-bottom: 16px;\n" +
               "    border-bottom: 1px solid rgba(255,255,255,0.18); padding-bottom: 12px; }\n" +
               "  .meta-grid { display: grid; grid-template-columns: repeat(4,1fr); gap: 10px; }\n" +
               "  .meta-lbl { font-size: 10px; color: #7fa8c9; margin-bottom: 2px; }\n" +
               "  .meta-val { font-size: 13px; font-weight: bold; color: #fff; }\n" +
               // الأطراف
               "  .parties { display: grid; grid-template-columns: 1fr 1fr; border-bottom: 2px solid #e2e8f0; }\n" +
               "  .party { padding: 14px 34px; background: #f8fafc; }\n" +
               "  .party:first-child { border-left: 1px solid #e2e8f0; }\n" +
               "  .p-lbl { font-size: 10px; color: #94a3b8; margin-bottom: 3px; }\n" +
               "  .p-name { font-size: 15px; font-weight: bold; color: #1e293b; }\n" +
               // القسم
               "  .section { padding: 22px 34px; border-bottom: 1px solid #e2e8f0; }\n" +
               "  .sec-title { display: flex; align-items: center; gap: 8px; margin-bottom: 14px; }\n" +
               "  .badge { font-size: 11px; font-weight: bold; color: #1a3a5c;\n" +
               "    background: #e8f0fa; padding: 3px 10px; border-radius: 4px;\n" +
               "    border-right: 3px solid #1a3a5c; }\n" +
               "  .sec-sub { font-size: 12px; color: #94a3b8; }\n" +
               // الجدول
               "  table { width: 100%; border-collapse: collapse; font-size: 13px; }\n" +
               "  thead tr { background: #f1f5f9; }\n" +
               "  th { padding: 9px 12px; text-align: right; font-size: 11px;\n" +
               "       font-weight: bold; color: #64748b; border-bottom: 2px solid #e2e8f0; }\n" +
               "  td { padding: 10px 12px; border-bottom: 1px solid #f1f5f9; color: #334155; }\n" +
               "  tbody tr:last-child td { border-bottom: none; }\n" +
               "  td.amt { font-weight: bold; color: #1a3a5c; }\n" +
               // الحسابات
               "  .calc { margin-top: 14px; border-top: 1px dashed #cbd5e1; padding-top: 10px; }\n" +
               "  .calc-row { display: flex; justify-content: space-between; padding: 4px 0;\n" +
               "    font-size: 13px; color: #475569; }\n" +
               "  .calc-row.ded .cv { color: #dc2626; font-weight: 600; }\n" +
               // الإجمالي
               "  .total-row { display: flex; justify-content: space-between; align-items: center;\n" +
               "    padding: 18px 34px; background: #f8fafc;\n" +
               "    border-top: 2px solid #e2e8f0; border-bottom: 2px solid #e2e8f0; }\n" +
               "  .total-lbl { font-size: 16px; font-weight: bold; color: #1e293b; }\n" +
               "  .total-val { font-size: 28px; font-weight: bold; }\n" +
               "  .green  { color: #059669; } .blue { color: #2563eb; } .purple { color: #7c3aed; }\n" +
               // شبكة معلومات الشحنة
               "  .info-grid { display: grid; grid-template-columns: repeat(4,1fr); gap: 12px; margin-top: 8px; }\n" +
               "  .info-cell { background: #f8fafc; padding: 10px 14px; border-radius: 6px; border: 1px solid #e2e8f0; }\n" +
               "  .info-val { font-size: 13px; font-weight: bold; color: #1e293b; margin-top: 3px; }\n" +
               // الحالة
               "  .status-row { padding: 12px 34px; text-align: center; }\n" +
               "  .st-badge { display: inline-block; padding: 6px 26px; border-radius: 6px;\n" +
               "    font-size: 13px; font-weight: bold; }\n" +
               "  .st-paid { background: #d1fae5; color: #065f46; border: 1px solid #6ee7b7; }\n" +
               "  .st-pend { background: #fef3c7; color: #92400e; border: 1px solid #fcd34d; }\n" +
               // التذييل
               "  .inv-ftr { padding: 14px 34px; text-align: center; color: #94a3b8;\n" +
               "    font-size: 11px; background: #f8fafc; border-top: 1px solid #e2e8f0; }\n" +
               // طباعة
               "  @media print {\n" +
               "    body { background: white; }\n" +
               "    .page { box-shadow: none; margin: 0; }\n" +
               "    .inv-hdr { -webkit-print-color-adjust: exact; print-color-adjust: exact; }\n" +
               "  }\n" +
               "  @page { margin: 12mm 10mm; size: A4; }\n" +
               "</style>\n" +
               "</head>\n";
    }

    // ══════════════════════════════════════════════════════════
    //  مكوّنات HTML
    // ══════════════════════════════════════════════════════════
    private static String pageHeader(String title, Invoice inv) {
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String mktName = SharedData.currentMarket != null ? SharedData.currentMarket.name : "SouqNet";
        String mktLoc  = SharedData.currentMarket != null
            ? SharedData.currentMarket.wilaya + " / " + SharedData.currentMarket.city : "";

        return "<div class='inv-hdr'>\n" +
               "  <div class='mkt-name'>" + esc(mktName) +
               (mktLoc.isEmpty() ? "" : "  &mdash;  " + esc(mktLoc)) + "</div>\n" +
               "  <div class='inv-title'>" + esc(title) + "</div>\n" +
               "  <div class='meta-grid'>\n" +
               "    <div><div class='meta-lbl'>رقم الفاتورة</div><div class='meta-val'>" + esc(inv.id) + "</div></div>\n" +
               "    <div><div class='meta-lbl'>التاريخ</div><div class='meta-val'>" + esc(inv.date) + "</div></div>\n" +
               "    <div><div class='meta-lbl'>النوع</div><div class='meta-val'>" + esc(inv.type) + "</div></div>\n" +
               "    <div><div class='meta-lbl'>تاريخ التصدير</div><div class='meta-val'>" + now + "</div></div>\n" +
               "  </div>\n</div>\n" +
               "<div class='parties'>\n" +
               "  <div class='party'><div class='p-lbl'>من</div><div class='p-name'>" + esc(inv.fromName) + "</div></div>\n" +
               "  <div class='party'><div class='p-lbl'>إلى</div><div class='p-name'>" + esc(inv.toName) + "</div></div>\n" +
               "</div>\n";
    }

    private static String calcRow(String label, String value, boolean deduct) {
        return "<div class='calc-row" + (deduct ? " ded" : "") + "'>" +
               "<span>" + esc(label) + "</span>" +
               "<span class='cv'>" + esc(value) + "</span>" +
               "</div>\n";
    }

    private static String totalRow(String label, double amount, String colorClass) {
        return "<div class='total-row'>\n" +
               "  <span class='total-lbl'>" + esc(label) + "</span>\n" +
               "  <span class='total-val " + colorClass + "'>" + fmt(amount) + "</span>\n" +
               "</div>\n";
    }

    private static String statusBadge(String status) {
        boolean paid = "مدفوعة".equals(status);
        return "<div class='status-row'>" +
               "<span class='st-badge " + (paid ? "st-paid" : "st-pend") + "'>" +
               (paid ? "مدفوعة" : "معلقة") +
               "</span></div>\n";
    }

    private static String pageFooter() {
        String mkt = SharedData.currentMarket != null ? SharedData.currentMarket.name : "SouqNet";
        return "<div class='inv-ftr'>" + esc(mkt) +
               " | لحفظ كـ PDF: اضغط Ctrl+P واختر حفظ كـ PDF</div>\n";
    }

    // ══════════════════════════════════════════════════════════
    //  نافذة المعاينة (PrinterJob — لا متصفح)
    // ══════════════════════════════════════════════════════════
    private static void openWindow(String html, String windowTitle) {
        javafx.application.Platform.runLater(() -> showWindow(html, windowTitle));
    }

    private static void showWindow(String html, String windowTitle) {
        javafx.stage.Stage stage = new javafx.stage.Stage();
        stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        stage.setTitle(windowTitle);
        stage.setWidth(1020); stage.setHeight(780);
        stage.setMinWidth(780); stage.setMinHeight(560);

        javafx.scene.web.WebView webView = new javafx.scene.web.WebView();
        javafx.scene.web.WebEngine engine = webView.getEngine();

        javafx.scene.control.Button printBtn = new javafx.scene.control.Button("طباعة / حفظ PDF");
        printBtn.setStyle(btnStyle("#1a3a5c", "white"));
        printBtn.setDisable(true);

        javafx.scene.control.Button closeBtn = new javafx.scene.control.Button("اغلاق");
        closeBtn.setStyle(btnStyle("#f1f5f9", "#475569") +
            "-fx-border-color:#cbd5e1;-fx-border-radius:6;-fx-border-width:1;");

        javafx.scene.control.Label lbl = new javafx.scene.control.Label(windowTitle);
        lbl.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:#334155;");

        javafx.scene.layout.Region sp = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(sp, javafx.scene.layout.Priority.ALWAYS);

        javafx.scene.layout.HBox toolbar = new javafx.scene.layout.HBox(10, lbl, sp, printBtn, closeBtn);
        toolbar.setStyle("-fx-background-color:#fff;-fx-padding:12 20;" +
                         "-fx-border-color:#e2e8f0;-fx-border-width:0 0 1.5 0;");
        toolbar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        javafx.scene.layout.VBox root = new javafx.scene.layout.VBox(toolbar, webView);
        javafx.scene.layout.VBox.setVgrow(webView, javafx.scene.layout.Priority.ALWAYS);
        stage.setScene(new javafx.scene.Scene(root));

        engine.getLoadWorker().stateProperty().addListener((o, ov, nv) -> {
            if (nv == javafx.concurrent.Worker.State.SUCCEEDED) printBtn.setDisable(false);
        });

        printBtn.setOnAction(ev -> {
            javafx.print.PrinterJob job = javafx.print.PrinterJob.createPrinterJob();
            if (job != null && job.showPrintDialog(stage)) {
                javafx.print.PageLayout pl = job.getPrinter().createPageLayout(
                    javafx.print.Paper.A4, javafx.print.PageOrientation.PORTRAIT,
                    javafx.print.Printer.MarginType.DEFAULT);
                job.getJobSettings().setPageLayout(pl);
                engine.print(job);
                job.endJob();
            }
        });
        closeBtn.setOnAction(ev -> stage.close());
        String encoded = java.util.Base64.getEncoder()
            .encodeToString(html.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        engine.load("data:text/html;charset=utf-8;base64," + encoded);
        stage.show();
    }

    private static String btnStyle(String bg, String fg) {
        return "-fx-background-color:" + bg + ";-fx-text-fill:" + fg + ";" +
               "-fx-font-size:13px;-fx-font-weight:bold;" +
               "-fx-background-radius:6;-fx-padding:9 18;-fx-cursor:hand;";
    }

    // ══════════════════════════════════════════════════════════
    //  مساعدات
    // ══════════════════════════════════════════════════════════
    private static String fmt(double v) { return String.format("%.2f دج", v); }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                .replace("\"","&quot;").replace("'","&#39;");
    }
}
