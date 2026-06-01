package com.market.view;

import com.market.app.Navigator;
import com.market.model.Market;
import com.market.sync.SyncService;
import com.market.util.IkonHelper;
import com.market.util.Session;
import com.market.util.SharedData;
import com.market.util.SupabaseSync;
import com.market.util.ThemeManager;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * MarketSelectionView — صفحة اختيار السوق لتاجر التجزئة
 *
 * Supabase-First: تجلب الأسواق من Supabase عند كل فتح،
 * وتستمع للتغييرات Real-time عبر marketsChangeListener.
 */
public class MarketSelectionView {

    private static final String ACCENT = "#a78bfa";

    // مرجع للـ root لتحديث الـ UI عند تغير الأسواق
    private static BorderPane currentRoot = null;
    private static Stage currentStage = null;
    private static Consumer<List<Market>> marketsListener = null;

    public static void show() {
        Stage stage = Navigator.getStage();
        currentStage = stage;
        stage.setTitle("اختر سوقك — تاجر التجزئة");

        if (stage.getWidth()  < 900) stage.setWidth(1100);
        if (stage.getHeight() < 600) stage.setHeight(700);

        BorderPane root = new BorderPane();
        currentRoot = root;
        root.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        root.setTop(buildTopBar(stage));

        // عرض الـ Cache المحلي فوراً (بدون انتظار)
        if (!Market.DB.isEmpty()) {
            root.setCenter(buildCenter(stage));
        } else {
            // لا يوجد cache محلي — اعرض شاشة تحميل مؤقتة
            root.setCenter(buildLoadingPane("⏳ جارٍ جلب الأسواق..."));
        }

        Scene scene = new Scene(root, Color.web(ThemeManager.BG()));
        root.prefWidthProperty().bind(scene.widthProperty());
        root.prefHeightProperty().bind(scene.heightProperty());
        ThemeManager.applyCSS(scene);
        stage.setScene(scene);
        stage.show();

        // سجّل Listener للتحديث عند وصول بيانات Supabase
        registerMarketsListener(root, stage);

        // جلب من Supabase في الخلفية — سيُحدِّث الـ UI تلقائياً عبر Listener
        SyncService.getInstance().fetchMarketsFromSupabase();
    }

