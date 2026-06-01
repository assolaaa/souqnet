package com.market.view;

import com.market.util.IkonHelper;
import com.market.util.NotificationManager;
import com.market.util.Session;
import com.market.util.ThemeManager;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.Cursor;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.stage.Stage;
import javafx.scene.Scene;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.function.Consumer;

public class SidebarBuilder {

    public record MenuItem(String icon, String label) {}

    // مراجع ثابتة لتحديث الـ Shell عند تغيير الثيم
    private static BorderPane currentRoot;
    private static HBox       currentTopbar;
    private static VBox       currentSidebar;
    private static StackPane  currentContent;

    // ══════════════════════════════════════════════════════════
    //  البناء الرئيسي
    // ══════════════════════════════════════════════════════════
    public static BorderPane build(
            String accent, MenuItem[] items, Consumer<String> onSelect,
            Stage stage, StackPane content,
            String userName, String userRole,
            Runnable onTheme, Runnable onLogout) {

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        root.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);

        boolean[] expanded = {false};
        VBox sidebar = buildSidebar(accent, items, onSelect, onLogout, root, expanded);
        HBox topbar  = buildTopbar(accent, userName, stage, sidebar, items, onSelect, onLogout, root, expanded);

        root.setRight(sidebar);
        root.setTop(topbar);
        root.setCenter(content);

        content.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        content.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        content.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        currentRoot    = root;
        currentTopbar  = topbar;
        currentSidebar = sidebar;
        currentContent = content;

