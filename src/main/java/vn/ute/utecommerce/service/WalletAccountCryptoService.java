package vn.ute.utecommerce.service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class WalletAccountCryptoService {
    private final String encodedKey;
    private final SecureRandom random = new SecureRandom();

    public WalletAccountCryptoService(@Value("${wallet.encryption-key-base64:}") String encodedKey) {
        this.encodedKey = encodedKey == null ? "" : encodedKey.trim();
    }

    public String encrypt(String value) {
        byte[] key = key();
        byte[] iv = new byte[12];
        random.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] packed = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, packed, 0, iv.length);
            System.arraycopy(encrypted, 0, packed, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(packed);
        } catch (Exception ex) {
            throw new IllegalStateException("Không mã hóa được thông tin tài khoản ngân hàng.", ex);
        } finally { Arrays.fill(key, (byte) 0); }
    }

    public String decrypt(String encoded) {
        byte[] key = key();
        try {
            byte[] packed = Base64.getDecoder().decode(encoded);
            byte[] iv = Arrays.copyOfRange(packed, 0, 12);
            byte[] encrypted = Arrays.copyOfRange(packed, 12, packed.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Không giải mã được thông tin tài khoản ngân hàng; hãy kiểm tra WALLET_ENCRYPTION_KEY_BASE64.", ex);
        } finally { Arrays.fill(key, (byte) 0); }
    }

    private byte[] key() {
        try {
            byte[] key = Base64.getDecoder().decode(encodedKey);
            if (key.length != 32) throw new IllegalArgumentException();
            return key;
        } catch (Exception ex) {
            throw new IllegalStateException("Cần đặt WALLET_ENCRYPTION_KEY_BASE64 là khóa ngẫu nhiên Base64 32 byte trong .env trước khi tạo lệnh rút.");
        }
    }
}
