package com.example.DATN.controller;

import com.example.DATN.entity.InstallationBooking;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.RestockSubscription;
import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.TradeInRequest;
import com.example.DATN.entity.User;
import com.example.DATN.entity.WarrantyRequest;
import com.example.DATN.repository.InstallationBookingRepository;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.RestockSubscriptionRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.repository.TradeInRequestRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WarrantyRequestRepository;
import com.example.DATN.service.OrderService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Endpoint thông báo chéo toàn trang cho Khách hàng.
 * Dù khách đang ở trang chủ, sản phẩm, giỏ hàng hay bất kỳ trang nào khác,
 * sẽ nhận thông báo ngay khi Admin/STAFF xác nhận đơn, giao hàng, hoàn tất, hủy đơn,
 * phản hồi tin nhắn hỗ trợ hoặc cập nhật đánh giá.
 */
@RestController
@RequestMapping("/api/customer/live-notifications")
public class CustomerLiveNotificationController {

    @Autowired
    private OrderService orderService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SupportTicketRepository supportTicketRepository;

    @Autowired
    private SupportMessageRepository supportMessageRepository;

    @Autowired(required = false)
    private ProductReviewRepository reviewRepository;

    @Autowired(required = false)
    private WarrantyRequestRepository warrantyRequestRepository;

    @Autowired(required = false)
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Autowired(required = false)
    private RestockSubscriptionRepository restockSubscriptionRepository;

    @Autowired(required = false)
    private InstallationBookingRepository installationBookingRepository;

    @Autowired(required = false)
    private TradeInRequestRepository tradeInRequestRepository;

    @GetMapping
    public Map<String, Object> pollCustomerNotifications(Authentication auth, HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        User customer = null;
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            customer = userRepository.findByUsername(auth.getName()).orElse(null);
        }

        // 1. Trạng thái đơn hàng của khách hàng
        Map<String, String> orderStatuses = new LinkedHashMap<>();
        int pendingDeliveryConfirmCount = 0;
        if (customer != null) {
            List<Order> orders = orderService.getOrdersByUser(customer.getUserID());
            for (Order o : orders) {
                if (o.getOrderID() != null && o.getStatus() != null) {
                    orderStatuses.put(String.valueOf(o.getOrderID()), o.getStatus());
                }
                if ("COMPLETED".equalsIgnoreCase(o.getStatus())
                        && (o.getDeliveryConfirmationStatus() == null
                        || "PENDING_CONFIRM".equalsIgnoreCase(o.getDeliveryConfirmationStatus()))) {
                    pendingDeliveryConfirmCount++;
                }
            }
        }
        res.put("authenticated", customer != null);
        res.put("orderStatuses", orderStatuses);
        res.put("pendingDeliveryConfirmCount", pendingDeliveryConfirmCount);

        // 2. Tin nhắn phản hồi mới nhất từ Admin / Nhân viên hỗ trợ trong hội thoại của khách
        Optional<SupportTicket> ticketOpt = Optional.empty();
        if (customer != null) {
            ticketOpt = supportTicketRepository.findFirstByCustomer_UserIDOrderByUpdatedAtDesc(customer.getUserID());
        } else if (session != null) {
            ticketOpt = supportTicketRepository.findFirstBySessionKeyOrderByUpdatedAtDesc("GUEST_" + session.getId());
        }

        if (ticketOpt.isPresent()) {
            SupportTicket ticket = ticketOpt.get();
            Optional<SupportMessage> latestStaffMsg = supportMessageRepository
                    .findFirstByTicket_TicketIDAndSenderTypeInOrderByMessageIDDesc(
                            ticket.getTicketID(), List.of("ADMIN", "STAFF"));
            if (latestStaffMsg.isPresent()) {
                SupportMessage m = latestStaffMsg.get();
                String preview = m.getContent() != null ? m.getContent().trim() : "";
                if (preview.length() > 75) {
                    preview = preview.substring(0, 72) + "...";
                }
                res.put("latestStaffMsgId", m.getMessageID() != null ? m.getMessageID() : 0);
                res.put("latestStaffMsgSender", m.getSenderName() != null ? m.getSenderName() : "Nhân viên FlareHub");
                res.put("latestStaffMsgPreview", preview);
                res.put("latestStaffMsgTicketId", ticket.getTicketID());
            } else {
                res.put("latestStaffMsgId", 0);
                res.put("latestStaffMsgSender", "");
                res.put("latestStaffMsgPreview", "");
                res.put("latestStaffMsgTicketId", ticket.getTicketID());
            }
        } else {
            res.put("latestStaffMsgId", 0);
            res.put("latestStaffMsgSender", "");
            res.put("latestStaffMsgPreview", "");
            res.put("latestStaffMsgTicketId", 0);
        }

        // 3. Số lượng đánh giá của khách (phát hiện nếu Admin vừa gỡ đánh giá)
        long myReviewCount = 0;
        if (customer != null && reviewRepository != null) {
            final Integer uid = customer.getUserID();
            myReviewCount = reviewRepository.findAll().stream()
                    .filter(r -> r.getUser() != null && uid.equals(r.getUser().getUserID()))
                    .count();
        }
        res.put("myReviewCount", myReviewCount);

