package com.market.repository;

import com.market.model.Product;
import com.market.util.SharedData;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * ProductRepository — الوصول للمنتجات من مصدر واحد
 * لا أحد يلمس SharedData.products مباشرةً إلا من هنا
 */
public class ProductRepository {

    public List<Product> getAll() {
        // يُعيد المنتجات غير المحذوفة فقط (للعرض)
        return SharedData.products.stream()
            .filter(p -> !p.deleted)
            .collect(Collectors.toList());
    }

    public List<Product> getByWholesaler(String wholesalerId) {
        return SharedData.products.stream()
            .filter(p -> !p.deleted && p.wholesalerId.equals(wholesalerId))
            .collect(Collectors.toList());
    }

    public List<Product> getAvailableByWholesaler(String wholesalerId) {
        return SharedData.products.stream()
            .filter(p -> !p.deleted && p.wholesalerId.equals(wholesalerId) && p.quantity > 0)
            .collect(Collectors.toList());
    }

    public List<Product> getAvailableForRetailer() {
        // ✅ إصلاح: فلترة حسب marketId الخاص بتاجر التجزئة الحالي
        // حتى لا تظهر منتجات أسواق أخرى
        String retailerMarketId = "";
        com.market.util.Session session = null;
        com.market.model.UserAccount currentUser = com.market.util.Session.get();
        if (currentUser != null && currentUser.marketId != null) {
            retailerMarketId = currentUser.marketId;
        }
        final String marketId = retailerMarketId;

        return SharedData.products.stream()
            .filter(p -> !p.deleted && p.availableQuantity() > 0)
            .filter(p -> marketId.isEmpty() || marketId.equals(p.marketId))
            .collect(Collectors.toList());
    }

    public Optional<Product> findById(String id) {
        // بدون فلتر deleted — يُستخدم في حسابات الناقل والفواتير
        return SharedData.products.stream()
            .filter(p -> p.id.equals(id))
            .findFirst();
    }

    public Optional<Product> findByNameAndWholesaler(String name, String wholesalerId) {
        return SharedData.products.stream()
            .filter(p -> !p.deleted && p.wholesalerId.equals(wholesalerId) && p.name.equalsIgnoreCase(name))
            .findFirst();
    }

    /** البحث بالاسم + الشحنة — يعيد المنتج المرتبط بهذه الشحنة تحديداً */
    public Optional<Product> findByNameAndShipment(String name, String shipmentId) {
        return SharedData.products.stream()
            .filter(p -> p.shipmentId.equals(shipmentId) && p.name.equalsIgnoreCase(name))
            .findFirst();
    }

    /** كل منتجات شحنة معيّنة */
    public List<Product> getByShipment(String shipmentId) {
        // بدون فلتر deleted — يُستخدم في حسابات الشحنة والناقل
        return SharedData.products.stream()
            .filter(p -> p.shipmentId.equals(shipmentId))
            .collect(Collectors.toList());
    }

    public void add(Product product) {
        SharedData.products.add(product);
    }

    public void updateQuantityAndPrice(String id, int additionalQty, double newPrice,
                                       double newProfitMargin, int kgPerBox) {
        findById(id).ifPresent(p -> {
            p.quantity       += additionalQty;
            p.price           = newPrice;
            p.profitMargin    = newProfitMargin;
            p.kgPerBox        = kgPerBox;
        });
    }

    /** خصم من المخزون بعد قبول الطلب */
    public void deductStock(String productId, int qty) {
        findById(productId).ifPresent(p -> {
            p.quantity         = Math.max(0, p.quantity - qty);
            p.reservedQuantity = Math.max(0, p.reservedQuantity - qty);
            // ✅ تحديث SQLite فوراً لضمان عدم ضياع التغيير عند إعادة التحميل
            com.market.sync.SyncService.getInstance().products()
                .updateStock(p.id, p.quantity, p.reservedQuantity);
        });
    }

    /** رفع الحجز فقط (رفض الطلب) */
    public void releaseReservation(String productId, int qty) {
        findById(productId).ifPresent(p -> {
            p.reservedQuantity = Math.max(0, p.reservedQuantity - qty);
            // ✅ تحديث SQLite فوراً
            com.market.sync.SyncService.getInstance().products()
                .updateStock(p.id, p.quantity, p.reservedQuantity);
        });
    }

    /** حجز كمية (عند إنشاء طلب جديد) */
    public void reserve(String productId, int qty) {
        findById(productId).ifPresent(p -> {
            p.reservedQuantity += qty;
            // ✅ تحديث SQLite فوراً
            com.market.sync.SyncService.getInstance().products()
                .updateStock(p.id, p.quantity, p.reservedQuantity);
        });
    }

    public long countAvailable() {
        return SharedData.products.stream().filter(p -> !p.deleted && p.quantity > 0).count();
    }

    public long countLowStock() {
        return SharedData.products.stream()
            .filter(p -> !p.deleted && p.quantity > 0 && p.quantity <= SharedData.lowStockThreshold)
            .count();
    }

    public long countOutOfStock() {
        return SharedData.products.stream().filter(p -> !p.deleted && p.quantity == 0).count();
    }
}
