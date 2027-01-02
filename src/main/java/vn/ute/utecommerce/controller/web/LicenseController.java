package vn.ute.utecommerce.controller.web;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.LicenseService;

@Controller
public class LicenseController {
    private final LicenseService licenses;
    private final ConcurrentHashMap<String, VerifyWindow> verifyWindows = new ConcurrentHashMap<>();
    private static final int VERIFY_LIMIT_PER_MINUTE = 30;

    public LicenseController(LicenseService licenses) {
        this.licenses = licenses;
    }

    @PostMapping("/licenses/{id}/activate")
    public String activate(@PathVariable long id, @org.springframework.web.bind.annotation.RequestParam String deviceId,
                           Authentication auth, RedirectAttributes flash) {
        try { flash.addFlashAttribute("success", licenses.activate(auth.getName(), id, deviceId)); }
        catch (IllegalArgumentException | IllegalStateException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/licenses";
    }

    @PostMapping("/licenses/{id}/deactivate")
    public String deactivate(@PathVariable long id, @org.springframework.web.bind.annotation.RequestParam String deviceId,
                             Authentication auth, RedirectAttributes flash) {
        try { flash.addFlashAttribute("success", licenses.deactivate(auth.getName(), id, deviceId)); }
        catch (IllegalArgumentException | IllegalStateException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/licenses";
    }

    @org.springframework.web.bind.annotation.GetMapping("/admin/licenses")
    public String adminLicenses(org.springframework.ui.Model model) {
        model.addAttribute("licenses", licenses.allForAdmin());
        return "admin-licenses";
    }

    @PostMapping("/admin/licenses/{id}/revoke")
    public String revoke(@PathVariable long id, Authentication auth, RedirectAttributes flash) {
        licenses.revoke(id, auth.getName());
        flash.addFlashAttribute("success", "Đã thu hồi license.");
        return "redirect:/admin/licenses";
    }

    @PostMapping("/api/licenses/verify")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> verify(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String client = request.getRemoteAddr();
        long now = System.currentTimeMillis();
        VerifyWindow window = verifyWindows.compute(client, (ignored, previous) ->
            previous == null || now - previous.startedAt >= 60_000 ? new VerifyWindow(now) : previous);
        if (!window.allow(now)) {
            if (verifyWindows.size() > 10_000) verifyWindows.entrySet().removeIf(entry -> now - entry.getValue().startedAt >= 60_000);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("error", "Too many verification requests. Try again in one minute."));
        }
        return ResponseEntity.ok(Map.of("valid", licenses.verifyPublic(body.get("licenseKey"))));
    }

    @org.springframework.web.bind.annotation.GetMapping("/api/licenses/public-key")
    @ResponseBody
    public Map<String, Object> publicKey() {
        return Map.of("algorithm", "Ed25519", "keyId", licenses.publicKeyId(), "publicKey", licenses.publicKeyBase64());
    }

    private static final class VerifyWindow {
        private final long startedAt;
        private final AtomicInteger count = new AtomicInteger();

        private VerifyWindow(long startedAt) { this.startedAt = startedAt; }
        private boolean allow(long now) { return now - startedAt < 60_000 && count.incrementAndGet() <= VERIFY_LIMIT_PER_MINUTE; }
    }
}
