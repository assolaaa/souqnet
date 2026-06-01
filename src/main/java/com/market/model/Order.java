package com.market.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Order {
    public String id, retailerId, retailerName;
    public String wholesalerId, wholesalerName;
    public String status, date;
    public LocalDateTime createdAt;
    public List<OrderItem> items = new ArrayList<>();
    public double totalAmount;

    public Order(String id, String retailerId, String retailerName,
                 String wholesalerId, String wholesalerName) {
        this.id             = id;
        this.retailerId     = retailerId;
        this.retailerName   = retailerName;
        this.wholesalerId   = wholesalerId;
        this.wholesalerName = wholesalerName;
        this.status         = "قيد الانتظار";
        this.date           = LocalDate.now().toString();
        this.createdAt      = LocalDateTime.now();
    }

    public void calcTotal() {
        totalAmount = items.stream().mapToDouble(i -> i.price * i.quantity).sum();
    }

    /** هل الطلب منتظر أكثر من 24 ساعة */
    public boolean isPendingOver24h() {
        if (createdAt == null) return false;
        return status.equals("قيد الانتظار") &&
               java.time.Duration.between(createdAt, LocalDateTime.now()).toHours() >= 24;
    }

    /** ملخص نصي للمنتجات */
    public String itemsSummary() {
        StringBuilder sb = new StringBuilder();
        for (OrderItem i : items) sb.append(i.productName).append("×").append(i.quantity).append("كغ  ");
        return sb.toString().trim();
    }

    // ── Inner class ────────────────────────────────────────────
    public static class OrderItem {
        public String productId, productName, productType;
        public double price;
        public int    quantity;
        // حقول محفوظة وقت إنشاء الطلب لضمان صحة حساب الأرباح لاحقاً
        public double profitMargin; // هامش ربح تاجر الجملة/كغ
        public int    kgPerBox;     // كغ/صندوق
        public String shipmentId;   // معرّف الشحنة (محفوظ وقت الطلب)

        public OrderItem(String productId, String productName,
                         String productType, double price, int quantity) {
            this.productId   = productId;
            this.productName = productName;
            this.productType = productType;
            this.price       = price;
            this.quantity    = quantity;
        }

        public OrderItem(String productId, String productName,
                         String productType, double price, int quantity,
                         double profitMargin, int kgPerBox) {
            this(productId, productName, productType, price, quantity);
            this.profitMargin = profitMargin;
            this.kgPerBox     = kgPerBox;
        }

        public OrderItem(String productId, String productName,
                         String productType, double price, int quantity,
                         double profitMargin, int kgPerBox, String shipmentId) {
            this(productId, productName, productType, price, quantity, profitMargin, kgPerBox);
            this.shipmentId = shipmentId;
        }
    }
}