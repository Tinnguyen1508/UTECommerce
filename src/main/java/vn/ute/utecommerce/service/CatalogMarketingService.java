package vn.ute.utecommerce.service;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogMarketingService {
    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();

    public CatalogMarketingService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> products(String query, String category, String sort) {
        String order = switch (sort == null ? "newest" : sort) {
            case "price-asc" -> "p.price_vnd asc, p.id desc";
            case "price-desc" -> "p.price_vnd desc, p.id desc";
            case "name" -> "lower(p.name) asc";
            default -> "p.created_at desc, p.id desc";
        };
        StringBuilder sql = new StringBuilder("""
            select p.id, p.name, p.slug, p.description, p.price_vnd, c.name as category,
                   c.slug as category_slug, u.full_name as author,
                   (select pi.url from product_images pi where pi.product_id=p.id order by pi.position limit 1) as preview_url,
                   (select pv.version from product_versions pv where pv.product_id = p.id
                    order by pv.created_at desc limit 1) as version
            from products p join categories c on c.id = p.category_id
            join users u on u.id = p.author_id
            where p.status = 'APPROVED' and c.active = true
            """);
        java.util.ArrayList<Object> args = new java.util.ArrayList<>();
        if (query != null && !query.isBlank()) {
            sql.append(" and (p.name ilike ? or coalesce(p.description, '') ilike ?)");
            String like = "%" + query.trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (category != null && !category.isBlank()) {
            sql.append(" and c.slug = ?");
            args.add(category);
        }
        sql.append(" order by ").append(order);
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    public List<Map<String, Object>> categories() {
        return jdbc.queryForList("select id, name, slug from categories where active = true order by name");
    }

    public Map<String, Object> product(String slug) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select p.id, p.name, p.slug, p.description, p.price_vnd, c.name as category,
                   c.slug as category_slug, u.full_name as author,
                   p.demo_url,
                   (select pi.url from product_images pi where pi.product_id=p.id order by pi.position limit 1) as preview_url,
                   (select pv.version from product_versions pv where pv.product_id = p.id
                    order by pv.created_at desc limit 1) as version
            from products p join categories c on c.id = p.category_id
            join users u on u.id = p.author_id
            where p.slug = ? and p.status = 'APPROVED'
            """, slug);
        if (rows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy sản phẩm.");
        return rows.getFirst();
    }

    public List<Map<String, Object>> wishlist(String email) {
        return jdbc.queryForList("""
            select p.id, p.name, p.slug, p.price_vnd, c.name as category
            from wishlists w join users u on u.id = w.user_id
            join products p on p.id = w.product_id join categories c on c.id = p.category_id
            where u.email = ? and p.status = 'APPROVED' order by w.created_at desc
            """, email);
    }

    @Transactional
    public void toggleWishlist(String email, long productId) {
        Long userId = jdbc.queryForObject("select id from users where email = ?", Long.class, email);
        Integer existing = jdbc.queryForObject(
            "select count(*) from wishlists where user_id = ? and product_id = ?", Integer.class, userId, productId);
        if (existing != null && existing > 0) {
            jdbc.update("delete from wishlists where user_id = ? and product_id = ?", userId, productId);
        } else {
            jdbc.update("""
                insert into wishlists(user_id, product_id)
                select ?, id from products where id = ? and status = 'APPROVED'
                on conflict (user_id, product_id) do nothing
                """, userId, productId);
        }
    }

    @Transactional
    public String createAffiliateLink(String email, long productId) {
        Long affiliateId = jdbc.queryForObject("select id from users where email = ?", Long.class, email);
        Integer allowed = jdbc.queryForObject("""
            select count(*) from user_roles ur join roles r on r.id = ur.role_id
            where ur.user_id = ? and r.code = 'AFFILIATE'
            """, Integer.class, affiliateId);
        if (allowed == null || allowed == 0) throw new IllegalStateException("Tài khoản chưa được duyệt vai trò AFFILIATE.");
        Integer productExists = jdbc.queryForObject(
            "select count(*) from products where id = ? and status = 'APPROVED'", Integer.class, productId);
        if (productExists == null || productExists == 0) throw new IllegalArgumentException("Sản phẩm không còn hoạt động.");
        List<Map<String, Object>> existing = jdbc.queryForList(
            "select code from affiliate_links where affiliate_id = ? and product_id = ?", affiliateId, productId);
        if (!existing.isEmpty()) return (String) existing.getFirst().get("code");
        byte[] bytes = new byte[9];
        random.nextBytes(bytes);
        String code = HexFormat.of().formatHex(bytes).toUpperCase();
        jdbc.update("""
            insert into affiliate_links(affiliate_id, product_id, code)
            values (?, ?, ?)
            """, affiliateId, productId, code);
        return code;
    }

    public String recordAffiliateClick(String code, String visitorId) {
        List<Map<String, Object>> links = jdbc.queryForList("""
            select al.id, al.product_id, p.slug
            from affiliate_links al join products p on p.id = al.product_id
            where al.code = ? and al.active = true and p.status = 'APPROVED'
            """, code);
        if (links.isEmpty()) throw new IllegalArgumentException("Link giới thiệu không hợp lệ.");
        Map<String, Object> link = links.getFirst();
        String visitorHash = sha256(visitorId == null ? "anonymous" : visitorId);
        Integer recent = jdbc.queryForObject("""
            select count(*) from affiliate_clicks
            where link_id = ? and visitor_hash = ? and clicked_at > now() - interval '1 hour'
            """, Integer.class, link.get("id"), visitorHash);
        boolean suspected = recent != null && recent >= 20;
        jdbc.update("""
            insert into affiliate_clicks(link_id, visitor_hash, suspected) values (?, ?, ?)
            """, link.get("id"), visitorHash, suspected);
        return (String) link.get("slug");
    }

    public List<Map<String, Object>> affiliateLinks(String email) {
        return jdbc.queryForList("""
            select al.id, al.code, al.active, al.created_at, p.id as product_id, p.name,
                   (select count(*) from affiliate_clicks ac where ac.link_id = al.id) as clicks,
                   coalesce((select sum(c.affiliate_vnd) from commissions c where c.affiliate_id = al.affiliate_id
                     and c.order_item_id in (select oi.id from order_items oi where oi.affiliate_link_id = al.id)), 0) as earned
            from affiliate_links al join users u on u.id = al.affiliate_id
            join products p on p.id = al.product_id
            where u.email = ? order by al.created_at desc
            """, email);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
