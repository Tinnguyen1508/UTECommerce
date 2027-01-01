package vn.ute.utecommerce.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrackingService {
    private static final Set<String> ALLOWED = Set.of(
        "page_view", "product_view", "add_to_cart", "begin_checkout", "purchase", "free_claim", "download");
    private final JdbcTemplate jdbc;

    public TrackingService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public void record(String email, String rawSessionId, String eventType, String pagePath,
                       Long productId, Map<String, String> utm, String deviceType, String referrerHost) {
        if (!ALLOWED.contains(eventType)) throw new IllegalArgumentException("Event type chưa được cho phép.");
        UUID sessionId;
        try { sessionId = UUID.fromString(rawSessionId); }
        catch (Exception ex) { throw new IllegalArgumentException("Session ID không hợp lệ."); }
        String safePath = pagePath == null ? "/" : pagePath;
        int queryStart = safePath.indexOf('?');
        if (queryStart >= 0) safePath = safePath.substring(0, queryStart);
        safePath = safePath.replaceAll("[\\r\\n]", "");
        if (safePath.length() > 500) safePath = safePath.substring(0, 500);
        Long userId = email == null ? null : jdbc.queryForObject(
            "select id from users where email = ?", Long.class, email);
        String visitorHash = sha256(sessionId.toString());
        jdbc.update("""
            insert into traffic_sessions(id, visitor_hash, user_id, utm_source, utm_medium, utm_campaign,
                                         utm_content, utm_term, device_type, referrer_host, started_at, last_seen_at)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())
            on conflict (id) do update set last_seen_at = now(),
                user_id = coalesce(traffic_sessions.user_id, excluded.user_id)
            """, sessionId, visitorHash, userId,
            clean(utm.get("utm_source"), 100), clean(utm.get("utm_medium"), 100),
            clean(utm.get("utm_campaign"), 150), clean(utm.get("utm_content"), 150),
            clean(utm.get("utm_term"), 150), clean(deviceType, 50), clean(referrerHost, 255));
        String properties = toJson(utm);
        jdbc.update("""
            insert into tracking_events(event_uuid, session_id, user_id, product_id, event_type, page_path, properties)
            values (?, ?, ?, ?, ?, ?, cast(? as jsonb))
            """, UUID.randomUUID(), sessionId, userId, productId, eventType, safePath, properties);
    }

    public void recordPurchase(UUID sessionId, Long userId, Long productId, Long orderId) {
        if (sessionId == null) return;
        jdbc.update("""
            insert into tracking_events(event_uuid, session_id, user_id, product_id, order_id, event_type, page_path, properties)
            values (?, ?, ?, ?, ?, 'purchase', '/orders', jsonb_build_object('source','server','payment','paid'))
            on conflict do nothing
            """, UUID.randomUUID(), sessionId, userId, productId, orderId);
    }

    private String toJson(Map<String, String> values) {
        StringBuilder json = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isBlank()) continue;
            if (!first) json.append(',');
            first = false;
            json.append('"').append(jsonEscape(entry.getKey())).append('"').append(':')
                .append('"').append(jsonEscape(entry.getValue())).append('"');
        }
        return json.append('}').toString();
    }

    private String jsonEscape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\r", "").replace("\n", "");
    }

    private String clean(String value, int max) {
        if (value == null || value.isBlank()) return null;
        String result = value.trim().replaceAll("[\\r\\n]", "");
        return result.substring(0, Math.min(result.length(), max));
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }
}