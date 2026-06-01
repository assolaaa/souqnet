package com.market.db;

import com.market.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;

/**
 * DatabaseManager — مدير قاعدة البيانات SQLite المحلية
 *
 * مسؤوليات:
 *  - فتح/إغلاق الاتصال بـ SQLite
 *  - إنشاء الجداول تلقائياً عند أول تشغيل (DDL)
 *  - توفير Connection جاهزة لبقية الـ Repositories
 *
 * الاستخدام:
 *   Connection conn = DatabaseManager.getConnection();
 *   // ... استخدام conn ...
 *   // لا تُغلق conn — DatabaseManager يديرها
 */
public final class DatabaseManager {

    private static final Logger log = LoggerFactory.getLogger(DatabaseManager.class);

    private static Connection connection;

    private DatabaseManager() {}

    /**
     * تهيئة قاعدة البيانات — تُستدعى مرة واحدة عند بدء التطبيق.
     * تنشئ قاعدة البيانات وكل الجداول إن لم تكن موجودة.
     */
    public static synchronized void init() {
        try {
            String url = "jdbc:sqlite:" + AppConfig.getDatabasePath().toAbsolutePath();
            connection = DriverManager.getConnection(url);
            // تحسينات الأداء
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA foreign_keys=ON");
                st.execute("PRAGMA synchronous=NORMAL");
                st.execute("PRAGMA cache_size=-8000"); // 8MB cache
            }
            createTables();
            applyMigrations();
            log.info("SQLite database initialized at: {}", AppConfig.getDatabasePath());
        } catch (SQLException e) {
            log.error("Failed to initialize database", e);
            throw new RuntimeException("Database initialization failed", e);
        }
    }

    public static synchronized Connection getConnection() {
        try {
            if (connection == null || connection.isClosed()) init();
        } catch (SQLException e) {
            log.error("Connection check failed", e);
            init();
        }
        return connection;
    }

    public static synchronized void close() {
        if (connection != null) {
            try { connection.close(); log.info("Database connection closed."); }
            catch (SQLException e) { log.error("Error closing database", e); }
        }
    }

    // ══════════════════════════════════════════════════════════
    //  DDL — إنشاء الجداول
    // ══════════════════════════════════════════════════════════

    private static void createTables() throws SQLException {
        try (Statement st = connection.createStatement()) {

            // ── الأسواق ──────────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS markets (
                    id          TEXT PRIMARY KEY,
                    name        TEXT NOT NULL,
                    wilaya      TEXT NOT NULL,
                    city        TEXT NOT NULL,
                    manager_id  TEXT NOT NULL,
                    sync_status TEXT NOT NULL DEFAULT 'pending',
                    updated_at  TEXT NOT NULL DEFAULT (datetime('now')),
                    synced_at   TEXT
                )
            """);

            // ── المستخدمون ──────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    username          TEXT PRIMARY KEY,
                    password          TEXT NOT NULL,
                    full_name         TEXT NOT NULL,
                    role              TEXT NOT NULL,
                    market_id         TEXT DEFAULT '',
                    phone             TEXT DEFAULT '',
                    email             TEXT DEFAULT '',
                    join_status       TEXT DEFAULT '',
                    join_market_id    TEXT DEFAULT '',
                    join_requested_at TEXT,
                    is_disabled       INTEGER NOT NULL DEFAULT 0,
                    last_login        TEXT,
                    sync_status       TEXT NOT NULL DEFAULT 'pending',
                    updated_at        TEXT NOT NULL DEFAULT (datetime('now')),
                    synced_at         TEXT
                )
            """);

            // ── المنتجات ─────────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS products (
                    id                 TEXT PRIMARY KEY,
                    name               TEXT NOT NULL,
                    type               TEXT NOT NULL,
                    wholesaler_id      TEXT NOT NULL,
                    wholesaler_name    TEXT NOT NULL,
                    price              REAL NOT NULL DEFAULT 0,
                    profit_margin      REAL NOT NULL DEFAULT 0,
                    quantity           INTEGER NOT NULL DEFAULT 0,
                    reserved_quantity  INTEGER NOT NULL DEFAULT 0,
                    kg_per_box         INTEGER NOT NULL DEFAULT 20,
                    box_type           TEXT NOT NULL DEFAULT 'صندوق كبير',
                    shipment_id        TEXT DEFAULT '',
                    market_id          TEXT DEFAULT '',
                    deleted            INTEGER NOT NULL DEFAULT 0,
                    sync_status        TEXT NOT NULL DEFAULT 'pending',
                    updated_at         TEXT NOT NULL DEFAULT (datetime('now')),
                    synced_at          TEXT
                )
            """);

            // ── الطلبات ──────────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS orders (
                    id              TEXT PRIMARY KEY,
                    retailer_id     TEXT NOT NULL,
                    retailer_name   TEXT NOT NULL,
                    wholesaler_id   TEXT NOT NULL,
                    wholesaler_name TEXT NOT NULL,
                    status          TEXT NOT NULL DEFAULT 'قيد الانتظار',
                    date            TEXT NOT NULL,
                    created_at      TEXT NOT NULL,
                    total_amount    REAL NOT NULL DEFAULT 0,
                    sync_status     TEXT NOT NULL DEFAULT 'pending',
                    updated_at      TEXT NOT NULL DEFAULT (datetime('now')),
                    synced_at       TEXT,
                    deleted         INTEGER NOT NULL DEFAULT 0
                )
            """);

            // ── بنود الطلبات ─────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS order_items (
                    id            INTEGER PRIMARY KEY AUTOINCREMENT,
                    order_id      TEXT NOT NULL,
                    product_id    TEXT NOT NULL,
                    product_name  TEXT NOT NULL,
                    product_type  TEXT NOT NULL DEFAULT '',
                    price         REAL NOT NULL DEFAULT 0,
                    quantity      INTEGER NOT NULL DEFAULT 0,
                    profit_margin REAL NOT NULL DEFAULT 0,
                    kg_per_box    INTEGER NOT NULL DEFAULT 20,
                    shipment_id   TEXT NOT NULL DEFAULT '',
                    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
                )
            """);

            // ── migration: إضافة shipment_id إن لم يكن موجوداً ──
            try { st.execute("ALTER TABLE order_items ADD COLUMN shipment_id TEXT NOT NULL DEFAULT ''"); }
            catch (Exception ignored) {}

            // ── migration: تعبئة shipment_id الفارغة من جدول products ──
            st.execute("""
                UPDATE order_items
                SET shipment_id = (
                    SELECT p.shipment_id FROM products p
                    WHERE p.id = order_items.product_id
                    LIMIT 1
                )
                WHERE (shipment_id IS NULL OR shipment_id = '')
                  AND product_id IN (SELECT id FROM products)
            """);

            // ── الفواتير ─────────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS invoices (
                    id               TEXT PRIMARY KEY,
                    type             TEXT NOT NULL,
                    from_name        TEXT NOT NULL,
                    to_name          TEXT NOT NULL,
                    amount           REAL NOT NULL DEFAULT 0,
                    status           TEXT NOT NULL DEFAULT 'معلقة',
                    date             TEXT NOT NULL,
                    related_order_id TEXT DEFAULT '',
                    driver_id        TEXT DEFAULT '',
                    sync_status      TEXT NOT NULL DEFAULT 'pending',
                    updated_at       TEXT NOT NULL DEFAULT (datetime('now')),
                    synced_at        TEXT
                )
            """);

            // ── الشحنات ──────────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS shipments (
                    id                    TEXT PRIMARY KEY,
                    wholesaler_id         TEXT NOT NULL,
                    wholesaler_name       TEXT NOT NULL,
                    driver_id             TEXT NOT NULL,
                    driver_name           TEXT NOT NULL,
                    driver_phone          TEXT DEFAULT '',
                    unloading_cost        REAL NOT NULL DEFAULT 0,
                    market_tax            REAL NOT NULL DEFAULT 0,
                    profit_margin_per_kg  REAL NOT NULL DEFAULT 0,
                    total_amount          REAL NOT NULL DEFAULT 0,
                    driver_net            REAL NOT NULL DEFAULT 0,
                    status                TEXT NOT NULL DEFAULT 'معلقة',
                    date                  TEXT NOT NULL,
                    sync_status           TEXT NOT NULL DEFAULT 'pending',
                    updated_at            TEXT NOT NULL DEFAULT (datetime('now')),
                    synced_at             TEXT
                )
            """);

            // ── بنود الشحنات ─────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS shipment_items (
                    id           INTEGER PRIMARY KEY AUTOINCREMENT,
                    shipment_id  TEXT NOT NULL,
                    product_name TEXT NOT NULL,
                    category     TEXT NOT NULL DEFAULT '',
                    box_type     TEXT NOT NULL DEFAULT 'صندوق كبير',
                    quantity     REAL NOT NULL DEFAULT 0,
                    price_per_kg REAL NOT NULL DEFAULT 0,
                    kg_per_box   INTEGER NOT NULL DEFAULT 20,
                    FOREIGN KEY (shipment_id) REFERENCES shipments(id) ON DELETE CASCADE
                )
            """);

            // ── تاريخ تغير السعر الخاص للشحنات ─────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS shipment_price_history (
                    id          INTEGER PRIMARY KEY AUTOINCREMENT,
                    shipment_id TEXT NOT NULL,
                    price_per_kg REAL NOT NULL,
                    kg_amount    REAL NOT NULL,
                    created_at  TEXT DEFAULT (datetime('now')),
                    FOREIGN KEY (shipment_id) REFERENCES shipments(id) ON DELETE CASCADE
                )
            """);

            // ── الإعدادات ─────────────────────────────────────────
            st.execute("""
                CREATE TABLE IF NOT EXISTS settings (
                    key         TEXT PRIMARY KEY,
                    value       TEXT NOT NULL,
                    updated_at  TEXT NOT NULL DEFAULT (datetime('now'))
                )
            """);

            // ── Indexes للأداء ────────────────────────────────────
            st.execute("CREATE INDEX IF NOT EXISTS idx_products_wholesaler ON products(wholesaler_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_products_market ON products(market_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_orders_wholesaler ON orders(wholesaler_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_orders_retailer ON orders(retailer_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_invoices_from ON invoices(from_name)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_shipments_driver ON shipments(driver_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_sync_status_prod ON products(sync_status)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_sync_status_ord ON orders(sync_status)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_sync_status_ship ON shipments(sync_status)");

            log.info("All tables created/verified successfully.");
        }
    }

    // ── Migrations — تحديثات تدريجية على هيكل الجداول ──────────────
    private static void applyMigrations() {
        // Migration 1: إضافة عمود created_at لجدول shipment_price_history
        // يضمن الترتيب بتاريخ الإنشاء الفعلي — آمن تماماً إذا كان العمود موجوداً مسبقاً
        try (Statement st = connection.createStatement()) {
            st.execute("ALTER TABLE shipment_price_history ADD COLUMN created_at TEXT DEFAULT (datetime('now'))");
            log.info("Migration: added created_at to shipment_price_history");
        } catch (SQLException ignored) {
            // العمود موجود مسبقاً — طبيعي جداً، لا شيء يُفعل
        }
        try (Statement st = connection.createStatement()) {
            st.execute("CREATE INDEX IF NOT EXISTS idx_price_history_created ON shipment_price_history(created_at ASC)");
            log.info("Migration: index idx_price_history_created ensured");
        } catch (SQLException e) {
            log.warn("Migration index creation warning (non-fatal): {}", e.getMessage());
        }
        // Migration 2: إضافة عمود deleted لجدول orders لدعم الحذف الناعم
        try (Statement st = connection.createStatement()) {
            st.execute("ALTER TABLE orders ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0");
            log.info("Migration: added deleted column to orders");
        } catch (SQLException ignored) {
            // العمود موجود مسبقاً — طبيعي
        }
        // Migration 3: إضافة عمود deleted لجدول shipments لدعم الحذف الناعم
        try (Statement st = connection.createStatement()) {
            st.execute("ALTER TABLE shipments ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0");
            log.info("Migration: added deleted column to shipments");
        } catch (SQLException ignored) {
            // العمود موجود مسبقاً — طبيعي
        }
    }
}