package com.market.db;

import com.market.model.ShipmentData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.*;

/**
 * LocalShipmentRepository — CRUD الشحنات في SQLite
 * يحفظ الشحنات مع بنودها وتاريخ السعر الخاص.
 */
public class LocalShipmentRepository {

    private static final Logger log = LoggerFactory.getLogger(LocalShipmentRepository.class);

    public List<ShipmentData> loadAll() {
        List<ShipmentData> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM shipments WHERE deleted=0 ORDER BY date DESC")) {
            while (rs.next()) {
                ShipmentData s = mapShipment(rs);
                loadItems(s);
                loadPriceHistory(s);
                list.add(s);
            }
        } catch (SQLException e) {
            log.error("loadAll shipments failed", e);
        }
        return list;
    }

    public boolean insert(ShipmentData s) {
        String sql = """
            INSERT OR REPLACE INTO shipments
            (id, wholesaler_id, wholesaler_name, driver_id, driver_name, driver_phone,
             unloading_cost, market_tax, profit_margin_per_kg, total_amount, driver_net,
             status, date, sync_status, updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,datetime('now'))
        """;
        Connection conn = DatabaseManager.getConnection();
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, s.id);
                ps.setString(2, s.wholesalerId);
                ps.setString(3, s.wholesalerName);
                ps.setString(4, s.driverId);
                ps.setString(5, s.driverName);
                ps.setString(6, s.driverPhone != null ? s.driverPhone : "");
                ps.setDouble(7, s.unloadingCost);
                ps.setDouble(8, s.marketTax);
                ps.setDouble(9, s.profitMarginPerKg);
                ps.setDouble(10, s.totalAmount);
                ps.setDouble(11, s.driverNet);
                ps.setString(12, s.status);
                ps.setString(13, s.date);
                ps.setString(14, "pending");
                ps.executeUpdate();
            }
            insertItems(conn, s);
            insertPriceHistory(conn, s);
            conn.commit();
            log.debug("Inserted shipment: {}", s.id);
            return true;
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ex) { /* ignore */ }
            log.error("Insert shipment failed: {}", s.id, e);
            return false;
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    public boolean update(ShipmentData s) {
        String sql = """
            UPDATE shipments SET
                driver_id=?, driver_name=?, driver_phone=?,
                unloading_cost=?, market_tax=?, profit_margin_per_kg=?,
                total_amount=?, driver_net=?, status=?,
                sync_status='pending', updated_at=datetime('now')
            WHERE id=?
        """;
        Connection conn = DatabaseManager.getConnection();
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, s.driverId);
                ps.setString(2, s.driverName);
                ps.setString(3, s.driverPhone != null ? s.driverPhone : "");
                ps.setDouble(4, s.unloadingCost);
                ps.setDouble(5, s.marketTax);
                ps.setDouble(6, s.profitMarginPerKg);
                ps.setDouble(7, s.totalAmount);
                ps.setDouble(8, s.driverNet);
                ps.setString(9, s.status);
                ps.setString(10, s.id);
                ps.executeUpdate();
            }
            // تحديث البنود
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shipment_items WHERE shipment_id=?")) {
                ps.setString(1, s.id); ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shipment_price_history WHERE shipment_id=?")) {
                ps.setString(1, s.id); ps.executeUpdate();
            }
            insertItems(conn, s);
            insertPriceHistory(conn, s);
            conn.commit();
            return true;
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ex) { /* ignore */ }
            log.error("Update shipment failed: {}", s.id, e);
            return false;
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    /**
     * حذف ناعم — يضع deleted=1 و sync_status='pending' بدلاً من حذف الصف.
     * يضمن رفع الحذف إلى Supabase في دورة المزامنة التالية.
     */
    public boolean delete(String id) {
        String sql = "UPDATE shipments SET deleted=1, sync_status='pending', updated_at=datetime('now') WHERE id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, id);
            int rows = ps.executeUpdate();
            log.debug("softDelete shipment {}: rows={}", id, rows);
            return rows > 0;
        } catch (SQLException e) {
            log.error("softDelete shipment failed: {}", id, e);
            return false;
        }
    }

    /** يُعيد الشحنات المحذوفة ناعماً التي لم تُرفع بعد إلى Supabase */
    public List<String> getPendingDeletes() {
        List<String> ids = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT id FROM shipments WHERE deleted=1 AND sync_status IN ('pending','failed')")) {
            while (rs.next()) ids.add(rs.getString("id"));
        } catch (SQLException e) {
            log.error("getPendingDeletes shipments failed", e);
        }
        return ids;
    }

    /** حذف فعلي من SQLite — يُستدعى فقط بعد نجاح الرفع إلى Supabase */
    public void hardDelete(String id) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(
                "DELETE FROM shipments WHERE id=?")) {
            ps.setString(1, id);
            ps.executeUpdate();
            log.debug("hardDelete shipment {}", id);
        } catch (SQLException e) {
            log.error("hardDelete shipment failed: {}", id, e);
        }
    }

    public List<ShipmentData> getPendingSync() {
        List<ShipmentData> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM shipments WHERE sync_status IN ('pending','failed')")) {
            while (rs.next()) {
                ShipmentData s = mapShipment(rs);
                loadItems(s);
                loadPriceHistory(s);
                list.add(s);
            }
        } catch (SQLException e) {
            log.error("getPendingSync shipments failed", e);
        }
        return list;
    }

    /**
     * تحديث حالة الشحنة فقط — يُستخدم عند الدفع دون إعادة كتابة كامل السجل.
     * يضبط sync_status='pending' لضمان رفع التغيير إلى Supabase.
     */
    public boolean updateStatus(String id, String status) {
        String sql = "UPDATE shipments SET status=?, sync_status='pending', updated_at=datetime('now') WHERE id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setString(2, id);
            int rows = ps.executeUpdate();
            log.debug("updateStatus shipment {}: {} → {} (rows={})", id, status, rows > 0 ? "ok" : "not found", rows);
            return rows > 0;
        } catch (SQLException e) {
            log.error("updateStatus shipment failed: {}", id, e);
            return false;
        }
    }

    public void markSynced(String id) {
        exec("UPDATE shipments SET sync_status='synced', synced_at=datetime('now') WHERE id=?", id);
    }

    public void markFailed(String id) {
        exec("UPDATE shipments SET sync_status='failed' WHERE id=?", id);
    }

    /**
     * upsertFromRemote — يُحدِّث بيانات الشحنة القادمة من Supabase.
     *
     * قواعد الدمج:
     * 1. إذا كان لدينا تغييرات محلية غير مرفوعة (sync_status=pending|failed) → نتجاهل Supabase
     * 2. إذا جاءت items من Supabase → نستخدمها
     * 3. إذا جاءت بدون items (s.items فارغة) → نحتفظ بالبنود المحلية الموجودة
     * 4. بهذا الشكل لا تُفقد بنود الشحنة أبداً حتى لو تأخر push_shipment_items
     */
    public void upsertFromRemote(ShipmentData s) {
        // تحقق أولاً: هل يوجد سجل محلي بتغييرات لم تُرفع؟
        try (PreparedStatement chk = DatabaseManager.getConnection().prepareStatement(
                "SELECT sync_status, deleted FROM shipments WHERE id=?")) {
            chk.setString(1, s.id);
            try (ResultSet rs = chk.executeQuery()) {
                if (rs.next()) {
                    String localSync = rs.getString("sync_status");
                    int deleted = rs.getInt("deleted");
                    // لا تكتب فوق شحنة محذوفة ناعماً لم تُزامن بعد
                    if (deleted == 1) {
                        log.debug("upsertFromRemote: skipping shipment {} — marked for deletion locally", s.id);
                        return;
                    }
                    if ("pending".equals(localSync) || "failed".equals(localSync)) {
                        // يوجد تغييرات محلية لم تُرفع — لا تكتب فوقها بالبيانات القديمة من Supabase
                        log.debug("upsertFromRemote: skipping shipment {} — local has unsynced changes ({})", s.id, localSync);
                        return;
                    }
                }
            }
        } catch (SQLException e) {
            log.warn("upsertFromRemote: could not check sync_status for shipment {}", s.id, e);
        }

        Connection conn = DatabaseManager.getConnection();
        String sql = """
            INSERT OR REPLACE INTO shipments
            (id, wholesaler_id, wholesaler_name, driver_id, driver_name, driver_phone,
             unloading_cost, market_tax, profit_margin_per_kg, total_amount, driver_net,
             status, date, sync_status, updated_at, synced_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,datetime('now'),datetime('now'))
        """;
        boolean wasAutoCommit = true;
        try {
            wasAutoCommit = conn.getAutoCommit();
            if (wasAutoCommit) conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, s.id);
                ps.setString(2, s.wholesalerId);
                ps.setString(3, s.wholesalerName);
                ps.setString(4, s.driverId);
                ps.setString(5, s.driverName);
                ps.setString(6, s.driverPhone != null ? s.driverPhone : "");
                ps.setDouble(7, s.unloadingCost);
                ps.setDouble(8, s.marketTax);
                ps.setDouble(9, s.profitMarginPerKg);
                ps.setDouble(10, s.totalAmount);
                ps.setDouble(11, s.driverNet);
                ps.setString(12, s.status);
                ps.setString(13, s.date);
                ps.setString(14, "synced");
                ps.executeUpdate();
            }
            // بنود الشحنة:
            // - إذا جاء Supabase ببنود فعلية → نُحدِّث (البنود اتغيرت على سيرفر آخر)
            // - إذا جاء Supabase بقائمة فارغة → نبقي البنود المحلية كما هي
            //   (يعني pushShipmentItems لم يُكتمل بعد أو لا يوجد shipment_items في Supabase)
            if (!s.items.isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shipment_items WHERE shipment_id=?")) {
                    ps.setString(1, s.id); ps.executeUpdate();
                }
                insertItems(conn, s);
            }
            // تحقق: إذا لم تكن هناك بنود محلية أصلاً → سجّل تحذيراً (مشكلة في الحفظ الأولي)
            else {
                int localCount = 0;
                try (PreparedStatement chk = conn.prepareStatement(
                        "SELECT COUNT(*) FROM shipment_items WHERE shipment_id=?")) {
                    chk.setString(1, s.id);
                    try (ResultSet rs = chk.executeQuery()) {
                        if (rs.next()) localCount = rs.getInt(1);
                    }
                }
                if (localCount == 0) {
                    log.warn("upsertFromRemote: shipment {} has NO items locally AND none from remote — data loss risk!", s.id);
                }
            }
            if (!s.specialPriceHistory.isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM shipment_price_history WHERE shipment_id=?")) {
                    ps.setString(1, s.id); ps.executeUpdate();
                }
                insertPriceHistory(conn, s);
            }
            conn.commit();
        } catch (SQLException e) {
            try { if (wasAutoCommit) conn.rollback(); } catch (SQLException ex) { /* ignore */ }
            log.error("upsertFromRemote shipment failed: {}", s.id, e);
        } finally {
            try { if (wasAutoCommit) conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    // ── Helpers ───────────────────────────────────────────────

    private void insertItems(Connection conn, ShipmentData s) throws SQLException {
        String sql = """
            INSERT INTO shipment_items (shipment_id, product_name, category, box_type, quantity, price_per_kg, kg_per_box)
            VALUES (?,?,?,?,?,?,?)
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (ShipmentData.ShipmentItem it : s.items) {
                ps.setString(1, s.id);
                ps.setString(2, it.productName);
                ps.setString(3, it.category != null ? it.category : "");
                ps.setString(4, it.boxType != null ? it.boxType : "صندوق كبير");
                ps.setDouble(5, it.quantity);
                ps.setDouble(6, it.pricePerKg);
                ps.setInt(7, it.kgPerBox);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void insertPriceHistory(Connection conn, ShipmentData s) throws SQLException {
        // نُدرج created_at بفارق زمني صغير لضمان الترتيب الصحيح عند الإدراج الجماعي
        String sql = "INSERT INTO shipment_price_history (shipment_id, price_per_kg, kg_amount, created_at) VALUES (?,?,?,datetime('now'))";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (double[] e : s.specialPriceHistory) {
                ps.setString(1, s.id);
                ps.setDouble(2, e[0]);
                ps.setDouble(3, e[1]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void loadItems(ShipmentData s) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(
                "SELECT * FROM shipment_items WHERE shipment_id=?")) {
            ps.setString(1, s.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    s.items.add(new ShipmentData.ShipmentItem(
                        rs.getString("product_name"),
                        rs.getString("category"),
                        rs.getString("box_type"),
                        rs.getDouble("quantity"),
                        rs.getDouble("price_per_kg"),
                        rs.getInt("kg_per_box")
                    ));
                }
            }
        } catch (SQLException e) {
            log.error("loadItems shipment {} failed", s.id, e);
        }
    }

    private void loadPriceHistory(ShipmentData s) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(
                "SELECT price_per_kg, kg_amount FROM shipment_price_history WHERE shipment_id=? ORDER BY id ASC")) {
            ps.setString(1, s.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    s.specialPriceHistory.add(new double[]{ rs.getDouble(1), rs.getDouble(2) });
            }
        } catch (SQLException e) {
            log.error("loadPriceHistory shipment {} failed", s.id, e);
        }
    }

    private ShipmentData mapShipment(ResultSet rs) throws SQLException {
        ShipmentData s = new ShipmentData(
            rs.getString("id"),
            rs.getString("wholesaler_id"),
            rs.getString("wholesaler_name"),
            rs.getString("driver_id"),
            rs.getString("driver_name"),
            rs.getDouble("unloading_cost"),
            rs.getDouble("market_tax")
        );
        s.driverPhone        = rs.getString("driver_phone");
        s.profitMarginPerKg  = rs.getDouble("profit_margin_per_kg");
        s.totalAmount        = rs.getDouble("total_amount");
        s.driverNet          = rs.getDouble("driver_net");
        s.status             = rs.getString("status");
        s.date               = rs.getString("date");
        return s;
    }

    private void exec(String sql, String id) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, id); ps.executeUpdate();
        } catch (SQLException e) { log.error("exec failed — {}", id, e); }
    }
}
