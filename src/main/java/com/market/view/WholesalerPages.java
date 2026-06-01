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

/** Part 1: لوحة التحكم، المنتجات، المخزون، الشحنات */
public class WholesalerPages {

    private static final String ACCENT = "#4d9fff";
    public static ScrollPane dashboardPage(WholesalerViewModel vm) {
        VBox page = new VBox(20);
        page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Label wl = new Label("مرحباً " + vm.getName() + " 👋");
        wl.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        // بطاقات KPI
        HBox kpis = new HBox(14);
        kpis.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        VBox balanceCard = kpiCardClickable("🏦", "المبلغ الواجب دفعه للناقلين",
            String.format("%.2f دج", vm.getPendingDriversTotal()), "#a78bfa",
            () -> WholesalerView.content.getChildren().setAll(pendingDriversPage(vm)));

        kpis.getChildren().addAll(
            kpiCard("💰", "إجمالي المبيعات",    String.format("%.2f دج", vm.getTotalSales()),    "#00e5a0"),
            kpiCard("📈", "أرباحي (بعد القبول)", String.format("%.2f دج", vm.getMyProfit()),      "#4d9fff"),
            balanceCard,
            kpiCard("📦", "المنتجات",            String.valueOf(vm.getProductCount()),            "#fb923c"),
            kpiCard("⏳", "فواتير معلقة",        String.valueOf(vm.getPendingInvoices().size()),  "#ff6b6b"),
            kpiCard("🔔", "طلبات تنتظر",         String.valueOf(vm.getPendingOrdersCount()),      "#fb923c")
        );

        // ── آخر 7 شحنات (قابلة للضغط للانتقال لصفحة الشحنات) ─────
        VBox shipBox = sectionCard("🚛 آخر الشحنات");
        Label shipHint = new Label("▶ اضغط على أي سطر للانتقال إلى صفحة الشحنات الكاملة");
        shipHint.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-style:italic;");

        List<ShipmentData> recentShips = vm.getRecentShipments(7);
        VBox shipList = new VBox(0);
        shipList.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:10;");

        // رأس الجدول
        HBox shipHeader = new HBox(0);
        shipHeader.setPadding(new Insets(12, 12, 12, 12));
        shipHeader.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:10 10 0 0;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        String hStyle = "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8;";
        // عرض موحد لكل عمود — نفس العرض في الرأس والصفوف
        double SW1=130, SW2=110, SW4=90, SW5=100, SW6=100;
        Label sh1 = new Label("رقم الشحنة"); sh1.setStyle(hStyle); sh1.setPrefWidth(SW1); sh1.setMinWidth(SW1); sh1.setMaxWidth(SW1);
        Label sh2 = new Label("الناقل");      sh2.setStyle(hStyle); sh2.setPrefWidth(SW2); sh2.setMinWidth(SW2); sh2.setMaxWidth(SW2);
        Label sh3 = new Label("المنتجات");    sh3.setStyle(hStyle); HBox.setHgrow(sh3, Priority.ALWAYS); sh3.setMaxWidth(Double.MAX_VALUE);
        Label sh4 = new Label("الإجمالي");    sh4.setStyle(hStyle); sh4.setPrefWidth(SW4); sh4.setMinWidth(SW4); sh4.setMaxWidth(SW4);
        Label sh5 = new Label("الحالة");      sh5.setStyle(hStyle); sh5.setPrefWidth(SW5); sh5.setMinWidth(SW5); sh5.setMaxWidth(SW5);
        Label sh6 = new Label("التاريخ");     sh6.setStyle(hStyle); sh6.setPrefWidth(SW6); sh6.setMinWidth(SW6); sh6.setMaxWidth(SW6);
        shipHeader.getChildren().addAll(sh1, sh2, sh3, sh4, sh5, sh6);
        shipList.getChildren().add(shipHeader);

        for (int i = 0; i < recentShips.size(); i++) {
            ShipmentData s = recentShips.get(i);
            HBox row = new HBox(0);
            row.setPadding(new Insets(12, 12, 12, 12));
            row.setCursor(javafx.scene.Cursor.HAND);
            final String rowBg = i % 2 == 0 ? ThemeManager.BG2() : ThemeManager.BG3();
            row.setStyle("-fx-background-color:" + rowBg + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
            row.setOnMouseEntered(e -> row.setStyle("-fx-background-color:#4d9fff18;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;"));
            row.setOnMouseExited(e  -> row.setStyle("-fx-background-color:" + rowBg + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;"));
            row.setOnMouseClicked(e -> WholesalerView.content.getChildren().setAll(shipmentsPage(vm)));

            String cellStyle = "-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-padding:12 8;";
            Label c1 = new Label(s.id);          c1.setStyle(cellStyle + "-fx-text-fill:#4d9fff;-fx-font-weight:bold;"); c1.setPrefWidth(SW1); c1.setMinWidth(SW1); c1.setMaxWidth(SW1);
            Label c2 = new Label(s.driverName);  c2.setStyle(cellStyle); c2.setPrefWidth(SW2); c2.setMinWidth(SW2); c2.setMaxWidth(SW2);
            Label c3 = new Label(s.itemsSummary()); c3.setStyle(cellStyle); HBox.setHgrow(c3, Priority.ALWAYS); c3.setMaxWidth(Double.MAX_VALUE);
            Label c4 = new Label(String.format("%.0f دج", s.totalAmount)); c4.setStyle(cellStyle + "-fx-font-weight:bold;"); c4.setPrefWidth(SW4); c4.setMinWidth(SW4); c4.setMaxWidth(SW4);
            String stColor = s.status.contains("مدفو") ? "#00e5a0" : s.status.contains("ملغ") ? "#ff6b6b" : "#fb923c";
            Label c5 = new Label(s.status); c5.setStyle("-fx-font-size:12px;-fx-text-fill:" + stColor + ";-fx-font-weight:bold;-fx-background-color:" + stColor + "22;-fx-padding:2 8;-fx-background-radius:6;"); c5.setPrefWidth(SW5); c5.setMinWidth(SW5); c5.setMaxWidth(SW5);
            Label c6 = new Label(s.date);   c6.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";"); c6.setPrefWidth(SW6); c6.setMinWidth(SW6); c6.setMaxWidth(SW6);
            row.getChildren().addAll(c1, c2, c3, c4, c5, c6);
            shipList.getChildren().add(row);
        }
        if (recentShips.isEmpty()) {
            Label empty = new Label("لا توجد شحنات بعد");
            empty.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;-fx-padding:20;");
            shipList.getChildren().add(empty);
        }
        // صف رابط "عرض كل الشحنات"
        HBox shipMore = new HBox();
        shipMore.setAlignment(Pos.CENTER);
        shipMore.setPadding(new Insets(8));
        shipMore.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:0 0 10 10;-fx-cursor:hand;");
        Label shipMoreLbl = new Label("← عرض كل الشحنات");
        shipMoreLbl.setStyle("-fx-font-size:12px;-fx-text-fill:#4d9fff;-fx-font-weight:bold;");
        shipMore.getChildren().add(shipMoreLbl);
        shipMore.setOnMouseClicked(e -> WholesalerView.content.getChildren().setAll(shipmentsPage(vm)));
        shipMore.setOnMouseEntered(e -> shipMore.setStyle("-fx-background-color:#4d9fff22;-fx-background-radius:0 0 10 10;-fx-cursor:hand;"));
        shipMore.setOnMouseExited(e  -> shipMore.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:0 0 10 10;-fx-cursor:hand;"));

        shipBox.getChildren().addAll(shipHint, shipList, shipMore);

        // ── آخر 7 طلبات (قابلة للضغط للانتقال لصفحة الطلبات) ─────
        VBox ordersBox = sectionCard("📋 جميع الطلبات");
        Label ordHint = new Label("▶ اضغط على أي سطر للانتقال إلى صفحة الطلبات الكاملة");
        ordHint.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-style:italic;");

        List<Order> recentOrders = vm.getRecentOrders(7);
        VBox ordList = new VBox(0);
        ordList.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:10;");

        // رأس جدول الطلبات
        HBox ordHeader = new HBox(0);
        ordHeader.setPadding(new Insets(12, 12, 12, 12));
        ordHeader.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:10 10 0 0;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        double OW1=130, OW2=120, OW4=90, OW5=100, OW6=100;
        Label oh1 = new Label("رقم الطلب");    oh1.setStyle(hStyle); oh1.setPrefWidth(OW1); oh1.setMinWidth(OW1); oh1.setMaxWidth(OW1);
        Label oh2 = new Label("تاجر التجزئة"); oh2.setStyle(hStyle); oh2.setPrefWidth(OW2); oh2.setMinWidth(OW2); oh2.setMaxWidth(OW2);
        Label oh3 = new Label("المنتجات");     oh3.setStyle(hStyle); HBox.setHgrow(oh3, Priority.ALWAYS); oh3.setMaxWidth(Double.MAX_VALUE);
        Label oh4 = new Label("المبلغ");        oh4.setStyle(hStyle); oh4.setPrefWidth(OW4); oh4.setMinWidth(OW4); oh4.setMaxWidth(OW4);
        Label oh5 = new Label("الحالة");        oh5.setStyle(hStyle); oh5.setPrefWidth(OW5); oh5.setMinWidth(OW5); oh5.setMaxWidth(OW5);
        Label oh6 = new Label("التاريخ");       oh6.setStyle(hStyle); oh6.setPrefWidth(OW6); oh6.setMinWidth(OW6); oh6.setMaxWidth(OW6);
        ordHeader.getChildren().addAll(oh1, oh2, oh3, oh4, oh5, oh6);
        ordList.getChildren().add(ordHeader);

        for (int i = 0; i < recentOrders.size(); i++) {
            Order o = recentOrders.get(i);
            HBox row = new HBox(0);
            row.setPadding(new Insets(12, 12, 12, 12));
            row.setCursor(javafx.scene.Cursor.HAND);
            final String rowBg2 = i % 2 == 0 ? ThemeManager.BG2() : ThemeManager.BG3();
            row.setStyle("-fx-background-color:" + rowBg2 + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
            row.setOnMouseEntered(e -> row.setStyle("-fx-background-color:#4d9fff18;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;"));
            row.setOnMouseExited(e  -> row.setStyle("-fx-background-color:" + rowBg2 + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;"));
            row.setOnMouseClicked(e -> WholesalerView.content.getChildren().setAll(WholesalerInvoicePages.ordersPage(vm)));

            String oStyle = "-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT1() + ";";
            Label oc1 = new Label(o.id);           oc1.setStyle(oStyle + "-fx-text-fill:#4d9fff;-fx-font-weight:bold;"); oc1.setPrefWidth(OW1); oc1.setMinWidth(OW1); oc1.setMaxWidth(OW1);
            Label oc2 = new Label(o.retailerName); oc2.setStyle(oStyle); oc2.setPrefWidth(OW2); oc2.setMinWidth(OW2); oc2.setMaxWidth(OW2);
            String items = o.items.stream().map(it -> it.productName).distinct().limit(2)
                .reduce((a2, b2) -> a2 + "، " + b2).orElse("-");
            Label oc3 = new Label(items); oc3.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";"); HBox.setHgrow(oc3, Priority.ALWAYS); oc3.setMaxWidth(Double.MAX_VALUE);
            Label oc4 = new Label(String.format("%.0f دج", o.totalAmount)); oc4.setStyle(oStyle + "-fx-font-weight:bold;"); oc4.setPrefWidth(OW4); oc4.setMinWidth(OW4); oc4.setMaxWidth(OW4);
            String osColor = o.status.contains("مكتمل") ? "#00e5a0" : o.status.contains("ملغ") ? "#ff6b6b" : "#fb923c";
            Label oc5 = new Label(o.status); oc5.setStyle("-fx-font-size:12px;-fx-text-fill:" + osColor + ";-fx-font-weight:bold;-fx-background-color:" + osColor + "22;-fx-padding:2 8;-fx-background-radius:6;"); oc5.setPrefWidth(OW5); oc5.setMinWidth(OW5); oc5.setMaxWidth(OW5);
            Label oc6 = new Label(o.date);   oc6.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";"); oc6.setPrefWidth(OW6); oc6.setMinWidth(OW6); oc6.setMaxWidth(OW6);
            row.getChildren().addAll(oc1, oc2, oc3, oc4, oc5, oc6);
            ordList.getChildren().add(row);
        }
        if (recentOrders.isEmpty()) {
            Label empty = new Label("لا توجد طلبات بعد");
            empty.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;-fx-padding:20;");
            ordList.getChildren().add(empty);
        }
        // رابط "عرض كل الطلبات"
        HBox ordMore = new HBox();
        ordMore.setAlignment(Pos.CENTER);
        ordMore.setPadding(new Insets(8));
        ordMore.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:0 0 10 10;-fx-cursor:hand;");
        Label ordMoreLbl = new Label("← عرض كل الطلبات");
        ordMoreLbl.setStyle("-fx-font-size:12px;-fx-text-fill:#4d9fff;-fx-font-weight:bold;");
        ordMore.getChildren().add(ordMoreLbl);
        ordMore.setOnMouseClicked(e -> WholesalerView.content.getChildren().setAll(WholesalerInvoicePages.ordersPage(vm)));
        ordMore.setOnMouseEntered(e -> ordMore.setStyle("-fx-background-color:#4d9fff22;-fx-background-radius:0 0 10 10;-fx-cursor:hand;"));
        ordMore.setOnMouseExited(e  -> ordMore.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:0 0 10 10;-fx-cursor:hand;"));

        ordersBox.getChildren().addAll(ordHint, ordList, ordMore);

        page.getChildren().addAll(wl, kpis, shipBox, ordersBox);
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  المنتجات
    // ══════════════════════════════════════════════════════════
    public static ScrollPane productsPage(WholesalerViewModel vm) {
        VBox page = new VBox(0);
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");

        HBox topBar = buildTopBar("📦 المنتجات");
        TextField searchFld = (TextField) ((HBox) topBar).getChildren().get(2);
        ToggleGroup tg = new ToggleGroup();
        ToggleButton allBtn = fBtn("الكل", tg), vegBtn = fBtn("خضروات", tg), fruBtn = fBtn("فواكه", tg);
        allBtn.setSelected(true);
        HBox filters = new HBox(6, allBtn, vegBtn, fruBtn);
        filters.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        topBar.getChildren().add(filters);

        TableView<Product> tbl = styledTable();
        tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl.getColumns().addAll(
            col("المنتج",        p -> p.name),
            col("الفئة",        p -> p.type),
            col("نوع الصندوق",  p -> p.boxType != null ? p.boxType : "—"),
            col("سعر الكيلو",   p -> String.format("%.2f دج", p.price)),
            col("كغ/صندوق",    p -> String.valueOf(p.kgPerBox)),
            col("السعر الخاص/كغ", p -> String.format("%.2f دج", p.profitMargin)),
            col("المخزون",      p -> p.quantity + " صندوق"),
            col("محجوز",       p -> p.reservedQuantity + " صندوق"),
            col("متاح",        p -> p.availableQuantity() + " صندوق"),
            col("الحالة",      p -> p.statusLabel())
        );

        Runnable refresh = () -> {
            tbl.getItems().clear();
            String sel = ((ToggleButton) tg.getSelectedToggle()).getText();
            String kw  = searchFld.getText().trim().toLowerCase();
            vm.getMyProducts(sel, kw).forEach(tbl.getItems()::add);
        };
        refresh.run();
        searchFld.textProperty().addListener((o, v, n) -> refresh.run());
        tg.selectedToggleProperty().addListener((o, v, n) -> refresh.run());

        // ── مستمع تحديث الطلبات (تحديث المخزون المتاح فوراً) ──
        Runnable orderListener = () -> javafx.application.Platform.runLater(refresh);
        SharedData.addOrderUpdateListener(orderListener);

        // ✅ FIX: مستمع تحديث المنتجات من Supabase (حاسوب آخر أضاف/عدّل منتجاً)
        Runnable productsListener = () -> javafx.application.Platform.runLater(refresh);
        com.market.sync.SyncService.getInstance().addProductsChangeListener(productsListener);

        tbl.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                SharedData.removeOrderUpdateListener(orderListener);
                com.market.sync.SyncService.getInstance().removeProductsChangeListener(productsListener);
            }
        });

        page.getChildren().addAll(topBar, card(tbl));
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  المخزون
    // ══════════════════════════════════════════════════════════
    public static ScrollPane inventoryPage(WholesalerViewModel vm) {
        VBox page = new VBox(0);
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");

        HBox topBar = buildTopBar("🗂 المخزون");
        TextField sf = (TextField) topBar.getChildren().get(2);
        ToggleGroup tg = new ToggleGroup();
        ToggleButton allBtn = fBtn("الكل", tg), vegBtn = fBtn("خضروات", tg), fruBtn = fBtn("فواكه", tg);
        allBtn.setSelected(true);
        topBar.getChildren().add(new HBox(6, allBtn, vegBtn, fruBtn));

        HBox stats = new HBox(14);
        stats.setPadding(new Insets(14, 20, 14, 20));
        stats.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        stats.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        stats.getChildren().addAll(
            kpiCard("✅", "متوفر",  String.valueOf(vm.getInventoryGoodCount()), "#00e5a0"),
            kpiCard("⚠",  "منخفض", String.valueOf(vm.getInventoryLowCount()),  "#fb923c"),
            kpiCard("❌", "نفد",   String.valueOf(vm.getInventoryOutCount()),   "#ff6b6b")
        );

        TableView<Product> tbl = styledTable();
        tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl.getColumns().addAll(
            col("المنتج",   p -> p.name),
            col("الفئة",   p -> p.type),
            col("المخزون", p -> p.quantity + " صندوق"),
            col("محجوز",  p -> p.reservedQuantity + " صندوق"),
            col("متاح",   p -> p.availableQuantity() + " صندوق"),
            col("كغ إجمالي", p -> (p.availableQuantity() * p.kgPerBox) + " كغ"),
            col("الحالة", p -> p.statusLabel()),
            col("السعر/كغ",  p -> String.format("%.2f دج", p.price))
        );

        Runnable refresh = () -> {
            tbl.getItems().clear();
            String sel = ((ToggleButton) tg.getSelectedToggle()).getText();
            String kw  = sf.getText().trim().toLowerCase();
            vm.getMyInventory(sel, kw).forEach(tbl.getItems()::add);
        };
        refresh.run();
        sf.textProperty().addListener((o, v, n) -> refresh.run());
        tg.selectedToggleProperty().addListener((o, v, n) -> refresh.run());

        // ── مستمع تحديث الطلبات (تحديث المخزون المتاح فوراً) ──
        Runnable statsRefresh = () -> {
            stats.getChildren().setAll(
                kpiCard("✅", "متوفر",  String.valueOf(vm.getInventoryGoodCount()), "#00e5a0"),
                kpiCard("⚠",  "منخفض", String.valueOf(vm.getInventoryLowCount()),  "#fb923c"),
                kpiCard("❌", "نفد",   String.valueOf(vm.getInventoryOutCount()),   "#ff6b6b")
            );
            refresh.run();
        };
        Runnable orderListenerInv = () -> javafx.application.Platform.runLater(statsRefresh);
        SharedData.addOrderUpdateListener(orderListenerInv);

        // ✅ FIX: مستمع تحديث المنتجات من Supabase (مزامنة من حاسوب آخر)
        Runnable productsListenerInv = () -> javafx.application.Platform.runLater(statsRefresh);
        com.market.sync.SyncService.getInstance().addProductsChangeListener(productsListenerInv);

        // ✅ إصلاح Realtime: تحديث الإحصائيات عند وصول بيانات عامة من Supabase
        Runnable dataListenerInv = () -> javafx.application.Platform.runLater(statsRefresh);
        SharedData.addDataUpdateListener(dataListenerInv);

        tbl.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                SharedData.removeOrderUpdateListener(orderListenerInv);
                com.market.sync.SyncService.getInstance().removeProductsChangeListener(productsListenerInv);
                SharedData.removeDataUpdateListener(dataListenerInv);
            }
        });

        page.getChildren().addAll(topBar, stats, card(tbl));
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  الشحنات
    // ══════════════════════════════════════════════════════════
    public static ScrollPane shipmentsPage(WholesalerViewModel vm) {
        VBox page = new VBox(16);
        page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_RIGHT);
        Label title = new Label("🚛 الشحنات");
        title.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Button newBtn = new Button("+ شحنة جديدة");
        newBtn.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:13px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:9 18;-fx-cursor:hand;");
        newBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(newShipmentPage(vm)));
        header.getChildren().addAll(title, sp, newBtn);

        // فواتير ناقلين معلقة مع زر الدفع
        List<Invoice> pendingInv = vm.getPendingInvoices();
        if (!pendingInv.isEmpty()) {
            VBox pendBox = sectionCard("💳 فواتير ناقلين بانتظار الدفع (" + pendingInv.size() + ")");

            for (Invoice inv : pendingInv) {
                ShipmentData ship = SharedData.shipments.stream()
                    .filter(s -> s.id.equals(inv.relatedOrderId)).findFirst().orElse(null);

                double totalShipQty = ship != null ? ship.items.stream().mapToDouble(si -> si.quantity).sum() : 0;
                double soldQty      = vm.calcSoldQty(ship);
                boolean allSold     = totalShipQty > 0 && soldQty >= totalShipQty;
                double required     = vm.calcDriverDue(ship);
                boolean canPay      = vm.canPayDriver(ship, inv);

                HBox row = new HBox(12);
                row.setAlignment(Pos.CENTER_RIGHT);
                row.setPadding(new Insets(12, 8, 12, 8));
                row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");

                VBox info = new VBox(4);
                Label info1 = new Label((ship != null ? "🚚 " + ship.driverName + "  |  " : "") + "الفاتورة: " + inv.id);
                info1.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;-fx-font-weight:bold;");
                double remainBoxes = totalShipQty - soldQty;
                Label info2 = new Label("تم بيع: " + String.format("%.0f", soldQty) + " صندوق"
                    + "   |   بقي: " + String.format("%.0f", Math.max(0, remainBoxes)) + " صندوق"
                    + "   |   الواجب دفعه للناقل: " + String.format("%.2f دج", Math.max(0, required)));
                info2.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");

                String statusText, statusColor;
                if (totalShipQty == 0) { statusText = "⚠ لا توجد منتجات"; statusColor = "#ff6b6b"; }
                else if (!allSold) { statusText = String.format("⏳ تم بيع %.0f صندوق — بقي %.0f صندوق", soldQty, totalShipQty - soldQty); statusColor = "#fb923c"; }
                else { statusText = "✅ تم بيع الشحنة كاملاً — يمكن الدفع"; statusColor = "#00e5a0"; }
                Label info3 = new Label(statusText);
                info3.setStyle("-fx-text-fill:" + statusColor + ";-fx-font-size:12px;-fx-font-weight:bold;");
                info.getChildren().addAll(info1, info2, info3);

                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Button payBtn = new Button(canPay ? "دفع للناقل ✓" : "غير متاح ✕");
                payBtn.setStyle(canPay
                    ? "-fx-background-color:#00e5a0;-fx-text-fill:#0f1117;-fx-font-weight:bold;-fx-background-radius:6;-fx-padding:5 14;-fx-cursor:hand;"
                    : "-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-background-radius:6;-fx-padding:5 14;-fx-cursor:default;");

                final ShipmentData finalShip = ship;
                if (canPay) {
                    payBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(driverInvoicePage(inv, finalShip, vm)));
                } else {
                    payBtn.setOnAction(e -> {
                        Alert err = new Alert(Alert.AlertType.ERROR);
                        err.setTitle("لا يمكن الدفع"); err.setHeaderText("❌ شرط الدفع غير متحقق");
                        err.setContentText(totalShipQty == 0
                            ? "لا توجد منتجات في هذه الشحنة."
                            : "تم بيع " + String.format("%.0f", soldQty) + " صندوق من أصل " + String.format("%.0f", totalShipQty)
                              + "\n\n⚠ لا يمكنك الدفع حتى يتم بيع كامل الشحنة (100%)");
                        err.showAndWait();
                    });
                }
                row.getChildren().addAll(info, sp2, payBtn);
                pendBox.getChildren().add(row);
            }
            page.getChildren().addAll(header, pendBox);
        } else {
            page.getChildren().add(header);
        }

