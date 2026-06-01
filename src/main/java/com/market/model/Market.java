package com.market.model;

import java.util.ArrayList;
import java.util.List;

/**
 * نموذج السوق — كل سوق له:
 *   - معرّف فريد (id)
 *   - اسم السوق + الولاية + المدينة
 *   - حساب المدير المرتبط (managerId)
 */
public class Market {

    public String id;
    public String name;         // اسم السوق
    public String wilaya;       // الولاية
    public String city;         // المدينة
    public String managerId;    // username المدير

    public Market(String id, String name, String wilaya, String city, String managerId) {
        this.id        = id;
        this.name      = name;
        this.wilaya    = wilaya;
        this.city      = city;
        this.managerId = managerId;
    }

    /** قاعدة بيانات الأسواق في الذاكرة */
    public static final List<Market> DB = new ArrayList<>();

    /** البحث بمعرّف المدير */
    public static Market findByManager(String managerId) {
        return DB.stream()
            .filter(m -> m.managerId.equals(managerId))
            .findFirst().orElse(null);
    }

    /** البحث بالمعرّف */
    public static Market findById(String id) {
        return DB.stream()
            .filter(m -> m.id.equals(id))
            .findFirst().orElse(null);
    }

    /** العنوان الكامل للسوق */
    public String fullAddress() {
        return name + " — " + wilaya + " / " + city;
    }
}
