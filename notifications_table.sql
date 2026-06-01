-- ============================================================
--  إضافة جدول الإشعارات الموحّد
--  انسخ هذا في: Supabase → SQL Editor → Run
-- ============================================================

-- ── إنشاء جدول الإشعارات ──────────────────────────────────
CREATE TABLE IF NOT EXISTS notifications (
    id           TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    target_user  TEXT NOT NULL,
    title        TEXT NOT NULL DEFAULT '',
    message      TEXT NOT NULL DEFAULT '',
    type         TEXT NOT NULL DEFAULT 'info',
    time         TEXT NOT NULL DEFAULT '',
    date         TEXT NOT NULL DEFAULT '',
    target_page  TEXT NOT NULL DEFAULT '',
    read         BOOLEAN NOT NULL DEFAULT false,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ── تعطيل RLS ────────────────────────────────────────────────
ALTER TABLE notifications DISABLE ROW LEVEL SECURITY;

-- ── منح الصلاحيات ────────────────────────────────────────────
GRANT ALL ON notifications TO anon, authenticated;

-- ── Index للأداء (جلب إشعارات مستخدم محدد بسرعة) ────────────
CREATE INDEX IF NOT EXISTS idx_notif_target_user ON notifications(target_user);
CREATE INDEX IF NOT EXISTS idx_notif_created_at  ON notifications(created_at DESC);

-- ── تأكيد ────────────────────────────────────────────────────
SELECT 'notifications table ready ✅' AS status;
