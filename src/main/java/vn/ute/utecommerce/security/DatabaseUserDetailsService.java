package vn.ute.utecommerce.security;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final JdbcTemplate jdbc;

    public DatabaseUserDetailsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        List<Map<String, Object>> users = jdbc.queryForList(
            "select email, password_hash, status, email_verified from users where lower(email) = lower(?)", email);
        if (users.isEmpty() || !"ACTIVE".equals(users.getFirst().get("status"))) {
            throw new UsernameNotFoundException("Tài khoản không tồn tại hoặc đã bị khóa");
        }
        Map<String, Object> user = users.getFirst();
        List<String> roles = jdbc.queryForList("""
            select r.code from roles r
            join user_roles ur on ur.role_id = r.id
            join users u on u.id = ur.user_id
            where lower(u.email) = lower(?)
            """, String.class, email);
        return User.withUsername((String) user.get("email"))
            .password((String) user.get("password_hash"))
            .disabled(!Boolean.TRUE.equals(user.get("email_verified")))
            .disabled(!Boolean.TRUE.equals(user.get("email_verified")))
            .roles(roles.toArray(String[]::new))
            .build();
    }
}
