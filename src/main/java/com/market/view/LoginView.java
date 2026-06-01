package com.market.view;

import com.market.app.Navigator;
import com.market.model.Market;
import com.market.model.UserAccount;
import com.market.util.IkonHelper;
import com.market.util.Session;
import com.market.util.SharedData;
import com.market.util.SupabaseSync;
import com.market.sync.SyncService;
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
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;
import javafx.application.Platform;
import java.util.List;
import java.util.function.Consumer;

/**
 * صفحة تسجيل الدخول / إنشاء الحساب — نسخة محدّثة
 *
 * التغييرات:
 *  - حذف كود السوق من التسجيل نهائياً
 *  - إضافة رقم الهاتف لجميع الأنواع
 *  - تاجر جملة / ناقل ← طلب انضمام (pending) بدلاً من الدخول المباشر
 *  - تاجر تجزئة ← يدخل مباشرة ثم يُوجَّه لاختيار السوق
 *  - مدير ← لا يُسجَّل مدينة عند التسجيل
 */
public class LoginView {

    private static final double CARD_W  = 500;
    private static final double FIELD_H = 46;
    private static final double RADIUS  = 14;

    // ══════════════════════════════════════════════════════
    //  التحقق من رقم الهاتف الجزائري
    //  ✅ يقبل: 05xxxxxxxx | 06xxxxxxxx | 07xxxxxxxx (10 أرقام)
    //  ✅ يقبل: +213xxxxxxxxx (13 حرف)
    // ══════════════════════════════════════════════════════
    private static boolean isValidAlgerianPhone(String phone) {
        if (phone == null || phone.isBlank()) return false;
        String cleaned = phone.trim().replaceAll("\\s+", "");
        // صيغة دولية +213 + 9 أرقام = 13 حرف
        if (cleaned.startsWith("+213")) {
            return cleaned.matches("^\\+213[567]\\d{8}$");
        }
        // صيغة محلية 05/06/07 + 8 أرقام = 10 أرقام
        return cleaned.matches("^0[567]\\d{8}$");
    }

    // ══════════════════════════════════════════════════════
    //  نقطة الدخول
    // ══════════════════════════════════════════════════════
    public static void show(String role, String accent) {
        Stage stage = Navigator.getStage();
        stage.setTitle("SouqNet");

        stage.setMinWidth(720);
        stage.setMinHeight(560);
        if (stage.getWidth()  < 820) stage.setWidth(820);
        if (stage.getHeight() < 680) stage.setHeight(680);

        StackPane cardHolder = new StackPane();
        cardHolder.setMaxWidth(CARD_W);

        VBox loginPanel    = buildLoginPanel(role, accent, cardHolder);
        VBox registerPanel = buildRegisterPanel(role, accent, cardHolder);
        registerPanel.setVisible(false);
        registerPanel.setManaged(false);

        cardHolder.getChildren().addAll(loginPanel, registerPanel);
        styleCard(cardHolder);

        StackPane centerWrapper = new StackPane(cardHolder);
        centerWrapper.setAlignment(Pos.CENTER);
        centerWrapper.setStyle("-fx-background-color:transparent;");

        ScrollPane scroll = new ScrollPane(centerWrapper);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(false);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setStyle(
            "-fx-background-color:transparent;" +
            "-fx-background:transparent;" +
            "-fx-border-color:transparent;"
        );

        scroll.viewportBoundsProperty().addListener((obs, o, bounds) ->
            centerWrapper.setMinHeight(bounds.getHeight())
        );

        StackPane root = new StackPane();
        root.setStyle("-fx-background-color:" + ThemeManager.BG() + ";");
        root.getChildren().addAll(buildBackground(accent), scroll);

        Scene scene = new Scene(root, Color.web(ThemeManager.BG()));
        root.prefWidthProperty().bind(scene.widthProperty());
        root.prefHeightProperty().bind(scene.heightProperty());
        scroll.prefWidthProperty().bind(scene.widthProperty());
        scroll.prefHeightProperty().bind(scene.heightProperty());
        ThemeManager.applyCSS(scene);
        stage.setScene(scene);
        stage.show();
        enterAnim(cardHolder);
    }

