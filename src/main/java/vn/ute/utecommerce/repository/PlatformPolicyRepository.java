package vn.ute.utecommerce.repository;

import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PlatformPolicyRepository {
    private final JdbcTemplate jdbc;

    public PlatformPolicyRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public CommissionPolicy current() {
        Map<String, Integer> values = jdbc.query("select setting_key, setting_value from platform_settings", rs -> {
            java.util.Map<String, Integer> result = new java.util.HashMap<>();
            while (rs.next()) result.put(rs.getString(1), rs.getInt(2));
            return result;
        });
        return new CommissionPolicy(values.getOrDefault("author_share_percent", 70),
            values.getOrDefault("affiliate_share_percent", 10));
    }

    public void save(CommissionPolicy policy, long managerId) {
        jdbc.update("update platform_settings set setting_value = ?, updated_by = ?, updated_at = now() where setting_key = 'author_share_percent'",
            policy.authorPercent(), managerId);
        jdbc.update("update platform_settings set setting_value = ?, updated_by = ?, updated_at = now() where setting_key = 'affiliate_share_percent'",
            policy.affiliatePercent(), managerId);
    }

    public record CommissionPolicy(int authorPercent, int affiliatePercent) {
        public int platformPercent() { return 100 - authorPercent - affiliatePercent; }
    }
}
