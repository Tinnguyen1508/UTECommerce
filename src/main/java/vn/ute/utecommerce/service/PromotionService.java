package vn.ute.utecommerce.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ute.utecommerce.repository.DigitalFulfillmentRepository;
import vn.ute.utecommerce.repository.PromotionRepository;

@Service
public class PromotionService {
    private final PromotionRepository promotions;
    private final DigitalFulfillmentRepository users;

    public PromotionService(PromotionRepository promotions, DigitalFulfillmentRepository users) {
        this.promotions = promotions;
        this.users = users;
    }

    public List<Map<String, Object>> list() { return promotions.list(); }
    public List<Map<String, Object>> productOptions() { return promotions.productOptions(); }
    public List<Map<String, Object>> productOptionsForAuthor(String email) { return promotions.productOptionsForAuthor(email); }
    public List<Map<String, Object>> listForAuthor(String email) { return promotions.listForAuthor(email); }

    @Transactional
    public void create(long productId, String name, int percent, OffsetDateTime startsAt,
                       OffsetDateTime endsAt, String managerEmail) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isBlank() || cleanName.length() > 160) throw new IllegalArgumentException("Tên chương trình dài 1–160 ký tự.");
        if (percent < 1 || percent > 90) throw new IllegalArgumentException("Mức giảm phải từ 1% đến 90%.");
        if (startsAt == null || endsAt == null || !endsAt.isAfter(startsAt))
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        promotions.create(productId, cleanName, percent, startsAt, endsAt, users.userId(managerEmail));
    }

    @Transactional
    public void createForAuthor(long productId, String name, int percent, OffsetDateTime startsAt,
                                OffsetDateTime endsAt, String email) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isBlank() || cleanName.length() > 160) throw new IllegalArgumentException("Tên chương trình dài 1–160 ký tự.");
        if (percent < 1 || percent > 90) throw new IllegalArgumentException("Mức giảm phải từ 1% đến 90%.");
        if (startsAt == null || endsAt == null || !endsAt.isAfter(startsAt))
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        promotions.createForAuthor(productId, cleanName, percent, startsAt, endsAt, email);
    }

    public void deactivate(long promotionId) { promotions.deactivate(promotionId); }
    public void deactivateForAuthor(long promotionId, String email) { promotions.deactivateForAuthor(promotionId, email); }
}
