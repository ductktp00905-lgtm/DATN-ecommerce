package com.example.DATN.controller.admin;

import com.example.DATN.entity.InstallationBooking;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductReview;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.TradeInRequest;
import com.example.DATN.entity.User;
import com.example.DATN.entity.WarrantyRequest;
import com.example.DATN.repository.InstallationBookingRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.TradeInRequestRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WarrantyRequestRepository;
import com.example.DATN.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Endpoint thông báo chéo toàn trang quản trị (Admin & STAFF).
 * Hoạt động trên mọi chức năng quản trị để báo ngay khi khách đặt hàng, hủy đơn,
 * xác nhận / báo chưa nhận hàng, gửi đánh giá mới hoặc nhắn tin hỗ trợ mới.
 */
@RestController
@RequestMapping("/admin/live-notifications")
public class AdminLiveNotificationController {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductReviewRepository reviewRepository;

    @Autowired
    private SupportMessageRepository supportMessageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private ProductRepository productRepository;

    @Autowired(required = false)
    private WarrantyRequestRepository warrantyRequestRepository;

    @Autowired(required = false)
    private InstallationBookingRepository installationBookingRepository;

    @Autowired(required = false)
    private TradeInRequestRepository tradeInRequestRepository;

    private String customerDisplay(Order o) {
        if (o == null || o.getUser() == null) return "Khách hàng";
        User u = o.getUser();
        return (u.getFullName() != null && !u.getFullName().isBlank()) ? u.getFullName() : u.getUsername();
    }

