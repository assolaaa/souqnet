package com.market.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ShipmentData {
    public String id, wholesalerId, wholesalerName, driverId, driverName, driverPhone, date, status;
    public double unloadingCost, marketTax, profitMarginPerKg, totalAmount, driverNet;
    public List<ShipmentItem> items = new ArrayList<>();

    /**
     * سجل تغيرات السعر الخاص لهذه الشحنة.
     * كل إدخال: [سعرالكغ, إجماليالكغ المباعة بهذا السعر]
     * يُستخدم في فاتورة الناقل لعرض تفصيل "X كغ بسعر Y دج/كغ"
     */
    public List<double[]> specialPriceHistory = new ArrayList<>();

    /**
     * تسجيل تغيير السعر الخاص: يُضاف سجل جديد عند كل تعديل.
     * @param pricePerKg  السعر الخاص الجديد
     * @param kgAtThisPrice  الكيلوغرامات المرتبطة بهذا السعر
     */
    /**
     * تسجيل تغيير السعر الخاص بترتيب الإنشاء فقط.
     * لا يُدمج الأسعار المتشابهة — كل استدعاء يُنشئ إدخالاً جديداً مستقلاً
     * بحيث يبقى الترقيم (سعر خاص 1، سعر خاص 2...) ثابتاً حسب تاريخ الإنشاء.
     */
    public void recordPriceChange(double pricePerKg, double kgAtThisPrice) {
        if (kgAtThisPrice <= 0) return;
        specialPriceHistory.add(new double[]{pricePerKg, kgAtThisPrice});
    }

    public static class ShipmentItem {
        public String productName, category;
        public String boxType;    // نوع الصندوق: "صندوق كبير" | "صندوق صغير" | "كرتون"
        public double quantity;   // صناديق
        public double pricePerKg; // سعر الكيلوغرام الواحد
        public int    kgPerBox;   // كغ في الصندوق (يُشتق من boxType)

        /** الوزن الافتراضي حسب نوع الصندوق */
        public static int defaultKgForBoxType(String bt) {
            if (bt == null) return 20;
            return switch (bt) {
                case "صندوق كبير" -> 20;
                case "صندوق صغير" -> 10;
                case "كرتون"      -> 5;
                default           -> 20;
            };
        }

        public ShipmentItem(String n, String cat, String boxType, double q, double pricePerKg, int kgBox) {
            productName=n; category=cat;
            this.boxType=boxType!=null?boxType:"صندوق كبير";
            quantity=q; this.pricePerKg=pricePerKg; kgPerBox=kgBox;
        }

        /** سعر الصندوق الواحد = سعر الكيلو × وزن الصندوق */
        public double pricePerBox() { return pricePerKg * kgPerBox; }
        /** إجمالي قيمة البند = عدد الصناديق × سعر الصندوق */
        public double total()    { return quantity * pricePerBox(); }
        public double totalKg()  { return quantity * kgPerBox; }
    }

    public ShipmentData(String id, String wholesalerId, String wholesalerName,
                        String driverId, String driverName,
                        double unloadingCost, double marketTax) {
        this.id             = id;
        this.wholesalerId   = wholesalerId;
        this.wholesalerName = wholesalerName;
        this.driverId       = driverId;
        this.driverName     = driverName;
        this.driverPhone    = "";
        this.unloadingCost  = unloadingCost;
        this.marketTax      = marketTax;
        this.profitMarginPerKg = 0;
        this.status         = "معلقة";
        this.date           = LocalDate.now().toString();
    }

    public void calcTotal() {
        double itemsTotal = items.stream().mapToDouble(ShipmentItem::total).sum();
        double totalKg    = items.stream().mapToDouble(ShipmentItem::totalKg).sum();
        // ربح الناقل = مجموع فواتير تجار التجزئة - (أجور عمال + ضريبة)
        // لكن في لحظة التسجيل لا نعرف بعد مبيعات التجزئة، نحسبها لاحقاً
        driverNet   = itemsTotal - (unloadingCost + marketTax);
        totalAmount = itemsTotal;
    }

    public String itemsSummary() {
        StringBuilder sb = new StringBuilder();
        for (ShipmentItem i : items) sb.append(i.productName).append("×").append((int)i.quantity).append("ص  ");
        return sb.toString().trim();
    }
}
