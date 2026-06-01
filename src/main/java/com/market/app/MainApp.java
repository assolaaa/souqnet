package com.market.app;

import com.market.config.AppConfig;
import com.market.db.DatabaseManager;
import com.market.sync.SyncService;
import com.market.util.SharedData;
import com.market.view.SelectionView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.net.URL;

/**
 * MainApp — نقطة دخول التطبيق
 *
 * سلسلة التهيئة:
 *  1. AppConfig.init()    — تحديد مسار AppData
 *  2. DatabaseManager.init() — فتح SQLite وإنشاء الجداول
 *  3. SyncService.init()  — تحميل البيانات المحلية + بدء المزامنة
 *  4. SharedData.initCountersFromDB() — تهيئة عدادات المعرفات
 *  5. عرض الواجهة الرئيسية
 */
public class MainApp extends Application {

    private static final Logger log = LoggerFactory.getLogger(MainApp.class);

    @Override
    public void start(Stage stage) {
        loadTajawalFont();
        double w = Screen.getPrimary().getVisualBounds().getWidth()  * 0.90;
        double h = Screen.getPrimary().getVisualBounds().getHeight() * 0.90;

        Navigator.init(stage);
        stage.setTitle("SouqNet");
        stage.setWidth(w);
        stage.setHeight(h);
        stage.setMinWidth(800);
        stage.setMinHeight(550);
        stage.setResizable(true);
        stage.centerOnScreen();

        // شاشة التحميل
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setMaxSize(52, 52);
        Label lbl = new Label("جارٍ تهيئة النظام…");
        lbl.setStyle("-fx-font-size:15px; -fx-text-fill:#64748b;");
        VBox loadBox = new VBox(16, spinner, lbl);
        loadBox.setAlignment(Pos.CENTER);
        loadBox.setStyle("-fx-background-color:#f8fafc;");
        stage.setScene(new Scene(loadBox, w, h));
        stage.show();

        // إغلاق نظيف
        stage.setOnCloseRequest(e -> {
            log.info("Application closing...");
            SyncService.getInstance().stop();
            DatabaseManager.close();
            Platform.exit();
            System.exit(0);
        });

        // تهيئة في خيط خلفي
        Thread initThread = new Thread(() -> {
            try {
                Platform.runLater(() -> lbl.setText("تهيئة قاعدة البيانات…"));
                AppConfig.init();
                DatabaseManager.init();

                // ── migration: تعبئة shipment_id الفارغة من الطلبات القديمة ──
                try (java.sql.Statement mst = DatabaseManager.getConnection().createStatement()) {
                    mst.execute("""
                        UPDATE order_items
                        SET shipment_id = (
                            SELECT p.shipment_id FROM products p
                            WHERE p.id = order_items.product_id
                            LIMIT 1
                        )
                        WHERE shipment_id IS NULL OR shipment_id = ''
                    """);
                } catch (Exception migEx) {
                    log.warn("shipment_id migration failed: {}", migEx.getMessage());
                }

                Platform.runLater(() -> lbl.setText("تحميل البيانات المحلية…"));
                // تحميل الـ Cache المحلي أولاً (سريع — Fallback)
                SyncService.getInstance().loadLocalDataIntoMemory();
                SharedData.initCountersFromDB();

                Platform.runLater(() -> lbl.setText("جلب البيانات من السيرفر…"));
                // الآن ابدأ المزامنة وجلب Supabase
                SyncService.getInstance().init();

                log.info("Application initialized successfully.");
                Platform.runLater(SelectionView::show);
            } catch (Exception e) {
                log.error("Initialization failed", e);
                Platform.runLater(() -> {
                    lbl.setText("❌ خطأ في تهيئة قاعدة البيانات\n" + e.getMessage());
                    lbl.setStyle("-fx-font-size:14px; -fx-text-fill:#dc2626;");
                });
            }
        }, "app-init");
        initThread.setDaemon(true);
        initThread.start();
    }

    public static void main(String[] args) {
        launch(args);
    }

    private static void loadTajawalFont() {
        String[] variants = {
            "/fonts/Tajawal-Regular.ttf",
            "/fonts/Tajawal-Medium.ttf",
            "/fonts/Tajawal-Bold.ttf",
        };
        boolean loaded = false;
        for (String path : variants) {
            try (InputStream is = MainApp.class.getResourceAsStream(path)) {
                if (is != null) { Font.loadFont(is, 14); loaded = true; }
            } catch (Exception ignored) {}
        }
        if (!loaded) {
            String[] urls = {
                "https://fonts.gstatic.com/s/tajawal/v9/Iura6YBj_oCad4k1rzaLCr5IlLA.woff2",
            };
            for (String url : urls) {
                try { Font.loadFont(new URL(url).openStream(), 14); break; }
                catch (Exception ignored) {}
            }
        }
    }
}