    // ══════════════════════════════════════════════════════
    //  لوحة تسجيل الدخول
    // ══════════════════════════════════════════════════════
    private static VBox buildLoginPanel(String role, String accent, StackPane holder) {
        VBox panel = new VBox(0);
        panel.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        panel.setAlignment(Pos.TOP_CENTER);

        VBox header = new VBox(10);
        header.setAlignment(Pos.CENTER);
        header.setPadding(new Insets(30, 36, 10, 36));

        Button backBtn = backButton(accent);
        backBtn.setOnAction(e -> SelectionView.show());
        HBox topRow = new HBox(backBtn);
        topRow.setAlignment(Pos.CENTER_LEFT);
        topRow.setPadding(new Insets(12, 16, 0, 16));

        try {
            java.io.InputStream logoStream = LoginView.class.getResourceAsStream("/souqnet_logo.jpg");
            if (logoStream != null) {
                Image logoImg = new Image(logoStream);
                ImageView logoView = new ImageView(logoImg);
                logoView.setFitWidth(60); logoView.setFitHeight(60);
                logoView.setPreserveRatio(true);
                Rectangle clip = new Rectangle(60, 60); clip.setArcWidth(14); clip.setArcHeight(14);
                logoView.setClip(clip);
                header.getChildren().add(logoView);
            } else {
                header.getChildren().add(iconCircle("fas-shopping-cart", accent));
            }
        } catch (Exception ex) {
            header.getChildren().add(iconCircle("fas-shopping-cart", accent));
        }
        header.getChildren().addAll(
            styledLabel("SouqNet", ThemeManager.TEXT1(), 17, true),
            styledLabel("تسجيل الدخول", accent, 22, true),
            styledLabel("مرحباً بك! الرجاء تسجيل الدخول إلى حسابك", ThemeManager.TEXT2(), 13, false)
        );

        VBox fields = new VBox(15);
        fields.setPadding(new Insets(22, 36, 4, 36));

        TextField userFld = plainTextField("أدخل اسم المستخدم أو الإيميل");
        TextField[] pwRef  = new TextField[1];

        fields.getChildren().addAll(
            fldBox("اسم المستخدم أو الإيميل", iconField(userFld, "fas-user", accent)),
            fldBox("كلمة المرور", pwdField("أدخل كلمة المرور", accent, pwRef))
        );

        Label errLbl = errLabel();
        fields.getChildren().add(errLbl);

        Button loginBtn = accentBtn("تسجيل الدخول", "fas-sign-in-alt", accent);
        fields.getChildren().add(loginBtn);
        fields.getChildren().add(orRow(accent));

        HBox switchRow = switchLink("ليس لديك حساب؟ ", "إنشاء حساب جديد", accent);
        fields.getChildren().add(switchRow);

        Label footer = footerLbl();
        panel.getChildren().addAll(topRow, header, fields, footer);

        TextField pwFld = pwRef[0];
        Runnable doLogin = () -> {
            String u  = userFld.getText().trim();
            String pw = pwFld.getText();
            errLbl.setVisible(false); errLbl.setManaged(false);
            if (u.isEmpty() || pw.isEmpty()) { showErr(errLbl, "يرجى ملء جميع الحقول"); return; }

            UserAccount acc = UserAccount.findByUsernameOrEmail(u, pw, role);
            if (acc == null) {
                showErr(errLbl, "اسم المستخدم أو كلمة المرور غير صحيحة");
                pwFld.clear(); shake(errLbl); return;
            }

            // تحقق من حالة التعطيل (حذف المدير للمستخدم)
            if (acc.isDisabled) {
                showErr(errLbl, "تم تعطيل هذا الحساب. تواصل مع مدير السوق");
                shake(errLbl); return;
            }

            // تحقق من حالة الانضمام لتاجر الجملة والناقل
            if ((role.equals("wholesaler") || role.equals("driver")) && !acc.canLogin()) {
                if ("pending".equals(acc.joinStatus)) {
                    showErr(errLbl, "طلب انضمامك قيد المراجعة من المدير، يرجى الانتظار");
                } else if ("rejected".equals(acc.joinStatus)) {
                    showErr(errLbl, "تم رفض طلب انضمامك. تواصل مع مدير السوق");
                } else {
                    showErr(errLbl, "لم يتم قبولك بعد. تواصل مع مدير السوق");
                }
                shake(errLbl); return;
            }

            acc.lastLogin = java.time.LocalDateTime.now();
            Session.set(acc);
            if (!acc.marketId.isEmpty())
                SharedData.currentMarket = Market.findById(acc.marketId);
            else if (acc.role.equals("manager"))
                SharedData.currentMarket = Market.findByManager(acc.username);
            SupabaseSync.updateUserLogin(acc.username);
            SyncService.getInstance().triggerSync();
            // ✅ إصلاح: بدء polling الإشعارات لهذا المستخدم (يجلب إشعارات كل الأجهزة)
            com.market.util.NotificationManager.startPollingForUser(acc.username);
            goTo(acc.role);
        };
        loginBtn.setOnAction(e -> doLogin.run());
        pwFld.setOnAction(e -> doLogin.run());
        userFld.setOnAction(e -> pwFld.requestFocus());

        Label lnk = (Label) ((HBox) switchRow.getChildren().get(1)).getChildren().get(0);
        lnk.setOnMouseClicked(e -> switchTo(holder, false));

        return panel;
    }

