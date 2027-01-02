package vn.ute.utecommerce.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommerceService {
    private final JdbcTemplate jdbc;
    private final LicenseCryptoService licenseCrypto;
    private final PrivateFileStorageService fileStorage;
    private final ProductVideoStorageService videoStorage;
    private final ProductImageStorageService imageStorage;
    private final PlatformPolicyService platformPolicy;
    private final NotificationService notificationService;
    private final SecurityAuditService audit;
    private final SecureRandom random = new SecureRandom();

    public CommerceService(JdbcTemplate jdbc, LicenseCryptoService licenseCrypto,
                           PrivateFileStorageService fileStorage, ProductVideoStorageService videoStorage,
                           ProductImageStorageService imageStorage,
                           PlatformPolicyService platformPolicy,
                           NotificationService notificationService,
                           SecurityAuditService audit) {
        this.jdbc = jdbc;
        this.licenseCrypto = licenseCrypto;
        this.fileStorage = fileStorage;
        this.videoStorage = videoStorage;
        this.imageStorage = imageStorage;
        this.platformPolicy = platformPolicy;
        this.notificationService = notificationService;
        this.audit = audit;
    }

    public long userId(String email) {
        Long id = jdbc.queryForObject("select id from users where lower(email) = lower(?)", Long.class, email);
        if (id == null) throw new IllegalArgumentException("Không tìm thấy tài khoản.");
        return id;
    }

    public List<Map<String, Object>> products() {
        return jdbc.queryForList("""
            select p.id, p.name, p.slug, p.description, p.price_vnd, c.name as category,
                   u.full_name as author,
                   (select pv.version from product_versions pv where pv.product_id = p.id
                    order by pv.created_at desc limit 1) as version
            from products p
            join categories c on c.id = p.category_id
            join users u on u.id = p.author_id
            where p.status = 'APPROVED' and c.active = true
            order by p.created_at desc, p.id desc
            """);
    }

    public List<Map<String, Object>> cart(String email) {
        return jdbc.queryForList("""
            select p.id, p.name,
                   coalesce((select round(p.price_vnd * (100 - pp.discount_percent) / 100.0)::bigint
                             from product_promotions pp where pp.product_id = p.id and pp.active = true
                               and pp.starts_at <= now() and pp.ends_at > now()
                             order by pp.created_at desc limit 1), p.price_vnd) as price_vnd,
                   p.slug
            from cart_items ci
            join users u on u.id = ci.user_id
            join products p on p.id = ci.product_id
            where u.email = ? and p.status = 'APPROVED'
            order by ci.created_at desc
            """, email);
    }

    public int cartCount(String email) {
        Integer count = jdbc.queryForObject("""
            select count(*) from cart_items ci
            join users u on u.id = ci.user_id
            join products p on p.id = ci.product_id
            where u.email = ? and p.status = 'APPROVED'
            """, Integer.class, email);
        return count == null ? 0 : count;
    }

    @Transactional
    public void addToCart(String email, long productId) {
        Long buyerId = userId(email);
        List<Long> owners = jdbc.query("select author_id from products where id = ? and status = 'APPROVED'",
            (rs, row) -> rs.getLong("author_id"), productId);
        if (owners.isEmpty()) throw new IllegalArgumentException("Sản phẩm không còn được bán.");
        if (owners.getFirst().equals(buyerId)) throw new IllegalArgumentException("Bạn không thể mua sản phẩm do chính mình đăng bán.");
        jdbc.update("""
            insert into cart_items(user_id, product_id) values (?, ?)
            on conflict (user_id, product_id) do nothing
            """, buyerId, productId);
    }

    @Transactional
    public String checkoutProduct(String email, String affiliateCode, String rawSessionId,
                                  String provider, long productId) {
        addToCart(email, productId);
        return checkout(email, affiliateCode, rawSessionId, provider, List.of(productId));
    }

    @Transactional
    public void removeFromCart(String email, long productId) {
        jdbc.update("""
            delete from cart_items ci using users u
            where ci.user_id = u.id and u.email = ? and ci.product_id = ?
            """, email, productId);
    }

    public String checkout(String email) {
        return checkout(email, null, null, "DEMO");
    }

    public String checkout(String email, String affiliateCode) {
        return checkout(email, affiliateCode, null, "DEMO");
    }

    public String checkout(String email, String affiliateCode, String rawSessionId) {
        return checkout(email, affiliateCode, rawSessionId, "DEMO");
    }

    @Transactional
    public String checkout(String email, String affiliateCode, String rawSessionId, String provider) {
        return checkout(email, affiliateCode, rawSessionId, provider, null);
    }

    @Transactional
    public String checkout(String email, String affiliateCode, String rawSessionId,
                           String provider, List<Long> selectedProductIds) {
        long buyerId = userId(email);
        String sessionId;
        try { sessionId = UUID.fromString(rawSessionId).toString(); }
        catch (Exception ignored) { sessionId = UUID.randomUUID().toString(); }
        jdbc.update("""
            insert into traffic_sessions(id, visitor_hash, user_id, utm_source, device_type, started_at, last_seen_at)
            values (cast(? as uuid), ?, ?, 'direct/unknown', 'unknown', now(), now())
            on conflict (id) do update set user_id = coalesce(traffic_sessions.user_id, excluded.user_id),
                                          last_seen_at = now()
            """, sessionId, sha256(sessionId), buyerId);
        List<Map<String, Object>> items = cart(email);
        if (selectedProductIds != null) {
            if (selectedProductIds.isEmpty()) throw new IllegalStateException("Hãy chọn ít nhất một sản phẩm để thanh toán.");
            java.util.Set<Long> selected = new java.util.HashSet<>(selectedProductIds);
            items = items.stream().filter(item -> selected.contains(((Number) item.get("id")).longValue())).toList();
            if (items.isEmpty()) throw new IllegalStateException("Các sản phẩm đã chọn không còn trong giỏ hàng.");
        }
        if (items.isEmpty()) throw new IllegalStateException("Giỏ hàng đang trống.");
        for (Map<String, Object> item : items) {
            Long ownerId = jdbc.queryForObject("select author_id from products where id = ?", Long.class,
                ((Number) item.get("id")).longValue());
            if (ownerId != null && ownerId == buyerId)
                throw new IllegalArgumentException("Bạn không thể mua sản phẩm do chính mình đăng bán.");
        }
        long total = items.stream().mapToLong(item -> ((Number) item.get("price_vnd")).longValue()).sum();
        String orderNo = "UTE-" + LocalDateTime.now().toString().replaceAll("[^0-9]", "").substring(0, 14)
            + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        Long orderId = jdbc.queryForObject("""
            insert into orders(order_no, user_id, email_snapshot, total_vnd, session_id, status, expires_at)
            values (?, ?, ?, ?, cast(? as uuid), 'PENDING',
                    case when ? = 'SEPAY' then null else now() + interval '15 minutes' end)
            returning id
            """, Long.class, orderNo, buyerId, email, total, sessionId, provider);

        for (Map<String, Object> item : items) {
            long productId = ((Number) item.get("id")).longValue();
            Map<String, Object> product = jdbc.queryForMap("""
                select p.id, p.author_id, p.name,
                       coalesce((select round(p.price_vnd * (100 - pp.discount_percent) / 100.0)::bigint
                                 from product_promotions pp where pp.product_id = p.id and pp.active = true
                                   and pp.starts_at <= now() and pp.ends_at > now()
                                 order by pp.created_at desc limit 1), p.price_vnd) as price_vnd,
                       pv.id as version_id
                from products p
                join lateral (
                    select id from product_versions where product_id = p.id
                    order by created_at desc limit 1
                ) pv on true
                where p.id = ? and p.status = 'APPROVED'
                """, productId);
            Long affiliateLinkId = null;
            if (affiliateCode != null && !affiliateCode.isBlank()) {
                List<Map<String, Object>> links = jdbc.queryForList("""
                    select al.id from affiliate_links al
                    where al.code = ? and al.product_id = ? and al.active = true
                      and al.affiliate_id <> ?
                    """, affiliateCode, productId, buyerId);
                if (!links.isEmpty()) affiliateLinkId = ((Number) links.getFirst().get("id")).longValue();
            }
            jdbc.update("""
                insert into order_items(order_id, product_id, version_id, author_id, name_snapshot, price_vnd, affiliate_link_id)
                values (?, ?, ?, ?, ?, ?, ?)
                """, orderId, productId, product.get("version_id"), product.get("author_id"),
                product.get("name"), product.get("price_vnd"), affiliateLinkId);
        }
        String txnRef = "VNPAY".equals(provider) ? orderNo
            : "SEPAY".equals(provider) ? "UTE" + String.format("%012d", orderId)
            : orderNo + "-DEMO";
        jdbc.update("""
            insert into payments(order_id, provider, txn_ref, amount_vnd, status)
            values (?, ?, ?, ?, 'PENDING')
            """, orderId, provider, txnRef, total);
        for (Map<String, Object> item : items) {
            jdbc.update("delete from cart_items where user_id = ? and product_id = ?", buyerId, item.get("id"));
        }
        return orderNo;
    }

    @Transactional
    public Map<String, Object> orderForUser(String email, String orderNo) {
        List<Long> expiredIds = jdbc.query("""
            update orders o set status = 'EXPIRED'
            from users u
            where o.user_id = u.id and o.order_no = ? and u.email = ?
              and o.status = 'PENDING' and o.expires_at <= now()
            returning o.id
            """, (rs, row) -> rs.getLong(1), orderNo, email);
        if (!expiredIds.isEmpty()) {
            jdbc.update("update payments set status = 'FAILED' where order_id = ? and status = 'PENDING'", expiredIds.getFirst());
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select o.id, o.order_no, o.total_vnd, o.status, o.created_at, o.paid_at,
                   p.status as payment_status, p.provider, p.txn_ref,
                   floor(extract(epoch from o.expires_at) * 1000)::bigint as expires_at_ms
            from orders o
            join users u on u.id = o.user_id
            left join payments p on p.order_id = o.id
            where o.order_no = ? and u.email = ?
            """, orderNo, email);
        if (rows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy đơn hàng của bạn.");
        return rows.getFirst();
    }

    @Transactional
    public boolean startSePayPaymentWindow(String email, String orderNo) {
        Map<String, Object> order = orderForUser(email, orderNo);
        if (!"PENDING".equals(order.get("status"))) return false;
        int updated = jdbc.update("""
            update orders o set expires_at = coalesce(o.expires_at, now() + interval '15 minutes')
            from users u
            where o.user_id = u.id and u.email = ? and o.order_no = ? and o.status = 'PENDING'
              and (o.expires_at is null or o.expires_at > now())
            """, email, orderNo);
        return updated == 1;
    }

    public List<Map<String, Object>> orderItemsForUser(String email, String orderNo) {
        return jdbc.queryForList("""
            select oi.name_snapshot, oi.price_vnd
            from orders o join users u on u.id = o.user_id
            join order_items oi on oi.order_id = o.id
            where o.order_no = ? and u.email = ?
            order by oi.id
            """, orderNo, email);
    }

    @Transactional
    public void payDemo(String email, String orderNo) {
        Map<String, Object> order = orderForUser(email, orderNo);
        if ("PAID".equals(order.get("status"))) return;
        if (!"PENDING".equals(order.get("status")) || !"DEMO".equals(order.get("provider"))) {
            throw new IllegalStateException("Đơn không ở trạng thái thanh toán demo.");
        }
        long orderId = ((Number) order.get("id")).longValue();
        jdbc.update("""
            update payments set status = 'SUCCESS', paid_at = now()
            where order_id = ? and status = 'PENDING' and provider = 'DEMO'
            """, orderId);
        int changed = jdbc.update("""
            update orders set status = 'PAID', paid_at = coalesce(paid_at, now())
            where id = ? and status = 'PENDING'
            """, orderId);
        if (changed > 0) finishPaidOrder(orderId, userId(email), orderNo, "Thanh toán mô phỏng thành công.");
    }

    @Transactional
    public String processVnpayResult(String orderNo, String txnNo, long amountInCents, boolean success) {
        return processPaymentResult("VNPAY", orderNo, txnNo, amountInCents, 100L, success);
    }

    @Transactional
    public String processSePayResult(String paymentCode, String transactionId, long amountVnd) {
        return processPaymentResult("SEPAY", paymentCode, transactionId, amountVnd, 1L, true);
    }

    private String processPaymentResult(String provider, String paymentRef, String txnNo,
                                        long receivedAmount, long amountMultiplier, boolean success) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select o.id, o.order_no, o.user_id, o.email_snapshot, o.total_vnd, o.status,
                   (o.status = 'PENDING' and o.expires_at <= now()) as expired, p.status as payment_status
            from orders o join payments p on p.order_id = o.id
            where p.provider = ? and p.txn_ref = ?
            for update of o, p
            """, provider, paymentRef);
        if (rows.isEmpty()) return "ORDER_NOT_FOUND";
        Map<String, Object> order = rows.getFirst();
        long orderId = ((Number) order.get("id")).longValue();
        String orderNo = (String) order.get("order_no");
        long expectedAmount = Math.multiplyExact(((Number) order.get("total_vnd")).longValue(), amountMultiplier);
        if (expectedAmount != receivedAmount) return "INVALID_AMOUNT";
        if (Boolean.TRUE.equals(order.get("expired")) || "EXPIRED".equals(order.get("status"))) {
            jdbc.update("update orders set status = 'EXPIRED' where id = ? and status = 'PENDING'", orderId);
            if (success) {
                jdbc.update("""
                    update payments set status = 'SUCCESS', provider_txn_no = ?, paid_at = now()
                    where order_id = ? and provider = ? and status in ('PENDING', 'FAILED')
                    """, txnNo, orderId, provider);
                notifyAdminsLatePayment(orderNo, txnNo, receivedAmount, amountMultiplier);
            } else {
                jdbc.update("update payments set status = 'FAILED' where order_id = ? and provider = ? and status = 'PENDING'", orderId, provider);
            }
            return "ORDER_EXPIRED";
        }
        if ("PAID".equals(order.get("status"))) return "ALREADY_PAID";
        if (!"PENDING".equals(order.get("status"))) return "ORDER_NOT_PENDING";
        if (!success) {
            jdbc.update("update payments set status = 'FAILED' where order_id = ? and status = 'PENDING'", orderId);
            jdbc.update("update orders set status = 'FAILED' where id = ? and status = 'PENDING'", orderId);
            return "FAILED";
        }
        jdbc.update("""
            update payments set status = 'SUCCESS', provider_txn_no = ?, paid_at = now()
            where order_id = ? and provider = ? and status = 'PENDING'
            """, txnNo, orderId, provider);
        int changed = jdbc.update("""
            update orders set status = 'PAID', paid_at = coalesce(paid_at, now())
            where id = ? and status = 'PENDING'
            """, orderId);
        if (changed > 0) {
            String paymentMessage = "SEPAY".equals(provider)
                ? "SePay đã xác nhận chuyển khoản ngân hàng."
                : "VNPay đã xác nhận thanh toán.";
            finishPaidOrder(orderId, ((Number) order.get("user_id")).longValue(), orderNo, paymentMessage);
            return "SUCCESS";
        }
        return "ALREADY_PAID";
    }

    private void notifyAdminsLatePayment(String orderNo, String transactionId, long receivedAmount, long amountMultiplier) {
        long amountVnd = amountMultiplier == 100L ? receivedAmount / 100L : receivedAmount;
        String message = "Đơn " + orderNo + " nhận được thanh toán sau hạn. Giao dịch " + transactionId
            + ", số tiền " + String.format("%,d", amountVnd).replace(',', '.') + " VND cần được kiểm tra/hoàn tiền.";
        List<Long> admins = jdbc.query("select ur.user_id from user_roles ur join roles r on r.id = ur.role_id where r.code = 'ADMIN'",
            (rs, row) -> rs.getLong(1));
        for (Long adminId : admins) {
            jdbc.update("insert into notifications(user_id, type, title, body, target_url) values (?, 'LATE_PAYMENT', 'Thanh toán đến sau hạn', ?, '/admin/dashboard')",
                adminId, message);
            notificationService.publish(adminId, "Thanh toán đến sau hạn", message, "/admin/dashboard");
        }
    }

    @Transactional(readOnly = true)
    public boolean isPaidForUser(String email, String orderNo) {
        return !jdbc.queryForList("select 1 from orders o join users u on u.id = o.user_id where o.order_no = ? and u.email = ? and o.status = 'PAID'",
            orderNo, email).isEmpty();
    }

    private void finishPaidOrder(long orderId, long buyerId, String orderNo, String paymentMessage) {
        var commissionPolicy = platformPolicy.current();
        jdbc.update("insert into digital_fulfillments(order_id, status) values (?, 'READY') on conflict (order_id) do nothing", orderId);
        List<Map<String, Object>> items = jdbc.queryForList("""
            select oi.id, oi.product_id, oi.author_id, oi.price_vnd, oi.name_snapshot, al.affiliate_id
            from order_items oi left join affiliate_links al on al.id = oi.affiliate_link_id
            where oi.order_id = ?
            """, orderId);
        for (Map<String, Object> item : items) {
            long itemId = ((Number) item.get("id")).longValue();
            long productId = ((Number) item.get("product_id")).longValue();
            long price = ((Number) item.get("price_vnd")).longValue();
            String licenseKey = newLicenseKey();
            String keyHash = sha256(licenseKey);
            String issuedAt = OffsetDateTime.now(ZoneOffset.UTC).withNano(0).toString();
            String payload = licenseCrypto.signedPayload(keyHash, itemId, productId, orderNo, issuedAt);
            jdbc.update("""
                insert into licenses(order_item_id, key_hash, signed_payload, signature, key_id, max_devices, key_ciphertext)
                values (?, ?, ?, ?, ?, 2, ?)
                on conflict (order_item_id) do nothing
                """, itemId, keyHash, payload, licenseCrypto.sign(payload), licenseCrypto.keyId(),
                licenseCrypto.encryptLicenseKey(licenseKey));
            boolean hasAffiliate = item.get("affiliate_id") != null;
            long authorShare = price * commissionPolicy.authorPercent() / 100;
            long affiliateShare = hasAffiliate ? price * commissionPolicy.affiliatePercent() / 100 : 0;
            jdbc.update("""
                insert into commissions(order_item_id, author_id, affiliate_id, author_vnd, affiliate_vnd, platform_vnd)
                values (?, ?, ?, ?, ?, ?)
                on conflict (order_item_id) do nothing
                """, itemId, item.get("author_id"), item.get("affiliate_id"), authorShare,
                affiliateShare, price - authorShare - affiliateShare);
            jdbc.update("""
                insert into affiliate_wallet_ledger(affiliate_id, entry_type, amount_vnd, source_commission_id, description)
                select c.affiliate_id, 'AFFILIATE_EARNING', c.affiliate_vnd, c.id, 'Hoa hồng affiliate từ đơn ' || o.order_no
                from commissions c
                join order_items oi on oi.id = c.order_item_id
                join orders o on o.id = oi.order_id
                where c.order_item_id = ? and c.affiliate_id is not null and c.affiliate_vnd > 0
                  and exists (select 1 from payments pay where pay.order_id = o.id
                              and pay.status = 'SUCCESS' and pay.provider in ('SEPAY', 'VNPAY'))
                on conflict (source_commission_id) do nothing
                """, itemId);
            jdbc.update("""
                insert into wallet_ledger(author_id, entry_type, amount_vnd, source_commission_id, description)
                select c.author_id, 'SALE_EARNING', c.author_vnd, c.id, 'Thu nhập từ đơn ' || o.order_no
                from commissions c
                join order_items oi on oi.id = c.order_item_id
                join orders o on o.id = oi.order_id
                where c.order_item_id = ? and c.author_vnd > 0
                on conflict (source_commission_id) do nothing
                """, itemId);
            long authorId = ((Number) item.get("author_id")).longValue();
            String productName = String.valueOf(item.get("name_snapshot"));
            String authorNotification = "Sản phẩm “" + productName + "” vừa được mua trong đơn " + orderNo
                + ". Thu nhập " + String.format("%,d", authorShare).replace(',', '.') + " VND đã được cộng vào ví.";
            jdbc.update("""
                insert into notifications(user_id, type, title, body, target_url)
                values (?, 'PRODUCT_SOLD', 'Sản phẩm đã được mua', ?, '/author/wallet')
                """, authorId, authorNotification);
            notificationService.publish(authorId, "Sản phẩm đã được mua", authorNotification, "/author/wallet");
        }
        jdbc.update("""
            insert into notifications(user_id, type, title, body, target_url)
            values (?, 'ORDER_PAID', 'Thanh toán thành công', ?, ?)
            """, buyerId, "Đơn " + orderNo + ": " + paymentMessage, "/orders/" + orderNo);
        notificationService.publish(buyerId, "Thanh toán thành công",
            "Đơn " + orderNo + ": " + paymentMessage, "/orders/" + orderNo);
        jdbc.update("""
            insert into tracking_events(event_uuid, session_id, user_id, product_id, order_id, event_type, page_path, properties)
            select ?, o.session_id, o.user_id, oi.product_id, o.id, 'purchase', '/orders',
                   jsonb_build_object('source', 'server', 'payment', 'paid')
            from orders o join order_items oi on oi.order_id = o.id
            where o.id = ? and o.session_id is not null
            order by oi.id limit 1
            on conflict do nothing
            """, UUID.randomUUID(), orderId);
    }

    public List<Map<String, Object>> orders(String email) {
        return jdbc.queryForList("""
            select o.order_no, o.total_vnd, o.status, o.created_at, o.paid_at, p.provider,
                   count(oi.id) as item_count
            from orders o join users u on u.id = o.user_id
            left join order_items oi on oi.order_id = o.id
            left join payments p on p.order_id = o.id
            where u.email = ?
            group by o.id, p.provider
            order by o.created_at desc
            """, email);
    }

    public List<Map<String, Object>> orderItems(String email, String orderNo) {
        orderForUser(email, orderNo);
        return jdbc.queryForList("""
            select oi.name_snapshot, oi.price_vnd, pv.version
            from order_items oi
            join orders o on o.id = oi.order_id
            join users u on u.id = o.user_id
            join product_versions pv on pv.id = oi.version_id
            where o.order_no = ? and u.email = ?
            order by oi.id
            """, orderNo, email);
    }

    public List<Map<String, Object>> licenses(String email) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select l.id, l.key_ciphertext, l.signed_payload as legacy_signed_payload, l.signature, l.key_id, l.status,
                   l.max_devices, l.issued_at, oi.name_snapshot, o.order_no,
                   count(la.id) filter (where la.status = 'ACTIVE') as active_devices
            from licenses l
            join order_items oi on oi.id = l.order_item_id
            join orders o on o.id = oi.order_id
            join users u on u.id = o.user_id
            left join license_activations la on la.license_id = l.id
            where u.email = ?
            group by l.id, oi.name_snapshot, o.order_no
            order by l.issued_at desc
            """, email);
        for (Map<String, Object> row : rows) {
            String ciphertext = (String) row.remove("key_ciphertext");
            String legacyPayload = (String) row.remove("legacy_signed_payload");
            row.put("license_key", ciphertext == null ? legacyPayload : licenseCrypto.decryptLicenseKey(ciphertext));
        }
        return rows;
    }

    @Transactional
    public byte[] download(String email, long licenseId) {
        Map<String, Object> row = jdbc.queryForMap("""
            select l.id, l.key_hash, l.signed_payload, l.signature, l.key_id, l.status as license_status,
                   o.status as order_status, oi.name_snapshot, pv.version, pv.storage_key
            from licenses l
            join order_items oi on oi.id = l.order_item_id
            join orders o on o.id = oi.order_id
            join users u on u.id = o.user_id
            join product_versions pv on pv.id = oi.version_id
            where l.id = ? and u.email = ?
            """, licenseId, email);
        boolean signatureValid = licenseCrypto.verifyStoredLicense((String) row.get("key_hash"),
            (String) row.get("signed_payload"), (String) row.get("signature"), (String) row.get("key_id"));
        if (!"ACTIVE".equals(row.get("license_status")) || !"PAID".equals(row.get("order_status")) || !signatureValid) {
            audit.record(email, "DOWNLOAD", "DENIED", "LICENSE", Long.toString(licenseId), "not_paid_or_invalid");
            throw new IllegalStateException("License không còn quyền tải file hoặc chữ ký không hợp lệ.");
        }
        byte[] actualFile = fileStorage.readIfPresent((String) row.get("storage_key"));
        if (actualFile == null) {
            audit.record(email, "DOWNLOAD", "DENIED", "LICENSE", Long.toString(licenseId), "product_file_missing");
            jdbc.update("""
                insert into download_logs(license_id, version_id, result)
                select ?, pv.id, 'MISSING_FILE' from order_items oi
                join product_versions pv on pv.id = oi.version_id
                where oi.id = (select order_item_id from licenses where id = ?)
                """, licenseId, licenseId);
            throw new IllegalStateException("File sản phẩm chưa có trong kho lưu trữ. Vui lòng liên hệ người bán để được hỗ trợ.");
        }
        jdbc.update("""
            insert into download_logs(license_id, version_id, result)
            select ?, pv.id, 'SUCCESS' from order_items oi
            join product_versions pv on pv.id = oi.version_id
            where oi.id = (select order_item_id from licenses where id = ?)
            """, licenseId, licenseId);
        return actualFile;
    }

    public List<Map<String, Object>> authorProducts(String email) {
        return jdbc.queryForList("""
            select p.id, p.name, p.slug, p.description, p.price_vnd, p.category_id, p.demo_url, p.intro_video_url, p.status, p.created_at,
                   c.name as category_name,
                   coalesce((select string_agg(pi.url, E'\\n' order by pi.position) from product_images pi where pi.product_id=p.id), '') as preview_image_urls,
                   (select pr.reason from product_reviews pr where pr.product_id = p.id order by pr.created_at desc limit 1) as review_reason
            from products p join users u on u.id = p.author_id join categories c on c.id = p.category_id
            where u.email = ? and p.status in ('APPROVED', 'PENDING', 'REJECTED') order by p.created_at desc
            """, email);
    }

    public List<Map<String, Object>> authorSales(String email) {
        return jdbc.queryForList("""
            select o.order_no, o.status, o.created_at, o.paid_at, oi.name_snapshot,
                   oi.price_vnd as unit_price_vnd, u.full_name as buyer_name, u.email as buyer_email
            from orders o
            join order_items oi on oi.order_id = o.id
            join products p on p.id = oi.product_id
            join users author on author.id = p.author_id
            join users u on u.id = o.user_id
            where author.email = ?
            order by o.created_at desc, o.order_no desc
            """, email);
    }

    public List<Map<String, Object>> authorCategories() {
        return jdbc.queryForList("select id, name from categories where active = true order by name");
    }

    @Transactional
    public void submitProduct(String email, String name, String description, long price, MultipartFile upload) {
        Long categoryId = jdbc.queryForObject("select id from categories where slug = 'source-code'", Long.class);
        submitProduct(email, name, description, price, categoryId, null, null, upload, null);
    }

    @Transactional
    public void submitProduct(String email, String name, String description, long price,
                              long categoryId, String demoUrl, String previewImageUrls, MultipartFile upload) {
        submitProduct(email, name, description, price, categoryId, demoUrl, previewImageUrls, upload, null);
    }

    @Transactional
    public void submitProduct(String email, String name, String description, long price,
                              long categoryId, String demoUrl, String previewImageUrls,
                              MultipartFile upload, MultipartFile introVideo) {
        submitProduct(email, name, description, price, categoryId, demoUrl, previewImageUrls, upload, introVideo, List.of());
    }

    @Transactional
    public void submitProduct(String email, String name, String description, long price,
                              long categoryId, String demoUrl, String previewImageUrls,
                              MultipartFile upload, MultipartFile introVideo, List<MultipartFile> previewImages) {
        if (name == null || name.isBlank() || name.length() > 255) throw new IllegalArgumentException("Tên sản phẩm không hợp lệ.");
        if (price < 0) throw new IllegalArgumentException("Giá phải từ 0 đồng trở lên.");
        if (description != null && description.length() > 5000) throw new IllegalArgumentException("Mô tả quá dài.");
        if (demoUrl != null && !demoUrl.isBlank() && !demoUrl.matches("https?://.{1,2000}")) throw new IllegalArgumentException("Link demo phải bắt đầu bằng http:// hoặc https://.");
        List<String> imageUrls = combinePreviewImages(parseImageUrls(previewImageUrls, false), imageStorage.store(previewImages));
        String introVideoUrl = videoStorage.store(introVideo);
        PrivateFileStorageService.StoredFile stored;
        try { stored = fileStorage.storeZip(upload); }
        catch (IllegalArgumentException ex) { audit.record(email, "UPLOAD", "FAIL", "PRODUCT_FILE", null, "invalid_zip"); throw ex; }
        String slug = name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "")
            + "-" + UUID.randomUUID().toString().substring(0, 6);
        long authorId = userId(email);
        Long productId = jdbc.queryForObject("""
            insert into products(author_id, category_id, name, slug, description, price_vnd, demo_url, intro_video_url, status)
            values (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING') returning id
            """, Long.class, authorId, categoryId, name.trim(), slug, description, price,
            demoUrl == null || demoUrl.isBlank() ? null : demoUrl.trim(), introVideoUrl);
        jdbc.update("""
            insert into product_versions(product_id, version, storage_key, sha256, size_bytes)
            values (?, '1.0.0', ?, ?, ?)
            """, productId, stored.storageKey(), stored.sha256(), stored.sizeBytes());
        savePreviewImages(productId, imageUrls);
    }

    @Transactional
    public void updateAuthorProduct(String email, long productId, String name, String description,
                                    long price, long categoryId, String demoUrl, String previewImageUrls,
                                    MultipartFile upload, MultipartFile introVideo) {
        updateAuthorProduct(email, productId, name, description, price, categoryId, demoUrl,
            previewImageUrls, upload, introVideo, List.of());
    }

    @Transactional
    public void updateAuthorProduct(String email, long productId, String name, String description,
                                    long price, long categoryId, String demoUrl, String previewImageUrls,
                                    MultipartFile upload, MultipartFile introVideo, List<MultipartFile> previewImages) {
        if (name == null || name.isBlank() || name.length() > 255) throw new IllegalArgumentException("Tên sản phẩm không hợp lệ.");
        if (price < 0 || description != null && description.length() > 5000) throw new IllegalArgumentException("Giá hoặc mô tả không hợp lệ.");
        if (demoUrl != null && !demoUrl.isBlank() && !demoUrl.matches("https?://.{1,2000}")) throw new IllegalArgumentException("Link demo phải bắt đầu bằng http:// hoặc https://.");
        Long authorId = userId(email);
        List<Map<String, Object>> rows = jdbc.queryForList("select status from products where id = ? and author_id = ? for update", productId, authorId);
        if (rows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy sản phẩm của bạn.");
        String status = (String) rows.getFirst().get("status");
        if ("ARCHIVED".equals(status)) throw new IllegalStateException("Không thể sửa sản phẩm đã lưu trữ.");
        String introVideoUrl = videoStorage.store(introVideo);
        jdbc.update("""
            update products set name = ?, description = ?, price_vnd = ?, category_id = ?, demo_url = ?,
                                intro_video_url = coalesce(?, intro_video_url),
                                status = 'PENDING', updated_at = now()
            where id = ? and author_id = ?
            """, name.trim(), description, price, categoryId,
            demoUrl == null || demoUrl.isBlank() ? null : demoUrl.trim(), introVideoUrl, productId, authorId);
        List<String> uploadedImages = imageStorage.store(previewImages);
        if ((previewImageUrls != null && !previewImageUrls.isBlank()) || !uploadedImages.isEmpty()) {
            List<String> submittedImages = parseImageUrls(previewImageUrls, false);
            if (submittedImages.isEmpty() && !uploadedImages.isEmpty()) {
                submittedImages = jdbc.query("select url from product_images where product_id = ? order by position",
                    (rs, row) -> rs.getString("url"), productId);
            }
            savePreviewImages(productId, combinePreviewImages(submittedImages, uploadedImages));
        }
        if (upload != null && !upload.isEmpty()) {
            PrivateFileStorageService.StoredFile stored;
            try { stored = fileStorage.storeZip(upload); }
            catch (IllegalArgumentException ex) { audit.record(email, "UPLOAD", "FAIL", "PRODUCT_FILE", Long.toString(productId), "invalid_zip"); throw ex; }
            String nextVersion = "1." + (jdbc.queryForObject("select count(*) from product_versions where product_id = ?", Integer.class, productId) + 1) + ".0";
            jdbc.update("insert into product_versions(product_id, version, storage_key, sha256, size_bytes) values (?, ?, ?, ?, ?)",
                productId, nextVersion, stored.storageKey(), stored.sha256(), stored.sizeBytes());
        }
    }

    @Transactional
    public void archiveAuthorProduct(String email, long productId) {
        Long authorId = userId(email);
        List<Map<String, Object>> rows = jdbc.queryForList(
            "select status from products where id = ? and author_id = ? for update", productId, authorId);
        if (rows.isEmpty() || "ARCHIVED".equals(rows.getFirst().get("status"))) {
            throw new IllegalArgumentException("Không tìm thấy sản phẩm đang quản lý.");
        }
        jdbc.update("update products set status = 'ARCHIVED', updated_at = now() where id = ? and author_id = ?",
            productId, authorId);
        audit.record(email, "PRODUCT_ARCHIVED", "SUCCESS", "PRODUCT", Long.toString(productId), "AUTHOR_REQUEST");
    }

    private List<String> parseImageUrls(String raw, boolean required) {
        List<String> urls = raw == null ? List.of() : java.util.Arrays.stream(raw.split("\\R"))
            .map(String::trim).filter(value -> !value.isBlank()).distinct().toList();
        if (required && urls.isEmpty()) throw new IllegalArgumentException("Thêm ít nhất một URL ảnh preview công khai.");
        if (urls.size() > 5) throw new IllegalArgumentException("Tối đa 5 ảnh preview.");
        for (String url : urls) if (url.length() > 2000 || !url.matches("https?://[^\\s]+"))
            throw new IllegalArgumentException("Mỗi ảnh cần có URL http:// hoặc https:// hợp lệ.");
        return urls;
    }

    private List<String> combinePreviewImages(List<String> urls, List<String> uploadedImages) {
        List<String> combined = java.util.stream.Stream.concat(urls.stream(), uploadedImages.stream()).distinct().toList();
        if (combined.size() > 5) throw new IllegalArgumentException("Tổng số ảnh preview không được vượt quá 5.");
        return combined;
    }

    private void savePreviewImages(long productId, List<String> urls) {
        jdbc.update("delete from product_images where product_id=?", productId);
        for (int i = 0; i < urls.size(); i++) {
            jdbc.update("insert into product_images(product_id,url,position) values(?,?,?)", productId, urls.get(i), i + 1);
        }
    }

    public List<Map<String, Object>> pendingProducts() {
        return jdbc.queryForList("""
            select p.id, p.name, p.description, p.price_vnd, p.intro_video_url, p.created_at, u.full_name as author
            from products p join users u on u.id = p.author_id
            where p.status = 'PENDING' order by p.created_at
            """);
    }

    @Transactional
    public void reviewProduct(String adminEmail, long productId, boolean approve, String reason) {
        Long reviewerId = userId(adminEmail);
        List<Map<String, Object>> products = jdbc.queryForList(
            "select id, status from products where id = ? for update", productId);
        if (products.isEmpty() || !"PENDING".equals(products.getFirst().get("status"))) {
            throw new IllegalStateException("Sản phẩm không còn ở trạng thái chờ duyệt.");
        }
        String decision = approve ? "APPROVED" : "REJECTED";
        jdbc.update("""
            update products set status = ?, updated_at = now()
            where id = ? and status = 'PENDING'
            """, decision, productId);
        jdbc.update("""
            insert into product_reviews(product_id, reviewer_id, decision, reason)
            values (?, ?, ?, ?)
            """, productId, reviewerId, decision, reason == null ? null : reason.substring(0, Math.min(reason.length(), 1000)));
        audit.record(adminEmail, "PRODUCT_REVIEW", "SUCCESS", "PRODUCT", Long.toString(productId), decision);
        Long authorId = jdbc.queryForObject("select author_id from products where id = ?", Long.class, productId);
        jdbc.update("""
            insert into notifications(user_id, type, title, body, target_url)
            values (?, 'PRODUCT_REVIEW', ?, ?, '/author/products')
            """, authorId, approve ? "Sản phẩm đã được duyệt" : "Sản phẩm bị từ chối",
            reason == null || reason.isBlank() ? "Sản phẩm đã được " + (approve ? "duyệt." : "từ chối.") : reason);
        notificationService.publish(authorId, approve ? "Sản phẩm đã được duyệt" : "Sản phẩm bị từ chối",
            reason == null || reason.isBlank() ? "Sản phẩm đã được " + (approve ? "duyệt." : "từ chối.") : reason,
            "/author/products");
    }

    private String newLicenseKey() {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        return "UTE-" + HexFormat.of().withUpperCase().formatHex(bytes);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
