package com.market.view;

import com.market.app.Navigator;
import com.market.util.Session;
import com.market.util.SharedData;
import com.market.util.ThemeManager;
import com.market.viewmodel.WholesalerViewModel;
import javafx.geometry.NodeOrientation;
import javafx.scene.Scene;
import javafx.scene.layout.*;
import javafx.stage.Stage;

/**
 * WholesalerView — نقطة الدخول لواجهة تاجر الجملة
 * مسؤوليتها: بناء الـ Scene فقط، التنقل بين الصفحات.
 * كل المنطق في WholesalerViewModel.
 */
public class WholesalerView {

    public static StackPane content;

    /** ViewModel مشترك لكل صفحات تاجر الجملة */
    public static WholesalerViewModel vm;

    /** الصفحة الحالية المعروضة */
    private static String currentPage = "لوحة التحكم";

    // ✅ إصلاح: نحتفظ بمرجع للمستمعين حتى نتمكن من إزالتهم عند تسجيل الخروج
    private static Runnable _orderListener;
    private static Runnable _shipmentListener;

    public static void show() {
        Stage stage = Navigator.getStage();
        stage.setTitle("SouqNet - تاجر الجملة");

        // إنشاء ViewModel جديد لكل جلسة
        vm = new WholesalerViewModel();

        content = new StackPane();
        content.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        SidebarBuilder.MenuItem[] menu = {
            new SidebarBuilder.MenuItem("fas-chart-line", "لوحة التحكم"),
            new SidebarBuilder.MenuItem("fas-box-open",   "المنتجات"),
            new SidebarBuilder.MenuItem("fas-warehouse",  "المخزون"),
            new SidebarBuilder.MenuItem("fas-truck",      "الشحنات"),
            new SidebarBuilder.MenuItem("fas-file-invoice","الفواتير"),
            new SidebarBuilder.MenuItem("fas-clipboard-list","جميع الطلبات"),
            new SidebarBuilder.MenuItem("fas-chart-bar",  "التقارير"),
            new SidebarBuilder.MenuItem("fas-cog",        "الإعدادات"),
        };

        // مسح المستمعين القديمين لتجنب التراكم عند إعادة الدخول
        SidebarBuilder.clearThemeListeners();

        // ✅ إصلاح: إزالة المستمعين القديمين عند إعادة الدخول
        if (_orderListener != null)    SharedData.removeOrderUpdateListener(_orderListener);
        if (_shipmentListener != null) SharedData.removeShipmentUpdateListener(_shipmentListener);

        BorderPane root = SidebarBuilder.build(
            "#4d9fff", menu,
            label -> showPage(label),
            stage, content,
            Session.getName(), "تاجر الجملة",
            () -> { /* يُعالَج داخل SidebarBuilder.buildThemeBtn */ },
            () -> {
                // ✅ تنظيف المستمعين عند تسجيل الخروج
                if (_orderListener != null)    SharedData.removeOrderUpdateListener(_orderListener);
                if (_shipmentListener != null) SharedData.removeShipmentUpdateListener(_shipmentListener);
                vm.stopStockCheckTimer();
                Session.clear();
                com.market.view.SelectionView.show();
            });

        // تسجيل مستمع تغيير الثيم — يعيد تحميل الصفحة الحالية في مكانها
        Runnable themeListener = () -> showPage(currentPage);
        SidebarBuilder.addThemeListener(themeListener);

        // ✅ إصلاح جذري: تحديث لوحة التحكم فورياً عند وصول طلبات أو شحنات جديدة
        // يضمن تحديث بطاقات KPI (مستحقات الناقلين، طلبات تنتظر، مستحقات) بدون تدخل المستخدم
        _orderListener = () -> javafx.application.Platform.runLater(() -> {
            if ("لوحة التحكم".equals(currentPage)) showPage("لوحة التحكم");
        });
        _shipmentListener = () -> javafx.application.Platform.runLater(() -> {
            if ("لوحة التحكم".equals(currentPage)) showPage("لوحة التحكم");
        });
        SharedData.addOrderUpdateListener(_orderListener);
        SharedData.addShipmentUpdateListener(_shipmentListener);

        Scene scene = new Scene(root);
        scene.setFill(javafx.scene.paint.Color.web(com.market.util.ThemeManager.BG()));
        root.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        root.prefWidthProperty().bind(scene.widthProperty());
        root.prefHeightProperty().bind(scene.heightProperty());
        ThemeManager.applyCSS(scene);
        stage.setScene(scene);
        stage.show();
    }

    public static void showPage(String name) {
        if (content == null) return;
        currentPage = name;
        switch (name) {
            case "لوحة التحكم"  -> content.getChildren().setAll(WholesalerPages.dashboardPage(vm));
            case "المنتجات"     -> content.getChildren().setAll(WholesalerPages.productsPage(vm));
            case "المخزون"      -> content.getChildren().setAll(WholesalerPages.inventoryPage(vm));
            case "الشحنات"      -> content.getChildren().setAll(WholesalerPages.shipmentsPage(vm));
            case "الفواتير"     -> content.getChildren().setAll(WholesalerInvoicePages.invoicesPage(vm));
            case "جميع الطلبات" -> content.getChildren().setAll(WholesalerInvoicePages.ordersPage(vm));
            case "التقارير"     -> content.getChildren().setAll(WholesalerReportPages.reportsPage(vm));
            case "الإعدادات"    -> content.getChildren().setAll(WholesalerReportPages.settingsPage(vm));
        }
    }
}
