package com.market.view;

import com.market.model.*;
import com.market.util.Session;
import com.market.util.SharedData;
import com.market.util.NotificationManager;
import com.market.util.ThemeManager;
import com.market.util.IkonHelper;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

public class DriverPages {

    private static final String ACCENT = "#fb923c";

    // ══════════════════════════════════════════════════════════
    //  فواتيري — KPIs + فلتر + جدول
    // ══════════════════════════════════════════════════════════
    public static ScrollPane invoicesPage() {
        String driverId   = Session.get().username;
        String driverName = Session.getName();

        VBox page = new VBox(0);
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");

        // ── Topbar ──
        HBox topBar = new HBox(12);
        topBar.setPadding(new Insets(14, 20, 14, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        topBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Label title = new Label("🧾 فواتيري");
        title.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        TextField searchFld = new TextField();
        searchFld.setPromptText("🔍 ابحث برقم الفاتورة أو اسم التاجر...");
        searchFld.setPrefHeight(36); searchFld.setPrefWidth(260);
        searchFld.setStyle(ThemeManager.fieldStyle());

        ToggleGroup tg = new ToggleGroup();
        ToggleButton allBtn  = filterBtn("الكل",   tg);
        ToggleButton paidBtn = filterBtn("مدفوعة", tg);
        ToggleButton pendBtn = filterBtn("معلقة",  tg);
        allBtn.setSelected(true);
        HBox filters = new HBox(6, allBtn, paidBtn, pendBtn);
        filters.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        topBar.getChildren().addAll(title, sp, searchFld, filters);

        // ── KPIs ──
        // الفلترة بـ driverId (username) لضمان الربط الصحيح
        List<Invoice> myInvoices = SharedData.invoices.stream()
            .filter(i -> i.type.equals("شراء") &&
                        (driverId.equals(i.driverId) || i.toName.equals(driverName)))
            .collect(Collectors.toList());

        long paid    = myInvoices.stream().filter(i -> i.status.equals("مدفوعة")).count();
        long pending = myInvoices.stream().filter(i -> i.status.equals("معلقة")).count();
        double totalEarned = myInvoices.stream()
            .filter(i -> i.status.equals("مدفوعة"))
            .mapToDouble(i -> {
                ShipmentData s = SharedData.shipments.stream()
                    .filter(sh -> sh.id.equals(i.relatedOrderId)).findFirst().orElse(null);
                return s != null ? SharedData.calcDriverDue(s) : i.amount;
            }).sum();

        // حساب المبلغ المقدّر المستحق من الفواتير المعلقة
        double estimatedPending = 0;
        for (Invoice inv : myInvoices) {
            if (!inv.status.equals("معلقة")) continue;
            ShipmentData ship = SharedData.shipments.stream()
                .filter(s -> s.id.equals(inv.relatedOrderId)).findFirst().orElse(null);
            if (ship != null) {
                estimatedPending += SharedData.calcDriverDue(ship);
            }
        }

        HBox kpis = new HBox(14);
        kpis.setPadding(new Insets(14, 20, 14, 20));
        kpis.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        kpis.getChildren().addAll(
            kpiCard("🧾", "إجمالي الفواتير",  String.valueOf(myInvoices.size()),          ACCENT),
            kpiCard("✅", "مدفوعة",            String.valueOf(paid),                       "#00e5a0"),
            kpiCard("⏳", "معلقة",             String.valueOf(pending),                    "#fb923c"),
            kpiCard("💰", "مجموع أرباحي",     String.format("%.2f دج", totalEarned),     "#4d9fff"),
            kpiCard("💵", "صافي لك (معلق)",   String.format("%.2f دج", estimatedPending), "#a78bfa")
        );

        // ── جدول الفواتير ──
        TableView<Invoice> tbl = styledTable();
        tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        // عمود الحالة الملون
        TableColumn<Invoice, Void> statusCol = new TableColumn<>("الحالة");
        statusCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e);
                if (e || getTableRow() == null || getTableRow().getItem() == null) { setGraphic(null); return; }
                String s  = getTableRow().getItem().status;
                String bg = s.equals("مدفوعة") ? "#00e5a022" : "#fb923c22";
                String fg = s.equals("مدفوعة") ? "#00e5a0"   : "#fb923c";
                Label l = new Label(s.equals("مدفوعة") ? "✅ مدفوعة" : "⏳ معلقة");
                l.setStyle("-fx-background-color:" + bg + ";-fx-text-fill:" + fg +
                        ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 8;-fx-background-radius:6;");
                setGraphic(l); setText(null);
            }
        });

