package vn.ute.utecommerce.controller.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.ute.utecommerce.service.AuthorWalletService;

@Controller
public class WalletAdminController {
    private final AuthorWalletService wallet;
    public WalletAdminController(AuthorWalletService wallet) { this.wallet = wallet; }

    @GetMapping("/admin/withdrawals")
    public String withdrawals(Model model) {
        model.addAttribute("withdrawals", wallet.pendingWithdrawals());
        return "admin-withdrawals";
    }

    @PostMapping("/admin/withdrawals/{id}/settle")
    public String settle(@PathVariable long id, Authentication auth, @RequestParam boolean paid,
                         @RequestParam(required = false) String note, RedirectAttributes flash) {
        try {
            wallet.settle(id, wallet.adminId(auth.getName()), paid, note);
            flash.addFlashAttribute("success", paid
                ? "Đã đánh dấu lệnh rút đã chuyển khoản. Hãy chỉ xác nhận sau khi ngân hàng báo giao dịch thành công."
                : "Đã từ chối lệnh rút và hoàn số dư khả dụng cho người yêu cầu.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/admin/withdrawals";
    }
}
