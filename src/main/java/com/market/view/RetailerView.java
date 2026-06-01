package com.market.view;

import com.market.app.Navigator;
import com.market.util.Session;
import com.market.util.SharedData;
import com.market.util.ThemeManager;
import com.market.viewmodel.RetailerViewModel;
import javafx.geometry.NodeOrientation;
import javafx.scene.Scene;
import javafx.scene.layout.*;
import javafx.stage.Stage;

/**
 * RetailerView — نقطة الدخول لواجهة تاجر التجزئة
 */
public class RetailerView {

    public static StackPane content;
    public static RetailerViewModel vm;

    /** الصفحة الحالية المعروضة */
    private static String currentPage = "تصفح المنتجات";

    public static void show() {
        Stage stage = Navigator.getStage();

        // إذا لم يختر تاجر التجزئة سوقاً بعد، وجّهه لاختيار السوق
        if (Session.get() != null && "retailer".equals(Session.get().role)
            && (SharedData.currentMarket == null)) {
            MarketSelectionView.show();
            return;
        }

        stage.setTitle("SouqNet - تاجر التجزئة");

        vm = new RetailerViewModel();

        content = new StackPane();
        content.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        SidebarBuilder.MenuItem[] menu = {
            new SidebarBuilder.MenuItem("fas-th-large",      "تصفح المنتجات"),
            new SidebarBuilder.MenuItem("fas-file-invoice",  "فواتيري"),
            new SidebarBuilder.MenuItem("fas-clipboard-list","طلباتي"),
            new SidebarBuilder.MenuItem("fas-chart-bar",     "تقاريري"),
            new SidebarBuilder.MenuItem("fas-cog",           "الإعدادات"),
        };

        // مسح المستمعين القديمين لتجنب التراكم عند إعادة الدخول
        SidebarBuilder.clearThemeListeners();

        BorderPane root = SidebarBuilder.build(
            "#a78bfa", menu,
            label -> showPage(label),
            stage, content,
            Session.getName(), "تاجر التجزئة",
            () -> { /* يُعالَج داخل SidebarBuilder.buildThemeBtn */ },
            () -> { Session.clear(); SelectionView.show(); }
        );

        showPage("تصفح المنتجات");

        // تسجيل مستمع تغيير الثيم — يعيد تحميل الصفحة الحالية في مكانها
        Runnable themeListener = () -> showPage(currentPage);
        SidebarBuilder.addThemeListener(themeListener);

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
            case "تصفح المنتجات" -> content.getChildren().setAll(RetailerPages.browsePage());
            case "فواتيري"       -> content.getChildren().setAll(RetailerPages.dashboardPage());
            case "طلباتي"        -> content.getChildren().setAll(RetailerPages.myOrdersTrackPage());
            case "تقاريري"       -> content.getChildren().setAll(RetailerPages.reportsPage());
            case "الإعدادات"    -> content.getChildren().setAll(RetailerPages.settingsPage());
        }
    }
}
