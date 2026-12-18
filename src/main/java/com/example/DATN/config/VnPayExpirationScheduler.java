package com.example.DATN.config;

import com.example.DATN.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Quét định kỳ để tự động hủy các đơn VNPay chưa thanh toán (Payment PENDING) quá thời gian quy định
 * trong trường hợp khách hàng đóng hẳn tab/trình duyệt và không quay lại trang web.
 */
@Component
public class VnPayExpirationScheduler {

    @Autowired
    private OrderService orderService;

    @Value("${app.vnpay.abandon-timeout-minutes:3}")
    private int abandonTimeoutMinutes;

    @Scheduled(fixedDelay = 15000)
    public void autoCancelExpiredVnPayOrders() {
        try {
            orderService.cancelExpiredUnpaidVnPayOrders(abandonTimeoutMinutes);
        } catch (Exception ignored) {
        }
    }
}