        // 4. Trạng thái phiếu bảo hành điện tử của khách
        Map<String, String> warrantyStatuses = new LinkedHashMap<>();
        if (customer != null && warrantyRequestRepository != null) {
            for (WarrantyRequest wr : warrantyRequestRepository.findByUser_UserIDOrderByCreatedAtDesc(customer.getUserID())) {
                if (wr.getWarrantyID() != null && wr.getStatus() != null) {
                    warrantyStatuses.put(String.valueOf(wr.getWarrantyID()), wr.getStatus());
                }
            }
        }
        res.put("warrantyStatuses", warrantyStatuses);

        // 5. Thao tác tự động mới nhất của AI Agent trên đơn hàng của khách hàng này
        int latestAgentHistoryId = 0;
        int latestAgentOrderId = 0;
        String latestAgentAction = "";
        if (customer != null && orderStatusHistoryRepository != null) {
            var latestAgent = orderStatusHistoryRepository.findFirstByUpdatedByContainingOrderByHistoryIdDesc("AI Agent");
            if (latestAgent.isPresent()) {
                OrderStatusHistory h = latestAgent.get();
                Order ho = h.getOrder();
                boolean belongs = ho != null && ((ho.getUser() != null && customer.getUserID().equals(ho.getUser().getUserID()))
                        || (ho.getOrderedByUser() != null && customer.getUserID().equals(ho.getOrderedByUser().getUserID())));
                if (belongs) {
                    latestAgentHistoryId = h.getHistoryId() != null ? h.getHistoryId() : 0;
                    latestAgentOrderId = ho.getOrderID() != null ? ho.getOrderID() : 0;
                    latestAgentAction = h.getActionTitle() != null ? h.getActionTitle() : "AI Agent tự động xử lý đơn hàng";
                }
            }
        }
        res.put("latestAgentHistoryId", latestAgentHistoryId);
        res.put("latestAgentOrderId", latestAgentOrderId);
        res.put("latestAgentAction", latestAgentAction);

        // 6. Thông báo sản phẩm khách đăng ký chờ vừa có hàng trở lại (Back-in-Stock)
        int latestRestockSubId = 0;
        int latestRestockProductId = 0;
        String latestRestockProductName = "";
        if (customer != null && restockSubscriptionRepository != null) {
            List<RestockSubscription> notifiedSubs = restockSubscriptionRepository
                    .findByUser_UserIDAndNotifiedTrueOrderByNotifiedAtDesc(customer.getUserID());
            if (!notifiedSubs.isEmpty()) {
                RestockSubscription s = notifiedSubs.get(0);
                latestRestockSubId = s.getSubscriptionID() != null ? s.getSubscriptionID() : 0;
                latestRestockProductId = s.getProduct() != null && s.getProduct().getProductID() != null ? s.getProduct().getProductID() : 0;
                latestRestockProductName = (s.getProduct() != null && s.getProduct().getName() != null ? s.getProduct().getName() : "Sản phẩm")
                        + (s.getVariantName() != null && !s.getVariantName().isBlank() ? (" (" + s.getVariantName() + ")") : "");
            }
        }
        res.put("latestRestockSubId", latestRestockSubId);
        res.put("latestRestockProductId", latestRestockProductId);
        res.put("latestRestockProductName", latestRestockProductName);

        // 7. Trạng thái lịch lắp đặt / bảo trì của khách
        Map<String, String> installStatuses = new LinkedHashMap<>();
        if (customer != null && installationBookingRepository != null) {
            for (InstallationBooking b : installationBookingRepository.findByUser_UserIDOrderByCreatedAtDesc(customer.getUserID())) {
                if (b.getBookingID() != null && b.getStatus() != null) {
                    installStatuses.put(String.valueOf(b.getBookingID()), b.getStatus());
                }
            }
        }
        res.put("installationStatuses", installStatuses);
        res.put("installStatuses", installStatuses);

        // 8. Trạng thái hồ sơ Thu cũ đổi mới & Mã trợ giá của khách
        Map<String, String> tradeInStatuses = new LinkedHashMap<>();
        if (customer != null && tradeInRequestRepository != null) {
            for (TradeInRequest t : tradeInRequestRepository.findByUser_UserIDOrderByCreatedAtDesc(customer.getUserID())) {
                if (t.getTradeInID() != null && t.getStatus() != null) {
                    tradeInStatuses.put(String.valueOf(t.getTradeInID()),
                            t.getStatus() + "|" + (t.getGeneratedVoucherCode() != null ? t.getGeneratedVoucherCode() : ""));
                }
            }
        }
        res.put("tradeInStatuses", tradeInStatuses);

        // 9. Điểm tích lũy VIP F-Member hiện tại (để thanh header tự cập nhật không cần F5)
        res.put("memberLoyaltyPoints", customer != null ? customer.getSafeLoyaltyPoints() : 0);

        return res;
    }
}
