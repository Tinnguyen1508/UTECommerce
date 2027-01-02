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
    public record AffiliateClick(String productSlug, boolean attributable) {}
    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();

    public CatalogMarketingService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> products(String query, String category, String sort) {
        return products(query, category, sort, 0, 20);
    }

    public List<Map<String, Object>> products(String query, String category, String sort, int page, int pageSize) {
        String order = switch (sort == null ? "newest" : sort) {
            case "price-asc" -> "price_vnd asc, p.id desc";
            case "price-desc" -> "price_vnd desc, p.id desc";
            case "name" -> "lower(p.name) asc";
            case "best-selling" -> "sales_count desc, p.created_at desc";
            case "most-favorited" -> "favorite_count desc, p.created_at desc";
            case "top-rated" -> "rating_average desc, rating_count desc, p.created_at desc";
            default -> "p.created_at desc, p.id desc";
        };
        return queryProducts(query, category, order, page, pageSize);
    }

    private List<Map<String, Object>> queryProducts(String query, String category, String order, int page, int pageSize) {
        StringBuilder sql = new StringBuilder("""
            select p.id, p.author_id, p.name, p.slug, p.description,
                   coalesce((select round(p.price_vnd * (100 - pp.discount_percent) / 100.0)::bigint
                             from product_promotions pp where pp.product_id = p.id and pp.active = true
                               and pp.starts_at <= now() and pp.ends_at > now()
                             order by pp.created_at desc limit 1), p.price_vnd) as price_vnd,
                   c.name as category,
                   c.slug as category_slug, u.full_name as author,
                   (select pi.url from product_images pi where pi.product_id=p.id order by pi.position limit 1) as preview_url,
                   (select pv.version from product_versions pv where pv.product_id = p.id
                    order by pv.created_at desc limit 1) as version,
                   (select count(*) from order_items oi join orders o on o.id = oi.order_id
                    where oi.product_id = p.id and o.status = 'PAID') as sales_count,
                   (select count(*) from wishlists w where w.product_id = p.id) as favorite_count
                   , coalesce((select round(avg(f.rating), 1) from product_feedback f where f.product_id = p.id), 0) as rating_average
                   , (select count(*) from product_feedback f where f.product_id = p.id) as rating_count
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
        sql.append(" order by ").append(order).append(" limit ? offset ?");
        args.add(Math.max(1, Math.min(pageSize, 50)));
        args.add(Math.max(0, page) * Math.max(1, Math.min(pageSize, 50)));
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    public int countProducts(String query, String category) {
        StringBuilder sql = new StringBuilder("""
            select count(*) from products p join categories c on c.id = p.category_id
            where p.status = 'APPROVED' and c.active = true
            """);
        java.util.ArrayList<Object> args = new java.util.ArrayList<>();
        if (query != null && !query.isBlank()) {
            sql.append(" and (p.name ilike ? or coalesce(p.description, '') ilike ?)");
            args.add("%" + query.trim() + "%");
            args.add("%" + query.trim() + "%");
        }
        if (category != null && !category.isBlank()) {
            sql.append(" and c.slug = ?");
            args.add(category);
        }
        Integer count = jdbc.queryForObject(sql.toString(), Integer.class, args.toArray());
        return count == null ? 0 : count;
    }

    public List<Map<String, Object>> categories() {
        return jdbc.queryForList("select id, name, slug from categories where active = true order by name");
    }

    public Map<String, Object> product(String slug) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select p.id, p.name, p.slug, p.description,
                   coalesce((select round(p.price_vnd * (100 - pp.discount_percent) / 100.0)::bigint
                             from product_promotions pp where pp.product_id = p.id and pp.active = true
                               and pp.starts_at <= now() and pp.ends_at > now()
                             order by pp.created_at desc limit 1), p.price_vnd) as price_vnd,
                   c.name as category,
                   c.slug as category_slug, u.full_name as author,
                   p.demo_url,
                   p.intro_video_url,
                   (select pi.url from product_images pi where pi.product_id=p.id order by pi.position limit 1) as preview_url,
                   (select pv.version from product_versions pv where pv.product_id = p.id
                    order by pv.created_at desc limit 1) as version
                   , coalesce((select round(avg(f.rating), 1) from product_feedback f where f.product_id = p.id), 0) as rating_average
                   , (select count(*) from product_feedback f where f.product_id = p.id) as rating_count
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
    public boolean toggleWishlist(String email, long productId) {
        Long userId = jdbc.queryForObject("select id from users where email = ?", Long.class, email);
        Integer existing = jdbc.queryForObject(
            "select count(*) from wishlists where user_id = ? and product_id = ?", Integer.class, userId, productId);
        if (existing != null && existing > 0) {
            jdbc.update("delete from wishlists where user_id = ? and product_id = ?", userId, productId);
            return false;
        } else {
            jdbc.update("""
                insert into wishlists(user_id, product_id)
                select ?, id from products where id = ? and status = 'APPROVED'
                on conflict (user_id, product_id) do nothing
                """, userId, productId);
            return true;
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

    public AffiliateClick recordAffiliateClick(String code, String visitorId) {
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
        return new AffiliateClick((String) link.get("slug"), !suspected);
    }

    public List<Map<String, Object>> affiliateLinks(String email) {
        return jdbc.queryForList("""
            select al.id, al.code, al.active, al.created_at, p.id as product_id, p.name,
                   (select count(*) from affiliate_clicks ac where ac.link_id = al.id
                     and ac.data_origin = 'LIVE' and ac.suspected = false) as clicks,
                   (select count(*) from affiliate_clicks ac where ac.link_id = al.id
                     and ac.data_origin = 'LIVE' and ac.suspected = true) as suspected_clicks,
                   (select count(distinct o.id) from order_items oi join orders o on o.id = oi.order_id
                     where oi.affiliate_link_id = al.id and o.status = 'PAID' and o.data_origin = 'LIVE'
                       and exists (select 1 from payments pay where pay.order_id = o.id
                                   and pay.status = 'SUCCESS' and pay.provider in ('SEPAY', 'VNPAY'))) as conversions,
                   coalesce((select sum(c.affiliate_vnd) from commissions c
                     join order_items oi on oi.id = c.order_item_id join orders o on o.id = oi.order_id
                     where c.affiliate_id = al.affiliate_id and oi.affiliate_link_id = al.id
                       and o.status = 'PAID' and o.data_origin = 'LIVE'
                       and exists (select 1 from payments pay where pay.order_id = o.id
                                   and pay.status = 'SUCCESS' and pay.provider in ('SEPAY', 'VNPAY'))), 0) as earned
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
