package com.market.view;

import com.market.app.Navigator;
import com.market.util.IkonHelper;
import com.market.util.ThemeManager;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.scene.text.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

public class SelectionView {

    public static void show() {
        Stage stage = Navigator.getStage();
        stage.setTitle("SouqNet — اختيار المستخدم");

        // جلب الأسواق من Supabase في الخلفية عند فتح الصفحة الرئيسية
        // حتى تكون الأسواق محدَّثة قبل أي تسجيل جديد
        com.market.sync.SyncService.getInstance().fetchMarketsFromSupabase();

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        root.setTop(buildHeader(stage));
        root.setCenter(buildCenter());
        root.setBottom(buildFooter());

        Scene scene = new Scene(root);
        scene.setFill(javafx.scene.paint.Color.web(com.market.util.ThemeManager.BG()));
        root.prefWidthProperty().bind(scene.widthProperty());
        root.prefHeightProperty().bind(scene.heightProperty());
        ThemeManager.applyCSS(scene);
        stage.setScene(scene);
        stage.show();
    }

    // ── Header ────────────────────────────────────────────────
    private static HBox buildHeader(Stage stage) {
        HBox bar = new HBox(14);
        bar.setPadding(new Insets(14, 28, 14, 28));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle(ThemeManager.topbarStyle());
        bar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // شعار SouqNet
        StackPane logo = new StackPane();
        try {
            java.io.InputStream logoStream = SelectionView.class.getResourceAsStream("/souqnet_logo.jpg");
            if (logoStream != null) {
                Image logoImg = new Image(logoStream);
                ImageView logoView = new ImageView(logoImg);
                logoView.setFitWidth(42); logoView.setFitHeight(42);
                logoView.setPreserveRatio(true);
                Rectangle clip = new Rectangle(42, 42); clip.setArcWidth(12); clip.setArcHeight(12);
                logoView.setClip(clip);
                logo.getChildren().add(logoView);
            } else {
                Rectangle lr = new Rectangle(38, 38); lr.setArcWidth(12); lr.setArcHeight(12);
                lr.setFill(Color.web(ThemeManager.PRIMARY_BG()));
                logo.getChildren().add(lr);
            }
        } catch (Exception ex) {
            Rectangle lr = new Rectangle(38, 38); lr.setArcWidth(12); lr.setArcHeight(12);
            lr.setFill(Color.web(ThemeManager.PRIMARY_BG()));
            logo.getChildren().add(lr);
        }

        VBox titleBox = new VBox(2);
        Label an = new Label("SouqNet");
        an.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label as = new Label("نظام إدارة السوق المتكامل");
        as.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        titleBox.getChildren().addAll(an, as);

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);

        // Badge متصل
        Label badge = new Label("● متصل");
        badge.setStyle("-fx-text-fill:" + ThemeManager.SUCCESS() + ";-fx-font-size:12px;"
                     + "-fx-background-color:" + ThemeManager.SUCCESS_BG() + ";"
                     + "-fx-padding:4 12;-fx-background-radius:20;");

        // زر الثيم
        boolean dark = ThemeManager.isDark();
        FontIcon themeIcon = dark ? IkonHelper.sun(13, ThemeManager.TEXT1()) : IkonHelper.moon(13, ThemeManager.TEXT1());
        Label themeLbl = new Label(dark ? "  نهاري" : "  ليلي");
        themeLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:12px;");
        HBox themeContent = new HBox(4, themeIcon, themeLbl);
        themeContent.setAlignment(Pos.CENTER);
        Button themeBtn = new Button(); themeBtn.setGraphic(themeContent);
        themeBtn.setStyle("-fx-background-color:" + ThemeManager.BG3() + ";-fx-background-radius:8;"
                        + "-fx-cursor:hand;-fx-border-color:" + ThemeManager.BORDER() + ";"
                        + "-fx-border-radius:8;-fx-border-width:1;-fx-padding:6 14;");
        themeBtn.setOnAction(e -> { ThemeManager.toggle(); show(); });

