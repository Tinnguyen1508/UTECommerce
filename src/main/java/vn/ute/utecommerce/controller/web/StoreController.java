package vn.ute.utecommerce.controller.web;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.CommerceService;

@Controller
public class StoreController {
    private final CommerceService commerce;
    private final vn.ute.utecommerce.service.CatalogMarketingService catalog;
    private final vn.ute.utecommerce.service.VnPayService vnPay;
    private final vn.ute.utecommerce.service.SePayService sePay;

    public StoreController(CommerceService commerce,
                           vn.ute.utecommerce.service.CatalogMarketingService catalog,
                           vn.ute.utecommerce.service.VnPayService vnPay,
                           vn.ute.utecommerce.service.SePayService sePay) {
        this.commerce = commerce;
        this.catalog = catalog;
        this.vnPay = vnPay;
        this.sePay = sePay;
    }

    @GetMapping("/")
    public String landing(Model model) {
        model.addAttribute("categories", catalog.categories());
        return "landing";
    }

    @GetMapping("/explore")
    public String home(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String category,
                       @RequestParam(defaultValue = "newest") String sort,
                       Model model) {
        model.addAttribute("products", catalog.products(q, category, sort));
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("selectedCategory", category == null ? "" : category);
        model.addAttribute("selectedSort", sort);
        model.addAttribute("sepayConfigured", sePay.configured());
        return "store";
    }

    @GetMapping("/products/{slug}")
    public String product(@PathVariable String slug, Model model) {
        model.addAttribute("product", catalog.product(slug));
        model.addAttribute("sepayConfigured", sePay.configured());
        return "product-detail";
    }

    @PostMapping("/wishlist/{productId}")
    public String toggleWishlist(@PathVariable long productId, Authentication auth,
                                 RedirectAttributes flash) {
        catalog.toggleWishlist(auth.getName(), productId);
        flash.addFlashAttribute("success", "Đã cập nhật danh sách yêu thích.");
        return "redirect:/explore";
    }

    @GetMapping("/wishlist")
    public String wishlist(Authentication auth, Model model) {
        model.addAttribute("products", catalog.wishlist(auth.getName()));
        return "wishlist";
    }

    @GetMapping("/affiliate")
    public String affiliate(Authentication auth, Model model) {
        model.addAttribute("products", catalog.products(null, null, "newest"));
        model.addAttribute("links", catalog.affiliateLinks(auth.getName()));
        return "affiliate";
    }

