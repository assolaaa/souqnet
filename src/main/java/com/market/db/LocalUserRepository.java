package com.market.db;

import com.market.model.UserAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * LocalUserRepository — CRUD المستخدمين في SQLite
 * sync_status يُضبط تلقائياً: pending عند الإنشاء/التعديل.
 */
public class LocalUserRepository {

    private static final Logger log = LoggerFactory.getLogger(LocalUserRepository.class);

    // ── LOAD ALL ─────────────────────────────────────────────
    public List<UserAccount> loadAll() {
        List<UserAccount> list = new ArrayList<>();
        String sql = "SELECT * FROM users";
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            log.error("loadAll users failed", e);
        }
        return list;
    }

    // ── INSERT ────────────────────────────────────────────────
    // ✅ إصلاح 1: INSERT OR REPLACE بدلاً من INSERT OR IGNORE
    // السبب: INSERT OR IGNORE يتجاهل الحساب لو موجود ولا يُعيد sync_status لـ pending
    public boolean insert(UserAccount u) {
        String sql = """
            INSERT OR REPLACE INTO users
            (username, password, full_name, role, market_id, phone, email,
             join_status, join_market_id, join_requested_at, is_disabled,
             last_login, sync_status, updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,datetime('now'))
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, u.username);
            ps.setString(2, u.password);
            ps.setString(3, u.fullName);
            ps.setString(4, u.role);
            ps.setString(5, u.marketId);
            ps.setString(6, u.phone);
            ps.setString(7, u.email);
            ps.setString(8, u.joinStatus);
            ps.setString(9, u.joinMarketId);
            ps.setString(10, u.joinRequestedAt != null ? u.joinRequestedAt.toString() : null);
            ps.setInt(11, u.isDisabled ? 1 : 0);
            ps.setString(12, u.lastLogin != null ? u.lastLogin.toString() : null);
            ps.setString(13, "pending");
            int rows = ps.executeUpdate();
            if (rows > 0) log.debug("Inserted/replaced user: {}", u.username);
            return rows > 0;
        } catch (SQLException e) {
            log.error("Insert user failed: {}", u.username, e);
            return false;
        }
    }

    // ── UPDATE ────────────────────────────────────────────────
    public boolean update(UserAccount u) {
        String sql = """
            UPDATE users SET
                password=?, full_name=?, role=?, market_id=?, phone=?, email=?,
                join_status=?, join_market_id=?, join_requested_at=?,
                is_disabled=?, last_login=?,
                sync_status='pending', updated_at=datetime('now')
            WHERE username=?
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, u.password);
            ps.setString(2, u.fullName);
            ps.setString(3, u.role);
            ps.setString(4, u.marketId);
            ps.setString(5, u.phone);
            ps.setString(6, u.email);
            ps.setString(7, u.joinStatus);
            ps.setString(8, u.joinMarketId);
            ps.setString(9, u.joinRequestedAt != null ? u.joinRequestedAt.toString() : null);
            ps.setInt(10, u.isDisabled ? 1 : 0);
            ps.setString(11, u.lastLogin != null ? u.lastLogin.toString() : null);
            ps.setString(12, u.username);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("Update user failed: {}", u.username, e);
            return false;
        }
    }

    // ── UPDATE LAST LOGIN ─────────────────────────────────────
    public boolean updateLastLogin(String username) {
        String sql = """
            UPDATE users SET last_login=datetime('now'),
            sync_status='pending', updated_at=datetime('now')
            WHERE username=?
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, username);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("updateLastLogin failed: {}", username, e);
            return false;
        }
    }

    // ── DELETE (soft disable) ─────────────────────────────────
    public boolean disable(String username) {
        String sql = "UPDATE users SET is_disabled=1, sync_status='pending', updated_at=datetime('now') WHERE username=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, username);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("Disable user failed: {}", username, e);
            return false;
        }
    }

    // ── PENDING SYNC ──────────────────────────────────────────
    // ✅ إصلاح 2: إضافة 'failed' — يُعيد المحاولة للسجلات الفاشلة
    public List<UserAccount> getPendingSync() {
        List<UserAccount> list = new ArrayList<>();
        String sql = "SELECT * FROM users WHERE sync_status IN ('pending','failed')";
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            log.error("getPendingSync users failed", e);
        }
        return list;
    }

    // ── MARK SYNCED ───────────────────────────────────────────
    public void markSynced(String username) {
        String sql = "UPDATE users SET sync_status='synced', synced_at=datetime('now') WHERE username=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, username);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("markSynced user failed: {}", username, e);
        }
    }

    public void markFailed(String username) {
        String sql = "UPDATE users SET sync_status='failed' WHERE username=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, username);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("markFailed user failed: {}", username, e);
        }
    }

    // ── UPSERT (من Supabase أثناء المزامنة) ──────────────────
    public void upsertFromRemote(UserAccount u) {
        // ✅ إصلاح: إذا وصل last_login من Supabase نحفظه، وإذا كان null نحافظ على القيمة المحلية
        String sql = u.lastLogin != null
            ? """
                INSERT OR REPLACE INTO users
                (username, password, full_name, role, market_id, phone, email,
                 join_status, join_market_id, join_requested_at, is_disabled,
                 last_login, sync_status, updated_at, synced_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,'synced',datetime('now'),datetime('now'))
              """
            : """
                INSERT INTO users
                (username, password, full_name, role, market_id, phone, email,
                 join_status, join_market_id, join_requested_at, is_disabled,
                 last_login, sync_status, updated_at, synced_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,'synced',datetime('now'),datetime('now'))
                ON CONFLICT(username) DO UPDATE SET
                  password=excluded.password, full_name=excluded.full_name,
                  role=excluded.role, market_id=excluded.market_id,
                  phone=excluded.phone, email=excluded.email,
                  join_status=excluded.join_status, join_market_id=excluded.join_market_id,
                  join_requested_at=excluded.join_requested_at,
                  is_disabled=excluded.is_disabled,
                  last_login=COALESCE(users.last_login, excluded.last_login),
                  sync_status='synced', updated_at=datetime('now'), synced_at=datetime('now')
              """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, u.username);
            ps.setString(2, u.password);
            ps.setString(3, u.fullName);
            ps.setString(4, u.role);
            ps.setString(5, u.marketId);
            ps.setString(6, u.phone);
            ps.setString(7, u.email);
            ps.setString(8, u.joinStatus);
            ps.setString(9, u.joinMarketId);
            ps.setString(10, u.joinRequestedAt != null ? u.joinRequestedAt.toString() : null);
            ps.setInt(11, u.isDisabled ? 1 : 0);
            ps.setString(12, u.lastLogin != null ? u.lastLogin.toString() : null);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("upsertFromRemote user failed: {}", u.username, e);
        }
    }

    // ── Mapper ────────────────────────────────────────────────
    private UserAccount map(ResultSet rs) throws SQLException {
        UserAccount u = new UserAccount(
            rs.getString("username"),
            rs.getString("password"),
            rs.getString("full_name"),
            rs.getString("role")
        );
        u.marketId     = notNull(rs.getString("market_id"));
        u.phone        = notNull(rs.getString("phone"));
        u.email        = notNull(rs.getString("email"));
        u.joinStatus   = notNull(rs.getString("join_status"));
        u.joinMarketId = notNull(rs.getString("join_market_id"));
        u.isDisabled   = rs.getInt("is_disabled") == 1;
        String jra = rs.getString("join_requested_at");
        if (jra != null) try { u.joinRequestedAt = LocalDateTime.parse(jra); } catch (Exception ignored) {}
        String ll = rs.getString("last_login");
        if (ll != null) try { u.lastLogin = LocalDateTime.parse(ll); } catch (Exception ignored) {}
        return u;
    }

    private String notNull(String s) { return s == null ? "" : s; }
}
