package com.market.repository;

import com.market.model.ShipmentData;
import com.market.util.SharedData;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * ShipmentRepository — مصدر الشحنات الوحيد
 */
public class ShipmentRepository {

    public List<ShipmentData> getAll() {
        return SharedData.shipments;
    }

    public List<ShipmentData> getByWholesaler(String wholesalerId) {
        return SharedData.shipments.stream()
            .filter(s -> s.wholesalerId.equals(wholesalerId))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public List<ShipmentData> getByDriver(String driverId) {
        return SharedData.shipments.stream()
            .filter(s -> s.driverId.equals(driverId))
            .sorted((a, b) -> b.id.compareTo(a.id))
            .collect(Collectors.toList());
    }

    public Optional<ShipmentData> findById(String id) {
        return SharedData.shipments.stream()
            .filter(s -> s.id.equals(id))
            .findFirst();
    }

    public void add(ShipmentData shipment) {
        SharedData.shipments.add(shipment);
    }

    public long countByWholesaler(String wholesalerId) {
        return SharedData.shipments.stream()
            .filter(s -> s.wholesalerId.equals(wholesalerId))
            .count();
    }

    public long countAll() {
        return SharedData.shipments.size();
    }

    public boolean deleteById(String id) {
        return SharedData.shipments.removeIf(s -> s.id.equals(id));
    }

    public void update(ShipmentData updated) {
        for (int i = 0; i < SharedData.shipments.size(); i++) {
            if (SharedData.shipments.get(i).id.equals(updated.id)) {
                SharedData.shipments.set(i, updated);
                return;
            }
        }
    }
}
