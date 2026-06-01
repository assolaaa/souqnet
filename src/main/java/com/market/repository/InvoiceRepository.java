package com.market.repository;

import com.market.model.Invoice;
import com.market.util.SharedData;

import java.util.List;
import java.util.stream.Collectors;

/**
 * InvoiceRepository — مصدر الفواتير الوحيد
 */
public class InvoiceRepository {

    public List<Invoice> getAll() {
        return SharedData.invoices;
    }

    public List<Invoice> getByParticipant(String name) {
        return SharedData.invoices.stream()
            .filter(i -> i.fromName.equals(name) || i.toName.equals(name))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public List<Invoice> getPendingPurchaseByWholesaler(String name) {
        return SharedData.invoices.stream()
            .filter(i -> i.type.equals("شراء") && i.fromName.equals(name) && i.status.equals("معلقة"))
            // تحقق إضافي: لا تُظهر فاتورة شحنة تم دفعها (حماية من عدم الاتساق)
            .filter(i -> {
                if (i.relatedOrderId == null || i.relatedOrderId.isEmpty()) return true;
                return SharedData.shipments.stream()
                    .filter(s -> s.id.equals(i.relatedOrderId))
                    .noneMatch(s -> "مدفوعة".equals(s.status));
            })
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public List<Invoice> getSalesByWholesaler(String name) {
        return SharedData.invoices.stream()
            .filter(i -> i.type.equals("بيع") && i.fromName.equals(name))
            .collect(Collectors.toList());
    }

    public List<Invoice> getByDriver(String driverId) {
        return SharedData.invoices.stream()
            .filter(i -> driverId.equals(i.driverId))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public double totalSalesByWholesaler(String name) {
        return getSalesByWholesaler(name).stream().mapToDouble(i -> i.amount).sum();
    }

    public void add(Invoice invoice) {
        SharedData.invoices.add(invoice);
    }

    public long countPaid() {
        return SharedData.invoices.stream().filter(i -> i.status.equals("مدفوعة")).count();
    }

    public long countAll() {
        return SharedData.invoices.size();
    }
}
