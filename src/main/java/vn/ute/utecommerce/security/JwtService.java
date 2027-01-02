package vn.ute.utecommerce.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Stateless HS256 JWT service (RFC 7519) backed by JDK standard HMAC-SHA256.
 * Works alongside existing Thymeleaf session authentication without replacing it.
 */
@Service
public class JwtService {
    private static final String HEADER_B64 = Base64.getUrlEncoder().withoutPadding()
        .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private final byte[] signingKey;
    private final long expirationSeconds;
    private final ObjectMapper objectMapper;

    public JwtService(@Value("${JWT_SECRET:}") String configuredSecret,
                      @Value("${JWT_EXPIRATION_MINUTES:60}") long expirationMinutes,
                      ObjectMapper objectMapper) {
        this.signingKey = deriveKey(configuredSecret);
        this.expirationSeconds = Math.max(5, Math.min(expirationMinutes, 1440)) * 60L;
        this.objectMapper = objectMapper;
    }

    public long expirationSeconds() {
        return expirationSeconds;
    }

    public String generateToken(String subject, Collection<? extends GrantedAuthority> authorities) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", subject);
        claims.put("roles", authorities.stream().map(GrantedAuthority::getAuthority).toList());
        claims.put("iat", now);
        claims.put("exp", now + expirationSeconds);
        try {
            String payloadJson = objectMapper.writeValueAsString(claims);
            String payloadB64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
            String signingInput = HEADER_B64 + "." + payloadB64;
            String signatureB64 = sign(signingInput);
            return signingInput + "." + signatureB64;
        } catch (Exception ex) {
            throw new IllegalStateException("Không tạo được JWT.", ex);
        }
    }

    public Optional<JwtPrincipal> parseAndValidate(String token) {
        if (token == null || token.isBlank() || token.length() > 4096) return Optional.empty();
        String[] parts = token.split("\\.");
        if (parts.length != 3) return Optional.empty();
        try {
            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSig = Base64.getUrlDecoder().decode(sign(signingInput));
            byte[] actualSig = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) return Optional.empty();

            byte[] headerBytes = Base64.getUrlDecoder().decode(parts[0]);
            Map<String, Object> header = objectMapper.readValue(headerBytes, new TypeReference<>() {});
            if (!"HS256".equals(header.get("alg"))) return Optional.empty();

            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
            Object subObj = claims.get("sub");
            Object expObj = claims.get("exp");
            if (!(subObj instanceof String sub) || sub.isBlank() || !(expObj instanceof Number expNum)) {
                return Optional.empty();
            }
            if (Instant.now().getEpochSecond() >= expNum.longValue()) return Optional.empty();

            List<String> roles = claims.get("roles") instanceof List<?> raw
                ? raw.stream().map(String::valueOf).toList()
                : List.of();
            return Optional.of(new JwtPrincipal(sub, roles, expNum.longValue()));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String sign(String signingInput) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
        byte[] raw = mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    private byte[] deriveKey(String configuredSecret) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            if (configuredSecret != null && !configuredSecret.isBlank()) {
                return sha256.digest(configuredSecret.trim().getBytes(StandardCharsets.UTF_8));
            }
            byte[] fallback = new byte[32];
            new SecureRandom().nextBytes(fallback);
            return fallback;
        } catch (Exception ex) {
            throw new IllegalStateException("Không khởi tạo được khóa ký JWT.", ex);
        }
    }

    public record JwtPrincipal(String subject, List<String> roles, long expiresAtEpochSeconds) {}
}