        // الشحنات السابقة
        VBox shipBox = sectionCard("📋 الشحنات السابقة");
        ToggleGroup stg = new ToggleGroup();
        ToggleButton sAll = fBtn("الكل", stg), sPaid = fBtn("مدفوعة", stg), sPend = fBtn("معلقة", stg);
        sAll.setSelected(true);
        HBox sFilters = new HBox(8, sAll, sPaid, sPend);
        sFilters.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        TableView<ShipmentData> tbl = styledTable();
        tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl.setMaxHeight(Double.MAX_VALUE); VBox.setVgrow(tbl, Priority.ALWAYS);
        tbl.getColumns().addAll(
            col("رقم الشحنة", s -> s.id),
            col("الناقل",    s -> s.driverName),
            col("المنتجات",  s -> s.itemsSummary()),
            col("أجور",     s -> String.format("%.0f دج", s.unloadingCost)),
            col("ضريبة",    s -> String.format("%.0f دج", s.marketTax)),
            col("صافي الناقل", s -> {
                double net = "مدفوعة".equals(s.status)
                    ? SharedData.calcDriverDue(s)
                    : SharedData.calcPendingDriverDue(s);
                return String.format("%.2f دج", Math.max(0, net));
            }),
            col("الحالة",   s -> s.status),
            col("التاريخ",  s -> s.date)
        );

