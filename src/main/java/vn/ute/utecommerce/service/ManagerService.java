package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import vn.ute.utecommerce.repository.PlatformPolicyRepository.CommissionPolicy;

@Service
public class ManagerService {
    private final AdministrationService administration;
    private final DigitalFulfillmentService fulfillment;
    private final PlatformPolicyService policy;
    private final PromotionService promotions;

    public ManagerService(AdministrationService administration, DigitalFulfillmentService fulfillment,
                          PlatformPolicyService policy, PromotionService promotions) {
        this.administration = administration;
        this.fulfillment = fulfillment;
        this.policy = policy;
        this.promotions = promotions;
    }

    public List<Map<String, Object>> users(String query) { return administration.users(query); }
    public List<Map<String, Object>> products(String query) { return administration.products(query); }
    public List<Map<String, Object>> categories() { return administration.categories(); }
    public List<Map<String, Object>> fulfillmentQueue() { return fulfillment.managerQueue(); }
    public List<Map<String, Object>> shippers() { return fulfillment.shippers(); }
    public CommissionPolicy commissionPolicy() { return policy.current(); }
    public List<Map<String, Object>> promotions() { return promotions.list(); }
    public List<Map<String, Object>> promotionProducts() { return promotions.productOptions(); }
    public void changeCommission(int authorPercent, int affiliatePercent, String managerEmail) {
        policy.update(authorPercent, affiliatePercent, managerEmail);
    }
    public void createPromotion(long productId, String name, int percent, java.time.OffsetDateTime startsAt,
                                java.time.OffsetDateTime endsAt, String managerEmail) {
        promotions.create(productId, name, percent, startsAt, endsAt, managerEmail);
    }
    public void deactivatePromotion(long promotionId) { promotions.deactivate(promotionId); }
    public void assignDigitalOrder(long orderId, long shipperId, String managerEmail) {
        fulfillment.assign(orderId, shipperId, managerEmail);
    }
    public void setAccountLocked(long userId, boolean locked, String managerEmail) {
        administration.setLocked(userId, locked, managerEmail);
    }
    public void removeProduct(long productId, String managerEmail) {
        administration.archive(productId, managerEmail);
    }
    public void saveCategory(Long id, String name, String slug) { administration.saveCategory(id, name, slug); }
    public void setCategoryActive(long id, boolean active) { administration.setCategoryActive(id, active); }
}
