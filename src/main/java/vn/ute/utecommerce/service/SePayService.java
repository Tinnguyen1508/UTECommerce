package vn.ute.utecommerce.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SePayService {
    private final String bankCode;
    private final String bankBin;
    private final String bankAccount;
    private final String accountHolder;
    private final String webhookApiKey;

    public SePayService(@Value("${sepay.bank-code:}") String bankCode,
                        @Value("${sepay.bank-bin:}") String bankBin,
                        @Value("${sepay.bank-account:}") String bankAccount,
                        @Value("${sepay.account-holder:}") String accountHolder,
                        @Value("${sepay.webhook-api-key:}") String webhookApiKey) {
        this.bankCode = value(bankCode);
        this.bankBin = resolveBankBin(value(bankBin), this.bankCode);
        this.bankAccount = value(bankAccount);
        this.accountHolder = value(accountHolder);
        this.webhookApiKey = value(webhookApiKey);
    }

    public boolean configured() {
        return !bankCode.isBlank() && bankBin.matches("\\d{6}") && !bankAccount.isBlank() && !accountHolder.isBlank()
            && webhookApiKey.length() >= 32;
    }

    public String bankCode() { return bankCode; }
    public String bankAccount() { return bankAccount; }
    public String accountHolder() { return accountHolder; }

    public String qrDataUri(long amountVnd, String paymentCode) {
        if (!configured() || amountVnd <= 0) throw new IllegalStateException("Thiếu thông tin SePay/VietQR trong .env.");
        String bankAccountInfo = tlv("00", bankBin) + tlv("01", bankAccount) + tlv("02", "QRIBFTTA");
        String merchantInfo = tlv("00", "A000000727") + tlv("01", bankAccountInfo);
        String additionalData = tlv("08", paymentCode);
        String payload = tlv("00", "01") + tlv("01", "12") + tlv("38", merchantInfo)
            + tlv("53", "704") + tlv("54", Long.toString(amountVnd)) + tlv("58", "VN")
            + tlv("62", additionalData) + "6304";
        payload += String.format("%04X", crc16(payload));
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.ERROR_CORRECTION, com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 2);
            BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 360, 360, hints);
            StringBuilder svg = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
                .append(matrix.getWidth()).append(' ').append(matrix.getHeight()).append("\"><rect width=\"100%\" height=\"100%\" fill=\"white\"/><path fill=\"#0f172a\" d=\"");
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    if (matrix.get(x, y)) svg.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
                }
            }
            svg.append("\"/></svg>");
            return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg.toString().getBytes(StandardCharsets.UTF_8));
        } catch (WriterException ex) {
            throw new IllegalStateException("Không tạo được mã VietQR cho đơn hàng.", ex);
        }
    }

    public boolean isForMerchant(Map<String, Object> payload) {
        Object receivedAccount = payload.get("accountNumber");
        return receivedAccount != null && bankAccount.equals(receivedAccount.toString().trim());
    }

    public boolean validAuthorization(String authorization) {
        if (!configured() || authorization == null || !authorization.startsWith("Apikey ")) return false;
        byte[] expected = webhookApiKey.getBytes(StandardCharsets.UTF_8);
        byte[] submitted = authorization.substring("Apikey ".length()).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, submitted);
    }

    public boolean isIncoming(Map<String, Object> payload) {
        return "in".equalsIgnoreCase(String.valueOf(payload.get("transferType")));
    }

    public Long transactionId(Map<String, Object> payload) {
        Object value = payload.get("id");
        if (value instanceof Number number) return number.longValue();
        try { return Long.parseLong(String.valueOf(value)); }
        catch (Exception ex) { return null; }
    }

    public Long transferAmount(Map<String, Object> payload) {
        Object value = payload.get("transferAmount");
        if (value instanceof Number number) return number.longValue();
        try { return Long.parseLong(String.valueOf(value)); }
        catch (Exception ex) { return null; }
    }

    public String paymentCode(Map<String, Object> payload) {
        Object value = payload.get("code");
        return value == null ? "" : value.toString().trim().toUpperCase();
    }

    private String value(String value) { return value == null ? "" : value.trim(); }

    private String tlv(String id, String value) {
        if (value.length() > 99) throw new IllegalArgumentException("Thông tin QR vượt độ dài cho phép.");
        return id + String.format("%02d", value.length()) + value;
    }

    private int crc16(String value) {
        int crc = 0xFFFF;
        for (byte input : value.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (input & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) & 0xFFFF : (crc << 1) & 0xFFFF;
        }
        return crc;
    }

    private String resolveBankBin(String configuredBin, String code) {
        if (configuredBin.matches("\\d{6}")) return configuredBin;
        if (code.matches("\\d{6}")) return code;
        return switch (code.toUpperCase()) {
            case "VCB", "VIETCOMBANK" -> "970436";
            case "BIDV" -> "970418";
            case "CTG", "VIETINBANK" -> "970415";
            case "TCB", "TECHCOMBANK" -> "970407";
            case "MBB", "MB", "MBBANK" -> "970422";
            case "ACB" -> "970416";
            case "VPB", "VPBANK" -> "970432";
            case "TPB", "TPBANK" -> "970423";
            case "STB", "SACOMBANK" -> "970403";
            case "HDB", "HDBANK" -> "970437";
            case "VIB" -> "970441";
            case "SHB" -> "970443";
            case "OCB" -> "970448";
            case "MSB" -> "970426";
            case "LPB", "LPBANK" -> "970449";
            default -> "";
        };
    }
}
