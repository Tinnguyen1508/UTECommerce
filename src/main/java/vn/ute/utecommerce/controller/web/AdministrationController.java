package vn.ute.utecommerce.controller.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.AdministrationService;

@Controller
public class AdministrationController {
    private final AdministrationService administration;
    private final vn.ute.utecommerce.service.RecentlyViewedService recentlyViewed;

    public AdministrationController(AdministrationService administration,
                                    vn.ute.utecommerce.service.RecentlyViewedService recentlyViewed) {
        this.administration = administration;
        this.recentlyViewed = recentlyViewed;
    }

    @GetMapping("/account/recently-viewed")
    public String recentlyViewed(Authentication auth, Model model) {
        model.addAttribute("products", recentlyViewed.list(auth.getName()));
        return "recently-viewed";
    }

    @GetMapping("/account/profile")
    public String profile(Authentication auth, Model model) {
        model.addAttribute("profile", administration.profile(auth.getName()));
        return "profile";
    }

    @PostMapping("/account/profile")
    public String updateProfile(Authentication auth, @RequestParam String fullName,
                                @RequestParam(required = false) String phone,
                                @RequestParam String locale, RedirectAttributes flash) {
        try {
            administration.updateProfile(auth.getName(), fullName, phone, locale);
            flash.addFlashAttribute("success", "Đã cập nhật hồ sơ.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/account/profile";
    }

    @GetMapping("/admin/categories")
    public String categories(Model model) {
        model.addAttribute("categories", administration.categories());
        return "admin-categories";
    }

    @PostMapping("/admin/categories")
    public String saveCategory(@RequestParam(required = false) Long id,
                               @RequestParam String name, @RequestParam String slug,
                               RedirectAttributes flash) {
        try {
            administration.saveCategory(id, name, slug);
            flash.addFlashAttribute("success", "Đã lưu danh mục.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/admin/categories";
    }

    @PostMapping("/admin/categories/{id}/active")
    public String setCategory(@PathVariable long id, @RequestParam boolean active, RedirectAttributes flash) {
        administration.setCategoryActive(id, active);
        flash.addFlashAttribute("success", active ? "Đã bật danh mục." : "Đã ẩn danh mục.");
        return "redirect:/admin/categories";
    }

    @GetMapping("/admin/users")
    public String users(@RequestParam(required = false) String q, Model model) {
        var users = administration.users(q);
        for (var user : users) {
            String rawRoles = String.valueOf(user.get("roles"));
            user.put("roles_display", java.util.Arrays.stream(rawRoles.split(",\\s*"))
                .map(this::roleLabel).collect(java.util.stream.Collectors.joining(", ")));
        }
        model.addAttribute("users", users);
        model.addAttribute("q", q == null ? "" : q);
        return "admin-users";
    }

    @GetMapping("/admin/products")
    public String products(@RequestParam(required=false) String q, Model model) {
        model.addAttribute("products", administration.products(q));
        model.addAttribute("q", q);
        return "admin-products";
    }

    @PostMapping("/admin/products/{id}/archive")
    public String archive(@PathVariable long id, Authentication auth, RedirectAttributes flash) {
        try { administration.archive(id,auth.getName()); flash.addFlashAttribute("success","Đã gỡ sản phẩm khỏi sàn."); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        return "redirect:/admin/products";
    }

    @PostMapping("/admin/users/{id}/revoke")
    public String revoke(@PathVariable long id, @RequestParam String role, Authentication auth, RedirectAttributes flash) {
        try { administration.revoke(id,role,auth.getName()); flash.addFlashAttribute("success","Đã thu hồi vai trò: " + roleLabel(role) + "."); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{id}/grant")
    public String grant(@PathVariable long id, @RequestParam String role, Authentication auth, RedirectAttributes flash) {
        try {
            administration.grantRole(id, role, auth.getName());
            flash.addFlashAttribute("success", "Đã cấp vai trò " + roleLabel(role) + ".");
        } catch (IllegalArgumentException | IllegalStateException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{id}/status")
    public String setLocked(@PathVariable long id, @RequestParam boolean locked, Authentication auth, RedirectAttributes flash) {
        try {
            administration.setLocked(id, locked, auth.getName());
            flash.addFlashAttribute("success", "Đã cập nhật trạng thái tài khoản.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/admin/users";
    }

    private String roleLabel(String role) {
        return switch (role) {
            case "CUSTOMER" -> "Khách hàng";
            case "AUTHOR" -> "Tác giả";
            case "AFFILIATE" -> "Tiếp thị liên kết";
            case "ADMIN" -> "Quản trị viên";
            case "MANAGER" -> "Quản lý";
            case "SHIPPER" -> "Người giao hàng";
            default -> role;
        };
    }}
