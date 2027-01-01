package vn.ute.utecommerce.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.TreeMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class VnPayService {
    private final String tmnCode;
    private final String hashSecret;
    private final String payUrl;
    private final String returnUrl;
    private final String mode;

    public VnPayService(@Value("${vnpay.tmn-code:}") String tmnCode,
                        @Value("${vnpay.hash-secret:}") String hashSecret,
                        @Value("${vnpay.pay-url:https://sandbox.vnpayment.vn/paymentv2/vpcpay.html}") String payUrl,
                        @Value("${vnpay.return-url:http://localhost:8080/payment/vnpay-return}") String returnUrl,
                        @Value("${vnpay.mode:sandbox}") String mode) {
        this.tmnCode = tmnCode;
        this.hashSecret = hashSecret;
        this.payUrl = payUrl;
        this.returnUrl = returnUrl;
        this.mode = mode == null ? "sandbox" : mode.trim().toLowerCase();
    }

    public boolean configured() {
        boolean credentials = tmnCode != null && !tmnCode.isBlank() && !tmnCode.startsWith("your_")
            && hashSecret != null && !hashSecret.isBlank() && !hashSecret.startsWith("your_");
        if (!credentials) return false;
        return !productionMode() || (isHttpsPublicUrl(payUrl) && !payUrl.toLowerCase().contains("sandbox")
            && isHttpsPublicUrl(returnUrl));
    }

    public boolean productionMode() { return "production".equals(mode); }

    public String createPaymentUrl(String orderNo, long amountVnd, String clientIp) {
        if (!configured()) throw new IllegalStateException(productionMode()
            ? "VNPay production cần credentials, Payment URL production và Return URL HTTPS công khai trong .env."
            : "Chưa cấu hình VNPay Sandbox trong .env.");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        TreeMap<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        params.put("vnp_Amount", Long.toString(Math.multiplyExact(amountVnd, 100L)));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", orderNo);
        params.put("vnp_OrderInfo", "Thanh toan don hang " + orderNo);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", normalizeIp(clientIp));
        params.put("vnp_CreateDate", now.format(fmt));
        params.put("vnp_ExpireDate", now.plusMinutes(15).format(fmt));
        params.put("vnp_SecureHashType", "HmacSHA512");
        String data = canonical(params, true);
        return payUrl + "?" + data + "&vnp_SecureHash=" + hmacSha512(hashSecret, data);
    }

    private boolean isHttpsPublicUrl(String value) {
        if (value == null || value.isBlank()) return false;
        try {
            java.net.URI uri = java.net.URI.create(value);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && host != null
                && !"localhost".equalsIgnoreCase(host) && !"127.0.0.1".equals(host);
        } catch (IllegalArgumentException ex) { return false; }
    }

    public boolean verify(Map<String, String> incoming) {
        if (!configured()) return false;
        String submitted = incoming.get("vnp_SecureHash");
        if (submitted == null || submitted.isBlank()) return false;
        TreeMap<String, String> params = new TreeMap<>(incoming);
        params.remove("vnp_SecureHash");
        params.remove("vnp_SecureHashType");
        String calculated = hmacSha512(hashSecret, canonical(params, true));
        return MessageDigest.isEqual(calculated.toLowerCase().getBytes(StandardCharsets.US_ASCII),
            submitted.toLowerCase().getBytes(StandardCharsets.US_ASCII));
    }

    public boolean belongsToMerchant(Map<String, String> incoming) {
        return tmnCode != null && tmnCode.equals(incoming.get("vnp_TmnCode"));
    }

    private String canonical(Map<String, String> params, boolean encode) {
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, String> entry : new TreeMap<>(params).entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue().isEmpty()) continue;
            if (!result.isEmpty()) result.append('&');
            result.append(encode(entry.getKey())).append('=').append(encode(entry.getValue()));
        }
        return result.toString();
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("%20", "+");
    }

    private String hmacSha512(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return java.util.HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException("Không tạo được chữ ký VNPay.", ex); }
    }

    private String normalizeIp(String value) {
        if (value == null || value.isBlank()) return "127.0.0.1";
        return value.replace("::1", "127.0.0.1");
    }
}
