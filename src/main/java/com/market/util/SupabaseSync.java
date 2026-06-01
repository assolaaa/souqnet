package com.market.util;

import com.market.model.*;
import com.market.sync.SyncService;

/**
 * SupabaseSync — واجهة التوافق مع الكود القديم
 *
 * كل الاستدعاءات تُوجَّه الآن إلى SyncService الذي يحفظ محلياً أولاً
 * ثم يرفع إلى Supabase عند توفر الإنترنت (Offline-First).
 *
 * لا تستخدم هذا الكلاس في الكود الجديد — استخدم SyncService مباشرةً.
 */
public class SupabaseSync {

    private SupabaseSync() {}

    // ── المنتجات ──────────────────────────────────────────────
    public static void saveProduct(Product p) {
        SyncService.getInstance().products().insert(p);
    }

    public static void updateProductStock(Product p) {
        SyncService.getInstance().products().updateStock(p.id, p.quantity, p.reservedQuantity);
    }

    public static void deleteProduct(String id) {
        SyncService.getInstance().products().softDelete(id);
    }

    public static void deleteProductsByShipment(String shipmentId) {
        SyncService.getInstance().products().softDeleteByShipment(shipmentId);
    }

    // ── الطلبات ───────────────────────────────────────────────
    public static void saveOrder(Order o) {
        SyncService.getInstance().orders().insert(o);
    }

    public static void updateOrderStatus(Order o) {
        SyncService.getInstance().orders().updateStatus(o.id, o.status);
    }

    public static void deleteOrder(String id) {
        // ✅ إصلاح: حذف ناعم أولاً — يُحذف من Supabase في دورة المزامنة التالية
        SyncService.getInstance().orders().softDelete(id);
    }

    // ── الفواتير ──────────────────────────────────────────────
    public static void saveInvoice(Invoice inv) {
        SyncService.getInstance().invoices().insert(inv);
    }

    public static void updateInvoiceStatus(Invoice inv) {
        SyncService.getInstance().invoices().updateStatusAndAmount(inv.id, inv.status, inv.amount);
    }

    public static void deleteInvoice(String id) {
        SyncService.getInstance().invoices().delete(id);
    }

    public static void deleteInvoiceByShipment(String shipmentId) {
        SyncService.getInstance().invoices().deleteByShipment(shipmentId);
    }

    // ── الشحنات ───────────────────────────────────────────────
    public static void saveShipment(ShipmentData s) {
        SyncService.getInstance().shipments().insert(s);
    }

    public static void updateShipment(ShipmentData s) {
        SyncService.getInstance().shipments().update(s);
    }

    public static void deleteShipment(String id) {
        SyncService.getInstance().shipments().delete(id);
    }

    // ── المستخدمون ────────────────────────────────────────────
    public static void saveUser(UserAccount u) {
        SyncService.getInstance().users().insert(u);
    }

    public static void updateUser(UserAccount u) {
        SyncService.getInstance().users().update(u);
    }

    public static void updateUserLogin(String username) {
        // ✅ إصلاح: push فوري إلى Supabase لضمان حساب Online/Offline بدقة على كل الأجهزة
        SyncService.getInstance().updateLastLoginImmediate(username);
    }

    public static void deleteUser(String username) {
        SyncService.getInstance().users().disable(username);
    }

    // ── الأسواق ───────────────────────────────────────────────
    /**
     * saveMarket — Supabase-First: يكتب في Supabase أولاً ثم يُحدِّث الـ Cache
     * للحصول على نتيجة async استخدم SyncService.saveMarketToSupabase() مباشرة
     */
    public static void saveMarket(Market m) {
        SyncService.getInstance().saveMarketToSupabase(m);
    }

    public static void updateMarket(Market m) {
        SyncService.getInstance().updateMarketInSupabase(m);
    }

    public static void deleteMarket(String marketId) {
        SyncService.getInstance().deleteMarketFromSupabase(marketId);
    }

    // ── الإعدادات ─────────────────────────────────────────────
    public static void saveSpecialPrice(double price) {
        SyncService.getInstance().markets().setSetting("special_price", String.valueOf(price));
    }

    public static void saveLowStockThreshold(int threshold) {
        SyncService.getInstance().markets().setSetting("low_stock_threshold", String.valueOf(threshold));
    }

    // ── طلبات الانضمام ────────────────────────────────────────

    /**
     * saveJoinRequest — حفظ طلب انضمام تاجر جملة أو ناقل.
     * يحفظ المستخدم مع حالة pending — السجل نفسه يُمثل الطلب.
     */
    public static void saveJoinRequest(String reqId, UserAccount u, Market m) {
        // طلب الانضمام يُخزَّن ضمن بيانات المستخدم (join_status=pending)
        SyncService.getInstance().users().insert(u);
    }

    /**
     * approveUserJoin — قبول طلب انضمام.
     * يُحدِّث المستخدم محلياً وفي Supabase (join_status=approved).
     */
    public static void approveUserJoin(UserAccount u) {
        SyncService.getInstance().users().update(u);
    }

    /**
     * rejectUserJoin — رفض طلب انضمام.
     * يُحدِّث المستخدم محلياً وفي Supabase (join_status=rejected).
     */
    public static void rejectUserJoin(UserAccount u) {
        SyncService.getInstance().users().update(u);
    }

    /**
     * updateJoinRequest — تحديث حالة طلب انضمام.
     */
    public static void updateJoinRequest(String id, String status) {
        UserAccount u = UserAccount.DB.stream()
            .filter(a -> a.username.equals(id))
            .findFirst().orElse(null);
        if (u != null) SyncService.getInstance().users().update(u);
    }

}
