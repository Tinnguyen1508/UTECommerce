package vn.ute.utecommerce.controller.web;

import vn.ute.utecommerce.service.VietQrDirectory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseBody;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.ute.utecommerce.service.AuthorWalletService;

@Controller
public class AuthorWalletController {
    private static final String UNLOCKED_AT = "authorWalletUnlockedAt";
    private static final long UNLOCK_TTL_MILLIS = 5 * 60 * 1000L;
    private final AuthorWalletService wallet;

    private final VietQrDirectory directory;
    private record Recipient(String bin, String bank, String number, String holder, long time) {}
    public AuthorWalletController(AuthorWalletService wallet, VietQrDirectory directory) {
        this.wallet = wallet;
        this.directory = directory;
    }

    @GetMapping({"/author/wallet/banks", "/affiliate/wallet/banks"})
    @ResponseBody
    public ResponseEntity<?> banks(HttpSession session) {
        if (!unlocked(session)) return ResponseEntity.status(403).build();
        return ResponseEntity.ok(directory.banks());
    }

    @PostMapping({"/author/wallet/lookup", "/affiliate/wallet/lookup"})
    @ResponseBody
    public ResponseEntity<?> lookup(HttpSession session, @RequestParam String bankBin, @RequestParam String accountNumber) {
        if (!unlocked(session)) return ResponseEntity.status(403).body(Map.of("error","Hãy mở khóa lại ví."));
        synchronized (session) {
            Long last = (Long) session.getAttribute("walletLookupAt");
            long now = System.currentTimeMillis();
            if (last != null && now - last < 1500)
                return ResponseEntity.status(429).body(Map.of("error","Vui lòng chờ rồi thử lại."));
            session.removeAttribute("recipient");
            session.setAttribute("walletLookupAt", now);
        }
        try {
            var bank = directory.banks().stream().filter(b -> bankBin.equals(b.bin())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Hãy chọn ngân hàng."));
            String holder = directory.holder(bankBin, accountNumber);
            session.setAttribute("recipient", new Recipient(bankBin, bank.shortName(), accountNumber, holder, System.currentTimeMillis()));
            return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(Map.of("holder",holder));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("error",ex.getMessage()));
        }
    }

    @GetMapping({"/author/wallet", "/affiliate/wallet"})
    public String wallet(Authentication auth, HttpServletRequest request, HttpSession session, Model model) {
        String base = walletBase(request);
        model.addAttribute("walletBase", base);
        model.addAttribute("walletOwnerLabel", base.startsWith("/affiliate") ? "Tiếp thị" : "Tác giả");
        model.addAttribute("walletKind", base.startsWith("/affiliate") ? "AFFILIATE" : "AUTHOR");
        model.addAttribute("walletData", base.startsWith("/affiliate")
            ? wallet.affiliateWallet(auth.getName()) : wallet.wallet(auth.getName()));
        model.addAttribute("history", base.startsWith("/affiliate")
            ? wallet.affiliateHistory(auth.getName()) : wallet.history(auth.getName()));
        model.addAttribute("withdrawals", base.startsWith("/affiliate")
            ? wallet.affiliateWithdrawals(auth.getName()) : wallet.withdrawals(auth.getName()));
        if (!unlocked(session)) return "author-wallet-lock";
        return "author-wallet";
    }

    @PostMapping({"/author/wallet/unlock", "/affiliate/wallet/unlock"})
    public String unlock(Authentication auth, HttpServletRequest request, HttpSession session, @RequestParam String password,
                         RedirectAttributes flash) {
        String base = walletBase(request);
        if (!wallet.passwordMatches(auth.getName(), password)) {
            flash.addFlashAttribute("error", "Mật khẩu chưa chính xác.");
            return "redirect:" + base;
        }
        session.removeAttribute("recipient");
        session.setAttribute(UNLOCKED_AT, System.currentTimeMillis());
        return "redirect:" + base;
    }

    @PostMapping({"/author/wallet/lock", "/affiliate/wallet/lock"})
    public String lock(HttpServletRequest request, HttpSession session) {
        session.removeAttribute(UNLOCKED_AT);
        return "redirect:" + walletBase(request);
    }

    @PostMapping({"/author/wallet/withdraw", "/affiliate/wallet/withdraw"})
    public String withdraw(Authentication auth, HttpServletRequest request, HttpSession session,
                           @RequestParam String password, @RequestParam long amountVnd,
                           @RequestParam String bankBin,
                           @RequestParam String accountNumber, RedirectAttributes flash) {
        String base = walletBase(request);
        boolean affiliate = base.startsWith("/affiliate");
        if (!unlocked(session)) {
            flash.addFlashAttribute("error", "Phiên ví đã hết hạn. Hãy xác thực lại mật khẩu.");
            return "redirect:" + base;
        }
        if (!wallet.passwordMatches(auth.getName(), password)) {
            flash.addFlashAttribute("error", "Mật khẩu chưa chính xác; chưa tạo lệnh rút.");
            return "redirect:" + base;
        }
        try {
            if (!(session.getAttribute("recipient") instanceof Recipient r) || !r.bin().equals(bankBin)
                || !r.number().equals(accountNumber) || System.currentTimeMillis() - r.time() > UNLOCK_TTL_MILLIS)
                throw new IllegalArgumentException("Hãy xác minh lại người nhận trước khi rút tiền.");
            long requestId = affiliate
                ? wallet.requestAffiliateWithdrawal(auth.getName(), amountVnd, r.bank(), r.holder(), r.number())
                : wallet.requestWithdrawal(auth.getName(), amountVnd, r.bank(), r.holder(), r.number());
            flash.addFlashAttribute("success", "Đã tạo yêu cầu rút #" + requestId + ". Số tiền đã được giữ khỏi số dư khả dụng trong lúc chờ xử lý.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:" + base;
    }

    private String walletBase(HttpServletRequest request) {
        return request.getRequestURI().startsWith(request.getContextPath() + "/affiliate/")
            ? "/affiliate/wallet" : "/author/wallet";
    }

    private boolean unlocked(HttpSession session) {
        Object value = session.getAttribute(UNLOCKED_AT);
        if (!(value instanceof Long unlockedAt)) return false;
        if (System.currentTimeMillis() - unlockedAt > UNLOCK_TTL_MILLIS) {
            session.removeAttribute(UNLOCKED_AT);
            return false;
        }
        return true;
    }
}
