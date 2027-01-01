package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final NotificationService notificationService;
    private final SecurityAuditService audit;
    private final EmailVerificationService emailVerification;

    public AccountService(JdbcTemplate jdbc, PasswordEncoder passwords, NotificationService notificationService,
                          SecurityAuditService audit, EmailVerificationService emailVerification) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.notificationService = notificationService;
        this.audit = audit;
        this.emailVerification = emailVerification;
    }

    @Transactional
    public void register(String email, String fullName, String password) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        String name = fullName == null ? "" : fullName.trim();
        if (!normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Email chưa đúng định dạng.");
        }
        if (name.isBlank() || name.length() > 255) throw new IllegalArgumentException("Họ tên là bắt buộc (tối đa 255 ký tự).");
        if (password == null || password.length() < 8) throw new IllegalArgumentException("Mật khẩu cần ít nhất 8 ký tự.");
        List<Map<String, Object>> existing = jdbc.queryForList("""
            select id, email_verified from users where lower(email) = ? for update
            """, normalizedEmail);
        boolean created = false;
        Long id;
        if (!existing.isEmpty()) {
            Map<String, Object> account = existing.getFirst();
            if (Boolean.TRUE.equals(account.get("email_verified"))) {
                throw new IllegalArgumentException("Email đã được đăng ký.");
            }
            id = ((Number) account.get("id")).longValue();
            jdbc.update("update users set password_hash = ?, full_name = ? where id = ?",
                passwords.encode(password), name, id);
        } else {
            int inserted = jdbc.update("""
                insert into users(email, password_hash, full_name, status, email_verified)
                values (?, ?, ?, 'ACTIVE', false)
                on conflict (email) do nothing
                """, normalizedEmail, passwords.encode(password), name);
            List<Map<String, Object>> saved = jdbc.queryForList(
                "select id, email_verified from users where lower(email) = ? for update", normalizedEmail);
            if (saved.isEmpty()) throw new IllegalStateException("Chưa tạo được tài khoản. Hãy thử lại.");
            Map<String, Object> account = saved.getFirst();
            if (inserted == 0 && Boolean.TRUE.equals(account.get("email_verified"))) {
                throw new IllegalArgumentException("Email đã được đăng ký.");
            }
            id = ((Number) account.get("id")).longValue();
            created = inserted == 1;
            if (!created) {
                jdbc.update("update users set password_hash = ?, full_name = ? where id = ?",
                    passwords.encode(password), name, id);
            }
        }
        Long roleId = jdbc.queryForObject("select id from roles where code = 'CUSTOMER'", Long.class);
        jdbc.update("insert into user_roles(user_id, role_id) values (?, ?) on conflict do nothing", id, roleId);
        emailVerification.sendVerification(id, normalizedEmail, name);
    }

    public void resendVerification(String email) {
        emailVerification.resend(email);
    }

    public boolean verifyEmail(String email, String code) {
        return emailVerification.verify(email, code);
    }

    public EmailVerificationService.CheckResult checkOrSendVerificationCode(String email) {
        return emailVerification.checkOrSendCode(email);
    }

    @Transactional
    public void requestRole(String email, String roleCode) {
        if (!"AUTHOR".equals(roleCode) && !"AFFILIATE".equals(roleCode)) {
            throw new IllegalArgumentException("Chỉ hỗ trợ yêu cầu vai trò AUTHOR hoặc AFFILIATE.");
        }
        Long userId = jdbc.queryForObject("select id from users where email = ?", Long.class, email);
        Long roleId = jdbc.queryForObject("select id from roles where code = ?", Long.class, roleCode);
        Integer existing = jdbc.queryForObject(
            "select count(*) from user_roles where user_id = ? and role_id = ?", Integer.class, userId, roleId);
        if (existing != null && existing > 0) throw new IllegalStateException("Bạn đã có vai trò này.");
        try {
            jdbc.update("""
                insert into role_requests(user_id, role_id, status)
                values (?, ?, 'PENDING')
                """, userId, roleId);
        } catch (DuplicateKeyException ex) {
            throw new IllegalStateException("Yêu cầu này đang chờ admin duyệt.");
        }
    }

    public List<Map<String, Object>> myRequests(String email) {
        return jdbc.queryForList("""
            select rr.id, r.code as role, rr.status, rr.reason, rr.created_at, rr.decided_at
            from role_requests rr join users u on u.id = rr.user_id
            join roles r on r.id = rr.role_id
            where u.email = ? order by rr.created_at desc
            """, email);
    }

    public List<Map<String, Object>> pendingRequests() {
        return jdbc.queryForList("""
            select rr.id, u.email, u.full_name, r.code as role, rr.created_at
            from role_requests rr join users u on u.id = rr.user_id
            join roles r on r.id = rr.role_id
            where rr.status = 'PENDING' order by rr.created_at
            """);
    }

    @Transactional
    public void reviewRole(long requestId, String adminEmail, boolean approve, String reason) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select rr.user_id, rr.role_id, rr.status from role_requests rr where rr.id = ?
            """, requestId);
        if (rows.isEmpty() || !"PENDING".equals(rows.getFirst().get("status"))) {
            throw new IllegalStateException("Yêu cầu không còn ở trạng thái chờ.");
        }
        Map<String, Object> row = rows.getFirst();
        Long reviewerId = jdbc.queryForObject("select id from users where email = ?", Long.class, adminEmail);
        String status = approve ? "APPROVED" : "REJECTED";
        jdbc.update("""
            update role_requests set status = ?, reason = ?, reviewer_id = ?, decided_at = now()
            where id = ? and status = 'PENDING'
            """, status, reason == null ? null : reason.substring(0, Math.min(reason.length(), 1000)), reviewerId, requestId);
        if (approve) {
            jdbc.update("""
                insert into user_roles(user_id, role_id) values (?, ?)
                on conflict (user_id, role_id) do nothing
                """, row.get("user_id"), row.get("role_id"));
        }
        String role = jdbc.queryForObject("select code from roles where id = ?", String.class, row.get("role_id"));
        jdbc.update("""
            insert into notifications(user_id, type, title, body, target_url)
            values (?, 'ROLE_REVIEW', ?, ?, '/account/roles')
            """, row.get("user_id"), approve ? "Yêu cầu vai trò đã được duyệt" : "Yêu cầu vai trò bị từ chối",
            reason == null || reason.isBlank() ? "Vai trò " + role + " đã được " + (approve ? "duyệt." : "từ chối.") : reason);
        audit.record(adminEmail, "ROLE_REVIEW", "SUCCESS", "ROLE_REQUEST", Long.toString(requestId), approve ? "APPROVED" : "REJECTED");
        notificationService.publish(((Number) row.get("user_id")).longValue(),
            approve ? "Yêu cầu vai trò đã được duyệt" : "Yêu cầu vai trò bị từ chối",
            reason == null || reason.isBlank() ? "Vai trò " + role + " đã được " + (approve ? "duyệt." : "từ chối.") : reason,
            "/account/roles");
    }
}
