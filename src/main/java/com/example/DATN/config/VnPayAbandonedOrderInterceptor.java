package com.example.DATN.config;

import com.example.DATN.controller.OrderController;
import com.example.DATN.dto.Cart;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Tự động hủy mọi phiên thao tác đặt hàng bị bỏ dở (cả COD lẫn VNPay, và cả trường hợp rời trang checkout)
 * khi khách hàng thoát hoặc đóng tab rồi truy cập lại bất kỳ trang nào khác trên FlareHub.
 */
@Component
public class VnPayAbandonedOrderInterceptor implements HandlerInterceptor {

    @Autowired
    private OrderService orderService;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        // Bỏ qua các request AJAX/JSON (chat polling, check voucher...) để không hủy nhầm lúc khách đang thao tác thanh toán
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

        // 1. Hủy đơn đang chờ xác nhận hoàn tất (áp dụng cho CẢ COD và VNPay)
        Object pendingCheckoutObj = session.getAttribute(OrderController.SESSION_PENDING_CHECKOUT_ORDER_ID);
        if (pendingCheckoutObj instanceof Integer pendingCheckoutOrderId) {
            session.removeAttribute(OrderController.SESSION_PENDING_CHECKOUT_ORDER_ID);
            session.removeAttribute(OrderController.SESSION_PENDING_VNPAY_ORDER_ID);
            try {
                orderService.cancelAbandonedCheckoutOrder(
                        pendingCheckoutOrderId,
                        "Tự động hủy đơn do khách thoát trang hoặc đóng tab khi chưa hoàn tất đặt hàng / thanh toán.");
            } catch (Exception ignored) {
            }
        }

        // 2. Tương thích ngược với session attribute VNPay riêng lẻ
        Object pendingVnPayObj = session.getAttribute(OrderController.SESSION_PENDING_VNPAY_ORDER_ID);
        if (pendingVnPayObj instanceof Integer pendingVnPayOrderId) {
            session.removeAttribute(OrderController.SESSION_PENDING_VNPAY_ORDER_ID);
            try {
                orderService.cancelAbandonedVnPayOrder(
                        pendingVnPayOrderId,
                        "Tự động hủy đơn do khách đóng hoặc rời khỏi trang thanh toán VNPay trước khi hoàn tất.");
            } catch (Exception ignored) {
            }
        }

        // 3. Fallback: Nếu khách đang ở trang /orders/checkout rồi chuyển sang trang khác mà sendBeacon chưa kịp chạy
        Object activeCheckoutToken = session.getAttribute(OrderController.SESSION_CHECKOUT_TOKEN);
        if (activeCheckoutToken != null) {
            session.removeAttribute(OrderController.SESSION_CHECKOUT_TOKEN);
            String savedAddr = (String) session.getAttribute(OrderController.SESSION_CHECKOUT_ADDRESS);
            String savedMethod = (String) session.getAttribute(OrderController.SESSION_CHECKOUT_METHOD);
            session.removeAttribute(OrderController.SESSION_CHECKOUT_ADDRESS);
            session.removeAttribute(OrderController.SESSION_CHECKOUT_METHOD);

            Cart fullCart = (Cart) session.getAttribute("cart");
            Object rawKeys = session.getAttribute(OrderController.SESSION_SELECTED_CART_KEYS);
            Cart cart = fullCart;
            if (fullCart != null && rawKeys instanceof java.util.List<?> list && !list.isEmpty()) {
                cart = fullCart.createSubCart(list.stream().map(Object::toString).toList());
            }
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (userRepository != null
                    && cart != null && cart.getItems() != null && !cart.getItems().isEmpty()
                    && auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                final Cart draftCart = cart;
                try {
                    userRepository.findByUsername(auth.getName()).ifPresent(user ->
                            orderService.recordAbandonedDraftOrder(
                                    user.getUserID(),
                                    draftCart,
                                    savedAddr,
                                    savedMethod != null ? savedMethod : "CASH",
                                    "Tự động hủy đơn do khách thoát khỏi trang đặt hàng trước khi hoàn tất."));
                } catch (Exception ignored) {
                }
            }
        }

        return true;
    }
}
