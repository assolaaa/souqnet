-- ============================================================
--  WholesaleMarket — إعداد Supabase الكامل (نسخة مُصلحة v2)
--  انسخ هذا الكود كاملاً في: Supabase → SQL Editor → Run
-- ============================================================

-- ── 1. حذف الجداول القديمة وإعادة إنشائها بالبنية الصحيحة ──

DROP TABLE IF EXISTS shipment_price_history CASCADE;
DROP TABLE IF EXISTS shipment_items         CASCADE;
DROP TABLE IF EXISTS order_items            CASCADE;
DROP TABLE IF EXISTS invoices               CASCADE;
DROP TABLE IF EXISTS shipments              CASCADE;
DROP TABLE IF EXISTS orders                 CASCADE;
DROP TABLE IF EXISTS products               CASCADE;
DROP TABLE IF EXISTS users                  CASCADE;
DROP TABLE IF EXISTS markets                CASCADE;
DROP TABLE IF EXISTS settings               CASCADE;

-- ── 2. الأسواق ───────────────────────────────────────────────
CREATE TABLE markets (
    id          TEXT PRIMARY KEY,
    name        TEXT NOT NULL DEFAULT '',
    wilaya      TEXT NOT NULL DEFAULT '',
    city        TEXT NOT NULL DEFAULT '',
    manager_id  TEXT NOT NULL DEFAULT '',
    sync_status TEXT NOT NULL DEFAULT 'synced',
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    synced_at   TIMESTAMPTZ
);

-- ── 3. المستخدمون ────────────────────────────────────────────
CREATE TABLE users (
    username          TEXT PRIMARY KEY,
    password          TEXT NOT NULL DEFAULT '',
    full_name         TEXT NOT NULL DEFAULT '',
    role              TEXT NOT NULL DEFAULT '',
    market_id         TEXT NOT NULL DEFAULT '',
    phone             TEXT NOT NULL DEFAULT '',
    email             TEXT NOT NULL DEFAULT '',
    join_status       TEXT NOT NULL DEFAULT '',
    join_market_id    TEXT NOT NULL DEFAULT '',
    join_requested_at TEXT,
    is_disabled       BOOLEAN NOT NULL DEFAULT false,
    last_login        TEXT,
    sync_status       TEXT NOT NULL DEFAULT 'synced',
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    synced_at         TIMESTAMPTZ
);

-- ── 4. المنتجات ──────────────────────────────────────────────
CREATE TABLE products (
    id                TEXT PRIMARY KEY,
    name              TEXT NOT NULL DEFAULT '',
    type              TEXT NOT NULL DEFAULT '',
    wholesaler_id     TEXT NOT NULL DEFAULT '',
    wholesaler_name   TEXT NOT NULL DEFAULT '',
    price             NUMERIC NOT NULL DEFAULT 0,
    profit_margin     NUMERIC NOT NULL DEFAULT 0,
    quantity          INTEGER NOT NULL DEFAULT 0,
    reserved_quantity INTEGER NOT NULL DEFAULT 0,
    kg_per_box        INTEGER NOT NULL DEFAULT 20,
    box_type          TEXT NOT NULL DEFAULT 'صندوق كبير',
    shipment_id       TEXT NOT NULL DEFAULT '',
    market_id         TEXT NOT NULL DEFAULT '',
    deleted           BOOLEAN NOT NULL DEFAULT false,
    sync_status       TEXT NOT NULL DEFAULT 'synced',
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    synced_at         TIMESTAMPTZ
);

-- ── 5. الطلبات ───────────────────────────────────────────────
CREATE TABLE orders (
    id              TEXT PRIMARY KEY,
    retailer_id     TEXT NOT NULL DEFAULT '',
    retailer_name   TEXT NOT NULL DEFAULT '',
    wholesaler_id   TEXT NOT NULL DEFAULT '',
    wholesaler_name TEXT NOT NULL DEFAULT '',
    status          TEXT NOT NULL DEFAULT 'قيد الانتظار',
    date            TEXT NOT NULL DEFAULT '',
    created_at      TEXT,
    total_amount    NUMERIC NOT NULL DEFAULT 0,
    items           JSONB NOT NULL DEFAULT '[]',
    sync_status     TEXT NOT NULL DEFAULT 'synced',
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    synced_at       TIMESTAMPTZ
);

