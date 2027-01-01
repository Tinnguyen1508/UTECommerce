package vn.ute.utecommerce.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class VietQrDirectory {
    public record Bank(String bin, String code, String shortName, String name, String logo) {}
    record Directory(String code, List<Bank> data) {}
    record Token(String access_token) {}
    record Beneficiary(String accountName) {}
    record Result(String code, Beneficiary data, Boolean isSample) {}

    private final RestClient http;
    private final String appId;
    private final String appSecret;
    private List<Bank> banks = List.of();
    private Instant refreshBanks = Instant.MIN, refreshToken = Instant.MIN;
    private String token;

    public VietQrDirectory(@Value("${CASSO_APP_ID:}") String appId,
                           @Value("${CASSO_APP_SECRET:}") String appSecret) {
        this.appId = appId;
        this.appSecret = appSecret;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4000);
        factory.setReadTimeout(6000);
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public synchronized List<Bank> banks() {
        if (Instant.now().isAfter(refreshBanks)) {
            try {
                Directory result = http.get().uri("https://api.vietqr.io/v2/banks").retrieve().body(Directory.class);
                if (result == null || !"00".equals(result.code()) || result.data() == null || result.data().isEmpty())
                    throw new IllegalStateException();
                banks = List.copyOf(result.data());
                refreshBanks = Instant.now().plusSeconds(86400);
            } catch (RuntimeException ex) {
                if (banks.isEmpty()) throw new IllegalStateException("Chưa tải được danh sách ngân hàng.");
                refreshBanks = Instant.now().plusSeconds(60);
            }
        }
        return banks;
    }

    private synchronized String accessToken() {
        if (Instant.now().isAfter(refreshToken)) {
            Token result = http.post().uri("https://openapi.casso.vn/oauth/token")
                .body(Map.of("app_id", appId, "app_secret", appSecret)).retrieve().body(Token.class);
            if (result == null || result.access_token() == null) throw new IllegalStateException();
            token = result.access_token();
            refreshToken = Instant.now().plusSeconds(600);
        }
        return token;
    }

    public String holder(String bin, String account) {
        if (!account.matches("[0-9]{6,19}")) throw new IllegalArgumentException("Số tài khoản cần từ 6 đến 19 chữ số.");
        if (appId.isBlank() || appSecret.isBlank() || appId.startsWith("trial-app_3c1e7aa6dabfbc3b9e51517e"))
            throw new IllegalStateException("Chưa cấu hình tra cứu tài khoản thật. Vui lòng liên hệ quản trị viên.");
        Result result;
        try {
            result = http.post().uri("https://openapi.casso.vn/paykit/v1/lookup")
                .headers(h -> h.setBearerAuth(accessToken()))
                .body(Map.of("bin", Integer.parseInt(bin), "accountNumber", account)).retrieve().body(Result.class);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Dịch vụ tra cứu chưa khả dụng. Hãy thử lại.");
        }
        if (result != null && Boolean.TRUE.equals(result.isSample()))
            throw new IllegalStateException("Dịch vụ chỉ trả dữ liệu mẫu. Chưa thể xác minh người nhận.");
        if (result == null || !"00".equals(result.code()) || result.data() == null ||
            result.data().accountName() == null || result.data().accountName().isBlank())
            throw new IllegalArgumentException("Chưa xác minh được người nhận. Kiểm tra ngân hàng và số tài khoản.");
        return result.data().accountName().trim();
    }
}