    /** تسجيل Listener لتحديث الأسواق Real-time */
    private static void registerMarketsListener(BorderPane root, Stage stage) {
        // أزل الـ Listener القديم أولاً
        if (marketsListener != null) {
            SyncService.getInstance().removeMarketsChangeListener(marketsListener);
            marketsListener = null;
        }

        // ✅ FIX: التحقق مباشرة من stage.getScene().getRoot() بدل currentRoot المشترك
        // هذا يمنع race condition عند التنقل السريع بين الصفحات
        marketsListener = markets -> Platform.runLater(() -> {
            if (stage.isShowing()
                    && stage.getScene() != null
                    && stage.getScene().getRoot() == root) {
                root.setCenter(buildCenter(stage));
            }
        });

        SyncService.getInstance().addMarketsChangeListener(marketsListener);

        // ✅ FIX: نُلغي الـ Listener عند تغيير الـ Scene
        // لكن نصفّر currentRoot فقط إذا كانت لا تزال تشير لنفس الـ root
        stage.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null && newScene.getRoot() != root) {
                if (marketsListener != null) {
                    SyncService.getInstance().removeMarketsChangeListener(marketsListener);
                    marketsListener = null;
                }
                if (currentRoot == root) {
                    currentRoot = null;
                }
            }
        });
    }

    private static StackPane buildLoadingPane(String msg) {
        Label lbl = new Label(msg);
        lbl.setStyle("-fx-font-size:16px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setMaxSize(40, 40);
        VBox box = new VBox(16, spinner, lbl);
        box.setAlignment(Pos.CENTER);
        return new StackPane(box);
    }

    // ── Top Bar ───────────────────────────────────────────
    private static HBox buildTopBar(Stage stage) {
        HBox bar = new HBox(16);
        bar.setPadding(new Insets(16, 28, 16, 28));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle(ThemeManager.topbarStyle());
        bar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        StackPane logo = new StackPane();
        Rectangle lr = new Rectangle(40, 40); lr.setArcWidth(12); lr.setArcHeight(12);
        lr.setFill(Color.web(ACCENT + "22")); lr.setStroke(Color.web(ACCENT + "66")); lr.setStrokeWidth(1.5);
        logo.getChildren().addAll(lr, IkonHelper.icon("fas-shopping-bag", 20, ACCENT));

        VBox titleBox = new VBox(2);
        Label t1 = new Label("اختر سوقك");
        t1.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label t2 = new Label("مرحباً " + Session.getName() + " — ابحث عن سوق للتسوق منه");
        t2.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        titleBox.getChildren().addAll(t1, t2);

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);

        // زر تحديث يدوي
        Button refreshBtn = new Button();
        refreshBtn.setGraphic(IkonHelper.icon("fas-sync-alt", 14, ACCENT));
        refreshBtn.setTooltip(new Tooltip("تحديث الأسواق"));
        refreshBtn.setCursor(javafx.scene.Cursor.HAND);
        refreshBtn.setStyle(
            "-fx-background-color:" + ACCENT + "18;-fx-border-color:" + ACCENT + "44;" +
            "-fx-border-radius:8;-fx-background-radius:8;-fx-border-width:1;-fx-padding:8 12;"
        );
        refreshBtn.setOnAction(e -> {
            // أظهر Loading فقط إذا لم تكن هناك بيانات
            if (Market.DB.isEmpty() && currentRoot != null) {
                currentRoot.setCenter(buildLoadingPane("⏳ جارٍ تحديث الأسواق..."));
            }
            SyncService.getInstance().fetchMarketsFromSupabase();
        });

        // زر تسجيل الخروج
        Button logoutBtn = new Button();
        FontIcon logoutIcon = IkonHelper.icon("fas-sign-out-alt", 14, "#e53e3e");
        Label logoutLbl = new Label("خروج");
        logoutLbl.setStyle("-fx-font-size:12px;-fx-text-fill:#e53e3e;-fx-font-weight:bold;");
        HBox logoutContent = new HBox(6, logoutIcon, logoutLbl);
        logoutContent.setAlignment(Pos.CENTER);
        logoutBtn.setGraphic(logoutContent);
        logoutBtn.setCursor(javafx.scene.Cursor.HAND);
        logoutBtn.setStyle(
            "-fx-background-color:#e53e3e18;-fx-border-color:#e53e3e44;" +
            "-fx-border-radius:8;-fx-background-radius:8;" +
            "-fx-border-width:1;-fx-padding:6 14;"
        );
        logoutBtn.setOnAction(e -> {
            // تنظيف الـ Listeners عند الخروج
            if (marketsListener != null) {
                SyncService.getInstance().removeMarketsChangeListener(marketsListener);
                marketsListener = null;
                currentRoot = null;
            }
            Session.clear();
            SelectionView.show();
        });

        bar.getChildren().addAll(logo, titleBox, sp, refreshBtn, logoutBtn);
        return bar;
    }

    // ── Center ─────────────────────────────────────────────
    private static ScrollPane buildCenter(Stage stage) {
        VBox searchResultsPane = new VBox(16);
        searchResultsPane.setPadding(new Insets(20, 36, 4, 36));
        searchResultsPane.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        searchResultsPane.setVisible(false);
        searchResultsPane.setManaged(false);

        // ── هيدر "اختر الولاية" ──────────────────────────────
        StackPane iconCircle2 = new StackPane();
        Circle c2 = new Circle(20);
        c2.setFill(Color.web(ACCENT + "22"));
        c2.setStroke(Color.web(ACCENT + "55")); c2.setStrokeWidth(1.5);
        iconCircle2.getChildren().addAll(c2, IkonHelper.icon("fas-map-marker-alt", 16, ACCENT));

        Label lTitle = new Label("اختر الولاية");
        lTitle.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label lSub = new Label("اختر ولايتك للعثور على الأسواق القريبة");
        lSub.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        VBox headerTexts = new VBox(3, lTitle, lSub);
        headerTexts.setAlignment(Pos.CENTER_RIGHT);

        // الأيقونة ثم النص — LTR حتى يكونا متلاصقَين
        HBox iconAndText = new HBox(12, headerTexts, iconCircle2);
        iconAndText.setAlignment(Pos.CENTER_LEFT);
        iconAndText.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);

        // Spacer يدفع iconAndText لأقصى اليمين — الكل في HBox بـ LTR
        Region hdrSpacer = new Region();
        HBox.setHgrow(hdrSpacer, Priority.ALWAYS);

        HBox headerGrid = new HBox();
        headerGrid.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        headerGrid.setAlignment(Pos.CENTER_RIGHT);
        headerGrid.setPadding(new Insets(20, 36, 12, 36));
        headerGrid.getChildren().addAll(hdrSpacer, iconAndText);
        Separator sep = new Separator();
        sep.setStyle("-fx-opacity:0.3;");

        VBox wilayaSection = buildWilayaGrid(stage);
        wilayaSection.setPadding(new Insets(0, 36, 28, 36));

        VBox center = new VBox(0);
        center.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        center.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        HBox searchBar = buildSearchBar(searchResultsPane);
        center.getChildren().addAll(searchBar, searchResultsPane, sep, headerGrid, wilayaSection);

        ScrollPane scroll = new ScrollPane(center);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle(
            "-fx-background-color:transparent;" +
            "-fx-background:transparent;" +
            "-fx-border-color:transparent;"
        );

        return scroll;
    }

    private static HBox buildSearchBar(VBox resultsPane) {
        HBox bar = new HBox(10);
        bar.setPadding(new Insets(10, 20, 10, 20));
        bar.setAlignment(Pos.CENTER_RIGHT);
        bar.setStyle(
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-width:0 0 1 0;"
        );
        bar.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        TextField searchFld = new TextField();
        searchFld.setPromptText("🔍 ابحث باسم السوق أو الولاية...");
        searchFld.setPrefHeight(42);
        searchFld.setStyle(ThemeManager.fieldStyle());
        HBox.setHgrow(searchFld, Priority.ALWAYS);

        searchFld.focusedProperty().addListener((o, v, focused) -> {
            String base = ThemeManager.fieldStyle();
            searchFld.setStyle(focused
                ? base + "-fx-border-color:" + ACCENT + ";-fx-border-width:2;" +
                  "-fx-effect:dropshadow(gaussian," + ACCENT + "28,10,0,0,0);"
                : base
            );
        });

        searchFld.textProperty().addListener((obs, old, val) ->
            doSearchInline(val.trim(), resultsPane)
        );

        bar.getChildren().add(searchFld);
        return bar;
    }

    private static void doSearchInline(String query, VBox resultsPane) {
        resultsPane.getChildren().clear();

        if (query.isEmpty()) {
            resultsPane.setVisible(false);
            resultsPane.setManaged(false);
            return;
        }

        String q = query.toLowerCase();
        List<Market> results = Market.DB.stream()
            .filter(m -> m.name.toLowerCase().contains(q) || m.wilaya.toLowerCase().contains(q))
            .collect(Collectors.toList());

        HBox headerRow = new HBox(10);
        headerRow.setAlignment(Pos.CENTER_RIGHT);
        headerRow.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        headerRow.setPadding(new Insets(0, 0, 8, 0));
        headerRow.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;");

        Label headerLbl = new Label("نتائج البحث");
        headerLbl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");

        Label countBadge = new Label(results.size() + " نتيجة");
        countBadge.setStyle(
            "-fx-font-size:12px;-fx-text-fill:" + ACCENT + ";" +
            "-fx-background-color:" + ACCENT + "18;" +
            "-fx-border-color:" + ACCENT + "44;" +
            "-fx-border-radius:20;-fx-background-radius:20;" +
            "-fx-border-width:1;-fx-padding:3 10;"
        );

        headerRow.getChildren().addAll(headerLbl, countBadge);
        resultsPane.getChildren().add(headerRow);

        if (results.isEmpty()) {
            Label emptyLbl = new Label("لا توجد نتائج لـ \"" + query + "\"");
            emptyLbl.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:12 0;");
            resultsPane.getChildren().add(emptyLbl);
        } else {
            FlowPane grid = new FlowPane(16, 16);
            grid.setPrefWrapLength(9999);
            grid.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            for (Market m : results) {
                VBox card = buildMarketCard(m);
                card.setOnMouseClicked(ev -> enterMarket(m));
                grid.getChildren().add(card);
            }
            resultsPane.getChildren().add(grid);
        }

        resultsPane.setVisible(true);
        resultsPane.setManaged(true);

        FadeTransition ft = new FadeTransition(Duration.millis(180), resultsPane);
        ft.setFromValue(0); ft.setToValue(1); ft.play();
    }

    private static HBox buildSectionHeader(String ikon, String title, String subtitle) {
        StackPane iconCircle = new StackPane();
        Circle c = new Circle(20);
        c.setFill(Color.web(ACCENT + "22"));
        c.setStroke(Color.web(ACCENT + "55")); c.setStrokeWidth(1.5);
        iconCircle.getChildren().addAll(c, IkonHelper.icon(ikon, 16, ACCENT));

        Label t1 = new Label(title);
        t1.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label t2 = new Label(subtitle);
        t2.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        // النصوص على يسار الأيقونة
        VBox textCol = new VBox(3, t1, t2);
        textCol.setAlignment(Pos.CENTER_RIGHT);

        // الأيقونة في أقصى اليمين ثم النصوص بجانبها
        HBox row = new HBox(10, iconCircle, textCol);
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }

    private static VBox buildWilayaGrid(Stage stage) {
        Map<String, List<Market>> byWilaya = new LinkedHashMap<>();
        for (Market m : Market.DB) {
            String w = m.wilaya.isEmpty() ? "غير محدد" : m.wilaya;
            byWilaya.computeIfAbsent(w, k -> new ArrayList<>()).add(m);
        }

        if (byWilaya.isEmpty()) {
            VBox empty = new VBox(16); empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(60));
            Label icon = new Label("🏪"); icon.setStyle("-fx-font-size:48px;");
            Label msg  = new Label("لا توجد أسواق مسجلة حالياً");
            msg.setStyle("-fx-font-size:16px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
            Label hint = new Label("سيتم تحديث القائمة تلقائياً عند إضافة أسواق جديدة");
            hint.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT3() + ";");
            empty.getChildren().addAll(icon, msg, hint);
            return empty;
        }

        FlowPane grid = new FlowPane(18, 18);
        grid.setPrefWrapLength(1200);
        grid.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        int[] delay = {0};
        for (Map.Entry<String, List<Market>> entry : byWilaya.entrySet()) {
            String wilaya     = entry.getKey();
            List<Market> mkts = entry.getValue();
            VBox card = buildWilayaCard(wilaya, mkts, stage);
            card.setOpacity(0);
            FadeTransition ft = new FadeTransition(Duration.millis(300), card);
            ft.setDelay(Duration.millis(delay[0]));
            ft.setToValue(1);
            ft.play();
            delay[0] += 60;
            grid.getChildren().add(card);
        }

        return new VBox(grid);
    }

    private static VBox buildWilayaCard(String wilaya, List<Market> markets, Stage owner) {
        VBox card = new VBox(12);
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(170); card.setPrefHeight(160);
        card.setPadding(new Insets(22, 16, 22, 16));
        card.setCursor(javafx.scene.Cursor.HAND);

        String baseStyle =
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-background-radius:16;" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-radius:16;-fx-border-width:1.5;";

        String hoverStyle =
            "-fx-background-color:" + ThemeManager.BG3() + ";" +
            "-fx-background-radius:16;" +
            "-fx-border-color:" + ACCENT + ";" +
            "-fx-border-radius:16;-fx-border-width:2;" +
            "-fx-effect:dropshadow(gaussian," + ACCENT + "44,18,0,0,4);";

        card.setStyle(baseStyle);

        StackPane iconBox = new StackPane();
        Circle c1 = new Circle(28); c1.setFill(Color.web(ACCENT + "18"));
        c1.setStroke(Color.web(ACCENT + "44")); c1.setStrokeWidth(1.5);
        FontIcon mapIcon = IkonHelper.icon("fas-map-marker-alt", 20, ACCENT);
        iconBox.getChildren().addAll(c1, mapIcon);

        Label nameLabel = new Label(wilaya);
        nameLabel.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        nameLabel.setAlignment(Pos.CENTER);
        nameLabel.setWrapText(true); nameLabel.setMaxWidth(150);

        Label countBadge = new Label(markets.size() + " سوق");
        countBadge.setStyle(
            "-fx-font-size:12px;-fx-text-fill:" + ACCENT + ";" +
            "-fx-background-color:" + ACCENT + "18;" +
            "-fx-border-color:" + ACCENT + "44;" +
            "-fx-border-radius:20;-fx-background-radius:20;" +
            "-fx-border-width:1;-fx-padding:3 10;"
        );

        card.getChildren().addAll(iconBox, nameLabel, countBadge);

        card.setOnMouseEntered(e -> {
            card.setStyle(hoverStyle);
            ScaleTransition st = new ScaleTransition(Duration.millis(120), card);
            st.setToX(1.04); st.setToY(1.04); st.play();
        });
        card.setOnMouseExited(e -> {
            card.setStyle(baseStyle);
            ScaleTransition st = new ScaleTransition(Duration.millis(120), card);
            st.setToX(1.0); st.setToY(1.0); st.play();
        });
        card.setOnMouseClicked(e -> showWilayaMarketsDialog(wilaya, markets, owner));

        return card;
    }

    private static void showWilayaMarketsDialog(String wilaya, List<Market> markets, Stage owner) {
        Stage dialog = new Stage();
        dialog.initOwner(owner);
        dialog.initModality(javafx.stage.Modality.WINDOW_MODAL);
        dialog.setTitle("أسواق " + wilaya);
        dialog.setMinWidth(600);
        dialog.setMinHeight(480);
        dialog.setResizable(true);

        VBox root = new VBox(0);
        root.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox header = new HBox(14);
        header.setPadding(new Insets(20, 24, 18, 24));
        header.setAlignment(Pos.CENTER_RIGHT);
        header.setStyle(
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-width:0 0 1.5 0;"
        );

        StackPane headerIcon = new StackPane();
        Rectangle iconRect = new Rectangle(44, 44); iconRect.setArcWidth(14); iconRect.setArcHeight(14);
        iconRect.setFill(Color.web(ACCENT + "22")); iconRect.setStroke(Color.web(ACCENT + "55")); iconRect.setStrokeWidth(1.5);
        headerIcon.getChildren().addAll(iconRect, IkonHelper.icon("fas-map-marker-alt", 20, ACCENT));

        VBox titleArea = new VBox(4);
        Label headerTitle = new Label("🏪  أسواق ولاية " + wilaya);
        headerTitle.setStyle("-fx-font-size:17px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label headerSub = new Label("اختر السوق الذي تريد التسوق منه");
        headerSub.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        titleArea.getChildren().addAll(headerTitle, headerSub);

        Label countBadge = new Label(markets.size() + " سوق");
        countBadge.setStyle(
            "-fx-font-size:13px;-fx-text-fill:" + ACCENT + ";" +
            "-fx-background-color:" + ACCENT + "18;" +
            "-fx-border-color:" + ACCENT + "44;" +
            "-fx-border-radius:20;-fx-background-radius:20;" +
            "-fx-border-width:1;-fx-padding:4 14;"
        );

        Region hSp = new Region(); HBox.setHgrow(hSp, Priority.ALWAYS);

        Button backBtn = new Button();
        FontIcon backIcon = IkonHelper.icon("fas-arrow-right", 14, ACCENT);
        Label backLbl = new Label("رجوع");
        backLbl.setStyle("-fx-font-size:13px;-fx-text-fill:" + ACCENT + ";-fx-font-weight:bold;");
        HBox backContent = new HBox(7, backIcon, backLbl);
        backContent.setAlignment(Pos.CENTER);
        backBtn.setGraphic(backContent);
        backBtn.setCursor(javafx.scene.Cursor.HAND);
        backBtn.setStyle(
            "-fx-background-color:" + ACCENT + "18;" +
            "-fx-border-color:" + ACCENT + "44;" +
            "-fx-border-radius:10;-fx-background-radius:10;" +
            "-fx-border-width:1.5;-fx-padding:8 16;-fx-cursor:hand;"
        );
        backBtn.setOnAction(e -> dialog.close());

        header.getChildren().addAll(headerIcon, titleArea, countBadge, hSp, backBtn);
        root.getChildren().add(header);

        FlowPane grid = new FlowPane(18, 18);
        grid.setPadding(new Insets(24, 24, 24, 24));
        grid.setPrefWrapLength(9999);
        grid.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        if (markets.isEmpty()) {
            VBox emptyBox = new VBox(12);
            emptyBox.setAlignment(Pos.CENTER);
            emptyBox.setPadding(new Insets(50));
            Label emptyIcon = new Label("🏪"); emptyIcon.setStyle("-fx-font-size:40px;");
            Label emptyMsg = new Label("لا توجد أسواق في هذه الولاية");
            emptyMsg.setStyle("-fx-font-size:14px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
            emptyBox.getChildren().addAll(emptyIcon, emptyMsg);
            grid.getChildren().add(emptyBox);
        } else {
            int[] delayMs = {0};
            for (Market m : markets) {
                VBox card = buildMarketCard(m);
                card.setOpacity(0);
                FadeTransition ft = new FadeTransition(Duration.millis(250), card);
                ft.setDelay(Duration.millis(delayMs[0]));
                ft.setToValue(1); ft.play();
                delayMs[0] += 60;
                card.setOnMouseClicked(ev -> {
                    dialog.close();
                    enterMarket(m);
                });
                grid.getChildren().add(card);
            }
        }

        ScrollPane scrollContent = new ScrollPane(grid);
        scrollContent.setFitToWidth(true);
        scrollContent.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollContent.setStyle("-fx-background-color:transparent;-fx-background:" + ThemeManager.BG() + ";-fx-border-color:transparent;");
        VBox.setVgrow(scrollContent, Priority.ALWAYS);
        root.getChildren().add(scrollContent);

        Scene scene = new Scene(root, 640, 520, Color.web(ThemeManager.BG()));
        ThemeManager.applyCSS(scene);
        dialog.setScene(scene);

        root.setOpacity(0);
        dialog.show();
        FadeTransition ft = new FadeTransition(Duration.millis(220), root);
        ft.setToValue(1); ft.play();
    }

    private static VBox buildMarketCard(Market market) {
        VBox card = new VBox(10);
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(200); card.setPrefHeight(175);
        card.setPadding(new Insets(20, 14, 20, 14));
        card.setCursor(javafx.scene.Cursor.HAND);

        String baseStyle =
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-background-radius:16;" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-radius:16;-fx-border-width:1.5;";

        String hoverStyle =
            "-fx-background-color:" + ThemeManager.BG3() + ";" +
            "-fx-background-radius:16;" +
            "-fx-border-color:" + ACCENT + ";" +
            "-fx-border-radius:16;-fx-border-width:2;" +
            "-fx-effect:dropshadow(gaussian," + ACCENT + "55,20,0,0,5);";

        card.setStyle(baseStyle);

        StackPane iconBox = new StackPane();
        Circle c1 = new Circle(30); c1.setFill(Color.web(ACCENT + "15"));
        c1.setStroke(Color.web(ACCENT + "44")); c1.setStrokeWidth(1.5);
        FontIcon shopIcon = IkonHelper.icon("fas-store-alt", 22, ACCENT);
        iconBox.getChildren().addAll(c1, shopIcon);

        Label nameLabel = new Label(market.name);
        nameLabel.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        nameLabel.setWrapText(true); nameLabel.setMaxWidth(180);
        nameLabel.setAlignment(Pos.CENTER);

        Label wilayaLabel = new Label("📍 " + (market.wilaya.isEmpty() ? "—" : market.wilaya));
        wilayaLabel.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");

        Button enterBtn = new Button("دخول السوق");
        enterBtn.setPrefWidth(160); enterBtn.setPrefHeight(34);
        enterBtn.setCursor(javafx.scene.Cursor.HAND);
        enterBtn.setStyle(
            "-fx-background-color:" + ACCENT + ";" +
            "-fx-text-fill:" + (ThemeManager.isDark() ? "#0f1117" : "#ffffff") + ";" +
            "-fx-font-size:12px;-fx-font-weight:bold;" +
            "-fx-background-radius:10;-fx-cursor:hand;"
        );
        enterBtn.setOnAction(e -> enterMarket(market));
        card.getChildren().addAll(iconBox, nameLabel, wilayaLabel, enterBtn);

        card.setOnMouseEntered(e -> {
            card.setStyle(hoverStyle);
            ScaleTransition st = new ScaleTransition(Duration.millis(120), card);
            st.setToX(1.04); st.setToY(1.04); st.play();
        });
        card.setOnMouseExited(e -> {
            card.setStyle(baseStyle);
            ScaleTransition st = new ScaleTransition(Duration.millis(120), card);
            st.setToX(1.0); st.setToY(1.0); st.play();
        });

        return card;
    }

    private static void enterMarket(Market market) {
        // تنظيف الـ Listener عند الانتقال
        if (marketsListener != null) {
            SyncService.getInstance().removeMarketsChangeListener(marketsListener);
            marketsListener = null;
            currentRoot = null;
        }
        SharedData.currentMarket = market;
        var acc = Session.get();
        if (acc != null) {
            acc.marketId = market.id;
            SupabaseSync.saveUser(acc);
        }
        RetailerView.show();
    }
}