package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ute.utecommerce.entity.CategoryEntity;
import vn.ute.utecommerce.entity.ProductEntity;
import vn.ute.utecommerce.repository.CategoryRepository;
import vn.ute.utecommerce.repository.ProductRepository;

@Service
public class AdministrationService {
    private final JdbcTemplate jdbc;
    private final CategoryRepository categories;
    private final ProductRepository productRepository;
    private final SecurityAuditService audit;

    private final org.springframework.security.core.session.SessionRegistry sessions;
    public AdministrationService(JdbcTemplate jdbc, CategoryRepository categories, ProductRepository productRepository,
                                 SecurityAuditService audit,
                                 org.springframework.security.core.session.SessionRegistry sessions) {
        this.jdbc = jdbc;
        this.categories = categories;
        this.productRepository = productRepository;
        this.audit = audit;
        this.sessions = sessions;
    }

    public Map<String, Object> profile(String email) {
        return jdbc.queryForMap("select email, full_name, phone, locale from users where email = ?", email);
    }

    public void updateProfile(String email, String fullName, String phone, String locale) {
        String name = fullName == null ? "" : fullName.trim();
        String normalizedPhone = phone == null ? "" : phone.trim();
        if (name.isBlank() || name.length() > 255) throw new IllegalArgumentException("Họ tên là bắt buộc (tối đa 255 ký tự).");
        if (!normalizedPhone.isEmpty() && !normalizedPhone.matches("0\\d{9}"))
            throw new IllegalArgumentException("Số điện thoại phải bắt đầu bằng 0 và gồm đúng 10 chữ số.");
        if (!"vi".equals(locale) && !"en".equals(locale)) throw new IllegalArgumentException("Ngôn ngữ không hợp lệ.");
        jdbc.update("update users set full_name = ?, phone = ?, locale = ? where email = ?", name, normalizedPhone, locale, email);
    }

    public List<Map<String, Object>> categories() {
        return categories.findAllByOrderByNameAsc().stream().map(category -> Map.<String, Object>of(
            "id", category.getId(), "name", category.getName(), "slug", category.getSlug(),
            "active", category.isActive(), "products", jdbc.queryForObject(
                "select count(*) from products where category_id = ?", Integer.class, category.getId())
        )).toList();
    }

    @Transactional
    public void saveCategory(Long id, String name, String slug) {
        String cleanName = name == null ? "" : name.trim();
        String cleanSlug = slug == null ? "" : slug.trim().toLowerCase().replaceAll("[^a-z0-9-]", "-").replaceAll("-+", "-").replaceAll("^-|-$", "");
        if (cleanName.isBlank() || cleanName.length() > 150 || cleanSlug.isBlank() || cleanSlug.length() > 150)
            throw new IllegalArgumentException("Tên và slug danh mục là bắt buộc (tối đa 150 ký tự).");
        boolean slugInUse = categories.findBySlug(cleanSlug)
            .filter(existing -> id == null || !existing.getId().equals(id)).isPresent();
        if (slugInUse) throw new IllegalArgumentException("Slug danh mục đã được sử dụng.");
        CategoryEntity category = id == null ? new CategoryEntity(cleanName, cleanSlug, true)
            : categories.findById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy danh mục."));
        category.setName(cleanName);
        category.setSlug(cleanSlug);
        categories.save(category);
    }

    @Transactional
    public void setCategoryActive(long id, boolean active) {
        CategoryEntity category = categories.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy danh mục."));
        category.setActive(active);
    }

    public List<Map<String, Object>> users(String query) {
        String term = query == null ? "" : query.trim();
        return jdbc.queryForList("""
            select u.id, u.email, u.full_name, u.phone, u.status,
              coalesce(string_agg(r.code, ', ' order by r.code), 'CUSTOMER') as roles
            from users u left join user_roles ur on ur.user_id = u.id left join roles r on r.id = ur.role_id
            where lower(u.email) not in (
                'buyer@utecommerce.local', 'author@utecommerce.local', 'affiliate@utecommerce.local'
            )
              and lower(u.email) not like 'synthetic.user.%@utecommerce.local'
              and (? = '' or u.email ilike ? or u.full_name ilike ?)
            group by u.id order by u.created_at desc limit 250
            """, term, "%" + term + "%", "%" + term + "%");
    }

