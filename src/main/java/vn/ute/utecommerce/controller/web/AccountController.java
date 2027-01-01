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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import vn.ute.utecommerce.service.AccountService;
import vn.ute.utecommerce.service.PasswordResetService;

@Controller
public class AccountController {
    private static final Logger log = LoggerFactory.getLogger(AccountController.class);
    private final AccountService accounts;
    private final PasswordResetService passwordResets;

    public AccountController(AccountService accounts, PasswordResetService passwordResets) {
        this.accounts = accounts;
        this.passwordResets = passwordResets;
    }

    @GetMapping("/register")
    public String registerPage() { return "register"; }

    @PostMapping("/register")
    public String register(@RequestParam String email, @RequestParam String fullName,
                           @RequestParam String password, RedirectAttributes flash) {
        try {
            accounts.register(email, fullName, password);
            flash.addFlashAttribute("success", "Mã OTP đã được gửi đến email. Nếu tài khoản chưa xác thực, bạn có thể dùng mã mới trong 10 phút.");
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
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        model.addAttribute("email", normalizedEmail);
        return "verify-email";
    }

    @PostMapping("/verify-email/check")
    public String checkVerificationCode(@RequestParam String email, Model model) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        model.addAttribute("email", normalizedEmail);
        try {
            var result = accounts.checkOrSendVerificationCode(normalizedEmail);
            model.addAttribute("verificationState", result.state());
            model.addAttribute("secondsRemaining", result.secondsRemaining());
        } catch (MailException ex) {
            model.addAttribute("verificationState", "MAIL_ERROR");
            model.addAttribute("error", "Chưa gửi được mã OTP. Hãy kiểm tra cấu hình email rồi thử lại.");
        }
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

    @GetMapping("/forgot-password")
    public String forgotPasswordPage() { return "forgot-password"; }

    @PostMapping("/forgot-password")
    public String requestPasswordReset(@RequestParam String email, RedirectAttributes flash) {
        try {
            passwordResets.requestReset(email);
            flash.addFlashAttribute("success",
                "Nếu email thuộc tài khoản đã xác thực, liên kết đặt lại mật khẩu sẽ được gửi. Kiểm tra cả thư mục spam.");
        } catch (MailException ex) {
            log.warn("Password reset email could not be sent");
            flash.addFlashAttribute("success",
                "Nếu email thuộc tài khoản đã xác thực, liên kết đặt lại mật khẩu sẽ được gửi. Kiểm tra cả thư mục spam.");
        }
        return "redirect:/forgot-password";
    }

    @GetMapping("/reset-password")
    public String resetPasswordPage(@RequestParam(required = false) Long id,
                                    @RequestParam(required = false) String token, Model model) {
        model.addAttribute("tokenId", id);
        model.addAttribute("token", token == null ? "" : token);
        model.addAttribute("tokenValid", passwordResets.isTokenValid(id, token));
        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String resetPassword(@RequestParam Long id, @RequestParam String token,
                                @RequestParam String password, @RequestParam String confirmPassword,
                                Model model, RedirectAttributes flash) {
        if (password == null || password.length() < 8) {
            model.addAttribute("error", "Mật khẩu cần ít nhất 8 ký tự.");
        } else if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Hai mật khẩu chưa khớp.");
        } else if (!passwordResets.resetPassword(id, token, password)) {
            model.addAttribute("error", "Liên kết đặt lại đã hết hạn, đã dùng hoặc không hợp lệ.");
        } else {
            flash.addFlashAttribute("success", "Đã đổi mật khẩu. Bạn có thể đăng nhập bằng mật khẩu mới.");
            return "redirect:/login";
        }
        model.addAttribute("tokenId", id);
        model.addAttribute("token", token);
        model.addAttribute("tokenValid", passwordResets.isTokenValid(id, token));
        return "reset-password";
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
