package com.market.view;

import com.market.model.*;
import com.market.util.*;
import com.market.viewmodel.WholesalerViewModel;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;

import java.time.LocalDate;
import java.util.*;
import java.util.function.*;

/** Part 2: الفواتير والطلبات */
public class WholesalerInvoicePages {

    private static final String ACCENT = "#4d9fff";
    public static ScrollPane invoicesPage(WholesalerViewModel vm) {
        VBox page = new VBox(0);
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        HBox topBar = buildTopBar("🧾 الفواتير");
        TextField sf = (TextField) topBar.getChildren().get(2);
        ToggleGroup tg = new ToggleGroup();
        ToggleButton allBtn = fBtn("الكل", tg), buyBtn = fBtn("شراء", tg), sellBtn = fBtn("بيع", tg);
        allBtn.setSelected(true);
        topBar.getChildren().add(new HBox(8, allBtn, buyBtn, sellBtn));

        TableView<Invoice> tbl = styledTable(); tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl.getColumns().addAll(
            col("رقم الفاتورة", i -> i.id), col("النوع", i -> i.type),
            col("من", i -> i.fromName), col("إلى", i -> i.toName),
            col("المبلغ", i -> String.format("%.2f دج", i.amount)),
            col("الحالة", i -> i.status), col("التاريخ", i -> i.date)
        );
        Runnable refresh = () -> {
            tbl.getItems().clear();
            String sel = ((ToggleButton) tg.getSelectedToggle()).getText();
            vm.getMyInvoices(sel, sf.getText().trim().toLowerCase()).forEach(tbl.getItems()::add);
        };
        refresh.run();
        sf.textProperty().addListener((o, v, n) -> refresh.run());
        tg.selectedToggleProperty().addListener((o, v, n) -> refresh.run());
        tbl.setRowFactory(tv -> {
            TableRow<Invoice> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty())
                    WholesalerView.content.getChildren().setAll(invoiceDetailPage(row.getItem(), vm));
            });
            return row;
        });
        Label hintLbl = new Label("💡 انقر مرتين على فاتورة لعرض تفاصيلها");
        hintLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;-fx-padding:6 20;");
        page.getChildren().addAll(topBar, hintLbl, card(tbl));
        return scroll(page);
    }

    private static ScrollPane invoiceDetailPage(Invoice inv, WholesalerViewModel vm) {
        VBox page = new VBox(20); page.setPadding(new Insets(32));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        page.setMaxWidth(780);

        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(invoicesPage(vm)));

        VBox invCard = new VBox(16); invCard.setPadding(new Insets(28));
        invCard.setStyle(ThemeManager.cardStyle() + "-fx-border-color:" + ACCENT + "55;-fx-border-width:1;");

        Label invTitle = new Label("🧾 تفاصيل الفاتورة");
        invTitle.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label invId = new Label("رقم الفاتورة: " + inv.id + "   |   التاريخ: " + inv.date);
        invId.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        HBox parties = new HBox(40);
        parties.getChildren().addAll(
            new VBox(4, lbl("من:", ThemeManager.TEXT2(), 11), lbl(inv.fromName, ThemeManager.TEXT1(), 15), lbl("تاجر الجملة", ThemeManager.TEXT2(), 11)),
            new VBox(4, lbl("إلى:", ThemeManager.TEXT2(), 11), lbl(inv.toName, ThemeManager.TEXT1(), 15),
                lbl(inv.type.equals("بيع") ? "تاجر التجزئة" : "ناقل البضائع", ThemeManager.TEXT2(), 11))
        );

        VBox details = new VBox(8);
        details.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");

        // ── جلب البيانات المرتبطة ────────────────────────────────────
        final boolean hasRelated = inv.relatedOrderId != null && !inv.relatedOrderId.isEmpty();
        Order relOrderRaw = hasRelated
            ? SharedData.orders.stream().filter(o -> o.id.equals(inv.relatedOrderId)).findFirst().orElse(null)
            : null;
        // fallback: إذا لم يُوجد الطلب في الذاكرة → نحمّله من SQLite
        if (relOrderRaw == null && hasRelated && inv.type.equals("بيع")) {
            relOrderRaw = com.market.sync.SyncService.getInstance().orders().loadAll().stream()
                .filter(o -> o.id.equals(inv.relatedOrderId))
                .findFirst()
                .orElse(null);
        }
        final Order relOrder = relOrderRaw;
        // جلب الشحنة: أولاً من SharedData، وإذا لم تُوجد أو كانت items فارغة → من SQLite مباشرة
        ShipmentData shipRaw = hasRelated
            ? SharedData.shipments.stream().filter(s -> s.id.equals(inv.relatedOrderId)).findFirst().orElse(null)
            : null;
        // ✅ إصلاح: إذا لم تُوجد الشحنة في الذاكرة (shipRaw == null) → نحاول تحميلها من SQLite
        if (shipRaw == null && hasRelated && inv.type.equals("شراء")) {
            shipRaw = com.market.sync.SyncService.getInstance().shipments().loadAll().stream()
                .filter(ls -> ls.id.equals(inv.relatedOrderId))
                .findFirst()
                .orElse(null);
        }
        // إذا كانت الشحنة موجودة لكن items فارغة → نُعيد تحميلها من SQLite
        if (shipRaw != null && shipRaw.items.isEmpty()) {
            final ShipmentData shipRawFinal = shipRaw;
            com.market.sync.SyncService.getInstance().shipments().loadAll().stream()
                .filter(ls -> ls.id.equals(shipRawFinal.id) && !ls.items.isEmpty())
                .findFirst()
                .ifPresent(ls -> shipRawFinal.items.addAll(ls.items));
        }
        final ShipmentData ship = shipRaw;
        double specialPriceTotalDisplay = 0;
        double specialPriceTotal = 0;
        double spGrandFinal = 0;

        if (inv.type.equals("بيع") && relOrder != null) {
            // ══ فاتورة بيع: عرض منتجات الطلب ══════════════════════════
            details.getChildren().add(lbl("📦 المنتجات في هذا الطلب:", ThemeManager.TEXT2(), 12));
            for (Order.OrderItem oi : relOrder.items) {
                HBox row = new HBox();
                Label n = new Label("• " + oi.productName + " — " + oi.quantity + " صندوق × " + String.format("%.2f دج/صندوق", oi.price));
                n.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:12px;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label v = new Label(String.format("%.2f دج", oi.price * oi.quantity));
                v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-weight:bold;");
                row.getChildren().addAll(n, sp2, v); details.getChildren().add(row);
            }

        } else if (inv.type.equals("شراء") && ship != null) {
            // ══ فاتورة شراء: نفس تفاصيل فاتورة الناقل ══════════════════

            // ── معلومات الشحنة والناقل ──────────────────────────────────
            HBox shipInfo = new HBox(30);
            shipInfo.setPadding(new Insets(10, 12, 10, 12));
            shipInfo.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:8;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;-fx-border-width:1;");
            shipInfo.getChildren().addAll(
                new VBox(3, lbl("🚛 الناقل", ThemeManager.TEXT2(), 10), lbl(ship.driverName != null ? ship.driverName : "—", ThemeManager.TEXT1(), 13)),
                new VBox(3, lbl("📞 هاتف الناقل", ThemeManager.TEXT2(), 10), lbl(ship.driverPhone != null && !ship.driverPhone.isEmpty() ? ship.driverPhone : "—", ThemeManager.TEXT1(), 13)),
                new VBox(3, lbl("📅 تاريخ الشحنة", ThemeManager.TEXT2(), 10), lbl(ship.date != null ? ship.date : "—", ThemeManager.TEXT1(), 13)),
                new VBox(3, lbl("📋 رقم الشحنة", ThemeManager.TEXT2(), 10), lbl(ship.id, ThemeManager.TEXT1(), 13))
            );
            details.getChildren().addAll(lbl("📋 معلومات الشحنة:", ThemeManager.TEXT2(), 12), shipInfo, new Separator());

            // ── المنتجات المنقولة ────────────────────────────────────────
            details.getChildren().add(lbl("📦 المنتجات المنقولة في الشحنة:", ThemeManager.TEXT2(), 12));
            for (ShipmentData.ShipmentItem item : ship.items) {
                HBox row = new HBox();
                Label n = new Label("• " + item.productName + " — " + (int)item.quantity + " صندوق"
                        + " (" + item.boxType + ") × " + item.kgPerBox + " كغ = " + (int)item.totalKg() + " كغ");
                n.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:12px;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label v = new Label(String.format("%.2f دج", item.total()));
                v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-weight:bold;");
                row.getChildren().addAll(n, sp2, v); details.getChildren().add(row);
            }

            double itemsTotal = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::total).sum();
            double totalKg    = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::totalKg).sum();
            double marginRate = ship.profitMarginPerKg;
            double avgCarrierPricePerKg = (totalKg > 0.01) ? itemsTotal / totalKg : 0;

            double driverNetCalc = SharedData.calcDriverDue(ship);
            // ✅ استخدام الدالة الموحَّدة لحساب السعر الخاص
            specialPriceTotal = SharedData.calcSpecialPriceTotal(ship);
            spGrandFinal = specialPriceTotal; // قيمة افتراضية
            // ✅ إصلاح نهائي: استعلام SQL مباشر يجمع فواتير البيع عبر JOIN موثوق
            double retailInvoicesTotal = com.market.sync.SyncService.getInstance()
                .orders().getRetailInvoicesTotalForShipment(ship.id);
            double retailSalesDisplay = retailInvoicesTotal > 0
                ? retailInvoicesTotal
                : (itemsTotal + specialPriceTotal);

            details.getChildren().addAll(new Separator(), lbl("📊 تفاصيل الحساب:", ThemeManager.TEXT2(), 12));

            // ── مجموع فواتير التجزئة (إيرادات) ─────────────────────────

            // ── فواتير تجار التجزئة + السعر الخاص مفصّلاً ──────────────
            if (!ship.specialPriceHistory.isEmpty()) {
                // دمج السجلات بنفس السعر أولاً
                java.util.LinkedHashMap<Double, Double> mergedPrices = new java.util.LinkedHashMap<>();
                for (double[] entry : ship.specialPriceHistory) {
                    double key = Math.round(entry[0] * 1000.0) / 1000.0;
                    mergedPrices.merge(key, entry[1], Double::sum);
                }
                java.util.List<double[]> periods = new java.util.ArrayList<>();
                double allocKg = 0;
                for (java.util.Map.Entry<Double, Double> me : mergedPrices.entrySet()) {
                    double eKg = Math.min(me.getValue(), totalKg - allocKg);
                    if (eKg <= 0.01) continue;
                    periods.add(new double[]{me.getKey(), eKg});
                    allocKg += eKg;
                }
                double remKg = totalKg - allocKg;
                if (remKg > 0.01) periods.add(new double[]{marginRate, remKg});

                double spGrand = 0;
                double totalPeriodKg = periods.stream().mapToDouble(e -> e[1]).sum();
                for (int pi = 0; pi < periods.size(); pi++) {
                    double spRate = periods.get(pi)[0];
                    double pKg   = periods.get(pi)[1];
                    double pSp   = spRate * pKg;
                    // ✅ توزيع retailSalesDisplay الحقيقي بنسبة الكغ بدل المتوسط التقديري
                    double pRetail = (totalPeriodKg > 0.01 && retailSalesDisplay > 0)
                        ? retailSalesDisplay * (pKg / totalPeriodKg)
                        : (avgCarrierPricePerKg + spRate) * pKg;
                    spGrand += pSp;
                    String prefix = periods.size() > 1 ? "فواتير تجار التجزئة " + (pi+1) : "مجموع فواتير تجار التجزئة";
                    String retLbl;
                    if (periods.size() > 1 && totalPeriodKg > 0.01) {
                        // فترتان أو أكثر: نعرض "حصة X كغ من Y كغ"
                        retLbl = prefix + "  (حصة " + (int) pKg + " كغ من " + (int) totalPeriodKg + " كغ):";
                    } else {
                        // فترة وحيدة: نعرض المعدل المباشر
                        double pRetailRate = (pKg > 0.01) ? pRetail / pKg : 0;
                        String rateStr = String.format(java.util.Locale.US, "%.6f", pRetailRate);
                        double tgt = Math.round(pRetail * 100.0) / 100.0;
                        for (int dec = 0; dec <= 10; dec++) {
                            String c = String.format(java.util.Locale.US, "%." + dec + "f", pRetailRate);
                            if (Math.round(Double.parseDouble(c) * pKg * 100.0) / 100.0 == tgt) { rateStr = c; break; }
                        }
                        retLbl = prefix + "  (" + rateStr + " × " + (int) pKg + " كغ):";
                    }
                    details.getChildren().add(costRow(retLbl, String.format("%.2f دج", pRetail)));
                    details.getChildren().add(
                        costRow("    السعر الخاص " + (periods.size() > 1 ? (pi+1) + " " : "")
                                + "(" + String.format("%.2f", spRate) + " × " + (int) pKg + " كغ):",
                                String.format("- %.2f دج", pSp))
                    );
                    if (pi < periods.size() - 1) details.getChildren().add(new Separator());
                }
                if (periods.size() > 1) {
                    details.getChildren().add(new Separator());
                    details.getChildren().add(costRow("مجموع فواتير تجار التجزئة:", String.format("%.2f دج", retailSalesDisplay)));
                    spGrandFinal = spGrand;
                    details.getChildren().add(costRow("مجموع السعر الخاص:", String.format("- %.2f دج", spGrandFinal)));
                }
            } else {
                double retailRatePerKg = avgCarrierPricePerKg + marginRate;
                details.getChildren().addAll(
                    costRow("مجموع فواتير تجار التجزئة  (" + String.format("%.2f", retailRatePerKg)
                            + " × " + (int) totalKg + " كغ):", String.format("%.2f دج", retailSalesDisplay)),
                    costRow("    السعر الخاص (" + String.format("%.2f", marginRate)
                            + " × " + (int) totalKg + " كغ):", String.format("- %.2f دج", specialPriceTotal))
                );
            }
            details.getChildren().add(new Separator());

            // ── خصومات ────────────────────────────────────────────────
            details.getChildren().addAll(
                costRow("أجور العمال:",    String.format("- %.2f دج", ship.unloadingCost)),
                costRow("ضريبة السوق:",    String.format("- %.2f دج", ship.marketTax))
            );
        }

        // ── صفّا الإجمالي: صافي الناقل + ربح تاجر الجملة ────────────
        // ✅ إصلاح: استخدام spGrandFinal (من specialPriceHistory) بدل specialPriceTotal
        double wholesalerProfit = (ship != null && inv.type.equals("شراء")) ? spGrandFinal : inv.amount;

        if (inv.type.equals("شراء") && ship != null) {
            // صافي الناقل
            HBox driverNetRow = new HBox();
            driverNetRow.setStyle("-fx-border-color:#38bdf844;-fx-border-width:1 0 0 0;-fx-padding:12 0 6 0;");
            Label dnLbl = new Label("🚛 صافي الناقل:");
            dnLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            Region dnSp = new Region(); HBox.setHgrow(dnSp, Priority.ALWAYS);
            Label dnVal = new Label(String.format("%.2f دج", SharedData.calcDriverDue(ship)));
            dnVal.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:#38bdf8;");
            driverNetRow.getChildren().addAll(dnLbl, dnSp, dnVal);

            // ربح تاجر الجملة
            HBox totalRow2 = new HBox();
            totalRow2.setStyle("-fx-border-color:" + ACCENT + "44;-fx-border-width:1 0 0 0;-fx-padding:6 0 0 0;");
            Label tl = new Label("💰 ربح تاجر الجملة (السعر الخاص):");
            tl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            Region sp3 = new Region(); HBox.setHgrow(sp3, Priority.ALWAYS);
            Label tv = new Label(String.format("%.2f دج", wholesalerProfit));
            tv.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
            totalRow2.getChildren().addAll(tl, sp3, tv);

            invCard.getChildren().addAll(invTitle, invId, new Separator(), parties, details, driverNetRow, totalRow2);
        } else {
            HBox totalRow2 = new HBox();
            totalRow2.setStyle("-fx-border-color:" + ACCENT + "44;-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");
            Label tl = new Label("إجمالي الفاتورة:");
            tl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            Region sp3 = new Region(); HBox.setHgrow(sp3, Priority.ALWAYS);
            Label tv = new Label(String.format("%.2f دج", inv.amount));
            tv.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
            totalRow2.getChildren().addAll(tl, sp3, tv);
            invCard.getChildren().addAll(invTitle, invId, new Separator(), parties, details, totalRow2);
        }

        // ── شارة الحالة وزر PDF ──────────────────────────────────────
        String statusColor = inv.status.equals("مدفوعة") ? "#00e5a0" : "#fb923c";
        Label statusBadge = new Label(inv.status);
        statusBadge.setStyle("-fx-background-color:" + statusColor + "22;-fx-text-fill:" + statusColor + ";-fx-font-size:13px;-fx-font-weight:bold;-fx-padding:4 12;-fx-background-radius:8;");

        Order relOrderForPdf = relOrder;
        Button pdfBtn = new Button("  تصدير PDF");
        pdfBtn.setGraphic(IkonHelper.icon("fas-file-pdf", 14, ACCENT));
        pdfBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;");
        pdfBtn.setOnAction(e -> {
            try {
                InvoiceExporter.exportWholesalerInvoice(inv, relOrderForPdf);
            } catch (Exception ex) { new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait(); }
        });

        HBox actionRow = new HBox(12, statusBadge, new Region(), pdfBtn);
        HBox.setHgrow(actionRow.getChildren().get(1), Priority.ALWAYS);
        invCard.getChildren().add(actionRow);
        page.getChildren().addAll(backBtn, invCard);
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  الطلبات
    // ══════════════════════════════════════════════════════════
    public static ScrollPane ordersPage(WholesalerViewModel vm) {
        VBox page = new VBox(0); page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        HBox topBar = buildTopBar("📋 جميع الطلبات");
        TextField sf = (TextField) topBar.getChildren().get(2);

        TableView<Order> tbl = styledTable(); tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        TableColumn<Order, Void> statusColO = new TableColumn<>("الحالة");
        statusColO.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e);
                if (e || getTableRow() == null || getTableRow().getItem() == null) { setGraphic(null); return; }
                String s = getTableRow().getItem().status;
                String bg = s.equals("مكتمل") ? "#00e5a022" : s.equals("قيد الانتظار") ? "#fb923c22" : "#ff6b6b22";
                String fg = s.equals("مكتمل") ? "#00e5a0" : s.equals("قيد الانتظار") ? "#fb923c" : "#ff6b6b";
                Label l = new Label(s);
                l.setStyle("-fx-background-color:" + bg + ";-fx-text-fill:" + fg + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 8;-fx-background-radius:6;");
                setGraphic(l); setText(null);
            }
        });
        tbl.getColumns().addAll(
            col("رقم الطلب", o -> o.id), col("تاجر التجزئة", o -> o.retailerName),
            col("المنتجات", o -> o.itemsSummary()), col("المبلغ", o -> String.format("%.2f دج", o.totalAmount)),
            statusColO, col("التاريخ", o -> o.date)
        );

        TableColumn<Order, Void> actCol = new TableColumn<>("إجراء");
        actCol.setCellFactory(c -> new TableCell<>() {
            final Button acc = new Button("قبول ✓"), rej = new Button("رفض ✕");
            {
                acc.setStyle("-fx-background-color:#00e5a022;-fx-text-fill:#00e5a0;-fx-background-radius:6;-fx-padding:4 10;-fx-cursor:hand;");
                rej.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-background-radius:6;-fx-padding:4 10;-fx-cursor:hand;");
                acc.setOnAction(e -> {
                    Order o = getTableRow().getItem();
                    if (o == null || !o.status.equals("قيد الانتظار")) return;
                    vm.acceptOrder(o); // ← ViewModel
                    tbl.refresh();
                });
                rej.setOnAction(e -> {
                    Order o = getTableRow().getItem();
                    if (o == null) return;
                    vm.rejectOrder(o); // ← ViewModel
                    tbl.refresh();
                });
            }
            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e);
                if (e) { setGraphic(null); return; }
                Order o = getTableRow() != null ? getTableRow().getItem() : null;
                if (o != null && o.status.equals("قيد الانتظار")) setGraphic(new HBox(6, acc, rej));
                else setGraphic(null);
            }
        });
        tbl.getColumns().add(actCol);

        TableColumn<Order, Void> detailCol = new TableColumn<>("تفاصيل");
        detailCol.setCellFactory(c -> new TableCell<>() {
            final Button btn = new Button("👁 عرض");
            {
                btn.setStyle("-fx-background-color:#4d9fff22;-fx-text-fill:#4d9fff;-fx-background-radius:6;-fx-padding:4 10;-fx-cursor:hand;-fx-font-size:12px;");
                btn.setOnAction(e -> {
                    Order o = getTableRow() != null ? getTableRow().getItem() : null;
                    if (o == null) return;
                    showOrderDetailsDialog(o);
                });
            }
            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e);
                setGraphic(e || getTableRow() == null || getTableRow().getItem() == null ? null : btn);
            }
        });
        tbl.getColumns().add(detailCol);

        Runnable refresh = () -> {
            tbl.getItems().clear();
            vm.getFilteredOrders(sf.getText().trim().toLowerCase()).forEach(tbl.getItems()::add);
        };
        refresh.run();
        sf.textProperty().addListener((o, v, n) -> refresh.run());

        // ── مستمع تحديث الطلبات — يُحدِّث الجدول فوراً ──
        Runnable orderListener = () -> javafx.application.Platform.runLater(refresh);
        SharedData.addOrderUpdateListener(orderListener);
        tbl.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeOrderUpdateListener(orderListener);
        });

        page.getChildren().addAll(topBar, card(tbl));
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  التقارير (View فقط — البيانات من ViewModel)
    // ══════════════════════════════════════════════════════════
    public static ScrollPane reportsPage(WholesalerViewModel vm) {
        VBox page = new VBox(20); page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── شريط العنوان والتصدير ─────────────────────────────────
        HBox titleRow = new HBox(12); titleRow.setAlignment(Pos.CENTER_RIGHT);
        titleRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label t = new Label("📈 تقاريري");
        t.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region titleSp = new Region(); HBox.setHgrow(titleSp, Priority.ALWAYS);

        // ── فلتر على اليمين بجانب العنوان ────────────────────────
        ToggleGroup filterTg = new ToggleGroup();

        // زر تصدير PDF للطباعة فقط
        Button exportBtn = new Button("  تصدير PDF للطباعة");
        exportBtn.setGraphic(IkonHelper.icon("fas-file-pdf", 14, ACCENT));
        exportBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 14;-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;");
        exportBtn.setOnAction(e -> {
            try {
                ReportExporter.Period p = switch(((ToggleButton) filterTg.getSelectedToggle()).getText()) {
                    case "اليوم"   -> ReportExporter.Period.DAY;
                    case "الأسبوع" -> ReportExporter.Period.WEEK;
                    case "السنة"   -> ReportExporter.Period.YEAR;
                    default        -> ReportExporter.Period.MONTH;
                };
                ReportExporter.exportWholesalerReport(vm.getUid(), vm.getName(), p);
            } catch (Exception ex) { new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait(); }
        });
        ToggleButton dayBtn   = fBtn("اليوم",   filterTg);
        ToggleButton weekBtn  = fBtn("الأسبوع", filterTg);
        ToggleButton monthBtn = fBtn("الشهر",   filterTg);
        ToggleButton yearBtn  = fBtn("السنة",   filterTg);
        monthBtn.setSelected(true);

        HBox filterBar = new HBox(6, dayBtn, weekBtn, monthBtn, yearBtn);
        filterBar.setAlignment(Pos.CENTER_RIGHT);
        filterBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        filterBar.setPadding(new Insets(6, 12, 6, 12));
        filterBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;");

        Label periodLabel = new Label("الشهر الحالي");
        periodLabel.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:0 4;");

        java.util.function.Supplier<String> getPeriodLabel = () -> {
            Toggle sel = filterTg.getSelectedToggle();
            if (sel == null) return "الشهر الحالي";
            return switch(((ToggleButton)sel).getText()) {
                case "اليوم" -> "اليوم"; case "الأسبوع" -> "هذا الأسبوع"; case "السنة" -> "هذه السنة"; default -> "الشهر الحالي";
            };
        };
        filterTg.selectedToggleProperty().addListener((o, v, n) -> periodLabel.setText(getPeriodLabel.get()));

        // الفلتر + التصدير في اليمين
        HBox rightControls = new HBox(10, exportBtn, filterBar);
        rightControls.setAlignment(Pos.CENTER_RIGHT);
        rightControls.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        titleRow.getChildren().addAll(t, titleSp, rightControls);

        // ── حساب KPIs ─────────────────────────────────────────────
        double todaySales = vm.getTodaySales(), yesterdaySales = vm.getYesterdaySales();
        double totalSales = vm.getTotalSales(), myProfit = vm.getMyProfit();
        long todayBuyers = vm.getTodayBuyers();
        long pendingOrders = vm.getPendingOrdersCount();
        long shipCount = vm.getShipmentCount();
        long pendingDrivers = vm.getPendingInvoices().size();

        // ── صف KPI 1 — بطاقات بنمط لوحة التحكم ─────────────────
        HBox kpiRow1 = new HBox(14); kpiRow1.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        kpiRow1.getChildren().addAll(
            kpiCardDash("💰", "مبيعات اليوم",    String.format("%.0f دج", todaySales),   "#00e5a0"),
            kpiCardDash("📈", "إجمالي المبيعات", String.format("%.0f دج", totalSales),   "#4d9fff"),
            kpiCardDash("💵", "أرباحي الصافية",  String.format("%.0f دج", myProfit),     "#a78bfa"),
            kpiCardDash("🛒", "مشترون اليوم",    String.valueOf(todayBuyers),             "#fb923c")
        );
        HBox kpiRow2 = new HBox(14); kpiRow2.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        kpiRow2.getChildren().addAll(
            kpiCardDash("📋", "طلبات معلقة",     String.valueOf(pendingOrders),           "#ff6b6b"),
            kpiCardDash("🚚", "الشحنات",         String.valueOf(shipCount),               "#38bdf8"),
            kpiCardDash("💳", "فواتير ناقلين",   String.valueOf(pendingDrivers),          "#facc15"),
            kpiCardDash("📦", "منتجاتي",         String.valueOf(vm.getProductCount()),     "#f472b6")
        );

        // ── مقارنة اليوم بالأمس ──────────────────────────────────
        VBox compCard = sectionCard("📊 اليوم مقارنةً بالأمس");
        boolean up = todaySales >= yesterdaySales;
        double diff = Math.abs(todaySales - yesterdaySales);
        HBox compRow = new HBox(14); compRow.setAlignment(Pos.CENTER_RIGHT); compRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        VBox todayBox = new VBox(4); todayBox.setPadding(new Insets(12,16,12,16));
        todayBox.setStyle("-fx-background-color:#00e5a012;-fx-background-radius:10;-fx-border-color:#00e5a030;-fx-border-radius:10;-fx-border-width:1;"); HBox.setHgrow(todayBox, Priority.ALWAYS);
        todayBox.getChildren().addAll(lbl("اليوم", ThemeManager.TEXT2(), 11), lbl(String.format("%.0f دج", todaySales), "#00e5a0", 22));
        VBox yestBox = new VBox(4); yestBox.setPadding(new Insets(12,16,12,16));
        yestBox.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;"); HBox.setHgrow(yestBox, Priority.ALWAYS);
        yestBox.getChildren().addAll(lbl("أمس", ThemeManager.TEXT2(), 11), lbl(String.format("%.0f دج", yesterdaySales), ThemeManager.TEXT1(), 22));
        VBox trendBox = new VBox(4); trendBox.setAlignment(Pos.CENTER); trendBox.setPadding(new Insets(12,16,12,16));
        trendBox.setStyle("-fx-background-color:" + (up?"#00e5a012":"#ff6b6b12") + ";-fx-background-radius:10;-fx-border-color:" + (up?"#00e5a030":"#ff6b6b30") + ";-fx-border-radius:10;-fx-border-width:1;"); HBox.setHgrow(trendBox, Priority.ALWAYS);
        trendBox.getChildren().addAll(lbl(up ? "▲ نمو" : "▼ انخفاض", up?"#00e5a0":"#ff6b6b", 11), lbl(String.format("%.0f دج", diff), up?"#00e5a0":"#ff6b6b", 20));
        compRow.getChildren().addAll(todayBox, yestBox, trendBox);
        compCard.getChildren().add(compRow);

        // ── أعمدة بيانية للمبيعات الشهرية (بدل المنحنى) ─────────
        VBox chartCard = sectionCard("📊 مبيعات الأشهر الستة الأخيرة");
        chartCard.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        chartCard.getChildren().add(buildMonthlyBars(vm.getSalesLast6Months()));

        // ── أداء العملاء ─────────────────────────────────────────
        VBox retailersCard = sectionCard("🌟 أداء عملائي — تجار التجزئة");
        var retailerStats = vm.getRetailerStats();
        if (retailerStats.isEmpty()) {
            retailersCard.getChildren().add(lbl("لا توجد بيانات بعد", ThemeManager.TEXT2(), 13));
        } else {
            HBox rHdr = new HBox(8); rHdr.setAlignment(Pos.CENTER_RIGHT);
            rHdr.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-padding:8 12;-fx-background-radius:8;");
            Label hName = new Label("اسم التاجر"); hName.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8;");
            Region hSp1 = new Region(); HBox.setHgrow(hSp1, Priority.ALWAYS);
            Label hMonth = new Label("هذا الشهر"); hMonth.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-min-width:90;");
            Label hTotal = new Label("الإجمالي"); hTotal.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-min-width:90;");
            Label hOrders = new Label("الطلبات"); hOrders.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-min-width:50;");
            rHdr.getChildren().addAll(hName, hSp1, hMonth, hTotal, hOrders);
            retailersCard.getChildren().add(rHdr);
            var sorted = new java.util.ArrayList<>(retailerStats.entrySet());
            sorted.sort((a, b) -> Double.compare(b.getValue()[0], a.getValue()[0]));
            for (int i = 0; i < sorted.size(); i++) {
                var en = sorted.get(i);
                HBox row = new HBox(8); row.setAlignment(Pos.CENTER_RIGHT); row.setPadding(new Insets(12, 12, 12, 12));
                row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;" + (i%2==0?"-fx-background-color:"+ThemeManager.BG2()+";":"-fx-background-color:"+ThemeManager.BG3()+";"));
                String medal = i==0?"🥇 ":i==1?"🥈 ":i==2?"🥉 ":(i+1)+". ";
                Label nm = new Label(medal + en.getKey()); nm.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;-fx-font-weight:bold;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label monthVal = new Label(String.format("%.0f دج", en.getValue()[1])); monthVal.setStyle("-fx-text-fill:#4d9fff;-fx-font-size:12px;-fx-min-width:90;");
                Label totalVal = new Label(String.format("%.0f دج", en.getValue()[0])); totalVal.setStyle("-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-min-width:90;");
                Label ordVal = new Label(String.format("%.0f", en.getValue()[2])); ordVal.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;-fx-min-width:50;");
                row.getChildren().addAll(nm, sp2, monthVal, totalVal, ordVal);
                retailersCard.getChildren().add(row);
            }
        }

        // ── المنتجات الأكثر مبيعاً + الراكدة جنباً لجنب ─────────
        VBox topProdsCard = sectionCard("🏆 المنتجات الأكثر مبيعاً");
        var topProds = vm.getTopProducts();
        if (topProds.isEmpty()) {
            topProdsCard.getChildren().add(lbl("لا توجد بيانات بعد", ThemeManager.TEXT2(), 13));
        } else {
            long maxQty = topProds.values().stream().mapToLong(v -> v[0]).max().orElse(1);
            if (maxQty == 0) maxQty = 1;
            final long fMax = maxQty;
            topProds.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0])).limit(8)
                .forEach(en -> {
                    VBox item = new VBox(4); item.setPadding(new Insets(12, 12, 12, 12));
                    item.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
                    HBox top = new HBox(8); top.setAlignment(Pos.CENTER_RIGHT);
                    Label nm = new Label(en.getKey()); nm.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;");
                    Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
                    Label qty = new Label(en.getValue()[0] + " صندوق"); qty.setStyle("-fx-text-fill:" + ACCENT + ";-fx-font-weight:bold;-fx-font-size:13px;");
                    top.getChildren().addAll(nm, sp, qty);
                    StackPane bar = new StackPane(); bar.setMaxHeight(6); bar.setPrefHeight(6);
                    Region track = new Region(); track.setPrefHeight(6); track.setMaxWidth(Double.MAX_VALUE); track.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:3;");
                    Region fill = new Region(); fill.setPrefHeight(6);
                    fill.prefWidthProperty().bind(bar.widthProperty().multiply(en.getValue()[0] * 1.0 / fMax));
                    fill.setStyle("-fx-background-color:" + ACCENT + ";-fx-background-radius:3;");
                    bar.getChildren().addAll(track, fill); StackPane.setAlignment(fill, Pos.CENTER_RIGHT);
                    item.getChildren().addAll(top, bar); topProdsCard.getChildren().add(item);
                });
        }

        VBox stagnantCard = sectionCard("🔴 منتجات لم تُبع منذ 7 أيام");
        List<Product> stagnant = vm.getStagnantProducts();
        if (stagnant.isEmpty()) {
            stagnantCard.getChildren().add(lbl("✅ جميع المنتجات تُباع بانتظام", "#00e5a0", 13));
        } else {
            for (Product p : stagnant) {
                HBox row = new HBox(10); row.setAlignment(Pos.CENTER_RIGHT); row.setPadding(new Insets(12, 12, 12, 12));
                row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
                Label nm = new Label("📦 " + p.name); nm.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label qtyLbl = new Label(p.quantity + " صندوق"); qtyLbl.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 8;-fx-background-radius:6;");
                row.getChildren().addAll(nm, sp2, qtyLbl);
                stagnantCard.getChildren().add(row);
            }
        }

        // صف: أكثر مبيعاً + راكدة جنباً لجنب
        HBox prodsRow = new HBox(14, topProdsCard, stagnantCard);
        prodsRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        HBox.setHgrow(topProdsCard, Priority.ALWAYS); HBox.setHgrow(stagnantCard, Priority.ALWAYS);

        page.getChildren().addAll(titleRow, kpiRow1, kpiRow2, compCard, chartCard, retailersCard, prodsRow);
        return scroll(page);
    }

    // ── أعمدة بيانية للمبيعات الشهرية ──────────────────────────
    private static Node buildMonthlyBars(List<Double> mSales) {
        List<String> months = new ArrayList<>();
        for (int i = 5; i >= 0; i--) months.add(java.time.LocalDate.now().minusMonths(i).toString().substring(5, 7));
        double maxM = mSales.stream().mapToDouble(Double::doubleValue).max().orElse(1);
        if (maxM == 0) maxM = 1;
        final double fMax = maxM;

        HBox barsRow = new HBox(10);
        barsRow.setAlignment(Pos.BOTTOM_CENTER);
        barsRow.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        barsRow.setPadding(new Insets(10, 16, 0, 16));
        barsRow.setMinHeight(180);

        for (int i = 0; i < 6; i++) {
            double val = mSales.get(i);
            double pct = val / fMax;
            int barH = (int)(pct * 140);
            if (barH < 4 && val > 0) barH = 4;

            VBox col = new VBox(4);
            col.setAlignment(Pos.BOTTOM_CENTER);
            HBox.setHgrow(col, Priority.ALWAYS);

            // قيمة فوق العمود
            Label valLbl = new Label(val >= 1000 ? String.format("%.0fك", val/1000) : String.format("%.0f", val));
            valLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");

            // العمود نفسه
            Region bar = new Region();
            bar.setPrefHeight(barH > 0 ? barH : 2);
            bar.setMaxWidth(Double.MAX_VALUE);
            String barColor = i == mSales.indexOf(mSales.stream().mapToDouble(v->v).max().orElse(0))
                    ? "#ffd700" : ACCENT;
            bar.setStyle("-fx-background-color:" + ACCENT + ";-fx-background-radius:4 4 0 0;");

            // اسم الشهر
            Label monLbl = new Label(months.get(i));
            monLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8;");

            col.getChildren().addAll(valLbl, bar, monLbl);
            barsRow.getChildren().add(col);
        }

        VBox wrap = new VBox(0, barsRow);
        wrap.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        return wrap;
    }

    // ══════════════════════════════════════════════════════════
    //  الإعدادات
    // ══════════════════════════════════════════════════════════

    // ══════════════════════════════
    //  HELPERS
    // ══════════════════════════════
    //  HELPERS — UI فقط، لا منطق
    // ══════════════════════════════════════════════════════════
    private static HBox buildTopBar(String titleText) {
        HBox topBar = new HBox(12); topBar.setPadding(new Insets(14, 20, 14, 20)); topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        topBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label t = new Label(titleText); t.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        TextField sf = new TextField(); sf.setPromptText("🔍 ابحث..."); sf.setPrefWidth(220); sf.setPrefHeight(36); sf.setStyle(ThemeManager.fieldStyle());
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        topBar.getChildren().addAll(t, sp, sf);
        return topBar;
    }

    private static <T> TableView<T> styledTable() {
        TableView<T> t = new TableView<>();
        t.setStyle(ThemeManager.tableStyle());
        t.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        t.setMinHeight(100);
        t.setPrefHeight(Region.USE_COMPUTED_SIZE);
        t.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(t, Priority.ALWAYS);
        t.setFixedCellSize(44);
        Label placeholder = new Label("لا توجد بيانات");
        placeholder.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;-fx-font-family:'" + ThemeManager.FONT + "';");
        t.setPlaceholder(placeholder);
        t.setRowFactory(tv -> { TableRow<T> row = new TableRow<>(); row.setPrefHeight(44); return row; });
        t.itemsProperty().addListener((obs, oldItems, newItems) -> {
            javafx.application.Platform.runLater(() -> {
                int rows2 = t.getItems().size();
                double h2 = Math.max(100, 30 + rows2 * 44.0 + 4);
                t.setMinHeight(h2); t.setPrefHeight(h2); t.setMaxHeight(h2);
            });
        });
        t.getItems().addListener((javafx.collections.ListChangeListener<T>) c2 -> {
            javafx.application.Platform.runLater(() -> {
                int rows2 = t.getItems().size();
                double h2 = Math.max(100, 30 + rows2 * 44.0 + 4);
                t.setMinHeight(h2); t.setPrefHeight(h2); t.setMaxHeight(h2);
            });
        });
        return t;
    }
    private static <T> TableColumn<T, String> col(String h, java.util.function.Function<T, String> fn) {
        TableColumn<T, String> c = new TableColumn<>(h); c.setCellValueFactory(r -> new SimpleStringProperty(fn.apply(r.getValue())));
        c.setStyle("-fx-alignment:CENTER_RIGHT;"); c.setCellFactory(cc -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean e) {
                super.updateItem(v, e); if (e || v == null) { setText(null); return; }
                setText(v); setAlignment(Pos.CENTER_RIGHT); setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-family:'" + ThemeManager.FONT + "';-fx-font-size:13px;");
            }
        }); return c;
    }
    private static VBox kpiCard(String icon, String label, String value, String color) {
        VBox c = new VBox(6); c.setPadding(new Insets(14, 16, 14, 16)); c.setStyle(ThemeManager.cardStyle()); HBox.setHgrow(c, Priority.ALWAYS);
        HBox top = new HBox(10); top.setAlignment(Pos.CENTER_RIGHT);
        Label il = new Label(icon); il.setStyle("-fx-font-size:16px;-fx-background-color:" + color + "22;-fx-padding:6;-fx-background-radius:6;");
        Label vl = new Label(value); vl.setStyle("-fx-font-size:17px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        top.getChildren().addAll(vl, il); Label ll = new Label(label); ll.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        c.getChildren().addAll(top, ll); return c;
    }
    private static VBox kpiCardClickable(String icon, String label, String value, String color, Runnable onClick) {
        VBox c = kpiCard(icon, label, value, color);
        c.setStyle(c.getStyle() + "-fx-cursor:hand;");
        c.setOnMouseClicked(e -> onClick.run()); return c;
    }
    private static VBox kpiCardAccent(String icon, String label, String value, String color) {
        VBox c = new VBox(8); c.setPadding(new Insets(16, 18, 16, 18));
        c.setStyle(ThemeManager.cardStyle() + "-fx-border-color:" + color + "55;-fx-border-width:0 0 0 3;-fx-border-radius:0 14 14 0;");
        HBox.setHgrow(c, Priority.ALWAYS);
        Label il = new Label(icon); il.setStyle("-fx-font-size:18px;-fx-background-color:" + color + "22;-fx-padding:8;-fx-background-radius:8;");
        Label vl = new Label(value); vl.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label ll = new Label(label); ll.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        c.getChildren().addAll(il, vl, ll); return c;
    }
    private static VBox kpiCardDash(String icon, String label, String value, String color) {
        VBox c = new VBox(10); c.setPadding(new Insets(18, 20, 18, 20));
        c.setStyle(ThemeManager.cardStyle() + "-fx-border-color:" + color + "66;-fx-border-width:1;-fx-background-color:" + color + "0a;");
        HBox.setHgrow(c, Priority.ALWAYS);
        HBox iconRow = new HBox(8); iconRow.setAlignment(Pos.CENTER_RIGHT);
        Label il = new Label(icon); il.setStyle("-fx-font-size:20px;-fx-background-color:" + color + "22;-fx-padding:9;-fx-background-radius:10;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        iconRow.getChildren().addAll(il, sp);
        Label vl = new Label(value); vl.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + color + ";");
        Label ll = new Label(label); ll.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        c.getChildren().addAll(iconRow, vl, ll); return c;
    }
    private static VBox sectionCard(String title) {
        VBox c = new VBox(12); c.setPadding(new Insets(16)); c.setStyle(ThemeManager.cardStyle());
        Label t = new Label(title); t.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";"); c.getChildren().add(t); return c;
    }
    private static VBox card(Node n) { VBox c = new VBox(n); c.setStyle(ThemeManager.cardStyle() + "-fx-padding:4;"); VBox.setVgrow(c, Priority.ALWAYS); return c; }
    private static Label lbl(String text, String color, int size) { Label l = new Label(text); l.setStyle("-fx-text-fill:" + color + ";-fx-font-size:" + size + "px;"); return l; }
    private static HBox costRow(String label, String value) {
        HBox row = new HBox(); Label l = new Label(label); l.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS); Label v = new Label(value); v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;-fx-font-weight:bold;");
        row.getChildren().addAll(l, sp, v); return row;
    }
    private static TextField fld(String p) { TextField f = new TextField(); f.setPromptText(p); f.setPrefHeight(38); f.setStyle(ThemeManager.fieldStyle()); return f; }
    private static VBox fldBox(String label, javafx.scene.control.Control ctrl) {
        Label l = new Label(label); l.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8;");
        VBox b = new VBox(5, l, ctrl); HBox.setHgrow(b, Priority.ALWAYS); return b;
    }
    private static ToggleButton fBtn(String text, ToggleGroup tg) {
        ToggleButton tb = new ToggleButton(text); tb.setToggleGroup(tg);
        String base = "-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-background-radius:8;-fx-padding:6 16;-fx-cursor:hand;";
        String active = "-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:6 16;-fx-cursor:hand;";
        tb.setStyle(base); tb.selectedProperty().addListener((o, v, n) -> tb.setStyle(n ? active : base)); return tb;
    }
    private static ScrollPane scroll(VBox page) {
        ScrollPane s = new ScrollPane(page); s.setFitToWidth(true); s.setFitToHeight(true);
        s.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        s.setStyle("-fx-background-color:" + ThemeManager.BG() + ";-fx-background:" + ThemeManager.BG() + ";"); return s;
    }
    private static Label styledLbl(String text, String style) { Label l = new Label(text); l.setStyle(style); return l; }
    private static CheckBox makeNotifCb(String label, String uid, String type) {
        CheckBox cb = new CheckBox(label); cb.setSelected(SharedData.isNotifEnabled(uid, type));
        cb.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;");
        cb.selectedProperty().addListener((o, v, n) -> SharedData.setNotif(uid, type, n)); return cb;
    }
    private static VBox buildStatPill(String label, long count, String color) {
        VBox v = new VBox(4); v.setAlignment(Pos.CENTER);
        v.setStyle("-fx-background-color:" + color + "18;-fx-border-color:" + color + "44;-fx-border-radius:10;-fx-background-radius:10;-fx-border-width:1;-fx-padding:12 20;");
        HBox.setHgrow(v, Priority.ALWAYS);
        Label lbl = new Label(label); lbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + color + ";-fx-font-weight:bold;");
        Label val = new Label(String.valueOf(count)); val.setStyle("-fx-font-size:24px;-fx-font-weight:bold;-fx-text-fill:" + color + ";");
        v.getChildren().addAll(lbl, val);
        return v;
    }

    private static VBox buildCompCard(String label, double today, double yesterday, String unit) {
        double diff = today - yesterday; boolean up = diff >= 0;
        VBox c = new VBox(8); c.setPadding(new Insets(14)); c.setStyle(ThemeManager.cardStyle()); HBox.setHgrow(c, Priority.ALWAYS);
        Label lbl = new Label(label); lbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        Label todayVal = new Label(unit.equals("دج") ? String.format("%.2f %s", today, unit) : String.format("%.0f %s", today, unit));
        todayVal.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label diffVal = new Label((up ? "▲ +" : "▼ ") + (unit.equals("دج") ? String.format("%.2f", Math.abs(diff)) : String.format("%.0f", Math.abs(diff))) + " من أمس");
        diffVal.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + (up ? "#00e5a0" : "#ff6b6b") + ";");
        c.getChildren().addAll(lbl, todayVal, diffVal); return c;
    }

    private static void showOrderDetailsDialog(Order order) {
        javafx.stage.Stage dialog = new javafx.stage.Stage();
        dialog.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        dialog.setTitle("تفاصيل الطلب " + order.id);
        dialog.setMinWidth(620);

        String retailerPhone = UserAccount.DB.stream()
            .filter(u -> u.username.equals(order.retailerId))
            .findFirst()
            .map(u -> (u.phone != null && !u.phone.trim().isEmpty()) ? u.phone.trim() : "غير متوفر")
            .orElse("غير متوفر");

        VBox root = new VBox(14);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        root.setFillWidth(true);

        // ── العنوان ───────────────────────────────
        Label titleLbl = new Label("📋 تفاصيل الطلب — " + order.id);
        titleLbl.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        // ── بطاقة المعلومات ───────────────────────
        VBox infoBox = new VBox(0);
        infoBox.setStyle(
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-background-radius:10;" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-radius:10;" +
            "-fx-border-width:1;"
        );

        String[][] infoData = {
            {"👤 تاجر التجزئة:", order.retailerName},
            {"📞 رقم الهاتف:",    retailerPhone},
            {"📅 التاريخ:",       order.date},
            {"📊 الحالة:",        order.status},
            {"💰 المبلغ الإجمالي:", String.format("%.2f دج", order.totalAmount)}
        };

        for (int i = 0; i < infoData.length; i++) {
            HBox row = new HBox(0);
            row.setAlignment(Pos.CENTER_RIGHT);
            boolean isLast = (i == infoData.length - 1);
            String borderStyle = isLast ? "" : "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;";

            // خلية العنوان
            HBox labelCell = new HBox();
            labelCell.setPadding(new Insets(11, 14, 11, 8));
            labelCell.setPrefWidth(175);
            labelCell.setMinWidth(175);
            labelCell.setMaxWidth(175);
            labelCell.setAlignment(Pos.CENTER_RIGHT);
            labelCell.setStyle(
                "-fx-background-color:" + ThemeManager.BG3() + ";" +
                borderStyle +
                (i == 0 ? "-fx-background-radius:0 10 0 0;" : isLast ? "-fx-background-radius:0 0 0 10;" : "")
            );
            Label lbl = new Label(infoData[i][0]);
            lbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
            labelCell.getChildren().add(lbl);

            // خلية القيمة
            HBox valueCell = new HBox();
            valueCell.setPadding(new Insets(11, 16, 11, 14));
            HBox.setHgrow(valueCell, Priority.ALWAYS);
            valueCell.setAlignment(Pos.CENTER_RIGHT);
            valueCell.setStyle(borderStyle +
                (i == 0 ? "-fx-background-radius:10 0 0 0;" : isLast ? "-fx-background-radius:0 0 10 0;" : "")
            );
            Label val = new Label(infoData[i][1]);
            val.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            // تلوين خاص للحالة والمبلغ
            if (infoData[i][0].contains("الحالة")) {
                String sc = order.status.contains("مكتمل") ? "#00e5a0"
                    : order.status.contains("رفض") || order.status.contains("ملغي") ? "#ff6b6b"
                    : order.status.contains("قيد") ? "#fb923c" : "#4d9fff";
                val.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + sc + ";");
            } else if (infoData[i][0].contains("المبلغ")) {
                val.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
            }
            valueCell.getChildren().add(val);

            // فاصل عمودي بين العمودين
            javafx.scene.shape.Rectangle sep = new javafx.scene.shape.Rectangle(1, 1);
            sep.setStyle("-fx-fill:" + ThemeManager.BORDER() + ";");
            sep.heightProperty().bind(row.heightProperty());
            sep.setFill(javafx.scene.paint.Color.web(ThemeManager.BORDER().replace(";","")));

            // LTR على المستوى الداخلي: labelCell (يمين) ← valueCell (يسار)
            row.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
            row.getChildren().addAll(valueCell, labelCell);
            infoBox.getChildren().add(row);
        }

        // ── جدول المنتجات ─────────────────────────
        Label prodTitle = new Label("📦 المنتجات:");
        prodTitle.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        VBox prodBox = new VBox(0);
        prodBox.setStyle(
            "-fx-background-radius:10;" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-radius:10;" +
            "-fx-border-width:1;"
        );

        // رأس الجدول
        HBox hdr = new HBox(8);
        hdr.setPadding(new Insets(8, 14, 8, 14));
        hdr.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:10 10 0 0;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        Label h1 = new Label("المنتج");       h1.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-pref-width:160;");
        Label h2 = new Label("الكمية");       h2.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-pref-width:80;-fx-alignment:CENTER;");
        Region hSp = new Region(); HBox.setHgrow(hSp, Priority.ALWAYS);
        Label h3 = new Label("السعر/صندوق"); h3.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-pref-width:120;-fx-alignment:CENTER;");
        Label h4 = new Label("الإجمالي");    h4.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-pref-width:110;-fx-alignment:CENTER_RIGHT;");
        hdr.getChildren().addAll(h1, h2, hSp, h3, h4);
        prodBox.getChildren().add(hdr);

        int[] idx = {0};
        for (Order.OrderItem oi : order.items) {
            boolean isLast = (idx[0] == order.items.size() - 1);
            idx[0]++;
            HBox row = new HBox(8);
            row.setPadding(new Insets(10, 14, 10, 14));
            row.setAlignment(Pos.CENTER_RIGHT);
            String rowStyle = "-fx-background-color:" + ThemeManager.BG2() + ";" +
                (isLast ? "-fx-background-radius:0 0 10 10;" : "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
            row.setStyle(rowStyle);
            row.setOnMouseEntered(e -> row.setStyle("-fx-background-color:#4d9fff14;" + (isLast ? "-fx-background-radius:0 0 10 10;" : "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;")));
            row.setOnMouseExited(e  -> row.setStyle(rowStyle));

            Label n  = new Label(oi.productName);                              n .setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-pref-width:160;");
            Label q  = new Label(oi.quantity + " ص");                          q .setStyle("-fx-font-size:13px;-fx-text-fill:#4d9fff;-fx-pref-width:80;-fx-alignment:CENTER;");
            Region rSp = new Region(); HBox.setHgrow(rSp, Priority.ALWAYS);
            Label p2 = new Label(String.format("%.2f دج", oi.price));          p2.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-pref-width:120;-fx-alignment:CENTER;");
            Label t  = new Label(String.format("%.2f دج", oi.price*oi.quantity)); t.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";-fx-pref-width:110;-fx-alignment:CENTER_RIGHT;");
            row.getChildren().addAll(n, q, rSp, p2, t);
            prodBox.getChildren().add(row);
        }

        // الإجمالي
        HBox totalRow = new HBox();
        totalRow.setPadding(new Insets(10, 14, 4, 14));
        Region tSp = new Region(); HBox.setHgrow(tSp, Priority.ALWAYS);
        Label totalLbl = new Label("💰 الإجمالي: " + String.format("%.2f دج", order.totalAmount));
        totalLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
        totalRow.getChildren().addAll(tSp, totalLbl);

        // ── زر الإغلاق ────────────────────────────
        Button closeBtn = new Button("✖ إغلاق");
        closeBtn.setPrefWidth(Double.MAX_VALUE); closeBtn.setPrefHeight(42);
        closeBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;");
        closeBtn.setOnAction(e -> dialog.close());

        root.getChildren().addAll(titleLbl, infoBox, new Separator(), prodTitle, prodBox, totalRow, new Separator(), closeBtn);

        double height = Math.min(780, 420 + order.items.size() * 52);
        javafx.scene.Scene scene = new javafx.scene.Scene(root, 640, height);
        root.prefWidthProperty().bind(scene.widthProperty());
        dialog.setScene(scene);
        dialog.show();
    }

    private static HBox infoRow(String label, String value) {
        HBox row = new HBox(8);
        row.setMaxWidth(Double.MAX_VALUE);
        row.setAlignment(Pos.CENTER_RIGHT);
        row.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label l = new Label(label); l.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        Label v = new Label(value); v.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        row.getChildren().addAll(l, v);
        return row;
    }
}