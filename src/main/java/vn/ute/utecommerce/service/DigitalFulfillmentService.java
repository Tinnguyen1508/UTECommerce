package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ute.utecommerce.repository.DigitalFulfillmentRepository;

@Service
public class DigitalFulfillmentService {
    private final DigitalFulfillmentRepository fulfillment;
    private final NotificationService notifications;

    public DigitalFulfillmentService(DigitalFulfillmentRepository fulfillment, NotificationService notifications) {
        this.fulfillment = fulfillment;
        this.notifications = notifications;
    }

    public List<Map<String, Object>> managerQueue() { return fulfillment.managerQueue(); }
    public List<Map<String, Object>> shippers() { return fulfillment.shippers(); }
    public List<Map<String, Object>> forShipper(String email) { return fulfillment.forShipper(email); }

    @Transactional
    public void assign(long orderId, long shipperId, String managerEmail) {
        fulfillment.assign(orderId, shipperId, fulfillment.userId(managerEmail));
        String orderNo = fulfillment.orderNo(orderId);
        Long userId = fulfillment.userIdById(shipperId);
        notifications.createAndPublish(userId, "Đơn số được phân công", "Bạn có đơn hàng số mới cần xử lý: " + orderNo, "/shipper/orders");
    }

    @Transactional
    public void complete(long orderId, String shipperEmail) {
        fulfillment.complete(orderId, shipperEmail);
    }
}