        // عمود عرض التفاصيل
        TableColumn<Invoice, Void> viewCol = new TableColumn<>("تفاصيل");
        viewCol.setCellFactory(c -> new TableCell<>() {
            final Button btn = new Button("👁 عرض");
            {
                btn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT +
                        ";-fx-background-radius:6;-fx-padding:4 10;-fx-cursor:hand;");
                btn.setOnAction(e -> {
                    Invoice inv = getTableRow().getItem();
                    if (inv == null) return;
                    DriverView.content.getChildren().setAll(invoiceDetailPage(inv));
                });
            }
            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e); setGraphic(e ? null : btn);
            }
        });

        tbl.getColumns().addAll(
            col("رقم الفاتورة",   i -> i.id),
            col("تاجر الجملة",   i -> i.fromName),
            col("صافي ربحي",     i -> {
                if (!i.status.equals("مدفوعة")) return "—";
                ShipmentData s = SharedData.shipments.stream()
                    .filter(sh -> sh.id.equals(i.relatedOrderId)).findFirst().orElse(null);
                double net = s != null ? SharedData.calcDriverDue(s) : i.amount;
                return String.format("%.2f دج", net);
            }),
            statusCol,
            col("التاريخ",       i -> i.date),
            viewCol
        );

        Runnable refresh = () -> {
            tbl.getItems().clear();
            String sel = ((ToggleButton) tg.getSelectedToggle()).getText();
            String kw  = searchFld.getText().trim().toLowerCase();
            SharedData.invoices.stream()
                .filter(i -> i.type.equals("شراء") &&
                            (driverId.equals(i.driverId) || i.toName.equals(driverName)))
                .filter(i -> sel.equals("الكل") || i.status.equals(sel))
                .filter(i -> kw.isEmpty() || i.id.toLowerCase().contains(kw)
                          || i.fromName.toLowerCase().contains(kw))
                .sorted((a, b) -> b.id.compareTo(a.id))
                .forEach(tbl.getItems()::add);
        };
        refresh.run();
        tg.selectedToggleProperty().addListener((o, v, n) -> refresh.run());
        searchFld.textProperty().addListener((o, v, n) -> refresh.run());

        // ── مستمع تحديث الشحنات — يُحدِّث فواتير الناقل فوراً ──
        Runnable shipListener = () -> javafx.application.Platform.runLater(refresh);
        SharedData.addShipmentUpdateListener(shipListener);
        // ✅ إصلاح Realtime: تحديث عند وصول شحنات جديدة من Supabase polling
        Runnable dataListener = () -> javafx.application.Platform.runLater(refresh);
        SharedData.addDataUpdateListener(dataListener);
        tbl.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                SharedData.removeShipmentUpdateListener(shipListener);
                SharedData.removeDataUpdateListener(dataListener);
            }
        });

        VBox tableCard = card(tbl);
        page.getChildren().addAll(topBar, kpis, tableCard);
        return scroll(page);
    }

    // ── تفاصيل الفاتورة المدفوعة ────────────────────────────
    private static ScrollPane invoiceDetailPage(Invoice inv) {
        VBox page = new VBox(20); page.setPadding(new Insets(32));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        page.setMaxWidth(700);

        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() +
                ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> DriverView.content.getChildren().setAll(invoicesPage()));

        VBox invCard = new VBox(16); invCard.setPadding(new Insets(28));
        invCard.setStyle(ThemeManager.cardStyle() + "-fx-border-color:" + ACCENT + "55;-fx-border-width:1;");

        Label invTitle = new Label(inv.status.equals("مدفوعة") ? "🧾 تفاصيل الفاتورة" : "🧾 تفاصيل الفاتورة المعلقة");
        invTitle.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label invId = new Label("رقم الفاتورة: " + inv.id + "   |   التاريخ: " + inv.date);
        invId.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        HBox parties = new HBox(40);
        parties.getChildren().addAll(
            new VBox(4, lbl("من:", ThemeManager.TEXT2(), 11), lbl(inv.fromName, ThemeManager.TEXT1(), 15), lbl("تاجر الجملة", ThemeManager.TEXT2(), 11)),
            new VBox(4, lbl("إلى:", ThemeManager.TEXT2(), 11), lbl(inv.toName, ThemeManager.TEXT1(), 15), lbl("ناقل البضائع", ThemeManager.TEXT2(), 11))
        );

        final ShipmentData ship = (inv.relatedOrderId != null)
            ? SharedData.shipments.stream().filter(s -> s.id.equals(inv.relatedOrderId)).findFirst().orElse(null)
            : null;

        VBox details = new VBox(8);
        details.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");

        if (ship != null) {
            details.getChildren().add(lbl("📦 المنتجات المنقولة في الشحنة " + ship.id + ":", ThemeManager.TEXT2(), 12));
            for (ShipmentData.ShipmentItem item : ship.items) {
                HBox row = new HBox();
                Label n = new Label("• " + item.productName + " — " + (int)item.quantity + " صندوق × " + item.kgPerBox + " كغ = " + (int)item.totalKg() + " كغ");
                n.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:12px;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label v = new Label(String.format("%.2f دج", item.total())); v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";");
                row.getChildren().addAll(n, sp2, v); details.getChildren().add(row);
            }
            double itemsTotal = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::total).sum();

            double driverNetCalc     = SharedData.calcDriverDue(ship);
            // حساب السعر الخاص باستخدام الدالة الموحَّدة
            double specialPriceTotal = SharedData.calcSpecialPriceTotal(ship);

            // مجموع فواتير تجار التجزئة الفعلية
            double retailInvoicesTotal = SharedData.invoices.stream()
                .filter(i -> i.relatedOrderId != null
                          && i.relatedOrderId.equals(ship.id)
                          && "بيع".equals(i.type))
                .mapToDouble(i -> i.amount).sum();

            // إذا لم تُنشأ فواتير بعد، نعرض التقدير الأولي
            double retailSalesDisplay = retailInvoicesTotal > 0
                ? retailInvoicesTotal
                : (itemsTotal + specialPriceTotal);

            details.getChildren().addAll(new Separator(), lbl("📊 حساب صافي الناقل:", ThemeManager.TEXT2(), 12));

            // ✅ المعادلة الصحيحة: فواتير التجزئة − السعر الخاص − الأجور − الضريبة
            details.getChildren().addAll(
                costRow("مجموع فواتير تجار التجزئة:", String.format("%.2f دج", retailSalesDisplay)),
                costRow("مجموع السعر الخاص:", String.format("- %.2f دج", specialPriceTotal))
            );


            details.getChildren().addAll(
                costRow("أجور العمال:", String.format("- %.2f دج", ship.unloadingCost)),
                costRow("ضريبة السوق:", String.format("- %.2f دج", ship.marketTax))
            );
        }

        HBox totalRow = new HBox();
        totalRow.setStyle("-fx-border-color:" + ACCENT + "44;-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");
        Label tl = new Label("صافي ربحك:"); tl.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region sp3 = new Region(); HBox.setHgrow(sp3, Priority.ALWAYS);
        // ✅ إصلاح: حساب المبلغ الصحيح من بيانات الشحنة مباشرة بدل inv.amount القديم
        double displayNet = (ship != null) ? SharedData.calcDriverDue(ship) : inv.amount;
        Label tv = new Label(String.format("%.2f دج", displayNet)); tv.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:#00e5a0;");
        totalRow.getChildren().addAll(tl, sp3, tv);

        boolean isPaid = inv.status.equals("مدفوعة");
        Label statusLbl = isPaid
            ? new Label("✅ مدفوعة")
            : new Label("⏳ معلقة");
        statusLbl.setStyle(isPaid
            ? "-fx-background-color:#00e5a022;-fx-text-fill:#00e5a0;-fx-font-size:13px;-fx-font-weight:bold;-fx-padding:6 14;-fx-background-radius:8;"
            : "-fx-background-color:#fb923c22;-fx-text-fill:#fb923c;-fx-font-size:13px;-fx-font-weight:bold;-fx-padding:6 14;-fx-background-radius:8;");

        // زر تصدير PDF — لا يُفتح PDF إلا عند الضغط على الزر
        Button pdfBtn = new Button();
        pdfBtn.setGraphic(IkonHelper.icon("fas-file-pdf", 15, ACCENT));
        pdfBtn.setText("  تصدير PDF");
        pdfBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;");
        pdfBtn.setOnMouseEntered(e -> pdfBtn.setStyle("-fx-background-color:" + ACCENT + "33;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;-fx-cursor:hand;-fx-border-color:" + ACCENT + ";-fx-border-radius:8;-fx-border-width:1;"));
        pdfBtn.setOnMouseExited(e -> pdfBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;"));
        pdfBtn.setOnAction(e -> {
            try {
                com.market.util.InvoiceExporter.exportDriverInvoice(inv, ship);
                javafx.scene.control.Alert ok = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                ok.setTitle("تصدير PDF"); ok.setHeaderText("✅ تم فتح الفاتورة");
                ok.setContentText("لحفظها كـ PDF:\n1. اضغط Ctrl+P\n2. اختر «حفظ كـ PDF»\n3. اضغط حفظ\n\n📁 " + com.market.util.ReportExporter.getOutputDirPath());
                ok.showAndWait();
            } catch (Exception ex) {
                javafx.scene.control.Alert err = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                err.setHeaderText("❌ فشل التصدير: " + ex.getMessage()); err.showAndWait();
            }
        });

        HBox actionRow = new HBox(12, statusLbl, new javafx.scene.layout.Region(), pdfBtn);
        HBox.setHgrow(actionRow.getChildren().get(1), javafx.scene.layout.Priority.ALWAYS);
        actionRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        invCard.getChildren().addAll(invTitle, invId, new Separator(), parties, details, totalRow, actionRow);
        page.getChildren().addAll(backBtn, invCard);
        return scroll(page);
    }

    // ── معلومات الفاتورة المعلقة ─────────────────────────────
    private static void showPendingInvoiceInfo(Invoice inv) {
        ShipmentData ship = SharedData.shipments.stream()
            .filter(s -> s.id.equals(inv.relatedOrderId)).findFirst().orElse(null);

        // صافي الناقل = المبلغ الواجب دفعه للناقل
        // (إجمالي الشحنة − أجور التنزيل − الضريبة) — معادلة موحّدة مع driverInvoicePage
        double driverNetAmount = SharedData.calcDriverDue(ship);
        double totalBoxes  = ship != null ? ship.items.stream().mapToDouble(si -> si.quantity).sum() : 0;
        double totalKg     = ship != null ? ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::totalKg).sum() : 0;
        double itemsTotal  = ship != null ? ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::total).sum() : 0;
        double margin      = ship != null ? ship.profitMarginPerKg : SharedData.globalSpecialPrice;
        double labor       = ship != null ? ship.unloadingCost : 0;
        double tax         = ship != null ? ship.marketTax : 0;

        // عرض تفاصيل الحساب
        String breakdown = String.format(
            "قيمة البضاعة: %.2f دج\n" +
            "أجور العمال: - %.2f دج\n" +
            "ضريبة السوق: - %.2f دج",
            itemsTotal,
            labor, tax
        );

        Alert info = new Alert(Alert.AlertType.INFORMATION);
        info.setTitle("فاتورة في الانتظار");
        info.setHeaderText("⏳ فاتورة من: " + inv.fromName);
        info.setContentText(
            "الشحنة: " + (ship != null ? ship.id : "—") + "\n" +
            "إجمالي الصناديق: " + (int)totalBoxes + " صندوق\n" +
            "──────────────────\n" +
            breakdown + "\n" +
            "══════════════════\n" +
            "💰 صافي لك: " +
            String.format("%.2f دج", driverNetAmount)
        );
        info.showAndWait();
    }

    // ══════════════════════════════════════════════════════════
    //  تجار الجملة — بطاقة لكل تاجر + فواتيره عند الضغط
    // ══════════════════════════════════════════════════════════
    public static ScrollPane wholesalersPage() {
        return wholesalersPage(null);
    }

    public static ScrollPane wholesalersPage(String selectedWholesaler) {
        String driverId   = Session.get().username;
        String driverName = Session.getName();

        VBox page = new VBox(0);
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");

        // ── Topbar ──
        HBox topBar = new HBox(12);
        topBar.setPadding(new Insets(14, 20, 14, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        topBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Label title = new Label("🏪 تجار الجملة");
        title.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        TextField searchFld = new TextField();
        searchFld.setPromptText("🔍 ابحث عن تاجر جملة...");
        searchFld.setPrefHeight(36); searchFld.setPrefWidth(260);
        searchFld.setStyle(ThemeManager.fieldStyle());

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        topBar.getChildren().addAll(title, sp, searchFld);

        // ── قائمة تجار الجملة ──
        // نجمع كل تاجر من الفواتير + الشحنات
        Map<String, long[]> wMap = new LinkedHashMap<>();
        SharedData.invoices.stream()
            .filter(i -> i.type.equals("شراء") &&
                        (driverId.equals(i.driverId) || i.toName.equals(driverName)))
            .forEach(i -> {
                wMap.computeIfAbsent(i.fromName, k -> new long[]{0, 0});
                if (i.status.equals("مدفوعة")) wMap.get(i.fromName)[0]++;
                else                            wMap.get(i.fromName)[1]++;
            });
        SharedData.shipments.stream()
            .filter(s -> s.driverName.equals(driverName))
            .forEach(s -> wMap.computeIfAbsent(s.wholesalerName, k -> new long[]{0, 0}));

        VBox listArea = new VBox(12);
        listArea.setPadding(new Insets(16, 20, 16, 20));
        listArea.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── Panel تفاصيل تاجر ──
        VBox detailPanel = new VBox(0);
        detailPanel.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");

        Runnable[] refreshDetail = new Runnable[1];

        Runnable refreshList = () -> {
            listArea.getChildren().clear();
            String kw = searchFld.getText().trim().toLowerCase();
            if (wMap.isEmpty()) {
                Label empty = new Label("😕 لم تتعامل مع أي تاجر جملة بعد");
                empty.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:14px;");
                listArea.getChildren().add(empty);
                return;
            }
            wMap.entrySet().stream()
                .filter(e -> kw.isEmpty() || e.getKey().toLowerCase().contains(kw))
                .forEach(entry -> {
                    String wn   = entry.getKey();
                    long   paid = entry.getValue()[0];
                    long   pend = entry.getValue()[1];
                    double totalPaid = SharedData.invoices.stream()
                        .filter(i -> i.type.equals("شراء") &&
                                    (driverId.equals(i.driverId) || i.toName.equals(driverName))
                                  && i.fromName.equals(wn) && i.status.equals("مدفوعة"))
                        .mapToDouble(i -> {
                            ShipmentData s = SharedData.shipments.stream()
                                .filter(sh -> sh.id.equals(i.relatedOrderId)).findFirst().orElse(null);
                            return s != null ? SharedData.calcDriverDue(s) : i.amount;
                        }).sum();
                    long shipCount = SharedData.shipments.stream()
                        .filter(s -> s.driverName.equals(driverName) && s.wholesalerName.equals(wn)).count();

                    boolean isSelected = wn.equals(selectedWholesaler);
                    String cardStyle = ThemeManager.cardStyle()
                        + (pend > 0 ? "-fx-border-color:#fb923c55;" : "-fx-border-color:" + (isSelected ? "#4d9fff88;" : ThemeManager.BORDER() + ";"))
                        + "-fx-border-width:1;-fx-background-radius:12;-fx-cursor:hand;";

                    VBox card = new VBox(10); card.setPadding(new Insets(16));
                    card.setStyle(cardStyle);

                    // صف العنوان
                    HBox header = new HBox(12); header.setAlignment(Pos.CENTER_RIGHT);
                    // أيقونة دائرة
                    StackPane iconBox = new StackPane();
                    Circle ic = new Circle(20); ic.setFill(Color.web("#fb923c22")); ic.setStroke(Color.web("#fb923c66")); ic.setStrokeWidth(1);
                    Label iconLbl = new Label("🏪"); iconLbl.setStyle("-fx-font-size:16px;");
                    iconBox.getChildren().addAll(ic, iconLbl);
                    Label nm = new Label(wn); nm.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
                    Region hsp = new Region(); HBox.setHgrow(hsp, Priority.ALWAYS);
                    Label statusBadge;
                    if (pend > 0) {
                        statusBadge = new Label("⏳ " + pend + " معلقة");
                        statusBadge.setStyle("-fx-background-color:#fb923c22;-fx-text-fill:#fb923c;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:4 10;-fx-background-radius:8;");
                    } else {
                        statusBadge = new Label("✅ كل شيء مدفوع");
                        statusBadge.setStyle("-fx-background-color:#00e5a022;-fx-text-fill:#00e5a0;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:4 10;-fx-background-radius:8;");
                    }
                    header.getChildren().addAll(iconBox, nm, hsp, statusBadge);

                    // إحصاءات سريعة
                    HBox statsRow = new HBox(20); statsRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
                    Label paidLbl = new Label("✅ مدفوعة: " + paid); paidLbl.setStyle("-fx-text-fill:#00e5a0;-fx-font-size:12px;-fx-font-weight:bold;");
                    Label pendLbl = new Label("⏳ معلقة: " + pend); pendLbl.setStyle("-fx-text-fill:#fb923c;-fx-font-size:12px;-fx-font-weight:bold;");
                    Label earnLbl = new Label("💰 محصّل: " + String.format("%.2f دج", totalPaid)); earnLbl.setStyle("-fx-text-fill:#4d9fff;-fx-font-size:12px;");
                    Label shipLbl = new Label("🚛 شحنات: " + shipCount); shipLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
                    statsRow.getChildren().addAll(paidLbl, pendLbl, earnLbl, shipLbl);

                    card.getChildren().addAll(header, statsRow);

                    // hover effect
                    card.setOnMouseEntered(e -> card.setStyle(card.getStyle().replace(ThemeManager.BG2(), ThemeManager.BG3())));
                    card.setOnMouseExited(e  -> card.setStyle(card.getStyle().replace(ThemeManager.BG3(), ThemeManager.BG2())));

                    // عند الضغط: عرض فواتير هذا التاجر
                    card.setOnMouseClicked(e -> {
                        DriverView.content.getChildren().setAll(wholesalerInvoicesPage(wn));
                    });

                    listArea.getChildren().add(card);
                });

            if (listArea.getChildren().isEmpty()) {
                Label noRes = new Label("لا يوجد تاجر بهذا الاسم");
                noRes.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:14px;");
                listArea.getChildren().add(noRes);
            }
        };

        refreshList.run();
        searchFld.textProperty().addListener((o, v, n) -> refreshList.run());

        ScrollPane listScroll = new ScrollPane(listArea);
        listScroll.setFitToWidth(true); listScroll.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        listScroll.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
        VBox.setVgrow(listScroll, Priority.ALWAYS);

        page.getChildren().addAll(topBar, listScroll);
        ScrollPane sp2 = new ScrollPane(page);
        sp2.setFitToWidth(true); sp2.setFitToHeight(true);
        sp2.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        sp2.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
        return sp2;
    }

    // ── صفحة فواتير تاجر جملة محدد ──────────────────────────
    public static ScrollPane wholesalerInvoicesPage(String wholesalerName) {
        String driverId   = Session.get().username;
        String driverName = Session.getName();

        VBox page = new VBox(0);
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");

        // Topbar
        HBox topBar = new HBox(12);
        topBar.setPadding(new Insets(14, 20, 14, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        topBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:transparent;-fx-text-fill:#4d9fff;-fx-font-size:13px;-fx-cursor:hand;");
        backBtn.setOnAction(e -> DriverView.content.getChildren().setAll(wholesalersPage()));

        Label title = new Label("🏪 " + wholesalerName);
        title.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        topBar.getChildren().addAll(title, sp, backBtn);

        // KPIs خاصة بهذا التاجر
        List<Invoice> wInvoices = SharedData.invoices.stream()
            .filter(i -> i.type.equals("شراء") &&
                        (driverId.equals(i.driverId) || i.toName.equals(driverName))
                     && i.fromName.equals(wholesalerName))
            .collect(Collectors.toList());

        long wPaid   = wInvoices.stream().filter(i -> i.status.equals("مدفوعة")).count();
        long wPend   = wInvoices.stream().filter(i -> i.status.equals("معلقة")).count();
        double wEarned = wInvoices.stream().filter(i -> i.status.equals("مدفوعة")).mapToDouble(i -> {
            ShipmentData s = SharedData.shipments.stream()
                .filter(sh -> sh.id.equals(i.relatedOrderId)).findFirst().orElse(null);
            return s != null ? SharedData.calcDriverDue(s) : i.amount;
        }).sum();
        long wShips  = SharedData.shipments.stream()
            .filter(s -> s.driverName.equals(driverName) && s.wholesalerName.equals(wholesalerName)).count();

        HBox kpis = new HBox(14);
        kpis.setPadding(new Insets(14, 20, 14, 20));
        kpis.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        kpis.getChildren().addAll(
            kpiCard("🧾", "إجمالي الفواتير", String.valueOf(wInvoices.size()),          ACCENT),
            kpiCard("✅", "مدفوعة",           String.valueOf(wPaid),                     "#00e5a0"),
            kpiCard("⏳", "معلقة",            String.valueOf(wPend),                     "#fb923c"),
            kpiCard("💰", "مجموع أرباحي",    String.format("%.2f دج", wEarned),         "#4d9fff"),
            kpiCard("🚛", "الشحنات",          String.valueOf(wShips),                    "#a78bfa")
        );

        // فلتر ثنائي
        ToggleGroup tg = new ToggleGroup();
        ToggleButton allBtn  = filterBtn("الكل",   tg);
        ToggleButton paidBtn = filterBtn("مدفوعة", tg);
        ToggleButton pendBtn = filterBtn("معلقة",  tg);
        allBtn.setSelected(true);
        HBox filterRow = new HBox(8, allBtn, paidBtn, pendBtn);
        filterRow.setPadding(new Insets(0, 20, 12, 20));
        filterRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // جدول الفواتير
        TableView<Invoice> tbl = styledTable();
        tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Invoice, Void> statusCol = new TableColumn<>("الحالة");
        statusCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e);
                if (e || getTableRow() == null || getTableRow().getItem() == null) { setGraphic(null); return; }
                String s  = getTableRow().getItem().status;
                Label l = new Label(s.equals("مدفوعة") ? "✅ مدفوعة" : "⏳ معلقة");
                String bg = s.equals("مدفوعة") ? "#00e5a022" : "#fb923c22";
                String fg = s.equals("مدفوعة") ? "#00e5a0"   : "#fb923c";
                l.setStyle("-fx-background-color:" + bg + ";-fx-text-fill:" + fg +
                        ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 8;-fx-background-radius:6;");
                setGraphic(l); setText(null);
            }
        });

        TableColumn<Invoice, Void> viewCol = new TableColumn<>("تفاصيل");
        viewCol.setCellFactory(c -> new TableCell<>() {
            final Button btn = new Button("👁 عرض");
            {
                btn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT +
                        ";-fx-background-radius:6;-fx-padding:4 10;-fx-cursor:hand;");
                btn.setOnAction(e -> {
                    Invoice inv = getTableRow().getItem();
                    if (inv == null) return;
                    DriverView.content.getChildren().setAll(invoiceDetailPage(inv));
                });
            }
            @Override protected void updateItem(Void v, boolean e) {
                super.updateItem(v, e); setGraphic(e ? null : btn);
            }
        });

        tbl.getColumns().addAll(
            col("رقم الفاتورة", i -> i.id),
            col("صافي ربحي",    i -> {
                if (!i.status.equals("مدفوعة")) return "—";
                ShipmentData s = SharedData.shipments.stream()
                    .filter(sh -> sh.id.equals(i.relatedOrderId)).findFirst().orElse(null);
                double net = s != null ? SharedData.calcDriverDue(s) : i.amount;
                return String.format("%.2f دج", net);
            }),
            statusCol,
            col("التاريخ",     i -> i.date),
            viewCol
        );

        Runnable refresh = () -> {
            tbl.getItems().clear();
            String sel = ((ToggleButton) tg.getSelectedToggle()).getText();
            wInvoices.stream()
                .filter(i -> sel.equals("الكل") || i.status.equals(sel))
                .sorted((a, b) -> b.id.compareTo(a.id))
                .forEach(tbl.getItems()::add);
        };
        refresh.run();
        tg.selectedToggleProperty().addListener((o, v, n) -> refresh.run());

        page.getChildren().addAll(topBar, kpis, filterRow, card(tbl));
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  الإعدادات
    // ══════════════════════════════════════════════════════════
    public static ScrollPane settingsPage() {
        com.market.model.UserAccount acc = Session.get();
        String name = Session.getName();
        String user = acc != null ? acc.username : "";

        VBox page = new VBox(20); page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox titleRow = new HBox(10); titleRow.setAlignment(Pos.CENTER_RIGHT);
        Label title = new Label("⚙ الإعدادات");
        title.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        titleRow.getChildren().add(title);

        // ══ 1. معلومات الحساب ══
        VBox infoBox = sectionCard("🚛 معلومات الناقل");

        Label roleLabel = new Label("ناقل البضائع");
        roleLabel.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT
                        + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 10;-fx-background-radius:20;");
        VBox avatarBox = new VBox(6, roleLabel);
        avatarBox.setAlignment(Pos.CENTER); avatarBox.setPadding(new Insets(0, 0, 8, 0));
        infoBox.getChildren().add(avatarBox);

        TextField nameField  = fld("الاسم الكامل");   nameField.setText(name);
        TextField userField  = fld("اسم المستخدم");   userField.setText(user);
        userField.setEditable(false); userField.setStyle(userField.getStyle() + "-fx-opacity:0.6;");
        TextField phoneField = fld("رقم الهاتف");
        phoneField.setText(acc != null && acc.phone != null ? acc.phone : "");

        Button saveBtn = new Button("💾 حفظ التغييرات");
        saveBtn.setPrefWidth(Double.MAX_VALUE); saveBtn.setPrefHeight(40);
        saveBtn.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:13px;"
                       + "-fx-font-weight:bold;-fx-background-radius:8;-fx-cursor:hand;");
        saveBtn.setOnAction(e -> {
            if (acc != null) {
                if (!nameField.getText().trim().isEmpty()) acc.fullName = nameField.getText().trim();
                if (!phoneField.getText().trim().isEmpty()) acc.phone   = phoneField.getText().trim();
            }
            Alert ok = new Alert(Alert.AlertType.INFORMATION);
            ok.setTitle("تم"); ok.setHeaderText("✅ تم حفظ التغييرات!"); ok.showAndWait();
        });
        infoBox.getChildren().addAll(
            fldBox("الاسم الكامل", nameField), fldBox("اسم المستخدم", userField),
            fldBox("رقم الهاتف", phoneField), saveBtn
        );

        // ══ 2. إعدادات الإشعارات ══
        VBox notifBox = sectionCard("🔔 إعدادات الإشعارات");
        String uid2 = user;
        Label notifDesc = new Label("فعّل أو عطّل الإشعارات التي تريد تلقيها — خاصة بك فقط");
        notifDesc.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");

        HBox rowPaid       = makeNotifSwitchRow("💰 إشعار عند استلام دفعة من تاجر الجملة",      uid2, SharedData.NOTIF_INVOICE_PAID);
        HBox rowNewShip    = makeNotifSwitchRow("📦 إشعار عند إضافة شحنة جديدة لك",             uid2, SharedData.NOTIF_NEW_SHIPMENT);

        notifBox.getChildren().addAll(notifDesc, new Separator(), rowPaid, rowNewShip);

        // ══ تسجيل الخروج ══
        Button logoutBtn = new Button("← تسجيل الخروج");
        logoutBtn.setPrefWidth(Double.MAX_VALUE); logoutBtn.setPrefHeight(42);
        logoutBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:13px;"
                         + "-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;"
                         + "-fx-border-color:#ff6b6b44;-fx-border-radius:10;-fx-border-width:1;");
        logoutBtn.setOnAction(e -> { Session.clear(); com.market.view.SelectionView.show(); });

        page.getChildren().addAll(titleRow, infoBox, notifBox, logoutBtn);
        return scroll(page);
    }

    private static HBox makeNotifSwitchRow(String label, String uid, String type) {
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
        // في RTL: أول عنصر يظهر يمين — sw أولاً = السويتش على اليمين
        row.getChildren().addAll(sw, lbl);
        return row;
    }

    // ══════════════════════════════════════════════════════════
    //  HELPERS
    // ══════════════════════════════════════════════════════════
    private static <T> TableView<T> styledTable() {
        TableView<T> t = new TableView<>();
        t.setStyle(ThemeManager.tableStyle());
        t.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        t.setMinHeight(100); t.setPrefHeight(Region.USE_COMPUTED_SIZE); t.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(t, Priority.ALWAYS);
        t.setFixedCellSize(44);
        Label placeholder = new Label("لا توجد بيانات");
        placeholder.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;");
        t.setPlaceholder(placeholder);
        t.setRowFactory(tv -> { TableRow<T> row = new TableRow<>(); row.setPrefHeight(44); return row; });
        return t;
    }
    private static <T> TableColumn<T, String> col(String h, java.util.function.Function<T, String> fn) {
        TableColumn<T, String> c = new TableColumn<>(h);
        c.setCellValueFactory(r -> new SimpleStringProperty(fn.apply(r.getValue())));
        c.setStyle("-fx-alignment:CENTER_RIGHT;");
        c.setCellFactory(cc -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean e) {
                super.updateItem(v, e);
                if (e || v == null) { setText(null); return; }
                setText(v); setAlignment(Pos.CENTER_RIGHT);
                setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            }
        });
        return c;
    }
    private static VBox kpiCard(String icon, String label, String value, String color) {
        VBox c = new VBox(6); c.setPadding(new Insets(14, 16, 14, 16)); c.setStyle(ThemeManager.cardStyle()); HBox.setHgrow(c, Priority.ALWAYS);
        HBox top = new HBox(10); top.setAlignment(Pos.CENTER_RIGHT);
        Label il = new Label(icon); il.setStyle("-fx-font-size:16px;-fx-background-color:" + color + "22;-fx-padding:6;-fx-background-radius:6;");
        Label vl = new Label(value); vl.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        top.getChildren().addAll(vl, il);
        Label ll = new Label(label); ll.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        c.getChildren().addAll(top, ll); return c;
    }
    private static VBox sectionCard(String title) {
        VBox c = new VBox(12); c.setPadding(new Insets(16)); c.setStyle(ThemeManager.cardStyle());
        Label t = new Label(title); t.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        c.getChildren().add(t); return c;
    }
    private static VBox card(javafx.scene.Node n) {
        VBox c = new VBox(n); c.setStyle(ThemeManager.cardStyle() + "-fx-padding:4;"); VBox.setVgrow(c, Priority.ALWAYS); return c;
    }
    private static Label lbl(String text, String color, int size) {
        Label l = new Label(text); l.setStyle("-fx-text-fill:" + color + ";-fx-font-size:" + size + "px;"); return l;
    }
    private static HBox costRow(String label, String value) {
        HBox row = new HBox();
        Label l = new Label(label); l.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label v = new Label(value); v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;-fx-font-weight:bold;");
        row.getChildren().addAll(l, sp, v); return row;
    }
    private static TextField fld(String p) { TextField f = new TextField(); f.setPromptText(p); f.setPrefHeight(38); f.setStyle(ThemeManager.fieldStyle()); return f; }
    private static VBox fldBox(String label, javafx.scene.control.Control ctrl) {
        Label l = new Label(label); l.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8;");
        VBox b = new VBox(5, l, ctrl); HBox.setHgrow(b, Priority.ALWAYS); return b;
    }
    private static ToggleButton filterBtn(String text, ToggleGroup tg) {
        ToggleButton tb = new ToggleButton(text); tb.setToggleGroup(tg);
        String base   = "-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-background-radius:8;-fx-padding:6 16;-fx-cursor:hand;";
        String active = "-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:6 16;-fx-cursor:hand;";
        tb.setStyle(base); tb.selectedProperty().addListener((o, v, n) -> tb.setStyle(n ? active : base)); return tb;
    }
    private static ScrollPane scroll(VBox page) {
        ScrollPane s = new ScrollPane(page); s.setFitToWidth(true); s.setFitToHeight(true);
        s.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        s.setStyle("-fx-background-color:" + ThemeManager.BG() + ";-fx-background:" + ThemeManager.BG() + ";"); return s;
    }
    public static ScrollPane dashboardPage()    { return invoicesPage(); }
    public static ScrollPane myInvoicesPage()   { return invoicesPage(); }
    public static ScrollPane newShipmentPage()  { return invoicesPage(); }
    public static ScrollPane calculationsPage() { return settingsPage(); }
    public static ScrollPane globalSearchPage(String kw) { return invoicesPage(); }

    // ══════════════════════════════════════════════════════════
    //  صفحة التقارير الكاملة — مربوطة بقاعدة البيانات
    // ══════════════════════════════════════════════════════════
    public static ScrollPane reportsPage() {
        String driverId   = Session.get().username;
        String driverName = Session.getName();
        com.market.viewmodel.DriverViewModel vm = DriverView.vm;

        // ── حاوية رئيسية قابلة للتحديث ──
        VBox page = new VBox(20);
        page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── شاشة التحميل ──
        VBox loadingBox = new VBox(14);
        loadingBox.setAlignment(Pos.CENTER);
        loadingBox.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        javafx.scene.control.ProgressIndicator spinner = new javafx.scene.control.ProgressIndicator();
        spinner.setMaxSize(44, 44);
        Label loadLbl = new Label("⏳ جارٍ تحديث البيانات من قاعدة البيانات...");
        loadLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;");
        loadingBox.getChildren().addAll(spinner, loadLbl);

        // نبدأ بعرض شاشة التحميل ثم نبني الصفحة بعد الجلب
        StackPane wrapper = new StackPane(loadingBox);
        wrapper.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");

        // جلب البيانات من Supabase ثم بناء الصفحة
        vm.refreshFromDB().thenRun(() ->
            javafx.application.Platform.runLater(() -> {
                wrapper.getChildren().setAll(buildReportsContent(driverId, driverName, vm));
            })
        ).exceptionally(ex -> {
            // في حالة الخطأ نعرض البيانات المحلية
            javafx.application.Platform.runLater(() -> {
                wrapper.getChildren().setAll(buildReportsContent(driverId, driverName, vm));
            });
            return null;
        });

        ScrollPane sp = new ScrollPane(wrapper);
        sp.setFitToWidth(true); sp.setFitToHeight(true);
        sp.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        sp.setStyle("-fx-background-color:" + ThemeManager.BG() + ";-fx-background:" + ThemeManager.BG() + ";");
        return sp;
    }

    private static VBox buildReportsContent(String driverId, String driverName,
                                             com.market.viewmodel.DriverViewModel vm) {
        VBox page = new VBox(20);
        page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── رأس الصفحة ──
        HBox titleRow = new HBox(12);
        titleRow.setAlignment(Pos.CENTER_RIGHT);
        titleRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Label title = new Label("📊 تقاريري وإحصاءاتي");
        title.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        // زر تحديث
        Button refreshBtn = new Button("🔄 تحديث");
        refreshBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() +
                ";-fx-font-size:12px;-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;" +
                "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;-fx-border-width:1;");
        refreshBtn.setOnAction(e ->
            DriverView.content.getChildren().setAll(reportsPage())
        );

        // فلتر الفترة الزمنية
        ToggleGroup periodTg = new ToggleGroup();
        ToggleButton dayBtn   = periodFilterBtn("اليوم",   periodTg);
        ToggleButton weekBtn  = periodFilterBtn("الأسبوع", periodTg);
        ToggleButton monthBtn = periodFilterBtn("الشهر",   periodTg);
        ToggleButton yearBtn  = periodFilterBtn("السنة",   periodTg);
        dayBtn.setSelected(true);

        HBox periodBar = new HBox(4, dayBtn, weekBtn, monthBtn, yearBtn);
        periodBar.setStyle("-fx-background-color:" + ThemeManager.BG2() +
                ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER() +
                ";-fx-border-radius:10;-fx-border-width:1;-fx-padding:4 8;");

        // زر تصدير PDF
        Button pdfBtn = new Button("📄 تصدير PDF");
        pdfBtn.setStyle("-fx-background-color:#4d9fff22;-fx-text-fill:#4d9fff;-fx-font-size:12px;" +
                "-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;" +
                "-fx-border-color:#4d9fff55;-fx-border-radius:8;-fx-border-width:1;");
        pdfBtn.setOnAction(e -> {
            try {
                com.market.util.ReportExporter.Period p = switch (
                    ((ToggleButton) periodTg.getSelectedToggle()).getText()) {
                    case "اليوم"   -> com.market.util.ReportExporter.Period.DAY;
                    case "الأسبوع" -> com.market.util.ReportExporter.Period.WEEK;
                    case "السنة"   -> com.market.util.ReportExporter.Period.YEAR;
                    default        -> com.market.util.ReportExporter.Period.MONTH;
                };
                com.market.util.ReportExporter.exportDriverReport(driverId, driverName, p);
            } catch (Exception ex) {
                Alert err = new Alert(Alert.AlertType.ERROR);
                err.setHeaderText("❌ فشل التصدير: " + ex.getMessage()); err.showAndWait();
            }
        });

        Region hsp = new Region(); HBox.setHgrow(hsp, Priority.ALWAYS);
        titleRow.getChildren().addAll(title, hsp, periodBar, refreshBtn, pdfBtn);

        // ── KPIs الرئيسية ──
        List<Invoice> myInvoices = SharedData.invoices.stream()
            .filter(i -> i.type.equals("شراء") &&
                        (driverId.equals(i.driverId) || i.toName.equals(driverName)))
            .collect(Collectors.toList());

        long totalCount  = myInvoices.size();
        long paidCount   = myInvoices.stream().filter(i -> i.status.equals("مدفوعة")).count();
        long pendCount   = myInvoices.stream().filter(i -> i.status.equals("معلقة")).count();
        double totalEarned = myInvoices.stream()
            .filter(i -> i.status.equals("مدفوعة")).mapToDouble(i -> i.amount).sum();
        double pendingNet  = vm.getPendingEstimated();
        long shipCount   = SharedData.shipments.stream()
            .filter(s -> s.driverName.equals(driverName)).count();

        HBox kpis = new HBox(12); kpis.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        kpis.getChildren().addAll(
            kpiCard("🧾", "إجمالي الفواتير", String.valueOf(totalCount),              ACCENT),
            kpiCard("✅", "مدفوعة",           String.valueOf(paidCount),               "#00e5a0"),
            kpiCard("⏳", "معلقة",            String.valueOf(pendCount),               "#fb923c"),
            kpiCard("💰", "مجموع أرباحي",    String.format("%.2f دج", totalEarned),  "#4d9fff"),
            kpiCard("💵", "صافي معلق",       String.format("%.2f دج", pendingNet),   "#a78bfa"),
            kpiCard("🚛", "شحناتي",          String.valueOf(shipCount),               "#f59e0b")
        );

        // ── حاوية قابلة للتحديث بالفلتر ──
        VBox dynamicContent = new VBox(20);

        Runnable buildDynamic = () -> {
            dynamicContent.getChildren().clear();

            ToggleButton sel = (ToggleButton) periodTg.getSelectedToggle();
            String period = sel != null ? sel.getText() : "الشهر";

            java.time.LocalDate now = java.time.LocalDate.now();
            java.time.LocalDate fromDate = switch (period) {
                case "اليوم"   -> now;
                case "الأسبوع" -> now.minusDays(6);
                case "السنة"   -> now.withDayOfYear(1);
                default        -> now.withDayOfMonth(1);
            };
            java.time.LocalDate toDate = now;

            // ── ملخص الفترة المحددة ──
            double periodEarnings = vm.getEarningsInPeriod(fromDate, toDate);
            long   periodPaid = myInvoices.stream()
                .filter(i -> i.status.equals("مدفوعة"))
                .filter(i -> {
                    try {
                        java.time.LocalDate d = java.time.LocalDate.parse(i.date);
                        return !d.isBefore(fromDate) && !d.isAfter(toDate);
                    } catch (Exception e) { return false; }
                }).count();

            VBox periodCard = sectionCard("📅 ملخص الفترة: " + period);
            HBox periodKpis = new HBox(12); periodKpis.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            periodKpis.getChildren().addAll(
                kpiCard("💰", "الأرباح في الفترة",  String.format("%.2f دج", periodEarnings), "#00e5a0"),
                kpiCard("✅", "فواتير مدفوعة",       String.valueOf(periodPaid),               "#4d9fff")
            );
            periodCard.getChildren().add(periodKpis);
            dynamicContent.getChildren().add(periodCard);

            // ── تقرير تجار الجملة ──
            VBox wCard = sectionCard("🏪 تعاملاتي مع تجار الجملة");
            Map<String, double[]> wStats = vm.getEarningsByWholesaler();
            if (wStats.isEmpty()) {
                wCard.getChildren().add(lbl("لا توجد بيانات بعد", ThemeManager.TEXT2(), 13));
            } else {
                wStats.forEach((wName, data) -> {
                    HBox row = new HBox(10);
                    row.setAlignment(Pos.CENTER_RIGHT);
                    row.setPadding(new Insets(12, 8, 12, 8));
                    row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");

                    StackPane icon = new StackPane();
                    Circle c = new Circle(18); c.setFill(Color.web("#fb923c22")); c.setStroke(Color.web("#fb923c55")); c.setStrokeWidth(1);
                    Label ic = new Label("🏪"); ic.setStyle("-fx-font-size:13px;");
                    icon.getChildren().addAll(c, ic);

                    VBox info = new VBox(2);
                    Label nm = new Label(wName); nm.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
                    Label sub = new Label((int)data[1] + " شحنة"); sub.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
                    info.getChildren().addAll(nm, sub);

                    Region rsp = new Region(); HBox.setHgrow(rsp, Priority.ALWAYS);

                    VBox amounts = new VBox(2);
                    amounts.setAlignment(Pos.CENTER_LEFT);
                    Label earned = new Label(String.format("💰 محصّل: %.2f دج", data[0]));
                    earned.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:#00e5a0;");
                    amounts.getChildren().add(earned);

                    row.getChildren().addAll(icon, info, rsp, amounts);
                    wCard.getChildren().add(row);
                });
            }
            dynamicContent.getChildren().add(wCard);

            // ── آخر الفواتير (5) ──
            VBox recentCard = sectionCard("🧾 آخر الفواتير المدفوعة");
            List<Invoice> recentPaid = myInvoices.stream()
                .filter(i -> i.status.equals("مدفوعة"))
                .sorted((a, b) -> b.id.compareTo(a.id))
                .limit(5).collect(Collectors.toList());
            if (recentPaid.isEmpty()) {
                recentCard.getChildren().add(lbl("لا توجد فواتير مدفوعة بعد", ThemeManager.TEXT2(), 13));
            } else {
                for (Invoice inv : recentPaid) {
                    HBox row = new HBox(10); row.setAlignment(Pos.CENTER_RIGHT);
                    row.setPadding(new Insets(12, 8, 12, 8));
                    row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
                    Label id   = new Label(inv.id); id.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
                    Label from = new Label("من: " + inv.fromName); from.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:12px;");
                    Region rsp = new Region(); HBox.setHgrow(rsp, Priority.ALWAYS);
                    Label date = new Label(inv.date); date.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
                    Label amt  = new Label(String.format("%.2f دج", SharedData.shipments.stream()
                        .filter(sh -> sh.id.equals(inv.relatedOrderId)).findFirst()
                        .map(SharedData::calcDriverDue).orElse(inv.amount)));
                    amt.setStyle("-fx-text-fill:#00e5a0;-fx-font-size:13px;-fx-font-weight:bold;");
                    row.getChildren().addAll(from, id, rsp, date, amt);
                    recentCard.getChildren().add(row);
                }
            }
            dynamicContent.getChildren().add(recentCard);
        };

        buildDynamic.run();
        periodTg.selectedToggleProperty().addListener((o, v, n) -> buildDynamic.run());

        page.getChildren().addAll(titleRow, kpis, dynamicContent);
        return page;
    }

    private static ToggleButton periodFilterBtn(String text, ToggleGroup tg) {
        ToggleButton tb = new ToggleButton(text); tb.setToggleGroup(tg);
        String base   = "-fx-background-color:transparent;-fx-text-fill:" + ThemeManager.TEXT2() +
                        ";-fx-background-radius:8;-fx-padding:5 12;-fx-cursor:hand;";
        String active = "-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;" +
                        "-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:5 12;-fx-cursor:hand;";
        tb.setStyle(base);
        tb.selectedProperty().addListener((o, v, n) -> tb.setStyle(n ? active : base));
        return tb;
    }

    public static ScrollPane statsPage() { return reportsPage(); }
}