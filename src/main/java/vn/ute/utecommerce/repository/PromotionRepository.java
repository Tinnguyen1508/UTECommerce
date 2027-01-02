package vn.ute.utecommerce.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class PromotionRepository {
    private final JdbcTemplate jdbc;

    public PromotionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> list() {
        return jdbc.queryForList("""
            select pp.id, pp.name, pp.discount_percent, pp.starts_at, pp.ends_at, pp.active,
                   p.id as product_id, p.name as product_name, u.email as seller_email
            from product_promotions pp join products p on p.id = pp.product_id
            join users u on u.id = p.author_id order by pp.created_at desc limit 200
            """);
    }

    public List<Map<String, Object>> productOptions() {
        return jdbc.queryForList("select id, name from products where status = 'APPROVED' and price_vnd > 0 order by name");
    }

    public List<Map<String, Object>> productOptionsForAuthor(String email) {
        return jdbc.queryForList("""
            select p.id, p.name from products p join users u on u.id = p.author_id
            where u.email = ? and p.status = 'APPROVED' and p.price_vnd > 0 order by p.name
            """, email);
    }

    public List<Map<String, Object>> listForAuthor(String email) {
        return jdbc.queryForList("""
            select pp.id, pp.name, pp.discount_percent, pp.starts_at, pp.ends_at, pp.active,
                   p.id as product_id, p.name as product_name
            from product_promotions pp join products p on p.id = pp.product_id
            join users u on u.id = p.author_id where u.email = ?
            order by pp.created_at desc limit 100
            """, email);
    }

    @Transactional
    public void create(long productId, String name, int percent, OffsetDateTime startsAt,
                       OffsetDateTime endsAt, long managerId) {
        Integer exists = jdbc.queryForObject("select count(*) from products where id = ? and status = 'APPROVED' and price_vnd > 0", Integer.class, productId);
        if (exists == null || exists == 0) throw new IllegalArgumentException("Chọn sản phẩm đang bán và có giá lớn hơn 0.");
        jdbc.update("insert into product_promotions(product_id, name, discount_percent, starts_at, ends_at, created_by) values (?, ?, ?, ?, ?, ?)",
            productId, name, percent, startsAt, endsAt, managerId);
    }

    @Transactional
    public void createForAuthor(long productId, String name, int percent, OffsetDateTime startsAt,
                                OffsetDateTime endsAt, String email) {
        Integer owns = jdbc.queryForObject("""
            select count(*) from products p join users u on u.id = p.author_id
            where p.id = ? and u.email = ? and p.status = 'APPROVED' and p.price_vnd > 0
            """, Integer.class, productId, email);
        if (owns == null || owns == 0) throw new IllegalArgumentException("Chỉ tạo khuyến mãi cho sản phẩm đã duyệt của bạn.");
        Long sellerId = jdbc.queryForObject("select id from users where email = ?", Long.class, email);
        jdbc.update("insert into product_promotions(product_id, name, discount_percent, starts_at, ends_at, created_by) values (?, ?, ?, ?, ?, ?)",
            productId, name, percent, startsAt, endsAt, sellerId);
    }

    public void deactivateForAuthor(long promotionId, String email) {
        int changed = jdbc.update("""
            update product_promotions pp set active = false
            from products p join users u on u.id = p.author_id
            where pp.product_id = p.id and u.email = ? and pp.id = ? and pp.active = true
            """, email, promotionId);
        if (changed == 0) throw new IllegalArgumentException("Không tìm thấy khuyến mãi đang hoạt động của bạn.");
    }

    public void deactivate(long promotionId) {
        if (jdbc.update("update product_promotions set active = false where id = ? and active = true", promotionId) == 0)
            throw new IllegalArgumentException("Khuyến mãi không tồn tại hoặc đã tắt.");
    }
}