    // ══════════════════════════════════════════════════════
    //  لوحة إنشاء الحساب
    // ══════════════════════════════════════════════════════
    private static VBox buildRegisterPanel(String role, String accent, StackPane holder) {
        VBox panel = new VBox(0);
        panel.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        panel.setAlignment(Pos.TOP_CENTER);

        Button backBtn = backButton(accent);
        backBtn.setOnAction(e -> SelectionView.show());
        HBox topRow = new HBox(backBtn);
        topRow.setAlignment(Pos.CENTER_LEFT);
        topRow.setPadding(new Insets(12, 16, 0, 16));

        VBox header = new VBox(8);
        header.setAlignment(Pos.CENTER);
        header.setPadding(new Insets(16, 36, 6, 36));

        VBox fields = new VBox(12);
        fields.setPadding(new Insets(14, 36, 4, 36));

        Label errLbl = errLabel();

        if (role.equals("manager")) {
            // ─── مدير ─────────────────────────────────────
            header.getChildren().addAll(
                iconCircle("fas-store-alt", accent),
                styledLabel("إنشاء حساب مدير السوق", accent, 20, true),
                styledLabel("أدخل بيانات السوق ثم بيانات حسابك", ThemeManager.TEXT2(), 13, false)
            );

            Label sectionMarket = sectionTitle("بيانات السوق", "fas-store-alt", accent);
            TextField marketNameFld = plainTextField("أدخل اسم السوق");
            TextField wilayaFld     = plainTextField("أدخل اسم الولاية");

            fields.getChildren().addAll(
                sectionMarket,
                fldBox("اسم السوق", iconField(marketNameFld, "fas-store-alt", accent)),
                fldBox("الولاية",   iconField(wilayaFld,     "fas-map-marker-alt", accent))
            );

            fields.getChildren().add(buildSeparator(accent));

            Label sectionAccount = sectionTitle("بيانات حساب المدير", "fas-user-tie", accent);
            TextField unFld    = plainTextField("أدخل اسم المستخدم");
            TextField phoneFld = plainTextField("أدخل رقم الهاتف");
            TextField emailFld = plainTextField("أدخل بريدك الإلكتروني");
            TextField[] pwRef  = new TextField[1];
            TextField[] pw2Ref = new TextField[1];

            fields.getChildren().addAll(
                sectionAccount,
                fldBox("اسم المستخدم", iconField(unFld,    "fas-user",        accent)),
                fldBox("رقم الهاتف",   iconField(phoneFld, "fas-phone",        accent)),
                fldBox("الإيميل",      iconField(emailFld, "fas-envelope",     accent)),
                fldBox("كلمة المرور",  pwdField("أدخل كلمة المرور",     accent, pwRef)),
                fldBox("تأكيد كلمة المرور", pwdField("أعد إدخال كلمة المرور", accent, pw2Ref))
            );
            fields.getChildren().add(errLbl);

            Button regBtn = accentBtn("إنشاء السوق والحساب", "fas-store-alt", accent);
            fields.getChildren().add(regBtn);
            fields.getChildren().add(orRow(accent));
            HBox switchRow = switchLink("لديك حساب بالفعل؟ ", "تسجيل الدخول", accent);
            fields.getChildren().add(switchRow);
            panel.getChildren().addAll(topRow, header, fields, footerLbl());

            regBtn.setOnAction(e -> {
                errLbl.setVisible(false); errLbl.setManaged(false);
                String mktName = marketNameFld.getText().trim();
                String wilaya  = wilayaFld.getText().trim();
                String un      = unFld.getText().trim();
                String phone   = phoneFld.getText().trim();
                String emailV  = emailFld.getText().trim();
                String pw      = pwRef[0].getText();
                String cf      = pw2Ref[0].getText();

                if (mktName.isEmpty() || wilaya.isEmpty() || un.isEmpty() || phone.isEmpty()
                    || pw.isEmpty() || cf.isEmpty()) {
                    showErr(errLbl, "يرجى ملء جميع الحقول"); return;
                }
                if (!isValidAlgerianPhone(phone)) { showErr(errLbl, "لا يعتمد هذا الرقم ادخل رقم صحيح"); shake(errLbl); return; }
                if (!emailV.isEmpty() && UserAccount.existsByEmail(emailV)) { showErr(errLbl, "هذا الإيميل مستخدم بالفعل"); shake(errLbl); return; }
                if (!pw.equals(cf))          { showErr(errLbl, "كلمتا المرور غير متطابقتين"); return; }
                if (pw.length() < 4)         { showErr(errLbl, "كلمة المرور 4 أحرف على الأقل"); return; }
                if (UserAccount.exists(un))  { showErr(errLbl, "اسم المستخدم مستخدم بالفعل"); return; }

                // تعطيل الزر أثناء الحفظ
                regBtn.setDisable(true);
                regBtn.setText("جارٍ الحفظ...");

                String mktId = "MKT-" + System.currentTimeMillis();
                Market mkt   = new Market(mktId, mktName, wilaya, "", un);
                UserAccount mgr = new UserAccount(un, pw, mktName, "manager");
                mgr.phone    = phone;
                mgr.email    = emailV;
                mgr.marketId = mktId;

                // حفظ المستخدم محلياً فوراً
                UserAccount.DB.add(mgr);
                SyncService.getInstance().users().insert(mgr);

                // حفظ السوق في Supabase أولاً (Supabase-First)
                SyncService.getInstance().saveMarketToSupabase(mkt)
                    .thenAccept(success -> javafx.application.Platform.runLater(() -> {
                        regBtn.setDisable(false);
                        regBtn.setText("إنشاء السوق والحساب");

                        // حفظ المستخدم في Supabase
                        SupabaseSync.saveUser(mgr);
                        // مزامنة كاملة لضمان ظهور السوق عند جميع المستخدمين
                        SyncService.getInstance().triggerSync();
                        showManagerCreatedDialog(mktName, accent);
                    }));
            });

            Label lnk = (Label) ((HBox) switchRow.getChildren().get(1)).getChildren().get(0);
            lnk.setOnMouseClicked(e -> switchTo(holder, true));

        } else if (role.equals("retailer")) {
            // ─── تاجر تجزئة ───────────────────────────────
            header.getChildren().addAll(
                iconCircle("fas-shopping-bag", accent),
                styledLabel("إنشاء حساب تاجر تجزئة", accent, 20, true),
                styledLabel("سجّل حسابك وابدأ التسوق مباشرة", ThemeManager.TEXT2(), 13, false)
            );

            TextField nameFld  = plainTextField("أدخل اسمك الكامل");
            TextField unFld    = plainTextField("أدخل اسم المستخدم");
            TextField phoneFld = plainTextField("أدخل رقم الهاتف");
            TextField emailFld = plainTextField("أدخل بريدك الإلكتروني");
            TextField[] pwRef  = new TextField[1];
            TextField[] pw2Ref = new TextField[1];

            fields.getChildren().addAll(
                fldBox("الاسم الكامل",        iconField(nameFld,  "fas-user",       accent)),
                fldBox("اسم المستخدم",        iconField(unFld,    "fas-user",       accent)),
                fldBox("رقم الهاتف",          iconField(phoneFld, "fas-phone",      accent)),
                fldBox("الإيميل",             iconField(emailFld, "fas-envelope",   accent)),
                fldBox("كلمة المرور",         pwdField("أدخل كلمة المرور",     accent, pwRef)),
                fldBox("تأكيد كلمة المرور",  pwdField("أعد إدخال كلمة المرور", accent, pw2Ref))
            );
            fields.getChildren().add(errLbl);

            Button regBtn = accentBtn("إنشاء حساب", "fas-user-plus", accent);
            fields.getChildren().add(regBtn);
            fields.getChildren().add(orRow(accent));
            HBox switchRow = switchLink("لديك حساب بالفعل؟ ", "تسجيل الدخول", accent);
            fields.getChildren().add(switchRow);
            panel.getChildren().addAll(topRow, header, fields, footerLbl());

            regBtn.setOnAction(e -> {
                errLbl.setVisible(false); errLbl.setManaged(false);
                String nm    = nameFld.getText().trim();
                String un    = unFld.getText().trim();
                String phone = phoneFld.getText().trim();
                String emailV = emailFld.getText().trim();
                String pw    = pwRef[0].getText();
                String cf    = pw2Ref[0].getText();

                if (nm.isEmpty() || un.isEmpty() || phone.isEmpty() || pw.isEmpty() || cf.isEmpty()) {
                    showErr(errLbl, "يرجى ملء جميع الحقول"); return;
                }
                if (!isValidAlgerianPhone(phone)) { showErr(errLbl, "لا يعتمد هذا الرقم ادخل رقم صحيح"); shake(errLbl); return; }
                if (!emailV.isEmpty() && UserAccount.existsByEmail(emailV)) { showErr(errLbl, "هذا الإيميل مستخدم بالفعل"); shake(errLbl); return; }
                if (!pw.equals(cf))         { showErr(errLbl, "كلمتا المرور غير متطابقتين"); return; }
                if (pw.length() < 4)        { showErr(errLbl, "كلمة المرور 4 أحرف على الأقل"); return; }
                if (UserAccount.exists(un)) { showErr(errLbl, "اسم المستخدم مستخدم بالفعل"); return; }

                UserAccount acc = new UserAccount(un, pw, nm, "retailer");
                acc.phone     = phone;
                acc.email     = emailV;
                UserAccount.DB.add(acc);
                SupabaseSync.saveUser(acc);
                // ✅ مزامنة فورية بعد التسجيل
                SyncService.getInstance().triggerSync();
                // تاجر التجزئة يدخل مباشرة ثم يختار السوق
                acc.lastLogin = java.time.LocalDateTime.now();
                Session.set(acc);
                SupabaseSync.updateUserLogin(acc.username);
                MarketSelectionView.show(); // صفحة اختيار السوق الجديدة
            });

            Label lnk = (Label) ((HBox) switchRow.getChildren().get(1)).getChildren().get(0);
            lnk.setOnMouseClicked(e -> switchTo(holder, true));

        } else {
            // ─── تاجر جملة + ناقل ─────────────────────────
            String typeLabel = role.equals("wholesaler") ? "تاجر جملة" : "ناقل";
            String typeIcon  = role.equals("wholesaler") ? "fas-store-alt" : "fas-truck-moving";

            header.getChildren().addAll(
                iconCircle(typeIcon, accent),
                styledLabel("إنشاء حساب " + typeLabel, accent, 20, true),
                styledLabel("بعد التسجيل ستحتاج موافقة المدير", ThemeManager.TEXT2(), 13, false)
            );

            // بادج توضيحي
            HBox infoBadge = new HBox(8);
            infoBadge.setAlignment(Pos.CENTER_RIGHT);
            infoBadge.setPadding(new Insets(10, 14, 10, 14));
            infoBadge.setStyle(
                "-fx-background-color:" + accent + "18;" +
                "-fx-border-color:" + accent + "44;" +
                "-fx-border-radius:10;-fx-background-radius:10;" +
                "-fx-border-width:1;"
            );
            Label infoIcon = new Label("ℹ️");
            infoIcon.setStyle("-fx-font-size:14px;");
            Label infoText = new Label("سيتم إرسال طلب انضمام للمدير وتفعيل حسابك بعد الموافقة");
            infoText.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
            infoText.setWrapText(true);
            infoBadge.getChildren().addAll(infoIcon, infoText);
            fields.getChildren().add(infoBadge);

            TextField nameFld  = plainTextField("أدخل اسمك الكامل");
            TextField unFld    = plainTextField("أدخل اسم المستخدم");
            TextField phoneFld = plainTextField("أدخل رقم الهاتف");
            TextField emailFld = plainTextField("أدخل بريدك الإلكتروني");
            TextField[] pwRef  = new TextField[1];
            TextField[] pw2Ref = new TextField[1];

            // اختيار السوق المطلوب الانضمام إليه
            Label mktLabel = new Label("اختر السوق");
            mktLabel.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
            ComboBox<String> mktCombo = new ComboBox<>();
            mktCombo.setPromptText("اختر السوق الذي تريد الانضمام إليه");
            mktCombo.setMaxWidth(Double.MAX_VALUE);   // FIX: MAX_VALUE على setMaxWidth لا setPrefWidth
            mktCombo.setPrefHeight(FIELD_H);
            mktCombo.setStyle(
                "-fx-background-color:" + ThemeManager.BG2() + ";" +
                "-fx-border-color:" + ThemeManager.BORDER() + ";" +
                "-fx-border-radius:10;-fx-background-radius:10;" +
                "-fx-border-width:1.5;-fx-font-size:13px;" +
                "-fx-text-fill:" + ThemeManager.TEXT1() + ";"
            );
            // ── ملء القائمة وتحديثها ديناميكياً ─────────────────
            // ✅ FIX: نستخدم marketsChangeListener حقيقي بدل thenAccept على snapshot
            // thenAccept كانت تُعيد snapshot قديم فوراً ولا تنتظر Supabase
            String[] selectedMktId = {""};

            Runnable refreshMarkets = () -> {
                String prevSelected = mktCombo.getValue();
                mktCombo.getItems().clear();
                for (Market m : Market.DB)
                    mktCombo.getItems().add(m.name + " — " + m.wilaya);
                // أعد اختيار نفس السوق لو كان محدداً
                if (prevSelected != null && mktCombo.getItems().contains(prevSelected))
                    mktCombo.setValue(prevSelected);
            };

            // ملء أولي من الـ Cache المحلي (سريع)
            refreshMarkets.run();

            // ✅ FIX: Listener حقيقي يُطلق عند وصول البيانات من Supabase
            Consumer<List<Market>> comboMarketsListener = markets ->
                Platform.runLater(refreshMarkets);
            SyncService.getInstance().addMarketsChangeListener(comboMarketsListener);

            // جلب فوري من Supabase — سيُطلق الـ Listener تلقائياً عند الاستجابة
            SyncService.getInstance().fetchMarketsFromSupabase();

            // تحديث عند فتح القائمة
            mktCombo.setOnShowing(ev -> {
                refreshMarkets.run();
                SyncService.getInstance().fetchMarketsFromSupabase();
            });

            // ✅ FIX: تنظيف الـ Listener عند إغلاق / تغيير الـ Scene لمنع memory leak
            panel.sceneProperty().addListener((obs, oldSc, newSc) -> {
                if (newSc == null) {
                    SyncService.getInstance().removeMarketsChangeListener(comboMarketsListener);
                }
            });

            mktCombo.setOnAction(ev -> {
                int idx = mktCombo.getSelectionModel().getSelectedIndex();
                if (idx >= 0 && idx < Market.DB.size())
                    selectedMktId[0] = Market.DB.get(idx).id;
            });

            fields.getChildren().addAll(
                fldBox("الاسم الكامل",       iconField(nameFld,  "fas-user",      accent)),
                fldBox("اسم المستخدم",       iconField(unFld,    "fas-user",      accent)),
                fldBox("رقم الهاتف",         iconField(phoneFld, "fas-phone",     accent)),
                fldBox("الإيميل",            iconField(emailFld, "fas-envelope",  accent)),
                new VBox(7, mktLabel, buildMarketRow(mktCombo, accent, refreshMarkets)),
                fldBox("كلمة المرور",        pwdField("أدخل كلمة المرور",     accent, pwRef)),
                fldBox("تأكيد كلمة المرور", pwdField("أعد إدخال كلمة المرور", accent, pw2Ref))
            );
            fields.getChildren().add(errLbl);

            Button regBtn = accentBtn("إرسال طلب الانضمام", "fas-paper-plane", accent);
            fields.getChildren().add(regBtn);
            fields.getChildren().add(orRow(accent));
            HBox switchRow = switchLink("لديك حساب بالفعل؟ ", "تسجيل الدخول", accent);
            fields.getChildren().add(switchRow);
            panel.getChildren().addAll(topRow, header, fields, footerLbl());

            regBtn.setOnAction(e -> {
                errLbl.setVisible(false); errLbl.setManaged(false);
                String nm    = nameFld.getText().trim();
                String un    = unFld.getText().trim();
                String phone = phoneFld.getText().trim();
                String emailV = emailFld.getText().trim();
                String pw    = pwRef[0].getText();
                String cf    = pw2Ref[0].getText();
                String mktId = selectedMktId[0];

                if (nm.isEmpty() || un.isEmpty() || phone.isEmpty() || pw.isEmpty() || cf.isEmpty()) {
                    showErr(errLbl, "يرجى ملء جميع الحقول"); return;
                }
                if (mktId.isEmpty()) {
                    showErr(errLbl, "يرجى اختيار السوق الذي تريد الانضمام إليه"); return;
                }
                if (!isValidAlgerianPhone(phone)) { showErr(errLbl, "لا يعتمد هذا الرقم ادخل رقم صحيح"); shake(errLbl); return; }
                if (!emailV.isEmpty() && UserAccount.existsByEmail(emailV)) { showErr(errLbl, "هذا الإيميل مستخدم بالفعل"); shake(errLbl); return; }
                if (!pw.equals(cf))         { showErr(errLbl, "كلمتا المرور غير متطابقتين"); return; }
                if (pw.length() < 4)        { showErr(errLbl, "كلمة المرور 4 أحرف على الأقل"); return; }
                if (UserAccount.exists(un)) { showErr(errLbl, "اسم المستخدم مستخدم بالفعل"); return; }

                Market mkt = Market.DB.stream().filter(m -> m.id.equals(mktId)).findFirst().orElse(null);
                if (mkt == null) { showErr(errLbl, "السوق المحدد غير موجود"); return; }

                // إنشاء الحساب بحالة pending
                UserAccount acc = new UserAccount(un, pw, nm, role);
                acc.phone        = phone;
                acc.email        = emailV;
                acc.joinStatus   = "pending";
                acc.joinMarketId = mktId;
                acc.joinRequestedAt = java.time.LocalDateTime.now();
                UserAccount.DB.add(acc);
                SupabaseSync.saveUser(acc);

                // حفظ طلب الانضمام
                String reqId = "JR-" + System.currentTimeMillis();
                SupabaseSync.saveJoinRequest(reqId, acc, mkt);
                // ✅ مزامنة فورية بعد تقديم طلب الانضمام
                SyncService.getInstance().triggerSync();

                // 🔔 إشعار فوري لمدير السوق
                com.market.viewmodel.ManagerNotifStore.addWithPage(
                    "👤",
                    "طلب انضمام جديد",
                    "طلب انضمام جديد من " + nm + " (" + acc.roleAr() + ") للسوق: " + mkt.name,
                    "info",
                    "join_requests"
                );
                // إضافة للـ NotificationManager مرتبطاً بمعرف المدير — مشروطة بالإعدادات
                String managerId = mkt.managerId;
                com.market.util.SharedData.notifyUser(
                    managerId,
                    com.market.util.SharedData.NOTIF_JOIN_REQUEST,
                    "👤 طلب انضمام جديد",
                    "من: " + nm + " (" + acc.roleAr() + ")",
                    "info"
                );

                showJoinRequestSentDialog(accent, mkt.name);
            });

            Label lnk = (Label) ((HBox) switchRow.getChildren().get(1)).getChildren().get(0);
            lnk.setOnMouseClicked(e -> switchTo(holder, true));
        }

        return panel;
    }

