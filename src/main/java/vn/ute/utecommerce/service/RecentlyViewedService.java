package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ute.utecommerce.repository.RecentlyViewedRepository;

@Service
public class RecentlyViewedService {
    private final RecentlyViewedRepository views;

    public RecentlyViewedService(RecentlyViewedRepository views) { this.views = views; }

    @Transactional
    public void record(String email, long productId) { views.record(views.userId(email), productId); }

    public List<Map<String, Object>> list(String email) { return views.list(email); }
}
