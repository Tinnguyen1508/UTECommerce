package vn.ute.utecommerce.controller.web;

import java.util.Map;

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
    public Map<String, Object> verify(@RequestBody Map<String, String> body, Authentication auth) {
        return Map.of("valid", licenses.verify(auth.getName(), body.get("licenseKey")));
    }
}
