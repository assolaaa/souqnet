package com.market.view;

import com.market.model.*;
import com.market.util.*;
import com.market.util.ReportDataHelper;
import com.market.util.ReportDataHelper.DayData;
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

/** Part 3: التقارير، الإعدادات، المساعدات */
public class WholesalerReportPages {

    private static final String ACCENT = "#4d9fff";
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

        // زر تصدير PDF للطباعة فقط
        Button exportBtn = new Button("  تصدير PDF للطباعة");
        exportBtn.setGraphic(IkonHelper.icon("fas-file-pdf", 14, ACCENT));
        exportBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 14;-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;");
        exportBtn.setOnAction(e -> {
            try { ReportExporter.exportWholesalerReport(vm.getUid(), vm.getName());
            } catch (Exception ex) { new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait(); }
        });

        // ── فلتر على اليمين بجانب العنوان ────────────────────────
        ToggleGroup filterTg = new ToggleGroup();
        ToggleButton dayBtn   = fBtn("اليوم",   filterTg);
        ToggleButton weekBtn  = fBtn("الأسبوع", filterTg);
        ToggleButton monthBtn = fBtn("الشهر",   filterTg);
        ToggleButton yearBtn  = fBtn("السنة",   filterTg);
        dayBtn.setSelected(true);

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
        // الفلتر + التصدير في اليمين
        HBox rightControls = new HBox(10, exportBtn, filterBar);
        rightControls.setAlignment(Pos.CENTER_RIGHT);
        rightControls.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        titleRow.getChildren().addAll(t, titleSp, rightControls);

        // ── حاوية المحتوى الديناميكي التي تُعاد بناؤها عند تغيير الفلتر ──
        VBox dynamicBody = new VBox(20);
        dynamicBody.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Runnable buildBody = () -> {
            dynamicBody.getChildren().clear();
            Toggle selTg = filterTg.getSelectedToggle();
            String period = selTg != null ? ((ToggleButton)selTg).getText() : "الشهر";
            String periodLbl = switch(period) {
                case "اليوم" -> "اليوم"; case "الأسبوع" -> "هذا الأسبوع";
                case "السنة" -> "هذه السنة"; default -> "هذا الشهر";
            };
            t.setText("📈 تقاريري — " + periodLbl);
            ReportExporter.Period exportPeriod = switch(period) {
                case "اليوم"   -> ReportExporter.Period.DAY;
                case "الأسبوع" -> ReportExporter.Period.WEEK;
                case "السنة"   -> ReportExporter.Period.YEAR;
                default        -> ReportExporter.Period.MONTH;
            };
            exportBtn.setOnAction(ev -> {
                exportBtn.setDisable(true);
                new Thread(() -> {
                    try {
                        ReportExporter.exportWholesalerReport(vm.getUid(), vm.getName(), exportPeriod);
                    } catch (Exception ex) {
                        javafx.application.Platform.runLater(() ->
                            new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait());
                    } finally {
                        javafx.application.Platform.runLater(() -> exportBtn.setDisable(false));
                    }
                }, "report-export").start();
            });

            // حساب KPIs بناءً على الفترة
            java.time.LocalDate now = java.time.LocalDate.now();
            java.time.LocalDate fromDate = switch(period) {
                case "اليوم"   -> now;
                case "الأسبوع" -> now.minusDays(6);
                case "السنة"   -> now.withDayOfYear(1);
                default        -> now.withDayOfMonth(1);
            };
            final java.time.LocalDate fFrom = fromDate;

            double todaySales = vm.getTodaySales(), yesterdaySales = vm.getYesterdaySales();
            double totalSales = vm.getTotalSales(), myProfit = vm.getMyProfit();
            long todayBuyers = vm.getTodayBuyers();
            long pendingOrders = vm.getPendingOrdersCount();
            long shipCount = vm.getShipmentCount();
            long pendingDrivers = vm.getPendingInvoices().size();

            // مبيعات الفترة المختارة
            double periodSales = SharedData.invoices.stream()
                .filter(i -> i.type.equals("بيع") && i.fromName.equals(vm.getName()))
                .filter(i -> { try { return !java.time.LocalDate.parse(i.date.length() > 10 ? i.date.substring(0,10) : i.date).isBefore(fFrom); } catch(Exception e2) { return false; } })
                .mapToDouble(i -> i.amount).sum();
            long periodOrders = SharedData.orders.stream()
                .filter(o -> o.wholesalerName.equals(vm.getName()))
                .filter(o -> { try { return !java.time.LocalDate.parse(o.date.length() > 10 ? o.date.substring(0,10) : o.date).isBefore(fFrom); } catch(Exception e2) { return false; } })
                .count();

            // ── صف KPI 1 ─────────────────────────────────────────
            HBox kpiRow1 = new HBox(14); kpiRow1.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            kpiRow1.getChildren().addAll(
                kpiCard("💰", "مبيعات " + periodLbl,  String.format("%.0f دج", periodSales),  "#00e5a0"),
                kpiCard("📈", "إجمالي المبيعات",       String.format("%.0f دج", totalSales),   "#4d9fff"),
                kpiCard("💵", "أرباحي الصافية",        String.format("%.0f دج", myProfit),     "#a78bfa"),
                kpiCard("🛒", "طلبات " + periodLbl,    String.valueOf(periodOrders),            "#fb923c")
            );
            HBox kpiRow2 = new HBox(14); kpiRow2.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            kpiRow2.getChildren().addAll(
                kpiCard("📋", "طلبات معلقة",     String.valueOf(pendingOrders),           "#ff6b6b"),
                kpiCard("🚚", "الشحنات",         String.valueOf(shipCount),               "#38bdf8"),
                kpiCard("💳", "فواتير ناقلين",   String.valueOf(pendingDrivers),          "#facc15"),
                kpiCard("📦", "منتجاتي",         String.valueOf(vm.getProductCount()),     "#f472b6")
            );
            dynamicBody.getChildren().addAll(kpiRow1, kpiRow2);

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

            // ── أعمدة بيانية للمبيعات — محذوفة بطلب المستخدم ──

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

            dynamicBody.getChildren().addAll(compCard, retailersCard, prodsRow);
        }; // end buildBody

