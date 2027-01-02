package vn.ute.utecommerce.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class LicenseCryptoService {
    private final String privateKeyValue;
    private final String publicKeyValue;
    private final String encryptionKeyValue;
    private final Path storage;
    private byte[] encryptionKey;
    private PrivateKey privateKey;
    private PublicKey publicKey;
    private String keyId;

    public LicenseCryptoService(
            @Value("${LICENSE_PRIVATE_KEY_BASE64:}") String privateKeyValue,
            @Value("${LICENSE_PUBLIC_KEY_BASE64:}") String publicKeyValue,
            @Value("${LICENSE_ENCRYPTION_KEY_BASE64:}") String encryptionKeyValue,
            @Value("${PRIVATE_STORAGE_DIR:D:/utecommerce_private_files}") String storagePath) {
        this.privateKeyValue = privateKeyValue;
        this.publicKeyValue = publicKeyValue;
        this.encryptionKeyValue = encryptionKeyValue;
        this.storage = Path.of(storagePath);
        initialize();
    }

    private void initialize() {
        try {
            if (configured(privateKeyValue) && configured(publicKeyValue)) {
                KeyFactory factory = KeyFactory.getInstance("Ed25519");
                privateKey = factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(privateKeyValue)));
                publicKey = factory.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyValue)));
            } else {
                Files.createDirectories(storage);
                Path privateFile = storage.resolve("license-ed25519-private.pk8");
                Path publicFile = storage.resolve("license-ed25519-public.x509");
                KeyFactory factory = KeyFactory.getInstance("Ed25519");
                if (Files.exists(privateFile) && Files.exists(publicFile)) {
                    privateKey = factory.generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(privateFile)));
                    publicKey = factory.generatePublic(new X509EncodedKeySpec(Files.readAllBytes(publicFile)));
                } else {
                    KeyPairGenerator generator = KeyPairGenerator.getInstance("Ed25519");
                    KeyPair pair = generator.generateKeyPair();
                    privateKey = pair.getPrivate();
                    publicKey = pair.getPublic();
                    Files.write(privateFile, privateKey.getEncoded());
                    Files.write(publicFile, publicKey.getEncoded());
                }
            }
            encryptionKey = loadEncryptionKey();
            keyId = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(publicKey.getEncoded())).substring(0, 16);
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể khởi tạo cặp khóa Ed25519. Kiểm tra LICENSE_* hoặc PRIVATE_STORAGE_DIR.", ex);
        }
    }

    private boolean configured(String value) {
        return value != null && !value.isBlank() && !value.startsWith("your_");
    }

    public String sign(String payload) {
        try {
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(privateKey);
            signer.update(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signer.sign());
        } catch (Exception ex) { throw new IllegalStateException("Không ký được license.", ex); }
    }

    public boolean verify(String payload, String signature) {
        try {
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(publicKey);
            verifier.update(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(signature));
        } catch (Exception ex) { return false; }
    }

    public boolean verifyLicenseKey(String licenseKey, String keyHash, String payload, String signature, String storedKeyId) {
        if (licenseKey == null || keyHash == null || !constantTimeEquals(hash(licenseKey.trim()), keyHash)) return false;
        return verifyStoredLicense(keyHash, payload, signature, storedKeyId)
            && (payload.startsWith("UTECommerce-License\n") || payload.equals(licenseKey.trim()));
    }

    public boolean verifyStoredLicense(String keyHash, String payload, String signature, String storedKeyId) {
        if (keyHash == null || payload == null || signature == null || storedKeyId == null) return false;
        if (!verify(payload, signature)) return false;
        if (!payload.startsWith("UTECommerce-License\n")) return constantTimeEquals(hash(payload), keyHash);
        return payload.contains("\nkey_hash=" + keyHash + "\n")
            && payload.endsWith("\nkey_id=" + storedKeyId);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException("Không băm được license.", ex); }
    }

    private boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(left.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
            right.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    public String keyId() { return keyId; }
    public String publicKeyBase64() { return Base64.getEncoder().encodeToString(publicKey.getEncoded()); }

    public String encryptLicenseKey(String licenseKey) {
        try {
            byte[] nonce = new byte[12];
            new SecureRandom().nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"), new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(licenseKey.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] packed = new byte[nonce.length + encrypted.length];
            System.arraycopy(nonce, 0, packed, 0, nonce.length);
            System.arraycopy(encrypted, 0, packed, nonce.length, encrypted.length);
            return Base64.getEncoder().encodeToString(packed);
        } catch (Exception ex) { throw new IllegalStateException("Không mã hóa được license.", ex); }
    }

    public String decryptLicenseKey(String ciphertext) {
        try {
            byte[] packed = Base64.getDecoder().decode(ciphertext);
            if (packed.length < 29) throw new IllegalArgumentException("Ciphertext license không hợp lệ.");
            byte[] nonce = java.util.Arrays.copyOfRange(packed, 0, 12);
            byte[] encrypted = java.util.Arrays.copyOfRange(packed, 12, packed.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"), new GCMParameterSpec(128, nonce));
            return new String(cipher.doFinal(encrypted), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ex) { throw new IllegalStateException("Không giải mã được license đã lưu.", ex); }
    }

    public String signedPayload(String keyHash, long orderItemId, long productId, String orderNo, String issuedAt) {
        return String.join("\n", "UTECommerce-License", "version=1", "key_hash=" + keyHash,
            "order_item_id=" + orderItemId, "product_id=" + productId, "order_no=" + orderNo,
            "issued_at=" + issuedAt, "key_id=" + keyId);
    }

    private byte[] loadEncryptionKey() throws Exception {
        if (configured(encryptionKeyValue)) {
            byte[] configuredKey = Base64.getDecoder().decode(encryptionKeyValue);
            if (configuredKey.length != 32) throw new IllegalArgumentException("LICENSE_ENCRYPTION_KEY_BASE64 phải giải mã thành đúng 32 byte.");
            return configuredKey;
        }
        Files.createDirectories(storage);
        Path keyFile = storage.resolve("license-aes-256.key");
        if (Files.exists(keyFile)) {
            byte[] saved = Files.readAllBytes(keyFile);
            if (saved.length != 32) throw new IllegalStateException("File khóa mã hóa license không hợp lệ.");
            return saved;
        }
        byte[] generated = new byte[32];
        new SecureRandom().nextBytes(generated);
        try {
            Files.write(keyFile, generated, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return generated;
        } catch (java.nio.file.FileAlreadyExistsException race) {
            byte[] saved = Files.readAllBytes(keyFile);
            if (saved.length != 32) throw new IllegalStateException("File khóa mã hóa license không hợp lệ.");
            return saved;
        }
    }
}