    @PostMapping("/affiliate/links")
    public String createAffiliateLink(Authentication auth, @RequestParam long productId,
                                      RedirectAttributes flash) {
        try {
            String code = catalog.createAffiliateLink(auth.getName(), productId);
            flash.addFlashAttribute("success", "Link của bạn: http://localhost:8080/a/" + code);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/affiliate";
    }

    @GetMapping("/a/{code}")
    public String affiliateClick(@PathVariable String code,
                                 HttpServletRequest request,
                                 HttpServletResponse response,
                                 RedirectAttributes flash) {
        String visitorId = null;
        if (request.getCookies() != null) {
            for (var cookie : request.getCookies()) {
                if ("ute-visitor".equals(cookie.getName())) visitorId = cookie.getValue();
            }
        }
        if (visitorId == null) {
            visitorId = UUID.randomUUID().toString();
            response.addHeader("Set-Cookie", ResponseCookie.from("ute-visitor", visitorId)
                .path("/").httpOnly(true).sameSite("Lax").maxAge(Duration.ofDays(180)).build().toString());
        }
        try {
            String slug = catalog.recordAffiliateClick(code, visitorId);
            response.addHeader("Set-Cookie", ResponseCookie.from("ute-affiliate-ref", code)
                .path("/").httpOnly(true).sameSite("Lax").maxAge(Duration.ofDays(7)).build().toString());
            return "redirect:/products/" + slug;
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/explore";
        }
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/cart")
    public String cart(Authentication auth, Model model) {
        List<Map<String, Object>> items = commerce.cart(auth.getName());
        model.addAttribute("items", items);
        model.addAttribute("total", items.stream().mapToLong(i -> ((Number) i.get("price_vnd")).longValue()).sum());
        model.addAttribute("vnpayConfigured", vnPay.configured());
        model.addAttribute("vnpayProduction", vnPay.productionMode());
        model.addAttribute("sepayConfigured", sePay.configured());
        return "cart";
    }

    @PostMapping("/cart/add/{productId}")
    public String addToCart(@PathVariable long productId, Authentication auth, RedirectAttributes flash) {
        commerce.addToCart(auth.getName(), productId);
        flash.addFlashAttribute("success", "Đã thêm sản phẩm vào giỏ.");
        return "redirect:/explore";
    }

    @PostMapping("/cart/remove/{productId}")
    public String removeFromCart(@PathVariable long productId, Authentication auth, RedirectAttributes flash) {
        commerce.removeFromCart(auth.getName(), productId);
        flash.addFlashAttribute("success", "Đã bỏ sản phẩm khỏi giỏ.");
        return "redirect:/cart";
    }

    @PostMapping("/checkout")
    public String checkout(Authentication auth,
                            @CookieValue(name = "ute-affiliate-ref", required = false) String affiliateCode,
                            @CookieValue(name = "ute-session-id", required = false) String sessionId,
                            @RequestParam(name = "productIds", required = false) List<Long> productIds,
                            RedirectAttributes flash) {
        if (productIds == null || productIds.isEmpty()) {
            flash.addFlashAttribute("error", "Hãy chọn ít nhất một sản phẩm để thanh toán.");
            return "redirect:/cart";
        }
        try {
            String orderNo = commerce.checkout(auth.getName(), affiliateCode, sessionId, "DEMO", productIds);
            return "redirect:/payment/demo/" + orderNo;
        } catch (IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/cart";
        }
    }

    @GetMapping("/payment/demo/{orderNo}")
    public String payment(@PathVariable String orderNo, Authentication auth, Model model) {
        model.addAttribute("order", commerce.orderForUser(auth.getName(), orderNo));
        return "payment";
    }

    @PostMapping("/payment/demo/{orderNo}/success")
    public String payDemo(@PathVariable String orderNo, Authentication auth, RedirectAttributes flash) {
        try {
            commerce.payDemo(auth.getName(), orderNo);
            flash.addFlashAttribute("success", "Thanh toán mô phỏng thành công. License đã được cấp.");
        } catch (IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/orders/" + orderNo;
    }

    @GetMapping("/orders")
    public String orders(Authentication auth, Model model) {
        model.addAttribute("orders", commerce.orders(auth.getName()));
        return "orders";
    }

    @GetMapping("/orders/{orderNo}")
    public String order(@PathVariable String orderNo, Authentication auth, Model model) {
        model.addAttribute("order", commerce.orderForUser(auth.getName(), orderNo));
        model.addAttribute("items", commerce.orderItems(auth.getName(), orderNo));
        model.addAttribute("licenses", commerce.licenses(auth.getName()).stream()
            .filter(row -> orderNo.equals(row.get("order_no"))).toList());
        return "order-detail";
    }

    @GetMapping("/licenses")
    public String licenses(Authentication auth, Model model) {
        model.addAttribute("licenses", commerce.licenses(auth.getName()));
        return "licenses";
    }

    @GetMapping("/licenses/{licenseId}/download")
    public ResponseEntity<ByteArrayResource> download(@PathVariable long licenseId, Authentication auth) {
        byte[] bytes = commerce.download(auth.getName(), licenseId);
        String filename = "UTECommerce-demo-" + licenseId + ".zip";
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("application/zip"))
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
            .contentLength(bytes.length)
            .body(new ByteArrayResource(bytes));
    }

    @GetMapping("/author/products")
    public String authorProducts(Authentication auth, Model model) {
        model.addAttribute("products", commerce.authorProducts(auth.getName()));
        model.addAttribute("categories", commerce.authorCategories());
        return "author-products";
    }

    @PostMapping("/author/products")
    public String submitProduct(Authentication auth,
                                @RequestParam String name,
                                @RequestParam(required = false) String description,
                                @RequestParam long priceVnd,
                                @RequestParam long categoryId,
                                @RequestParam(required = false) String demoUrl,
                                @RequestParam(required = false) String previewImageUrls,
                                @RequestParam MultipartFile file,
                                RedirectAttributes flash) {
        try {
            commerce.submitProduct(auth.getName(), name, description, priceVnd, categoryId, demoUrl, previewImageUrls, file);
            flash.addFlashAttribute("success", "Đã gửi sản phẩm và ZIP để admin duyệt.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/author/products";
    }

    @PostMapping("/author/products/{productId}")
    public String updateProduct(Authentication auth, @PathVariable long productId,
                                @RequestParam String name,
                                @RequestParam(required = false) String description,
                                @RequestParam long priceVnd,
                                @RequestParam long categoryId,
                                @RequestParam(required = false) String demoUrl,
                                @RequestParam(required = false) String previewImageUrls,
                                @RequestParam(required = false) MultipartFile file,
                                RedirectAttributes flash) {
        try {
            commerce.updateAuthorProduct(auth.getName(), productId, name, description, priceVnd, categoryId, demoUrl, previewImageUrls, file);
            flash.addFlashAttribute("success", "Đã cập nhật sản phẩm và gửi lại chờ duyệt.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/author/products";
    }

    @GetMapping("/admin/reviews")
    public String reviews(Model model) {
        model.addAttribute("products", commerce.pendingProducts());
        return "admin-reviews";
    }

    @PostMapping("/admin/reviews/{productId}")
    public String review(@PathVariable long productId,
                         @RequestParam boolean approve,
                         @RequestParam(required = false) String reason,
                         Authentication auth,
                         RedirectAttributes flash) {
        try {
            commerce.reviewProduct(auth.getName(), productId, approve, reason);
            flash.addFlashAttribute("success", approve ? "Đã duyệt sản phẩm." : "Đã từ chối sản phẩm.");
        } catch (IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/reviews";
    }

    @ControllerAdvice
    static class SharedViewModel {
        private final CommerceService commerce;

        SharedViewModel(CommerceService commerce) {
            this.commerce = commerce;
        }

        @ModelAttribute
        void shared(Authentication auth, Model model) {
            boolean signedIn = auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName());
            model.addAttribute("currentUser", signedIn ? auth.getName() : null);
            model.addAttribute("cartCount", signedIn ? commerce.cartCount(auth.getName()) : 0);
            model.addAttribute("isAdmin", signedIn && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));
            model.addAttribute("isAffiliate", signedIn && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_AFFILIATE".equals(a.getAuthority())));
            model.addAttribute("isAuthor", signedIn && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_AUTHOR".equals(a.getAuthority())));
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String notFound(IllegalArgumentException ex, RedirectAttributes flash) {
        flash.addFlashAttribute("error", ex.getMessage());
        return "redirect:/";
    }
}
