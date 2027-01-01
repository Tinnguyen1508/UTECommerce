package vn.ute.utecommerce.controller.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.NotificationService;

@Controller
public class NotificationController {
    private final NotificationService notifications;
    public NotificationController(NotificationService notifications) { this.notifications = notifications; }

    @GetMapping("/notifications")
    public String list(Authentication auth, Model model) {
        model.addAttribute("notifications", notifications.list(auth.getName()));
        return "notifications";
    }

    @PostMapping("/notifications/{id}/read")
    public String read(@PathVariable long id, Authentication auth, RedirectAttributes flash) {
        notifications.markRead(auth.getName(), id);
        flash.addFlashAttribute("success", "Đã đánh dấu đã đọc.");
        return "redirect:/notifications";
    }
}