-- ── 6. الفواتير ──────────────────────────────────────────────
CREATE TABLE invoices (
    id               TEXT PRIMARY KEY,
    type             TEXT NOT NULL DEFAULT '',
    from_name        TEXT NOT NULL DEFAULT '',
    to_name          TEXT NOT NULL DEFAULT '',
    amount           NUMERIC NOT NULL DEFAULT 0,
    status           TEXT NOT NULL DEFAULT 'معلقة',
    date             TEXT NOT NULL DEFAULT '',
    related_order_id TEXT NOT NULL DEFAULT '',
    driver_id        TEXT NOT NULL DEFAULT '',
    sync_status      TEXT NOT NULL DEFAULT 'synced',
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    synced_at        TIMESTAMPTZ
);

-- ── 7. الشحنات ───────────────────────────────────────────────
CREATE TABLE shipments (
    id                   TEXT PRIMARY KEY,
    wholesaler_id        TEXT NOT NULL DEFAULT '',
    wholesaler_name      TEXT NOT NULL DEFAULT '',
    driver_id            TEXT NOT NULL DEFAULT '',
    driver_name          TEXT NOT NULL DEFAULT '',
    driver_phone         TEXT NOT NULL DEFAULT '',
    unloading_cost       NUMERIC NOT NULL DEFAULT 0,
    market_tax           NUMERIC NOT NULL DEFAULT 0,
    profit_margin_per_kg NUMERIC NOT NULL DEFAULT 0,
    total_amount         NUMERIC NOT NULL DEFAULT 0,
    driver_net           NUMERIC NOT NULL DEFAULT 0,
    status               TEXT NOT NULL DEFAULT 'معلقة',
    date                 TEXT NOT NULL DEFAULT '',
    sync_status          TEXT NOT NULL DEFAULT 'synced',
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    synced_at            TIMESTAMPTZ
);

-- ── 7b. بنود الشحنات ✅ جديد ─────────────────────────────────
CREATE TABLE shipment_items (
    id           SERIAL PRIMARY KEY,
    shipment_id  TEXT NOT NULL REFERENCES shipments(id) ON DELETE CASCADE,
    product_name TEXT NOT NULL DEFAULT '',
    category     TEXT NOT NULL DEFAULT '',
    box_type     TEXT NOT NULL DEFAULT 'صندوق كبير',
    quantity     NUMERIC NOT NULL DEFAULT 0,
    price_per_kg NUMERIC NOT NULL DEFAULT 0,
    kg_per_box   INTEGER NOT NULL DEFAULT 20
);

-- ── 7c. تاريخ السعر الخاص للشحنات ✅ جديد ───────────────────
CREATE TABLE shipment_price_history (
    id           SERIAL PRIMARY KEY,
    shipment_id  TEXT NOT NULL REFERENCES shipments(id) ON DELETE CASCADE,
    price_per_kg NUMERIC NOT NULL DEFAULT 0,
    kg_amount    NUMERIC NOT NULL DEFAULT 0
);

-- ── 8. الإعدادات ─────────────────────────────────────────────
CREATE TABLE settings (
    key        TEXT PRIMARY KEY,
    value      TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ── 9. تعطيل RLS على كل الجداول ──────────────────────────────
ALTER TABLE markets                DISABLE ROW LEVEL SECURITY;
ALTER TABLE users                  DISABLE ROW LEVEL SECURITY;
ALTER TABLE products               DISABLE ROW LEVEL SECURITY;
ALTER TABLE orders                 DISABLE ROW LEVEL SECURITY;
ALTER TABLE invoices               DISABLE ROW LEVEL SECURITY;
ALTER TABLE shipments              DISABLE ROW LEVEL SECURITY;
ALTER TABLE shipment_items         DISABLE ROW LEVEL SECURITY;
ALTER TABLE shipment_price_history DISABLE ROW LEVEL SECURITY;
ALTER TABLE settings               DISABLE ROW LEVEL SECURITY;

-- ── 10. منح الصلاحيات الكاملة ────────────────────────────────
GRANT ALL ON markets                TO anon, authenticated;
GRANT ALL ON users                  TO anon, authenticated;
GRANT ALL ON products               TO anon, authenticated;
GRANT ALL ON orders                 TO anon, authenticated;
GRANT ALL ON invoices               TO anon, authenticated;
GRANT ALL ON shipments              TO anon, authenticated;
GRANT ALL ON shipment_items         TO anon, authenticated;
GRANT ALL ON shipment_price_history TO anon, authenticated;
GRANT ALL ON settings               TO anon, authenticated;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO anon, authenticated;

-- ── 11. تشخيص — يظهر عدد الأعمدة في كل جدول ─────────────────
SELECT table_name,
       (SELECT count(*) FROM information_schema.columns
        WHERE table_name = t.table_name AND table_schema = 'public') AS col_count
FROM information_schema.tables t
WHERE table_schema = 'public'
ORDER BY table_name;