        // عمود الإجراءات — أيقونات فقط
        TableColumn<ShipmentData, Void> actionsCol = new TableColumn<>("الإجراءات");
        actionsCol.setMinWidth(90);
        actionsCol.setMaxWidth(100);
        actionsCol.setCellFactory(tc -> new TableCell<>() {
            private final Button editBtn = new Button();
            private final Button delBtn  = new Button();
            private final HBox box = new HBox(8, editBtn, delBtn);
            {
                box.setAlignment(Pos.CENTER);

                // أيقونة تعديل — قلم SVG
                javafx.scene.layout.StackPane editIcon = new javafx.scene.layout.StackPane();
                javafx.scene.shape.SVGPath editSvg = new javafx.scene.shape.SVGPath();
                editSvg.setContent("M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04a1 1 0 0 0 0-1.41l-2.34-2.34a1 1 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z");
                editSvg.setFill(javafx.scene.paint.Color.web("#4d9fff"));
                editSvg.setScaleX(0.9); editSvg.setScaleY(0.9);
                editIcon.getChildren().add(editSvg);
                editBtn.setGraphic(editIcon);
                editBtn.setStyle("-fx-background-color:#4d9fff22;-fx-background-radius:8;-fx-padding:7;-fx-cursor:hand;-fx-border-color:transparent;");
                editBtn.setTooltip(new Tooltip("تعديل الشحنة"));

                // أيقونة حذف — سلة SVG
                javafx.scene.layout.StackPane delIcon = new javafx.scene.layout.StackPane();
                javafx.scene.shape.SVGPath delSvg = new javafx.scene.shape.SVGPath();
                delSvg.setContent("M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z");
                delSvg.setFill(javafx.scene.paint.Color.web("#ff6b6b"));
                delSvg.setScaleX(0.9); delSvg.setScaleY(0.9);
                delIcon.getChildren().add(delSvg);
                delBtn.setGraphic(delIcon);
                delBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-background-radius:8;-fx-padding:7;-fx-cursor:hand;-fx-border-color:transparent;");
                delBtn.setTooltip(new Tooltip("حذف الشحنة"));

                editBtn.setOnAction(e -> {
                    ShipmentData s = getTableView().getItems().get(getIndex());
                    if ("مدفوعة".equals(s.status)) {
                        Alert warn = new Alert(Alert.AlertType.WARNING);
                        warn.setTitle("تعذّر التعديل");
                        warn.setHeaderText("⚠ الشحنة مدفوعة");
                        warn.setContentText("لا يمكن تعديل شحنة تم دفعها للناقل.");
                        warn.showAndWait();
                        return;
                    }
                    WholesalerView.content.getChildren().setAll(editShipmentPage(s, vm));
                });

                delBtn.setOnAction(e -> {
                    ShipmentData s = getTableView().getItems().get(getIndex());
                    if ("مدفوعة".equals(s.status)) {
                        Alert warn = new Alert(Alert.AlertType.WARNING);
                        warn.setTitle("تعذّر الحذف");
                        warn.setHeaderText("⚠ الشحنة مدفوعة");
                        warn.setContentText("لا يمكن حذف شحنة تم دفعها للناقل.");
                        warn.showAndWait();
                        return;
                    }
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                    confirm.setTitle("تأكيد الحذف");
                    confirm.setHeaderText("🗑 حذف الشحنة " + s.id);
                    confirm.setContentText("هل أنت متأكد من حذف هذه الشحنة؟\nسيتم إشعار الناقل بالحذف.");
                    confirm.showAndWait().ifPresent(btn -> {
                        if (btn == ButtonType.OK) {
                            boolean deleted = vm.deleteShipment(s.id);
                            if (deleted) {
                                Alert ok = new Alert(Alert.AlertType.INFORMATION);
                                ok.setTitle("تم"); ok.setHeaderText("✅ تم حذف الشحنة بنجاح.");
                                ok.showAndWait();
                                WholesalerView.content.getChildren().setAll(shipmentsPage(vm));
                            } else {
                                new Alert(Alert.AlertType.ERROR, "فشل الحذف!").showAndWait();
                            }
                        }
                    });
                });
            }
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                setGraphic(empty ? null : box);
            }
        });
        tbl.getColumns().add(actionsCol);
        tbl.setRowFactory(tv -> {
            TableRow<ShipmentData> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    ShipmentData clicked = row.getItem();
                    if (clicked == null || clicked.id == null || clicked.id.isEmpty()) return;
                    // إعادة جلب الشحنة من SharedData لضمان أحدث نسخة (مع بنودها)
                    ShipmentData fresh = SharedData.shipments.stream()
                        .filter(s -> s.id.equals(clicked.id))
                        .findFirst().orElse(clicked);
                    WholesalerView.content.getChildren().setAll(shipmentDetailPage(fresh));
                }
            });
            return row;
        });

        Runnable sRefresh = () -> {
            tbl.getItems().clear();
            String sel = ((ToggleButton) stg.getSelectedToggle()).getText();
            vm.getMyShipments(sel).forEach(tbl.getItems()::add);
        };
        sRefresh.run();
        stg.selectedToggleProperty().addListener((o, v, n) -> sRefresh.run());

        // ── مستمع تحديث الشحنات — يُحدِّث الجدول فوراً عند تعديل أي شحنة ──
        Runnable shipListener = () ->
            javafx.application.Platform.runLater(sRefresh);
        SharedData.addShipmentUpdateListener(shipListener);
        tbl.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeShipmentUpdateListener(shipListener);
        });

        // ── مستمع تحديث الطلبات — يُؤثر على صافي الناقل ──
        Runnable orderListener = () ->
            javafx.application.Platform.runLater(sRefresh);
        SharedData.addOrderUpdateListener(orderListener);
        tbl.sceneProperty().addListener((obs2, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeOrderUpdateListener(orderListener);
        });

        // ✅ إصلاح Realtime: تحديث عند وصول بيانات من Supabase (polling كل 15-20 ثانية)
        Runnable dataListener = () -> javafx.application.Platform.runLater(sRefresh);
        SharedData.addDataUpdateListener(dataListener);
        tbl.sceneProperty().addListener((obs3, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeDataUpdateListener(dataListener);
        });

        Label hintLbl = new Label("💡 انقر مرتين على الشحنة لعرض تفاصيلها الكاملة");
        hintLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;-fx-padding:4 2;");
        shipBox.getChildren().addAll(sFilters, hintLbl, tbl);
        page.getChildren().add(shipBox);
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  صفحة مستحقات الناقلين
    // ══════════════════════════════════════════════════════════
    private static ScrollPane pendingDriversPage(WholesalerViewModel vm) {
        VBox page = new VBox(20);
        page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox header = new HBox(12); header.setAlignment(Pos.CENTER_RIGHT);
        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(dashboardPage(vm)));
        Label title = new Label("💳 مستحقات الناقلين المعلقة");
        title.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region hsp = new Region(); HBox.setHgrow(hsp, Priority.ALWAYS);
        header.getChildren().addAll(title, hsp, backBtn);

        // ✅ إصلاح: الاعتماد على الشحنات المعلقة مباشرة بدلاً من getPendingInvoices()
        // هذا يحل مشكلة عدم تطابق fromName ويضمن ظهور جميع الشحنات غير المدفوعة
        List<ShipmentData> pendingShips = vm.getMyShipments("الكل").stream()
            .filter(s -> !"مدفوعة".equals(s.status))
            .collect(java.util.stream.Collectors.toList());
        VBox listCard = sectionCard("🚚 قائمة الناقلين وما يستحقونه");

        if (pendingShips.isEmpty()) {
            listCard.getChildren().add(lbl("✅ لا توجد مستحقات معلقة للناقلين", "#00e5a0", 14));
        } else {
            double grandTotal = 0;
            for (ShipmentData ship : pendingShips) {
                Invoice inv = SharedData.invoices.stream()
                    .filter(i -> ship.id.equals(i.relatedOrderId) && "شراء".equals(i.type))
                    .findFirst().orElse(null);
                double driverNet = Math.max(0, vm.calcDriverDue(ship));
                grandTotal += driverNet;

                HBox row = new HBox(16); row.setAlignment(Pos.CENTER_RIGHT);
                row.setPadding(new Insets(12, 0, 12, 0));
                row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
                VBox info = new VBox(5);
                Label driverLbl = new Label("🚚 " + ship.driverName);
                driverLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:14px;-fx-font-weight:bold;");
                String shipInfo = "الشحنة: " + ship.id + "  |  " + ship.itemsSummary();
                Label shipLbl = new Label(shipInfo);
                shipLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
                info.getChildren().addAll(driverLbl, shipLbl);

                // ── تفصيل المبيعات لكل شحنة ──────────────────────
                if (ship != null) {
                    double totalBoxes = ship.items.stream().mapToDouble(si -> si.quantity).sum();
                    double soldBoxes  = vm.calcSoldQty(ship);
                    double remainBoxes = Math.max(0, totalBoxes - soldBoxes);

                    // حساب إجمالي الكيلو من بيانات الشحنة
                    double kgPerBox = ship.items.stream()
                        .filter(si -> si.kgPerBox > 0)
                        .mapToDouble(si -> si.kgPerBox)
                        .average().orElse(0);
                    double soldKg   = soldBoxes  * kgPerBox;
                    double remainKg = remainBoxes * kgPerBox;

                    HBox salesRow = new HBox(16);
                    salesRow.setAlignment(Pos.CENTER_RIGHT);

                    Label soldLbl = new Label("✅ مباع: " + (int) soldBoxes + " صندوق"
                            + (kgPerBox > 0 ? " (" + (int) soldKg + " كغ)" : ""));
                    soldLbl.setStyle("-fx-text-fill:#00e5a0;-fx-font-size:12px;-fx-font-weight:bold;"
                            + "-fx-background-color:#00e5a015;-fx-padding:3 8;-fx-background-radius:6;");

                    Label remainLbl = new Label("🕐 متبقي: " + (int) remainBoxes + " صندوق"
                            + (kgPerBox > 0 ? " (" + (int) remainKg + " كغ)" : ""));
                    remainLbl.setStyle("-fx-text-fill:#fb923c;-fx-font-size:12px;-fx-font-weight:bold;"
                            + "-fx-background-color:#fb923c15;-fx-padding:3 8;-fx-background-radius:6;");

                    // شريط تقدم بصري
                    double pct = totalBoxes > 0 ? soldBoxes / totalBoxes : 0;
                    javafx.scene.layout.StackPane progressBar = new javafx.scene.layout.StackPane();
                    progressBar.setMaxWidth(Double.MAX_VALUE);
                    progressBar.setPrefHeight(6);
                    progressBar.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:3;");
                    javafx.scene.layout.Region fill = new javafx.scene.layout.Region();
                    fill.setPrefHeight(6);
                    fill.setStyle("-fx-background-color:#00e5a0;-fx-background-radius:3;");
                    javafx.scene.layout.StackPane.setAlignment(fill, Pos.CENTER_RIGHT);
                    fill.prefWidthProperty().bind(progressBar.widthProperty().multiply(pct));
                    progressBar.getChildren().add(fill);

                    salesRow.getChildren().addAll(soldLbl, remainLbl);
                    info.getChildren().addAll(salesRow, progressBar);
                }
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                VBox amountBox = new VBox(4); amountBox.setAlignment(Pos.CENTER_RIGHT);
                Label amountLbl = new Label(String.format("%.2f دج", driverNet));
                amountLbl.setStyle("-fx-text-fill:#fb923c;-fx-font-size:16px;-fx-font-weight:bold;");
                Label badge = new Label("⏳ معلق");
                badge.setStyle("-fx-background-color:#fb923c22;-fx-text-fill:#fb923c;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:2 8;-fx-background-radius:6;");
                amountBox.getChildren().addAll(amountLbl, badge);
                row.getChildren().addAll(info, sp2, amountBox);
                listCard.getChildren().add(row);
            }
            HBox totalRow = new HBox(); totalRow.setAlignment(Pos.CENTER_RIGHT);
            totalRow.setPadding(new Insets(16, 0, 4, 0));
            totalRow.setStyle("-fx-border-color:#fb923c55;-fx-border-width:2 0 0 0;");
            Label totalLbl = new Label("💰 المجموع الكلي المستحق للناقلين:");
            totalLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
            Label totalVal = new Label(String.format("%.2f دج", grandTotal));
            totalVal.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:#fb923c;");
            totalRow.getChildren().addAll(totalLbl, sp2, totalVal);
            listCard.getChildren().add(totalRow);
        }
        page.getChildren().addAll(header, listCard);
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  شحنة جديدة
    // ══════════════════════════════════════════════════════════
    private static ScrollPane newShipmentPage(WholesalerViewModel vm) {
        String uid = vm.getUid();
        VBox page = new VBox(20);
        page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox header = new HBox(12); header.setAlignment(Pos.CENTER_RIGHT);
        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(shipmentsPage(vm)));
        Label title = new Label("🚛 شحنة جديدة");
        title.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        header.getChildren().addAll(title, sp, backBtn);

        // ══════════════════════════════════════════════════════
        //  قسم الناقل — مع Autocomplete والتحقق الحي
        // ══════════════════════════════════════════════════════
        VBox driverBox = sectionCard("🚚 معلومات الناقل");

        // حقل اسم الناقل مع حالة التحقق
        TextField driverName = fld("اسم الناقل (ابدأ بالكتابة للبحث) *");
        TextField driverPhone = fld("رقم هاتف الناقل *");

        // شارة حالة التحقق (✅ / ⚠ / فارغ)
        Label driverStatus = new Label();
        driverStatus.setStyle("-fx-font-size:13px;-fx-font-weight:bold;");
        driverStatus.setVisible(false);
        driverStatus.setManaged(false);

        // معلومات الناقل عند إيجاده
        VBox driverInfoCard = new VBox(4);
        driverInfoCard.setStyle("-fx-background-color:#00e5a022;-fx-background-radius:8;"
            + "-fx-border-color:#00e5a055;-fx-border-radius:8;-fx-border-width:1;-fx-padding:10 14;");
        driverInfoCard.setVisible(false);
        driverInfoCard.setManaged(false);
        Label driverInfoName = new Label();
        driverInfoName.setStyle("-fx-text-fill:#00e5a0;-fx-font-size:14px;-fx-font-weight:bold;");
        Label driverInfoRole = new Label("✅ ناقل مسجّل في النظام");
        driverInfoRole.setStyle("-fx-text-fill:#00e5a0;-fx-font-size:12px;");
        driverInfoCard.getChildren().addAll(driverInfoName, driverInfoRole);

        // تحذير ناقل غير مسجل
        VBox driverWarnCard = new VBox(4);
        driverWarnCard.setStyle("-fx-background-color:#ffaa0022;-fx-background-radius:8;"
            + "-fx-border-color:#ffaa0055;-fx-border-radius:8;-fx-border-width:1;-fx-padding:10 14;");
        driverWarnCard.setVisible(false);
        driverWarnCard.setManaged(false);
        Label driverWarnText = new Label("⚠  هذا الناقل غير مسجّل في النظام");
        driverWarnText.setStyle("-fx-text-fill:#ffaa00;-fx-font-size:13px;-fx-font-weight:bold;");
        Label driverWarnSub = new Label("لا يمكن تسجيل الشحنة إلا مع ناقل مسجّل. يمكن للمدير إضافته.");
        driverWarnSub.setStyle("-fx-text-fill:#ffaa00;-fx-font-size:12px;-fx-wrap-text:true;");
        driverWarnCard.getChildren().addAll(driverWarnText, driverWarnSub);

        // قائمة الاقتراحات (Autocomplete Dropdown)
        ListView<com.market.model.UserAccount> suggList = new ListView<>();
        suggList.setPrefHeight(0);
        suggList.setMaxHeight(160);
        suggList.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";"
            + "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;"
            + "-fx-background-radius:8;-fx-font-size:13px;");
        suggList.setVisible(false);
        suggList.setManaged(false);
        suggList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(com.market.model.UserAccount item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); }
                else {
                    setText("🚚  " + item.fullName + "   (@" + item.username + ")");
                    setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-color:transparent;-fx-padding:6 10;");
                }
            }
        });

        // مرجع مشترك لتتبع الناقل المحدد حالياً
        final com.market.model.UserAccount[] selectedDriver = {null};

        // عند اختيار ناقل من القائمة
        suggList.setOnMouseClicked(ev -> {
            com.market.model.UserAccount picked = suggList.getSelectionModel().getSelectedItem();
            if (picked == null) return;
            selectedDriver[0] = picked;
            driverName.setText(picked.fullName);
            driverPhone.setText(picked.phone != null ? picked.phone : "");
            // إخفاء القائمة
            suggList.setVisible(false); suggList.setManaged(false); suggList.setPrefHeight(0);
            // إظهار بطاقة التأكيد
            driverInfoName.setText("🚚  " + picked.fullName + "   (@" + picked.username + ")");
            driverInfoCard.setVisible(true); driverInfoCard.setManaged(true);
            driverWarnCard.setVisible(false); driverWarnCard.setManaged(false);
            driverStatus.setVisible(false); driverStatus.setManaged(false);
        });

        // البحث الحي عند الكتابة
        driverName.textProperty().addListener((obs, oldVal, newVal) -> {
            String txt = newVal == null ? "" : newVal.trim();

            // إعادة ضبط الاختيار السابق إذا تغير النص
            if (selectedDriver[0] != null && !selectedDriver[0].fullName.equalsIgnoreCase(txt)) {
                selectedDriver[0] = null;
            }

            if (txt.isEmpty()) {
                suggList.setVisible(false); suggList.setManaged(false); suggList.setPrefHeight(0);
                driverInfoCard.setVisible(false); driverInfoCard.setManaged(false);
                driverWarnCard.setVisible(false); driverWarnCard.setManaged(false);
                driverStatus.setVisible(false); driverStatus.setManaged(false);
                return;
            }

            // بحث في قائمة الناقلين
            List<com.market.model.UserAccount> results = vm.searchDrivers(txt);

            if (!results.isEmpty()) {
                // عرض الاقتراحات
                suggList.getItems().setAll(results);
                suggList.setPrefHeight(Math.min(results.size() * 38 + 4, 160));
                suggList.setVisible(true); suggList.setManaged(true);
                // إخفاء بطاقات الحالة بينما المستخدم يختار
                driverInfoCard.setVisible(false); driverInfoCard.setManaged(false);
                driverWarnCard.setVisible(false); driverWarnCard.setManaged(false);
            } else {
                // لا نتائج — تحقق من تطابق تام
                suggList.setVisible(false); suggList.setManaged(false); suggList.setPrefHeight(0);
                com.market.model.UserAccount exact = vm.findRegisteredDriver(txt);
                if (exact != null) {
                    selectedDriver[0] = exact;
                    driverPhone.setText(exact.phone != null ? exact.phone : "");
                    driverInfoName.setText("🚚  " + exact.fullName + "   (@" + exact.username + ")");
                    driverInfoCard.setVisible(true); driverInfoCard.setManaged(true);
                    driverWarnCard.setVisible(false); driverWarnCard.setManaged(false);
                } else {
                    selectedDriver[0] = null;
                    driverInfoCard.setVisible(false); driverInfoCard.setManaged(false);
                    driverWarnCard.setVisible(true); driverWarnCard.setManaged(true);
                }
                driverStatus.setVisible(false); driverStatus.setManaged(false);
            }
        });

        Label driverNameLbl = new Label("اسم الناقل *");
        driverNameLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
        VBox driverNameBox = new VBox(4, driverNameLbl, driverName, suggList, driverInfoCard, driverWarnCard, driverStatus);

        // البحث العكسي: عند إدخال رقم الهاتف يظهر اسم الناقل تلقائياً
        driverPhone.textProperty().addListener((obs2, oldV, newV) -> {
            String ph = newV == null ? "" : newV.trim();
            if (ph.length() >= 7) {
                com.market.model.UserAccount found = vm.findDriverByPhone(ph);
                if (found != null && selectedDriver[0] == null) {
                    selectedDriver[0] = found;
                    // تعبئة اسم الناقل إذا كان فارغاً أو مختلفاً
                    if (!found.fullName.equals(driverName.getText().trim())) {
                        driverName.setText(found.fullName);
                    }
                    driverInfoName.setText("🚚  " + found.fullName + "   (@" + found.username + ")");
                    driverInfoCard.setVisible(true); driverInfoCard.setManaged(true);
                    driverWarnCard.setVisible(false); driverWarnCard.setManaged(false);
                    suggList.setVisible(false); suggList.setManaged(false); suggList.setPrefHeight(0);
                }
            }
        });
        driverBox.getChildren().addAll(driverNameBox, fldBox("رقم الهاتف", driverPhone));


        VBox itemsBox = sectionCard("📦 المنتجات");
        VBox itemsList = new VBox(10);
        itemsList.getChildren().add(buildItemRow(itemsList, uid));
        Button addItemBtn = new Button("+ إضافة منتج");
        addItemBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-background-radius:6;-fx-padding:6 14;-fx-cursor:hand;");
        addItemBtn.setOnAction(e -> itemsList.getChildren().add(buildItemRow(itemsList, uid)));
        itemsBox.getChildren().addAll(itemsList, addItemBtn);

        VBox costsBox = sectionCard("💰 التكاليف");
        TextField laborCost = fld("أجور العمال (دج) *"), taxField = fld("ضريبة السوق (دج) *");
        // حقل السعر الخاص — يملأ تلقائياً بالقيمة الحالية ويمكن تعديله
        TextField customPriceField = fld("السعر الخاص/كغ (دج) *");
        customPriceField.setText("0.00");
        Label customPriceNote = new Label("💡 أدخل هامش ربحك لكل كيلوغرام.");
        customPriceNote.setStyle("-fx-text-fill:#4d9fff;-fx-font-size:12px;-fx-font-style:italic;");
        costsBox.getChildren().addAll(
            fldBox("أجور العمال *", laborCost),
            fldBox("ضريبة السوق *", taxField),
            fldBox("السعر الخاص/كغ *", customPriceField),
            customPriceNote
        );

        Label errLbl = new Label();
        errLbl.setStyle("-fx-text-fill:#ff6b6b;-fx-font-size:12px;");
        errLbl.setVisible(false); errLbl.setManaged(false);

        Button confirmBtn = new Button("✅ تسجيل الشحنة");
        confirmBtn.setPrefWidth(Double.MAX_VALUE); confirmBtn.setPrefHeight(48);
        confirmBtn.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:14px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;");
        confirmBtn.setOnAction(e -> {
            // ── التحقق من الناقل ────────────────────────────────
            if (driverName.getText().trim().isEmpty()) {
                errLbl.setText("⚠  أدخل اسم الناقل"); errLbl.setVisible(true); errLbl.setManaged(true); return;
            }
            if (driverPhone.getText().trim().isEmpty()) {
                errLbl.setText("⚠  رقم هاتف الناقل إجباري"); errLbl.setVisible(true); errLbl.setManaged(true); return;
            }
            { // التحقق من صحة رقم الهاتف الجزائري
                String ph = driverPhone.getText().trim().replaceAll("\\s+", "");
                boolean validDZ = ph.matches("^(0)(5|6|7)[0-9]{8}$")
                               || ph.matches("^(\\+213)(5|6|7)[0-9]{8}$")
                               || ph.matches("^(213)(5|6|7)[0-9]{8}$");
                if (!validDZ) {
                    errLbl.setText("⚠  أدخل رقم هاتف جزائري صالح (مثال: 0551234567)");
                    errLbl.setVisible(true); errLbl.setManaged(true); return;
                }
            }
            if (selectedDriver[0] == null) {
                // محاولة أخيرة — تطابق تام بالاسم
                com.market.model.UserAccount lastCheck = vm.findRegisteredDriver(driverName.getText().trim());
                if (lastCheck == null) {
                    errLbl.setText("⚠  الناقل \"" + driverName.getText().trim() + "\" غير مسجّل في النظام — اختر ناقلاً من القائمة");
                    errLbl.setVisible(true); errLbl.setManaged(true);
                    driverWarnCard.setVisible(true); driverWarnCard.setManaged(true);
                    return;
                }
                selectedDriver[0] = lastCheck;
            }
            // ────────────────────────────────────────────────────
            double labor = 0, tax = 0, customPrice = 0;
            try { labor       = Double.parseDouble(laborCost.getText().replace(",", ".")); } catch (Exception ex) {}
            try { tax         = Double.parseDouble(taxField.getText().replace(",", ".")); } catch (Exception ex) {}
            try { customPrice = Double.parseDouble(customPriceField.getText().replace(",", ".")); } catch (Exception ex) {}

            List<ShipmentData.ShipmentItem> items = new ArrayList<>();
            for (Node n2 : itemsList.getChildren()) {
                if (!(n2 instanceof HBox row2)) continue;
                try {
                    TextField pName   = (TextField)((VBox) row2.getChildren().get(0)).getChildren().get(1);
                    ComboBox<?> cat   = (ComboBox<?>)((VBox) row2.getChildren().get(1)).getChildren().get(1);
                    ComboBox<?> bType = (ComboBox<?>)((VBox) row2.getChildren().get(2)).getChildren().get(1);
                    TextField pBoxes  = (TextField)((VBox) row2.getChildren().get(3)).getChildren().get(1);
                    TextField pPriceKg= (TextField)((VBox) row2.getChildren().get(4)).getChildren().get(1);
                    TextField pKg     = (TextField)((VBox) row2.getChildren().get(5)).getChildren().get(1);
                    if (pName.getText().trim().isEmpty()) continue;
                    double boxes   = Double.parseDouble(pBoxes.getText().replace(",", "."));
                    double priceKg = Double.parseDouble(pPriceKg.getText().replace(",", "."));
                    int kgBox      = (int) Double.parseDouble(pKg.getText().replace(",", "."));
                    String category = cat.getValue() != null ? cat.getValue().toString() : "خضروات";
                    String boxTypeSel = bType.getValue() != null ? bType.getValue().toString() : "صندوق كبير";
                    items.add(new ShipmentData.ShipmentItem(pName.getText().trim(), category, boxTypeSel, boxes, priceKg, kgBox));
                } catch (Exception ex2) {}
            }
            if (items.isEmpty()) {
                errLbl.setText("⚠  أضف منتجاً واحداً على الأقل"); errLbl.setVisible(true); errLbl.setManaged(true); return;
            }
            // ── التحقق من صحة البنود (تكرار، قيم سالبة) ──────────
            String itemsError = vm.validateShipmentItems(items);
            if (itemsError != null) {
                errLbl.setText(itemsError); errLbl.setVisible(true); errLbl.setManaged(true); return;
            }
            // ← الـ ViewModel يتولى كل المنطق
            ShipmentData newShip = vm.registerShipment(selectedDriver[0].fullName, driverPhone.getText().trim(), labor, tax, customPrice, items);
            if (newShip == null) {
                errLbl.setText("❌ فشل حفظ الشحنة — يرجى المحاولة مرة أخرى");
                errLbl.setVisible(true); errLbl.setManaged(true); return;
            }
            Alert ok = new Alert(Alert.AlertType.INFORMATION);
            ok.setTitle("تم"); ok.setHeaderText("✅ تم تسجيل الشحنة!");
            ok.setContentText("الناقل: " + selectedDriver[0].fullName
                + "\nرقم الشحنة: " + newShip.id
                + "\n\nسيُحسب مبلغ الناقل عند اكتمال مبيعات التجزئة.");
            ok.showAndWait();
            WholesalerView.content.getChildren().setAll(shipmentsPage(vm));
        });

        page.getChildren().addAll(header, driverBox, itemsBox, costsBox, errLbl, confirmBtn);
        return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  تعديل شحنة موجودة
    // ══════════════════════════════════════════════════════════
    private static ScrollPane editShipmentPage(ShipmentData ship, WholesalerViewModel vm) {
        // نحفظ نسخة من الشحنة القديمة قبل أي تعديل (للمقارنة في ViewModel)
        ShipmentData oldShip = new ShipmentData(ship.id, ship.wholesalerId, ship.wholesalerName,
            ship.driverId, ship.driverName, ship.unloadingCost, ship.marketTax);
        oldShip.items.addAll(ship.items.stream()
            .map(i -> new ShipmentData.ShipmentItem(i.productName, i.category, i.boxType, i.quantity, i.pricePerKg, i.kgPerBox))
            .collect(java.util.stream.Collectors.toList()));
        oldShip.status             = ship.status;
        oldShip.profitMarginPerKg  = ship.profitMarginPerKg;
        oldShip.driverPhone        = ship.driverPhone != null ? ship.driverPhone : "";
        oldShip.totalAmount        = ship.totalAmount;
        oldShip.driverNet          = ship.driverNet;

        VBox page = new VBox(20);
        page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox header = new HBox(12); header.setAlignment(Pos.CENTER_RIGHT);
        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(shipmentsPage(vm)));
        Label title = new Label("✏ تعديل الشحنة " + ship.id);
        title.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        header.getChildren().addAll(title, sp, backBtn);

        // قسم الناقل (قابل للتعديل)
        VBox driverBox = sectionCard("🚚 معلومات الناقل");
        TextField editDriverName  = fld("اسم الناقل");
        TextField editDriverPhone = fld("رقم هاتف الناقل");
        editDriverName.setText(ship.driverName != null ? ship.driverName : "");
        editDriverPhone.setText(ship.driverPhone != null ? ship.driverPhone : "");
        driverBox.getChildren().addAll(fldBox("اسم الناقل *", editDriverName), fldBox("رقم الهاتف", editDriverPhone));

        // تحديد المنتجات المباعة مقابل غير المباعة
        // نستخدم productId للتمييز الدقيق (لا الاسم فقط)
        java.util.Set<String> soldProductIds = new java.util.HashSet<>();
        java.util.Set<String> soldProductNames = new java.util.HashSet<>();
        SharedData.orders.stream()
            .filter(o -> o.wholesalerId.equals(vm.getUid()) && "مكتمل".equals(o.status))
            .forEach(o -> o.items.forEach(oi -> {
                soldProductIds.add(oi.productId);
                soldProductNames.add(oi.productName.toLowerCase());
            }));

        // قسم المنتجات — كل المنتجات قابلة للتعديل مع تمييز المباعة
        VBox itemsBox = sectionCard("📦 المنتجات");

        // كل المنتجات قابلة للتعديل بالكامل — المباعة مميزة بإطار أصفر فقط للتوضيح البصري
        // احسب عدد الصناديق المباعة لكل منتج في هذه الشحنة (بالاسم)
        java.util.Map<String, Double> soldBoxesByName = new java.util.HashMap<>();
        java.util.Set<String> shipProductIds2 = new java.util.HashSet<>();
        SharedData.products.stream()
            .filter(p -> p.shipmentId != null && p.shipmentId.equals(ship.id))
            .forEach(p -> shipProductIds2.add(p.id));
        for (Order o : SharedData.orders) {
            if (!"مكتمل".equals(o.status) || !o.wholesalerId.equals(vm.getUid())) continue;
            for (Order.OrderItem oi : o.items) {
                if (shipProductIds2.contains(oi.productId)) {
                    soldBoxesByName.merge(oi.productName.toLowerCase(), (double) oi.quantity, Double::sum);
                }
            }
        }

        VBox itemsList = new VBox(10);
        for (ShipmentData.ShipmentItem item : ship.items) {
            boolean isSold = soldProductNames.contains(item.productName.toLowerCase());
            double soldQty = soldBoxesByName.getOrDefault(item.productName.toLowerCase(), 0.0);
            HBox row = buildItemRowPrefilled(itemsList, vm.getUid(), item);
            if (isSold) {
                row.setStyle("-fx-border-color:#ffaa0055;-fx-border-width:1;-fx-border-radius:8;-fx-background-radius:8;-fx-padding:4;");
                // أضف badge للكمية المباعة ومنع الإنقاص
                try {
                    VBox boxesVBox = (VBox) row.getChildren().get(3);
                    TextField boxesFld = (TextField) boxesVBox.getChildren().get(1);
                    final double minBoxes = soldQty;
                    boxesFld.setTooltip(new Tooltip("تم بيع " + (int)soldQty + " صندوق — لا يمكن تقليل الكمية عن هذا الحد"));
                    boxesFld.focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
                        if (!isNowFocused) {
                            try {
                                double val = Double.parseDouble(boxesFld.getText().replace(",", "."));
                                if (val < minBoxes) {
                                    boxesFld.setText(String.valueOf((int)minBoxes));
                                    Alert w = new Alert(Alert.AlertType.WARNING);
                                    w.setHeaderText("⚠ تم بيع " + (int)minBoxes + " صندوق من هذا المنتج");
                                    w.setContentText("لا يمكن إنقاص الكمية عن " + (int)minBoxes + " صندوق.");
                                    w.showAndWait();
                                }
                            } catch (NumberFormatException ignored) {}
                        }
                    });
                } catch (Exception ignored) {}
            }
            itemsList.getChildren().add(row);
        }
        if (itemsList.getChildren().isEmpty())
            itemsList.getChildren().add(buildItemRow(itemsList, vm.getUid()));

        Button addItemBtn = new Button("+ إضافة منتج");
        addItemBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-background-radius:6;-fx-padding:6 14;-fx-cursor:hand;");
        addItemBtn.setOnAction(e -> itemsList.getChildren().add(buildItemRow(itemsList, vm.getUid())));
        itemsBox.getChildren().addAll(itemsList, addItemBtn);

        // قسم التكاليف + السعر الخاص
        VBox costsBox = sectionCard("💰 التكاليف والسعر الخاص");
        TextField laborCost       = fld("أجور العمال (دج)");
        TextField taxField        = fld("ضريبة السوق (دج)");
        TextField customPriceEdit = fld("السعر الخاص/كغ (دج) *");
        laborCost.setText(String.valueOf((int) ship.unloadingCost));
        taxField.setText(String.valueOf((int) ship.marketTax));
        customPriceEdit.setText(String.format("%.2f", ship.profitMarginPerKg > 0 ? ship.profitMarginPerKg : SharedData.globalSpecialPrice));
        Label cpNote = new Label("💡 هامش ربحك لكل كيلوغرام.");
        cpNote.setStyle("-fx-text-fill:#4d9fff;-fx-font-size:12px;-fx-font-style:italic;");
        costsBox.getChildren().addAll(fldBox("أجور العمال *", laborCost), fldBox("ضريبة السوق *", taxField),
            fldBox("السعر الخاص/كغ *", customPriceEdit), cpNote);

        Label errLbl = new Label();
        errLbl.setStyle("-fx-text-fill:#ff6b6b;-fx-font-size:12px;");
        errLbl.setVisible(false); errLbl.setManaged(false);

        Button saveBtn = new Button("💾 تأكيد التعديل");
        saveBtn.setPrefWidth(Double.MAX_VALUE); saveBtn.setPrefHeight(48);
        saveBtn.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:14px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;");
        saveBtn.setOnAction(e -> {
            // ── التحقق من رقم الهاتف ─────────────────────────
            String editedPhone = editDriverPhone.getText().trim();
            if (!editedPhone.isEmpty()) {
                String ph = editedPhone.replaceAll("\\s+", "");
                boolean validDZ = ph.matches("^(0)(5|6|7)[0-9]{8}$")
                               || ph.matches("^(\\+213)(5|6|7)[0-9]{8}$")
                               || ph.matches("^(213)(5|6|7)[0-9]{8}$");
                if (!validDZ) {
                    errLbl.setText("⚠  أدخل رقم هاتف جزائري صالح (مثال: 0551234567)");
                    errLbl.setVisible(true); errLbl.setManaged(true); return;
                }
            }
            double labor = 0, tax = 0, customPrice = ship.profitMarginPerKg;
            try { labor       = Double.parseDouble(laborCost.getText().replace(",", ".")); } catch (Exception ex) {}
            try { tax         = Double.parseDouble(taxField.getText().replace(",", ".")); } catch (Exception ex) {}
            try { customPrice = Double.parseDouble(customPriceEdit.getText().replace(",", ".")); } catch (Exception ex) {}

            // تجميع كل المنتجات من النموذج (مباعة وغير مباعة معاً)
            List<ShipmentData.ShipmentItem> editedItems = new ArrayList<>();
            for (javafx.scene.Node n2 : itemsList.getChildren()) {
                if (!(n2 instanceof HBox row2)) continue;
                try {
                    TextField pName   = (TextField)((VBox) row2.getChildren().get(0)).getChildren().get(1);
                    ComboBox<?> cat   = (ComboBox<?>)((VBox) row2.getChildren().get(1)).getChildren().get(1);
                    ComboBox<?> bType = (ComboBox<?>)((VBox) row2.getChildren().get(2)).getChildren().get(1);
                    TextField pBoxes  = (TextField)((VBox) row2.getChildren().get(3)).getChildren().get(1);
                    TextField pPriceKg= (TextField)((VBox) row2.getChildren().get(4)).getChildren().get(1);
                    TextField pKg     = (TextField)((VBox) row2.getChildren().get(5)).getChildren().get(1);
                    if (pName.getText().trim().isEmpty()) continue;
                    double boxes   = Double.parseDouble(pBoxes.getText().replace(",", "."));
                    double priceKg = Double.parseDouble(pPriceKg.getText().replace(",", "."));
                    int kgBox      = (int) Double.parseDouble(pKg.getText().replace(",", "."));
                    String category   = cat.getValue() != null ? cat.getValue().toString() : "خضروات";
                    String boxTypeSel = bType.getValue() != null ? bType.getValue().toString() : "صندوق كبير";
                    editedItems.add(new ShipmentData.ShipmentItem(pName.getText().trim(), category, boxTypeSel, boxes, priceKg, kgBox));
                } catch (Exception ex2) {}
            }
            // finalItems = كل ما في النموذج (لا دمج منفصل — المباعة وغير المباعة في itemsList معاً)
            List<ShipmentData.ShipmentItem> finalItems = new ArrayList<>(editedItems);
            if (finalItems.isEmpty()) {
                errLbl.setText("⚠  أضف منتجاً واحداً على الأقل"); errLbl.setVisible(true); errLbl.setManaged(true); return;
            }
            String itemsError = vm.validateShipmentItems(finalItems);
            if (itemsError != null) {
                errLbl.setText(itemsError); errLbl.setVisible(true); errLbl.setManaged(true); return;
            }
            // تحديث بيانات الشحنة (نفس الشحنة — لا تُنشأ جديدة)
            if (!editDriverName.getText().trim().isEmpty()) ship.driverName = editDriverName.getText().trim();
            if (!editedPhone.isEmpty()) ship.driverPhone = editedPhone;
            ship.items            = finalItems;
            ship.unloadingCost    = labor;
            ship.marketTax        = tax;
            ship.profitMarginPerKg = customPrice;
            vm.updateShipment(oldShip, ship);
            Alert ok = new Alert(Alert.AlertType.INFORMATION);
            ok.setTitle("تم"); ok.setHeaderText("✅ تم تعديل الشحنة بنجاح!");
            ok.setContentText("رقم الشحنة: " + ship.id);
            ok.showAndWait();
            WholesalerView.content.getChildren().setAll(shipmentsPage(vm));
        });

        page.getChildren().addAll(header, driverBox, itemsBox, costsBox, errLbl, saveBtn);
        return scroll(page);
    }

    private static HBox buildItemRowPrefilled(VBox parent, String uid, ShipmentData.ShipmentItem item) {
        TextField name = fld("اسم المنتج");
        name.setText(item.productName);
        ComboBox<String> cat = new ComboBox<>();
        cat.getItems().addAll("خضروات", "فواكه");
        cat.setValue(item.category != null ? item.category : "خضروات");
        cat.setPrefHeight(38);
        cat.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;-fx-background-radius:8;");

        ComboBox<String> boxType = new ComboBox<>();
        boxType.getItems().addAll("صندوق كبير", "صندوق صغير", "كرتون");
        boxType.setValue(item.boxType != null ? item.boxType : "صندوق كبير");
        boxType.setPrefHeight(38);
        boxType.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;-fx-background-radius:8;");

        TextField boxes = fld("عدد الصناديق"); boxes.setText(String.valueOf((int) item.quantity));
        TextField priceKg = fld("سعر الكيلو (دج)"); priceKg.setText(String.valueOf(item.pricePerKg));
        TextField kg = fld("كغ/صندوق");
        kg.setText(String.valueOf(item.kgPerBox));
        kg.setEditable(true);
        kg.setStyle(ThemeManager.fieldStyle());

        // ربط تغيير نوع الصندوق بالكغ/صندوق كقيمة افتراضية (يمكن تعديلها يدوياً)
        boxType.setOnAction(e2 -> {
            String bt = boxType.getValue();
            kg.setText(String.valueOf(ShipmentData.ShipmentItem.defaultKgForBoxType(bt)));
        });

        Button del = new Button("✕");
        del.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-background-radius:6;-fx-padding:6 10;-fx-cursor:hand;");
        VBox delBox = new VBox(styledLbl(" ", "-fx-font-size:12px;"), del);
        HBox row = new HBox(8, fldBox("المنتج *", name), fldBox("الفئة", cat), fldBox("نوع الصندوق *", boxType), fldBox("الصناديق *", boxes), fldBox("سعر الكيلو *", priceKg), fldBox("كغ/صندوق", kg), delBox);
        row.setAlignment(Pos.BOTTOM_LEFT);
        del.setOnAction(e -> { if (parent.getChildren().size() > 1) parent.getChildren().remove(row); });
        return row;
    }

    private static HBox buildItemRow(VBox parent, String uid) {
        TextField name = fld("اسم المنتج");
        ComboBox<String> cat = new ComboBox<>();
        cat.getItems().addAll("خضروات", "فواكه"); cat.setValue("خضروات"); cat.setPrefHeight(38);
        cat.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;-fx-background-radius:8;");

        ComboBox<String> boxType = new ComboBox<>();
        boxType.getItems().addAll("صندوق كبير", "صندوق صغير", "كرتون");
        boxType.setValue("صندوق كبير"); boxType.setPrefHeight(38);
        boxType.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;-fx-background-radius:8;");

        TextField boxes = fld("عدد الصناديق"), priceKg = fld("سعر الكيلو (دج)");
        TextField kg = fld("كغ/صندوق");
        kg.setText("20");
        kg.setEditable(true);
        kg.setStyle(ThemeManager.fieldStyle());

        // ربط نوع الصندوق بالكغ/صندوق كقيمة افتراضية (يمكن تعديلها يدوياً)
        boxType.setOnAction(e2 -> {
            kg.setText(String.valueOf(ShipmentData.ShipmentItem.defaultKgForBoxType(boxType.getValue())));
        });

        Button del = new Button("✕");
        del.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-background-radius:6;-fx-padding:6 10;-fx-cursor:hand;");
        VBox delBox = new VBox(styledLbl(" ", "-fx-font-size:12px;"), del);
        name.textProperty().addListener((o, v, n) -> {
            if (n.length() > 1) {
                SharedData.products.stream()
                    .filter(p -> p.wholesalerId.equals(uid) && p.name.toLowerCase().startsWith(n.toLowerCase()))
                    .findFirst().ifPresent(p -> {
                        if (priceKg.getText().isEmpty()) priceKg.setText(String.valueOf(p.price));
                        if (kg.getText().isEmpty() || kg.getText().equals("0")) kg.setText(String.valueOf(p.kgPerBox));
                        if (!p.boxType.isEmpty() && boxType.getValue().equals("صندوق كبير")) boxType.setValue(p.boxType);
                    });
            }
        });
        HBox row = new HBox(8, fldBox("المنتج *", name), fldBox("الفئة", cat), fldBox("نوع الصندوق *", boxType), fldBox("الصناديق *", boxes), fldBox("سعر الكيلو *", priceKg), fldBox("كغ/صندوق", kg), delBox);
        row.setAlignment(Pos.BOTTOM_LEFT);
        del.setOnAction(e -> { if (parent.getChildren().size() > 1) parent.getChildren().remove(row); });
        return row;
    }

    // ══════════════════════════════════════════════════════════
    //  فاتورة الناقل
    // ══════════════════════════════════════════════════════════
    private static ScrollPane driverInvoicePage(Invoice inv, ShipmentData ship, WholesalerViewModel vm) {
        VBox page = new VBox(20);
        page.setPadding(new Insets(32));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(shipmentsPage(vm)));

        double itemsTotal = ship != null ? ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::total).sum() : 0;
        double totalKg    = ship != null ? ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::totalKg).sum() : 0;
        double labor      = ship != null ? ship.unloadingCost : 0;
        double tax        = ship != null ? ship.marketTax : 0;
        double driverNet  = vm.calcDriverDue(ship);
        // ✅ استخدام الدالة الموحَّدة لحساب السعر الخاص
        double specialPriceTotal = ship != null ? SharedData.calcSpecialPriceTotal(ship) : 0;
        // ✅ إصلاح: استخدام SQL مباشرة يجمع فقط بنود هذه الشحنة
        // (بدل inv.amount الكامل الذي قد يحتوي منتجات من شحنات أخرى)
        double retailInvoicesTotal = ship != null
            ? com.market.sync.SyncService.getInstance().orders()
                .getRetailInvoicesTotalForShipment(ship.id)
            : 0;
        // إذا لم تُنشأ فواتير بعد، نعرض التقدير الأولي (سعر أساسي + سعر خاص)
        double retailSalesDisplay = retailInvoicesTotal > 0
            ? retailInvoicesTotal
            : (itemsTotal + specialPriceTotal);
        // تحديث مبلغ الفاتورة ليطابق الصافي المحسوب فعلياً
        inv.amount = driverNet;

        VBox invCard = new VBox(16);
        invCard.setPadding(new Insets(28));
        invCard.setStyle(ThemeManager.cardStyle() + "-fx-border-color:" + ACCENT + "55;-fx-border-width:1;");
        Label invTitle = new Label("🧾 فاتورة الناقل");
        invTitle.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label invId = new Label("رقم الفاتورة: " + inv.id + (ship != null ? "   |   رقم الشحنة: " + ship.id : "") + "   |   " + inv.date);
        invId.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        HBox parties = new HBox(40);
        parties.getChildren().addAll(
            new VBox(4, lbl("من:", ThemeManager.TEXT2(), 11), lbl(inv.fromName, ThemeManager.TEXT1(), 15), lbl("تاجر الجملة", ThemeManager.TEXT2(), 11)),
            new VBox(4, lbl("إلى:", ThemeManager.TEXT2(), 11), lbl(inv.toName, ThemeManager.TEXT1(), 15), lbl("ناقل البضائع", ThemeManager.TEXT2(), 11))
        );
        VBox details = new VBox(8);
        details.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");
        if (ship != null) {
            details.getChildren().add(lbl("📦 المنتجات المنقولة:", ThemeManager.TEXT2(), 12));
            for (ShipmentData.ShipmentItem item : ship.items) {
                HBox row = new HBox();
                Label n = new Label(item.productName + " — " + (int) item.quantity + " صندوق × " + item.kgPerBox + " كغ = " + (int) item.totalKg() + " كغ");
                n.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label v = new Label(String.format("%.2f دج", item.total()));
                v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";");
                row.getChildren().addAll(n, sp2, v);
                details.getChildren().add(row);
            }
        }
        details.getChildren().addAll(
            new Separator(),
            lbl("📊 حساب صافي الناقل:", ThemeManager.TEXT2(), 12)
        );


        // ── عرض فواتير تجار التجزئة + السعر الخاص مفصّلاً حسب الفترات ──
        double avgCarrierPricePerKg = (totalKg > 0.01) ? itemsTotal / totalKg : 0;
        double marginRate = ship != null ? ship.profitMarginPerKg : SharedData.globalSpecialPrice;
        if (ship != null && !ship.specialPriceHistory.isEmpty()) {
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
                if (eKg > 0.01) { periods.add(new double[]{me.getKey(), eKg}); allocKg += eKg; }
            }
            double remKg = totalKg - allocKg;
            if (remKg > 0.01) periods.add(new double[]{marginRate, remKg});

            double spGrand = 0;
            for (int pi = 0; pi < periods.size(); pi++) {
                double spRate    = periods.get(pi)[0];
                double pKg       = periods.get(pi)[1];
                double pSp       = spRate * pKg;
                // ✅ سعر التجزئة = سعر الناقل/كغ + السعر الخاص/كغ
                double pRetailRate = avgCarrierPricePerKg + spRate;
                double pRetail     = pRetailRate * pKg;
                spGrand += pSp;
                if (pKg > 0.01) {
                    String retLbl = (periods.size() > 1
                            ? "فواتير تجار التجزئة " + (pi+1)
                            : "مجموع فواتير تجار التجزئة")
                            + "  (" + String.format("%.2f", pRetailRate) + " × " + (int)pKg + " كغ):";
                    details.getChildren().add(costRow(retLbl, String.format("%.2f دج", pRetail)));
                }
                details.getChildren().add(
                    costRow("    السعر الخاص " + (pi+1) + " "
                            + "(" + String.format("%.2f", spRate) + " × " + (int)pKg + " كغ):",
                            String.format("- %.2f دج", pSp))
                );
                if (pi < periods.size() - 1) details.getChildren().add(new Separator());
            }
            if (periods.size() > 1) {
                details.getChildren().add(new Separator());
                details.getChildren().add(costRow("مجموع فواتير تجار التجزئة:", String.format("%.2f دج", retailSalesDisplay)));
                final double spGrandFinal = spGrand;
                details.getChildren().add(costRow("مجموع السعر الخاص:", String.format("- %.2f دج", spGrandFinal)));
            }
        } else {
            // سعر موحَّد واحد
            double retailRatePerKg = avgCarrierPricePerKg + marginRate;
            details.getChildren().addAll(
                costRow("مجموع فواتير تجار التجزئة  (" + String.format("%.2f", retailRatePerKg)
                        + " × " + (int)totalKg + " كغ):", String.format("%.2f دج", retailSalesDisplay)),
                costRow("    السعر الخاص (" + String.format("%.2f", marginRate)
                        + " × " + (int)totalKg + " كغ):", String.format("- %.2f دج", specialPriceTotal))
            );
        }


        details.getChildren().addAll(
            costRow("أجور العمال:", String.format("- %.2f دج", labor)),
            costRow("ضريبة السوق:", String.format("- %.2f دج", tax))
        );
        HBox totalRow = new HBox();
        totalRow.setStyle("-fx-border-color:" + ACCENT + "44;-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");
        Label tl = new Label("صافي الناقل =");
        tl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region sp3 = new Region(); HBox.setHgrow(sp3, Priority.ALWAYS);
        Label tv = new Label(String.format("%.2f دج", inv.amount));
        tv.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
        totalRow.getChildren().addAll(tl, sp3, tv);
        invCard.getChildren().addAll(invTitle, invId, new Separator(), parties, details, totalRow);

        HBox actions = new HBox(14);
        Button payBtn = new Button("✅ دفع وتأكيد");
        payBtn.setPrefHeight(46); payBtn.setPrefWidth(280);
        payBtn.setStyle("-fx-background-color:#00e5a0;-fx-text-fill:#0f1117;-fx-font-size:14px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;");
        Button cancelBtn = new Button("✕ تراجع");
        cancelBtn.setPrefHeight(46); cancelBtn.setPrefWidth(140);
        cancelBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:14px;-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;");
        payBtn.setOnAction(e -> {
            double totalQty = ship != null ? ship.items.stream().mapToDouble(si -> si.quantity).sum() : 0;
            double sold = vm.calcSoldQty(ship);
            if (totalQty <= 0 || sold < totalQty) {
                Alert err = new Alert(Alert.AlertType.ERROR);
                err.setTitle("لا يمكن الدفع"); err.setHeaderText("❌ الشحنة لم تُباع بالكامل");
                err.setContentText("تم بيع " + String.format("%.0f", sold) + " صندوق من أصل " + String.format("%.0f", totalQty));
                err.showAndWait(); return;
            }
            if (inv.amount <= 0) { new Alert(Alert.AlertType.ERROR, "المبلغ صفر!").showAndWait(); return; }
            // ← ViewModel يتولى منطق الدفع
            vm.payDriver(inv, ship);
            Alert ok = new Alert(Alert.AlertType.INFORMATION);
            ok.setTitle("تم الدفع"); ok.setHeaderText("✅ تم الدفع بنجاح!");
            ok.setContentText("تم دفع " + String.format("%.2f دج", inv.amount) + " للناقل " + inv.toName);
            ok.showAndWait();
            WholesalerView.content.getChildren().setAll(shipmentsPage(vm));
        });
        cancelBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(shipmentsPage(vm)));
        actions.getChildren().addAll(payBtn, cancelBtn);
        page.getChildren().addAll(backBtn, invCard, actions);
        return scroll(page);
    }

    private static ScrollPane shipmentDetailPage(ShipmentData s) {
        // ── حماية: إذا كانت الشحنة null أو بدون ID صالح ─────────────
        if (s == null || s.id == null || s.id.isEmpty()) {
            VBox err = new VBox(16);
            err.setPadding(new Insets(40));
            err.setAlignment(javafx.geometry.Pos.CENTER);
            err.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
            Label msg = new Label("⚠  تعذّر تحميل تفاصيل الشحنة — البيانات غير مكتملة");
            msg.setStyle("-fx-text-fill:#fb923c;-fx-font-size:15px;-fx-font-weight:bold;");
            Button backBtn2 = new Button("← رجوع");
            backBtn2.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
            backBtn2.setOnAction(e -> WholesalerView.content.getChildren().setAll(shipmentsPage(WholesalerView.vm)));
            err.getChildren().addAll(backBtn2, msg);
            return scroll(err);
        }
        // ── إذا كانت items فارغة: نحاول إعادة تحميلها من SQLite ────
        if (s.items.isEmpty()) {
            com.market.sync.SyncService.getInstance().shipments().loadAll().stream()
                .filter(ls -> ls.id.equals(s.id) && !ls.items.isEmpty())
                .findFirst()
                .ifPresent(ls -> s.items.addAll(ls.items));
        }

        VBox page = new VBox(20); page.setPadding(new Insets(32));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        page.setMaxWidth(820);

        // ── زر الرجوع ───────────────────────────────────────────────
        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> WholesalerView.content.getChildren().setAll(shipmentsPage(WholesalerView.vm)));

        // ══ البطاقة الرئيسية ══════════════════════════════════════════
        VBox mainCard = new VBox(0);
        mainCard.setStyle(ThemeManager.cardStyle() + "-fx-border-color:" + ACCENT + "55;-fx-border-width:1;-fx-background-radius:14;");

        // ── رأس البطاقة (شريط ملوّن) ────────────────────────────────
        HBox cardHeader = new HBox(14);
        cardHeader.setPadding(new Insets(20, 24, 20, 24));
        cardHeader.setAlignment(Pos.CENTER_RIGHT);
        cardHeader.setStyle("-fx-background-color:" + ACCENT + "18;-fx-border-color:" + ACCENT + "33;-fx-border-width:0 0 1 0;-fx-background-radius:14 14 0 0;");

        VBox titleBox = new VBox(4);
        Label shipTitle = new Label("🚛 تفاصيل الشحنة");
        shipTitle.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label shipIdLbl = new Label("رقم الشحنة: " + s.id + "   |   " + (s.date != null ? s.date : ""));
        shipIdLbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        titleBox.getChildren().addAll(shipTitle, shipIdLbl);

        Region hSp = new Region(); HBox.setHgrow(hSp, Priority.ALWAYS);

        // شارة الحالة
        String stColor = "مدفوعة".equals(s.status) ? "#00e5a0" : "#fb923c";
        Label statusBadge = new Label(s.status != null ? s.status : "—");
        statusBadge.setStyle("-fx-background-color:" + stColor + "22;-fx-text-fill:" + stColor +
                ";-fx-font-size:13px;-fx-font-weight:bold;-fx-padding:6 16;-fx-background-radius:8;" +
                "-fx-border-color:" + stColor + "66;-fx-border-radius:8;-fx-border-width:1;");

        cardHeader.getChildren().addAll(titleBox, hSp, statusBadge);
        mainCard.getChildren().add(cardHeader);

        VBox cardBody = new VBox(20); cardBody.setPadding(new Insets(24));

        // ── قسم 1: معلومات الناقل ────────────────────────────────────
        VBox sec1 = sectionBlock("👤 معلومات الناقل");
        HBox driverInfo = new HBox(20);
        driverInfo.setPadding(new Insets(12, 14, 12, 14));
        driverInfo.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:10;" +
                "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;");
        driverInfo.getChildren().addAll(
            infoTile("🧑‍✈️ اسم الناقل",    s.driverName  != null ? s.driverName  : "—"),
            separator_v(),
            infoTile("📞 رقم الهاتف",    s.driverPhone != null && !s.driverPhone.isEmpty() ? s.driverPhone : "—"),
            separator_v(),
            infoTile("📅 تاريخ الشحنة",  s.date        != null ? s.date        : "—"),
            separator_v(),
            infoTile("🏪 تاجر الجملة",   s.wholesalerName != null ? s.wholesalerName : "—")
        );
        sec1.getChildren().add(driverInfo);
        cardBody.getChildren().add(sec1);

        // ── قسم 2: المنتجات المنقولة ─────────────────────────────────
        VBox sec2 = sectionBlock("📦 المنتجات المنقولة");

        // رأس الجدول
        HBox tblHdr = new HBox(8);
        tblHdr.setPadding(new Insets(8, 14, 8, 14));
        tblHdr.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:8 8 0 0;");
        tblHdr.getChildren().addAll(
            colHdr("المنتج",         200, Pos.CENTER_RIGHT),
            colHdr("نوع الصندوق",    100, Pos.CENTER),
            colHdr("الصناديق",        80, Pos.CENTER),
            colHdr("الكمية (كغ)",     90, Pos.CENTER),
            colHdr("سعر الكغ",        90, Pos.CENTER),
            colHdr("إجمالي البند",   120, Pos.CENTER_LEFT)
        );

        VBox tblBody = new VBox(0);
        double grandTotal = 0;
        double grandKg    = 0;
        int    grandBoxes = 0;
        if (s.items.isEmpty()) {
            Label noItems = new Label("⚠  بيانات المنتجات لم تُحمَّل بعد — انتظر مزامنة البيانات أو أعد فتح الشحنة");
            noItems.setStyle("-fx-text-fill:#fb923c;-fx-font-size:12px;-fx-padding:12 14;");
            noItems.setWrapText(true);
            tblBody.getChildren().add(noItems);
        }
        for (int i = 0; i < s.items.size(); i++) {
            ShipmentData.ShipmentItem item = s.items.get(i);
            grandTotal += item.total();
            grandKg    += item.totalKg();
            grandBoxes += (int) item.quantity;
            HBox row = new HBox(8);
            row.setPadding(new Insets(10, 14, 10, 14));
            String rowBg = i % 2 == 0 ? ThemeManager.BG2() : ThemeManager.BG3();
            row.setStyle("-fx-background-color:" + rowBg + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
            row.getChildren().addAll(
                rowCell(item.productName,                             200, ThemeManager.TEXT1(), true,  Pos.CENTER_RIGHT),
                rowCell(item.boxType != null ? item.boxType : "كبير",100, ThemeManager.TEXT2(), false, Pos.CENTER),
                rowCell((int)item.quantity + " ص",                    80, "#4d9fff",             true,  Pos.CENTER),
                rowCell((int)item.totalKg() + " كغ",                  90, ThemeManager.TEXT1(), false, Pos.CENTER),
                rowCell(String.format("%.2f دج", item.pricePerKg),    90, ThemeManager.TEXT2(), false, Pos.CENTER),
                rowCell(String.format("%.2f دج", item.total()),       120, ACCENT,               true,  Pos.CENTER_LEFT)
            );
            tblBody.getChildren().add(row);
        }
        // صف المجموع
        HBox sumRow = new HBox(8);
        sumRow.setPadding(new Insets(10, 14, 10, 14));
        sumRow.setStyle("-fx-background-color:" + ACCENT + "12;-fx-border-color:" + ACCENT + "44;-fx-border-width:2 0 0 0;-fx-background-radius:0 0 8 8;");
        final double fGrandTotal = grandTotal;
        final double fGrandKg    = grandKg;
        final int    fGrandBoxes = grandBoxes;
        sumRow.getChildren().addAll(
            rowCell("الإجمالي",                           200, ThemeManager.TEXT1(), true,  Pos.CENTER_RIGHT),
            rowCell("",                                    100, ThemeManager.TEXT1(), false, Pos.CENTER),
            rowCell(fGrandBoxes + " ص",                    80, "#4d9fff",             true,  Pos.CENTER),
            rowCell((int)fGrandKg + " كغ",                 90, ThemeManager.TEXT1(), true,  Pos.CENTER),
            rowCell("",                                     90, ThemeManager.TEXT1(), false, Pos.CENTER),
            rowCell(String.format("%.2f دج", fGrandTotal),120, ACCENT,               true,  Pos.CENTER_LEFT)
        );
        tblBody.getChildren().add(sumRow);

        VBox tblWrap = new VBox(0, tblHdr, tblBody);
        tblWrap.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:8;-fx-border-width:1;");
        sec2.getChildren().add(tblWrap);
        cardBody.getChildren().add(sec2);

        // ── قسم 3: الحسابات ──────────────────────────────────────────
        VBox sec3 = sectionBlock("📊 تفاصيل الحساب");
        VBox calcBox = new VBox(6);
        calcBox.setPadding(new Insets(14, 16, 14, 16));
        calcBox.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:10;" +
                "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;");

        // قيمة البضاعة
        calcBox.getChildren().add(calcDetailRow("📦 قيمة البضاعة الإجمالية",
            String.format("%.2f دج", grandTotal), ThemeManager.TEXT1(), false));
        calcBox.getChildren().add(new Separator());

        // السعر الخاص — مفصّل حسب المراحل
        double totalKg = grandKg;
        double marginRate = s.profitMarginPerKg;
        double specialPriceTotal = 0;

        if (!s.specialPriceHistory.isEmpty()) {
            double allocatedKg = 0;
            java.util.List<double[]> periods = new java.util.ArrayList<>();
            for (double[] entry : s.specialPriceHistory) {
                double eKg = Math.min(entry[1], totalKg - allocatedKg);
                if (eKg <= 0.01) continue;
                periods.add(new double[]{entry[0], eKg});
                allocatedKg += eKg;
            }
            double remainingKg = totalKg - allocatedKg;
            if (remainingKg > 0.01) periods.add(new double[]{marginRate, remainingKg});

            for (int i = 0; i < periods.size(); i++) {
                double price = periods.get(i)[0];
                double kg    = periods.get(i)[1];
                double amt   = price * kg;
                specialPriceTotal += amt;
                String lbl2 = "السعر الخاص " + (i+1) + " "
                        + "(" + String.format("%.2f", price) + " × " + (int)kg + " كغ)";
                calcBox.getChildren().add(calcDetailRow(lbl2,
                    "- " + String.format("%.2f دج", amt), "#ff6b6b", true));
            }
        } else {
            specialPriceTotal = marginRate * totalKg;
            calcBox.getChildren().add(calcDetailRow(
                "السعر الخاص (" + String.format("%.2f", marginRate) + " × " + (int)totalKg + " كغ)",
                "- " + String.format("%.2f دج", specialPriceTotal), "#ff6b6b", true));
        }

        calcBox.getChildren().add(calcDetailRow("👷 أجور العمال",
            "- " + String.format("%.2f دج", s.unloadingCost), "#ff6b6b", true));
        calcBox.getChildren().add(calcDetailRow("🏛 ضريبة السوق",
            "- " + String.format("%.2f دج", s.marketTax), "#ff6b6b", true));

        calcBox.getChildren().add(new Separator());

        // صافي الناقل
        double driverNet = Math.max(0, "مدفوعة".equals(s.status)
            ? SharedData.calcDriverDue(s)
            : SharedData.calcPendingDriverDue(s));
        HBox netRow = new HBox();
        Label netLbl = new Label("🚛 صافي الناقل");
        netLbl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region nSp = new Region(); HBox.setHgrow(nSp, Priority.ALWAYS);
        Label netVal = new Label(String.format("%.2f دج", driverNet));
        netVal.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:#00e5a0;");
        netRow.getChildren().addAll(netLbl, nSp, netVal);
        calcBox.getChildren().add(netRow);

        // ربح تاجر الجملة
        HBox wholesalerProfitRow = new HBox();
        double wholesalerProfit = specialPriceTotal;
        Label wpLbl = new Label("💰 ربح تاجر الجملة (السعر الخاص)");
        wpLbl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region wpSp = new Region(); HBox.setHgrow(wpSp, Priority.ALWAYS);
        Label wpVal = new Label(String.format("%.2f دج", wholesalerProfit));
        wpVal.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
        wholesalerProfitRow.getChildren().addAll(wpLbl, wpSp, wpVal);
        calcBox.getChildren().add(wholesalerProfitRow);

        sec3.getChildren().add(calcBox);
        cardBody.getChildren().add(sec3);

        mainCard.getChildren().add(cardBody);
        page.getChildren().addAll(backBtn, mainCard);
        return scroll(page);
    }

    // ── مساعدات صفحة التفاصيل ──────────────────────────────────────
    private static VBox sectionBlock(String title) {
        VBox v = new VBox(10);
        Label t = new Label(title);
        t.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";" +
                "-fx-border-color:" + ACCENT + ";-fx-border-width:0 0 0 3;-fx-padding:0 0 0 8;");
        v.getChildren().add(t);
        return v;
    }
    private static VBox infoTile(String label, String value) {
        VBox v = new VBox(4); HBox.setHgrow(v, Priority.ALWAYS);
        Label l = new Label(label); l.setStyle("-fx-font-size:10px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        Label val = new Label(value); val.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        v.getChildren().addAll(l, val); return v;
    }
    private static javafx.scene.control.Separator separator_v() {
        javafx.scene.control.Separator sep = new javafx.scene.control.Separator(javafx.geometry.Orientation.VERTICAL);
        sep.setStyle("-fx-background-color:" + ThemeManager.BORDER() + ";"); return sep;
    }
    private static Label colHdr(String text, double w, Pos align) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size:11px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        l.setPrefWidth(w); l.setMinWidth(w); l.setMaxWidth(w); l.setAlignment(align);
        return l;
    }
    private static Label rowCell(String text, double w, String color, boolean bold, Pos align) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size:13px;-fx-text-fill:" + color + ";" + (bold ? "-fx-font-weight:bold;" : ""));
        l.setPrefWidth(w); l.setMinWidth(w); l.setMaxWidth(w); l.setAlignment(align); return l;
    }
    private static HBox calcDetailRow(String label, String value, String valColor, boolean deduct) {
        HBox row = new HBox();
        Label l = new Label(label);
        l.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT2() + ";" + (deduct ? "-fx-font-style:normal;" : ""));
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label v = new Label(value);
        v.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + valColor + ";");
        row.getChildren().addAll(l, sp, v); return row;
    }

    // ══════════════════════════════════════════════════════════
    //  الفواتير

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
        Label l = new Label(label); l.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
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