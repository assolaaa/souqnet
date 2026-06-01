package com.market.viewmodel;

import com.market.model.*;
import com.market.repository.*;
import com.market.util.*;
import com.market.util.SupabaseSync;

import java.util.*;
import java.util.stream.Collectors;

/**
 * RetailerViewModel — منطق أعمال تاجر التجزئة
 */
public class RetailerViewModel {

    private final ProductRepository  productRepo  = new ProductRepository();
    private final OrderRepository    orderRepo    = new OrderRepository();
    private final InvoiceRepository  invoiceRepo  = new InvoiceRepository();

    private final String uid;
    private final String name;

    // سلة التسوق (in-memory)
    private final Map<Product, Integer> cart = new LinkedHashMap<>();

    public RetailerViewModel() {
        this.uid  = Session.get().username;
        this.name = Session.getName();
    }

    // ══════════════════════════════════════════════════════════
    //  BROWSE — تصفح المنتجات
    // ══════════════════════════════════════════════════════════

    public List<Product> browseProducts(String wholesalerFilter, String typeFilter, String keyword) {
        return productRepo.getAvailableForRetailer().stream()
            .filter(p -> wholesalerFilter.equals("الكل") || p.wholesalerName.equals(wholesalerFilter))
            .filter(p -> typeFilter.equals("الكل") || p.type.equals(typeFilter))
            .filter(p -> keyword.isEmpty() || p.name.toLowerCase().contains(keyword))
            .collect(Collectors.toList());
    }

    public List<String> getAvailableWholesalers() {
        List<String> result = new ArrayList<>();
        result.add("الكل");
        productRepo.getAvailableForRetailer().stream()
            .map(p -> p.wholesalerName).distinct().forEach(result::add);
        return result;
    }

    // ══════════════════════════════════════════════════════════
    //  CART
    // ══════════════════════════════════════════════════════════

    public void addToCart(Product product, int qty) {
        cart.merge(product, qty, Integer::sum);
    }

    public void removeFromCart(Product product) {
        cart.remove(product);
    }

    public void clearCart() {
        cart.clear();
    }

    public Map<Product, Integer> getCart() {
        return Collections.unmodifiableMap(cart);
    }

    public boolean isCartEmpty() {
        return cart.isEmpty();
    }

    public double getCartTotal() {
        return cart.entrySet().stream()
            .mapToDouble(e -> e.getKey().retailPrice() * e.getValue()).sum();
    }

    /** تقديم الطلب */
    public void placeOrder() {
        // تجميع البنود حسب تاجر الجملة
        Map<String, List<Map.Entry<Product, Integer>>> grouped = new LinkedHashMap<>();
        for (Map.Entry<Product, Integer> e : cart.entrySet()) {
            grouped.computeIfAbsent(e.getKey().wholesalerId, k -> new ArrayList<>()).add(e);
        }

        for (Map.Entry<String, List<Map.Entry<Product, Integer>>> g : grouped.entrySet()) {
            String wId   = g.getKey();
            String wName = g.getValue().get(0).getKey().wholesalerName;

            Order order = new Order(SharedData.genId("ORD-"), uid, name, wId, wName);
            for (Map.Entry<Product, Integer> item : g.getValue()) {
                Product p = item.getKey();
                int qty   = item.getValue();
                order.items.add(new Order.OrderItem(
                    p.id, p.name, p.type, p.retailPrice(), qty,
                    p.profitMargin, p.kgPerBox, p.shipmentId));
                productRepo.reserve(p.id, qty);
            }
            order.calcTotal();
            orderRepo.add(order);

            SharedData.notifyUser(wId, SharedData.NOTIF_NEW_ORDER,
                "📦 طلب جديد!",
                name + " طلب " + order.itemsSummary()
                    + " بمجموع " + String.format("%.2f دج", order.totalAmount),
                "info");

            // ── حفظ في Supabase ────────────────────────────────
            final Order savedOrder = order;
            SupabaseSync.saveOrder(savedOrder);
            savedOrder.items.forEach(oi ->
                productRepo.findById(oi.productId).ifPresent(SupabaseSync::updateProductStock));
        }
        cart.clear();

        // ✅ إصلاح: إخطار الواجهة فورياً لتحديث "طلباتي" عند التاجر والجملة معاً
        javafx.application.Platform.runLater(SharedData::notifyOrderUpdated);
    }

    // ══════════════════════════════════════════════════════════
    //  MY ORDERS
    // ══════════════════════════════════════════════════════════

    public List<Order> getMyOrders() {
        return orderRepo.getByRetailer(uid).stream()
            .sorted((a, b) -> b.date.compareTo(a.date))
            .collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════
    //  MY INVOICES
    // ══════════════════════════════════════════════════════════

    public List<Invoice> getMyInvoices() {
        return invoiceRepo.getByParticipant(name).stream()
            .sorted((a, b) -> b.date.compareTo(a.date))
            .collect(Collectors.toList());
    }

    public double getTotalSpent() {
        return invoiceRepo.getByParticipant(name).stream()
            .filter(i -> i.status.equals("مدفوعة")).mapToDouble(i -> i.amount).sum();
    }

    public String getUid()  { return uid;  }
    public String getName() { return name; }
}