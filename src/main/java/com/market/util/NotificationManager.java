package com.market.util;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.market.config.AppConfig;
import com.market.sync.RemoteRepository;
import com.market.sync.InternetChecker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

/**
 * NotificationManager — مدير الإشعارات الموحّد (إصلاح شامل)
 *
 * ✅ الإصلاحات:
 *  1. حفظ الإشعارات في Supabase (جدول notifications) لضمان وصولها لكل الأجهزة
 *  2. Polling دوري كل 15 ثانية لجلب الإشعارات الجديدة من Supabase
 *  3. الإشعارات المحلية لا تزال تعمل فوراً (لنفس الجهاز)
 *  4. كل جهاز يجلب إشعاراته الخاصة من Supabase عند بدء التشغيل
 */
public class NotificationManager {
    private static final Logger log = LoggerFactory.getLogger(NotificationManager.class);

    public static class Notification {
        public String id, title, message, time, date, type, targetPage, targetUser;
        public boolean read = false;

        public Notification(String title, String message, String type) {
            this.id         = java.util.UUID.randomUUID().toString();
            this.title      = title;
            this.message    = message;
            this.type       = type;
            this.targetPage = null;
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            this.time = now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
            this.date = now.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        }

        public Notification withPage(String page) {
            this.targetPage = page;
            return this;
        }
    }

    // قائمة مفصولة بالمستخدم (في الذاكرة)
    private static final Map<String, List<Notification>> userNotifs = new HashMap<>();

    // مستمعو الإشعارات (للواجهة)
    private static final Map<String, List<Runnable>> notifListeners = new HashMap<>();

    // آخر وقت polling لكل مستخدم (لمنع جلب الإشعارات القديمة مجدداً)
    private static final Map<String, String> lastPollTime = new HashMap<>();

    // scheduler للـ Polling
    private static java.util.concurrent.ScheduledExecutorService notifScheduler;

    // ── واجهة المستمعين ─────────────────────────────────────

    public static void addListener(String username, Runnable listener) {
        notifListeners.computeIfAbsent(username, k -> new CopyOnWriteArrayList<>()).add(listener);
    }

    public static void removeListener(String username, Runnable listener) {
        List<Runnable> list = notifListeners.get(username);
        if (list != null) list.remove(listener);
    }

    private static void notifyListeners(String username) {
        List<Runnable> listeners = notifListeners.get(username);
        if (listeners == null || listeners.isEmpty()) return;
        if (javafx.application.Platform.isFxApplicationThread()) {
            new ArrayList<>(listeners).forEach(Runnable::run);
        } else {
            javafx.application.Platform.runLater(() ->
                new ArrayList<>(listeners).forEach(Runnable::run));
        }
    }

    // ── إضافة إشعار — يحفظ محلياً + في Supabase ─────────────

    public static void addForUser(String username, String title, String message, String type) {
        Notification n = new Notification(title, message, type);
        n.targetUser = username;
        addLocalNotif(username, n);
        pushNotifToSupabase(username, n);
    }

    public static void addForUserWithPage(String username, String title, String message,
                                          String type, String targetPage) {
        Notification n = new Notification(title, message, type);
        n.targetUser = username;
        n.targetPage = targetPage;
        addLocalNotif(username, n);
        pushNotifToSupabase(username, n);
    }

    private static void addLocalNotif(String username, Notification n) {
        userNotifs.computeIfAbsent(username, k -> new ArrayList<>()).add(0, n);
        notifyListeners(username);
    }

    // ── جلب من الذاكرة ──────────────────────────────────────

    public static List<Notification> getForUser(String username) {
        return userNotifs.getOrDefault(username, new ArrayList<>());
    }

    public static long unreadCountForUser(String username) {
        return getForUser(username).stream().filter(n -> !n.read).count();
    }

    public static void markAllReadForUser(String username) {
        getForUser(username).forEach(n -> n.read = true);
        // تحديث في Supabase
        CompletableFuture.runAsync(() -> {
            if (!InternetChecker.getInstance().isOnline()) return;
            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("read", true);
                RemoteRepository.patch(
                    "notifications?target_user=eq." + username + "&read=eq.false", body
                ).get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.debug("markAllRead remote failed: {}", e.getMessage());
            }
        });
    }

    // ── رفع إشعار لـ Supabase (لكل الأجهزة) ─────────────────

    private static void pushNotifToSupabase(String username, Notification n) {
        if (!InternetChecker.getInstance().isOnline()) return;
        CompletableFuture.runAsync(() -> {
            try {
                ObjectNode body = RemoteRepository.obj();
                body.put("id",          n.id);
                body.put("target_user", username);
                body.put("title",       n.title);
                body.put("message",     n.message);
                body.put("type",        n.type);
                body.put("time",        n.time);
                body.put("date",        n.date);
                body.put("target_page", n.targetPage != null ? n.targetPage : "");
                body.put("read",        false);
                RemoteRepository.upsert("notifications", body)
                    .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.debug("pushNotif to Supabase failed: {}", e.getMessage());
            }
        });
    }

    // ── بدء Polling دوري لجلب الإشعارات من Supabase ──────────

    public static void startPollingForUser(String username) {
        if (notifScheduler == null || notifScheduler.isShutdown()) {
            notifScheduler = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "notif-poller");
                t.setDaemon(true);
                return t;
            });
        }

        // جلب فوري عند بدء التشغيل
        CompletableFuture.runAsync(() -> fetchNotificationsFromSupabase(username));

        // ثم polling كل 15 ثانية
        notifScheduler.scheduleWithFixedDelay(
            () -> fetchNotificationsFromSupabase(username),
            15, 15, TimeUnit.SECONDS
        );
        log.info("Notification polling started for user: {}", username);
    }

    public static void stopPolling() {
        if (notifScheduler != null && !notifScheduler.isShutdown()) {
            notifScheduler.shutdownNow();
        }
    }

    private static void fetchNotificationsFromSupabase(String username) {
        if (!InternetChecker.getInstance().isOnline()) return;
        try {
            String endpoint = "notifications?target_user=eq." + username +
                              "&order=created_at.desc&limit=50";
            var sr = RemoteRepository.get(endpoint)
                .get(AppConfig.REQUEST_TIMEOUT_SECS, TimeUnit.SECONDS);
            if (!sr.isSuccess() || !sr.data().isArray()) return;

            List<Notification> remote = new ArrayList<>();
            Set<String> localIds = new HashSet<>();
            getForUser(username).forEach(n -> localIds.add(n.id));

            boolean hasNew = false;
            for (com.fasterxml.jackson.databind.JsonNode row : sr.data()) {
                String id = row.path("id").asText();
                if (localIds.contains(id)) continue; // لا تكرار

                Notification n = new Notification(
                    row.path("title").asText(),
                    row.path("message").asText(),
                    row.path("type").asText("info")
                );
                n.id         = id;
                n.targetUser = username;
                n.time       = row.path("time").asText("");
                n.date       = row.path("date").asText("");
                n.targetPage = row.path("target_page").asText(null);
                n.read       = row.path("read").asBoolean(false);
                remote.add(n);
                hasNew = true;
            }

            if (hasNew) {
                final boolean newArrived = true;
                javafx.application.Platform.runLater(() -> {
                    List<Notification> localList =
                        userNotifs.computeIfAbsent(username, k -> new ArrayList<>());
                    for (Notification n : remote) {
                        localList.add(0, n); // أضف في المقدمة
                    }
                    notifyListeners(username);
                });
            }
        } catch (Exception e) {
            log.debug("fetchNotifications for {} failed: {}", username, e.getMessage());
        }
    }
}
