package vn.ute.utecommerce.controller.api;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.ute.utecommerce.service.TrackingService;

@RestController
@RequestMapping("/api/track")
public class TrackingController {
    private final TrackingService tracking;
    public TrackingController(TrackingService tracking) { this.tracking = tracking; }

    public record TrackRequest(String sessionId, String eventType, String pagePath, Long productId,
                               Map<String, String> utm, String deviceType, String referrerHost) {}

    @PostMapping
    public ResponseEntity<Void> record(@RequestBody TrackRequest request, Authentication auth) {
        tracking.record(auth == null ? null : auth.getName(), request.sessionId(), request.eventType(),
            request.pagePath(), request.productId(), request.utm() == null ? Map.of() : request.utm(),
            request.deviceType(), request.referrerHost());
        return ResponseEntity.noContent().build();
    }
}
