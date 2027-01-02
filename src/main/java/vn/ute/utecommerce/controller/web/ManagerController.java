package vn.ute.utecommerce.controller.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.ManagerService;

@Controller
@RequestMapping("/manager")
public class ManagerController {
    private final ManagerService manager;

    public ManagerController(ManagerService manager) { this.manager = manager; }

    @GetMapping
    public String console(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("users", manager.users(q));
        model.addAttribute("products", manager.products(q));
        model.addAttribute("categories", manager.categories());
        model.addAttribute("fulfillments", manager.fulfillmentQueue());
        model.addAttribute("shippers", manager.shippers());
        model.addAttribute("commission", manager.commissionPolicy());
        model.addAttribute("promotions", manager.promotions());
        model.addAttribute("promotionProducts", manager.promotionProducts());
        model.addAttribute("q", q == null ? "" : q);
        return "manager-console";
    }

    @PostMapping("/categories")
    public String saveCategory(@RequestParam(required = false) Long id, @RequestParam String name,
                               @RequestParam String slug, RedirectAttributes flash) {
        try {
            manager.saveCategory(id, name, slug);
            flash.addFlashAttribute("success", "Đã lưu danh mục.");
        } catch (IllegalArgumentException | java.time.DateTimeException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/manager";
    }

    @PostMapping("/categories/{id}/active")
    public String categoryActive(@PathVariable long id, @RequestParam boolean active, RedirectAttributes flash) {
        try {
            manager.setCategoryActive(id, active);
            flash.addFlashAttribute("success", active ? "Đã bật danh mục." : "Đã ẩn danh mục.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/manager";
    }

    @PostMapping("/users/{id}/status")
    public String userStatus(@PathVariable long id, @RequestParam boolean locked,
                             Authentication auth, RedirectAttributes flash) {
        try {
            manager.setAccountLocked(id, locked, auth.getName());
            flash.addFlashAttribute("success", "Đã cập nhật trạng thái tài khoản.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/manager";
    }

    @PostMapping("/products/{id}/archive")
    public String archiveProduct(@PathVariable long id, Authentication auth, RedirectAttributes flash) {
        try {
            manager.removeProduct(id, auth.getName());
            flash.addFlashAttribute("success", "Đã gỡ sản phẩm khỏi sàn.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/manager";
    }

    @PostMapping("/commission")
    public String commission(@RequestParam int authorPercent, @RequestParam int affiliatePercent,
                             Authentication auth, RedirectAttributes flash) {
        try {
            manager.changeCommission(authorPercent, affiliatePercent, auth.getName());
            flash.addFlashAttribute("success", "Đã cập nhật tỷ lệ chia doanh thu cho các đơn thanh toán mới.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/manager";
    }

    @PostMapping("/promotions")
    public String createPromotion(@RequestParam long productId, @RequestParam String name,
                                  @RequestParam int discountPercent, @RequestParam String startsAt,
                                  @RequestParam String endsAt, Authentication auth, RedirectAttributes flash) {
        try {
            java.time.ZoneId zone = java.time.ZoneId.systemDefault();
            manager.createPromotion(productId, name, discountPercent,
                java.time.LocalDateTime.parse(startsAt).atZone(zone).toOffsetDateTime(),
                java.time.LocalDateTime.parse(endsAt).atZone(zone).toOffsetDateTime(), auth.getName());
            flash.addFlashAttribute("success", "Đã tạo chương trình giảm giá cho sản phẩm.");
        } catch (IllegalArgumentException | java.time.DateTimeException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/manager";
    }

    @PostMapping("/promotions/{id}/deactivate")
    public String deactivatePromotion(@PathVariable long id, RedirectAttributes flash) {
        try {
            manager.deactivatePromotion(id);
            flash.addFlashAttribute("success", "Đã kết thúc chương trình khuyến mãi.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/manager";
    }

    @PostMapping("/fulfillments/{orderId}/assign")
    public String assignDigitalOrder(@PathVariable long orderId, @RequestParam long shipperId,
                                     Authentication auth, RedirectAttributes flash) {
        try {
            manager.assignDigitalOrder(orderId, shipperId, auth.getName());
            flash.addFlashAttribute("success", "Đã giao nhiệm vụ xử lý license và file tải cho Shipper.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/manager";
    }
}
