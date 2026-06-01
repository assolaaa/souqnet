package com.market.view;

import com.market.app.Navigator;
import com.market.util.Session;
import com.market.util.ThemeManager;
import com.market.viewmodel.DriverViewModel;
import javafx.geometry.NodeOrientation;
import javafx.scene.Scene;
import javafx.scene.layout.*;
import javafx.stage.Stage;

/**
 * DriverView — نقطة الدخول لواجهة الناقل
 */
public class DriverView {

    public static StackPane content;
    public static DriverViewModel vm;

    /** الصفحة الحالية المعروضة */
    private static String currentPage = "فواتيري";

    public static void show() {
        Stage stage = Navigator.getStage();
        stage.setTitle("SouqNet - ناقل البضائع");

        vm = new DriverViewModel();

        content = new StackPane();
        content.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        SidebarBuilder.MenuItem[] menu = {
            new SidebarBuilder.MenuItem("fas-file-invoice", "فواتيري"),
            new SidebarBuilder.MenuItem("fas-store-alt",    "تجار الجملة"),
            new SidebarBuilder.MenuItem("fas-chart-bar",    "التقارير"),
            new SidebarBuilder.MenuItem("fas-cog",          "الإعدادات"),
        };

        // مسح المستمعين القديمين لتجنب التراكم عند إعادة الدخول
        SidebarBuilder.clearThemeListeners();

        BorderPane root = SidebarBuilder.build(
            "#fb923c", menu,
            label -> showPage(label),
            stage, content,
            Session.getName(), "ناقل البضائع",
            () -> { /* يُعالَج داخل SidebarBuilder.buildThemeBtn */ },
            () -> { Session.clear(); SelectionView.show(); }
        );

        showPage("فواتيري");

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
            case "فواتيري"      -> content.getChildren().setAll(DriverPages.invoicesPage());
            case "تجار الجملة"  -> content.getChildren().setAll(DriverPages.wholesalersPage());
            case "التقارير"     -> content.getChildren().setAll(DriverPages.reportsPage());
            case "الإعدادات"   -> content.getChildren().setAll(DriverPages.settingsPage());
        }
    }
}
