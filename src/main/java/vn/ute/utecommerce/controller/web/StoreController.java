package vn.ute.utecommerce.controller.web;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseCookie;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.ute.utecommerce.service.CommerceService;

@Controller
public class StoreController {
    private final CommerceService commerce;
    private final vn.ute.utecommerce.service.CatalogMarketingService catalog;
    private final vn.ute.utecommerce.service.VnPayService vnPay;
    private final vn.ute.utecommerce.service.SePayService sePay;
    private final vn.ute.utecommerce.service.ProductFeedbackService feedback;
    private final vn.ute.utecommerce.service.RecentlyViewedService recentlyViewed;
    private final vn.ute.utecommerce.service.PromotionService promotions;
    @Value("${app.public-base-url:http://localhost:8080}")
    private String publicBaseUrl;

    public StoreController(CommerceService commerce,
                           vn.ute.utecommerce.service.CatalogMarketingService catalog,
                           vn.ute.utecommerce.service.VnPayService vnPay,
                           vn.ute.utecommerce.service.SePayService sePay,
                           vn.ute.utecommerce.service.ProductFeedbackService feedback,
                           vn.ute.utecommerce.service.RecentlyViewedService recentlyViewed,
                           vn.ute.utecommerce.service.PromotionService promotions) {
        this.commerce = commerce;
        this.catalog = catalog;
        this.vnPay = vnPay;
        this.sePay = sePay;
        this.feedback = feedback;
        this.recentlyViewed = recentlyViewed;
        this.promotions = promotions;
    }

    @GetMapping("/")
    public String landing(Model model) {
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("featuredProducts", catalog.products(null, null, "best-selling", 0, 12));
        return "landing";
    }

    @GetMapping("/explore")
    public String home(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String category,
                       @RequestParam(defaultValue = "newest") String sort,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        int pageSize = 20;
        int totalCount = catalog.countProducts(q, category);
        int pageCount = Math.max(1, (int) Math.ceil(totalCount / (double) pageSize));
        int safePage = Math.max(0, Math.min(page, pageCount - 1));
        model.addAttribute("products", catalog.products(q, category, sort, safePage, pageSize));
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("selectedCategory", category == null ? "" : category);
        model.addAttribute("selectedSort", sort);
        model.addAttribute("currentPage", safePage);
        model.addAttribute("pageCount", pageCount);
        model.addAttribute("sepayConfigured", sePay.configured());
        return "store";
    }

