package vn.ute.utecommerce.repository;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RecentlyViewedRepository {
    private final JdbcTemplate jdbc;

    public RecentlyViewedRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void record(long userId, long productId) {
        jdbc.update("""
            insert into product_views(user_id, product_id) values (?, ?)
            on conflict (user_id, product_id) do update
              set viewed_at = now(), view_count = product_views.view_count + 1
            """, userId, productId);
    }

    public List<Map<String, Object>> list(String email) {
        return jdbc.queryForList("""
            select p.id, p.name, p.slug, p.price_vnd, c.name as category,
                   coalesce((select round(p.price_vnd * (100 - pp.discount_percent) / 100.0)::bigint
                             from product_promotions pp where pp.product_id = p.id and pp.active = true
                               and pp.starts_at <= now() and pp.ends_at > now()
                             order by pp.created_at desc limit 1), p.price_vnd) as current_price_vnd,
                   v.viewed_at, v.view_count
            from product_views v join users u on u.id = v.user_id
            join products p on p.id = v.product_id join categories c on c.id = p.category_id
            where u.email = ? and p.status = 'APPROVED'
            order by v.viewed_at desc limit 50
            """, email);
    }

    public long userId(String email) {
        Long id = jdbc.queryForObject("select id from users where lower(email)=lower(?)", Long.class, email);
        if (id == null) throw new IllegalArgumentException("Không tìm thấy tài khoản.");
        return id;
    }
}
