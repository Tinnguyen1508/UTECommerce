package vn.ute.utecommerce.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ute.utecommerce.repository.DigitalFulfillmentRepository;
import vn.ute.utecommerce.repository.PlatformPolicyRepository;
import vn.ute.utecommerce.repository.PlatformPolicyRepository.CommissionPolicy;

@Service
public class PlatformPolicyService {
    private final PlatformPolicyRepository policies;
    private final DigitalFulfillmentRepository users;

    public PlatformPolicyService(PlatformPolicyRepository policies, DigitalFulfillmentRepository users) {
        this.policies = policies;
        this.users = users;
    }

    public CommissionPolicy current() { return policies.current(); }

    @Transactional
    public void update(int authorPercent, int affiliatePercent, String managerEmail) {
        if (authorPercent < 0 || affiliatePercent < 0 || authorPercent > 100 || affiliatePercent > 100
                || authorPercent + affiliatePercent > 100) {
            throw new IllegalArgumentException("Tỷ lệ tác giả và affiliate phải trong 0–100% và tổng không vượt 100%.");
        }
        policies.save(new CommissionPolicy(authorPercent, affiliatePercent), users.userId(managerEmail));
    }
}
