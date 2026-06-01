package com.market.model;

public class Product {
    public String id, name, type, wholesalerId, wholesalerName;
    public double price;        // سعر الكيلوغرام الواحد (price per kg)
    public double profitMargin; // السعر الخاص/كغ
    public int quantity, kgPerBox;
    public int reservedQuantity = 0;
    public String boxType = "صندوق كبير"; // نوع الصندوق

    /** معرّف الشحنة التي جاء منها هذا المنتج — كل Product مرتبط بشحنة واحدة فقط */
    public String shipmentId = "";

    /** معرّف السوق الذي ينتمي إليه المنتج (لعزل المنتجات بين الأسواق) */
    public String marketId = "";

    /** محذوف — نفد مخزونه تماماً، لا يُعرض لكن يُحتفظ به لحسابات الناقل */
    public boolean deleted = false;

    public Product(String id, String name, String type, double price,
                   int quantity, String wholesalerId, String wholesalerName) {
        this.id             = id;
        this.name           = name;
        this.type           = type;
        this.price          = price;
        this.quantity       = quantity;
        this.wholesalerId    = wholesalerId;
        this.wholesalerName  = wholesalerName;
        this.profitMargin   = 0;
        this.kgPerBox       = 20;
        this.reservedQuantity = 0;
        this.shipmentId     = "";
    }

    /** الكمية المتاحة فعلاً للطلب = المخزون الكلي − المحجوز بطلبات معلقة */
    public int availableQuantity() {
        return Math.max(0, quantity - reservedQuantity);
    }

    public String statusLabel() {
        int avail = availableQuantity();
        if (avail == 0)  return "نفد";
        if (avail <= com.market.util.SharedData.lowStockThreshold) return "منخفض";
        return "متوفر";
    }

    // سعر الكيلو الإجمالي = سعر الكيلو + السعر الخاص/كغ
    public double pricePerKgTotal() {
        return price + profitMargin;
    }

    // سعر الصندوق الواحد = سعر الكيلو الإجمالي × وزن الصندوق
    public double retailPrice() {
        return pricePerKgTotal() * kgPerBox;
    }

    // ربح تاجر الجملة من صندوق واحد
    public double profitPerBox() {
        return kgPerBox * profitMargin;
    }

    // ربح التاجر من هذا المنتج بناءً على الكميات المباعة
    public double profitFromBoxes(int boxesSold) {
        return profitPerBox() * boxesSold;
    }
}
