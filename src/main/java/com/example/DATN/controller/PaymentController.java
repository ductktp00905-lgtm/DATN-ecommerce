package com.example.DATN.controller;

import com.example.DATN.entity.Order;
import com.example.DATN.entity.Payment;
import com.example.DATN.exception.ResourceNotFoundException;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.service.OrderService;
import com.example.DATN.service.VnPayService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/payment")
/**
 * Controller xử lý callback và IPN từ các cổng thanh toán trực tuyến VNPay và MoMo.
 * @author Tuấn Anh
 */
public class PaymentController {

    @Autowired
    private VnPayService vnPayService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private PaymentRepository paymentRepository;

    @GetMapping("/vnpay-return")
    public String vnpayReturn(HttpServletRequest request, Authentication authentication, Model model) {
        Map<String, String> params = new HashMap<>();
        request.getParameterMap().forEach((k, v) -> params.put(k, v[0]));

        if (!vnPayService.verify(params)) {
            return result(model, false, "Chá»¯ kĂ½ khĂ´ng há»£p lá»‡, giao dá»‹ch bá»‹ tá»« chá»‘i", null);
        }

        Order order;
        try {
            Integer orderId = Integer.valueOf(params.get("vnp_TxnRef").split("T")[0]);
            order = orderService.getById(orderId);
        } catch (ResourceNotFoundException | NumberFormatException | NullPointerException e) {
            return result(model, false, "KhĂ´ng tĂ¬m tháº¥y Ä‘Æ¡n hĂ ng", null);
        }

        // ÄÆ¡n pháº£i thuá»™c vá» ngÆ°á»i Ä‘ang Ä‘Äƒng nháº­p
        if (order.getUser() == null || !order.getUser().getUsername().equals(authentication.getName())) {
            return result(model, false, "ÄÆ¡n hĂ ng khĂ´ng thuá»™c tĂ i khoáº£n cá»§a báº¡n", null);
        }

        // Sá»‘ tiá»n VNPay tráº£ vá» pháº£i khá»›p tá»•ng tiá»n Ä‘Æ¡n
        long expected = order.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValue();
        long paidAmount;
        try {
            paidAmount = Long.parseLong(params.get("vnp_Amount"));
        } catch (NumberFormatException e) {
            return result(model, false, "Sá»‘ tiá»n giao dá»‹ch khĂ´ng há»£p lá»‡", order.getOrderID());
        }
        if (paidAmount != expected) {
            return result(model, false, "Sá»‘ tiá»n thanh toĂ¡n khĂ´ng khá»›p vá»›i Ä‘Æ¡n hĂ ng", order.getOrderID());
        }

        boolean paid = "00".equals(params.get("vnp_ResponseCode"))
                && "00".equals(params.get("vnp_TransactionStatus"));

        Payment payment = paymentRepository.findByOrder_OrderID(order.getOrderID());
        if (payment != null && "PENDING".equals(payment.getStatus())) {
            if (paid) {
                orderService.markPaymentSuccess(order.getOrderID(), params.get("vnp_TransactionNo"));
            } else {
                orderService.updateStatus(order.getOrderID(), "CANCELLED"); // hoĂ n kho + hoĂ n voucher
            }
        } else if (payment != null && "SUCCESS".equals(payment.getStatus())) {
            paid = true; // ngÆ°á»i dĂ¹ng táº£i láº¡i trang káº¿t quáº£
        }

        return result(model, paid,
                paid ? "Thanh toĂ¡n thĂ nh cĂ´ng. Cáº£m Æ¡n báº¡n Ä‘Ă£ mua hĂ ng!"
                     : "Thanh toĂ¡n khĂ´ng thĂ nh cĂ´ng, Ä‘Æ¡n hĂ ng Ä‘Ă£ Ä‘Æ°á»£c há»§y.",
                order.getOrderID());
    }

    private String result(Model model, boolean success, String message, Integer orderId) {
        model.addAttribute("success", success);
        model.addAttribute("message", message);
        model.addAttribute("orderId", orderId);
        return "order/payment-result";
    }
}
