package com.market.db;

import com.market.model.Invoice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.*;

/** LocalInvoiceRepository — CRUD الفواتير في SQLite */
public class LocalInvoiceRepository {

    private static final Logger log = LoggerFactory.getLogger(LocalInvoiceRepository.class);

    public List<Invoice> loadAll() {
        List<Invoice> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM invoices ORDER BY date DESC")) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            log.error("loadAll invoices failed", e);
        }
        return list;
    }

    public boolean insert(Invoice inv) {
        String sql = """
            INSERT OR REPLACE INTO invoices
            (id, type, from_name, to_name, amount, status, date, related_order_id, driver_id, sync_status, updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,datetime('now'))
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, inv.id);
            ps.setString(2, inv.type);
            ps.setString(3, inv.fromName);
            ps.setString(4, inv.toName);
            ps.setDouble(5, inv.amount);
            ps.setString(6, inv.status);
            ps.setString(7, inv.date);
            ps.setString(8, inv.relatedOrderId != null ? inv.relatedOrderId : "");
            ps.setString(9, inv.driverId != null ? inv.driverId : "");
            ps.setString(10, "pending");
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("Insert invoice failed: {}", inv.id, e);
            return false;
        }
    }

    public boolean updateStatus(String id, String status) {
        String sql = "UPDATE invoices SET status=?, sync_status='pending', updated_at=datetime('now') WHERE id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, status); ps.setString(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("updateStatus invoice failed: {}", id, e);
            return false;
        }
    }

    public boolean updateStatusAndAmount(String id, String status, double amount) {
        String sql = "UPDATE invoices SET status=?, amount=?, sync_status='pending', updated_at=datetime('now') WHERE id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, status); ps.setDouble(2, amount); ps.setString(3, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("updateStatusAndAmount invoice failed: {}", id, e);
            return false;
        }
    }

    public boolean delete(String id) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement("DELETE FROM invoices WHERE id=?")) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("Delete invoice failed: {}", id, e);
            return false;
        }
    }

    public boolean deleteByShipment(String shipmentId) {
        // الفواتير مرتبطة بالشحنة عبر related_order_id بشكل غير مباشر
        // نبحث بـ related_order_id الذي يساوي shipmentId
        String sql = "DELETE FROM invoices WHERE related_order_id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, shipmentId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            log.error("deleteByShipment invoice failed: {}", shipmentId, e);
            return false;
        }
    }

    public List<Invoice> getPendingSync() {
        List<Invoice> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM invoices WHERE sync_status IN ('pending','failed')")) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            log.error("getPendingSync invoices failed", e);
        }
        return list;
    }

    public void markSynced(String id) {
        exec("UPDATE invoices SET sync_status='synced', synced_at=datetime('now') WHERE id=?", id);
    }

    public void markFailed(String id) {
        exec("UPDATE invoices SET sync_status='failed' WHERE id=?", id);
    }

    /**
     * upsertFromRemote — يُحدِّث بيانات الفاتورة القادمة من Supabase.
     * ⚠️ إذا كانت الفاتورة لها تغييرات محلية لم تُرفع (مثلاً: تم دفعها محلياً ولم يُرفع بعد)
     * نتجاهل بيانات Supabase لمنع الكتابة فوق حالة 'مدفوعة' المحلية.
     */
    public void upsertFromRemote(Invoice inv) {
        // تحقق: هل يوجد سجل محلي بتغييرات لم تُرفع؟
        try (PreparedStatement chk = DatabaseManager.getConnection().prepareStatement(
                "SELECT sync_status FROM invoices WHERE id=?")) {
            chk.setString(1, inv.id);
            try (ResultSet rs = chk.executeQuery()) {
                if (rs.next()) {
                    String localSync = rs.getString("sync_status");
                    if ("pending".equals(localSync) || "failed".equals(localSync)) {
                        log.debug("upsertFromRemote: skipping invoice {} — local has unsynced changes ({})", inv.id, localSync);
                        return;
                    }
                }
            }
        } catch (SQLException e) {
            log.warn("upsertFromRemote: could not check sync_status for invoice {}", inv.id, e);
        }

        String sql = """
            INSERT OR REPLACE INTO invoices
            (id, type, from_name, to_name, amount, status, date, related_order_id, driver_id,
             sync_status, updated_at, synced_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,datetime('now'),datetime('now'))
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, inv.id);
            ps.setString(2, inv.type);
            ps.setString(3, inv.fromName);
            ps.setString(4, inv.toName);
            ps.setDouble(5, inv.amount);
            ps.setString(6, inv.status);
            ps.setString(7, inv.date);
            ps.setString(8, inv.relatedOrderId != null ? inv.relatedOrderId : "");
            ps.setString(9, inv.driverId != null ? inv.driverId : "");
            ps.setString(10, "synced");
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("upsertFromRemote invoice failed: {}", inv.id, e);
        }
    }

    private Invoice map(ResultSet rs) throws SQLException {
        Invoice inv = new Invoice(
            rs.getString("id"),
            rs.getString("type"),
            rs.getString("from_name"),
            rs.getString("to_name"),
            rs.getDouble("amount"),
            rs.getString("related_order_id")
        );
        inv.status   = rs.getString("status");
        inv.date     = rs.getString("date");
        inv.driverId = rs.getString("driver_id");
        return inv;
    }

    private void exec(String sql, String id) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, id); ps.executeUpdate();
        } catch (SQLException e) { log.error("exec failed — {}", id, e); }
    }
}