        buildBody.run();
        filterTg.selectedToggleProperty().addListener((o, v, n) -> {
            if (n == null) return;
            buildBody.run();
        });

        page.getChildren().addAll(titleRow, dynamicBody);
        return scroll(page);
    }

    // ── أعمدة بيانية تتغير حسب الفترة ───────────────────────────
    private static Node buildPeriodBars(String wName, String period) {
        java.time.LocalDate now = java.time.LocalDate.now();
        List<Double> vals  = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        switch (period) {
            case "اليوم", "الأسبوع" -> {
                // ✅ إصلاح: نستخدم ReportDataHelper — نفس المصدر الذي يستخدمه PDF
                List<DayData> days7 = ReportDataHelper.getLast7DaysSales(wName);
                System.out.println("[WholesalerReportPages] buildPeriodBars — 7 أيام:");
                for (DayData dd : days7) {
                    System.out.println("  " + dd.dateStr + " → " + dd.value + " دج");
                    vals.add(dd.value);
                    labels.add(dd.label);
                }
            }
            case "السنة" -> {
                // آخر 12 شهراً
                List<com.market.model.Invoice> wSales = ReportDataHelper.getSalesInvoices(wName);
                for (int i = 11; i >= 0; i--) {
                    String m = now.minusMonths(i).toString().substring(0, 7);
                    double v = wSales.stream()
                        .filter(iv -> iv.date != null && iv.date.startsWith(m))
                        .mapToDouble(iv -> iv.amount).sum();
                    vals.add(v);
                    labels.add(m.substring(5));
                }
            }
            default -> {
                // آخر 6 أشهر
                List<com.market.model.Invoice> wSales = ReportDataHelper.getSalesInvoices(wName);
                for (int i = 5; i >= 0; i--) {
                    String m = now.minusMonths(i).toString().substring(0, 7);
                    double v = wSales.stream()
                        .filter(iv -> iv.date != null && iv.date.startsWith(m))
                        .mapToDouble(iv -> iv.amount).sum();
                    vals.add(v);
                    labels.add(m.substring(5));
                }
            }
        }

        double maxV = vals.stream().mapToDouble(Double::doubleValue).max().orElse(1);
        if (maxV <= 0) maxV = 1;
        final double fMax = maxV;

        HBox barsRow = new HBox(8);
        barsRow.setAlignment(Pos.BOTTOM_CENTER);
        barsRow.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        barsRow.setPadding(new Insets(10, 16, 0, 16));
        barsRow.setMinHeight(180);

        int maxIdx = vals.indexOf(vals.stream().mapToDouble(Double::doubleValue).max().orElse(-1));

        for (int i = 0; i < vals.size(); i++) {
            double val = vals.get(i);
            int barH = (int)(val / fMax * 140);
            if (barH < 4 && val > 0) barH = 4;

            VBox col = new VBox(4);
            col.setAlignment(Pos.BOTTOM_CENTER);
            HBox.setHgrow(col, Priority.ALWAYS);

            Label valLbl = new Label(val >= 1000 ? String.format("%.0fك", val/1000) : String.format("%.0f", val));
            valLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + (i == maxIdx ? "#ffd700" : ACCENT) + ";");

            Region bar = new Region();
            bar.setPrefHeight(barH > 0 ? barH : 2);
            bar.setMaxWidth(Double.MAX_VALUE);
            bar.setStyle("-fx-background-color:" + (i == maxIdx ? "#ffd700" : ACCENT) + ";-fx-background-radius:4 4 0 0;");

            Label monLbl = new Label(labels.get(i));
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

        public static ScrollPane settingsPage(WholesalerViewModel vm) {
        String uid = vm.getUid();
        com.market.model.UserAccount acc = com.market.util.Session.get();

        VBox page = new VBox(20); page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── عنوان الصفحة ──
        HBox titleRow = new HBox(10);
        titleRow.setAlignment(Pos.CENTER_RIGHT);
        Label t = new Label("⚙ الإعدادات");
        t.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        titleRow.getChildren().add(t);

        // ══ 1. معلومات الحساب ══
        VBox accountBox = sectionCard("👤 معلومات الحساب");

        // شارة الدور فقط (بدون أيقونة)
        Label roleLabel = new Label("تاجر جملة");
        roleLabel.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 10;-fx-background-radius:20;");

        VBox avatarBox = new VBox(6, roleLabel);
        avatarBox.setAlignment(Pos.CENTER);
        avatarBox.setPadding(new Insets(0, 0, 8, 0));
        accountBox.getChildren().add(avatarBox);

        TextField nameField = fld("الاسم الكامل");
        nameField.setText(acc != null ? acc.fullName : Session.getName());
        TextField userField = fld("اسم المستخدم");
        userField.setText(uid); userField.setEditable(false);
        userField.setStyle(userField.getStyle() + "-fx-opacity:0.6;");
        TextField phoneField = fld("رقم الهاتف");
        phoneField.setText(acc != null && acc.phone != null ? acc.phone : "");

        Button saveBtn = new Button("💾 حفظ التغييرات");
        saveBtn.setPrefWidth(Double.MAX_VALUE); saveBtn.setPrefHeight(40);
        saveBtn.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:13px;"
                       + "-fx-font-weight:bold;-fx-background-radius:8;-fx-cursor:hand;");
        saveBtn.setOnAction(e -> {
            if (acc != null) {
                if (!nameField.getText().trim().isEmpty()) acc.fullName = nameField.getText().trim();
                if (!phoneField.getText().trim().isEmpty()) acc.phone = phoneField.getText().trim();
            }
            vm.updateDisplayName(nameField.getText().trim());
            new Alert(Alert.AlertType.INFORMATION, "✅ تم حفظ التغييرات!").showAndWait();
        });

        accountBox.getChildren().addAll(
            fldBox("الاسم الكامل", nameField),
            fldBox("اسم المستخدم", userField),
            fldBox("رقم الهاتف", phoneField),
            saveBtn
        );

        // ══ 2. إعدادات الإشعارات ══
        VBox notifBox = sectionCard("🔔 إعدادات الإشعارات");
        Label notifDesc = new Label("فعّل أو عطّل الإشعارات التي تريد تلقيها — التغيير فوري وخاص بك");
        notifDesc.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
        notifDesc.setWrapText(true);

        // سويتش بدل CheckBox — مظهر احترافي
        javafx.scene.control.ToggleButton swNewOrder   = makeNotifSwitch("📦 طلب جديد من تاجر التجزئة",      uid, SharedData.NOTIF_NEW_ORDER);
        javafx.scene.control.ToggleButton swStockLow   = makeNotifSwitch("🟠 تنبيه عند قرب نفاذ المخزون",    uid, SharedData.NOTIF_STOCK_LOW);
        javafx.scene.control.ToggleButton swStockOut   = makeNotifSwitch("🔴 تنبيه عند نفاذ المخزون تماماً", uid, SharedData.NOTIF_STOCK_OUT);

        // حد المخزون المنخفض
        TextField threshFld = fld("عدد الصناديق");
        threshFld.setText(String.valueOf(SharedData.lowStockThreshold));
        threshFld.setPrefWidth(120);
        Button threshSave = new Button("💾 حفظ");
        threshSave.setStyle("-fx-background-color:" + ACCENT + "33;-fx-text-fill:" + ACCENT
                          + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;-fx-font-weight:bold;");
        threshSave.setOnAction(e -> {
            try {
                int val = Integer.parseInt(threshFld.getText().trim());
                if (val > 0) { SharedData.lowStockThreshold = val; new Alert(Alert.AlertType.INFORMATION, "✅ تم حفظ الحد: " + val + " صندوق").showAndWait(); }
            } catch (Exception ex) { new Alert(Alert.AlertType.ERROR, "⚠ أدخل رقماً صحيحاً").showAndWait(); }
        });

        Label threshLbl = new Label("🔽 حد تنبيه المخزون المنخفض:");
        threshLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        notifBox.getChildren().addAll(
            notifDesc, new Separator(),
            (javafx.scene.Node) swNewOrder.getUserData(),
            (javafx.scene.Node) swStockLow.getUserData(),
            (javafx.scene.Node) swStockOut.getUserData(),
            new Separator(), threshLbl,
            new HBox(10, threshFld, threshSave)
        );

        // ══ تسجيل الخروج ══
        Button logoutBtn = new Button("← تسجيل الخروج");
        logoutBtn.setPrefWidth(Double.MAX_VALUE); logoutBtn.setPrefHeight(42);
        logoutBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:13px;"
                         + "-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;"
                         + "-fx-border-color:#ff6b6b44;-fx-border-radius:10;-fx-border-width:1;");
        logoutBtn.setOnAction(e -> { vm.stopStockCheckTimer(); Session.clear(); com.market.view.SelectionView.show(); });

        page.getChildren().addAll(titleRow, accountBox, notifBox, logoutBtn);
        return scroll(page);
    }

    // سويتش إشعار احترافي بدل CheckBox
    private static javafx.scene.control.ToggleButton makeNotifSwitch(String label, String uid, String type) {
        boolean enabled = SharedData.isNotifEnabled(uid, type);
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
        row.setPadding(new Insets(8, 4, 8, 4));
        javafx.scene.control.ToggleButton sw = new javafx.scene.control.ToggleButton(enabled ? "مفعّل" : "معطّل");
        sw.setSelected(enabled);
        String onStyle  = "-fx-background-color:" + ACCENT + "33;-fx-text-fill:" + ACCENT
                        + ";-fx-font-size:11px;-fx-font-weight:bold;-fx-background-radius:20;-fx-padding:4 12;-fx-cursor:hand;"
                        + "-fx-border-color:" + ACCENT + "66;-fx-border-radius:20;-fx-border-width:1;";
        String offStyle = "-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT2()
                        + ";-fx-font-size:11px;-fx-background-radius:20;-fx-padding:4 12;-fx-cursor:hand;"
                        + "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:20;-fx-border-width:1;";
        sw.setStyle(enabled ? onStyle : offStyle);
        sw.selectedProperty().addListener((o, v, n) -> {
            SharedData.setNotif(uid, type, n);
            sw.setText(n ? "مفعّل" : "معطّل");
            sw.setStyle(n ? onStyle : offStyle);
        });
        Label lbl = new Label(label);
        lbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;");
        HBox.setHgrow(lbl, Priority.ALWAYS);
        // في RTL + addAll(sw, lbl): sw يظهر يمين، lbl يظهر يسار
        row.getChildren().addAll(sw, lbl);
        sw.setUserData(row);
        return sw;
    }

    // ══════════════════════════════════════════════════════════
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
}
