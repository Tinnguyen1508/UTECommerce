package vn.ute.utecommerce.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {
    private final JdbcTemplate jdbc;
    public DashboardService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Map<String, Object> snapshot(LocalDate from, LocalDate to, Long categoryId, String channel, String origin) {
        LocalDate start = from == null ? LocalDate.now().minusDays(29) : from;
        LocalDate end = to == null ? LocalDate.now() : to;
        if (start.isAfter(end)) throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
        String dataOrigin = "LIVE".equals(origin) || "SYNTHETIC".equals(origin) ? origin : "ALL";
        String source = channel == null ? "" : channel.trim();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("from", start.toString()); result.put("to", end.toString());
        result.put("categoryId", categoryId); result.put("channel", source); result.put("origin", dataOrigin);
        result.put("revenue", revenue(start, end, categoryId, source, dataOrigin));
        result.put("dailyRevenue", dailyRevenue(start, end, categoryId, source, dataOrigin));
        result.put("downloads", downloads(start, end, categoryId, dataOrigin));
        result.put("dailyActivity", dailyActivity(start, end, categoryId, dataOrigin));
        result.put("leads", leads(start, end, categoryId, dataOrigin));
        result.put("funnel", funnel(start, end, categoryId, source, dataOrigin));
        result.put("sources", sources(start, end, categoryId, dataOrigin));
        result.put("safety", safety(start, end, dataOrigin));
        return result;
    }

    private Map<String, Object> revenue(LocalDate from, LocalDate to, Long category, String channel, String origin) {
        String filter = "o.paid_at >= ? and o.paid_at < (?::date + interval '1 day')";
        List<Object> args = new ArrayList<>(List.of(from, to));
        if (category != null) { filter += " and exists (select 1 from order_items oi join products p on p.id=oi.product_id where oi.order_id=o.id and p.category_id=?)"; args.add(category); }
        if (!channel.isBlank()) {
            if ("direct/unknown".equals(channel)) filter += " and exists (select 1 from traffic_sessions ts where ts.id=o.session_id and coalesce(nullif(ts.utm_source,''),'direct/unknown')='direct/unknown')";
            else { filter += " and exists (select 1 from traffic_sessions ts where ts.id=o.session_id and ts.utm_source=?)"; args.add(channel); }
        }
        if (!"ALL".equals(origin)) { filter += " and o.data_origin=?"; args.add(origin); }
        return jdbc.queryForMap("""
            select coalesce(sum(o.total_vnd),0) revenue, count(*) paid_orders,
              coalesce(sum(c.author_vnd),0) author_share, coalesce(sum(c.affiliate_vnd),0) affiliate_share,
              coalesce(sum(c.platform_vnd),0) platform_share
            from orders o left join (select oi.order_id, sum(c.author_vnd) author_vnd,
              sum(c.affiliate_vnd) affiliate_vnd, sum(c.platform_vnd) platform_vnd
              from commissions c join order_items oi on oi.id=c.order_item_id group by oi.order_id) c on c.order_id=o.id
            where o.status='PAID' and
            """ + filter, args.toArray());
    }

    private List<Map<String, Object>> dailyRevenue(LocalDate from, LocalDate to, Long category, String channel, String origin) {
        String filter = "o.paid_at >= ? and o.paid_at < (?::date + interval '1 day')";
        List<Object> args = new ArrayList<>(List.of(from, to));
        if (category != null) { filter += " and exists (select 1 from order_items oi join products p on p.id=oi.product_id where oi.order_id=o.id and p.category_id=?)"; args.add(category); }
        if (!channel.isBlank()) {
            if ("direct/unknown".equals(channel)) filter += " and exists (select 1 from traffic_sessions ts where ts.id=o.session_id and coalesce(nullif(ts.utm_source,''),'direct/unknown')='direct/unknown')";
            else { filter += " and exists (select 1 from traffic_sessions ts where ts.id=o.session_id and ts.utm_source=?)"; args.add(channel); }
        }
        if (!"ALL".equals(origin)) { filter += " and o.data_origin=?"; args.add(origin); }
        return jdbc.queryForList("""
            select to_char(date_trunc('day',o.paid_at)::date,'YYYY-MM-DD') as date_value,
              coalesce(sum(o.total_vnd),0) revenue, coalesce(sum(c.author_vnd),0) author_share,
              coalesce(sum(c.affiliate_vnd),0) affiliate_share, coalesce(sum(c.platform_vnd),0) platform_share
            from orders o left join (select oi.order_id, sum(c.author_vnd) author_vnd,
              sum(c.affiliate_vnd) affiliate_vnd, sum(c.platform_vnd) platform_vnd
              from commissions c join order_items oi on oi.id=c.order_item_id group by oi.order_id) c on c.order_id=o.id
            where o.status='PAID' and
            """ + filter + " group by 1 order by 1", args.toArray());
    }

    private Map<String, Object> downloads(LocalDate from, LocalDate to, Long category, String origin) {
        String filter = "dl.created_at >= ? and dl.created_at < (?::date + interval '1 day')";
        List<Object> args = new ArrayList<>(List.of(from, to));
        if (category != null) { filter += " and p.category_id=?"; args.add(category); }
        if (!"ALL".equals(origin)) { filter += " and dl.data_origin=?"; args.add(origin); }
        List<Object> params = new ArrayList<>();
        params.add(from); params.add(to); params.add(category); params.add(category); params.add(origin); params.add(origin); params.addAll(args);
        return jdbc.queryForMap("""
            select count(*) filter(where dl.result='SUCCESS' and dl.license_id is not null) paid_downloads,
              count(*) filter(where dl.result='SUCCESS' and dl.free_claim_id is not null) free_downloads,
              (select count(*) from license_activation_events e join licenses l on l.id=e.license_id
               join order_items oi on oi.id=l.order_item_id join products p2 on p2.id=oi.product_id
               where e.action='ACTIVATE' and e.result='SUCCESS' and e.created_at >= ? and e.created_at < (?::date + interval '1 day')
               and (?::bigint is null or p2.category_id=?) and (?='ALL' or e.data_origin=?)) activations
            from download_logs dl left join product_versions pv on pv.id=dl.version_id
            left join products p on p.id=pv.product_id where
            """ + filter, params.toArray());
    }

    private List<Map<String, Object>> dailyActivity(LocalDate from, LocalDate to, Long category, String origin) {
        return jdbc.queryForList("""
            select to_char(d.activity_day::date,'YYYY-MM-DD') activity_day,
              coalesce(x.downloads,0) downloads, coalesce(a.activations,0) activations
            from generate_series(?::date, ?::date, interval '1 day') d(activity_day)
            left join (select dl.created_at::date as activity_day, count(*) downloads from download_logs dl
              join product_versions pv on pv.id=dl.version_id join products p on p.id=pv.product_id
              where dl.result='SUCCESS' and (?::bigint is null or p.category_id=?) and (?='ALL' or dl.data_origin=?)
              group by 1) x on x.activity_day=d.activity_day
            left join (select e.created_at::date as activity_day, count(*) activations from license_activation_events e
              join licenses l on l.id=e.license_id join order_items oi on oi.id=l.order_item_id join products p on p.id=oi.product_id
              where e.action='ACTIVATE' and e.result='SUCCESS' and (?::bigint is null or p.category_id=?) and (?='ALL' or e.data_origin=?)
              group by 1) a on a.activity_day=d.activity_day order by d.activity_day
            """, from, to, category, category, origin, origin, category, category, origin, origin);
    }

    private Map<String, Object> leads(LocalDate from, LocalDate to, Long category, String origin) {
        return jdbc.queryForMap("""
            select count(distinct lower(fc.email)) leads,
              count(distinct lower(fc.email)) filter(where exists (
                select 1 from orders o where lower(o.email_snapshot)=lower(fc.email) and o.status='PAID'
                  and o.paid_at >= fc.claimed_at and o.paid_at < fc.claimed_at + interval '30 days'
                  and o.paid_at >= ? and o.paid_at < (?::date + interval '1 day')
                  and (?::bigint is null or exists(select 1 from order_items oi join products p on p.id=oi.product_id where oi.order_id=o.id and p.category_id=?))
                  and (?='ALL' or o.data_origin=?))) converted
            from free_claims fc where fc.claimed_at >= ? and fc.claimed_at < (?::date + interval '1 day')
              and (?::bigint is null or exists(select 1 from products p where p.id=fc.product_id and p.category_id=?))
              and (?='ALL' or fc.data_origin=?)
            """, from, to, category, category, origin, origin, from, to, category, category, origin, origin);
    }

    private List<Map<String, Object>> funnel(LocalDate from, LocalDate to, Long category, String channel, String origin) {
        return jdbc.queryForList("""
            select event_type, count(distinct te.session_id) sessions from tracking_events te
              left join traffic_sessions ts on ts.id=te.session_id left join products p on p.id=te.product_id
            where te.occurred_at >= ? and te.occurred_at < (?::date + interval '1 day')
              and te.event_type in ('page_view','product_view','add_to_cart','begin_checkout','purchase')
              and (?::bigint is null or p.category_id=? or te.product_id is null)
              and (?='' or (?='direct/unknown' and coalesce(nullif(ts.utm_source,''),'direct/unknown')='direct/unknown') or ts.utm_source=?)
              and (?='ALL' or te.data_origin=?)
            group by event_type order by case event_type when 'page_view' then 1 when 'product_view' then 2
              when 'add_to_cart' then 3 when 'begin_checkout' then 4 else 5 end
            """, from, to, category, category, channel, channel, channel, origin, origin);
    }

    private List<Map<String, Object>> sources(LocalDate from, LocalDate to, Long category, String origin) {
        return jdbc.queryForList("""
            select coalesce(nullif(ts.utm_source,''),'direct/unknown') source, count(distinct ts.id) sessions,
              count(distinct o.id) filter(where o.status='PAID') paid_orders,
              coalesce(sum(o.total_vnd) filter(where o.status='PAID'),0) revenue
            from traffic_sessions ts left join orders o on o.session_id=ts.id
            where ts.started_at >= ? and ts.started_at < (?::date + interval '1 day') and (?='ALL' or ts.data_origin=?)
              and (?::bigint is null or exists(select 1 from order_items oi join products p on p.id=oi.product_id where oi.order_id=o.id and p.category_id=?))
            group by 1 order by sessions desc
            """, from, to, origin, origin, category, category);
    }

    private Map<String, Object> safety(LocalDate from, LocalDate to, String origin) {
        return jdbc.queryForMap("""
            select (select count(*) from security_logs where result in ('FAIL','DENIED','INVALID') and created_at >= ? and created_at < (?::date + interval '1 day') and (?='ALL' or data_origin=?)) security_events,
              (select count(*) from payments where status='FAILED' and created_at >= ? and created_at < (?::date + interval '1 day') and (?='ALL' or data_origin=?)) failed_payments,
              (select count(*) from affiliate_clicks where suspected=true and clicked_at >= ? and clicked_at < (?::date + interval '1 day') and (?='ALL' or data_origin=?)) suspicious_clicks
            """, from, to, origin, origin, from, to, origin, origin, from, to, origin, origin);
    }
}
