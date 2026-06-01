package com.market.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.market.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * RemoteRepository — طبقة HTTP لـ Supabase REST API
 *
 * إصلاح: يُعيد الآن SyncResult بدلاً من JsonNode
 * حتى نعرف إذا كان الطلب نجح (2xx) حتى لو كان الجسم فارغاً.
 */
public final class RemoteRepository {

    private static final Logger log = LoggerFactory.getLogger(RemoteRepository.class);
    public static final ObjectMapper JSON = new ObjectMapper();

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(AppConfig.CONNECT_TIMEOUT_SECS))
        .build();

    private RemoteRepository() {}

    // ══════════════════════════════════════════════════════════
    //  نتيجة الطلب — تحمل كود HTTP + البيانات
    // ══════════════════════════════════════════════════════════
    public record SyncResult(int status, JsonNode data) {
        public boolean isSuccess() { return status >= 200 && status < 300; }
    }

    // ══════════════════════════════════════════════════════════
    //  CRUD Methods — تُعيد SyncResult
    // ══════════════════════════════════════════════════════════

    public static CompletableFuture<SyncResult> get(String endpoint) {
        return send(base(endpoint).GET()
            .header("Accept", "application/json").build());
    }

    public static CompletableFuture<SyncResult> post(String endpoint, ObjectNode body) {
        return send(base(endpoint)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .header("Content-Type", "application/json")
            .header("Prefer", "return=representation").build());
    }

    public static CompletableFuture<SyncResult> patch(String endpoint, ObjectNode body) {
        return send(base(endpoint)
            .method("PATCH", HttpRequest.BodyPublishers.ofString(body.toString()))
            .header("Content-Type", "application/json")
            .header("Prefer", "return=representation").build());
    }

    public static CompletableFuture<SyncResult> delete(String endpoint) {
        return send(base(endpoint).DELETE().build());
    }

    /**
     * upsert — Prefer: resolution=merge-duplicates + ?on_conflict=<pk>
     * Supabase PostgREST يحتاج ?on_conflict لكي يعمل UPSERT صحيح.
     * بدونه يتصرف كـ INSERT فقط ويفشل لو السجل موجود.
     * @param conflictCol اسم عمود المفتاح الأساسي (عادةً "id"، أو "username" لجدول users)
     */
    public static CompletableFuture<SyncResult> upsert(String endpoint, ObjectNode body, String conflictCol) {
        String url = endpoint.contains("?on_conflict")
            ? endpoint
            : endpoint + "?on_conflict=" + conflictCol;
        return send(base(url)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .header("Content-Type", "application/json")
            .header("Prefer", "return=minimal,resolution=merge-duplicates").build());
    }

    /** upsert مع افتراض أن المفتاح الأساسي هو "id" (الحالة الأكثر شيوعاً) */
    public static CompletableFuture<SyncResult> upsert(String endpoint, ObjectNode body) {
        return upsert(endpoint, body, "id");
    }

    // ── Helpers ───────────────────────────────────────────────

    private static HttpRequest.Builder base(String endpoint) {
        return HttpRequest.newBuilder()
            .uri(URI.create(AppConfig.SUPABASE_URL + "/" + endpoint))
            .timeout(Duration.ofSeconds(AppConfig.REQUEST_TIMEOUT_SECS))
            .header("apikey", AppConfig.SUPABASE_KEY)
            .header("Authorization", "Bearer " + AppConfig.SUPABASE_KEY);
    }

    private static CompletableFuture<SyncResult> send(HttpRequest req) {
        return HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString())
            .thenApply(res -> {
                int status = res.statusCode();
                String body = res.body();
                if (status >= 400) {
                    log.error("[Supabase] HTTP {} ← {} | body: {}", status, req.uri(), body);
                    return new SyncResult(status, JSON.createObjectNode());
                }
                log.debug("[Supabase] HTTP {} ← {}", status, req.uri());
                try {
                    if (body == null || body.isBlank()) return new SyncResult(status, JSON.createObjectNode());
                    return new SyncResult(status, JSON.readTree(body));
                } catch (Exception e) {
                    log.warn("[Supabase] JSON parse warning: {}", e.getMessage());
                    return new SyncResult(status, JSON.createObjectNode());
                }
            })
            .exceptionally(ex -> {
                log.error("[Supabase] Request failed: {}", ex.getMessage());
                return new SyncResult(0, JSON.createObjectNode());
            });
    }

    public static ObjectNode obj() { return JSON.createObjectNode(); }
}
