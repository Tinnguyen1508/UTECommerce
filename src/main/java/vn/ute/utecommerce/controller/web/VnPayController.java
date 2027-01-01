package vn.ute.utecommerce.controller.web;

import java.util.HashMap;
import java.util.Map;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.CommerceService;
import vn.ute.utecommerce.service.VnPayService;

@Controller
public class VnPayController {
    private final VnPayService vnPay;
    private final CommerceService commerce;

    public VnPayController(VnPayService vnPay, CommerceService commerce) {
        this.vnPay = vnPay;
        this.commerce = commerce;
    }

    @PostMapping("/checkout/vnpay")
    public String checkout(Authentication auth,
                           @CookieValue(name = "ute-affiliate-ref", required = false) String affiliateCode,
                           @CookieValue(name = "ute-session-id", required = false) String sessionId,
                           @RequestParam(name = "productIds", required = false) List<Long> productIds,
                           HttpServletRequest request, RedirectAttributes flash) {
        if (productIds == null || productIds.isEmpty()) {
            flash.addFlashAttribute("error", "Hãy chọn ít nhất một sản phẩm để thanh toán.");
            return "redirect:/cart";
        }
        if (!vnPay.configured()) {
            flash.addFlashAttribute("error", "VNPay chưa được cấu hình đầy đủ; hãy kiểm tra thông tin merchant trong .env.");
            return "redirect:/cart";
        }
        try {
            String orderNo = commerce.checkout(auth.getName(), affiliateCode, sessionId, "VNPAY", productIds);
            long amount = ((Number) commerce.orderForUser(auth.getName(), orderNo).get("total_vnd")).longValue();
            return "redirect:" + vnPay.createPaymentUrl(orderNo, amount, request.getRemoteAddr());
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/cart";
        }
    }

    @GetMapping("/payment/vnpay-return")
    public String returnFromVnpay(Authentication auth, HttpServletRequest request, Model model) {
        Map<String, String> params = params(request);
        String orderNo = params.get("vnp_TxnRef");
        boolean valid = vnPay.verify(params) && vnPay.belongsToMerchant(params);
        String result = "INVALID_SIGNATURE";
        if (valid && orderNo != null) {
            boolean success = "00".equals(params.get("vnp_ResponseCode"))
                && "00".equals(params.get("vnp_TransactionStatus"));
            result = success ? "PENDING_IPN" : "FAILED";
            if (success && auth != null && auth.isAuthenticated()
                && !"anonymousUser".equals(auth.getName())
                && commerce.isPaidForUser(auth.getName(), orderNo)) result = "SUCCESS";
        }
        model.addAttribute("orderNo", orderNo);
        model.addAttribute("result", result);
        model.addAttribute("paid", "SUCCESS".equals(result) || "ALREADY_PAID".equals(result));
        return "payment-result";
    }

    private Map<String, String> params(HttpServletRequest request) {
        Map<String, String> result = new HashMap<>();
        request.getParameterMap().forEach((key, values) -> {
            if (values != null && values.length > 0) result.put(key, values[0]);
        });
        return result;
    }

}
