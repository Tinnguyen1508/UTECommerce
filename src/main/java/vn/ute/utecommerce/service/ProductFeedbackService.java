package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ute.utecommerce.repository.ProductFeedbackRepository;

@Service
public class ProductFeedbackService {
    private final ProductFeedbackRepository feedback;

    public ProductFeedbackService(ProductFeedbackRepository feedback) { this.feedback = feedback; }
    public List<Map<String, Object>> forProduct(long productId) { return feedback.forProduct(productId); }
    public boolean canReview(long productId, String email) { return feedback.canReview(productId, email); }

    @Transactional
    public void add(long productId, String email, int rating, String body, String mediaUrl) {
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("Điểm đánh giá từ 1 đến 5 sao.");
        if (body == null || body.trim().codePointCount(0, body.trim().length()) < 50)
            throw new IllegalArgumentException("Nhận xét cần có ít nhất 50 ký tự.");
        String media = mediaUrl == null ? "" : mediaUrl.trim();
        if (!media.isBlank() && (media.length() > 2000 || !media.matches("https?://[^\\s]+")))
            throw new IllegalArgumentException("Link hình ảnh/video phải bắt đầu bằng http:// hoặc https://.");
        feedback.add(productId, email, rating, body, media.isBlank() ? null : media);
    }
}
