package vn.ute.utecommerce.controller.web;

import java.nio.charset.StandardCharsets;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.FreeClaimService;

@Controller
public class FreeClaimController {
    private final FreeClaimService freeClaims;
    public FreeClaimController(FreeClaimService freeClaims) { this.freeClaims = freeClaims; }

    @PostMapping("/free/claim")
    public String claim(@RequestParam long productId, @RequestParam(required = false) String email,
                        @RequestParam(defaultValue = "false") boolean marketingOptIn,
                        Authentication auth, Model model, RedirectAttributes flash) {
        try {
            String claimEmail = auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())
                ? auth.getName() : email;
            FreeClaimService.ClaimResult result = freeClaims.claim(productId, claimEmail, marketingOptIn);
            model.addAttribute("link", result.link());
            model.addAttribute("emailSent", result.emailSent());
            model.addAttribute("productName", result.productName());
            return "free-claim-result";
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/explore";
        }
    }

    @GetMapping("/free/download/{token}")
    public ResponseEntity<ByteArrayResource> download(@PathVariable String token) {
        byte[] bytes = freeClaims.download(token);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("application/zip"))
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename("UTECommerce-free-demo.zip", StandardCharsets.UTF_8).build().toString())
            .contentLength(bytes.length)
            .body(new ByteArrayResource(bytes));
    }
}