    // ══════════════════════════════════════════════════════
    //  مكونات الواجهة
    // ══════════════════════════════════════════════════════

    private static Button backButton(String accent) {
        FontIcon icon = IkonHelper.icon("fas-arrow-right", 13, accent);
        Label lbl = new Label("رجوع");
        lbl.setStyle("-fx-font-size:12px;-fx-text-fill:" + accent + ";-fx-font-weight:bold;");
        HBox content = new HBox(6, icon, lbl);
        content.setAlignment(Pos.CENTER);
        Button btn = new Button();
        btn.setGraphic(content);
        btn.setCursor(javafx.scene.Cursor.HAND);
        btn.setStyle(
            "-fx-background-color:" + accent + "15;" +
            "-fx-border-color:" + accent + "40;" +
            "-fx-border-radius:8;-fx-background-radius:8;" +
            "-fx-border-width:1;-fx-padding:5 14;"
        );
        btn.setOnMouseEntered(e -> btn.setStyle(
            "-fx-background-color:" + accent + "25;" +
            "-fx-border-color:" + accent + ";" +
            "-fx-border-radius:8;-fx-background-radius:8;" +
            "-fx-border-width:1;-fx-padding:5 14;"
        ));
        btn.setOnMouseExited(e -> btn.setStyle(
            "-fx-background-color:" + accent + "15;" +
            "-fx-border-color:" + accent + "40;" +
            "-fx-border-radius:8;-fx-background-radius:8;" +
            "-fx-border-width:1;-fx-padding:5 14;"
        ));
        return btn;
    }

