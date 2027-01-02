package vn.ute.utecommerce.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DemoBootstrapService implements CommandLineRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;

    public DemoBootstrapService(JdbcTemplate jdbc, PasswordEncoder passwordEncoder,
                                @Value("${DEMO_BOOTSTRAP_SEED:false}") boolean enabled) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
    }

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (!enabled) return;
        seedUser("buyer@utecommerce.local", "Demo Buyer", "CUSTOMER");
        seedUser("author@utecommerce.local", "Demo Author", "AUTHOR");
        seedUser("affiliate@utecommerce.local", "Demo Affiliate", "AFFILIATE");
        seedUser("admin@utecommerce.local", "Demo Admin", "ADMIN");

        jdbc.update("""
            insert into categories(name, slug, active)
            values ('Source Code', 'source-code', true)
            on conflict (slug) do nothing
            """);
        long categoryId = jdbc.queryForObject(
            "select id from categories where slug = 'source-code'", Long.class);

        long authorId = userId("author@utecommerce.local");
        jdbc.update("""
            insert into products(author_id, category_id, name, slug, description, price_vnd, status)
            values (?, ?, 'Starter Dashboard Kit', 'starter-dashboard-kit',
                    'Gói giao diện mẫu để demo quy trình mua sản phẩm số. Sau thanh toán mô phỏng, người mua nhận license và file ZIP demo.',
                    199000, 'APPROVED')
            on conflict (slug) do nothing
            """, authorId, categoryId);
        long productId = jdbc.queryForObject(
            "select id from products where slug = 'starter-dashboard-kit'", Long.class);
        String checksum = sha256("UTECommerce starter demo package v1");
        jdbc.update("""
            insert into product_versions(product_id, version, storage_key, sha256, size_bytes)
            values (?, '1.0.0', 'demo/starter-dashboard-kit.zip', ?, 0)
            on conflict (product_id, version) do nothing
            """, productId, checksum);

        jdbc.update("""
            insert into products(author_id, category_id, name, slug, description, price_vnd, status)
            values (?, ?, 'Free Icon Starter Pack', 'free-icon-starter-pack',
                    'Gói icon mẫu miễn phí để demo lead magnet và link tải có thời hạn.', 0, 'APPROVED')
            on conflict (slug) do nothing
            """, authorId, categoryId);
        long freeProductId = jdbc.queryForObject(
            "select id from products where slug = 'free-icon-starter-pack'", Long.class);
        jdbc.update("""
            insert into product_versions(product_id, version, storage_key, sha256, size_bytes)
            values (?, '1.0.0', 'demo/free-icon-starter-pack.zip', ?, 0)
            on conflict (product_id, version) do nothing
            """, freeProductId, sha256("UTECommerce free icon demo package v1"));
    }

    private void seedUser(String email, String name, String role) {
        int created = jdbc.update("""
            insert into users(email, password_hash, full_name, status)
            values (?, ?, ?, 'ACTIVE')
            on conflict (email) do nothing
            """, email, passwordEncoder.encode("Demo@123"), name);
        if (created == 0) return;
        long userId = userId(email);
        Long roleId = jdbc.queryForObject("select id from roles where code = ?", Long.class, role);
        jdbc.update("""
            insert into user_roles(user_id, role_id) values (?, ?)
            on conflict (user_id, role_id) do nothing
            """, userId, roleId);
    }

    private long userId(String email) {
        return jdbc.queryForObject("select id from users where email = ?", Long.class, email);
    }

    private String sha256(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte item : digest) hex.append(String.format("%02x", item));
        return hex.toString();
    }
}
