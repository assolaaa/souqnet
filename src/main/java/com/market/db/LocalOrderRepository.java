package com.market.db;

import com.market.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * LocalOrderRepository — CRUD الطلبات في SQLite
 * يحفظ الطلبات مع بنودها في جدولين: orders + order_items
 */
public class LocalOrderRepository {

    private static final Logger log = LoggerFactory.getLogger(LocalOrderRepository.class);

    public List<Order> loadAll() {
        List<Order> list = new ArrayList<>();
        // ✅ إصلاح: استبعاد الطلبات المحذوفة ناعماً
        String sql = "SELECT * FROM orders WHERE deleted=0 ORDER BY created_at DESC";
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Order o = mapOrder(rs);
                loadItems(o);
                list.add(o);
            }
        } catch (SQLException e) {
            log.error("loadAll orders failed", e);
        }
        return list;
    }

    /** ✅ إصلاح: حذف ناعم — يضع deleted=1 ويجدول المزامنة بدلاً من الحذف الفوري */
    public boolean softDelete(String orderId) {
        String sql = "UPDATE orders SET deleted=1, sync_status='pending', updated_at=datetime('now') WHERE id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, orderId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("softDelete order failed: {}", orderId, e);
            return false;
        }
    }

    /** جلب الطلبات المجدولة للحذف من Supabase */
    public List<String> getPendingDeleteIds() {
        List<String> ids = new ArrayList<>();
        String sql = "SELECT id FROM orders WHERE deleted=1 AND sync_status='pending'";
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) ids.add(rs.getString("id"));
        } catch (SQLException e) {
            log.error("getPendingDeleteIds failed", e);
        }
        return ids;
    }

    /** حذف فعلي من SQLite بعد نجاح الحذف من Supabase */
    public boolean hardDelete(String orderId) {
        // CASCADE يحذف order_items تلقائياً
        String sql = "DELETE FROM orders WHERE id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, orderId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("hardDelete order failed: {}", orderId, e);
            return false;
        }
    }

    public boolean insert(Order o) {
        String sql = """
            INSERT OR REPLACE INTO orders
            (id, retailer_id, retailer_name, wholesaler_id, wholesaler_name,
             status, date, created_at, total_amount, sync_status, updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,datetime('now'))
        """;
        Connection conn = DatabaseManager.getConnection();
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, o.id);
                ps.setString(2, o.retailerId);
                ps.setString(3, o.retailerName);
                ps.setString(4, o.wholesalerId);
                ps.setString(5, o.wholesalerName);
                ps.setString(6, o.status);
                ps.setString(7, o.date);
                ps.setString(8, o.createdAt != null ? o.createdAt.toString() : LocalDateTime.now().toString());
                ps.setDouble(9, o.totalAmount);
                ps.setString(10, "pending");
                ps.executeUpdate();
            }
            insertItems(conn, o);
            conn.commit();
            log.debug("Inserted order: {}", o.id);
            return true;
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ex) { /* ignore */ }
            log.error("Insert order failed: {}", o.id, e);
            return false;
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    public boolean updateStatus(String orderId, String status) {
        String sql = """
            UPDATE orders SET status=?, sync_status='pending', updated_at=datetime('now')
            WHERE id=?
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setString(2, orderId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("updateStatus order failed: {}", orderId, e);
            return false;
        }
    }

    /** جلب الطلبات التي تحتاج مزامنة (إنشاء/تعديل) — لا تشمل المحذوفة ناعماً */

    public List<Order> getPendingSync() {
        List<Order> list = new ArrayList<>();
        // ✅ إصلاح: استبعاد الطلبات المحذوفة ناعماً (تُعالج عبر getPendingDeleteIds)
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM orders WHERE sync_status IN ('pending','failed') AND deleted=0")) {
            while (rs.next()) {
                Order o = mapOrder(rs);
                loadItems(o);
                list.add(o);
            }
        } catch (SQLException e) {
            log.error("getPendingSync orders failed", e);
        }
        return list;
    }

    public void markSynced(String id) {
        exec("UPDATE orders SET sync_status='synced', synced_at=datetime('now') WHERE id=?", id);
    }

    public void markFailed(String id) {
        exec("UPDATE orders SET sync_status='failed' WHERE id=?", id);
    }

    public void upsertFromRemote(Order o) {
        // ✅ إصلاح: لا نُعيد الكتابة فوق الطلبات المحذوفة ناعماً
        try (PreparedStatement chk = DatabaseManager.getConnection().prepareStatement(
                "SELECT deleted FROM orders WHERE id=?")) {
            chk.setString(1, o.id);
            ResultSet rs = chk.executeQuery();
            if (rs.next() && rs.getInt("deleted") == 1) {
                log.debug("upsertFromRemote: skipping soft-deleted order {}", o.id);
                return;
            }
        } catch (SQLException ignored) {}

        Connection conn = DatabaseManager.getConnection();
        String sql = """
            INSERT OR REPLACE INTO orders
            (id, retailer_id, retailer_name, wholesaler_id, wholesaler_name,
             status, date, created_at, total_amount, sync_status, updated_at, synced_at, deleted)
            VALUES (?,?,?,?,?,?,?,?,?,?,datetime('now'),datetime('now'),0)
        """;
        boolean wasAutoCommit = true;
        try {
            wasAutoCommit = conn.getAutoCommit();
            if (wasAutoCommit) conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, o.id);
                ps.setString(2, o.retailerId);
                ps.setString(3, o.retailerName);
                ps.setString(4, o.wholesalerId);
                ps.setString(5, o.wholesalerName);
                ps.setString(6, o.status);
                ps.setString(7, o.date);
                ps.setString(8, o.createdAt != null ? o.createdAt.toString() : "");
                ps.setDouble(9, o.totalAmount);
                ps.setString(10, "synced");
                ps.executeUpdate();
            }
            // حذف البنود القديمة وإعادة إدراجها
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM order_items WHERE order_id=?")) {
                ps.setString(1, o.id);
                ps.executeUpdate();
            }
            insertItems(conn, o);
            if (wasAutoCommit) conn.commit();
        } catch (SQLException e) {
            try { if (wasAutoCommit) conn.rollback(); } catch (SQLException ex) { /* ignore */ }
            log.error("upsertFromRemote order failed: {}", o.id, e);
        } finally {
            try { if (wasAutoCommit) conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    // ── Helpers ───────────────────────────────────────────────

    private void insertItems(Connection conn, Order o) throws SQLException {
        String sql = """
            INSERT INTO order_items
            (order_id, product_id, product_name, product_type, price, quantity, profit_margin, kg_per_box, shipment_id)
            VALUES (?,?,?,?,?,?,?,?,?)
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Order.OrderItem it : o.items) {
                ps.setString(1, o.id);
                ps.setString(2, it.productId);
                ps.setString(3, it.productName);
                ps.setString(4, it.productType != null ? it.productType : "");
                ps.setDouble(5, it.price);
                ps.setInt(6, it.quantity);
                ps.setDouble(7, it.profitMargin);
                ps.setInt(8, it.kgPerBox);
                ps.setString(9, it.shipmentId != null ? it.shipmentId : "");
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void loadItems(Order o) {
        String sql = "SELECT * FROM order_items WHERE order_id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, o.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Order.OrderItem it = new Order.OrderItem(
                        rs.getString("product_id"),
                        rs.getString("product_name"),
                        rs.getString("product_type"),
                        rs.getDouble("price"),
                        rs.getInt("quantity"),
                        rs.getDouble("profit_margin"),
                        rs.getInt("kg_per_box"),
                        rs.getString("shipment_id")
                    );
                    o.items.add(it);
                }
            }
        } catch (SQLException e) {
            log.error("loadItems for order {} failed", o.id, e);
        }
    }

    private Order mapOrder(ResultSet rs) throws SQLException {
        Order o = new Order(
            rs.getString("id"),
            rs.getString("retailer_id"),
            rs.getString("retailer_name"),
            rs.getString("wholesaler_id"),
            rs.getString("wholesaler_name")
        );
        o.status      = rs.getString("status");
        o.date        = rs.getString("date");
        o.totalAmount = rs.getDouble("total_amount");
        String ca = rs.getString("created_at");
        if (ca != null) try { o.createdAt = LocalDateTime.parse(ca); } catch (Exception ignored) {}
        return o;
    }

    private void exec(String sql, String id) {
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("exec failed — {}", id, e);
        }
    }

    /** ✅ جلب معرّفات الطلبات المرتبطة بشحنة معينة عبر جدول order_items و products */
    public java.util.Set<String> getOrderIdsByShipment(String shipmentId) {
        java.util.Set<String> ids = new java.util.HashSet<>();
        String sql = """
            SELECT DISTINCT oi.order_id
            FROM order_items oi
            JOIN products p ON p.id = oi.product_id
            WHERE p.shipment_id = ?
        """;
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, shipmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getString("order_id"));
            }
        } catch (SQLException e) {
            log.warn("getOrderIdsByShipment SQL failed, using in-memory fallback: {}", e.getMessage());
            for (com.market.model.Order o : com.market.util.SharedData.orders) {
                for (com.market.model.Order.OrderItem oi : o.items) {
                    boolean found = com.market.util.SharedData.products.stream()
                        .anyMatch(p -> p.id.equals(oi.productId) && shipmentId.equals(p.shipmentId));
                    if (found) { ids.add(o.id); break; }
                }
            }
        }
        return ids;
    }

    /**
     * ✅ حساب مجموع فواتير البيع (تجار التجزئة) لشحنة معينة مباشرة من SQLite
     * استعلام JOIN واحد: invoices → orders → order_items → products
     * يضمن نتائج صحيحة بغض النظر عن حالة الذاكرة
     */
    public double getRetailInvoicesTotalForShipment(String shipmentId) {
        // ✅ يحسب مجموع فواتير تجار التجزئة لهذه الشحنة فقط
        //
        // المشكلة: طلب واحد قد يحتوي منتجات من شحنات مختلفة، والفاتورة تحمل totalAmount الكلي.
        // الحل: نحسب نسبة قيمة منتجات هذه الشحنة من مجموع الطلب، ونضرب في مبلغ الفاتورة.
        //
        // الشروط:
        //   1. الفاتورة من نوع 'بيع'
        //   2. الطلب غير محذوف (deleted = 0)
        //   3. الطلب مكتمل فقط (status = 'مكتمل') — يستبعد 'ملغي' و'مرفوض'
        //   4. لكل طلب: نأخذ MAX(amount) لتفادي أي تكرار في جدول invoices
        //   5. يدعم الطلبات القديمة (shipment_id في order_items فارغ) والجديدة معاً

        // الخطوة 1: جلب الطلبات المكتملة التي تحتوي منتجاً من هذه الشحنة
        String sqlOrders = """
            SELECT DISTINCT o.id AS order_id,
                   MAX(inv.amount) AS inv_amount
            FROM orders o
            JOIN invoices inv ON inv.related_order_id = o.id
            WHERE inv.type = 'بيع'
              AND o.deleted = 0
              AND o.status = 'مكتمل'
              AND o.id IN (
                  SELECT DISTINCT oi.order_id
                  FROM order_items oi
                  JOIN products p ON p.id = oi.product_id
                  WHERE p.shipment_id = ?
                  UNION
                  SELECT DISTINCT oi2.order_id
                  FROM order_items oi2
                  WHERE oi2.shipment_id = ?
              )
            GROUP BY o.id
        """;

        // الخطوة 2: لكل طلب، احسب نسبة قيمة منتجات هذه الشحنة من إجمالي الطلب
        String sqlRatio = """
            SELECT
                COALESCE(SUM(CASE
                    WHEN (oi.shipment_id = ? OR p.shipment_id = ?)
                    THEN oi.price * oi.quantity
                    ELSE 0
                END), 0.0) AS ship_amount,
                COALESCE(SUM(oi.price * oi.quantity), 0.0) AS total_amount
            FROM order_items oi
            LEFT JOIN products p ON p.id = oi.product_id
            WHERE oi.order_id = ?
        """;

        double grandTotal = 0.0;
        try (PreparedStatement psOrders = DatabaseManager.getConnection().prepareStatement(sqlOrders)) {
            psOrders.setString(1, shipmentId);
            psOrders.setString(2, shipmentId);
            try (ResultSet rsOrders = psOrders.executeQuery()) {
                while (rsOrders.next()) {
                    String orderId   = rsOrders.getString("order_id");
                    double invAmount = rsOrders.getDouble("inv_amount");
                    if (invAmount <= 0) continue;

                    try (PreparedStatement psRatio = DatabaseManager.getConnection().prepareStatement(sqlRatio)) {
                        psRatio.setString(1, shipmentId);
                        psRatio.setString(2, shipmentId);
                        psRatio.setString(3, orderId);
                        try (ResultSet rsRatio = psRatio.executeQuery()) {
                            if (rsRatio.next()) {
                                double shipAmt  = rsRatio.getDouble("ship_amount");
                                double totalAmt = rsRatio.getDouble("total_amount");
                                if (totalAmt > 0.01) {
                                    // نسبة منتجات هذه الشحنة × مبلغ الفاتورة
                                    grandTotal += invAmount * (shipAmt / totalAmt);
                                }
                            }
                        }
                    }
                }
            }
        } catch (SQLException e) {
            log.error("getRetailInvoicesTotalForShipment failed for {}: {}", shipmentId, e.getMessage());
        }
        return grandTotal;
    }
}