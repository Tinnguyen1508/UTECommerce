package vn.ute.utecommerce.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AuthorFinancialService {
    private final JdbcTemplate jdbc;

    public AuthorFinancialService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> snapshot(String email, LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Khoảng ngày không hợp lệ.");
        }
        if (from.isBefore(to.minusDays(365))) {
            throw new IllegalArgumentException("Mỗi lần chỉ xem tối đa 366 ngày.");
        }

        Map<String, Object> summary = jdbc.queryForMap("""
            select count(distinct o.id) paid_orders,
                   coalesce(sum(oi.price_vnd), 0) gross_revenue,
                   coalesce(sum(c.author_vnd), 0) author_income
            from users u
            left join order_items oi on oi.author_id = u.id
            left join orders o on o.id = oi.order_id and o.status = 'PAID'
                and o.paid_at >= ? and o.paid_at < (?::date + interval '1 day')
            left join commissions c on c.order_item_id = oi.id
            where lower(u.email) = lower(?) and o.id is not null
            """, from, to, email);

        List<Map<String, Object>> daily = jdbc.queryForList("""
            select to_char(o.paid_at::date, 'YYYY-MM-DD') date_value,
                   count(distinct o.id) paid_orders,
                   coalesce(sum(oi.price_vnd), 0) gross_revenue,
                   coalesce(sum(c.author_vnd), 0) author_income
            from orders o
            join order_items oi on oi.order_id = o.id
            left join commissions c on c.order_item_id = oi.id
            where oi.author_id = (select id from users where lower(email) = lower(?))
              and o.status = 'PAID' and o.paid_at >= ? and o.paid_at < (?::date + interval '1 day')
            group by o.paid_at::date order by o.paid_at::date
            """, email, from, to);

        List<Map<String, Object>> products = jdbc.queryForList("""
            select p.id, p.name, count(distinct o.id) paid_orders,
                   coalesce(sum(case when o.id is not null then oi.price_vnd else 0 end), 0) gross_revenue,
                   coalesce(sum(c.author_vnd), 0) author_income
            from products p
            join users u on u.id = p.author_id
            left join order_items oi on oi.product_id = p.id
            left join orders o on o.id = oi.order_id and o.status = 'PAID'
                and o.paid_at >= ? and o.paid_at < (?::date + interval '1 day')
            left join commissions c on c.order_item_id = oi.id and o.id is not null
            where lower(u.email) = lower(?)
            group by p.id, p.name
            having count(distinct o.id) > 0
            order by author_income desc, paid_orders desc, p.name
            limit 10
            """, from, to, email);

        return Map.of("summary", summary, "daily", daily, "products", products,
            "from", from.toString(), "to", to.toString());
    }
}
