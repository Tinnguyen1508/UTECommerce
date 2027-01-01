package vn.ute.utecommerce.controller.api;

import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import vn.ute.utecommerce.service.CommerceService;
import vn.ute.utecommerce.service.VnPayService;
import vn.ute.utecommerce.service.SecurityAuditService;

@RestController
@RequestMapping("/api/payment")
public class VnPayIpnController {
    private final VnPayService vnPay;
    private final CommerceService commerce;
    private final SecurityAuditService audit;

    public VnPayIpnController(VnPayService vnPay, CommerceService commerce, SecurityAuditService audit) {
        this.vnPay = vnPay;
        this.commerce = commerce;
        this.audit = audit;
    }

    @RequestMapping(value = "/vnpay-ipn", method = {RequestMethod.GET, RequestMethod.POST})
    public Map<String, String> ipn(HttpServletRequest request) {
        Map<String, String> params = new HashMap<>();
        request.getParameterMap().forEach((key, values) -> {
            if (values != null && values.length > 0) params.put(key, values[0]);
        });
        if (!vnPay.verify(params) || !vnPay.belongsToMerchant(params)) {
            audit.record(null, "IPN", "INVALID", "PAYMENT", params.get("vnp_TxnRef"), "signature_or_merchant");
            return response("97", "Invalid signature");
        }
        String orderNo = params.get("vnp_TxnRef");
        if (orderNo == null || orderNo.isBlank()) return response("01", "Order not found");
        long amount;
        try { amount = Long.parseLong(params.get("vnp_Amount")); }
        catch (Exception ex) {
            audit.record(null, "IPN", "INVALID", "PAYMENT", orderNo, "invalid_amount");
            return response("04", "Invalid amount");
        }
        boolean success = "00".equals(params.get("vnp_ResponseCode"))
            && "00".equals(params.get("vnp_TransactionStatus"));
        String result = commerce.processVnpayResult(orderNo, params.get("vnp_TransactionNo"), amount, success);
        return switch (result) {
            case "SUCCESS" -> response("00", "Confirm Success");
            case "ALREADY_PAID" -> response("02", "Order already confirmed");
            case "INVALID_AMOUNT" -> response("04", "Invalid amount");
            case "ORDER_NOT_FOUND" -> response("01", "Order not found");
            case "FAILED" -> response("00", "Confirm Success");
            default -> response("99", "Unknown error");
        };
    }

    private Map<String, String> response(String code, String message) {
        return Map.of("RspCode", code, "Message", message);
    }
}