        onSelect.accept(items[0].label());
        return root;
    }

    /** تحديث ألوان Shell بعد تغيير الثيم */
    private static void refreshShell() {
        if (currentRoot    != null) currentRoot.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        if (currentTopbar  != null) currentTopbar.setStyle(ThemeManager.topbarStyle());
        if (currentSidebar != null) currentSidebar.setStyle(sidebarStyle());
        if (currentContent != null) currentContent.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
    }

    // ══════════════════════════════════════════════════════════
    //  Topbar — بدون حقل بحث
    // ══════════════════════════════════════════════════════════
    private static HBox buildTopbar(String accent, String userName,
                                     Stage stage, VBox sidebar, MenuItem[] items,
                                     Consumer<String> onSelect, Runnable onLogout,
                                     BorderPane root, boolean[] expanded) {
        HBox bar = new HBox(12);
        bar.setPadding(new Insets(10, 16, 10, 16));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle(ThemeManager.topbarStyle());
        bar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        com.market.model.Market mkt = com.market.util.SharedData.currentMarket;
        if (mkt != null) {
            Label mktBadge = new Label("🏪 " + mkt.name);
            mktBadge.setStyle("-fx-background-color:" + accent + "18;-fx-text-fill:" + accent + ";"
                            + "-fx-font-size:12px;-fx-font-weight:bold;"
                            + "-fx-padding:4 12;-fx-background-radius:20;"
                            + "-fx-border-color:" + accent + "44;-fx-border-radius:20;-fx-border-width:1;");
            bar.getChildren().add(mktBadge);
        }

        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);

        StackPane notifBtn  = buildNotifBtn(stage, accent);
        StackPane avatarBtn = buildAvatarBtn(userName, accent, stage);
        StackPane themeBtn  = buildThemeBtn(stage, accent);

        bar.getChildren().addAll(spacer, themeBtn, notifBtn, avatarBtn);
        return bar;
    }

    // ── الإشعارات ─────────────────────────────────────────
    /** جرس الإشعارات كـ Label بـ Unicode مباشر — يتجاوب مع الثيم */
    private static Label makeBellLabel(String color) {
        Label bell = new Label("\uD83D\uDD14");
        bell.setStyle("-fx-font-size:15px;-fx-text-fill:" + color + ";-fx-padding:0;");
        return bell;
    }

    private static StackPane buildNotifBtn(Stage stage, String accent) {
        String curUser = Session.get() != null ? Session.get().username : "";
        long unread = NotificationManager.unreadCountForUser(curUser);

        Label[] bellRef = { makeBellLabel(ThemeManager.TEXT1()) };

        Label badge = new Label(unread > 9 ? "9+" : (unread > 0 ? String.valueOf(unread) : ""));
        badge.setStyle("-fx-background-color:#ff4444;-fx-text-fill:white;-fx-font-size:10px;"
                     + "-fx-font-weight:bold;-fx-padding:1 4;-fx-background-radius:10;"
                     + "-fx-min-width:16;-fx-alignment:center;");
        badge.setVisible(unread > 0);

        StackPane sp = new StackPane(bellRef[0], badge);
        StackPane.setAlignment(bellRef[0], Pos.CENTER);
        StackPane.setAlignment(badge, Pos.TOP_RIGHT);
        sp.setCursor(Cursor.HAND); sp.setPrefSize(36, 34);
        String[] nStyle = { "-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:10;"
                  + "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;" };
        String hStyle  = "-fx-background-color:" + accent + "22;-fx-background-radius:10;"
                  + "-fx-border-color:" + accent + "55;-fx-border-radius:10;-fx-border-width:1;";
        sp.setStyle(nStyle[0]);
        sp.setOnMouseClicked(e -> NotificationPanel.show(stage, sp, badge));
        sp.setOnMouseEntered(e -> sp.setStyle(hStyle));
        sp.setOnMouseExited(e  -> sp.setStyle(nStyle[0]));

        // ── مستمع فوري: يُحدَّث الـ badge فور وصول أي إشعار جديد ──
        Runnable badgeUpdater = () -> {
            long cnt = NotificationManager.unreadCountForUser(curUser);
            badge.setText(cnt > 9 ? "9+" : String.valueOf(cnt));
            badge.setVisible(cnt > 0);
            javafx.animation.ScaleTransition pulse = new javafx.animation.ScaleTransition(
                javafx.util.Duration.millis(180), badge);
            pulse.setFromX(1.0); pulse.setFromY(1.0);
            pulse.setToX(1.4);   pulse.setToY(1.4);
            pulse.setAutoReverse(true); pulse.setCycleCount(2);
            pulse.play();
        };
        NotificationManager.addListener(curUser, badgeUpdater);

        // ── تحديث لون الجرس وخلفية الزر عند تغيير الثيم ──
        Runnable bellThemeUpdater = () -> {
            Label newBell = makeBellLabel(ThemeManager.TEXT1());
            bellRef[0] = newBell;
            sp.getChildren().set(0, newBell);
            StackPane.setAlignment(newBell, Pos.CENTER);
            nStyle[0] = "-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:10;"
                    + "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-radius:10;-fx-border-width:1;";
            sp.setStyle(nStyle[0]);
        };
        SidebarBuilder.addThemeListener(bellThemeUpdater);

        // ── تنظيف المستمعين عند إغلاق النافذة ──
        stage.setOnHiding(e -> {
            NotificationManager.removeListener(curUser, badgeUpdater);
            SidebarBuilder.removeThemeListener(bellThemeUpdater);
        });

        return sp;
    }

    // ── أيقونة المستخدم ───────────────────────────────────
    private static StackPane buildAvatarBtn(String userName, String accent, Stage stage) {
        Circle c = new Circle(15);
        c.setFill(Color.web(accent + "22"));
        c.setStroke(Color.web(accent));
        c.setStrokeWidth(1.5);
        Label l = new Label(userName.length() > 0 ? String.valueOf(userName.charAt(0)).toUpperCase() : "U");
        l.setStyle("-fx-text-fill:" + accent + ";-fx-font-size:12px;-fx-font-weight:bold;");
        StackPane sp = new StackPane(c, l);
        sp.setCursor(Cursor.HAND); sp.setPrefSize(36, 34);
        sp.setOnMouseClicked(e -> UserInfoPanel.show(stage, sp, accent));
        return sp;
    }

    // ══════════════════════════════════════════════════════════
    //  Sidebar
    // ══════════════════════════════════════════════════════════
    private static VBox buildSidebar(String accent, MenuItem[] items, Consumer<String> onSelect,
                                      Runnable onLogout, BorderPane root, boolean[] expanded) {
        VBox sidebar = new VBox(2);
        sidebar.setStyle(sidebarStyle());
        sidebar.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        renderSidebar(sidebar, accent, items, onSelect, onLogout, root, expanded, null);

        Timeline[] anim = {null};
        sidebar.setOnMouseEntered(e -> {
            if (expanded[0]) return;
            expanded[0] = true;
            renderSidebar(sidebar, accent, items, onSelect, onLogout, root, expanded, null);
            setLabelsOpacity(sidebar, 0.0);
            if (anim[0] != null) anim[0].stop();
            Timeline tl = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(sidebar.prefWidthProperty(), 64.0)),
                new KeyFrame(Duration.millis(220), new KeyValue(sidebar.prefWidthProperty(), 220.0, Interpolator.EASE_BOTH))
            );
            tl.setOnFinished(ev -> fadeLabels(sidebar, 0.0, 1.0, 120));
            anim[0] = tl; tl.play();
        });
        sidebar.setOnMouseExited(e -> {
            if (!expanded[0]) return;
            setLabelsOpacity(sidebar, 0.0);
            expanded[0] = false;
            if (anim[0] != null) anim[0].stop();
            Timeline tl = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(sidebar.prefWidthProperty(), 220.0)),
                new KeyFrame(Duration.millis(180), new KeyValue(sidebar.prefWidthProperty(), 64.0, Interpolator.EASE_BOTH))
            );
            tl.setOnFinished(ev -> renderSidebar(sidebar, accent, items, onSelect, onLogout, root, expanded, null));
            anim[0] = tl; tl.play();
        });
        return sidebar;
    }

    private static void setLabelsOpacity(VBox sidebar, double opacity) {
        sidebar.getChildren().forEach(node -> {
            if (node instanceof VBox vb)
                vb.getChildren().forEach(child -> {
                    if (child instanceof Button btn && btn.getGraphic() instanceof HBox hbox)
                        hbox.getChildren().stream().filter(n -> n instanceof Label).forEach(n -> n.setOpacity(opacity));
                });
        });
    }

    private static void fadeLabels(VBox sidebar, double from, double to, int ms) {
        sidebar.getChildren().forEach(node -> {
            if (node instanceof VBox vb)
                vb.getChildren().forEach(child -> {
                    if (child instanceof Button btn && btn.getGraphic() instanceof HBox hbox)
                        hbox.getChildren().stream().filter(n -> n instanceof Label).forEach(n -> {
                            FadeTransition ft = new FadeTransition(Duration.millis(ms), n);
                            ft.setFromValue(from); ft.setToValue(to); ft.play();
                        });
                });
        });
    }

    static void renderSidebar(VBox sidebar, String accent, MenuItem[] items,
                               Consumer<String> onSelect, Runnable onLogout,
                               BorderPane root, boolean[] expanded, String activeLabel) {
        sidebar.getChildren().clear();
        sidebar.setStyle(sidebarStyle());
        boolean open = expanded[0];
        double w = open ? 220 : 64;
        sidebar.setPrefWidth(w); sidebar.setMinWidth(w); sidebar.setMaxWidth(w);

        VBox navItems = new VBox(2);
        navItems.setPadding(new Insets(12, 6, 12, 6));
        VBox.setVgrow(navItems, Priority.ALWAYS);
        Button[] navBtns = new Button[items.length];

        for (int i = 0; i < items.length; i++) {
            MenuItem item = items[i];
            boolean isActive = activeLabel != null && item.label().equals(activeLabel);
            Button btn = buildNavBtn(item.icon(), item.label(), accent, isActive, open);
            final String lbl = item.label();
            btn.setOnAction(e -> {
                for (Button b : navBtns) if (b != null) resetNavBtn(b, accent, open);
                activateNavBtn(btn, accent, open);
                onSelect.accept(lbl);
            });
            navBtns[i] = btn;
            navItems.getChildren().add(btn);
        }

        Region spacer = new Region(); VBox.setVgrow(spacer, Priority.ALWAYS);
        Button logoutBtn = buildLogoutBtn(open);
        logoutBtn.setOnAction(e -> onLogout.run());
        Tooltip.install(logoutBtn, new Tooltip("تسجيل الخروج"));
        VBox bottom = new VBox(6, logoutBtn);
        bottom.setPadding(new Insets(6, 8, 14, 8));
        sidebar.getChildren().addAll(navItems, spacer, bottom);
    }

    private static Button buildNavBtn(String iconCode, String label, String accent, boolean active, boolean open) {
        String iconColor = active ? accent : ThemeManager.TEXT2();
        FontIcon fi = IkonHelper.icon(iconCode, 16, iconColor);
        Button btn = new Button();
        btn.setMaxWidth(Double.MAX_VALUE);
        if (open) {
            Label lbl = new Label(label);
            lbl.setStyle("-fx-font-size:13px;-fx-font-weight:" + (active ? "bold" : "normal") + ";-fx-text-fill:" + iconColor + ";");
            HBox content = new HBox(10, fi, lbl);
            content.setAlignment(Pos.CENTER_LEFT);
            content.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            btn.setGraphic(content);
            btn.setPrefHeight(40);
            btn.setAlignment(Pos.CENTER_RIGHT);
        } else {
            // اختصار التسمية (أول كلمة أو أول 4 أحرف)
            String shortLabel = label.contains(" ") ? label.split(" ")[0] : (label.length() > 4 ? label.substring(0, 4) : label);
            Label miniLbl = new Label(shortLabel);
            miniLbl.setStyle("-fx-font-size:10px;-fx-text-fill:" + iconColor + ";-fx-font-weight:" + (active ? "bold" : "normal") + ";");
            VBox iconBox = new VBox(3, fi, miniLbl);
            iconBox.setAlignment(Pos.CENTER);
            btn.setGraphic(iconBox);
            btn.setPrefWidth(56); btn.setPrefHeight(52);
            btn.setAlignment(Pos.CENTER);
        }
        btn.setStyle(navBtnStyle(active, accent, open));
        if (!open) Tooltip.install(btn, new Tooltip(label));
        final FontIcon icon = fi; final String ac = accent;
        btn.setOnMouseEntered(e -> {
            if (!btn.getStyle().contains(ac + "22")) { icon.setIconColor(Color.web(ac)); btn.setStyle(navBtnHoverStyle()); }
        });
        btn.setOnMouseExited(e -> {
            if (!btn.getStyle().contains(ac + "22")) { icon.setIconColor(Color.web(ThemeManager.TEXT2())); btn.setStyle(navBtnStyle(false, ac, open)); }
        });
        return btn;
    }

    private static Button buildLogoutBtn(boolean open) {
        FontIcon logoutIcon = IkonHelper.logout(14, "#ff6b6b");
        Button btn = new Button();
        btn.setMaxWidth(Double.MAX_VALUE);
        if (open) {
            Label lbl = new Label("تسجيل الخروج");
            lbl.setStyle("-fx-text-fill:#ff6b6b;-fx-font-size:12px;");
            HBox content = new HBox(8, logoutIcon, lbl);
            content.setAlignment(Pos.CENTER_LEFT);
            content.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            btn.setGraphic(content); btn.setPrefHeight(38); btn.setAlignment(Pos.CENTER_RIGHT);
        } else {
            Label miniLbl = new Label("خروج");
            miniLbl.setStyle("-fx-font-size:10px;-fx-text-fill:#ff6b6b;");
            VBox iconBox = new VBox(3, logoutIcon, miniLbl);
            iconBox.setAlignment(Pos.CENTER);
            btn.setGraphic(iconBox); btn.setPrefWidth(56); btn.setPrefHeight(52); btn.setAlignment(Pos.CENTER);
        }
        btn.setStyle("-fx-background-color:#ff6b6b22;-fx-background-radius:10;-fx-cursor:hand;"
                   + "-fx-border-color:#ff6b6b44;-fx-border-radius:10;-fx-border-width:1;");
        return btn;
    }

    // ══════════════════════════════════════════════════════════
    //  أنماط
    // ══════════════════════════════════════════════════════════
    private static String sidebarStyle() {
        return "-fx-background-color:" + ThemeManager.BG2() + ";"
             + "-fx-border-color:" + ThemeManager.BORDER() + ";"
             + "-fx-border-width:0 0 0 1;";
    }

    private static String navBtnStyle(boolean active, String accent, boolean open) {
        String base = "-fx-background-radius:10;-fx-cursor:hand;-fx-border-width:0;";
        if (active) return base + "-fx-background-color:" + accent + "18;"
                        + "-fx-border-color:" + accent + "66;"
                        + "-fx-border-width:0 0 0 " + (open ? "3" : "2") + ";"
                        + "-fx-border-radius:0 10 10 0;";
        return base + "-fx-background-color:transparent;";
    }

    private static String navBtnHoverStyle() {
        return "-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:10;-fx-cursor:hand;-fx-border-width:0;";
    }

    private static void resetNavBtn(Button btn, String accent, boolean open) {
        btn.setStyle(navBtnStyle(false, accent, open));
        if (btn.getGraphic() instanceof HBox hbox) {
            hbox.getChildren().stream().filter(n -> n instanceof FontIcon).map(n -> (FontIcon) n)
                .forEach(fi -> fi.setIconColor(Color.web(ThemeManager.TEXT2())));
            hbox.getChildren().stream().filter(n -> n instanceof Label).map(n -> (Label) n)
                .forEach(l -> l.setStyle("-fx-font-size:13px;-fx-font-weight:normal;-fx-text-fill:" + ThemeManager.TEXT2() + ";"));
        } else if (btn.getGraphic() instanceof VBox vbox) {
            vbox.getChildren().stream().filter(n -> n instanceof FontIcon).map(n -> (FontIcon) n)
                .forEach(fi -> fi.setIconColor(Color.web(ThemeManager.TEXT2())));
            vbox.getChildren().stream().filter(n -> n instanceof Label).map(n -> (Label) n)
                .forEach(l -> l.setStyle("-fx-font-size:10px;-fx-font-weight:normal;-fx-text-fill:" + ThemeManager.TEXT2() + ";"));
        } else if (btn.getGraphic() instanceof FontIcon fi) {
            fi.setIconColor(Color.web(ThemeManager.TEXT2()));
        }
    }

    private static void activateNavBtn(Button btn, String accent, boolean open) {
        btn.setStyle(navBtnStyle(true, accent, open));
        if (btn.getGraphic() instanceof HBox hbox) {
            hbox.getChildren().stream().filter(n -> n instanceof FontIcon).map(n -> (FontIcon) n)
                .forEach(fi -> fi.setIconColor(Color.web(accent)));
            hbox.getChildren().stream().filter(n -> n instanceof Label).map(n -> (Label) n)
                .forEach(l -> l.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + accent + ";"));
        } else if (btn.getGraphic() instanceof VBox vbox) {
            vbox.getChildren().stream().filter(n -> n instanceof FontIcon).map(n -> (FontIcon) n)
                .forEach(fi -> fi.setIconColor(Color.web(accent)));
            vbox.getChildren().stream().filter(n -> n instanceof Label).map(n -> (Label) n)
                .forEach(l -> l.setStyle("-fx-font-size:10px;-fx-font-weight:bold;-fx-text-fill:" + accent + ";"));
        } else if (btn.getGraphic() instanceof FontIcon fi) {
            fi.setIconColor(Color.web(accent));
        }
    }

    // ── زر Dark Mode ──────────────────────────────────────
    private static StackPane buildThemeBtn(Stage stage, String accent) {
        // isDark=true  → شمس  (الوضع الحالي ليلي، اضغط للنهاري)
        // isDark=false → قمر  (الوضع الحالي نهاري، اضغط للليلي)
        org.kordamp.ikonli.javafx.FontIcon[] iconRef = {
            ThemeManager.isDark()
                ? IkonHelper.sun(17, ThemeManager.TEXT1())
                : IkonHelper.moon(17, ThemeManager.TEXT1())
        };
        StackPane sp = new StackPane(iconRef[0]);
        sp.setCursor(Cursor.HAND); sp.setPrefSize(36, 34);
        String[] nStyle = { "-fx-background-color:" + ThemeManager.BG3()
                + ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER()
                + ";-fx-border-radius:10;-fx-border-width:1;" };
        String hStyle = "-fx-background-color:" + accent + "22;-fx-background-radius:10;"
                + "-fx-border-color:" + accent + "55;-fx-border-radius:10;-fx-border-width:1;";
        sp.setStyle(nStyle[0]);
        sp.setOnMouseEntered(e -> sp.setStyle(hStyle));
        sp.setOnMouseExited(e -> sp.setStyle(nStyle[0]));
        sp.setOnMouseClicked(e -> {
            ThemeManager.toggle();
            // تحديث الأيقونة
            org.kordamp.ikonli.javafx.FontIcon newIcon = ThemeManager.isDark()
                ? IkonHelper.sun(17, ThemeManager.TEXT1())
                : IkonHelper.moon(17, ThemeManager.TEXT1());
            sp.getChildren().setAll(newIcon);
            // تحديث نمط الزر
            nStyle[0] = "-fx-background-color:" + ThemeManager.BG3()
                    + ";-fx-background-radius:10;-fx-border-color:" + ThemeManager.BORDER()
                    + ";-fx-border-radius:10;-fx-border-width:1;";
            sp.setStyle(nStyle[0]);
            // تحديث Shell (root + topbar + sidebar + content)
            refreshShell();
            // تحديث CSS
            Scene scene = stage.getScene();
            if (scene != null) ThemeManager.refreshCSS(scene);
            // إعادة تحميل الصفحة الحالية
            THEME_CHANGE_LISTENERS.forEach(Runnable::run);
        });
        return sp;
    }

    // ── مستمعو تغيير الثيم ─────────────────────────────────
    private static final java.util.List<Runnable> THEME_CHANGE_LISTENERS = new java.util.ArrayList<>();
    public static void addThemeListener(Runnable r) { THEME_CHANGE_LISTENERS.add(r); }
    public static void removeThemeListener(Runnable r) { THEME_CHANGE_LISTENERS.remove(r); }
    public static void clearThemeListeners() { THEME_CHANGE_LISTENERS.clear(); }
}