        bar.getChildren().addAll(logo, titleBox, sp, badge, themeBtn);
        return bar;
    }

    // ── Center ────────────────────────────────────────────────
    private static VBox buildCenter() {
        VBox center = new VBox(40);
        center.setAlignment(Pos.CENTER);
        center.setPadding(new Insets(50, 60, 50, 60));
        center.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");

        // عنوان
        VBox titleBox = new VBox(10); titleBox.setAlignment(Pos.CENTER);
        Label title = new Label("اختر نوع حسابك");
        title.setStyle("-fx-font-size:30px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label sub = new Label("سجّل دخولك للوصول إلى لوحة التحكم الخاصة بك");
        sub.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        // خط ألوان
        HBox sep = new HBox(6); sep.setAlignment(Pos.CENTER);
        Rectangle r1 = new Rectangle(38, 3); r1.setFill(Color.web("#4d9fff")); r1.setArcWidth(3); r1.setArcHeight(3);
        Rectangle r2 = new Rectangle(56, 4); r2.setFill(Color.web(ThemeManager.PRIMARY())); r2.setArcWidth(3); r2.setArcHeight(3);
        Rectangle r3 = new Rectangle(38, 3); r3.setFill(Color.web("#a78bfa")); r3.setArcWidth(3); r3.setArcHeight(3);
        sep.getChildren().addAll(r1, r2, r3);
        titleBox.getChildren().addAll(title, sub, sep);

        // بطاقات
        HBox cards = new HBox(20); cards.setAlignment(Pos.CENTER);

        record RoleCard(String iconCode, String name, String desc, String accent, String role) {}
        RoleCard[] roleCards = {
            new RoleCard("fas-user-tie",     "مدير السوق",    "مراقبة العمليات\nالتقارير والإحصاءات",   "#00e5a0", "manager"),
            new RoleCard("fas-store-alt",    "تاجر الجملة",   "إدارة المنتجات\nفواتير الشراء والبيع",   "#4d9fff", "wholesaler"),
            new RoleCard("fas-shopping-bag", "تاجر التجزئة", "تصفح المنتجات\nتقديم الطلبات وتتبعها",   "#a78bfa", "retailer"),
            new RoleCard("fas-truck-moving", "ناقل البضائع",  "إدارة الشحنات\nتأكيد التسليم",           "#fb923c", "driver")
        };

        for (int i = 0; i < roleCards.length; i++) {
            RoleCard rc = roleCards[i];
            VBox card = buildRoleCard(rc.iconCode(), rc.name(), rc.desc(), rc.accent(), rc.role());
            FadeTransition ft = new FadeTransition(Duration.millis(350), card);
            ft.setDelay(Duration.millis(i * 70)); ft.setFromValue(0); ft.setToValue(1); ft.play();
            TranslateTransition tt = new TranslateTransition(Duration.millis(350), card);
            tt.setDelay(Duration.millis(i * 70)); tt.setFromY(18); tt.setToY(0); tt.play();
            cards.getChildren().add(card);
        }

        center.getChildren().addAll(titleBox, cards);
        return center;
    }

    private static VBox buildRoleCard(String iconCode, String name, String desc,
                                       String accent, String role) {
        VBox card = new VBox(18); card.setAlignment(Pos.CENTER);
        card.setPrefWidth(205); card.setPrefHeight(255);
        card.setPadding(new Insets(28, 18, 28, 18));

        String base = "-fx-background-color:" + ThemeManager.BG2() + ";"
                    + "-fx-background-radius:18;-fx-border-color:" + ThemeManager.BORDER() + ";"
                    + "-fx-border-radius:18;-fx-border-width:1;-fx-cursor:hand;";
        String hover = "-fx-background-color:" + ThemeManager.BG3() + ";"
                     + "-fx-background-radius:18;-fx-border-color:" + accent + ";"
                     + "-fx-border-radius:18;-fx-border-width:1.5;-fx-cursor:hand;";
        card.setStyle(base);

        // أيقونة
        StackPane iconBox = new StackPane();
        Circle c1 = new Circle(36); c1.setFill(Color.web(accent + "18")); c1.setStroke(Color.web(accent + "44")); c1.setStrokeWidth(1);
        Circle c2 = new Circle(24); c2.setFill(Color.web(accent + "28"));
        FontIcon roleIcon = IkonHelper.icon(iconCode, 22, accent);
        iconBox.getChildren().addAll(c1, c2, roleIcon);

        Label nm = new Label(name); nm.setAlignment(Pos.CENTER);
        nm.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label ds = new Label(desc); ds.setTextAlignment(TextAlignment.CENTER);
        ds.setWrapText(true); ds.setMaxWidth(165); ds.setAlignment(Pos.CENTER);
        ds.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-line-spacing:3;");

        Button btn = new Button(); btn.setPrefWidth(145); btn.setPrefHeight(36);
        FontIcon arrowIcon = IkonHelper.icon("fas-arrow-left", 11,
            ThemeManager.isDark() ? "#0f1117" : "#ffffff");
        Label btnLbl = new Label("دخول");
        btnLbl.setStyle("-fx-text-fill:" + (ThemeManager.isDark() ? "#0f1117" : "#ffffff")
                      + ";-fx-font-size:12px;-fx-font-weight:bold;");
        HBox btnContent = new HBox(6, arrowIcon, btnLbl);
        btnContent.setAlignment(Pos.CENTER);
        btn.setGraphic(btnContent);
        btn.setStyle("-fx-background-color:" + accent + ";-fx-background-radius:10;-fx-cursor:hand;");
        btn.setOnAction(e -> LoginView.show(role, accent));

        card.getChildren().addAll(iconBox, nm, ds, btn);
        card.setOnMouseEntered(e -> {
            card.setStyle(hover);
            ScaleTransition st = new ScaleTransition(Duration.millis(140), card);
            st.setToX(1.03); st.setToY(1.03); st.play();
        });
        card.setOnMouseExited(e -> {
            card.setStyle(base);
            ScaleTransition st = new ScaleTransition(Duration.millis(140), card);
            st.setToX(1.0); st.setToY(1.0); st.play();
        });
        card.setOnMouseClicked(e -> LoginView.show(role, accent));
        return card;
    }

    private static HBox buildFooter() {
        HBox foot = new HBox(); foot.setAlignment(Pos.CENTER);
        foot.setPadding(new Insets(12));
        foot.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";"
                    + "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:1 0 0 0;");
        Label l = new Label("SouqNet  •  2026  •  جميع الحقوق محفوظة");
        l.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT3() + ";");
        foot.getChildren().add(l);
        return foot;
    }
}
