package vn.ute.utecommerce.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecurityAuditService {
    private final JdbcTemplate jdbc;
    public SecurityAuditService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String email, String eventType, String result, String targetType, String targetId, String reason) {
        Long userId = null;
        if (email != null && !email.isBlank()) {
            List<Map<String, Object>> rows = jdbc.queryForList("select id from users where lower(email)=lower(?)", email);
            if (!rows.isEmpty()) userId = ((Number) rows.getFirst().get("id")).longValue();
        }
        jdbc.update("""
            insert into security_logs(user_id,event_type,result,target_type,target_id,actor_hash,reason_code)
            values(?,?,?,?,?,?,?)
            """, userId, safe(eventType, 50), safe(result, 20), safe(targetType, 50), safe(targetId, 100), hash(email), safe(reason, 100));
    }

    private String safe(String value, int max) {
        if (value == null) return null;
        String clean = value.trim().replaceAll("[\\r\\n]", "");
        return clean.substring(0, Math.min(clean.length(), max));
    }
    private String hash(String value) {
        if (value == null || value.isBlank()) return null;
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toLowerCase().getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
}