    @GetMapping("/products/{slug}")
    public String product(@PathVariable String slug, Authentication auth, Model model) {
        Map<String, Object> product = catalog.product(slug);
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName()))
            recentlyViewed.record(auth.getName(), ((Number) product.get("id")).longValue());
        model.addAttribute("product", product);
        boolean signedIn = auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName());
        boolean ownProduct = signedIn && ((Number) product.get("author_id")).longValue() == commerce.userId(auth.getName());
        model.addAttribute("ownProduct", ownProduct);
        model.addAttribute("ratingCount", product.get("rating_count") instanceof Number count ? count.intValue() : 0);
        model.addAttribute("ratingAverage", product.get("rating_average") instanceof Number average ? average.doubleValue() : 0.0);
        model.addAttribute("feedbackList", feedback.forProduct(((Number) product.get("id")).longValue()));
        model.addAttribute("canReview", signedIn && feedback.canReview(((Number) product.get("id")).longValue(), auth.getName()));
        model.addAttribute("sepayConfigured", sePay.configured());
        return "product-detail";
    }

    @PostMapping("/products/{slug}/feedback")
    public String addFeedback(@PathVariable String slug, Authentication auth,
                              @RequestParam int rating, @RequestParam String body,
                              @RequestParam(required = false) String mediaUrl,
                              RedirectAttributes flash) {
        try {
            Map<String, Object> product = catalog.product(slug);
            feedback.add(((Number) product.get("id")).longValue(), auth.getName(), rating, body, mediaUrl);
            flash.addFlashAttribute("success", "Đã gửi đánh giá sản phẩm.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/products/" + slug + "#reviews";
    }

    @PostMapping("/wishlist/{productId}")
    public ResponseEntity<?> toggleWishlist(@PathVariable long productId, Authentication auth,
                                 @RequestHeader(name = "X-Requested-With", required = false) String requestedWith) {
        boolean saved = catalog.toggleWishlist(auth.getName(), productId);
        if ("XMLHttpRequest".equalsIgnoreCase(requestedWith)) {
            return ResponseEntity.ok(Map.of("saved", saved));
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).header(HttpHeaders.LOCATION, "/explore").build();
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
        model.addAttribute("affiliateBaseUrl", publicBaseUrl.replaceAll("/+$", ""));
        return "affiliate";
    }

    @PostMapping("/affiliate/links")
    public String createAffiliateLink(Authentication auth, @RequestParam long productId,
                                      RedirectAttributes flash) {
        try {
            String code = catalog.createAffiliateLink(auth.getName(), productId);
            flash.addFlashAttribute("success", "Đã tạo link giới thiệu: " + publicBaseUrl.replaceAll("/+$", "") + "/a/" + code);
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
            var click = catalog.recordAffiliateClick(code, visitorId);
            if (click.attributable()) {
                response.addHeader("Set-Cookie", ResponseCookie.from("ute-affiliate-ref", code)
                    .path("/").httpOnly(true).sameSite("Lax").maxAge(Duration.ofDays(7)).build().toString());
            }
            return "redirect:/products/" + click.productSlug();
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
    public Object download(@PathVariable long licenseId, Authentication auth, RedirectAttributes flash) {
        try {
            byte[] bytes = commerce.download(auth.getName(), licenseId);
            String filename = "UTECommerce-license-" + licenseId + ".zip";
            return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                .contentLength(bytes.length)
                .body(new ByteArrayResource(bytes));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/licenses";
        }
    }

    @GetMapping("/author/products")
    public String authorProducts(Authentication auth, Model model,
                                 @RequestParam(required = false) String submitted) {
        model.addAttribute("products", commerce.authorProducts(auth.getName()));
        model.addAttribute("categories", commerce.authorCategories());
        model.addAttribute("promotionProducts", promotions.productOptionsForAuthor(auth.getName()));
        model.addAttribute("promotions", promotions.listForAuthor(auth.getName()));
        if ("new".equals(submitted)) model.addAttribute("success", "Đã gửi sản phẩm và ZIP để admin duyệt.");
        if ("updated".equals(submitted)) model.addAttribute("success", "Đã cập nhật sản phẩm và gửi lại chờ duyệt.");
        return "author-products";
    }

    @GetMapping("/author/orders")
    public String authorOrders(Authentication auth, Model model) {
        model.addAttribute("sales", commerce.authorSales(auth.getName()));
        return "author-orders";
    }

    @PostMapping("/author/promotions")
    public String authorPromotion(Authentication auth, @RequestParam long productId, @RequestParam String name,
                                  @RequestParam int discountPercent, @RequestParam String startsAt,
                                  @RequestParam String endsAt, RedirectAttributes flash) {
        try {
            java.time.ZoneId zone = java.time.ZoneId.systemDefault();
            promotions.createForAuthor(productId, name, discountPercent,
                java.time.LocalDateTime.parse(startsAt).atZone(zone).toOffsetDateTime(),
                java.time.LocalDateTime.parse(endsAt).atZone(zone).toOffsetDateTime(), auth.getName());
            flash.addFlashAttribute("success", "Đã tạo chương trình giảm giá cho sản phẩm của bạn.");
        } catch (IllegalArgumentException | java.time.DateTimeException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/author/products";
    }

    @PostMapping("/author/promotions/{id}/deactivate")
    public String stopAuthorPromotion(@PathVariable long id, Authentication auth, RedirectAttributes flash) {
        try {
            promotions.deactivateForAuthor(id, auth.getName());
            flash.addFlashAttribute("success", "Đã kết thúc chương trình giảm giá.");
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/author/products";
    }

    @PostMapping("/author/products")
    public Object submitProduct(Authentication auth,
                                @RequestParam String name,
                                @RequestParam(required = false) String description,
                                @RequestParam long priceVnd,
                                @RequestParam long categoryId,
                                @RequestParam(required = false) String demoUrl,
                                @RequestParam(required = false) String previewImageUrls,
                                @RequestParam(required = false) List<MultipartFile> previewImages,
                                @RequestParam(required = false) MultipartFile introVideo,
                                @RequestParam MultipartFile file,
                                @RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
                                RedirectAttributes flash) {
        try {
            commerce.submitProduct(auth.getName(), name, description, priceVnd, categoryId, demoUrl,
                previewImageUrls, file, introVideo, previewImages);
            if ("XMLHttpRequest".equals(requestedWith)) return ResponseEntity.ok(Map.of("redirect", "/author/products?submitted=new"));
            flash.addFlashAttribute("success", "Đã gửi sản phẩm và ZIP để admin duyệt.");
        } catch (IllegalArgumentException ex) {
            if ("XMLHttpRequest".equals(requestedWith)) return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/author/products";
    }

    @PostMapping("/author/products/{productId}")
    public Object updateProduct(Authentication auth, @PathVariable long productId,
                                @RequestParam String name,
                                @RequestParam(required = false) String description,
                                @RequestParam long priceVnd,
                                @RequestParam long categoryId,
                                @RequestParam(required = false) String demoUrl,
                                @RequestParam(required = false) String previewImageUrls,
                                @RequestParam(required = false) List<MultipartFile> previewImages,
                                @RequestParam(required = false) MultipartFile introVideo,
                                @RequestParam(required = false) MultipartFile file,
                                @RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
                                RedirectAttributes flash) {
        try {
            commerce.updateAuthorProduct(auth.getName(), productId, name, description, priceVnd, categoryId, demoUrl,
                previewImageUrls, file, introVideo, previewImages);
            if ("XMLHttpRequest".equals(requestedWith)) return ResponseEntity.ok(Map.of("redirect", "/author/products?submitted=updated"));
            flash.addFlashAttribute("success", "Đã cập nhật sản phẩm và gửi lại chờ duyệt.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            if ("XMLHttpRequest".equals(requestedWith)) return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/author/products";
    }

    @PostMapping("/author/products/{productId}/archive")
    public String archiveAuthorProduct(Authentication auth, @PathVariable long productId, RedirectAttributes flash) {
        try {
            commerce.archiveAuthorProduct(auth.getName(), productId);
            flash.addFlashAttribute("success", "Đã gỡ sản phẩm khỏi gian hàng. Lịch sử đơn hàng và license vẫn được lưu.");
        } catch (IllegalArgumentException ex) {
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
        private final vn.ute.utecommerce.service.AdministrationService administration;

        SharedViewModel(CommerceService commerce,
                        vn.ute.utecommerce.service.AdministrationService administration) {
            this.commerce = commerce;
            this.administration = administration;
        }

        @ModelAttribute
        void shared(Authentication auth, Model model) {
            boolean signedIn = auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName());
            model.addAttribute("currentUser", signedIn ? auth.getName() : null);
            Object fullName = signedIn ? administration.profile(auth.getName()).get("full_name") : null;
            model.addAttribute("currentUserFullName", fullName == null ? null : fullName.toString());
            model.addAttribute("cartCount", signedIn ? commerce.cartCount(auth.getName()) : 0);
            model.addAttribute("isAdmin", signedIn && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));
            model.addAttribute("isAffiliate", signedIn && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_AFFILIATE".equals(a.getAuthority())));
            model.addAttribute("isAuthor", signedIn && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_AUTHOR".equals(a.getAuthority())));
            model.addAttribute("isManager", signedIn && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_MANAGER".equals(a.getAuthority())));
            model.addAttribute("isShipper", signedIn && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SHIPPER".equals(a.getAuthority())));
        }

        @ExceptionHandler(MaxUploadSizeExceededException.class)
        public Object uploadTooLarge(MaxUploadSizeExceededException ex, HttpServletRequest request, RedirectAttributes flash) {
            if ("XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
                return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of("error", "Dung lượng tải lên vượt giới hạn. Mỗi tệp tối đa 50 MB; hãy chọn ZIP và video nhỏ hơn rồi gửi lại."));
            }
            flash.addFlashAttribute("error", "Dung lượng tải lên vượt giới hạn. Mỗi tệp tối đa 50 MB; hãy chọn ZIP và video nhỏ hơn rồi gửi lại.");
            flash.addFlashAttribute("openAuthorPanel", "new-product");
            return "redirect:/author/products";
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String notFound(IllegalArgumentException ex, RedirectAttributes flash) {
        flash.addFlashAttribute("error", ex.getMessage());
        return "redirect:/";
    }
}