    private static Label sectionTitle(String text, String ikon, String accent) {
        Label l = new Label("  " + text);
        l.setStyle(
            "-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + accent + ";" +
            "-fx-background-color:" + accent + "12;" +
            "-fx-border-color:" + accent + "30;" +
            "-fx-border-width:0 0 0 3;" +
            "-fx-padding:6 12;-fx-background-radius:0 8 8 0;"
        );
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    private static HBox buildSeparator(String accent) {
        Region line = new Region();
        line.setPrefHeight(1);
        line.setStyle("-fx-background-color:" + accent + "30;");
        HBox.setHgrow(line, Priority.ALWAYS);
        HBox sep = new HBox(line);
        sep.setPadding(new Insets(4, 0, 4, 0));
        return sep;
    }

    private static StackPane iconCircle(String ikon, String accent) {
        StackPane c = new StackPane();
        c.setPrefSize(68, 68); c.setMaxSize(68, 68);
        c.setStyle(
            "-fx-background-color:" + accent + "18;" +
            "-fx-background-radius:34;" +
            "-fx-border-color:" + accent + "40;" +
            "-fx-border-radius:34;-fx-border-width:1.5;"
        );
        c.getChildren().add(IkonHelper.icon(ikon, 26, accent));
        return c;
    }

    private static TextField plainTextField(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setPrefHeight(FIELD_H);
        HBox.setHgrow(tf, Priority.ALWAYS);
        tf.setStyle(
            "-fx-background-color:transparent;" +
            "-fx-text-fill:" + ThemeManager.TEXT1() + ";" +
            "-fx-prompt-text-fill:" + ThemeManager.TEXT3() + ";" +
            "-fx-font-size:13.5px;-fx-border-color:transparent;"
        );
        return tf;
    }

    private static HBox iconField(TextField tf, String ikon, String accent) {
        FontIcon icon = IkonHelper.icon(ikon, 15, ThemeManager.TEXT3());
        HBox box = new HBox(10, icon, tf);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(0, 14, 0, 14));
        box.setPrefHeight(FIELD_H);
        applyFieldBoxStyle(box, ThemeManager.BORDER(), false, accent);
        tf.focusedProperty().addListener((o, v, n) ->
            applyFieldBoxStyle(box, n ? accent : ThemeManager.BORDER(), n, accent));
        return box;
    }

