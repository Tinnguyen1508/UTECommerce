package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final JdbcTemplate jdbc;
    private final SimpMessagingTemplate messaging;
    public NotificationService(JdbcTemplate jdbc, SimpMessagingTemplate messaging) {
        this.jdbc = jdbc;
        this.messaging = messaging;
    }

    public void publish(long userId, String title, String body, String targetUrl) {
        String email = jdbc.queryForObject("select email from users where id = ?", String.class, userId);
        String payload = "{\"title\":\"" + escape(title) + "\",\"body\":\"" + escape(body)
            + "\",\"targetUrl\":\"" + escape(targetUrl == null ? "" : targetUrl) + "\"}";
        messaging.convertAndSendToUser(email, "/queue/notifications", payload);
    }

    @Transactional
    public void createAndPublish(long userId, String title, String body, String targetUrl) {
        jdbc.update("insert into notifications(user_id, type, title, body, target_url) values (?, 'DIGITAL_FULFILLMENT', ?, ?, ?)",
            userId, title, body, targetUrl);
        publish(userId, title, body, targetUrl);
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\r", "").replace("\n", "");
    }

    public List<Map<String, Object>> list(String email) {
        return jdbc.queryForList("""
            select n.id, n.type, n.title, n.body, n.target_url, n.read_at, n.created_at
            from notifications n join users u on u.id = n.user_id
            where u.email = ? order by n.created_at desc limit 100
            """, email);
    }

    @Transactional
    public void markRead(String email, long id) {
        jdbc.update("""
            update notifications n set read_at = coalesce(read_at, now())
            from users u where n.user_id = u.id and u.email = ? and n.id = ?
            """, email, id);
    }
}
