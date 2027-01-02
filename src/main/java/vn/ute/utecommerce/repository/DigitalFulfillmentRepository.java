package vn.ute.utecommerce.repository;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class DigitalFulfillmentRepository {
    private final JdbcTemplate jdbc;

    public DigitalFulfillmentRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> managerQueue() {
        return jdbc.queryForList("""
            select o.id as order_id, o.order_no, o.total_vnd, o.paid_at, u.full_name as buyer,
                   coalesce(df.status, 'READY') as fulfillment_status, df.shipper_id,
                   shipper.full_name as shipper_name
            from orders o join users u on u.id = o.user_id
            left join digital_fulfillments df on df.order_id = o.id
            left join users shipper on shipper.id = df.shipper_id
            where o.status = 'PAID' and coalesce(df.status, 'READY') <> 'COMPLETED'
            order by o.paid_at desc nulls last, o.id desc
            """);
    }

    public List<Map<String, Object>> shippers() {
        return jdbc.queryForList("""
            select u.id, u.full_name, u.email
            from users u join user_roles ur on ur.user_id = u.id join roles r on r.id = ur.role_id
            where r.code = 'SHIPPER' and u.status = 'ACTIVE'
            order by u.full_name, u.email
            """);
    }

    @Transactional
    public void assign(long orderId, long shipperId, long managerId) {
        Integer paid = jdbc.queryForObject("select count(*) from orders where id = ? and status = 'PAID'", Integer.class, orderId);
        Integer canShip = jdbc.queryForObject("""
            select count(*) from users u join user_roles ur on ur.user_id = u.id
            join roles r on r.id = ur.role_id where u.id = ? and u.status = 'ACTIVE' and r.code = 'SHIPPER'
            """, Integer.class, shipperId);
        if (paid == null || paid == 0) throw new IllegalArgumentException("Chỉ phân công đơn đã thanh toán.");
        if (canShip == null || canShip == 0) throw new IllegalArgumentException("Tài khoản được chọn chưa có vai trò Shipper.");
        jdbc.update("""
            insert into digital_fulfillments(order_id, shipper_id, assigned_by, status, assigned_at)
            values (?, ?, ?, 'ASSIGNED', now())
            on conflict (order_id) do update set shipper_id = excluded.shipper_id,
                assigned_by = excluded.assigned_by, status = 'ASSIGNED', assigned_at = now(), completed_at = null
            """, orderId, shipperId, managerId);
    }

    public List<Map<String, Object>> forShipper(String email) {
        return jdbc.queryForList("""
            select df.order_id, o.order_no, o.total_vnd, o.paid_at, df.status, df.assigned_at,
                   u.full_name as buyer,
                   (select count(*) from order_items oi where oi.order_id = o.id) as item_count,
                   (select count(*) from licenses l join order_items oi on oi.id = l.order_item_id
                    where oi.order_id = o.id and l.status = 'ACTIVE') as license_count
            from digital_fulfillments df join orders o on o.id = df.order_id
            join users shipper on shipper.id = df.shipper_id join users u on u.id = o.user_id
            where shipper.email = ? order by df.assigned_at desc, df.id desc
            """, email);
    }

    @Transactional
    public void complete(long orderId, String shipperEmail) {
        int changed = jdbc.update("""
            update digital_fulfillments df set status = 'COMPLETED', completed_at = now()
            from users u where u.id = df.shipper_id and u.email = ? and df.order_id = ? and df.status = 'ASSIGNED'
            """, shipperEmail, orderId);
        if (changed == 0) throw new IllegalArgumentException("Đơn không được giao cho bạn hoặc đã xử lý xong.");
    }

    public long userId(String email) {
        Long id = jdbc.queryForObject("select id from users where lower(email) = lower(?)", Long.class, email);
        if (id == null) throw new IllegalArgumentException("Không tìm thấy tài khoản.");
        return id;
    }

    public long userIdById(long id) {
        Long found = jdbc.queryForObject("select id from users where id = ?", Long.class, id);
        if (found == null) throw new IllegalArgumentException("Không tìm thấy tài khoản.");
        return found;
    }

    public String orderNo(long orderId) {
        String orderNo = jdbc.queryForObject("select order_no from orders where id = ?", String.class, orderId);
        if (orderNo == null) throw new IllegalArgumentException("Không tìm thấy đơn hàng.");
        return orderNo;
    }
}
