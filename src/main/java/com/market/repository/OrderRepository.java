package com.market.repository;

import com.market.model.Order;
import com.market.util.SharedData;

import java.util.List;
import java.util.stream.Collectors;

/**
 * OrderRepository — مصدر الطلبات الوحيد
 */
public class OrderRepository {

    public List<Order> getAll() {
        return SharedData.orders;
    }

    public List<Order> getByWholesaler(String wholesalerId) {
        return SharedData.orders.stream()
            .filter(o -> o.wholesalerId.equals(wholesalerId))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public List<Order> getByRetailer(String retailerId) {
        return SharedData.orders.stream()
            .filter(o -> o.retailerId.equals(retailerId))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public List<Order> getCompletedByWholesaler(String wholesalerId) {
        return SharedData.orders.stream()
            .filter(o -> o.wholesalerId.equals(wholesalerId) && o.status.equals("مكتمل"))
            .collect(Collectors.toList());
    }

    public List<Order> getPendingByWholesaler(String wholesalerId) {
        return SharedData.orders.stream()
            .filter(o -> o.wholesalerId.equals(wholesalerId) && o.status.equals("قيد الانتظار"))
            .collect(Collectors.toList());
    }

    public void add(Order order) {
        SharedData.orders.add(order);
    }

    public long countPending() {
        return SharedData.orders.stream().filter(o -> o.status.equals("قيد الانتظار")).count();
    }

    public long countCompleted() {
        return SharedData.orders.stream().filter(o -> o.status.equals("مكتمل")).count();
    }

    public long countAll() {
        return SharedData.orders.size();
    }
}
