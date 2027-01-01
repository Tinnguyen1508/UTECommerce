package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdministrationService {
    private final JdbcTemplate jdbc;
    private final SecurityAuditService audit;

    private final org.springframework.security.core.session.SessionRegistry sessions;
    public AdministrationService(JdbcTemplate jdbc, SecurityAuditService audit,
                                 org.springframework.security.core.session.SessionRegistry sessions) {
        this.jdbc = jdbc;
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
        if (normalizedPhone.length() > 50) throw new IllegalArgumentException("Số điện thoại tối đa 50 ký tự.");
        if (!"vi".equals(locale) && !"en".equals(locale)) throw new IllegalArgumentException("Ngôn ngữ không hợp lệ.");
        jdbc.update("update users set full_name = ?, phone = ?, locale = ? where email = ?", name, normalizedPhone, locale, email);
    }

    public List<Map<String, Object>> categories() {
        return jdbc.queryForList("select c.id, c.name, c.slug, c.active, (select count(*) from products p where p.category_id = c.id) as products from categories c order by c.name");
    }

    @Transactional
    public void saveCategory(Long id, String name, String slug) {
        String cleanName = name == null ? "" : name.trim();
        String cleanSlug = slug == null ? "" : slug.trim().toLowerCase().replaceAll("[^a-z0-9-]", "-").replaceAll("-+", "-").replaceAll("^-|-$", "");
        if (cleanName.isBlank() || cleanName.length() > 150 || cleanSlug.isBlank() || cleanSlug.length() > 150)
            throw new IllegalArgumentException("Tên và slug danh mục là bắt buộc (tối đa 150 ký tự).");
        try {
            if (id == null) jdbc.update("insert into categories(name, slug, active) values (?, ?, true)", cleanName, cleanSlug);
            else jdbc.update("update categories set name = ?, slug = ? where id = ?", cleanName, cleanSlug, id);
        } catch (org.springframework.dao.DuplicateKeyException ex) {
            throw new IllegalArgumentException("Slug danh mục đã được sử dụng.");
        }
    }

    public void setCategoryActive(long id, boolean active) {
        jdbc.update("update categories set active = ? where id = ?", active, id);
    }

    public List<Map<String, Object>> users(String query) {
        String term = query == null ? "" : query.trim();
        return jdbc.queryForList("""
            select u.id, u.email, u.full_name, u.phone, u.status,
              coalesce(string_agg(r.code, ', ' order by r.code), 'CUSTOMER') as roles
            from users u left join user_roles ur on ur.user_id = u.id left join roles r on r.id = ur.role_id
            where (? = '' or u.email ilike ? or u.full_name ilike ?)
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

    public List<Map<String,Object>> products(String query) {
        String term = "%" + (query == null ? "" : query.trim()) + "%";
        return jdbc.queryForList("""
            select p.id,p.name,p.status,u.email from products p join users u on u.id=p.author_id
            where p.status <> 'ARCHIVED' and (p.name ilike ? or u.email ilike ?) order by p.id desc
            """, term, term);
    }

    @Transactional
    public void archive(long id, String adminEmail) {
        if (jdbc.update("update products set status='ARCHIVED',updated_at=now() where id=? and status <> 'ARCHIVED'",id)==0)
            throw new IllegalArgumentException("Sản phẩm đã bị gỡ hoặc không tồn tại.");
        audit.record(adminEmail, "PRODUCT_ARCHIVED", "SUCCESS", "PRODUCT", Long.toString(id), "ARCHIVED");
    }
}
