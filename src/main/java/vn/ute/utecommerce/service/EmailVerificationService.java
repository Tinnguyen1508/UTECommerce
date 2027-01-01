package vn.ute.utecommerce.service;

import java.security.SecureRandom;
import java.util.Locale;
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
public class EmailVerificationService {
    private static final SecureRandom RANDOM = new SecureRandom();

    public record CheckResult(String state, long secondsRemaining) {}

    private final JdbcTemplate jdbc;
    private final JavaMailSender mailSender;
    private final PasswordEncoder passwords;
    private final String baseUrl;
    private final String mailFrom;

    public EmailVerificationService(JdbcTemplate jdbc, JavaMailSender mailSender, PasswordEncoder passwords,
                                    @Value("${app.public-base-url:http://localhost:8080}") String baseUrl,
                                    @Value("${app.mail-from:UTECommerce <no-reply@localhost>}") String mailFrom) {
        this.jdbc = jdbc;
        this.mailSender = mailSender;
        this.passwords = passwords;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.mailFrom = mailFrom;
    }

    @Transactional
    public void sendVerification(long userId, String email, String fullName) {
        jdbc.update("update email_verification_tokens set consumed_at = now() where user_id = ? and consumed_at is null", userId);
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        jdbc.update("insert into email_verification_tokens(user_id, token_hash, expires_at) values (?, ?, now() + interval '10 minutes')",
            userId, passwords.encode(code));

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(email);
        message.setSubject("Mã xác thực email UTECommerce");
        message.setText("Chào " + fullName + ",\n\n"
            + "Mã xác thực email UTECommerce của bạn là: " + code + "\n\n"
            + "Mã có hiệu lực trong 10 phút và chỉ dùng được một lần.\n\n"
            + "Nếu bạn không tạo tài khoản UTECommerce, hãy bỏ qua email này.");
        mailSender.send(message);
    }

    @Transactional
    public boolean verify(String email, String code) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        if (!codeValid(code) || normalized.isBlank()) return false;
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select t.id as token_id, t.user_id
            from email_verification_tokens t
            join users u on u.id = t.user_id
            where lower(u.email) = ? and t.consumed_at is null and t.expires_at > now()
              and t.failed_attempts < 5
              and u.email_verified = false
            order by t.created_at desc limit 1
            for update of t, u
            """, normalized);
        if (rows.isEmpty()) return false;
        Map<String, Object> row = rows.getFirst();
        String codeHash = jdbc.queryForObject("select token_hash from email_verification_tokens where id = ?", String.class, row.get("token_id"));
        if (!passwords.matches(code, codeHash)) {
            jdbc.update("""
                update email_verification_tokens
                set failed_attempts = failed_attempts + 1,
                    consumed_at = case when failed_attempts + 1 >= 5 then now() else consumed_at end
                where id = ?
                """, row.get("token_id"));
            return false;
        }
        jdbc.update("update users set email_verified = true where id = ? and email_verified = false", row.get("user_id"));
        jdbc.update("update email_verification_tokens set consumed_at = now() where id = ?", row.get("token_id"));
        return true;
    }

    @Transactional
    public CheckResult checkOrSendCode(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        if (normalized.isBlank()) return new CheckResult("UNKNOWN", 0);
        List<Map<String, Object>> users = jdbc.queryForList("""
            select id, email, full_name, email_verified from users
            where lower(email) = ? for update
            """, normalized);
        if (users.isEmpty()) return new CheckResult("UNKNOWN", 0);
        Map<String, Object> user = users.getFirst();
        if (Boolean.TRUE.equals(user.get("email_verified"))) return new CheckResult("VERIFIED", 0);
        long userId = ((Number) user.get("id")).longValue();

        List<Map<String, Object>> active = jdbc.queryForList("""
            select ceil(extract(epoch from (expires_at - now())))::bigint as seconds_left
            from email_verification_tokens
            where user_id = ? and consumed_at is null and expires_at > now() and failed_attempts < 5
            order by created_at desc limit 1
            """, userId);
        if (!active.isEmpty()) {
            long seconds = ((Number) active.getFirst().get("seconds_left")).longValue();
            return new CheckResult("ACTIVE", seconds);
        }

        List<Map<String, Object>> cooldown = jdbc.queryForList("""
            select ceil(extract(epoch from (max(created_at) + interval '1 minute' - now())))::bigint as seconds_left
            from email_verification_tokens
            where user_id = ? and created_at > now() - interval '1 minute'
            """, userId);
        if (!cooldown.isEmpty() && cooldown.getFirst().get("seconds_left") != null) {
            long seconds = ((Number) cooldown.getFirst().get("seconds_left")).longValue();
            if (seconds > 0) return new CheckResult("WAIT", seconds);
        }

        sendVerification(userId, (String) user.get("email"), (String) user.get("full_name"));
        return new CheckResult("SENT", 600);
    }

    @Transactional
    public void resend(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        List<Map<String, Object>> rows = jdbc.queryForList(
            "select id, email, full_name, email_verified from users where lower(email) = lower(?)", normalized);
        if (rows.isEmpty() || Boolean.TRUE.equals(rows.getFirst().get("email_verified"))) return;
        Map<String, Object> user = rows.getFirst();
        Integer recent = jdbc.queryForObject("""
            select count(*) from email_verification_tokens
            where user_id = ? and created_at > now() - interval '1 minute'
            """, Integer.class, user.get("id"));
        if (recent != null && recent > 0) return;
        sendVerification(((Number) user.get("id")).longValue(), (String) user.get("email"), (String) user.get("full_name"));
    }

    private boolean codeValid(String code) {
        return code != null && code.matches("\\d{6}");
    }
}
