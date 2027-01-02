package vn.ute.utecommerce.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LicenseService {
    private final JdbcTemplate jdbc;
    private final LicenseCryptoService crypto;
    private final SecurityAuditService audit;

    public LicenseService(JdbcTemplate jdbc, LicenseCryptoService crypto, SecurityAuditService audit) {
        this.jdbc = jdbc;
        this.crypto = crypto;
        this.audit = audit;
    }

    @Transactional
    public String activate(String email, long licenseId, String deviceId) {
        if (deviceId == null || deviceId.isBlank() || deviceId.length() > 200) {
            throw new IllegalArgumentException("Nhập một mã thiết bị dễ nhận biết.");
        }
        Map<String, Object> license = ownedLicense(email, licenseId);
        if (!"ACTIVE".equals(license.get("status"))) throw new IllegalStateException("License đã bị thu hồi.");
        String hash = sha256(deviceId.trim().toLowerCase());
        Integer exists = jdbc.queryForObject("""
            select count(*) from license_activations
            where license_id = ? and device_hash = ? and status = 'ACTIVE'
            """, Integer.class, licenseId, hash);
        if (exists != null && exists > 0) return "Thiết bị này đã được kích hoạt.";
        Integer activeCount = jdbc.queryForObject("""
            select count(*) from license_activations where license_id = ? and status = 'ACTIVE'
            """, Integer.class, licenseId);
        int maximum = ((Number) license.get("max_devices")).intValue();
        if (activeCount != null && activeCount >= maximum) {
            throw new IllegalStateException("License đã dùng hết số thiết bị cho phép.");
        }
        Long activationId = jdbc.queryForObject("""
            insert into license_activations(license_id, device_hash, status)
            values (?, ?, 'ACTIVE')
            on conflict (license_id, device_hash) do update
              set status = 'ACTIVE', activated_at = now(), deactivated_at = null
            returning id
            """, Long.class, licenseId, hash);
        jdbc.update("""
            insert into license_activation_events(license_id, activation_id, action, result)
            values (?, ?, 'ACTIVATE', 'SUCCESS')
            """, licenseId, activationId);
        return "Đã kích hoạt trên thiết bị.";
    }

    @Transactional
    public String deactivate(String email, long licenseId, String deviceId) {
        ownedLicense(email, licenseId);
        String hash = sha256(deviceId.trim().toLowerCase());
        int changed = jdbc.update("""
            update license_activations set status = 'DEACTIVATED', deactivated_at = now()
            where license_id = ? and device_hash = ? and status = 'ACTIVE'
            """, licenseId, hash);
        if (changed == 0) throw new IllegalArgumentException("Không tìm thấy thiết bị đang kích hoạt.");
        Long activationId = jdbc.queryForObject("""
            select id from license_activations where license_id = ? and device_hash = ?
            """, Long.class, licenseId, hash);
        jdbc.update("""
            insert into license_activation_events(license_id, activation_id, action, result)
            values (?, ?, 'DEACTIVATE', 'SUCCESS')
            """, licenseId, activationId);
        return "Đã hủy kích hoạt thiết bị.";
    }

    @Transactional
    public boolean verify(String email, String licenseKey) {
        if (licenseKey == null || licenseKey.isBlank()) return false;
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select l.id, l.key_hash, l.signed_payload, l.signature, l.key_id, l.status, o.status as order_status
            from licenses l join order_items oi on oi.id = l.order_item_id
            join orders o on o.id = oi.order_id join users u on u.id = o.user_id
            where u.email = ? and l.key_hash = ?
            """, email, sha256(licenseKey.trim()));
        if (rows.isEmpty()) return false;
        Map<String, Object> row = rows.getFirst();
        boolean signatureValid = crypto.verifyLicenseKey(licenseKey, (String) row.get("key_hash"),
            (String) row.get("signed_payload"), (String) row.get("signature"), (String) row.get("key_id"));
        jdbc.update("""
            insert into license_activation_events(license_id, action, result)
            select l.id, 'VERIFY', ?
            from licenses l where l.key_hash = ?
            """, signatureValid ? "SUCCESS" : "FAIL", sha256(licenseKey.trim()));
        return "ACTIVE".equals(row.get("status")) && "PAID".equals(row.get("order_status")) && signatureValid;
    }

    @Transactional
    public boolean verifyPublic(String licenseKey) {
        if (licenseKey == null || licenseKey.isBlank() || licenseKey.length() > 160) return false;
        String keyHash = sha256(licenseKey.trim());
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select l.id, l.key_hash, l.signed_payload, l.signature, l.key_id, l.status,
                   o.status as order_status
            from licenses l join order_items oi on oi.id = l.order_item_id
            join orders o on o.id = oi.order_id
            where l.key_hash = ?
            """, keyHash);
        boolean valid = false;
        if (!rows.isEmpty()) {
            Map<String, Object> row = rows.getFirst();
            valid = "ACTIVE".equals(row.get("status")) && "PAID".equals(row.get("order_status"))
                && crypto.verifyLicenseKey(licenseKey, (String) row.get("key_hash"),
                    (String) row.get("signed_payload"), (String) row.get("signature"), (String) row.get("key_id"));
        }
        jdbc.update("""
            insert into license_activation_events(license_id, action, result)
            select id, 'VERIFY', ? from licenses where key_hash = ?
            """, valid ? "SUCCESS" : "FAIL", keyHash);
        return valid;
    }

    public String publicKeyId() { return crypto.keyId(); }
    public String publicKeyBase64() { return crypto.publicKeyBase64(); }

    public List<Map<String, Object>> allForAdmin() {
        return jdbc.queryForList("""
            select l.id, l.status, l.key_id, l.issued_at, l.signed_payload,
                   u.email, oi.name_snapshot, o.order_no
            from licenses l join order_items oi on oi.id = l.order_item_id
            join orders o on o.id = oi.order_id join users u on u.id = o.user_id
            order by l.issued_at desc
            """);
    }

    @Transactional
    public void revoke(long licenseId, String adminEmail) {
        jdbc.update("""
            update licenses set status = 'REVOKED', revoked_at = coalesce(revoked_at, now())
            where id = ? and status = 'ACTIVE'
            """, licenseId);
        audit.record(adminEmail, "LICENSE_REVOKE", "SUCCESS", "LICENSE", Long.toString(licenseId), "admin_action");
        jdbc.update("""
            insert into license_activation_events(license_id, action, result)
            select id, 'VERIFY', 'REVOKED' from licenses where id = ?
            """, licenseId);
    }

    private Map<String, Object> ownedLicense(String email, long licenseId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select l.id, l.status, l.max_devices
            from licenses l join order_items oi on oi.id = l.order_item_id
            join orders o on o.id = oi.order_id join users u on u.id = o.user_id
            where l.id = ? and u.email = ? and o.status = 'PAID'
            for update of l
            """, licenseId, email);
        if (rows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy license thuộc đơn PAID của bạn.");
        return rows.getFirst();
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }
}
