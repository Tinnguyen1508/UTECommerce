package vn.ute.utecommerce.controller.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.mail.MailException;

import vn.ute.utecommerce.service.AccountService;

@Controller
public class AccountController {
    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/register")
    public String registerPage() { return "register"; }

    @PostMapping("/register")
    public String register(@RequestParam String email, @RequestParam String fullName,
                           @RequestParam String password, RedirectAttributes flash) {
        try {
            accounts.register(email, fullName, password);
            flash.addFlashAttribute("success", "Mã OTP đã được gửi đến email của bạn. Mã có hiệu lực trong 10 phút.");
            flash.addAttribute("email", email.trim().toLowerCase());
            return "redirect:/verify-email";
        } catch (MailException ex) {
            flash.addFlashAttribute("error", "Chưa gửi được email xác thực. Hãy kiểm tra cấu hình SMTP rồi đăng ký lại.");
            return "redirect:/register";
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/register";
        }
    }

    @GetMapping("/verify-email")
    public String verifyEmailPage(@RequestParam(required = false) String email, Model model) {
        model.addAttribute("email", email == null ? "" : email);
        return "verify-email";
    }

    @PostMapping("/verify-email")
    public String verifyEmail(@RequestParam String email, @RequestParam String code, RedirectAttributes flash) {
        if (accounts.verifyEmail(email, code)) {
            flash.addFlashAttribute("success", "Email đã được xác thực. Bạn có thể đăng nhập.");
        } else {
            flash.addFlashAttribute("error", "Mã OTP không đúng, đã hết hạn hoặc đã dùng. Hãy kiểm tra mã hoặc gửi lại.");
            flash.addAttribute("email", email.trim().toLowerCase());
            return "redirect:/verify-email";
        }
        return "redirect:/login";
    }

    @PostMapping("/verify-email/resend")
    public String resendVerification(@RequestParam String email, RedirectAttributes flash) {
        try {
            accounts.resendVerification(email);
        } catch (MailException ex) {
            flash.addFlashAttribute("error", "Chưa gửi được email. Hãy thử lại sau khi kiểm tra cấu hình SMTP.");
            return "redirect:/login";
        }
        flash.addFlashAttribute("success", "Nếu tài khoản chưa xác thực, mã OTP mới sẽ được gửi đến email đó.");
        flash.addAttribute("email", email.trim().toLowerCase());
        return "redirect:/verify-email";
    }

    @GetMapping("/account/roles")
    public String roles(Authentication auth, Model model) {
        model.addAttribute("requests", accounts.myRequests(auth.getName()));
        return "role-requests";
    }

    @PostMapping("/account/roles")
    public String requestRole(Authentication auth, @RequestParam String role,
                              RedirectAttributes flash) {
        try {
            accounts.requestRole(auth.getName(), role);
            flash.addFlashAttribute("success", "Đã gửi yêu cầu vai trò để admin duyệt.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/account/roles";
    }

    @GetMapping("/admin/roles")
    public String pendingRoles(Model model) {
        model.addAttribute("requests", accounts.pendingRequests());
        return "admin-roles";
    }

    @PostMapping("/admin/roles/{id}")
    public String reviewRole(@PathVariable long id, @RequestParam boolean approve,
                             @RequestParam(required = false) String reason, Authentication auth,
                             RedirectAttributes flash) {
        try {
            accounts.reviewRole(id, auth.getName(), approve, reason);
            flash.addFlashAttribute("success", "Đã cập nhật yêu cầu vai trò.");
        } catch (IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/roles";
    }
}
