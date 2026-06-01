package com.market.view;

import com.market.app.Navigator;
import com.market.model.*;
import com.market.util.*;
import com.market.viewmodel.ManagerNotifStore;
import com.market.viewmodel.ManagerNotifStore.ManagerNotif;
import com.market.viewmodel.ManagerViewModel;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.List;

/**
 * ManagerView — واجهة المدير (View فقط)
 * كل المنطق في ManagerViewModel + ManagerNotifStore
 */
public class ManagerView {

    private static final String ACCENT = "#00e5a0";
    private static StackPane content;
    private static ManagerViewModel vm;
    private static String currentManagerPage = "لوحة التحكم";

    public static void show() {
        Stage stage = Navigator.getStage();
        vm = new ManagerViewModel();
        Market myMarket = Market.findByManager(Session.get().username);
        String marketName = myMarket != null ? myMarket.name : "SouqNet";
        stage.setTitle(marketName + " — مدير السوق");

        content = new StackPane();
        content.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);

        SidebarBuilder.MenuItem[] menu = {
            new SidebarBuilder.MenuItem("fas-chart-line",    "لوحة التحكم"),
            new SidebarBuilder.MenuItem("fas-box-open",      "المنتجات"),
            new SidebarBuilder.MenuItem("fas-users",         "المستخدمون"),
            new SidebarBuilder.MenuItem("fas-user-clock",    "طلبات الانضمام"),
            new SidebarBuilder.MenuItem("fas-clipboard-list","الطلبات"),
            new SidebarBuilder.MenuItem("fas-file-invoice",  "الفواتير"),
            new SidebarBuilder.MenuItem("fas-chart-bar",     "التقارير"),
            new SidebarBuilder.MenuItem("fas-cog",           "الإعدادات"),
        };

        // مسح المستمعين القديمين لتجنب التراكم
        SidebarBuilder.clearThemeListeners();

        BorderPane root = SidebarBuilder.build(
            ACCENT, menu,
            label -> showFromSidebar(label),
            stage, content,
            Session.getName(), myMarket != null ? "🏪 " + myMarket.name : "مدير السوق",
            () -> { /* يُعالَج داخل SidebarBuilder.buildThemeBtn */ },
            () -> { Session.clear(); SelectionView.show(); }
        );

        content.getChildren().setAll(dashboardPage());

        // تسجيل مستمع تغيير الثيم — يعيد تحميل الصفحة الحالية في مكانها
        SidebarBuilder.addThemeListener(() -> {
            if (content != null && !content.getChildren().isEmpty())
                showFromSidebar(currentManagerPage);
        });

