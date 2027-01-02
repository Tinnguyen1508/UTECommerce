package vn.ute.utecommerce.controller.web;

import java.util.Map;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.ute.utecommerce.service.CommerceService;
import vn.ute.utecommerce.service.SePayService;

@Controller
public class SePayCheckoutController {
    private final CommerceService commerce;
    private final SePayService sePay;

    public SePayCheckoutController(CommerceService commerce, SePayService sePay) {
        this.commerce = commerce;
        this.sePay = sePay;
    }

    @PostMapping("/checkout/sepay")
    public String checkout(Authentication auth,
                           @CookieValue(name = "ute-affiliate-ref", required = false) String affiliateCode,
                           @CookieValue(name = "ute-session-id", required = false) String sessionId,
                           @RequestParam(name = "productIds", required = false) List<Long> productIds,
                           RedirectAttributes flash) {
        if (productIds == null || productIds.isEmpty()) {
            flash.addFlashAttribute("error", "Hãy chọn ít nhất một sản phẩm để thanh toán.");
            return "redirect:/cart";
        }
        if (!sePay.configured()) {
            flash.addFlashAttribute("error", "SePay chưa được cấu hình. Hãy thêm ngân hàng nhận tiền và Webhook API Key trong .env.");
            return "redirect:/cart";
        }
        try {
            String orderNo = commerce.checkout(auth.getName(), affiliateCode, sessionId, "SEPAY", productIds);
            return "redirect:/checkout/review/" + orderNo;
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/cart";
        }
    }

    @PostMapping("/checkout/buy-now/{productId}")
    public String buyNow(@PathVariable long productId, Authentication auth,
                         @CookieValue(name = "ute-affiliate-ref", required = false) String affiliateCode,
                         @CookieValue(name = "ute-session-id", required = false) String sessionId,
                         RedirectAttributes flash) {
        if (!sePay.configured()) {
            flash.addFlashAttribute("error", "SePay chưa được cấu hình để mua ngay.");
            return "redirect:/cart";
        }
        try {
            String orderNo = commerce.checkoutProduct(auth.getName(), affiliateCode, sessionId, "SEPAY", productId);
            return "redirect:/checkout/review/" + orderNo;
        } catch (RuntimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/explore";
        }
    }

    @GetMapping("/checkout/review/{orderNo}")
    public String review(@PathVariable String orderNo, Authentication auth, Model model) {
        Map<String, Object> order = commerce.orderForUser(auth.getName(), orderNo);
        if (!"SEPAY".equals(order.get("provider"))) return "redirect:/orders/" + orderNo;
        model.addAttribute("order", order);
        model.addAttribute("items", commerce.orderItemsForUser(auth.getName(), orderNo));
        return "checkout-review";
    }

    @PostMapping("/checkout/review/{orderNo}/pay")
    public String payReviewedOrder(@PathVariable String orderNo, Authentication auth,
                                   RedirectAttributes flash) {
        Map<String, Object> order = commerce.orderForUser(auth.getName(), orderNo);
        if (!"SEPAY".equals(order.get("provider"))) return "redirect:/orders/" + orderNo;
        if (!"PENDING".equals(order.get("status")) || !commerce.startSePayPaymentWindow(auth.getName(), orderNo)) {
            flash.addFlashAttribute("error", "Đơn hàng đã hết hạn hoặc không còn chờ thanh toán.");
            return "redirect:/checkout/review/" + orderNo;
        }
        return "redirect:/payment/sepay/" + orderNo;
    }

    @GetMapping("/payment/sepay/{orderNo}")
    public String payment(@PathVariable String orderNo, Authentication auth, Model model) {
        Map<String, Object> order = commerce.orderForUser(auth.getName(), orderNo);
        if (!"SEPAY".equals(order.get("provider"))) return "redirect:/orders/" + orderNo;
        if ("PENDING".equals(order.get("status")) && order.get("expires_at_ms") == null) {
            return "redirect:/checkout/review/" + orderNo;
        }
        model.addAttribute("order", order);
        model.addAttribute("bankCode", sePay.bankCode());
        model.addAttribute("bankAccount", sePay.bankAccount());
        model.addAttribute("accountHolder", sePay.accountHolder());
        model.addAttribute("paymentCode", order.get("txn_ref"));
        if ("PENDING".equals(order.get("status"))) {
            model.addAttribute("qrDataUri", sePay.qrDataUri(((Number) order.get("total_vnd")).longValue(), String.valueOf(order.get("txn_ref"))));
        }
        return "sepay-payment";
    }
}
