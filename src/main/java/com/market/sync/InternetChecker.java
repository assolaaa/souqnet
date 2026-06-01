package com.market.sync;

import com.market.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * InternetChecker — مراقب حالة الاتصال
 *
 * إصلاح: timeout مخفَّض لـ 3 ثوانٍ فقط، و checkNow() لها حدّ أقصى 4 ثوانٍ
 * حتى لا يتجمّد الـ UI عند الانتظار.
 */
public final class InternetChecker {

    private static final Logger log = LoggerFactory.getLogger(InternetChecker.class);
    // timeout قصير جداً — لا نريد الانتظار أكثر من 3 ثوانٍ لكل محاولة
    private static final int CHECK_TIMEOUT_MS = 3000;

    private static final InternetChecker INSTANCE = new InternetChecker();
    public static InternetChecker getInstance() { return INSTANCE; }

    private final AtomicBoolean online = new AtomicBoolean(false);
    private final List<OnlineStatusListener> listeners = new CopyOnWriteArrayList<>();
    private ScheduledExecutorService scheduler;

    private InternetChecker() {}

    public interface OnlineStatusListener {
        void onStatusChanged(boolean isOnline);
    }

    public void addListener(OnlineStatusListener listener)    { listeners.add(listener); }
    public void removeListener(OnlineStatusListener listener) { listeners.remove(listener); }
    public boolean isOnline()                                 { return online.get(); }

    public void start() {
        if (scheduler != null && !scheduler.isShutdown()) return;
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "internet-checker");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleWithFixedDelay(
            this::check, 0, AppConfig.INTERNET_CHECK_INTERVAL, TimeUnit.SECONDS
        );
        log.info("InternetChecker started (interval={}s)", AppConfig.INTERNET_CHECK_INTERVAL);
    }

    public void stop() {
        if (scheduler != null) { scheduler.shutdownNow(); }
    }

    /**
     * فحص فوري مع حدّ أقصى 4 ثوانٍ.
     * لا يُجمِّد الـ Thread الذي يستدعيه.
     */
    public CompletableFuture<Boolean> checkNow() {
        return CompletableFuture.supplyAsync(this::doCheck)
            .orTimeout(4, TimeUnit.SECONDS)
            .exceptionally(ex -> {
                log.warn("checkNow timed out — assuming offline");
                return false;
            });
    }

    /**
     * إرجاع حالة الإنترنت الحالية فوراً بدون انتظار.
     * إذا لم يكن الـ InternetChecker قد بدأ بعد → يُعيد false (Offline-Safe).
     */
    public boolean isOnlineNonBlocking() {
        return online.get();
    }

    // ── فحص داخلي ────────────────────────────────────────────

    private void check() {
        boolean current = doCheck();
        boolean previous = online.getAndSet(current);
        if (current != previous) {
            log.info("Internet status changed: {}", current ? "ONLINE" : "OFFLINE");
            notifyListeners(current);
        }
    }

    private boolean doCheck() {
        // محاولة أولى: Supabase مباشرة
        try {
            URL url = new URL(AppConfig.SUPABASE_URL.replace("/rest/v1", "") + "/auth/v1/settings");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(CHECK_TIMEOUT_MS);
            conn.setReadTimeout(CHECK_TIMEOUT_MS);
            conn.setRequestMethod("HEAD");
            int code = conn.getResponseCode();
            conn.disconnect();
            boolean result = code < 500;
            if (!online.get() && result) log.debug("doCheck: Supabase reachable ({})", code);
            return result;
        } catch (Exception e) {
            log.debug("doCheck: Supabase unreachable — {}", e.getMessage());
        }
        // محاولة ثانية: Google (بنفس الـ timeout القصير)
        try {
            URL url = new URL("https://clients3.google.com/generate_204");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(CHECK_TIMEOUT_MS);
            conn.setReadTimeout(CHECK_TIMEOUT_MS);
            conn.setRequestMethod("HEAD");
            int code = conn.getResponseCode();
            conn.disconnect();
            return code < 500;
        } catch (Exception e2) {
            return false;
        }
    }

    private void notifyListeners(boolean isOnline) {
        for (OnlineStatusListener l : listeners) {
            try { l.onStatusChanged(isOnline); }
            catch (Exception e) { log.error("Listener error", e); }
        }
    }
}
