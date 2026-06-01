package com.market.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

/**
 * AppConfig — نظام الإعدادات المركزي
 *
 * يحدد مسارات AppData ويحمل/يحفظ الإعدادات من ملف .properties محلي.
 * كل إعداد له قيمة افتراضية يمكن تجاوزها من ملف الإعدادات أو Environment.
 *
 * المسارات:
 *   Windows : %APPDATA%\SouqNet\
 *   Linux   : ~/.config/SouqNet/
 *   macOS   : ~/Library/Application Support/SouqNet/
 */
public final class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    // ── اسم التطبيق ────────────────────────────────────────────
    public static final String APP_NAME    = "SouqNet";
    public static final String APP_VERSION = "1.0.0";
    public static final String DB_FILENAME = "market.db";
    public static final String LOG_DIR     = "logs";
    public static final String CONFIG_FILE = "app.properties";

    // ── Supabase ────────────────────────────────────────────────
    public static final String SUPABASE_URL =
        "https://oifjbkwefqmwwsraoqri.supabase.co/rest/v1";
    public static final String SUPABASE_KEY =
        "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
        "eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im9pZmpia3dlZnFtd3dzcmFvcXJpIiwi" +
        "cm9sZSI6ImFub24iLCJpYXQiOjE3Nzk2MjY3NjEsImV4cCI6MjA5NTIwMjc2MX0." +
        "c8f1ZGFbBK8oOfx85F5qXuz9sBkTx0UQjLofsQUHcpI";

    // ── إعدادات المزامنة ────────────────────────────────────────
    public static final int SYNC_INTERVAL_SECONDS  = 60;   // مزامنة كل دقيقة
    public static final int CONNECT_TIMEOUT_SECS   = 5;   // FIX: 10s كان طويلاً جداً
    public static final int REQUEST_TIMEOUT_SECS   = 20;
    public static final int INTERNET_CHECK_INTERVAL = 15;  // FIX: كان 30s — خُفِّف لـ 15s

    // ── مسارات AppData ─────────────────────────────────────────
    private static Path appDataDir;

    private AppConfig() {}

    /**
     * تهيئة مسار AppData حسب نظام التشغيل.
     * يجب استدعاؤها مرة واحدة عند بداية التطبيق.
     */
    public static void init() {
        appDataDir = resolveAppDataDir();
        try {
            Files.createDirectories(appDataDir);
            Files.createDirectories(appDataDir.resolve(LOG_DIR));
            log.info("AppData dir: {}", appDataDir);
        } catch (IOException e) {
            log.error("Failed to create AppData directories", e);
        }
    }

    private static Path resolveAppDataDir() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            String appdata = System.getenv("APPDATA");
            if (appdata != null) return Paths.get(appdata, APP_NAME);
        } else if (os.contains("mac")) {
            return Paths.get(System.getProperty("user.home"),
                "Library", "Application Support", APP_NAME);
        }
        // Linux & fallback
        String xdg = System.getenv("XDG_CONFIG_HOME");
        if (xdg != null && !xdg.isBlank())
            return Paths.get(xdg, APP_NAME);
        return Paths.get(System.getProperty("user.home"), ".config", APP_NAME);
    }

    // ── Getters للمسارات ────────────────────────────────────────

    public static Path getAppDataDir() {
        if (appDataDir == null) init();
        return appDataDir;
    }

    public static Path getDatabasePath() {
        return getAppDataDir().resolve(DB_FILENAME);
    }

    public static Path getLogDir() {
        return getAppDataDir().resolve(LOG_DIR);
    }

    public static Path getConfigFilePath() {
        return getAppDataDir().resolve(CONFIG_FILE);
    }

    // ── Properties ─────────────────────────────────────────────

    private static Properties props;

    public static synchronized Properties getProperties() {
        if (props == null) {
            props = new Properties();
            Path configPath = getConfigFilePath();
            if (Files.exists(configPath)) {
                try (Reader r = Files.newBufferedReader(configPath)) {
                    props.load(r);
                } catch (IOException e) {
                    log.warn("Could not load config file: {}", e.getMessage());
                }
            }
        }
        return props;
    }

    public static String get(String key, String defaultValue) {
        return getProperties().getProperty(key, defaultValue);
    }

    public static int getInt(String key, int defaultValue) {
        try { return Integer.parseInt(get(key, String.valueOf(defaultValue))); }
        catch (NumberFormatException e) { return defaultValue; }
    }

    public static void set(String key, String value) {
        getProperties().setProperty(key, value);
        saveProperties();
    }

    private static void saveProperties() {
        try (Writer w = Files.newBufferedWriter(getConfigFilePath())) {
            props.store(w, "SouqNet Configuration");
        } catch (IOException e) {
            log.error("Could not save config file: {}", e.getMessage());
        }
    }

    // ── إعدادات قابلة للتخزين ──────────────────────────────────

    public static double getSpecialPrice() {
        return Double.parseDouble(get("special_price", "0.5"));
    }

    public static void setSpecialPrice(double price) {
        set("special_price", String.valueOf(price));
    }

    public static int getLowStockThreshold() {
        return getInt("low_stock_threshold", 10);
    }

    public static void setLowStockThreshold(int threshold) {
        set("low_stock_threshold", String.valueOf(threshold));
    }
}
