package com.market.model;

import java.time.LocalDate;

public class Invoice {
    public String id, type, fromName, toName, status, date, relatedOrderId;
    // driverId: معرّف الناقل المرتبط بالفاتورة (عند الفواتير بين الجملة والناقل)
    public String driverId;
    public double amount;

    // type: "شراء" أو "بيع"
    // status: "مدفوعة" أو "معلقة"

    public Invoice(String id, String type, String fromName, String toName,
                   double amount, String relatedOrderId) {
        this.id             = id;
        this.type           = type;
        this.fromName       = fromName;
        this.toName         = toName;
        this.amount         = amount;
        this.relatedOrderId = relatedOrderId;
        this.status         = "معلقة";
        this.date           = LocalDate.now().toString();
    }
}
