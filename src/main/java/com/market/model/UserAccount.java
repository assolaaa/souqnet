package com.market.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class UserAccount {
    public String username, password, fullName, role;
    public String marketId    = "";   // معرّف السوق المرتبط (بعد القبول)
    public String phone       = "";   // رقم الهاتف
    public String email       = "";   // البريد الإلكتروني
    // حالة طلب الانضمام — لـ wholesaler و driver فقط
    // القيم: "" | "pending" | "approved" | "rejected"
    public String joinStatus   = "";
    public String joinMarketId = ""; // السوق الذي تقدّم إليه
    public LocalDateTime joinRequestedAt; // وقت تقديم الطلب
    public boolean isDisabled  = false; // تم حذفه/تعطيله من قبل المدير
    public LocalDateTime lastLogin;

    public UserAccount(String u, String p, String n, String r) {
        username = u; password = p; fullName = n; role = r;
        
    }

    /** قاعدة بيانات المستخدمين في الذاكرة — تُملأ من قاعدة البيانات عند التشغيل */
    public static final List<UserAccount> DB = new ArrayList<>();

    public static UserAccount find(String u, String p, String role) {
        return DB.stream()
            .filter(a -> a.username.equals(u) && a.password.equals(p) && a.role.equals(role))
            .findFirst().orElse(null);
    }

    /** البحث بـ اسم المستخدم أو الإيميل مع كلمة المرور والدور */
    public static UserAccount findByUsernameOrEmail(String input, String p, String role) {
        return DB.stream()
            .filter(a -> (a.username.equals(input) || a.email.equals(input))
                      && a.password.equals(p) && a.role.equals(role))
            .findFirst().orElse(null);
    }

    public static boolean existsByEmail(String e) {
        return !e.isEmpty() && DB.stream().anyMatch(a -> a.email.equals(e));
    }

    public static UserAccount findAny(String u, String p) {
        return DB.stream()
            .filter(a -> a.username.equals(u) && a.password.equals(p))
            .findFirst().orElse(null);
    }

    public static boolean exists(String u) {
        return DB.stream().anyMatch(a -> a.username.equals(u));
    }

    /** هل يمكن للمستخدم الدخول للتطبيق؟ */
    public boolean canLogin() {
        if (isDisabled) return false;
        if (role.equals("manager") || role.equals("retailer")) return true;
        return "approved".equals(joinStatus);
    }

    public String lastLoginLabel() {
        if (lastLogin == null) return "لم يدخل بعد";
        long hours = java.time.Duration.between(lastLogin, LocalDateTime.now()).toHours();
        if (hours < 1) return "منذ دقائق";
        if (hours < 24) return "منذ " + hours + " ساعة";
        long days = hours / 24;
        return "منذ " + days + " يوم";
    }

    public boolean isOnline() {
        if (lastLogin == null) return false;
        // ✅ نشط إذا آخر heartbeat قبل أقل من 6 دقائق
        return java.time.Duration.between(lastLogin, LocalDateTime.now()).toMinutes() < 6;
    }

    public boolean isInactive7Days() {
        if (lastLogin == null) return true;
        return java.time.Duration.between(lastLogin, LocalDateTime.now()).toDays() >= 7;
    }

    public String roleAr() {
        return switch(role) {
            case "manager"    -> "مدير";
            case "wholesaler" -> "تاجر جملة";
            case "retailer"   -> "تاجر تجزئة";
            case "driver"     -> "ناقل";
            default           -> role;
        };
    }

    public String joinStatusAr() {
        return switch(joinStatus) {
            case "pending"  -> "قيد الانتظار";
            case "approved" -> "مقبول";
            case "rejected" -> "مرفوض";
            default         -> "-";
        };
    }

    public long operationsCount() {
        long orders = com.market.util.SharedData.orders.stream()
            .filter(o -> o.retailerId.equals(username) || o.wholesalerId.equals(username)).count();
        long ships  = com.market.util.SharedData.shipments.stream()
            .filter(s -> s.wholesalerId.equals(username) || s.driverId.equals(username)).count();
        return orders + ships;
    }
}