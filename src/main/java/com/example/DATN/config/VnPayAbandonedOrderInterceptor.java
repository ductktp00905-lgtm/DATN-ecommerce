package com.example.DATN.config;

import com.example.DATN.controller.OrderController;
import com.example.DATN.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Khi khách hàng chọn thanh toán VNPay và chuyển sang cổng VNPay nhưng lại đóng/rời tab thanh toán
 * rồi quay lại bất kỳ trang web nào của FlareHub mà không đi qua /payment/vnpay-return,
 * interceptor này tự động hủy ngay đơn VNPay chưa thanh toán đó (hoàn kho & voucher).
 */
@Component
public class VnPayAbandonedOrderInterceptor implements HandlerInterceptor {

    @Autowired
    private OrderService orderService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        // Bỏ qua các request AJAX/JSON (chat polling, check voucher...) để không hủy nhầm lúc khách đang nhập thẻ VNPay ở tab khác
        String requestedWith = request.getHeader("X-Requested-With");
        if ("XMLHttpRequest".equalsIgnoreCase(requestedWith)) {
            return true;
        }
        String accept = request.getHeader("Accept");
        if (accept != null && !accept.contains("text/html") && !accept.contains("*/*")) {
            return true;
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            return true;
        }
        Object pendingObj = session.getAttribute(OrderController.SESSION_PENDING_VNPAY_ORDER_ID);
        if (pendingObj instanceof Integer pendingOrderId) {
            session.removeAttribute(OrderController.SESSION_PENDING_VNPAY_ORDER_ID);
            try {
                orderService.cancelAbandonedVnPayOrder(
                        pendingOrderId,
                        "Tự động hủy đơn do khách đóng hoặc rời khỏi trang thanh toán VNPay trước khi hoàn tất.");
            } catch (Exception ignored) {
            }
        }
        return true;
    }
}
