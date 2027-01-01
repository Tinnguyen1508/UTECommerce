package vn.ute.utecommerce.controller.api;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import vn.ute.utecommerce.service.CommerceService;
import vn.ute.utecommerce.service.SePayService;

@RestController
public class SePayWebhookController {
    private final SePayService sePay;
    private final CommerceService commerce;

    public SePayWebhookController(SePayService sePay, CommerceService commerce) {
        this.sePay = sePay;
        this.commerce = commerce;
    }

    @PostMapping("/api/payment/sepay-webhook")
    public ResponseEntity<Map<String, Object>> webhook(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody Map<String, Object> payload) {
        if (!sePay.validAuthorization(authorization)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false, "message", "Invalid API key"));
        }
        Long transactionId = sePay.transactionId(payload);
        Long amount = sePay.transferAmount(payload);
        String code = sePay.paymentCode(payload);
        if (transactionId == null || transactionId <= 0 || amount == null || amount <= 0 || code.isBlank()
            || !sePay.isIncoming(payload) || !sePay.isForMerchant(payload)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid incoming payment"));
        }
        String result = commerce.processSePayResult(code, transactionId.toString(), amount);
        if ("ORDER_NOT_FOUND".equals(result) || "INVALID_AMOUNT".equals(result)) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("success", false, "message", result));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "message", result));
    }
}