    private String manageableUser(long id, String adminEmail) {
        var emails = jdbc.queryForList("""
            select email from users u where id = ? and not exists (
              select 1 from user_roles ur join roles r on r.id=ur.role_id
              where ur.user_id=u.id and r.code='ADMIN') for update
            """, String.class, id);
        if (emails.isEmpty() || adminEmail.equalsIgnoreCase(emails.getFirst()))
            throw new IllegalArgumentException("Không thể thực hiện thao tác với tài khoản này.");
        return emails.getFirst();
    }

    private void expireSessions(String email) {
        for (Object principal : sessions.getAllPrincipals()) {
            if (principal instanceof org.springframework.security.core.userdetails.UserDetails u
                    && email.equalsIgnoreCase(u.getUsername()))
                sessions.getAllSessions(principal, false).forEach(s -> s.expireNow());
        }
    }

    @Transactional
    public void setLocked(long id, boolean locked, String adminEmail) {
        String email = manageableUser(id, adminEmail);
        String next = locked ? "LOCKED" : "ACTIVE";
        jdbc.update("update users set status=? where id=?", next, id);
        if (locked) expireSessions(email);
        audit.record(adminEmail, "ACCOUNT_STATUS", "SUCCESS", "USER", Long.toString(id), next);
    }

    @Transactional
    public void revoke(long id, String role, String adminEmail) {
        if (!List.of("AUTHOR", "AFFILIATE").contains(role))
            throw new IllegalArgumentException("Vai trò không hợp lệ.");
        String email = manageableUser(id, adminEmail);
        int removed = jdbc.update("delete from user_roles where user_id=? and role_id=(select id from roles where code=?)",id,role);
        if (removed == 0) throw new IllegalArgumentException("Tài khoản không có quyền này.");
        jdbc.update("insert into user_roles(user_id,role_id) select ?,id from roles where code='CUSTOMER' on conflict do nothing", id);
        expireSessions(email);
        audit.record(adminEmail, "ROLE_REVOKED", "SUCCESS", "USER", Long.toString(id), role);
    }

    @Transactional
    public void grantRole(long id, String role, String adminEmail) {
        if (!List.of("AUTHOR", "AFFILIATE").contains(role))
            throw new IllegalArgumentException("Vai trò không hợp lệ.");
        manageableUser(id, adminEmail);
        int changed = jdbc.update("""
            insert into user_roles(user_id, role_id)
            select ?, id from roles where code = ?
            on conflict (user_id, role_id) do nothing
            """, id, role);
        if (changed == 0) throw new IllegalStateException("Tài khoản đã có vai trò này.");
        audit.record(adminEmail, "ROLE_GRANTED", "SUCCESS", "USER", Long.toString(id), role);
    }

    public List<Map<String,Object>> products(String query) {
        String term = "%" + (query == null ? "" : query.trim()) + "%";
        return jdbc.queryForList("""
            select p.id,p.name,p.status,u.email from products p join users u on u.id=p.author_id
            where p.status <> 'ARCHIVED' and (p.name ilike ? or u.email ilike ?) order by p.id desc
            """, term, term);
    }

    @Transactional
    public void archive(long id, String adminEmail) {
        ProductEntity product = productRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Sản phẩm đã bị gỡ hoặc không tồn tại."));
        if ("ARCHIVED".equals(product.getStatus()))
            throw new IllegalArgumentException("Sản phẩm đã bị gỡ hoặc không tồn tại.");
        product.setStatus("ARCHIVED");
        product.setUpdatedAt(java.time.OffsetDateTime.now());
        productRepository.save(product);
        audit.record(adminEmail, "PRODUCT_ARCHIVED", "SUCCESS", "PRODUCT", Long.toString(id), "ARCHIVED");
    }
}