        Scene scene = new Scene(root);
        scene.setFill(javafx.scene.paint.Color.web(com.market.util.ThemeManager.BG()));
        root.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        root.prefWidthProperty().bind(scene.widthProperty());
        root.prefHeightProperty().bind(scene.heightProperty());
        ThemeManager.applyCSS(scene);
        stage.setScene(scene);
        stage.show();
    }

    private static void showFromSidebar(String name) {
        if (content == null) return;
        currentManagerPage = name;
        switch (name) {
            case "لوحة التحكم"     -> content.getChildren().setAll(dashboardPage());
            case "المنتجات"        -> content.getChildren().setAll(productsPage());
            case "المستخدمون"      -> content.getChildren().setAll(usersPage());
            case "طلبات الانضمام" -> content.getChildren().setAll(joinRequestsPage());
            case "الطلبات"         -> content.getChildren().setAll(ordersPage());
            case "الفواتير"        -> content.getChildren().setAll(invoicesPage());
            case "التقارير"        -> content.getChildren().setAll(reportsPage());
            case "الإعدادات"       -> content.getChildren().setAll(settingsPage());
        }
    }

    /** توجيه خارجي لصفحة طلبات الانضمام (من إشعارات الجرس) */
    public static void navigateToJoinRequests() {
        if (content != null) {
            currentManagerPage = "طلبات الانضمام";
            content.getChildren().setAll(joinRequestsPage());
        }
    }

    // ══════════════════════════════════════════════════════════
    //  1. لوحة التحكم
    // ══════════════════════════════════════════════════════════
    private static ScrollPane dashboardPage() {
        VBox page = new VBox(24); page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Label title = new Label("📊 لوحة التحكم الشاملة");
        title.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        Label sec1 = sectionTitle("🟩 الإحصائيات الرئيسية");

        // ✅ إصلاح: بطاقات KPI قابلة للتحديث — نخزن مرجع كل label للقيمة
        javafx.scene.control.Label lbSales    = kpiValueLabel(); javafx.scene.control.Label lbOrders   = kpiValueLabel();
        javafx.scene.control.Label lbShips    = kpiValueLabel(); javafx.scene.control.Label lbProds    = kpiValueLabel();
        // ✅ جديد: بطاقة عدد الفواتير
        javafx.scene.control.Label lbInvoices = kpiValueLabel();

        HBox row1 = new HBox(12); row1.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        row1.getChildren().addAll(
            kpiCardDynamic("💰", "إجمالي المبيعات",  lbSales,    "#00e5a0"),
            kpiCardDynamic("🧾", "إجمالي الطلبات",   lbOrders,   "#4d9fff"),
            kpiCardDynamic("🚚", "إجمالي الشحنات",   lbShips,    "#a78bfa"),
            kpiCardDynamic("🥦", "جميع المنتجات",    lbProds,    "#fb923c"),
            kpiCardDynamic("🗂", "إجمالي الفواتير",  lbInvoices, "#facc15")
        );

        javafx.scene.control.Label lbUsers    = kpiValueLabel(); javafx.scene.control.Label lbConv  = kpiValueLabel();
        javafx.scene.control.Label lbHealth   = kpiValueLabel();
        HBox row2 = new HBox(12); row2.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        row2.getChildren().addAll(
            kpiCardDynamic("👥", "عدد المستخدمين", lbUsers,  "#f472b6"),
            kpiCardDynamic("📈", "معدل التحويل",   lbConv,   "#38bdf8"),
            kpiCardDynamic("❤️", "صحة السوق",       lbHealth, "#00e5a0")
        );

        Label sec2 = sectionTitle("🟦 حالة المستخدمين");
        javafx.scene.control.Label lbActive = kpiValueLabel(); javafx.scene.control.Label lbInactive  = kpiValueLabel();
        javafx.scene.control.Label lbWhole  = kpiValueLabel(); javafx.scene.control.Label lbRetailer  = kpiValueLabel();
        javafx.scene.control.Label lbDriver = kpiValueLabel();
        HBox userRow = new HBox(12); userRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        userRow.getChildren().addAll(
            kpiCardDynamic("🟢", "نشطون الآن",   lbActive,   "#00e5a0"),
            kpiCardDynamic("🔴", "غير نشطين",    lbInactive, "#ff6b6b"),
            kpiCardDynamic("🏪", "تجار جملة",    lbWhole,    "#4d9fff"),
            kpiCardDynamic("🛍",  "تجار تجزئة",  lbRetailer, "#a78bfa"),
            kpiCardDynamic("🚛", "ناقلون",        lbDriver,   "#fb923c")
        );

        // ✅ جداول آخر العمليات — تتحدث تلقائياً
        Label sec3 = sectionTitle("🔄 آخر العمليات");
        HBox opsRow = new HBox(14); opsRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        VBox lastOrders = sectionCard("📋 آخر الطلبات");
        TableView<Order> ordTbl = styledTable(); ordTbl.setMaxHeight(Double.MAX_VALUE); VBox.setVgrow(ordTbl, Priority.ALWAYS);
        ordTbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        ordTbl.getColumns().addAll(col("رقم", o -> o.id), col("التاجر", o -> o.retailerName), col("الحالة", o -> o.status), col("التاريخ", o -> o.date));
        lastOrders.getChildren().add(ordTbl); HBox.setHgrow(lastOrders, Priority.ALWAYS);

        VBox lastInvoices = sectionCard("🧾 آخر الفواتير");
        TableView<Invoice> invTbl = styledTable(); invTbl.setMaxHeight(Double.MAX_VALUE); VBox.setVgrow(invTbl, Priority.ALWAYS);
        invTbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        invTbl.getColumns().addAll(col("رقم", i -> i.id), col("النوع", i -> i.type), col("المبلغ", i -> String.format("%.0f دج", i.amount)), col("الحالة", i -> i.status));
        lastInvoices.getChildren().add(invTbl); HBox.setHgrow(lastInvoices, Priority.ALWAYS);

        opsRow.getChildren().addAll(lastOrders, lastInvoices);

        // ✅ إصلاح حاسم: Runnable مركزي يُحدِّث جميع البطاقات من Supabase مباشرة
        Runnable refreshAll = () -> {
            lbSales.setText(String.format("%.0f دج", vm.getTotalSales()));
            lbOrders.setText(String.valueOf(vm.getTotalOrders()));
            lbShips.setText(String.valueOf(vm.getTotalShipments()));
            lbProds.setText(String.valueOf(vm.getTotalProducts()));
            lbInvoices.setText(String.valueOf(vm.getTotalInvoices()));  // ✅ بطاقة الفواتير الجديدة
            lbUsers.setText(String.valueOf(vm.getTotalUsers()));
            lbConv.setText(String.format("%.1f%%", vm.getConversionRate()));
            double h = vm.calcMarketHealth();
            lbHealth.setText(String.format("%.1f%%", h));
            lbActive.setText(String.valueOf(vm.getActiveUsers()));
            lbInactive.setText(String.valueOf(vm.getInactiveUsers()));
            lbWhole.setText(String.valueOf(vm.getWholesalerCount()));
            lbRetailer.setText(String.valueOf(vm.getRetailerCount()));
            lbDriver.setText(String.valueOf(vm.getDriverCount()));
            ordTbl.getItems().setAll(vm.getRecentOrders(8));
            invTbl.getItems().setAll(vm.getRecentInvoices(8));
        };
        refreshAll.run(); // تحديث فوري عند فتح الصفحة

        // ✅ إصلاح: ربط listener بـ SharedData لتحديث فوري عند وصول بيانات من أي جهاز
        SharedData.addDataUpdateListener(refreshAll);

        // ✅ إصلاح: إلغاء تسجيل الـ listener عند مغادرة الصفحة لمنع تسرب الذاكرة
        page.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeDataUpdateListener(refreshAll);
        });

        page.getChildren().addAll(title, sec1, row1, row2, sec2, userRow, sec3, opsRow);
        return scroll(page);
    }

    /** ✅ مساعد: label القيمة للبطاقة الديناميكية */
    private static javafx.scene.control.Label kpiValueLabel() {
        javafx.scene.control.Label l = new javafx.scene.control.Label("—");
        l.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        return l;
    }

    /** ✅ مساعد: بطاقة KPI تستقبل label خارجي قابل للتحديث */
    private static VBox kpiCardDynamic(String icon, String label, javafx.scene.control.Label valueLbl, String color) {
        VBox card = new VBox(6);
        card.setPadding(new Insets(14, 16, 14, 16));
        card.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:12;"
            + "-fx-border-color:" + color + "33;-fx-border-radius:12;-fx-border-width:1.5;");
        HBox.setHgrow(card, Priority.ALWAYS);
        javafx.scene.control.Label iconLbl = new javafx.scene.control.Label(icon + "  " + label);
        iconLbl.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        valueLbl.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + color + ";");
        card.getChildren().addAll(iconLbl, valueLbl);
        return card;
    }

    // ══════════════════════════════════════════════════════════
    //  2. المنتجات
    // ══════════════════════════════════════════════════════════
    private static ScrollPane productsPage() {
        VBox page = new VBox(0); page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        HBox tb = new HBox(12); tb.setPadding(new Insets(14, 20, 14, 20)); tb.setAlignment(Pos.CENTER_LEFT);
        tb.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        tb.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label t = new Label("🥦 المنتجات"); t.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        TextField sf = new TextField(); sf.setPromptText("🔍 ابحث..."); sf.setPrefWidth(180); sf.setPrefHeight(36); sf.setStyle(ThemeManager.fieldStyle());
        ToggleGroup tg = new ToggleGroup();
        ToggleButton allB = fBtn("الكل", tg), availB = fBtn("متوفر", tg), lowB = fBtn("منخفض", tg), outB = fBtn("نافد", tg);
        allB.setSelected(true);
        HBox filters = new HBox(6, allB, availB, lowB, outB); filters.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        tb.getChildren().addAll(t, sp, sf, filters);

        TableView<Product> tbl = styledTable(); tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        // ✅ إصلاح: توحيد الأعمدة مع جدول تاجر الجملة — نفس التفاصيل والاحترافية
        tbl.getColumns().addAll(
            col("المنتج",           p -> p.name),
            col("الفئة",           p -> p.type),
            col("تاجر الجملة",     p -> p.wholesalerName),
            col("نوع الصندوق",     p -> p.boxType != null ? p.boxType : "—"),
            col("سعر الكيلو",      p -> String.format("%.2f دج", p.price)),
            col("كغ/صندوق",       p -> String.valueOf(p.kgPerBox)),
            col("السعر الخاص/كغ", p -> String.format("%.2f دج", p.profitMargin)),
            col("سعر التجزئة",    p -> String.format("%.2f دج", p.retailPrice())),
            col("المخزون",        p -> p.quantity + " صندوق"),
            col("محجوز",          p -> p.reservedQuantity + " صندوق"),
            col("متاح",           p -> p.availableQuantity() + " صندوق"),
            col("الحالة",         p -> p.statusLabel())
        );

        Runnable r = () -> {
            tbl.getItems().clear();
            String sel = ((ToggleButton) tg.getSelectedToggle()).getText();
            String kw  = sf.getText().trim().toLowerCase();
            vm.getFilteredProducts(sel, kw).forEach(tbl.getItems()::add);
        };
        r.run();
        sf.textProperty().addListener((o, v, n) -> r.run());
        tg.selectedToggleProperty().addListener((o, v, n) -> r.run());

        // ✅ تحديث تلقائي من Supabase (أي جهاز)
        com.market.sync.SyncService.getInstance().addProductsChangeListener(r);
        SharedData.addDataUpdateListener(r);
        tbl.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                com.market.sync.SyncService.getInstance().removeProductsChangeListener(r);
                SharedData.removeDataUpdateListener(r);
            }
        });

        page.getChildren().addAll(tb, card(tbl)); return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  3. المستخدمون
    // ══════════════════════════════════════════════════════════
    private static ScrollPane usersPage() {
        VBox page = new VBox(0); page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        HBox tb = new HBox(12); tb.setPadding(new Insets(14, 20, 14, 20)); tb.setAlignment(Pos.CENTER_LEFT);
        tb.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        tb.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label t = new Label("👥 المستخدمون"); t.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        TextField sf = new TextField(); sf.setPromptText("🔍 ابحث..."); sf.setPrefWidth(180); sf.setPrefHeight(36); sf.setStyle(ThemeManager.fieldStyle());
        ToggleGroup tgRole = new ToggleGroup();
        ToggleButton allRB = fBtn("الكل", tgRole), wsB = fBtn("تاجر جملة", tgRole), rtB = fBtn("تاجر تجزئة", tgRole), dvB = fBtn("ناقل", tgRole);
        allRB.setSelected(true);
        ToggleGroup tgStatus = new ToggleGroup();
        ToggleButton allSB = fBtn("الكل", tgStatus), activeSB = fBtn("نشط", tgStatus), inactSB = fBtn("غير نشط", tgStatus);
        allSB.setSelected(true);
        HBox roleF = new HBox(6, allRB, wsB, rtB, dvB); roleF.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        HBox statF = new HBox(6, allSB, activeSB, inactSB); statF.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        tb.getChildren().addAll(t, sp, sf, roleF, statF);
        TableView<UserAccount> tbl = styledTable(); tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl.getColumns().addAll(col("الاسم الكامل", u -> u.fullName), col("اسم المستخدم", u -> u.username), col("الدور", u -> u.roleAr()), col("آخر دخول", u -> u.lastLoginLabel()));
        TableColumn<UserAccount, String> sc2 = new TableColumn<>("الحالة");
        sc2.setCellValueFactory(r2 -> new SimpleStringProperty(r2.getValue().isDisabled ? "معطّل" : r2.getValue().isOnline() ? "نشط" : "غير نشط"));
        sc2.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean e) { super.updateItem(v, e); if (e || v == null) { setText(null); setGraphic(null); return; } String color = v.equals("نشط") ? "#00e5a0" : v.equals("معطّل") ? "#888888" : "#ff6b6b"; Label lbl = new Label(v); lbl.setStyle("-fx-background-color:" + color + "22;-fx-text-fill:" + color + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 10;-fx-background-radius:8;"); setGraphic(lbl); setText(null); setAlignment(Pos.CENTER); }
        });
        // مرجع للـ Runnable يستخدمه زر الحذف
        Runnable[] rRef = new Runnable[1];
        // عمود الحذف
        TableColumn<UserAccount, Void> delCol = new TableColumn<>("إجراء");
        delCol.setMinWidth(110); delCol.setMaxWidth(110);
        delCol.setCellFactory(col2 -> new TableCell<>() {
            private final Button delBtn = new Button("🗑 حذف");
            {
                delBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-border-color:#ff6b6b55;-fx-border-radius:8;-fx-background-radius:8;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:4 10;-fx-cursor:hand;");
                delBtn.setOnAction(e -> {
                    UserAccount u = getTableView().getItems().get(getIndex());
                    if (u.isDisabled) {
                        new Alert(Alert.AlertType.INFORMATION, "هذا الحساب معطّل بالفعل.").showAndWait();
                        return;
                    }
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                    confirm.setTitle("تأكيد الحذف");
                    confirm.setHeaderText("حذف المستخدم: " + u.fullName);
                    confirm.setContentText("سيتم تعطيل الحساب نهائياً ولن يتمكن من تسجيل الدخول.\nهل تريد المتابعة؟");
                    confirm.showAndWait().ifPresent(btn -> {
                        if (btn == ButtonType.OK) {
                            vm.disableUser(u);
                            rRef[0].run();
                        }
                    });
                });
            }
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty) { setGraphic(null); return; }
                UserAccount u = getTableView().getItems().get(getIndex());
                delBtn.setDisable(u.isDisabled);
                delBtn.setStyle(u.isDisabled
                    ? "-fx-background-color:#33333322;-fx-text-fill:#888888;-fx-border-color:#55555555;-fx-border-radius:8;-fx-background-radius:8;-fx-font-size:12px;-fx-padding:4 10;"
                    : "-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-border-color:#ff6b6b55;-fx-border-radius:8;-fx-background-radius:8;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:4 10;-fx-cursor:hand;");
                setGraphic(delBtn);
            }
        });
        tbl.getColumns().addAll(sc2, delCol);
        Runnable r = () -> { tbl.getItems().clear(); String role = ((ToggleButton) tgRole.getSelectedToggle()).getText(); String status = ((ToggleButton) tgStatus.getSelectedToggle()).getText(); String kw = sf.getText().trim().toLowerCase();
            vm.getFilteredUsers(role, status, kw).forEach(tbl.getItems()::add); };
        rRef[0] = r;
        r.run(); sf.textProperty().addListener((o, v, n) -> r.run()); tgRole.selectedToggleProperty().addListener((o, v, n) -> r.run()); tgStatus.selectedToggleProperty().addListener((o, v, n) -> r.run());
        // ✅ إصلاح: تحديث تلقائي عند وصول مستخدمين جدد من Supabase (جهاز آخر)
        SharedData.addDataUpdateListener(r);
        tbl.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeDataUpdateListener(r);
        });
        page.getChildren().addAll(tb, card(tbl)); return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    // ══════════════════════════════════════════════════════════
    //  5. الطلبات (مراقبة فقط)
    // ══════════════════════════════════════════════════════════
    private static ScrollPane ordersPage() {
        VBox page = new VBox(0); page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        HBox tb = new HBox(12); tb.setPadding(new Insets(14, 20, 14, 20)); tb.setAlignment(Pos.CENTER_LEFT);
        tb.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        tb.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label t = new Label("🧾 الطلبات"); t.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label badge = new Label("👁 مراقبة فقط"); badge.setStyle("-fx-background-color:#fb923c22;-fx-text-fill:#fb923c;-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:4 10;-fx-background-radius:8;");
        TextField sf = new TextField(); sf.setPromptText("🔍 ابحث..."); sf.setPrefWidth(180); sf.setPrefHeight(36); sf.setStyle(ThemeManager.fieldStyle());
        ToggleGroup tg = new ToggleGroup();
        ToggleButton allB = fBtn("الكل", tg), pendB = fBtn("قيد الانتظار", tg), doneB = fBtn("مكتمل", tg), rejB = fBtn("مرفوض", tg);
        allB.setSelected(true);
        HBox filters = new HBox(6, allB, pendB, doneB, rejB); filters.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        tb.getChildren().addAll(t, badge, sp, sf, filters);
        TableView<Order> tbl = styledTable(); tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl.getColumns().addAll(col("رقم الطلب", o -> o.id), col("التاجر", o -> o.retailerName), col("تاجر الجملة", o -> o.wholesalerName), col("المنتجات", o -> o.itemsSummary()), col("المبلغ", o -> String.format("%.2f دج", o.totalAmount)), col("التاريخ", o -> o.date), col("الحالة", o -> o.status));
        Runnable r = () -> { tbl.getItems().clear(); String sel = ((ToggleButton) tg.getSelectedToggle()).getText(); String kw = sf.getText().trim().toLowerCase();
            vm.getFilteredOrders(sel, kw).forEach(tbl.getItems()::add); };
        r.run(); sf.textProperty().addListener((o, v, n) -> r.run()); tg.selectedToggleProperty().addListener((o, v, n) -> r.run());
        // ✅ إصلاح: تحديث تلقائي الطلبات من Supabase
        SharedData.addDataUpdateListener(r);
        tbl.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) SharedData.removeDataUpdateListener(r);
        });
        page.getChildren().addAll(tb, card(tbl)); return scroll(page);
    }

    // ══════════════════════════════════════════════════════════
    //  6. الفواتير (مراقبة فقط)
    // ══════════════════════════════════════════════════════════
    private static ScrollPane invoicesPage() {
        VBox page = new VBox(0); page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        HBox tb = new HBox(12); tb.setPadding(new Insets(14, 20, 14, 20)); tb.setAlignment(Pos.CENTER_LEFT);
        tb.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
        tb.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label t = new Label("📋 الفواتير"); t.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        TextField sf = new TextField(); sf.setPromptText("🔍 ابحث..."); sf.setPrefWidth(180); sf.setPrefHeight(36); sf.setStyle(ThemeManager.fieldStyle());
        ToggleGroup tgType = new ToggleGroup(); ToggleButton allT = fBtn("الكل", tgType), buyT = fBtn("شراء", tgType), sellT = fBtn("بيع", tgType); allT.setSelected(true);
        ToggleGroup tgStat = new ToggleGroup(); ToggleButton allS = fBtn("الكل", tgStat), paidS = fBtn("مدفوعة", tgStat), unpS = fBtn("غير مدفوعة", tgStat); allS.setSelected(true);
        HBox typeF = new HBox(6, allT, buyT, sellT); typeF.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        HBox statF = new HBox(6, allS, paidS, unpS); statF.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        tb.getChildren().addAll(t, sp, sf, typeF, statF);
        TableView<Invoice> tbl = styledTable(); tbl.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl.getColumns().addAll(col("رقم الفاتورة", i -> i.id), col("نوع العملية", i -> i.type), col("من", i -> i.fromName), col("إلى", i -> i.toName), col("المبلغ", i -> String.format("%.2f دج", i.amount)), col("التاريخ", i -> i.date), col("الحالة", i -> i.status.equals("معلقة") ? "غير مدفوعة" : i.status));
        Runnable r = () -> { tbl.getItems().clear(); String type = ((ToggleButton) tgType.getSelectedToggle()).getText(); String stat = ((ToggleButton) tgStat.getSelectedToggle()).getText(); String kw = sf.getText().trim().toLowerCase();
            vm.getFilteredInvoices(type, stat, kw).forEach(tbl.getItems()::add); };
        r.run(); sf.textProperty().addListener((o, v, n) -> r.run()); tgType.selectedToggleProperty().addListener((o, v, n) -> r.run()); tgStat.selectedToggleProperty().addListener((o, v, n) -> r.run());
        tbl.setRowFactory(tv -> { TableRow<Invoice> row = new TableRow<>(); row.setOnMouseClicked(e -> { if (e.getClickCount() == 2 && !row.isEmpty()) content.getChildren().setAll(invoiceDetailPage(row.getItem())); }); return row; });
        Label hintLbl = new Label("💡 انقر مرتين على فاتورة لعرض تفاصيلها"); hintLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;-fx-padding:6 20;");
        page.getChildren().addAll(tb, hintLbl, card(tbl)); return scroll(page);
    }

    /**
     * ✅ إصلاح: تفاصيل الفاتورة عند المدير
     *  - فاتورة شراء  → نفس عرض فاتورة الناقل  (شحنة + منتجات + حساب صافي الناقل)
     *  - فاتورة بيع   → نفس عرض فاتورة تاجر التجزئة (منتجات الطلب + إجمالي)
     */
    private static ScrollPane invoiceDetailPage(Invoice inv) {
        VBox page = new VBox(20); page.setPadding(new Insets(32));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        page.setMaxWidth(820);

        Button backBtn = new Button("← رجوع");
        backBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT1()
            + ";-fx-background-radius:8;-fx-padding:7 14;-fx-cursor:hand;");
        backBtn.setOnAction(e -> content.getChildren().setAll(invoicesPage()));

        VBox invCard = new VBox(16); invCard.setPadding(new Insets(28));
        invCard.setStyle(ThemeManager.cardStyle() + "-fx-border-color:" + ACCENT + "55;-fx-border-width:1;");

        // ── العنوان
        String titleTxt = inv.type.equals("شراء") ? "🧾 فاتورة الشراء (الناقل)" : "🧾 فاتورة البيع (تاجر التجزئة)";
        Label invTitle = new Label(titleTxt);
        invTitle.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label invId = new Label("رقم الفاتورة: " + inv.id + "   |   التاريخ: " + inv.date);
        invId.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        // ── الأطراف
        HBox parties = new HBox(40);
        parties.getChildren().addAll(
            new VBox(4,
                mgLbl("من:",       ThemeManager.TEXT2(), 11),
                mgLbl(inv.fromName, ThemeManager.TEXT1(), 15),
                mgLbl("تاجر الجملة", ThemeManager.TEXT2(), 11)),
            new VBox(4,
                mgLbl("إلى:",      ThemeManager.TEXT2(), 11),
                mgLbl(inv.toName,  ThemeManager.TEXT1(), 15),
                mgLbl(inv.type.equals("بيع") ? "تاجر التجزئة" : "ناقل البضائع", ThemeManager.TEXT2(), 11))
        );

        // ── جلب البيانات المرتبطة
        Order        relOrder = null;
        ShipmentData ship     = null;
        if (inv.relatedOrderId != null && !inv.relatedOrderId.isEmpty()) {
            relOrder = SharedData.orders.stream()
                .filter(o -> o.id.equals(inv.relatedOrderId)).findFirst().orElse(null);
            ship = SharedData.shipments.stream()
                .filter(s -> s.id.equals(inv.relatedOrderId)).findFirst().orElse(null);
        }

        VBox details = new VBox(8);
        details.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");

        // ═══════════════════════════════════════════════════════
        //  فاتورة بيع ← نفس عرض تاجر التجزئة
        // ═══════════════════════════════════════════════════════
        if (inv.type.equals("بيع") && relOrder != null && !relOrder.items.isEmpty()) {
            details.getChildren().add(mgLbl("📦 تفاصيل المنتجات المشتراة:", ThemeManager.TEXT2(), 12));
            for (Order.OrderItem oi : relOrder.items) {
                HBox row = new HBox();
                Label n = new Label("• " + oi.productName + " — " + oi.quantity
                    + " صندوق × " + String.format("%.2f دج/صندوق", oi.price));
                n.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:12px;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label v = new Label(String.format("%.2f دج", oi.price * oi.quantity));
                v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-weight:bold;");
                row.getChildren().addAll(n, sp2, v); details.getChildren().add(row);
            }
            details.getChildren().add(new Separator());
        }

        // ═══════════════════════════════════════════════════════
        //  فاتورة شراء ← نفس عرض الناقل (شحنة كاملة + حسابات)
        // ═══════════════════════════════════════════════════════
        double specialPriceTotal = 0;
        if (inv.type.equals("شراء") && ship != null) {

            // معلومات الشحنة
            HBox shipInfo = new HBox(30);
            shipInfo.setPadding(new Insets(10, 12, 10, 12));
            shipInfo.setStyle("-fx-background-color:" + ThemeManager.BG2()
                + ";-fx-background-radius:8;-fx-border-color:" + ThemeManager.BORDER()
                + ";-fx-border-radius:8;-fx-border-width:1;");
            shipInfo.getChildren().addAll(
                new VBox(3, mgLbl("🚛 الناقل",      ThemeManager.TEXT2(), 10), mgLbl(ship.driverName   != null ? ship.driverName   : "—", ThemeManager.TEXT1(), 13)),
                new VBox(3, mgLbl("📞 هاتف الناقل", ThemeManager.TEXT2(), 10), mgLbl(ship.driverPhone  != null && !ship.driverPhone.isEmpty() ? ship.driverPhone : "—", ThemeManager.TEXT1(), 13)),
                new VBox(3, mgLbl("📅 تاريخ الشحنة",ThemeManager.TEXT2(), 10), mgLbl(ship.date         != null ? ship.date         : "—", ThemeManager.TEXT1(), 13)),
                new VBox(3, mgLbl("📋 رقم الشحنة",  ThemeManager.TEXT2(), 10), mgLbl(ship.id,          ThemeManager.TEXT1(), 13))
            );
            details.getChildren().addAll(mgLbl("📋 معلومات الشحنة:", ThemeManager.TEXT2(), 12), shipInfo, new Separator());

            // المنتجات المنقولة
            details.getChildren().add(mgLbl("📦 المنتجات المنقولة في الشحنة:", ThemeManager.TEXT2(), 12));
            for (ShipmentData.ShipmentItem item : ship.items) {
                HBox row = new HBox();
                Label n = new Label("• " + item.productName + " — " + (int)item.quantity
                    + " صندوق (" + item.boxType + ") × " + item.kgPerBox + " كغ = " + (int)item.totalKg() + " كغ");
                n.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:12px;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label v = new Label(String.format("%.2f دج", item.total()));
                v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-weight:bold;");
                row.getChildren().addAll(n, sp2, v); details.getChildren().add(row);
            }

            double itemsTotal  = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::total).sum();
            double totalKg     = ship.items.stream().mapToDouble(ShipmentData.ShipmentItem::totalKg).sum();
            double marginRate  = ship.profitMarginPerKg;

            // حساب إجمالي السعر الخاص
            if (!ship.specialPriceHistory.isEmpty()) {
                double allocatedKg = 0;
                for (double[] entry : ship.specialPriceHistory) {
                    double kg = Math.min(entry[1], totalKg - allocatedKg);
                    if (kg > 0.01) { specialPriceTotal += entry[0] * kg; allocatedKg += kg; }
                }
                double remaining = totalKg - allocatedKg;
                if (remaining > 0.01) specialPriceTotal += marginRate * remaining;
            } else {
                specialPriceTotal = marginRate * totalKg;
            }
            double retailSalesDisplay = itemsTotal + specialPriceTotal;

            details.getChildren().addAll(new Separator(), mgLbl("📊 تفاصيل الحساب:", ThemeManager.TEXT2(), 12));

            // فواتير تجار التجزئة مفصلة (نفس منطق WholesalerInvoicePages)
            double avgCarrierRate = (totalKg > 0.01) ? itemsTotal / totalKg : 0;
            if (!ship.specialPriceHistory.isEmpty()) {
                java.util.LinkedHashMap<Double, Double> merged = new java.util.LinkedHashMap<>();
                for (double[] entry : ship.specialPriceHistory)
                    merged.merge(Math.round(entry[0]*1000.0)/1000.0, entry[1], Double::sum);
                java.util.List<double[]> periods = new java.util.ArrayList<>();
                double allocKg = 0;
                for (java.util.Map.Entry<Double,Double> me : merged.entrySet()) {
                    double eKg = Math.min(me.getValue(), totalKg - allocKg);
                    if (eKg > 0.01) { periods.add(new double[]{me.getKey(), eKg}); allocKg += eKg; }
                }
                double remKg = totalKg - allocKg;
                if (remKg > 0.01) periods.add(new double[]{marginRate, remKg});
                double spGrand = 0;
                for (int pi = 0; pi < periods.size(); pi++) {
                    double spRate   = periods.get(pi)[0];
                    double pKg      = periods.get(pi)[1];
                    double pSp      = spRate * pKg;
                    double pRetail  = (avgCarrierRate + spRate) * pKg;
                    spGrand += pSp;
                    details.getChildren().add(mgCostRow(
                        (periods.size() > 1 ? "فواتير تجار التجزئة " + (pi+1) : "مجموع فواتير تجار التجزئة")
                        + "  (" + String.format("%.2f", avgCarrierRate + spRate) + " × " + (int)pKg + " كغ):",
                        String.format("%.2f دج", pRetail)));
                    details.getChildren().add(mgCostRow(
                        "    السعر الخاص " + (periods.size()>1 ? (pi+1)+" " : "")
                        + "(" + String.format("%.2f", spRate) + " × " + (int)pKg + " كغ):",
                        String.format("- %.2f دج", pSp)));
                    if (pi < periods.size() - 1) details.getChildren().add(new Separator());
                }
                if (periods.size() > 1) {
                    details.getChildren().add(new Separator());
                    details.getChildren().add(mgCostRow("مجموع فواتير تجار التجزئة:", String.format("%.2f دج", retailSalesDisplay)));
                    details.getChildren().add(mgCostRow("مجموع السعر الخاص:", String.format("- %.2f دج", spGrand)));
                }
            } else {
                details.getChildren().addAll(
                    mgCostRow("مجموع فواتير تجار التجزئة  ("
                        + String.format("%.2f", avgCarrierRate + marginRate) + " × " + (int)totalKg + " كغ):",
                        String.format("%.2f دج", retailSalesDisplay)),
                    mgCostRow("    السعر الخاص ("
                        + String.format("%.2f", marginRate) + " × " + (int)totalKg + " كغ):",
                        String.format("- %.2f دج", specialPriceTotal))
                );
            }
            details.getChildren().add(new Separator());
            details.getChildren().addAll(
                mgCostRow("أجور العمال:", String.format("- %.2f دج", ship.unloadingCost)),
                mgCostRow("ضريبة السوق:", String.format("- %.2f دج", ship.marketTax))
            );
        }

        // ── إجمالي الفاتورة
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

            // ✅ إصلاح ربح تاجر الجملة — كان specialPriceTotalDisplay=0 دائماً
            HBox wholesalerRow = new HBox();
            wholesalerRow.setStyle("-fx-border-color:" + ACCENT + "44;-fx-border-width:1 0 0 0;-fx-padding:6 0 0 0;");
            Label wlbl = new Label("💰 ربح تاجر الجملة (السعر الخاص):");
            wlbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            Region wsp = new Region(); HBox.setHgrow(wsp, Priority.ALWAYS);
            Label wval = new Label(String.format("%.2f دج", specialPriceTotal));
            wval.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
            wholesalerRow.getChildren().addAll(wlbl, wsp, wval);

            invCard.getChildren().addAll(invTitle, invId, new Separator(), parties, details, driverNetRow, wholesalerRow);
        } else {
            HBox totalRow = new HBox();
            totalRow.setStyle("-fx-border-color:" + ACCENT + "44;-fx-border-width:1 0 0 0;-fx-padding:12 0 0 0;");
            Label tl = new Label("إجمالي الفاتورة:");
            tl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
            Label tv = new Label(String.format("%.2f دج", inv.amount));
            tv.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ACCENT + ";");
            totalRow.getChildren().addAll(tl, sp, tv);
            invCard.getChildren().addAll(invTitle, invId, new Separator(), parties, details, totalRow);
        }

        // ── شارة الحالة + زر PDF
        String statusColor = inv.status.equals("مدفوعة") ? "#00e5a0" : "#fb923c";
        Label statusBadge = new Label(inv.status.equals("مدفوعة") ? "✅ " + inv.status : "⏳ " + inv.status);
        statusBadge.setStyle("-fx-background-color:" + statusColor + "22;-fx-text-fill:" + statusColor
            + ";-fx-font-size:13px;-fx-font-weight:bold;-fx-padding:4 12;-fx-background-radius:8;");

        final ShipmentData shipFinal = ship;
        final Order relOrderFinal   = relOrder;
        Button pdfBtn = new Button("  تصدير PDF");
        pdfBtn.setGraphic(IkonHelper.icon("fas-file-pdf", 14, ACCENT));
        pdfBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT
            + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;"
            + "-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;");
        pdfBtn.setOnAction(e -> {
            try {
                if (inv.type.equals("شراء"))
                    InvoiceExporter.exportDriverInvoice(inv, shipFinal);
                else
                    InvoiceExporter.exportRetailerInvoice(inv, relOrderFinal);
                Alert ok = new Alert(Alert.AlertType.INFORMATION);
                ok.setTitle("تصدير PDF"); ok.setHeaderText("✅ تم فتح الفاتورة");
                ok.setContentText("لحفظها كـ PDF:\n1. اضغط Ctrl+P\n2. اختر «حفظ كـ PDF»\n\n📁 "
                    + com.market.util.ReportExporter.getOutputDirPath());
                ok.showAndWait();
            } catch (Exception ex) { new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait(); }
        });

        HBox actionRow = new HBox(12, statusBadge, new Region(), pdfBtn);
        HBox.setHgrow(actionRow.getChildren().get(1), Priority.ALWAYS);
        invCard.getChildren().add(actionRow);
        page.getChildren().addAll(backBtn, invCard);
        return scroll(page);
    }

    /** مساعد label للفاتورة */
    private static Label mgLbl(String txt, String color, int size) {
        Label l = new Label(txt);
        l.setStyle("-fx-text-fill:" + color + ";-fx-font-size:" + size + "px;");
        return l;
    }

    /** مساعد صف تكلفة للفاتورة */
    private static HBox mgCostRow(String label, String value) {
        HBox row = new HBox();
        Label l = new Label(label); l.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label v = new Label(value); v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:12px;-fx-font-weight:bold;");
        row.getChildren().addAll(l, sp, v);
        return row;
    }

    // ══════════════════════════════════════════════════════════
    //  7. التقارير
    // ══════════════════════════════════════════════════════════
    private static ScrollPane reportsPage() {
        return reportsPage("اليوم");
    }

    private static ScrollPane reportsPage(String activePeriod) {
        VBox page = new VBox(20); page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── شريط العنوان + الفلتر + التصدير ─────────────────────
        HBox titleRow = new HBox(12); titleRow.setAlignment(Pos.CENTER_RIGHT); titleRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        Label title = new Label("📊 تقارير السوق — " + periodLabel(activePeriod));
        title.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Region titleSp = new Region(); HBox.setHgrow(titleSp, Priority.ALWAYS);

        // فلتر الفترة — ديناميكي يعيد بناء الصفحة
        ToggleGroup filterTg = new ToggleGroup();
        ToggleButton dayBtn   = fBtn("اليوم",   filterTg);
        ToggleButton weekBtn  = fBtn("الأسبوع", filterTg);
        ToggleButton monthBtn = fBtn("الشهر",   filterTg);
        ToggleButton yearBtn  = fBtn("السنة",   filterTg);
        // تحديد الزر النشط
        switch (activePeriod) {
            case "اليوم"   -> dayBtn.setSelected(true);
            case "الأسبوع" -> weekBtn.setSelected(true);
            case "السنة"   -> yearBtn.setSelected(true);
            default        -> monthBtn.setSelected(true);
        }
        HBox filterBar = new HBox(6, dayBtn, weekBtn, monthBtn, yearBtn);
        filterBar.setAlignment(Pos.CENTER_RIGHT);
        filterBar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        filterBar.setPadding(new Insets(6, 12, 6, 12));
        filterBar.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;");

        // ربط أزرار الفلتر بإعادة بناء الصفحة
        filterTg.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == null) { oldT.setSelected(true); return; }
            String period = ((ToggleButton) newT).getText();
            if (content != null) content.getChildren().setAll(reportsPage(period));
        });

        Button exportBtn = new Button("  تصدير PDF للطباعة");
        exportBtn.setGraphic(IkonHelper.icon("fas-file-pdf", 14, ACCENT));
        exportBtn.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 14;-fx-cursor:hand;-fx-border-color:" + ACCENT + "55;-fx-border-radius:8;-fx-border-width:1;");
        exportBtn.setOnAction(e -> {
            try {
                ReportExporter.Period p = switch(activePeriod) {
                    case "اليوم"   -> ReportExporter.Period.DAY;
                    case "الأسبوع" -> ReportExporter.Period.WEEK;
                    case "السنة"   -> ReportExporter.Period.YEAR;
                    default        -> ReportExporter.Period.MONTH;
                };
                ReportExporter.exportManagerReport(p);
            } catch (Exception ex) { new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait(); }
        });

        HBox rightControls = new HBox(10, exportBtn, filterBar);
        rightControls.setAlignment(Pos.CENTER_RIGHT);
        rightControls.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        titleRow.getChildren().addAll(title, titleSp, rightControls);

        // ── جلب البيانات المفلترة بالفترة ──────────────────────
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
        double specPrice     = vm.getSpecialPrice();
        double todaySales    = vm.getSalesToday();
        double yestSales     = vm.getSalesYesterday();
        long   todayOrders   = vm.getOrdersToday();
        long   yestOrders    = vm.getOrdersYesterday();
        long   wholesale     = vm.getWholesalerCount();
        long   retailers     = vm.getRetailerCount();
        long   drivers       = vm.getDriverCount();
        long   activeUsers   = vm.getActiveUsers();

        // ── صف KPI للفترة المختارة ─────────────────────────────
        Label periodTitle = sectionTitle("📅 إحصائيات " + periodLabel(activePeriod));
        HBox r1 = new HBox(14); r1.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        r1.getChildren().addAll(
            kpiCardFull("💰", "مبيعات " + periodLabel(activePeriod), String.format("%.0f دج", periodSales), "#00e5a0", ""),
            kpiCardFull("🧾", "طلبات " + periodLabel(activePeriod), String.valueOf(periodOrders),            "#4d9fff", ""),
            kpiCardFull("🚚", "شحنات " + periodLabel(activePeriod), String.valueOf(periodShips),             "#a78bfa", ""),
            kpiCardFull("📈", "معدل التحويل",                       String.format("%.1f%%", conversion),     "#38bdf8", "")
        );

        // ── صف KPI الإجمالي ───────────────────────────────────
        Label totalTitle = sectionTitle("📊 الإجماليات الكاملة");
        HBox r2 = new HBox(14); r2.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        r2.getChildren().addAll(
            kpiCardFull("💵", "إجمالي كل المبيعات", String.format("%.0f دج", totalSales),  "#facc15", ""),
            kpiCardFull("👥", "المستخدمون",          String.valueOf(activeUsers) + "/" + totalUsers, "#f472b6", ""),
            kpiCardFull("🥦", "المنتجات المتاحة",    String.valueOf(totalProds),              "#fb923c", ""),
            kpiCardHealthFull(health)
        );

        // ── مقارنة اليوم بالأمس ──────────────────────────────
        VBox compCard = sectionCard("📊 اليوم مقارنةً بالأمس");
        HBox compInner = new HBox(14); compInner.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        boolean salesUp = todaySales >= yestSales;
        VBox salesComp = new VBox(8); salesComp.setPadding(new Insets(14)); salesComp.setStyle(ThemeManager.cardStyle()); HBox.setHgrow(salesComp, Priority.ALWAYS);
        salesComp.getChildren().addAll(
            styledLbl("💰 المبيعات", "-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";"),
            styledLbl(String.format("%.0f دج", todaySales), "-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";"),
            styledLbl((salesUp?"▲ +":"▼ -") + String.format("%.0f دج", Math.abs(todaySales-yestSales)) + " من أمس", "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + (salesUp?"#00e5a0":"#ff6b6b") + ";"));
        boolean ordersUp = todayOrders >= yestOrders;
        VBox ordersComp = new VBox(8); ordersComp.setPadding(new Insets(14)); ordersComp.setStyle(ThemeManager.cardStyle()); HBox.setHgrow(ordersComp, Priority.ALWAYS);
        ordersComp.getChildren().addAll(
            styledLbl("🧾 الطلبات", "-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";"),
            styledLbl(todayOrders + " طلب", "-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";"),
            styledLbl((ordersUp?"▲ +":"▼ -") + Math.abs(todayOrders-yestOrders) + " طلب من أمس", "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + (ordersUp?"#00e5a0":"#ff6b6b") + ";"));
        String hColor = health >= 80 ? "#00e5a0" : health >= 50 ? "#fb923c" : "#ff6b6b";
        VBox healthComp = new VBox(8); healthComp.setPadding(new Insets(14)); healthComp.setStyle(ThemeManager.cardStyle()); HBox.setHgrow(healthComp, Priority.ALWAYS);
        healthComp.getChildren().addAll(
            styledLbl("❤ صحة السوق", "-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";"),
            styledLbl(String.format("%.1f%%", health), "-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + hColor + ";"),
            styledLbl(health>=80?"ممتازة ✅":health>=50?"متوسطة ⚠":"تحتاج تحسين 🔴", "-fx-font-size:12px;-fx-text-fill:" + hColor + ";-fx-font-weight:bold;"));
        compInner.getChildren().addAll(salesComp, ordersComp, healthComp);
        compCard.getChildren().add(compInner);

        // ── رسم بياني — محذوف بطلب المستخدم ─────────────────

        // ── توزيع المستخدمين ─────────────────────────────────
        VBox usersCard = sectionCard("👥 توزيع المستخدمين");
        HBox usersRow = new HBox(12); usersRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        usersRow.getChildren().addAll(
            buildUserTypeCell("🏪 تجار الجملة",  wholesale, "#4d9fff"),
            buildUserTypeCell("🛒 تجار التجزئة", retailers, "#a78bfa"),
            buildUserTypeCell("🚚 الناقلون",     drivers,   "#fb923c"),
            buildUserTypeCell("✅ نشطون",         activeUsers, "#00e5a0")
        );
        if (totalUsers > 0) {
            HBox barRow = new HBox(2); barRow.setPrefHeight(10); barRow.setMaxHeight(10);
            Region wb = new Region(); wb.setPrefHeight(10); wb.prefWidthProperty().bind(barRow.widthProperty().multiply((double)wholesale/totalUsers)); wb.setStyle("-fx-background-color:#4d9fff;-fx-background-radius:5 0 0 5;");
            Region rb = new Region(); rb.setPrefHeight(10); rb.prefWidthProperty().bind(barRow.widthProperty().multiply((double)retailers/totalUsers)); rb.setStyle("-fx-background-color:#a78bfa;");
            Region db = new Region(); db.setPrefHeight(10); db.prefWidthProperty().bind(barRow.widthProperty().multiply((double)drivers/totalUsers)); db.setStyle("-fx-background-color:#fb923c;-fx-background-radius:0 5 5 0;");
            barRow.getChildren().addAll(wb, rb, db); barRow.setMaxWidth(Double.MAX_VALUE);
            usersCard.getChildren().addAll(usersRow, barRow);
        } else usersCard.getChildren().add(usersRow);

        // ── أفضل تجار الجملة (مفلتر بالفترة) ──────────────
        VBox topWholesalersCard = sectionCard("🏪 أفضل تجار الجملة — " + periodLabel(activePeriod));
        var wholeSales = vm.getWholesalerSalesByPeriod(activePeriod);
        if (wholeSales == null || wholeSales.isEmpty()) {
            topWholesalersCard.getChildren().add(styledLbl("لا توجد بيانات في هذه الفترة", "-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;"));
        } else {
            HBox wHdr = new HBox(8); wHdr.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-padding:8 12;-fx-background-radius:8;");
            wHdr.getChildren().addAll(styledLbl("التاجر", "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8;"),
                new Region() {{ HBox.setHgrow(this, Priority.ALWAYS); }},
                styledLbl("إجمالي مبيعاته", "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8;"));
            topWholesalersCard.getChildren().add(wHdr);
            var sortedW = new java.util.ArrayList<>(wholeSales.entrySet());
            sortedW.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            int rk = 1; double totalW = wholeSales.values().stream().mapToDouble(Double::doubleValue).sum();
            for (var entry : sortedW) {
                HBox row = new HBox(10); row.setAlignment(Pos.CENTER_RIGHT); row.setPadding(new Insets(12, 12, 12, 12));
                row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;" + (rk%2==0?"-fx-background-color:"+ThemeManager.BG3()+";":"-fx-background-color:"+ThemeManager.BG2()+";"));
                String medal = rk==1?"🥇":rk==2?"🥈":rk==3?"🥉":rk+".";
                Label rankLbl = new Label(medal); rankLbl.setStyle("-fx-font-size:14px;-fx-min-width:30;");
                Label nmLbl = new Label(entry.getKey()); nmLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;-fx-font-weight:bold;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                double pct = totalW > 0 ? entry.getValue()/totalW*100 : 0;
                Label pctLbl = new Label(String.format("%.0f%%", pct)); pctLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;-fx-min-width:35;");
                Label valLbl = new Label(String.format("%.0f دج", entry.getValue())); valLbl.setStyle("-fx-text-fill:" + ACCENT + ";-fx-font-size:13px;-fx-font-weight:bold;");
                row.getChildren().addAll(rankLbl, nmLbl, sp2, pctLbl, valLbl);
                topWholesalersCard.getChildren().add(row); rk++;
            }
        }

        // ── أكثر تجار التجزئة شراءً (مفلتر بالفترة) ─────────
        VBox topRetailersCard = sectionCard("🌟 أكثر تجار التجزئة شراءً — " + periodLabel(activePeriod));
        var retailerMap = vm.getRetailerOrderCountsByPeriod(activePeriod);
        if (retailerMap == null || retailerMap.isEmpty()) {
            topRetailersCard.getChildren().add(styledLbl("لا توجد بيانات في هذه الفترة", "-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;"));
        } else {
            var sorted = new java.util.ArrayList<>(retailerMap.entrySet());
            sorted.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            int rank = 1;
            for (var entry : sorted) {
                HBox row = new HBox(10); row.setAlignment(Pos.CENTER_RIGHT); row.setPadding(new Insets(12, 12, 12, 12));
                row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;" + (rank%2==0?"-fx-background-color:"+ThemeManager.BG3()+";":"-fx-background-color:"+ThemeManager.BG2()+";"));
                String medal = rank==1?"🥇":rank==2?"🥈":rank==3?"🥉":rank+".";
                Label rankLbl = new Label(medal); rankLbl.setStyle("-fx-font-size:14px;-fx-min-width:30;");
                Label nmLbl = new Label(entry.getKey()); nmLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;-fx-font-weight:bold;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label valLbl = new Label(String.format("%.0f طلب", entry.getValue())); valLbl.setStyle("-fx-text-fill:" + ACCENT + ";-fx-font-size:13px;-fx-font-weight:bold;");
                row.getChildren().addAll(rankLbl, nmLbl, sp2, valLbl);
                topRetailersCard.getChildren().add(row); rank++;
            }
        }

        // ── توزيع المنتجات ────────────────────────────────────
        VBox prodTypesCard = sectionCard("📦 توزيع المنتجات حسب النوع");
        var prodTypes = vm.getProductCountByType();
        if (prodTypes == null || prodTypes.isEmpty()) {
            prodTypesCard.getChildren().add(styledLbl("لا توجد منتجات", "-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;"));
        } else {
            String[] cols = {"#00e5a0", "#4d9fff", "#a78bfa", "#fb923c", "#f472b6"};
            long totalPT = prodTypes.values().stream().mapToLong(Long::longValue).sum();
            int ci = 0;
            for (var entry : prodTypes.entrySet()) {
                String col = cols[ci % cols.length];
                double pct = totalPT > 0 ? (entry.getValue() * 100.0 / totalPT) : 0;
                VBox item = new VBox(4); item.setPadding(new Insets(12, 12, 12, 12));
                item.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");
                HBox top = new HBox(8); top.setAlignment(Pos.CENTER_RIGHT);
                Circle dot2 = new Circle(5); dot2.setFill(Color.web(col));
                Label typeLbl = new Label(entry.getKey()); typeLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Label cntLbl = new Label(entry.getValue() + " منتج"); cntLbl.setStyle("-fx-text-fill:" + col + ";-fx-font-weight:bold;-fx-font-size:13px;");
                Label pctLbl = new Label(String.format("%.0f%%", pct)); pctLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;-fx-min-width:35;");
                top.getChildren().addAll(dot2, typeLbl, sp2, pctLbl, cntLbl);
                StackPane barBg = new StackPane(); barBg.setPrefHeight(6);
                Region barTrack = new Region(); barTrack.setPrefHeight(6); barTrack.setMaxWidth(Double.MAX_VALUE); barTrack.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:3;");
                Region barFill = new Region(); barFill.setPrefHeight(6); barFill.prefWidthProperty().bind(barBg.widthProperty().multiply(pct/100.0)); barFill.setStyle("-fx-background-color:" + col + ";-fx-background-radius:3;");
                barBg.getChildren().addAll(barTrack, barFill); StackPane.setAlignment(barFill, Pos.CENTER_RIGHT);
                item.getChildren().addAll(top, barBg); prodTypesCard.getChildren().add(item); ci++;
            }
        }

        // ── التخطيط النهائي ───────────────────────────────────
        HBox rankRow = new HBox(14, topWholesalersCard, topRetailersCard);
        rankRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        HBox.setHgrow(topWholesalersCard, Priority.ALWAYS); HBox.setHgrow(topRetailersCard, Priority.ALWAYS);

        HBox bottomRow = new HBox(14, usersCard, prodTypesCard);
        bottomRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        HBox.setHgrow(usersCard, Priority.ALWAYS); HBox.setHgrow(prodTypesCard, Priority.ALWAYS);

        page.getChildren().addAll(titleRow, periodTitle, r1, totalTitle, r2, compCard, rankRow, bottomRow);
        return scroll(page);
    }

    private static String periodLabel(String period) {
        return switch(period) {
            case "اليوم"   -> "اليوم";
            case "الأسبوع" -> "هذا الأسبوع";
            case "السنة"   -> "هذه السنة";
            default        -> "هذا الشهر";
        };
    }

    // ── مساعدات تقارير المدير ────────────────────────────────
    private static HBox buildMgrCompCell(String label, double today, double yesterday, String unit) {
        HBox cell = new HBox(16); cell.setAlignment(Pos.CENTER_RIGHT);
        cell.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:10;-fx-padding:14 20;");
        HBox.setHgrow(cell, Priority.ALWAYS);
        VBox left = new VBox(4);
        Label lbl = new Label(label); lbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        Label todayVal = new Label(unit.equals("دج") ? String.format("%.0f دج", today) : String.format("%.0f %s", today, unit));
        todayVal.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        boolean up = today >= yesterday; double diff = Math.abs(today - yesterday);
        Label diffLbl = new Label((up ? "▲ +" : "▼ -") + (unit.equals("دج") ? String.format("%.0f دج", diff) : String.format("%.0f", diff)) + " من أمس");
        diffLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + (up ? "#00e5a0" : "#ff6b6b") + ";");
        left.getChildren().addAll(lbl, todayVal, diffLbl);
        cell.getChildren().add(left);
        return cell;
    }

    private static VBox buildUserTypeCell(String label, long count, String color) {
        VBox v = new VBox(4); v.setAlignment(Pos.CENTER);
        v.setStyle("-fx-background-color:" + color + "18;-fx-border-color:" + color + "44;-fx-border-radius:10;-fx-background-radius:10;-fx-border-width:1;-fx-padding:12 16;");
        HBox.setHgrow(v, Priority.ALWAYS);
        Label lbl = new Label(label); lbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + color + ";-fx-font-weight:bold;");
        Label val = new Label(String.valueOf(count)); val.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + color + ";");
        v.getChildren().addAll(lbl, val);
        return v;
    }

    private static VBox kpiCardFullHealth(double health) {
        String color = health >= 80 ? "#00e5a0" : health >= 50 ? "#fb923c" : "#ff6b6b";
        String emoji = health >= 80 ? "💚" : health >= 50 ? "🟡" : "🔴";
        String label = health >= 80 ? "صحة ممتازة" : health >= 50 ? "صحة متوسطة" : "تحتاج تحسين";
        return kpiCardFull(emoji, "صحة السوق", String.format("%.1f%%", health) + " — " + label, color, "");
    }

    // ══════════════════════════════════════════════════════════
    //  8. الإعدادات
    // ══════════════════════════════════════════════════════════
    private static ScrollPane settingsPage() {
        com.market.model.UserAccount acc = Session.get();
        String uid = acc != null ? acc.username : "";

        VBox page = new VBox(20); page.setPadding(new Insets(24));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox titleRow = new HBox(10); titleRow.setAlignment(Pos.CENTER_RIGHT);
        Label t = new Label("⚙ الإعدادات");
        t.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        titleRow.getChildren().add(t);

        // ══ معلومات السوق — قابلة للتعديل ══
        Market myMarket = Market.findByManager(uid);
        VBox marketCard = sectionCard("🏪 معلومات السوق");
        if (myMarket != null) {
            String lStyle2 = "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8 4 8;";
            TextField marketNameField = new TextField(myMarket.name);
            marketNameField.setPrefHeight(38); marketNameField.setStyle(ThemeManager.fieldStyle());
            TextField wilayaField = new TextField(myMarket.wilaya);
            wilayaField.setPrefHeight(38); wilayaField.setStyle(ThemeManager.fieldStyle());

            Button saveMarket = new Button("💾 حفظ بيانات السوق");
            saveMarket.setPrefWidth(Double.MAX_VALUE); saveMarket.setPrefHeight(40);
            saveMarket.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:13px;"
                + "-fx-font-weight:bold;-fx-background-radius:8;-fx-cursor:hand;");
            saveMarket.setOnAction(e -> {
                String newName   = marketNameField.getText().trim();
                String newWilaya = wilayaField.getText().trim();
                if (newName.isEmpty()) {
                    new Alert(Alert.AlertType.ERROR, "اسم السوق لا يمكن أن يكون فارغاً").showAndWait();
                    return;
                }
                // ✅ تحديث النموذج
                myMarket.name   = newName;
                myMarket.wilaya = newWilaya;
                // ✅ حفظ في Supabase + تحديث كل الأجهزة Real-time
                com.market.util.SupabaseSync.updateMarket(myMarket);
                // ✅ تحديث عنوان النافذة فوراً
                Stage stg = com.market.app.Navigator.getStage();
                if (stg != null) stg.setTitle(newName + " — مدير السوق");
                // ✅ تحديث الـ SharedData.currentMarket
                if (SharedData.currentMarket != null && SharedData.currentMarket.id.equals(myMarket.id)) {
                    SharedData.currentMarket.name   = newName;
                    SharedData.currentMarket.wilaya = newWilaya;
                }
                SharedData.notifyDataUpdated();
                ManagerNotifStore.add("🏪", "تحديث بيانات السوق",
                    "تم تحديث اسم السوق إلى: " + newName, "info");
                new Alert(Alert.AlertType.INFORMATION, "✅ تم حفظ بيانات السوق وسيتم تحديثها على كل الأجهزة!").showAndWait();
            });

            marketCard.getChildren().addAll(
                new VBox(5, styledLbl("🏪 اسم السوق", lStyle2), marketNameField),
                new VBox(5, styledLbl("📍 الولاية",   lStyle2), wilayaField),
                saveMarket
            );
        } else {
            marketCard.getChildren().add(styledLbl("لا توجد بيانات سوق مرتبطة", "-fx-text-fill:" + ThemeManager.TEXT2() + ";"));
        }

        // ══ معلومات الحساب ══
        VBox accCard = sectionCard("🧑 معلومات الحساب");

        Label roleLabel = new Label("مدير");
        roleLabel.setStyle("-fx-background-color:" + ACCENT + "22;-fx-text-fill:" + ACCENT
                        + ";-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:3 10;-fx-background-radius:20;");
        VBox avatarBox = new VBox(6, roleLabel);
        avatarBox.setAlignment(Pos.CENTER); avatarBox.setPadding(new Insets(0, 0, 8, 0));
        accCard.getChildren().add(avatarBox);

        TextField nameField = new TextField(Session.getName());
        nameField.setPrefHeight(38); nameField.setStyle(ThemeManager.fieldStyle());
        TextField userFieldDisplay = new TextField(uid);
        userFieldDisplay.setEditable(false);
        userFieldDisplay.setStyle(ThemeManager.fieldStyle() + "-fx-opacity:0.6;");

        Button saveAcc = new Button("💾 حفظ التغييرات");
        saveAcc.setPrefWidth(Double.MAX_VALUE); saveAcc.setPrefHeight(40);
        saveAcc.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:13px;"
                       + "-fx-font-weight:bold;-fx-background-radius:8;-fx-cursor:hand;");
        saveAcc.setOnAction(e -> {
            vm.updateManagerName(nameField.getText());
            new Alert(Alert.AlertType.INFORMATION, "✅ تم حفظ التغييرات!").showAndWait();
        });

        String lStyle = "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 8;";
        accCard.getChildren().addAll(
            new VBox(5, styledLbl("الاسم الكامل", lStyle), nameField),
            new VBox(5, styledLbl("اسم المستخدم", lStyle), userFieldDisplay),
            saveAcc
        );

        // ══ إعدادات النظام ══
        VBox sysCard = sectionCard("⚙ إعدادات النظام");
        Label stockLbl = styledLbl("📦 حد تنبيه المخزون المنخفض (صندوق):", lStyle);
        TextField stockField = new TextField(String.valueOf(SharedData.lowStockThreshold));
        stockField.setPrefHeight(38); stockField.setStyle(ThemeManager.fieldStyle());
        Button saveStock = new Button("💾 حفظ");
        saveStock.setStyle("-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-size:12px;"
                         + "-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:8 16;-fx-cursor:hand;");
        saveStock.setOnAction(e -> {
            try {
                int val = Integer.parseInt(stockField.getText().trim());
                if (val < 0) throw new NumberFormatException();
                vm.updateLowStockThreshold(val);
                new Alert(Alert.AlertType.INFORMATION, "✅ تم الحفظ!").showAndWait();
            } catch (Exception ex) { new Alert(Alert.AlertType.ERROR, "أدخل رقماً صحيحاً").showAndWait(); }
        });
        sysCard.getChildren().addAll(stockLbl, new HBox(8, stockField, saveStock));

        // ══ إعدادات إشعارات المدير ══
        VBox notifsCard = sectionCard("🔔 إعدادات الإشعارات");
        Label notifDesc = new Label("فعّل أو عطّل الإشعارات التي تريد تلقيها");
        notifDesc.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
        notifDesc.setWrapText(true);

        HBox rowJoinReq  = makeNotifSwitchRow("👤 إشعار عند طلب انضمام مستخدم جديد", uid, SharedData.NOTIF_JOIN_REQUEST);
        HBox rowNewProd  = makeNotifSwitchRow("📦 إشعار عند إضافة منتج جديد في النظام", uid, SharedData.NOTIF_NEW_PRODUCT_MANAGER);

        notifsCard.getChildren().addAll(notifDesc, new Separator(), rowJoinReq, rowNewProd);

        // ══ تسجيل الخروج ══
        Button logoutBtn = new Button("← تسجيل الخروج");
        logoutBtn.setPrefWidth(Double.MAX_VALUE); logoutBtn.setPrefHeight(42);
        logoutBtn.setStyle("-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;-fx-font-size:13px;"
                         + "-fx-font-weight:bold;-fx-background-radius:10;-fx-cursor:hand;"
                         + "-fx-border-color:#ff6b6b44;-fx-border-radius:10;-fx-border-width:1;");
        logoutBtn.setOnAction(e -> { Session.clear(); SelectionView.show(); });

        page.getChildren().addAll(titleRow, marketCard, accCard, sysCard, notifsCard, logoutBtn);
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
        row.getChildren().addAll(sw, lbl);
        return row;
    }

    // ══════════════════════════════════════════════════════════
    //  HELPERS
    // ══════════════════════════════════════════════════════════
    private static Label sectionTitle(String text) { Label l = new Label(text); l.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-padding:8 0 4 0;"); return l; }
    private static VBox kpiCardFull(String icon, String label, String value, String color, String change) {
        VBox c = new VBox(6); c.setPadding(new Insets(14, 16, 14, 16)); c.setStyle(ThemeManager.cardStyle()); HBox.setHgrow(c, Priority.ALWAYS);
        HBox top = new HBox(10); top.setAlignment(Pos.CENTER_RIGHT);
        Label il = new Label(icon); il.setStyle("-fx-font-size:16px;-fx-background-color:" + color + "22;-fx-padding:6;-fx-background-radius:6;");
        Label vl = new Label(value); vl.setStyle("-fx-font-size:17px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        top.getChildren().addAll(vl, il);
        Label ll = new Label(label); ll.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        c.getChildren().addAll(top, ll);
        if (!change.isEmpty()) {
            boolean up = change.startsWith("+");
            Label cl = new Label(change);
            cl.setStyle("-fx-font-size:12px;-fx-text-fill:" + (up ? "#00e5a0" : "#ff6b6b") + ";-fx-font-weight:bold;-fx-background-color:" + (up ? "#00e5a015" : "#ff6b6b15") + ";-fx-padding:2 8;-fx-background-radius:6;");
            c.getChildren().add(cl);
        }
        return c;
    }
    private static VBox kpiCardHealthFull(double health) { String color = health >= 80 ? "#00e5a0" : health >= 50 ? "#fb923c" : "#ff6b6b"; String emoji = health >= 80 ? "❤️" : health >= 50 ? "💛" : "🔴"; return kpiCardFull(emoji, "نسبة صحة السوق", String.format("%.1f%%", health), color, ""); }
    private static String pctChange(double y, double t) { if (y == 0) return ""; double d = (t - y) / y * 100; return String.format("%+.1f%%", d); }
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
    private static <T> TableColumn<T, String> col(String h, java.util.function.Function<T, String> fn) { TableColumn<T, String> c = new TableColumn<>(h); c.setCellValueFactory(r -> new SimpleStringProperty(fn.apply(r.getValue()))); c.setStyle("-fx-alignment:CENTER_RIGHT;"); c.setCellFactory(cc -> new TableCell<>() { @Override protected void updateItem(String v, boolean e) { super.updateItem(v, e); if (e || v == null) { setText(null); return; } setText(v); setAlignment(Pos.CENTER_RIGHT); setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-family:'" + ThemeManager.FONT + "';-fx-font-size:13px;"); } }); return c; }
    private static VBox sectionCard(String title) { VBox c = new VBox(12); c.setPadding(new Insets(16)); c.setStyle(ThemeManager.cardStyle()); Label t = new Label(title); t.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";"); c.getChildren().add(t); return c; }
    private static VBox card(Node n) { VBox c = new VBox(n); c.setStyle(ThemeManager.cardStyle() + "-fx-padding:4;"); VBox.setVgrow(c, Priority.ALWAYS); return c; }
    private static ToggleButton fBtn(String text, ToggleGroup tg) { ToggleButton tb = new ToggleButton(text); tb.setToggleGroup(tg); String base = "-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-background-radius:8;-fx-padding:5 12;-fx-cursor:hand;"; String active = "-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-weight:bold;-fx-background-radius:8;-fx-padding:5 12;-fx-cursor:hand;"; tb.setStyle(base); tb.selectedProperty().addListener((o, v, n) -> tb.setStyle(n ? active : base)); return tb; }
    private static ScrollPane scroll(VBox page) { ScrollPane s = new ScrollPane(page); s.setFitToWidth(true); s.setFitToHeight(true); s.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE); s.setStyle("-fx-background-color:" + ThemeManager.BG() + ";-fx-background:" + ThemeManager.BG() + ";"); return s; }
    private static Label styledLbl(String text, String style) { Label l = new Label(text); l.setStyle(style); return l; }
    private static HBox buildDetailRow(String label, String value) { HBox row = new HBox(); Label l = new Label(label); l.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;"); Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS); Label v = new Label(value); v.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;-fx-font-weight:bold;"); row.getChildren().addAll(l, sp, v); return row; }

    // ══════════════════════════════════════════════════════
    //  صفحة طلبات الانضمام
    // ══════════════════════════════════════════════════════
    private static ScrollPane joinRequestsPage() {
        VBox page = new VBox(20);
        page.setPadding(new Insets(28, 32, 28, 32));
        page.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── فلاتر الحالة + النوع ──
        ToggleGroup statusGroup = new ToggleGroup();
        ToggleButton allBtn      = joinFilterBtn("الكل",            statusGroup);
        ToggleButton pendingBtn  = joinFilterBtn("⏳ انتظار",        statusGroup);
        ToggleButton approvedBtn = joinFilterBtn("✅ مقبول",         statusGroup);
        ToggleButton rejectedBtn = joinFilterBtn("❌ مرفوض",        statusGroup);
        allBtn.setSelected(true);

        ToggleGroup roleGroup = new ToggleGroup();
        ToggleButton allRoleBtn = joinFilterBtn("الكل",         roleGroup);
        ToggleButton wsBtn      = joinFilterBtn("🏪 جملة",      roleGroup);
        ToggleButton drvBtn     = joinFilterBtn("🚚 ناقل",      roleGroup);
        allRoleBtn.setSelected(true);

        // شريط البحث
        TextField searchField = new TextField();
        searchField.setPromptText("🔍 ابحث...");
        searchField.setPrefWidth(180); searchField.setPrefHeight(36);
        searchField.setStyle(ThemeManager.fieldStyle());

        // ── رأس الصفحة: العنوان يسار، البحث + فلاتر يمين ──
        HBox pageHeader = new HBox(12);
        pageHeader.setAlignment(Pos.CENTER_RIGHT);

        StackPane iconCircle = new StackPane();
        Circle ic = new Circle(24); ic.setFill(Color.web(ACCENT + "18")); ic.setStroke(Color.web(ACCENT + "55")); ic.setStrokeWidth(1.5);
        iconCircle.getChildren().addAll(ic, IkonHelper.icon("fas-user-clock", 18, ACCENT));
        VBox titleBox = new VBox(3);
        Label title = new Label("طلبات الانضمام");
        title.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label subtitle = new Label("راجع وقبل أو ارفض طلبات الانضمام للسوق");
        subtitle.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        titleBox.getChildren().addAll(title, subtitle);

        Region hSpacer = new Region(); HBox.setHgrow(hSpacer, Priority.ALWAYS);

        // فاصل عمودي بين فلتر الحالة والنوع
        Label sep = new Label("|"); sep.setStyle("-fx-text-fill:" + ThemeManager.BORDER() + ";-fx-padding:0 4;");

        // صف الفلاتر + بحث كله على اليمين
        HBox rightControls = new HBox(8);
        rightControls.setAlignment(Pos.CENTER_RIGHT);
        rightControls.getChildren().addAll(
            searchField, sep,
            allBtn, pendingBtn, approvedBtn, rejectedBtn,
            new Label("|") {{ setStyle("-fx-text-fill:" + ThemeManager.BORDER() + ";-fx-padding:0 4;"); }},
            allRoleBtn, wsBtn, drvBtn
        );

        pageHeader.getChildren().addAll(iconCircle, titleBox, hSpacer, rightControls);
        page.getChildren().add(pageHeader);

        // ── إحصائيات سريعة ──
        com.market.model.Market myMarket = com.market.model.Market.findByManager(Session.get().username);
        String myMarketId = myMarket != null ? myMarket.id : "";

        long pendingCount  = com.market.model.UserAccount.DB.stream()
            .filter(u -> "pending".equals(u.joinStatus) && myMarketId.equals(u.joinMarketId)).count();
        long approvedCount = com.market.model.UserAccount.DB.stream()
            .filter(u -> "approved".equals(u.joinStatus) && myMarketId.equals(u.joinMarketId)).count();
        long rejectedCount = com.market.model.UserAccount.DB.stream()
            .filter(u -> "rejected".equals(u.joinStatus) && myMarketId.equals(u.joinMarketId)).count();

        HBox statsRow = new HBox(16);
        statsRow.getChildren().addAll(
            buildJoinStatCard("⏳", "قيد الانتظار", pendingCount, "#fb923c"),
            buildJoinStatCard("✅", "مقبول",         approvedCount, ACCENT),
            buildJoinStatCard("❌", "مرفوض",         rejectedCount, "#ff6b6b")
        );
        page.getChildren().add(statsRow);

        // ── قائمة الطلبات ─────────────────────────────
        VBox requestsList = new VBox(12);
        page.getChildren().add(requestsList);

        // Debounce للبحث
        javafx.animation.PauseTransition searchDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(250));

        Runnable refreshList = () -> {
            requestsList.getChildren().clear();
            String statusFilter = statusGroup.getSelectedToggle() == null ? "الكل"
                : ((ToggleButton) statusGroup.getSelectedToggle()).getText();
            String roleFilter = roleGroup.getSelectedToggle() == null ? "الكل"
                : ((ToggleButton) roleGroup.getSelectedToggle()).getText();
            String searchKw = searchField.getText().trim().toLowerCase();

            List<com.market.model.UserAccount> requests = com.market.model.UserAccount.DB.stream()
                .filter(u -> (u.role.equals("wholesaler") || u.role.equals("driver"))
                          && !u.joinStatus.isEmpty()
                          && myMarketId.equals(u.joinMarketId))
                .filter(u -> {
                    if (statusFilter.contains("انتظار")) return "pending".equals(u.joinStatus);
                    if (statusFilter.contains("مقبول"))        return "approved".equals(u.joinStatus);
                    if (statusFilter.contains("مرفوض"))        return "rejected".equals(u.joinStatus);
                    return true; // الكل
                })
                .filter(u -> {
                    if (roleFilter.contains("جملة")) return "wholesaler".equals(u.role);
                    if (roleFilter.contains("ناقل"))  return "driver".equals(u.role);
                    return true; // الكل
                })
                .filter(u -> searchKw.isEmpty()
                          || u.fullName.toLowerCase().contains(searchKw)
                          || u.username.toLowerCase().contains(searchKw)
                          || u.phone.contains(searchKw))
                .sorted((a, b) -> {
                    if (a.joinRequestedAt == null && b.joinRequestedAt == null) return 0;
                    if (a.joinRequestedAt == null) return 1;
                    if (b.joinRequestedAt == null) return -1;
                    return b.joinRequestedAt.compareTo(a.joinRequestedAt);
                })
                .collect(java.util.stream.Collectors.toList());

            if (requests.isEmpty()) {
                VBox emptyBox = new VBox(12); emptyBox.setAlignment(Pos.CENTER); emptyBox.setPadding(new Insets(50));
                Label emptyIcon = new Label("📭"); emptyIcon.setStyle("-fx-font-size:40px;");
                Label emptyMsg  = new Label(searchKw.isEmpty() ? "لا توجد طلبات في هذا القسم" : "لا نتائج لـ \"" + searchField.getText().trim() + "\"");
                emptyMsg.setStyle("-fx-font-size:14px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
                emptyBox.getChildren().addAll(emptyIcon, emptyMsg);
                requestsList.getChildren().add(emptyBox);
                return;
            }

            Label resultCount = new Label("النتائج: " + requests.size() + " طلب");
            resultCount.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
            requestsList.getChildren().add(resultCount);

            for (com.market.model.UserAccount u : requests) {
                HBox card = buildJoinRequestCard(u, myMarket, () -> showFromSidebar("طلبات الانضمام"));
                requestsList.getChildren().add(card);
            }
        };

        statusGroup.selectedToggleProperty().addListener((obs, o, n) -> refreshList.run());
        roleGroup.selectedToggleProperty().addListener((obs, o, n) -> refreshList.run());
        searchField.textProperty().addListener((obs, o, n) -> {
            searchDebounce.setOnFinished(e -> refreshList.run());
            searchDebounce.playFromStart();
        });
        refreshList.run();

        // ✅ إصلاح Realtime: تحديث القائمة فوراً عند وصول مستخدم جديد أو تغيير joinStatus
        Runnable joinDataListener = () -> javafx.application.Platform.runLater(refreshList);
        SharedData.addDataUpdateListener(joinDataListener);
        // تنظيف المستمع عند مغادرة الصفحة
        page.sceneProperty().addListener((obs2, oldS, newS) -> {
            if (newS == null) SharedData.removeDataUpdateListener(joinDataListener);
        });

        ScrollPane sp = new ScrollPane(page);
        sp.setFitToWidth(true);
        sp.setStyle("-fx-background-color:" + ThemeManager.BG() + ";-fx-background:" + ThemeManager.BG() + ";");
        return sp;
    }

    /** بطاقة إحصائية لطلبات الانضمام */
    private static HBox buildJoinStatCard(String emoji, String label, long count, String color) {
        HBox card = new HBox(12);
        card.setAlignment(Pos.CENTER_RIGHT);
        card.setPadding(new Insets(16, 20, 16, 20));
        card.setStyle(
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-background-radius:14;" +
            "-fx-border-color:" + color + "44;" +
            "-fx-border-radius:14;-fx-border-width:1.5;"
        );
        HBox.setHgrow(card, Priority.ALWAYS);
        Label emojiLbl = new Label(emoji); emojiLbl.setStyle("-fx-font-size:24px;");
        VBox texts = new VBox(3);
        Label countLbl = new Label(String.valueOf(count));
        countLbl.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:" + color + ";");
        Label labelLbl = new Label(label);
        labelLbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        texts.getChildren().addAll(countLbl, labelLbl);
        card.getChildren().addAll(emojiLbl, texts);
        return card;
    }

    /** زر فلتر الانضمام */
    private static ToggleButton joinFilterBtn(String text, ToggleGroup tg) {
        ToggleButton tb = new ToggleButton(text);
        tb.setToggleGroup(tg);
        String base   = "-fx-background-color:" + ThemeManager.BG3() + ";-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-background-radius:20;-fx-padding:6 16;-fx-cursor:hand;-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:20;-fx-border-width:1;";
        String active = "-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;-fx-font-weight:bold;-fx-background-radius:20;-fx-padding:6 16;-fx-cursor:hand;";
        tb.setStyle(base);
        tb.selectedProperty().addListener((o, v, n) -> tb.setStyle(n ? active : base));
        return tb;
    }

    /** بطاقة طلب انضمام واحد */
    private static HBox buildJoinRequestCard(com.market.model.UserAccount u, com.market.model.Market myMarket, Runnable onAction) {
        HBox card = new HBox(16);
        card.setAlignment(Pos.CENTER_RIGHT);
        card.setPadding(new Insets(16, 20, 16, 20));

        String statusColor = switch(u.joinStatus) {
            case "pending"  -> "#fb923c";
            case "approved" -> ACCENT;
            case "rejected" -> "#ff6b6b";
            default         -> ThemeManager.TEXT2();
        };
        card.setStyle(
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-background-radius:14;" +
            "-fx-border-color:" + statusColor + "44;" +
            "-fx-border-radius:14;-fx-border-width:1.5;"
        );

        // أيقونة الدور
        StackPane roleIcon = new StackPane();
        Circle rc = new Circle(22); rc.setFill(Color.web(statusColor + "20")); rc.setStroke(Color.web(statusColor + "55")); rc.setStrokeWidth(1.5);
        String ikonCode = u.role.equals("wholesaler") ? "fas-store-alt" : "fas-truck-moving";
        roleIcon.getChildren().addAll(rc, IkonHelper.icon(ikonCode, 16, statusColor));

        // معلومات المستخدم (اسم + هاتف + اسم مستخدم)
        VBox info = new VBox(5);
        HBox.setHgrow(info, Priority.ALWAYS);
        Label nameLbl = new Label(u.fullName);
        nameLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        HBox detailRow = new HBox(20);
        detailRow.setAlignment(Pos.CENTER_RIGHT);
        Label phoneLbl = new Label("📞 " + (u.phone.isEmpty() ? "—" : u.phone));
        phoneLbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        Label userLbl  = new Label("🔑 " + u.username);
        userLbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        detailRow.getChildren().addAll(phoneLbl, userLbl);
        info.getChildren().addAll(nameLbl, detailRow);

        // عمود النوع + الحالة على اليمين
        VBox rightCol = new VBox(8);
        rightCol.setAlignment(Pos.CENTER_RIGHT);

        // Badge النوع
        Label roleBadge = new Label("👤 " + u.roleAr());
        roleBadge.setStyle(
            "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT2() + ";" +
            "-fx-background-color:" + ThemeManager.BG3() + ";" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-radius:20;-fx-background-radius:20;" +
            "-fx-border-width:1;-fx-padding:4 12;"
        );

        // Badge الحالة
        Label statusBadge = new Label(u.joinStatusAr());
        statusBadge.setStyle(
            "-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:" + statusColor + ";" +
            "-fx-background-color:" + statusColor + "18;" +
            "-fx-border-color:" + statusColor + "44;" +
            "-fx-border-radius:20;-fx-background-radius:20;" +
            "-fx-border-width:1;-fx-padding:4 14;"
        );
        rightCol.getChildren().addAll(roleBadge, statusBadge);

        // أزرار القبول / الرفض (فقط للطلبات المعلقة)
        HBox actionBtns = new HBox(10);
        actionBtns.setAlignment(Pos.CENTER);
        if ("pending".equals(u.joinStatus) && myMarket != null) {
            Button approveBtn = new Button("✅ قبول");
            approveBtn.setCursor(javafx.scene.Cursor.HAND);
            approveBtn.setStyle(
                "-fx-background-color:" + ACCENT + ";-fx-text-fill:#0f1117;" +
                "-fx-font-size:12px;-fx-font-weight:bold;" +
                "-fx-background-radius:10;-fx-padding:7 16;-fx-cursor:hand;"
            );
            approveBtn.setOnAction(e -> {
                u.joinStatus   = "approved";
                u.marketId     = myMarket.id;
                SupabaseSync.approveUserJoin(u);
                onAction.run();
            });

            Button rejectBtn = new Button("❌ رفض");
            rejectBtn.setCursor(javafx.scene.Cursor.HAND);
            rejectBtn.setStyle(
                "-fx-background-color:#ff6b6b22;-fx-text-fill:#ff6b6b;" +
                "-fx-border-color:#ff6b6b55;-fx-border-radius:10;-fx-background-radius:10;" +
                "-fx-font-size:12px;-fx-font-weight:bold;" +
                "-fx-border-width:1;-fx-padding:7 16;-fx-cursor:hand;"
            );
            rejectBtn.setOnAction(e -> {
                u.joinStatus = "rejected";
                SupabaseSync.rejectUserJoin(u);
                onAction.run();
            });

            actionBtns.getChildren().addAll(approveBtn, rejectBtn);
        }

        card.getChildren().addAll(roleIcon, info, rightCol, actionBtns);
        return card;
    }
}