    private static HBox pwdField(String prompt, String accent, TextField[] ref) {
        PasswordField pf = new PasswordField();
        pf.setPromptText(prompt);
        pf.setPrefHeight(FIELD_H);
        HBox.setHgrow(pf, Priority.ALWAYS);
        pf.setStyle(
            "-fx-background-color:transparent;" +
            "-fx-text-fill:" + ThemeManager.TEXT1() + ";" +
            "-fx-prompt-text-fill:" + ThemeManager.TEXT3() + ";" +
            "-fx-font-size:13.5px;-fx-border-color:transparent;"
        );

        // حقل نصي مرئي للكشف عن كلمة المرور
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setPrefHeight(FIELD_H);
        HBox.setHgrow(tf, Priority.ALWAYS);
        tf.setStyle(
            "-fx-background-color:transparent;" +
            "-fx-text-fill:" + ThemeManager.TEXT1() + ";" +
            "-fx-prompt-text-fill:" + ThemeManager.TEXT3() + ";" +
            "-fx-font-size:13.5px;-fx-border-color:transparent;"
        );
        tf.setVisible(false); tf.setManaged(false);

        // مزامنة النصين
        pf.textProperty().addListener((o, v, n) -> { if (!tf.isFocused()) tf.setText(n); });
        tf.textProperty().addListener((o, v, n) -> { if (!pf.isFocused()) pf.setText(n); });

        FontIcon lockIkon = IkonHelper.icon("fas-lock", 15, ThemeManager.TEXT3());
        FontIcon eyeIkon  = IkonHelper.icon("fas-eye",  15, ThemeManager.TEXT3());
        eyeIkon.setCursor(javafx.scene.Cursor.HAND);
        HBox box = new HBox(10, lockIkon, pf, tf, eyeIkon);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(0, 14, 0, 14));
        box.setPrefHeight(FIELD_H);
        applyFieldBoxStyle(box, ThemeManager.BORDER(), false, accent);
        boolean[] shown = {false};
        eyeIkon.setOnMouseClicked(e -> {
            shown[0] = !shown[0];
            eyeIkon.setIconLiteral(shown[0] ? "fas-eye-slash" : "fas-eye");
            if (shown[0]) {
                tf.setText(pf.getText());
                pf.setVisible(false); pf.setManaged(false);
                tf.setVisible(true);  tf.setManaged(true);
                tf.requestFocus();
            } else {
                pf.setText(tf.getText());
                tf.setVisible(false); tf.setManaged(false);
                pf.setVisible(true);  pf.setManaged(true);
                pf.requestFocus();
            }
        });
        pf.focusedProperty().addListener((o, v, n) ->
            applyFieldBoxStyle(box, n ? accent : ThemeManager.BORDER(), n, accent));
        tf.focusedProperty().addListener((o, v, n) ->
            applyFieldBoxStyle(box, n ? accent : ThemeManager.BORDER(), n, accent));
        ref[0] = pf;
        return box;
    }

    private static void applyFieldBoxStyle(HBox box, String border, boolean focused, String accent) {
        box.setStyle(
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-border-color:" + border + ";" +
            "-fx-border-radius:10;-fx-background-radius:10;" +
            "-fx-border-width:" + (focused ? "2" : "1.5") + ";" +
            (focused ? "-fx-effect:dropshadow(gaussian," + accent + "28,8,0,0,0);" : "")
        );
    }

    private static VBox fldBox(String label, javafx.scene.Node ctrl) {
        Label l = new Label(label);
        l.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        VBox b = new VBox(7, l, ctrl);
        b.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(b, Priority.ALWAYS);
        return b;
    }

    private static HBox orRow(String accent) {
        Region l = new Region(); l.setPrefHeight(1); l.setStyle("-fx-background-color:" + ThemeManager.BORDER() + ";");
        Region r = new Region(); r.setPrefHeight(1); r.setStyle("-fx-background-color:" + ThemeManager.BORDER() + ";");
        HBox.setHgrow(l, Priority.ALWAYS); HBox.setHgrow(r, Priority.ALWAYS);
        Label or = new Label("أو");
        or.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-padding:0 10;");
        HBox row = new HBox(r, or, l);
        row.setAlignment(Pos.CENTER);
        row.setPadding(new Insets(4, 0, 4, 0));
        return row;
    }

    private static HBox switchLink(String text, String linkText, String accent) {
        Label t = new Label(text);
        t.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        Label lnk = linkLabel(linkText, accent);
        HBox inner = new HBox(lnk);
        HBox row = new HBox(6, t, inner);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Label linkLabel(String text, String accent) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size:13px;-fx-text-fill:" + accent + ";-fx-cursor:hand;-fx-underline:true;");
        l.setOnMouseEntered(e -> l.setOpacity(0.7));
        l.setOnMouseExited(e  -> l.setOpacity(1.0));
        return l;
    }

    private static Label styledLabel(String text, String color, int size, boolean bold) {
        Label l = new Label(text);
        l.setStyle(
            "-fx-font-size:" + size + "px;" +
            (bold ? "-fx-font-weight:bold;" : "") +
            "-fx-text-fill:" + color + ";"
        );
        return l;
    }

    private static Button accentBtn(String text, String ikon, String accent) {
        Button btn = new Button();
        FontIcon icon = IkonHelper.icon(ikon, 15, "#ffffff");
        Label lbl = new Label(text);
        lbl.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:#ffffff;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        HBox content = new HBox(8, sp, lbl, icon);
        content.setAlignment(Pos.CENTER);
        btn.setGraphic(content);
        btn.setPrefWidth(Double.MAX_VALUE);
        btn.setPrefHeight(48);
        btn.setCursor(javafx.scene.Cursor.HAND);
        String base  = btnStyle(accent, false);
        String hover = btnStyle(accent, true);
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> btn.setStyle(hover));
        btn.setOnMouseExited(e  -> btn.setStyle(base));
        return btn;
    }

    private static String btnStyle(String accent, boolean hov) {
        return "-fx-background-color:" + (hov ? "derive(" + accent + ",-10%)" : accent) + ";" +
               "-fx-background-radius:" + RADIUS + ";-fx-cursor:hand;" +
               "-fx-effect:dropshadow(gaussian," + accent + "55,14,0.3,0,4);";
    }

    private static Label errLabel() {
        Label l = new Label();
        l.setStyle(
            "-fx-text-fill:#e53e3e;-fx-font-size:12.5px;" +
            "-fx-background-color:#fff5f5;-fx-padding:8 14;" +
            "-fx-background-radius:8;-fx-border-color:#fc8181;" +
            "-fx-border-radius:8;-fx-border-width:1;"
        );
        l.setVisible(false); l.setManaged(false);
        l.setWrapText(true); l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    private static Label footerLbl() {
        Label l = new Label("SouqNet  •  2026  •  جميع الحقوق محفوظة");
        l.setStyle("-fx-font-size:11.5px;-fx-text-fill:" + ThemeManager.TEXT3() + ";");
        VBox.setMargin(l, new Insets(14, 0, 18, 0));
        return l;
    }

    // ══════════════════════════════════════════════════════
    //  تنسيق البطاقة والخلفية
    // ══════════════════════════════════════════════════════
    private static void styleCard(StackPane holder) {
        holder.setStyle(
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-background-radius:" + RADIUS + ";" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-radius:" + RADIUS + ";-fx-border-width:1;" +
            (ThemeManager.isDark()
                ? "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.50),40,0,0,10);"
                : "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.12),30,0,0,8);")
        );
    }

    private static javafx.scene.layout.Pane buildBackground(String accent) {
        javafx.scene.layout.Pane pane = new javafx.scene.layout.Pane();
        pane.setStyle(
            ThemeManager.isDark()
                ? "-fx-background-color:linear-gradient(to bottom right,#0a0e1a,#0f1525);"
                : "-fx-background-color:linear-gradient(to bottom right,#f0f4ff,#f8fafc);"
        );
        double[][] blobs = {{-60,-60,220,0.07},{820,-80,260,0.06},{80,500,200,0.05},{760,420,180,0.06}};
        for (double[] b : blobs) {
            Circle c = new Circle(b[2]);
            c.setFill(Color.web(accent, b[3]));
            c.setLayoutX(b[0]); c.setLayoutY(b[1]);
            c.setEffect(new javafx.scene.effect.GaussianBlur(b[2] * 0.55));
            pane.getChildren().add(c);
        }
        return pane;
    }

    // ══════════════════════════════════════════════════════
    //  التبديل بين اللوحتين
    // ══════════════════════════════════════════════════════
    private static void switchTo(StackPane holder, boolean toLogin) {
        javafx.scene.Node login  = holder.getChildren().get(0);
        javafx.scene.Node signup = holder.getChildren().get(1);
        javafx.scene.Node out    = toLogin ? signup : login;
        javafx.scene.Node in     = toLogin ? login  : signup;

        FadeTransition fadeOut = new FadeTransition(Duration.millis(160), out);
        fadeOut.setToValue(0);
        fadeOut.setOnFinished(e -> {
            out.setVisible(false); out.setManaged(false);
            in.setOpacity(0); in.setVisible(true); in.setManaged(true);
            FadeTransition fadeIn = new FadeTransition(Duration.millis(200), in);
            fadeIn.setToValue(1);
            fadeIn.play();
        });
        fadeOut.play();
    }

    // ══════════════════════════════════════════════════════
    //  دايالوجات النتيجة
    // ══════════════════════════════════════════════════════

    /** نافذة تأكيد إرسال طلب الانضمام */
    /**
     * يبني صف يضم قائمة الأسواق + زر تحديث
     * FIX: يتيح للمستخدم تحديث القائمة يدوياً لو كانت فارغة بسبب تأخر المزامنة
     */
    private static HBox buildMarketRow(ComboBox<String> mktCombo, String accent, Runnable refreshMarkets) {
        Button refreshBtn = new Button();
        FontIcon icon = new FontIcon("fas-sync-alt");
        icon.setIconSize(14);
        icon.setIconColor(javafx.scene.paint.Color.web(accent));
        refreshBtn.setGraphic(icon);
        refreshBtn.setTooltip(new Tooltip("تحديث قائمة الأسواق"));
        refreshBtn.setStyle(
            "-fx-background-color:" + ThemeManager.BG2() + ";" +
            "-fx-border-color:" + ThemeManager.BORDER() + ";" +
            "-fx-border-radius:10;-fx-background-radius:10;" +
            "-fx-border-width:1.5;-fx-cursor:hand;" +
            "-fx-min-width:46px;-fx-min-height:46px;"
        );
        refreshBtn.setOnAction(e -> {
            javafx.animation.RotateTransition rt =
                new javafx.animation.RotateTransition(javafx.util.Duration.millis(500), icon);
            rt.setByAngle(360);
            rt.play();
            // ✅ FIX: الـ Listener المسجَّل سيُحدِّث الـ ComboBox تلقائياً عند وصول Supabase
            Platform.runLater(refreshMarkets);
            com.market.sync.SyncService.getInstance().fetchMarketsFromSupabase();
        });

        HBox row = new HBox(8, mktCombo, refreshBtn);
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        row.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(mktCombo, javafx.scene.layout.Priority.ALWAYS);
        return row;
    }

    private static void showJoinRequestSentDialog(String accent, String marketName) {
        Stage popup = new Stage();
        popup.setTitle("تم إرسال طلب الانضمام");
        popup.setResizable(false);
        popup.initModality(javafx.stage.Modality.APPLICATION_MODAL);

        VBox box = new VBox(18);
        box.setPadding(new Insets(40)); box.setAlignment(Pos.CENTER);
        box.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";");
        box.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Label icon  = new Label("📩"); icon.setStyle("-fx-font-size:48px;");
        Label title = new Label("تم إرسال طلب الانضمام بنجاح!");
        title.setStyle("-fx-font-size:19px;-fx-font-weight:bold;-fx-text-fill:" + accent + ";");
        title.setWrapText(true); title.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);

        VBox infoBox = new VBox(8); infoBox.setAlignment(Pos.CENTER);
        infoBox.setStyle(
            "-fx-background-color:" + accent + "12;" +
            "-fx-border-color:" + accent + "40;" +
            "-fx-border-radius:12;-fx-background-radius:12;" +
            "-fx-border-width:1.5;-fx-padding:18 28;"
        );
        Label l1 = new Label("🏪  السوق: " + marketName);
        l1.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        Label l2 = new Label("⏳  الحالة: قيد المراجعة من المدير");
        l2.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        Label l3 = new Label("يمكنك تسجيل الدخول بعد موافقة المدير على طلبك");
        l3.setStyle("-fx-font-size:12px;-fx-text-fill:" + ThemeManager.TEXT3() + ";");
        l3.setWrapText(true); l3.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        infoBox.getChildren().addAll(l1, l2, l3);

        Button closeBtn = new Button("حسناً، سأنتظر الموافقة");
        closeBtn.setPrefWidth(240); closeBtn.setPrefHeight(44);
        closeBtn.setCursor(javafx.scene.Cursor.HAND);
        closeBtn.setStyle(
            "-fx-background-color:" + accent + ";-fx-text-fill:#0f1117;" +
            "-fx-font-size:14px;-fx-font-weight:bold;" +
            "-fx-background-radius:12;-fx-padding:10;-fx-cursor:hand;"
        );
        closeBtn.setOnAction(e -> { popup.close(); SelectionView.show(); });

        box.getChildren().addAll(icon, title, infoBox, closeBtn);
        popup.setScene(new Scene(box, 420, 420));
        popup.showAndWait();
    }

    /** نافذة تأكيد إنشاء حساب المدير */
    private static void showManagerCreatedDialog(String marketName, String accent) {
        Stage popup = new Stage();
        popup.setTitle("تم إنشاء السوق");
        popup.setResizable(false);
        popup.initModality(javafx.stage.Modality.APPLICATION_MODAL);

        VBox box = new VBox(16);
        box.setPadding(new Insets(36)); box.setAlignment(Pos.CENTER);
        box.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";");
        box.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        Label icon  = new Label("🎉"); icon.setStyle("-fx-font-size:42px;");
        Label title = new Label("تم إنشاء السوق بنجاح!");
        title.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + accent + ";");
        Label sub = new Label("سوق: " + marketName);
        sub.setStyle("-fx-font-size:14px;-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-weight:bold;");

        Label info = new Label("يمكنك الآن تسجيل الدخول كمدير والبدء في إدارة السوق");
        info.setStyle("-fx-font-size:13px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
        info.setWrapText(true); info.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);

        Button closeBtn = new Button("تسجيل الدخول الآن");
        closeBtn.setPrefWidth(220); closeBtn.setPrefHeight(44);
        closeBtn.setCursor(javafx.scene.Cursor.HAND);
        closeBtn.setStyle(
            "-fx-background-color:" + accent + ";-fx-text-fill:#0f1117;" +
            "-fx-font-size:14px;-fx-font-weight:bold;" +
            "-fx-background-radius:12;-fx-padding:10;-fx-cursor:hand;"
        );
        closeBtn.setOnAction(e -> { popup.close(); });

        box.getChildren().addAll(icon, title, sub, info, closeBtn);
        popup.setScene(new Scene(box, 400, 340));
        popup.showAndWait();
    }

    // ══════════════════════════════════════════════════════
    //  انيميشن ومساعدات
    // ══════════════════════════════════════════════════════
    private static void enterAnim(javafx.scene.Node node) {
        node.setOpacity(0); node.setTranslateY(18);
        FadeTransition ft = new FadeTransition(Duration.millis(480), node);
        ft.setToValue(1);
        TranslateTransition tt2 = new TranslateTransition(Duration.millis(480), node);
        tt2.setToY(0);
        ParallelTransition pt = new ParallelTransition(ft, tt2);
        pt.setInterpolator(Interpolator.EASE_OUT);
        pt.play();
    }

    private static void showErr(Label l, String msg) {
        l.setText(msg); l.setVisible(true); l.setManaged(true);
    }

    private static void shake(javafx.scene.Node node) {
        TranslateTransition tt = new TranslateTransition(Duration.millis(55), node);
        tt.setFromX(-7); tt.setToX(7); tt.setCycleCount(4); tt.setAutoReverse(true); tt.play();
    }

    private static void goTo(String role) {
        Stage st = Navigator.getStage();
        double w   = st.getWidth();
        double h   = st.getHeight();
        boolean mx = st.isMaximized();
        switch (role) {
            case "manager"    -> ManagerView.show();
            case "wholesaler" -> WholesalerView.show();
            case "retailer"   -> MarketSelectionView.show(); // تاجر تجزئة يختار السوق أولاً
            case "driver"     -> DriverView.show();
        }
        if (mx) { st.setMaximized(true); }
        else    { st.setWidth(w); st.setHeight(h); }
    }
}
