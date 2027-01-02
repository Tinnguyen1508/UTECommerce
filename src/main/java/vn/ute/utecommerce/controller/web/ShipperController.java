package vn.ute.utecommerce.controller.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.DigitalFulfillmentService;

@Controller
public class ShipperController {
    private final DigitalFulfillmentService fulfillment;

    public ShipperController(DigitalFulfillmentService fulfillment) { this.fulfillment = fulfillment; }

    @GetMapping("/shipper/orders")
    public String orders(Authentication auth, Model model) {
        model.addAttribute("orders", fulfillment.forShipper(auth.getName()));
        return "shipper-orders";
    }

    @PostMapping("/shipper/orders/{orderId}/complete")
    public String complete(@PathVariable long orderId, Authentication auth, RedirectAttributes flash) {
        try {
            fulfillment.complete(orderId, auth.getName());
            flash.addFlashAttribute("success", "Đã xác nhận license và file tải của đơn này đã sẵn sàng.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/shipper/orders";
    }
}
