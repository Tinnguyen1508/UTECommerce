package vn.ute.utecommerce.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Adds clearly marked analytics/demo rows when DEMO_SYNTHETIC_SEED is enabled. */
@Component
public class DemoSyntheticDataService implements CommandLineRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final LicenseCryptoService crypto;
    private final boolean enabled;

    public DemoSyntheticDataService(JdbcTemplate jdbc, PasswordEncoder passwords,
                                    LicenseCryptoService crypto,
                                    @Value("${DEMO_SYNTHETIC_SEED:false}") boolean enabled) {
        this.jdbc = jdbc; this.passwords = passwords; this.crypto = crypto; this.enabled = enabled;
    }

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (!enabled) return;
        ensureCategories();
        ensureUsers();
        ensureProducts();
        if (count("select count(*) from orders where data_origin='SYNTHETIC'") > 0) return;
        List<Long> productIds = jdbc.queryForList("select id from products where status='APPROVED' order by id", Long.class);
        List<Long> buyers = jdbc.queryForList("select id from users where email like 'synthetic.user.%' or email='buyer@utecommerce.local' order by id", Long.class);
        List<Long> affiliateIds = jdbc.queryForList("""
            select u.id from users u join user_roles ur on ur.user_id=u.id join roles r on r.id=ur.role_id
            where r.code='AFFILIATE' and u.email like 'synthetic.user.%' order by u.email limit 40
            """, Long.class);
        List<Long> links = ensureAffiliateLinks(affiliateIds, productIds);
        List<UUID> sessions = seedSessions();
        seedJourneyEvents(sessions, productIds);
        seedOrders(buyers, productIds, sessions);
        seedLeads(buyers, sessions);
        seedClicks(links, sessions);
        seedSecurityEvents(buyers);
    }

    private void ensureCategories() {
        for (String[] category : new String[][]{{"UI Kit", "ui-kit"}, {"Template", "template"}}) {
            jdbc.update("insert into categories(name,slug,active) values (?,?,true) on conflict(slug) do nothing", category[0], category[1]);
        }
    }

    private void ensureUsers() {
        int missing = Math.max(0, 200 - count("select count(*) from users"));
        int start = count("select count(*) from users where email like 'synthetic.user.%'") + 1;
        String hash = passwords.encode("Synthetic@123");
        for (int i = start; i < start + missing; i++) {
            String email = String.format("synthetic.user.%03d@utecommerce.local", i);
            jdbc.update("insert into users(email,password_hash,full_name,status) values(?,?,?,'ACTIVE') on conflict(email) do nothing",
                email, hash, "Synthetic User " + i);
            long userId = jdbc.queryForObject("select id from users where email=?", Long.class, email);
            addRole(userId, "CUSTOMER");
            if (i <= 20) addRole(userId, "AUTHOR");
            if (i > 20 && i <= 60) addRole(userId, "AFFILIATE");
        }
    }

    private void ensureProducts() throws Exception {
        int missing = Math.max(0, 100 - count("select count(*) from products"));
        int offset = count("select count(*) from products where slug like 'synthetic-product-%'");
        List<Map<String, Object>> authors = jdbc.queryForList("""
            select u.id from users u join user_roles ur on ur.user_id=u.id join roles r on r.id=ur.role_id
            where r.code='AUTHOR' order by u.email
            """);
        List<Map<String, Object>> categories = jdbc.queryForList("select id from categories where active=true order by id");
        for (int n = 1; n <= missing; n++) {
            int sequence = offset + n;
            long authorId = ((Number) authors.get((sequence - 1) % authors.size()).get("id")).longValue();
            long categoryId = ((Number) categories.get((sequence - 1) % categories.size()).get("id")).longValue();
            String name = "Synthetic Digital Asset " + sequence;
            long productId = jdbc.queryForObject("""
                insert into products(author_id,category_id,name,slug,description,price_vnd,status,created_at,updated_at)
                values(?,?,?,?,?,?, 'APPROVED', now() - (? * interval '1 day'), now())
                on conflict(slug) do update set name=excluded.name returning id
                """, Long.class, authorId, categoryId, name, "synthetic-product-" + sequence,
                "Synthetic catalog fixture for analytics and demo only.", 49000L + (sequence % 8) * 10000L, sequence % 180);
            jdbc.update("""
                insert into product_versions(product_id,version,storage_key,sha256,size_bytes)
                values(?, '1.0.0', ?, ?, 0) on conflict(product_id,version) do nothing
                """, productId, "demo/synthetic-product-" + sequence + ".zip", sha256("synthetic-product-" + sequence));
        }
    }

    private List<Long> ensureAffiliateLinks(List<Long> affiliates, List<Long> products) {
        List<Long> links = new ArrayList<>();
        for (int i = 0; i < Math.min(40, affiliates.size()); i++) {
            long affiliateId = affiliates.get(i);
            long productId = products.get((i * 7) % products.size());
            String code = String.format("SYNTH-%03d", i + 1);
            jdbc.update("""
                insert into affiliate_links(affiliate_id,product_id,code,active)
                values(?,?,?,true) on conflict(affiliate_id,product_id) do nothing
                """, affiliateId, productId, code);
            Long id = jdbc.queryForObject("select id from affiliate_links where affiliate_id=? and product_id=?", Long.class, affiliateId, productId);
            links.add(id);
        }
        return links;
    }

    private List<UUID> seedSessions() {
        List<UUID> sessions = new ArrayList<>(2500);
        String[] sources = {"google", "facebook", "newsletter", "affiliate", "direct"};
        for (int i = 1; i <= 2500; i++) {
            UUID id = UUID.nameUUIDFromBytes(("UTE-SYNTH-SESSION-" + i).getBytes(StandardCharsets.UTF_8));
            LocalDateTime started = LocalDateTime.now().minusDays(180 - (i % 180)).minusMinutes(i % 59);
            String source = sources[i % sources.length];
            jdbc.update("""
                insert into traffic_sessions(id,visitor_hash,utm_source,utm_medium,utm_campaign,device_type,referrer_host,started_at,last_seen_at,data_origin)
                values(?,?,?,?,?,?,?,?,?,'SYNTHETIC') on conflict(id) do nothing
                """, id, sha256(id.toString()), source, source.equals("direct") ? null : "referral", "ute-synthetic-demo",
                i % 3 == 0 ? "mobile" : "desktop", source.equals("direct") ? null : source + ".example", started, started.plusMinutes(16));
            sessions.add(id);
        }
        return sessions;
    }

    private void seedJourneyEvents(List<UUID> sessions, List<Long> products) {
        String[] types = {"page_view", "product_view", "add_to_cart", "begin_checkout"};
        List<Object[]> batch = new ArrayList<>(10000);
        for (int i = 0; i < sessions.size(); i++) {
            for (int step = 0; step < types.length; step++) {
                Long productId = step == 0 ? null : products.get((i + step) % products.size());
                batch.add(new Object[]{UUID.nameUUIDFromBytes(("UTE-SYNTH-EVENT-" + i + "-" + step).getBytes(StandardCharsets.UTF_8)),
                    sessions.get(i), productId, types[step], "/synthetic/" + types[step],
                    LocalDateTime.now().minusDays(180 - (i % 180)).plusMinutes(step * 2), "SYNTHETIC"});
            }
        }
        jdbc.batchUpdate("""
            insert into tracking_events(event_uuid,session_id,product_id,event_type,page_path,occurred_at,data_origin)
            values(?,?,?,?,?,?,?) on conflict(event_uuid) do nothing
            """, batch);
    }

    private void seedOrders(List<Long> buyers, List<Long> products, List<UUID> sessions) {
        List<Map<String, Object>> productsWithVersion = jdbc.queryForList("""
            select p.id,p.author_id,p.name,p.price_vnd,
              (select pv.id from product_versions pv where pv.product_id=p.id order by pv.id limit 1) version_id
            from products p where p.status='APPROVED' order by p.id
            """);
        for (int i = 1; i <= 500; i++) {
            Map<String, Object> product = productsWithVersion.get((i * 13) % productsWithVersion.size());
            long buyerId = i <= 50 ? buyers.get(i % buyers.size()) : buyers.get((i * 17) % buyers.size());
            long productId = ((Number) product.get("id")).longValue();
            long price = ((Number) product.get("price_vnd")).longValue();
            boolean paid = i <= 350;
            boolean failed = i > 350 && i <= 400;
            String status = paid ? "PAID" : failed ? "FAILED" : i <= 450 ? "EXPIRED" : "CANCELLED";
            LocalDateTime created = LocalDateTime.now().minusDays(180 - (i % 180));
            UUID session = sessions.get(i - 1);
            Long affiliateLink = null;
            if (paid && i % 3 == 0) {
                List<Long> matching = jdbc.queryForList("select id from affiliate_links where product_id=? and code like 'SYNTH-%' order by id limit 1", Long.class, productId);
                if (!matching.isEmpty()) affiliateLink = matching.getFirst();
            }
            Long orderId = jdbc.queryForObject("""
                insert into orders(order_no,user_id,email_snapshot,session_id,total_vnd,status,created_at,paid_at,expires_at,data_origin)
                select ?,u.id,u.email,?,?,?, ?, ?, ?, 'SYNTHETIC' from users u where u.id=? returning id
                """, Long.class, String.format("UTE-SYNTH-%04d", i), session, price, status, created,
                paid ? created.plusMinutes(4) : null, created.plusHours(1), buyerId);
            Long itemId = jdbc.queryForObject("""
                insert into order_items(order_id,product_id,version_id,author_id,name_snapshot,price_vnd,affiliate_link_id)
                values(?,?,?,?,?,?,?) returning id
                """, Long.class, orderId, productId, product.get("version_id"), product.get("author_id"), product.get("name"), price, affiliateLink);
            String txn = String.format("SYNTH-TXN-%04d", i);
            jdbc.update("""
                insert into payments(order_id,provider,txn_ref,provider_txn_no,amount_vnd,status,paid_at,created_at,data_origin)
                values(?, 'DEMO', ?, ?, ?, ?, ?, ?, 'SYNTHETIC')
                """, orderId, txn, txn, price, paid ? "SUCCESS" : "FAILED", paid ? created.plusMinutes(4) : null, created);
            if (paid) {
                Long affiliateId = affiliateLink == null ? null : jdbc.queryForObject("select affiliate_id from affiliate_links where id=?", Long.class, affiliateLink);
                Long authorId = ((Number) product.get("author_id")).longValue();
                long authorShare = price * 70 / 100; long affiliateShare = affiliateId == null ? 0 : price * 10 / 100;
                jdbc.update("insert into commissions(order_item_id,author_id,affiliate_id,author_vnd,affiliate_vnd,platform_vnd,created_at) values(?,?,?,?,?,?,?)",
                    itemId, authorId, affiliateId, authorShare, affiliateShare, price - authorShare - affiliateShare, created.plusMinutes(4));
                String key = String.format("UTE-SYNTH-LICENSE-%04d", i);
                jdbc.update("insert into licenses(order_item_id,key_hash,signed_payload,signature,key_id,max_devices,issued_at) values(?,?,?,?,?,2,?)",
                    itemId, sha256(key), key, crypto.sign(key), crypto.keyId(), created.plusMinutes(4));
                jdbc.update("""
                    insert into tracking_events(event_uuid,session_id,user_id,product_id,order_id,event_type,page_path,properties,occurred_at,data_origin)
                    values(?,?,?,?,?,'purchase','/orders','{"source":"server","synthetic":true}'::jsonb,?,'SYNTHETIC')
                    """, UUID.nameUUIDFromBytes(("UTE-SYNTH-PURCHASE-" + i).getBytes(StandardCharsets.UTF_8)), session,
                    buyerId, productId, orderId, created.plusMinutes(4));
                if (i % 2 == 0) jdbc.update("insert into download_logs(license_id,version_id,result,created_at,data_origin) values((select id from licenses where order_item_id=?),?,'SUCCESS',?,'SYNTHETIC')",
                    itemId, product.get("version_id"), created.plusMinutes(8));
                if (i % 3 == 0) seedActivation(itemId, created.plusMinutes(6));
            }
        }
    }

    private void seedActivation(long itemId, LocalDateTime at) {
        Long licenseId = jdbc.queryForObject("select id from licenses where order_item_id=?", Long.class, itemId);
        String hash = sha256("synthetic-device-" + itemId);
        Long activationId = jdbc.queryForObject("""
            insert into license_activations(license_id,device_hash,status,activated_at)
            values(?,?,'ACTIVE',?) on conflict(license_id,device_hash) do update set status='ACTIVE' returning id
            """, Long.class, licenseId, hash, at);
        jdbc.update("insert into license_activation_events(license_id,activation_id,action,result,created_at,data_origin) values(?,?,'ACTIVATE','SUCCESS',?,'SYNTHETIC')",
            licenseId, activationId, at);
    }

    private void seedLeads(List<Long> buyers, List<UUID> sessions) {
        Long productId = jdbc.queryForObject("select id from products where slug='free-icon-starter-pack'", Long.class);
        Long versionId = jdbc.queryForObject("select id from product_versions where product_id=? order by id limit 1", Long.class, productId);
        for (int i = 1; i <= 250; i++) {
            long leadBuyerId = buyers.get(i % buyers.size());
            String email = i <= 50 ? jdbc.queryForObject("select email from users where id=?", String.class, leadBuyerId)
                : String.format("synthetic.lead.%03d@example.test", i);
            Long claimUserId = i <= 50 || i % 4 == 0 ? Long.valueOf(leadBuyerId) : null;
            LocalDateTime claimed = LocalDateTime.now().minusDays(180 - (i % 180));
            jdbc.update("""
                insert into free_claims(product_id,version_id,user_id,email,token_hash,expires_at,claimed_at,downloaded_at,data_origin)
                values(?,?,?,?,?,?,?,?,'SYNTHETIC') on conflict(token_hash) do nothing
                """, productId, versionId, claimUserId, email,
                sha256("SYNTHETIC-LEAD-" + i), claimed.plusMinutes(30), claimed, i % 2 == 0 ? claimed.plusMinutes(10) : null);
            if (i % 2 == 0) jdbc.update("insert into download_logs(free_claim_id,version_id,result,created_at,data_origin) values((select id from free_claims where token_hash=?),?,'SUCCESS',?,'SYNTHETIC')",
                sha256("SYNTHETIC-LEAD-" + i), versionId, claimed.plusMinutes(10));
        }
    }

    private void seedClicks(List<Long> links, List<UUID> sessions) {
        for (int i = 1; i <= 800 && !links.isEmpty(); i++) {
            jdbc.update("insert into affiliate_clicks(link_id,visitor_hash,suspected,clicked_at,data_origin) values(?,?,?,now()-(? * interval '1 day'),'SYNTHETIC')",
                links.get((i - 1) % links.size()), sha256(sessions.get(i % sessions.size()).toString()), i % 53 == 0, i % 180);
        }
    }

    private void seedSecurityEvents(List<Long> buyers) {
        for (int i = 1; i <= 36; i++) jdbc.update("""
            insert into security_logs(user_id,event_type,result,target_type,reason_code,created_at,data_origin)
            values(?,'SYNTHETIC_AUDIT',?,'DEMO','synthetic_fixture',now()-(? * interval '1 day'),'SYNTHETIC')
            """, buyers.get(i % buyers.size()), i % 3 == 0 ? "DENIED" : "FAIL", i % 90);
    }

    private void addRole(long userId, String role) {
        jdbc.update("insert into user_roles(user_id,role_id) select ?,id from roles where code=? on conflict do nothing", userId, role);
    }
    private int count(String sql) { return jdbc.queryForObject(sql, Integer.class); }
    private String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
}
