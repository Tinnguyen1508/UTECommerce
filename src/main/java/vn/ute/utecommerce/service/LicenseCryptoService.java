package vn.ute.utecommerce.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class LicenseCryptoService {
    private final String privateKeyValue;
    private final String publicKeyValue;
    private final Path storage;
    private PrivateKey privateKey;
    private PublicKey publicKey;
    private String keyId;

    public LicenseCryptoService(
            @Value("${LICENSE_PRIVATE_KEY_BASE64:}") String privateKeyValue,
            @Value("${LICENSE_PUBLIC_KEY_BASE64:}") String publicKeyValue,
            @Value("${PRIVATE_STORAGE_DIR:D:/utecommerce_private_files}") String storagePath) {
        this.privateKeyValue = privateKeyValue;
        this.publicKeyValue = publicKeyValue;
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

    public String keyId() { return keyId; }
    public String publicKeyBase64() { return Base64.getEncoder().encodeToString(publicKey.getEncoded()); }
}