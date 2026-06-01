package com.market.db;

import com.market.model.Market;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.*;

/** LocalMarketRepository — CRUD الأسواق في SQLite */
public class LocalMarketRepository {

    private static final Logger log = LoggerFactory.getLogger(LocalMarketRepository.class);

    public List<Market> loadAll() {
        List<Market> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM markets")) {
            while (rs.next())
                list.add(new Market(
                    rs.getString("id"),
                    rs.getString("name"),
                    rs.getString("wilaya"),
                    rs.getString("city"),
                    rs.getString("manager_id")
                ));
        } catch (SQLException e) {
            log.error("loadAll markets failed", e);
        }
        return list;
    }

    // ✅ إصلاح 1: INSERT OR REPLACE بدلاً من INSERT OR IGNORE
    // السبب: INSERT OR IGNORE يتجاهل السجل لو موجود مسبقاً ولا يُعيد sync_status لـ pending
    public boolean insert(Market m) {
        String sql = """
            INSERT OR REPLACE INTO markets (id, name, wilaya, city, manager_id, sync_status, updated_at)
            VALUES (?,?,?,?,?,?,datetime('now'))
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, m.id);
            ps.setString(2, m.name);
            ps.setString(3, m.wilaya);
            ps.setString(4, m.city);
            ps.setString(5, m.managerId);
            ps.setString(6, "pending");
            int rows = ps.executeUpdate();
            if (rows > 0) log.debug("Inserted/replaced market: {}", m.id);
            return rows > 0;
        } catch (SQLException e) {
            log.error("Insert market failed: {}", m.id, e);
            return false;
        }
    }

    public boolean update(Market m) {
        String sql = """
            UPDATE markets SET name=?, wilaya=?, city=?, manager_id=?,
            sync_status='pending', updated_at=datetime('now') WHERE id=?
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, m.name);
            ps.setString(2, m.wilaya);
            ps.setString(3, m.city);
            ps.setString(4, m.managerId);
            ps.setString(5, m.id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("Update market failed: {}", m.id, e);
            return false;
        }
    }

    // ✅ إصلاح 2: إضافة 'failed' لقائمة المزامنة المعلقة (Retry)
    // السبب: السجلات الفاشلة كانت تُهمَل ولا تُعاد المحاولة أبداً
    public List<Market> getPendingSync() {
        List<Market> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM markets WHERE sync_status IN ('pending','failed')")) {
            while (rs.next())
                list.add(new Market(
                    rs.getString("id"), rs.getString("name"),
                    rs.getString("wilaya"), rs.getString("city"),
                    rs.getString("manager_id")
                ));
        } catch (SQLException e) { log.error("getPendingSync markets", e); }
        return list;
    }

    public void markSynced(String id) {
        exec("UPDATE markets SET sync_status='synced', synced_at=datetime('now') WHERE id=?", id);
    }

    public void markFailed(String id) {
        exec("UPDATE markets SET sync_status='failed' WHERE id=?", id);
    }

    public boolean deleteById(String id) {
        try (PreparedStatement ps = DatabaseManager.getConnection()
                .prepareStatement("DELETE FROM markets WHERE id=?")) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("deleteById market failed: {}", id, e);
            return false;
        }
    }

    public List<String> getAllIds() {
        List<String> ids = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT id FROM markets")) {
            while (rs.next()) ids.add(rs.getString("id"));
        } catch (SQLException e) { log.error("getAllIds markets failed", e); }
        return ids;
    }

    public void upsertFromRemote(Market m) {
        String sql = """
            INSERT OR REPLACE INTO markets
            (id, name, wilaya, city, manager_id, sync_status, updated_at, synced_at)
            VALUES (?,?,?,?,?,'synced',datetime('now'),datetime('now'))
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, m.id); ps.setString(2, m.name);
            ps.setString(3, m.wilaya); ps.setString(4, m.city);
            ps.setString(5, m.managerId); ps.executeUpdate();
        } catch (SQLException e) { log.error("upsertFromRemote market {}", m.id, e); }
    }

    // ── الإعدادات ─────────────────────────────────────────────

    public String getSetting(String key) {
        String sql = "SELECT value FROM settings WHERE key=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString("value");
            }
        } catch (SQLException e) { log.error("getSetting {} failed", key, e); }
        return null;
    }

    public void setSetting(String key, String value) {
        String sql = "INSERT OR REPLACE INTO settings (key, value, updated_at) VALUES (?,?,datetime('now'))";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, key); ps.setString(2, value);
            ps.executeUpdate();
        } catch (SQLException e) { log.error("setSetting {} failed", key, e); }
    }

    private void exec(String sql, String id) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, id); ps.executeUpdate();
        } catch (SQLException e) { log.error("exec failed — {}", id, e); }
    }
}
