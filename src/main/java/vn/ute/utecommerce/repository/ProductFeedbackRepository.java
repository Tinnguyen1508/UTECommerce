package vn.ute.utecommerce.repository;

import java.util.List;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ProductFeedbackRepository {
    private final JdbcTemplate jdbc;

    public ProductFeedbackRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> forProduct(long productId) {
        return jdbc.queryForList("""
            select f.rating, f.body, f.media_url, f.created_at, u.full_name as reviewer
            from product_feedback f join users u on u.id = f.user_id
            where f.product_id = ? order by f.created_at desc limit 30
            """, productId);
    }

    public boolean canReview(long productId, String email) {
        Integer can = jdbc.queryForObject("""
            select case when exists (
              select 1 from order_items oi join orders o on o.id = oi.order_id
              join users u on u.id = o.user_id
              where oi.product_id = ? and u.email = ? and o.status = 'PAID'
            ) and not exists (
              select 1 from product_feedback f join users u on u.id = f.user_id
              where f.product_id = ? and u.email = ?
            ) then 1 else 0 end
            """, Integer.class, productId, email, productId, email);
        return can != null && can == 1;
    }

    @Transactional
    public void add(long productId, String email, int rating, String body, String mediaUrl) {
        List<Long> purchases = jdbc.query("""
            select oi.id from order_items oi join orders o on o.id = oi.order_id
            join users u on u.id = o.user_id
            where oi.product_id = ? and u.email = ? and o.status = 'PAID'
            order by o.paid_at desc limit 1
            """, (rs, row) -> rs.getLong(1), productId, email);
        if (purchases.isEmpty()) throw new IllegalArgumentException("Chỉ người mua đã thanh toán mới được đánh giá sản phẩm.");
        try {
            jdbc.update("insert into product_feedback(order_item_id, product_id, user_id, rating, body, media_url) "
                    + "select ?, ?, u.id, ?, ?, ? from users u where u.email = ?",
                purchases.getFirst(), productId, rating, body.trim(), mediaUrl, email);
        } catch (DuplicateKeyException ex) {
            throw new IllegalStateException("Bạn đã đánh giá sản phẩm này rồi.");
        }
    }
}
