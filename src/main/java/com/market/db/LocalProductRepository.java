package com.market.db;

import com.market.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.*;

/**
 * LocalProductRepository — CRUD المنتجات في SQLite
 */
public class LocalProductRepository {

    private static final Logger log = LoggerFactory.getLogger(LocalProductRepository.class);

    public List<Product> loadAll() {
        List<Product> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM products WHERE deleted=0 OR deleted IS NULL")) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            log.error("loadAll products failed", e);
        }
        return list;
    }

    public boolean insert(Product p) {
        String sql = """
            INSERT OR REPLACE INTO products
            (id, name, type, wholesaler_id, wholesaler_name, price, profit_margin,
             quantity, reserved_quantity, kg_per_box, box_type, shipment_id,
             market_id, deleted, sync_status, updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,datetime('now'))
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, p.id);
            ps.setString(2, p.name);
            ps.setString(3, p.type);
            ps.setString(4, p.wholesalerId);
            ps.setString(5, p.wholesalerName);
            ps.setDouble(6, p.price);
            ps.setDouble(7, p.profitMargin);
            ps.setInt(8, p.quantity);
            ps.setInt(9, p.reservedQuantity);
            ps.setInt(10, p.kgPerBox);
            ps.setString(11, p.boxType);
            ps.setString(12, p.shipmentId);
            ps.setString(13, p.marketId);
            ps.setInt(14, p.deleted ? 1 : 0);
            ps.setString(15, "pending");
            int rows = ps.executeUpdate();
            if (rows > 0) log.debug("Inserted product: {}", p.id);
            return rows > 0;
        } catch (SQLException e) {
            log.error("Insert product failed: {}", p.id, e);
            return false;
        }
    }

    public boolean update(Product p) {
        String sql = """
            UPDATE products SET
                name=?, type=?, price=?, profit_margin=?, quantity=?,
                reserved_quantity=?, kg_per_box=?, box_type=?, deleted=?,
                sync_status='pending', updated_at=datetime('now')
            WHERE id=?
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, p.name);
            ps.setString(2, p.type);
            ps.setDouble(3, p.price);
            ps.setDouble(4, p.profitMargin);
            ps.setInt(5, p.quantity);
            ps.setInt(6, p.reservedQuantity);
            ps.setInt(7, p.kgPerBox);
            ps.setString(8, p.boxType);
            ps.setInt(9, p.deleted ? 1 : 0);
            ps.setString(10, p.id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("Update product failed: {}", p.id, e);
            return false;
        }
    }

    /** تحديث المخزون فقط بشكل سريع */
    public boolean updateStock(String productId, int quantity, int reserved) {
        String sql = """
            UPDATE products SET quantity=?, reserved_quantity=?,
            sync_status='pending', updated_at=datetime('now')
            WHERE id=?
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, quantity);
            ps.setInt(2, reserved);
            ps.setString(3, productId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("updateStock failed: {}", productId, e);
            return false;
        }
    }

    /** حذف منطقي (deleted=1) */
    public boolean softDelete(String id) {
        String sql = "UPDATE products SET deleted=1, sync_status='pending', updated_at=datetime('now') WHERE id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("softDelete product failed: {}", id, e);
            return false;
        }
    }

    /** حذف كل منتجات شحنة */
    public boolean softDeleteByShipment(String shipmentId) {
        String sql = "UPDATE products SET deleted=1, sync_status='pending', updated_at=datetime('now') WHERE shipment_id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, shipmentId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            log.error("softDeleteByShipment failed: {}", shipmentId, e);
            return false;
        }
    }

    public List<Product> getPendingSync() {
        List<Product> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM products WHERE sync_status IN ('pending','failed')")) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            log.error("getPendingSync products failed", e);
        }
        return list;
    }

    public void markSynced(String id) {
        exec("UPDATE products SET sync_status='synced', synced_at=datetime('now') WHERE id=?", id);
    }

    public void markFailed(String id) {
        exec("UPDATE products SET sync_status='failed' WHERE id=?", id);
    }

    public void upsertFromRemote(Product p) {
        // ✅ لا نكتب فوق المنتجات المعلقة — بياناتها الجديدة لم تصل Supabase بعد
        // نستخدم INSERT OR IGNORE للمنتجات الجديدة فقط،
        // وللموجودة نُحدِّث فقط إذا كانت sync_status='synced' أو 'failed'
        String sql = """
            INSERT INTO products
            (id, name, type, wholesaler_id, wholesaler_name, price, profit_margin,
             quantity, reserved_quantity, kg_per_box, box_type, shipment_id,
             market_id, deleted, sync_status, updated_at, synced_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,datetime('now'),datetime('now'))
            ON CONFLICT(id) DO UPDATE SET
              name=excluded.name, type=excluded.type,
              wholesaler_id=excluded.wholesaler_id, wholesaler_name=excluded.wholesaler_name,
              price=excluded.price, profit_margin=excluded.profit_margin,
              quantity=excluded.quantity, reserved_quantity=excluded.reserved_quantity,
              kg_per_box=excluded.kg_per_box, box_type=excluded.box_type,
              shipment_id=excluded.shipment_id, market_id=excluded.market_id,
              deleted=excluded.deleted, sync_status='synced',
              updated_at=datetime('now'), synced_at=datetime('now')
            WHERE products.sync_status != 'pending'
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, p.id);
            ps.setString(2, p.name);
            ps.setString(3, p.type);
            ps.setString(4, p.wholesalerId);
            ps.setString(5, p.wholesalerName);
            ps.setDouble(6, p.price);
            ps.setDouble(7, p.profitMargin);
            ps.setInt(8, p.quantity);
            ps.setInt(9, p.reservedQuantity);
            ps.setInt(10, p.kgPerBox);
            ps.setString(11, p.boxType);
            ps.setString(12, p.shipmentId);
            ps.setString(13, p.marketId);
            ps.setInt(14, p.deleted ? 1 : 0);
            ps.setString(15, "synced");
            ps.executeUpdate(); // ✅ إصلاح BUG حرج: كان مفقوداً — البيانات لم تُحفظ في SQLite أبداً
            log.debug("upsertFromRemote product saved: {}", p.id);
        } catch (SQLException e) {
            log.error("upsertFromRemote product failed: {}", p.id, e);
        }
    }

    private Product map(ResultSet rs) throws SQLException {
        Product p = new Product(
            rs.getString("id"),
            rs.getString("name"),
            rs.getString("type"),
            rs.getDouble("price"),
            rs.getInt("quantity"),
            rs.getString("wholesaler_id"),
            rs.getString("wholesaler_name")
        );
        p.profitMargin      = rs.getDouble("profit_margin");
        p.reservedQuantity  = rs.getInt("reserved_quantity");
        p.kgPerBox          = rs.getInt("kg_per_box");
        p.boxType           = notNull(rs.getString("box_type"), "صندوق كبير");
        p.shipmentId        = notNull(rs.getString("shipment_id"), "");
        p.marketId          = notNull(rs.getString("market_id"), "");
        p.deleted           = rs.getInt("deleted") == 1;
        return p;
    }

    private String notNull(String s, String def) { return (s == null || s.isBlank()) ? def : s; }

    private void exec(String sql, String id) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("exec failed: {} — {}", sql, id, e);
        }
    }
}