    @GetMapping
    public Map<String, Object> pollNotifications(Principal principal) {
        Map<String, Object> res = new LinkedHashMap<>();

        // 1. Đơn hàng (chỉ tính các đơn đã được khách xác nhận đặt hàng)
        List<Order> visibleOrders = orderService.getAllPrioritized().stream()
                .filter(Order::isVisibleInAdmin)
                .toList();

        Order latestOrder = visibleOrders.stream()
                .filter(o -> o.getOrderID() != null)
                .max(Comparator.comparingInt(Order::getOrderID))
                .orElse(null);

        long pendingConfirmCount = visibleOrders.stream()
                .filter(o -> "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus()))
                .count();

        Order latestNotReceived = visibleOrders.stream()
                .filter(o -> "NOT_RECEIVED".equalsIgnoreCase(o.getDeliveryConfirmationStatus()))
                .max(Comparator.comparing(Order::getDeliveryConfirmedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparingInt(o -> o.getOrderID() != null ? o.getOrderID() : 0))
                .orElse(null);

        Order latestReceived = visibleOrders.stream()
                .filter(o -> "RECEIVED".equalsIgnoreCase(o.getDeliveryConfirmationStatus()))
                .max(Comparator.comparing(Order::getDeliveryConfirmedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparingInt(o -> o.getOrderID() != null ? o.getOrderID() : 0))
                .orElse(null);

        long cancelledCount = visibleOrders.stream()
                .filter(o -> "CANCELLED".equalsIgnoreCase(o.getStatus()))
                .count();
        Order latestCancelled = visibleOrders.stream()
                .filter(o -> "CANCELLED".equalsIgnoreCase(o.getStatus()) && o.getOrderID() != null)
                .max(Comparator.comparingInt(Order::getOrderID))
                .orElse(null);

        long pendingVatCount = visibleOrders.stream()
                .filter(o -> o.hasVatInvoiceRequest() && !o.isVatInvoiceIssued() && !"CANCELLED".equalsIgnoreCase(o.getStatus()))
                .count();
        Order latestVatOrder = visibleOrders.stream()
                .filter(o -> o.hasVatInvoiceRequest() && !"CANCELLED".equalsIgnoreCase(o.getStatus()) && o.getOrderID() != null)
                .max(Comparator.comparingInt(Order::getOrderID))
                .orElse(null);

        res.put("pendingConfirmationCount", pendingConfirmCount);
        res.put("latestOrderId", latestOrder != null ? latestOrder.getOrderID() : 0);
        res.put("latestOrderCustomer", latestOrder != null ? customerDisplay(latestOrder) : "");
        res.put("latestOrderHasVat", latestOrder != null && latestOrder.hasVatInvoiceRequest());
        res.put("pendingVatCount", pendingVatCount);
        res.put("latestVatOrderId", latestVatOrder != null ? latestVatOrder.getOrderID() : 0);
        res.put("latestVatCustomer", latestVatOrder != null ? customerDisplay(latestVatOrder) : "");
        res.put("latestVatCompany", latestVatOrder != null && latestVatOrder.getVatCompanyName() != null ? latestVatOrder.getVatCompanyName() : "");
        res.put("latestVatTaxCode", latestVatOrder != null && latestVatOrder.getVatTaxCode() != null ? latestVatOrder.getVatTaxCode() : "");
        res.put("latestVatKey", latestVatOrder != null
                ? (latestVatOrder.getOrderID() + ":" + latestVatOrder.getVatTaxCode() + ":" + String.valueOf(latestVatOrder.getVatStatus())) : "");
        res.put("latestNotReceivedKey", latestNotReceived != null
                ? latestNotReceived.getOrderID() + ":" + String.valueOf(latestNotReceived.getDeliveryConfirmedAt()) : "");
        res.put("latestNotReceivedOrderId", latestNotReceived != null ? latestNotReceived.getOrderID() : 0);
        res.put("latestNotReceivedCustomer", latestNotReceived != null ? customerDisplay(latestNotReceived) : "");
        res.put("latestReceivedKey", latestReceived != null
                ? latestReceived.getOrderID() + ":" + String.valueOf(latestReceived.getDeliveryConfirmedAt()) : "");
        res.put("latestReceivedOrderId", latestReceived != null ? latestReceived.getOrderID() : 0);
        res.put("latestReceivedCustomer", latestReceived != null ? customerDisplay(latestReceived) : "");
        res.put("cancelledCount", cancelledCount);
        res.put("latestCancelledOrderId", latestCancelled != null ? latestCancelled.getOrderID() : 0);
        res.put("latestCancelledCustomer", latestCancelled != null ? customerDisplay(latestCancelled) : "");

        // 2. Đánh giá sản phẩm mới nhất
        List<ProductReview> reviews = reviewRepository.findAllByOrderByCreatedDateDesc();
        ProductReview latestReview = reviews.isEmpty() ? null : reviews.get(0);
        res.put("totalReviews", reviews.size());
        res.put("latestReviewId", latestReview != null && latestReview.getReviewID() != null ? latestReview.getReviewID() : 0);
        res.put("latestReviewRating", latestReview != null && latestReview.getRating() != null ? latestReview.getRating() : 0);
        res.put("latestReviewUser", latestReview != null && latestReview.getUser() != null
                ? (latestReview.getUser().getFullName() != null && !latestReview.getUser().getFullName().isBlank()
                ? latestReview.getUser().getFullName() : latestReview.getUser().getUsername()) : "");
        res.put("latestReviewProduct", latestReview != null && latestReview.getProduct() != null
                ? latestReview.getProduct().getName() : "");

        // 3. Tin nhắn hỗ trợ mới nhất từ khách hàng (STAFF chỉ nhận thông báo hội thoại được phân công)
        User actor = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        boolean isAdmin = actor != null && "ADMIN".equalsIgnoreCase(actor.getRole());
        Optional<SupportMessage> latestCustMsg = isAdmin
                ? supportMessageRepository.findFirstBySenderTypeOrderByMessageIDDesc("CUSTOMER")
                : (actor != null
                ? supportMessageRepository.findFirstBySenderTypeAndTicket_AssignedStaff_UserIDOrderByMessageIDDesc("CUSTOMER", actor.getUserID())
                : Optional.empty());

        if (latestCustMsg.isPresent()) {
            SupportMessage m = latestCustMsg.get();
            String preview = m.getContent() != null ? m.getContent().trim() : "";
            if (preview.length() > 70) {
                preview = preview.substring(0, 67) + "...";
            }
            res.put("latestCustomerMsgId", m.getMessageID() != null ? m.getMessageID() : 0);
            res.put("latestCustomerMsgTicketId", m.getTicket() != null && m.getTicket().getTicketID() != null ? m.getTicket().getTicketID() : 0);
            res.put("latestCustomerMsgSender", m.getSenderName() != null ? m.getSenderName() : "Khách hàng");
            res.put("latestCustomerMsgPreview", preview);
        } else {
            res.put("latestCustomerMsgId", 0);
            res.put("latestCustomerMsgTicketId", 0);
            res.put("latestCustomerMsgSender", "");
            res.put("latestCustomerMsgPreview", "");
        }

        // 4. Cảnh báo tồn kho (sản phẩm / biến thể sắp hết <= 5 hoặc hết hàng)
        long lowStockAlertCount = 0;
        long outOfStockAlertCount = 0;
        if (productRepository != null) {
            for (Product p : productRepository.findAll()) {
                if (Boolean.FALSE.equals(p.getIsActive())) continue;
                if (p.getVariants() != null && !p.getVariants().isEmpty()) {
                    for (ProductVariant v : p.getVariants()) {
                        int s = v.getStock() != null ? v.getStock() : 0;
                        if (s <= 0) {
                            outOfStockAlertCount++;
                            lowStockAlertCount++;
                        } else if (s <= 5) {
                            lowStockAlertCount++;
                        }
                    }
                } else {
                    int s = p.getStock() != null ? p.getStock() : 0;
                    if (s <= 0) {
                        outOfStockAlertCount++;
                        lowStockAlertCount++;
                    } else if (s <= 5) {
                        lowStockAlertCount++;
                    }
                }
            }
        }
        res.put("lowStockAlertCount", lowStockAlertCount);
        res.put("outOfStockAlertCount", outOfStockAlertCount);

        // 5. Yêu cầu bảo hành điện tử & Đổi mới 1-1 mới nhất
        long pendingWarrantyCount = 0;
        int latestWarrantyId = 0;
        String latestWarrantyCustomer = "";
        String latestWarrantyProduct = "";
        String latestWarrantyType = "";
        if (warrantyRequestRepository != null) {
            List<WarrantyRequest> allWarranties = warrantyRequestRepository.findAllByOrderByCreatedAtDesc();
            pendingWarrantyCount = allWarranties.stream()
                    .filter(w -> "PENDING".equalsIgnoreCase(w.getStatus()))
                    .count();
            if (!allWarranties.isEmpty()) {
                WarrantyRequest latestW = allWarranties.get(0);
                latestWarrantyId = latestW.getWarrantyID() != null ? latestW.getWarrantyID() : 0;
                latestWarrantyCustomer = latestW.getCustomerName() != null ? latestW.getCustomerName() : "Khách hàng";
                latestWarrantyProduct = latestW.getProduct() != null && latestW.getProduct().getName() != null
                        ? latestW.getProduct().getName() : "Sản phẩm";
                latestWarrantyType = latestW.getRequestTypeLabel();
            }
        }
        res.put("pendingWarrantyCount", pendingWarrantyCount);
        res.put("latestWarrantyId", latestWarrantyId);
        res.put("latestWarrantyCustomer", latestWarrantyCustomer);
        res.put("latestWarrantyProduct", latestWarrantyProduct);
        res.put("latestWarrantyType", latestWarrantyType);

        // 6. Người dùng mới đăng ký tài khoản (tự động báo cho Admin trên mọi trang quản trị)
        int totalUsers = 0;
        int latestUserId = 0;
        String latestUserName = "";
        String latestUserUsername = "";
        if (userRepository != null) {
            List<User> allUsers = userRepository.findAll();
            if (allUsers != null) {
                totalUsers = allUsers.size();
                User newestUser = allUsers.stream()
                        .filter(u -> u.getUserID() != null)
                        .max(Comparator.comparingInt(User::getUserID))
                        .orElse(null);
                if (newestUser != null) {
                    latestUserId = newestUser.getUserID();
                    latestUserUsername = newestUser.getUsername() != null ? newestUser.getUsername() : "";
                    latestUserName = (newestUser.getFullName() != null && !newestUser.getFullName().isBlank())
                            ? newestUser.getFullName() : latestUserUsername;
                }
            }
        }
        res.put("totalUsers", totalUsers);
        res.put("latestUserId", latestUserId);
        res.put("latestUserName", latestUserName);
        res.put("latestUserUsername", latestUserUsername);

        // 7. Lịch đặt Lắp đặt & Bảo trì tận nhà mới nhất
        long pendingInstallCount = 0;
        int latestInstallId = 0;
        String latestInstallCustomer = "";
        String latestInstallService = "";
        if (installationBookingRepository != null) {
            List<InstallationBooking> allInstalls = installationBookingRepository.findAllByOrderByCreatedAtDesc();
            pendingInstallCount = allInstalls.stream()
                    .filter(b -> "PENDING".equalsIgnoreCase(b.getStatus()))
                    .count();
            if (!allInstalls.isEmpty()) {
                InstallationBooking b = allInstalls.get(0);
                latestInstallId = b.getBookingID() != null ? b.getBookingID() : 0;
                latestInstallCustomer = b.getCustomerName() != null ? b.getCustomerName() : "Khách hàng";
                latestInstallService = b.getServiceTypeLabel();
            }
        }
        res.put("pendingInstallCount", pendingInstallCount);
        res.put("latestInstallId", latestInstallId);
        res.put("latestInstallCustomer", latestInstallCustomer);
        res.put("latestInstallService", latestInstallService);

        // 8. Hồ sơ Thu cũ đổi mới mới nhất
        long pendingTradeInCount = 0;
        int latestTradeInId = 0;
        String latestTradeInCustomer = "";
        String latestTradeInDevice = "";
        if (tradeInRequestRepository != null) {
            List<TradeInRequest> allTradeIns = tradeInRequestRepository.findAllByOrderByCreatedAtDesc();
            pendingTradeInCount = allTradeIns.stream()
                    .filter(t -> "PENDING".equalsIgnoreCase(t.getStatus()))
                    .count();
            if (!allTradeIns.isEmpty()) {
                TradeInRequest t = allTradeIns.get(0);
                latestTradeInId = t.getTradeInID() != null ? t.getTradeInID() : 0;
                latestTradeInCustomer = t.getCustomerName() != null ? t.getCustomerName() : "Khách hàng";
                latestTradeInDevice = t.getOldDeviceName() != null ? t.getOldDeviceName() : "Thiết bị cũ";
            }
        }
        res.put("pendingTradeInCount", pendingTradeInCount);
        res.put("latestTradeInId", latestTradeInId);
        res.put("latestTradeInCustomer", latestTradeInCustomer);
        res.put("latestTradeInDevice", latestTradeInDevice);

        return res;
    }
}
