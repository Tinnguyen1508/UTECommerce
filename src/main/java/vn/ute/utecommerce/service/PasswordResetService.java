package vn.ute.utecommerce.service;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final JavaMailSender mailSender;
    private final PasswordEncoder passwords;
    private final String baseUrl;
    private final String mailFrom;

    public PasswordResetService(JdbcTemplate jdbc, JavaMailSender mailSender, PasswordEncoder passwords,
                                @Value("${app.public-base-url:http://localhost:8080}") String baseUrl,
                                @Value("${app.mail-from:UTECommerce <no-reply@localhost>}") String mailFrom) {
        this.jdbc = jdbc;
        this.mailSender = mailSender;
        this.passwords = passwords;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.mailFrom = mailFrom;
    }

    @Transactional
    public void requestReset(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        if (normalized.isBlank()) return;
        List<Map<String, Object>> users = jdbc.queryForList("""
            select id, email, full_name from users
            where lower(email) = ? and email_verified = true and status = 'ACTIVE'
            """, normalized);
        if (users.isEmpty()) return;

        Map<String, Object> user = users.getFirst();
        long userId = ((Number) user.get("id")).longValue();
        Integer recent = jdbc.queryForObject("""
            select count(*) from password_reset_tokens
            where user_id = ? and created_at > now() - interval '1 minute'
            """, Integer.class, userId);
        if (recent != null && recent > 0) return;

        jdbc.update("""
            update password_reset_tokens set consumed_at = now()
            where user_id = ? and consumed_at is null
            """, userId);

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Long tokenId = jdbc.queryForObject("""
            insert into password_reset_tokens(user_id, token_hash, expires_at)
            values (?, ?, now() + interval '30 minutes') returning id
            """, Long.class, userId, passwords.encode(token));

        String link = baseUrl + "/reset-password?id=" + tokenId + "&token=" + token;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo((String) user.get("email"));
        message.setSubject("Đặt lại mật khẩu UTECommerce");
        message.setText("Chào " + user.get("full_name") + ",\n\n"
            + "Bạn vừa yêu cầu đặt lại mật khẩu UTECommerce. Mở liên kết sau để tạo mật khẩu mới:\n"
            + link + "\n\nLiên kết có hiệu lực trong 30 phút và chỉ dùng được một lần.\n"
            + "Nếu bạn không yêu cầu thao tác này, hãy bỏ qua email này.");
        mailSender.send(message);
    }

    public boolean isTokenValid(Long tokenId, String token) {
        if (tokenId == null || token == null || token.isBlank()) return false;
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select token_hash from password_reset_tokens
            where id = ? and consumed_at is null and expires_at > now()
            """, tokenId);
        return !rows.isEmpty() && passwords.matches(token, (String) rows.getFirst().get("token_hash"));
    }

    @Transactional
    public boolean resetPassword(Long tokenId, String token, String newPassword) {
        if (tokenId == null || token == null || token.isBlank() || newPassword == null || newPassword.length() < 8) {
            return false;
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select user_id, token_hash from password_reset_tokens
            where id = ? and consumed_at is null and expires_at > now()
            for update
            """, tokenId);
        if (rows.isEmpty() || !passwords.matches(token, (String) rows.getFirst().get("token_hash"))) return false;

        long userId = ((Number) rows.getFirst().get("user_id")).longValue();
        jdbc.update("update users set password_hash = ? where id = ? and email_verified = true",
            passwords.encode(newPassword), userId);
        jdbc.update("update password_reset_tokens set consumed_at = now() where user_id = ? and consumed_at is null", userId);
        return true;
    }
}
