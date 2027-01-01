package vn.ute.utecommerce.service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FreeClaimService {
    private final JdbcTemplate jdbc;
    private final JavaMailSender mailSender;
    private final PrivateFileStorageService storage;
    private final String baseUrl;
    private final SecureRandom random = new SecureRandom();

    public FreeClaimService(JdbcTemplate jdbc, JavaMailSender mailSender, PrivateFileStorageService storage,
                            @Value("${app.base-url:http://localhost:8080}") String baseUrl) {
        this.jdbc = jdbc;
        this.mailSender = mailSender;
        this.storage = storage;
        this.baseUrl = baseUrl.replaceAll("/$", "");
    }

    @Transactional
    public ClaimResult claim(long productId, String email, boolean marketingOptIn) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        if (!normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Email chưa đúng định dạng.");
        }
        Map<String, Object> product;
        try {
            product = jdbc.queryForMap("""
                select p.id, p.name, p.price_vnd, pv.id as version_id, pv.version
                from products p join lateral (
                  select id, version from product_versions where product_id = p.id
                  order by created_at desc limit 1
                ) pv on true
                where p.id = ? and p.status = 'APPROVED'
                """, productId);
        } catch (Exception ex) { throw new IllegalArgumentException("Không tìm thấy sản phẩm miễn phí."); }
        if (((Number) product.get("price_vnd")).longValue() != 0) {
            throw new IllegalArgumentException("Chỉ sản phẩm 0 đồng được nhận qua lead magnet.");
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String tokenHash = sha256(token);
        jdbc.update("""
            insert into free_claims(product_id, version_id, email, token_hash, expires_at, marketing_opt_in)
            values (?, ?, ?, ?, now() + interval '30 minutes', ?)
            """, productId, product.get("version_id"), normalizedEmail, tokenHash, marketingOptIn);
        String link = baseUrl + "/free/download/" + token;
        boolean sent = false;
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(normalizedEmail);
            message.setSubject("Link tải miễn phí - UTECommerce");
            message.setText("Bạn đã yêu cầu tải " + product.get("name") + ".\nLink hết hạn sau 30 phút:\n" + link
                + (marketingOptIn ? "\nBạn đã đồng ý nhận thông tin tiếp thị." : "\nBạn chưa đăng ký nhận tiếp thị."));
            mailSender.send(message);
            sent = true;
        } catch (Exception ignored) {
            sent = false;
        }
        return new ClaimResult(link, sent, String.valueOf(product.get("name")));
    }

    @Transactional
    public byte[] download(String token) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select fc.id as claim_id, fc.product_id, fc.version_id, fc.email, fc.expires_at,
                   p.name, pv.version, pv.storage_key
            from free_claims fc join products p on p.id = fc.product_id
            join product_versions pv on pv.id = fc.version_id
            where fc.token_hash = ? and fc.expires_at > now()
            """, sha256(token));
        if (rows.isEmpty()) throw new IllegalArgumentException("Link tải không hợp lệ hoặc đã hết hạn.");
        Map<String, Object> claim = rows.getFirst();
        try {
            byte[] actualFile = storage.readIfPresent((String) claim.get("storage_key"));
            if (actualFile != null) {
                jdbc.update("update free_claims set downloaded_at = now() where id = ?", claim.get("claim_id"));
                jdbc.update("insert into download_logs(free_claim_id, version_id, result) values (?, ?, 'SUCCESS')",
                    claim.get("claim_id"), claim.get("version_id"));
                return actualFile;
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(buffer, StandardCharsets.UTF_8)) {
                zip.putNextEntry(new ZipEntry("README.txt"));
                String text = "UTECommerce - Free demo package\nProduct: " + claim.get("name")
                    + "\nVersion: " + claim.get("version") + "\nLead email: " + claim.get("email")
                    + "\nThis is a sample file for the course demo.\n";
                zip.write(text.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            jdbc.update("update free_claims set downloaded_at = now() where id = ?", claim.get("claim_id"));
            jdbc.update("""
                insert into download_logs(free_claim_id, version_id, result)
                values (?, ?, 'SUCCESS')
                """, claim.get("claim_id"), claim.get("version_id"));
            return buffer.toByteArray();
        } catch (Exception ex) { throw new IllegalStateException("Không tạo được ZIP miễn phí.", ex); }
    }

    public record ClaimResult(String link, boolean emailSent, String productName) {}

    private String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
}