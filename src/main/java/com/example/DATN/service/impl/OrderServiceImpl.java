package com.example.DATN.service.impl;

import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.entity.*;
import com.example.DATN.exception.ResourceNotFoundException;
import com.example.DATN.repository.FlashSaleRepository;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.VoucherRepository;
import com.example.DATN.service.LoyaltyPointService;
import com.example.DATN.service.OrderService;
import com.example.DATN.service.ProductService;
import com.example.DATN.service.VoucherService;
import com.example.DATN.util.InvoiceHelper;
import com.example.DATN.util.ShippingFeeHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrderServiceImpl implements OrderService {

    private static final List<String> ACTIVE_STATUSES = List.of("PENDING_CONFIRMATION", "PENDING", "SHIPPING");

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private VoucherService voucherService;

    @Autowired
    private VoucherRepository voucherRepository;

    @Autowired
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Autowired(required = false)
    private StoreSettingRepository storeSettingRepository;

    @Autowired(required = false)
    private LoyaltyPointService loyaltyPointService;

    @Autowired(required = false)
    private FlashSaleRepository flashSaleRepository;

    private void incrementFlashSaleSlotsForOrder(Order order) {
        if (flashSaleRepository == null || order == null || order.getOrderDetails() == null) return;
        for (OrderDetail od : order.getOrderDetails()) {
            if (od.getProduct() == null || od.getProduct().getProductID() == null) continue;
            int qty = od.getQuantity() != null ? Math.max(1, od.getQuantity()) : 1;
            flashSaleRepository.findByProduct_ProductIDAndActiveTrue(od.getProduct().getProductID()).stream()
                    .filter(FlashSale::isCurrentlyRunning)
                    .findFirst()
                    .ifPresent(fs -> {
                        int cur = fs.getSoldSlots() != null ? fs.getSoldSlots() : 0;
                        int lim = fs.getSlotLimit() != null ? fs.getSlotLimit() : 0;
                        int next = lim > 0 ? Math.min(lim, cur + qty) : (cur + qty);
                        fs.setSoldSlots(next);
                        flashSaleRepository.save(fs);
                    });
        }
    }

    @Override
    @Transactional
    public Order checkout(Integer userId, Cart cart, String shippingAddress, String paymentMethod, String voucherCode) {
        return checkout(userId, cart, shippingAddress, paymentMethod, voucherCode, null, false, null, null, null);
    }

    @Override
    @Transactional
    public Order checkout(Integer userId, Cart cart, String shippingAddress, String paymentMethod, String voucherCode,
                          boolean orderBehalf, String behalfCustomerIdentifier,
                          String behalfRecipientName, String behalfRecipientPhone) {
        return checkout(userId, cart, shippingAddress, paymentMethod, voucherCode, null,
                orderBehalf, behalfCustomerIdentifier, behalfRecipientName, behalfRecipientPhone);
    }

    @Override
    @Transactional
    public Order checkout(Integer userId, Cart cart, String shippingAddress, String paymentMethod,
                          String voucherCode, String freeShipVoucherCode,
                          boolean orderBehalf, String behalfCustomerIdentifier,
                          String behalfRecipientName, String behalfRecipientPhone) {
        if (cart == null || cart.getItems().isEmpty()) {
            throw new IllegalStateException("Giỏ hàng đang trống");
        }
        if (shippingAddress == null || shippingAddress.trim().isEmpty()) {
            throw new IllegalStateException("Vui lòng nhập địa chỉ nhận hàng");
        }
        User placingUser = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        User ownerUser = placingUser;
        User orderedByUser = null;
        String behalfInfo = null;

        if (orderBehalf) {
            orderedByUser = placingUser;
            String ident = behalfCustomerIdentifier != null ? behalfCustomerIdentifier.trim() : "";
            if (!ident.isEmpty()) {
                User targetCustomer = userRepository.findByUsername(ident)
                        .or(() -> userRepository.findByEmail(ident))
                        .or(() -> userRepository.findByPhone(ident))
                        .orElseThrow(() -> new IllegalStateException("Không tìm thấy tài khoản khách hàng được đặt hộ với thông tin: " + ident));
                if (targetCustomer.getUserID().equals(placingUser.getUserID())) {
                    throw new IllegalStateException("Vui lòng chọn tài khoản khách hàng khác để đặt hàng hộ");
                }
                ownerUser = targetCustomer;
                behalfInfo = displayName(targetCustomer)
                        + (targetCustomer.getPhone() != null && !targetCustomer.getPhone().isBlank() ? " - " + targetCustomer.getPhone() : "");
            } else {
                String rName = behalfRecipientName != null ? behalfRecipientName.trim() : "";
                String rPhone = behalfRecipientPhone != null ? behalfRecipientPhone.trim() : "";
                if (rName.isEmpty() || rPhone.isEmpty()) {
                    throw new IllegalStateException("Vui lòng nhập tên đăng nhập/email/SĐT tài khoản khách được đặt hộ hoặc nhập đầy đủ họ tên & SĐT người nhận hộ");
                }
                behalfInfo = rName + " - " + rPhone;
            }
        }

        Order order = new Order();
        order.setUser(ownerUser);
        order.setOrderedByUser(orderedByUser);
        order.setBehalfRecipientInfo(behalfInfo);
        order.setShippingAddress(shippingAddress.trim());
        order.setStatus("PENDING_CONFIRMATION");
        order.setCheckoutConfirmed(false);
        LocalDateTime now = LocalDateTime.now();
        order.setOrderDate(now);
        order.setStatusUpdatedAt(now);

        List<OrderDetail> details = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (CartItem item : cart.getItems().values()) {
            Product product = productService.getById(item.getProductId());
            if (item.getVariantId() != null) {
                productService.reduceStock(product.getProductID(), item.getVariantId(), item.getQuantity());
            } else {
                productService.reduceStock(product.getProductID(), item.getQuantity());
            }

            OrderDetail detail = new OrderDetail();
            detail.setOrder(order);
            detail.setProduct(product);
            detail.setVariantID(item.getVariantId());
            detail.setVariantInfo(item.getVariantName());
            detail.setQuantity(item.getQuantity());
            detail.setPrice(item.getPrice() != null ? item.getPrice() : product.getPrice());
            details.add(detail);

            total = total.add(detail.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }

        // Tính phí vận chuyển thực tế (không mặc định miễn phí)
        BigDecimal shippingFee = ShippingFeeHelper.calculateShippingFee(total);
        order.setShippingFee(shippingFee);

        // 1) Áp dụng mã giảm giá ĐƠN HÀNG (tách riêng với mã Free Ship)
        applyVoucherIfPresent(order, voucherCode, total);
        BigDecimal voucherDiscount = order.getDiscountAmount() != null ? order.getDiscountAmount() : BigDecimal.ZERO;
        BigDecimal afterVoucher = total.subtract(voucherDiscount).max(BigDecimal.ZERO);

        // 2) Ưu đãi giảm giá trực tiếp theo hạng thẻ VIP F-Member (F-Silver -1%, F-Gold -2%, F-Diamond -3%)
        BigDecimal vipDiscount = BigDecimal.ZERO;
        int vipPct = placingUser != null ? placingUser.getMemberDiscountPercent() : 0;
        if (vipPct > 0 && afterVoucher.compareTo(BigDecimal.ZERO) > 0) {
            vipDiscount = afterVoucher.multiply(BigDecimal.valueOf(vipPct))
                    .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP);
            BigDecimal thousand = new BigDecimal("1000");
            vipDiscount = vipDiscount.divide(thousand, 0, java.math.RoundingMode.HALF_UP).multiply(thousand);
            if (vipDiscount.compareTo(afterVoucher) > 0) {
                vipDiscount = afterVoucher;
            }
        }
        order.setVipDiscountAmount(vipDiscount);
        order.setDiscountAmount(voucherDiscount.add(vipDiscount));

        // 3) Áp dụng mã MIỄN PHÍ VẬN CHUYỂN (Free Ship) độc lập nếu khách có chọn
        applyFreeShipVoucherIfPresent(order, freeShipVoucherCode, total, shippingFee);
        BigDecimal finalShippingFee = order.getFinalShippingFee();

        BigDecimal goodsPayable = total.subtract(order.getDiscountAmount()).max(BigDecimal.ZERO);
        order.setTotalAmount(goodsPayable.add(finalShippingFee));
        order.setOrderDetails(details);

        // Chưa phân công nhân viên khi khách chưa ấn xác nhận hoàn tất đặt hàng (tránh tạo đơn sớm ở Admin/Staff)
        Order saved = orderRepository.save(order);

        Payment payment = new Payment();
        payment.setOrder(saved);
        payment.setMethod(paymentMethod);
        payment.setStatus("PENDING");
        paymentRepository.save(payment);

        String customerLabel = displayName(placingUser);
        String actionTitle = orderBehalf
                ? "Khởi tạo đơn đặt hộ (Chờ khách xác nhận hoàn tất)"
                : "Khởi tạo đơn hàng (Chờ khách xác nhận hoàn tất)";
        String note = (orderBehalf
                ? "Khách hàng " + customerLabel + " đã khởi tạo đơn đặt hộ cho: " + behalfInfo + ". "
                : "Đơn hàng đang ở bước chờ khách xác nhận hoàn tất. ")
                + "Hình thức thanh toán: "
                + ("CASH".equalsIgnoreCase(paymentMethod) ? "Tiền mặt khi nhận hàng (COD)" : "Chuyển khoản online");

        saveHistory(saved, null, "PENDING_CONFIRMATION", customerLabel, actionTitle, note);

        // Giữ nguyên giỏ hàng cho tới khi khách hoàn tất xác nhận đặt hàng (COD) hoặc thanh toán thành công (VNPay)
        return saved;
    }

    private User pickLeastBusyStaff() {
        List<User> staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("STAFF"));
        if (staffList.isEmpty()) {
            staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("ADMIN", "STAFF"));
        }
        if (staffList.isEmpty()) {
            return null;
        }
        return staffList.stream()
                .min(Comparator.comparingLong((User u) ->
                        orderRepository.countByAssignedStaff_UserIDAndStatusIn(u.getUserID(), ACTIVE_STATUSES))
                        .thenComparingInt(User::getUserID))
                .orElse(staffList.get(0));
    }

    @Override
    @Transactional
    public Order cancelByCustomer(Integer orderId, Integer userId, String reason) {
        Order order = getById(orderId);
        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(userId);
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(userId);
        if (!isOwner && !isOrderer) {
            throw new IllegalStateException("Bạn không có quyền hủy đơn hàng này");
        }
        if (!"PENDING_CONFIRMATION".equals(order.getStatus())) {
            throw new IllegalStateException("Đơn hàng đã được xác nhận hoặc đang xử lý, khách hàng không thể tự hủy. Vui lòng liên hệ quản trị viên!");
        }

        restoreOrderResources(order);
        order.setStatus("CANCELLED");
        Order updated = orderRepository.save(order);

        String customerLabel = displayName(order.getUser());
        String note = (reason != null && !reason.isBlank())
                ? "Khách hàng tự hủy đơn. Lý do: " + reason.trim()
                : "Khách hàng tự hủy đơn khi đơn đang ở trạng thái Chờ xác nhận. Tồn kho đã được hoàn lại.";
        saveHistory(updated, "PENDING_CONFIRMATION", "CANCELLED", customerLabel,
                "Khách hàng hủy đơn hàng", note);

        return updated;
    }

    @Override
    @Transactional
    public Order assignOrder(Integer orderId, Integer staffId, String assignedBy) {
        Order order = getById(orderId);
        if (staffId == null) {
            order.setAssignedStaff(null);
            order.setAssignedAt(null);
            Order saved = orderRepository.save(order);
            saveHistory(saved, order.getStatus(), order.getStatus(), assignedBy,
                    "Gỡ phân công nhân viên", "Đơn hàng đã được đưa về trạng thái chưa phân công.");
            return saved;
        }
        User staff = userRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên"));
        if (!"ADMIN".equals(staff.getRole()) && !"STAFF".equals(staff.getRole())) {
            throw new IllegalStateException("Người được chọn không phải là nhân viên/quản trị viên");
        }
        order.setAssignedStaff(staff);
        order.setAssignedAt(LocalDateTime.now());
        Order saved = orderRepository.save(order);
        saveHistory(saved, order.getStatus(), order.getStatus(), assignedBy,
                "Phân công xử lý đơn hàng", "Đơn hàng được giao cho nhân viên: " + displayName(staff));
        return saved;
    }

    @Override
    @Transactional
    public int distributeUnassignedOrders(String distributedBy) {
        List<User> staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("ADMIN", "STAFF"));
        if (staffList.isEmpty()) {
            throw new IllegalStateException("Không có nhân viên hoặc quản trị viên nào đang hoạt động để chia đơn");
        }

        List<Order> unassigned = orderRepository.findAllPrioritized().stream()
                .filter(o -> o.getAssignedStaff() == null
                        && ACTIVE_STATUSES.contains(o.getStatus())
                        && !o.isAwaitingCustomerCheckoutConfirm())
                .toList();

        if (unassigned.isEmpty()) {
            return 0;
        }

        Map<Integer, Long> workload = new HashMap<>();
        for (User staff : staffList) {
            long count = orderRepository.countByAssignedStaff_UserIDAndStatusIn(staff.getUserID(), ACTIVE_STATUSES);
            workload.put(staff.getUserID(), count);
        }

        int distributed = 0;
        for (Order order : unassigned) {
            User chosen = staffList.stream()
                    .min(Comparator.comparingLong((User u) -> workload.getOrDefault(u.getUserID(), 0L))
                            .thenComparingInt(User::getUserID))
                    .orElse(staffList.get(0));

            order.setAssignedStaff(chosen);
            order.setAssignedAt(LocalDateTime.now());
            orderRepository.save(order);
            workload.put(chosen.getUserID(), workload.getOrDefault(chosen.getUserID(), 0L) + 1);

            saveHistory(order, order.getStatus(), order.getStatus(), distributedBy,
                    "Chia đơn tự động", "Hệ thống đã chia đều đơn hàng cho nhân viên: " + displayName(chosen));
            distributed++;
        }
        return distributed;
    }

    @Override
    @Transactional
    public AutoDispatchResult autoDispatchAndRebalance(boolean ignoreSlaThreshold, String triggeredBy) {
        StoreSetting setting = null;
        if (storeSettingRepository != null) {
            try {
                setting = storeSettingRepository.findTopByOrderByIdAsc().orElse(null);
            } catch (Exception ignored) {
            }
        }
        boolean enabled = (setting == null || !Boolean.FALSE.equals(setting.getAutoAssignOrders()));
        if (!ignoreSlaThreshold && !enabled) {
            return new AutoDispatchResult(0, 0);
        }
        int slaMinutes = (setting != null && setting.getAutoReassignMinutes() != null && setting.getAutoReassignMinutes() >= 1)
                ? setting.getAutoReassignMinutes()
                : 5;

        // Ưu tiên chia giữa các STAFF nếu có >= 2 nhân viên; nếu chỉ có <= 1 STAFF thì gồm cả ADMIN + STAFF
        List<User> staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("STAFF"));
        if (staffList.size() < 2) {
            staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("ADMIN", "STAFF"));
        }
        if (staffList.isEmpty()) {
            return new AutoDispatchResult(0, 0);
        }

        List<Order> allVisible = orderRepository.findAllPrioritized().stream()
                .filter(Order::isVisibleInAdmin)
                .filter(o -> !o.isAwaitingCustomerCheckoutConfirm())
                .toList();

        Map<Integer, Long> workload = new HashMap<>();
        for (User s : staffList) {
            long c = allVisible.stream()
                    .filter(o -> ACTIVE_STATUSES.contains(o.getStatus())
                            && o.getAssignedStaff() != null
                            && s.getUserID().equals(o.getAssignedStaff().getUserID()))
                    .count();
            workload.put(s.getUserID(), c);
        }

        String actor = (triggeredBy != null && !triggeredBy.isBlank()) ? triggeredBy : "Hệ thống Tự động điều phối";
        LocalDateTime now = LocalDateTime.now();
        int newlyAssigned = 0;

        // Bước 1: Tự động chia ngay các đơn chưa phân công
        List<Order> unassigned = allVisible.stream()
                .filter(o -> o.getAssignedStaff() == null && ACTIVE_STATUSES.contains(o.getStatus()))
                .toList();
        for (Order o : unassigned) {
            User chosen = staffList.stream()
                    .min(Comparator.comparingLong((User u) -> workload.getOrDefault(u.getUserID(), 0L))
                            .thenComparingInt(User::getUserID))
                    .orElse(staffList.get(0));
            o.setAssignedStaff(chosen);
            o.setAssignedAt(now);
            orderRepository.save(o);
            workload.put(chosen.getUserID(), workload.getOrDefault(chosen.getUserID(), 0L) + 1);
            saveHistory(o, o.getStatus(), o.getStatus(), actor,
                    "Tự động chia đơn (24/7)",
                    "Hệ thống tự động chia đơn mới cho " + displayName(chosen) + " (đang rảnh nhất).");
            newlyAssigned++;
        }

        // Bước 2: Tự động điều phối lại đơn PENDING_CONFIRMATION bị chậm xử lý sang nhân viên đã rảnh / ít đơn hơn
        int reassigned = 0;
        if (staffList.size() >= 2) {
            LocalDateTime slaCutoff = now.minusMinutes(slaMinutes);
            List<Order> pendingConfirmOrders = allVisible.stream()
                    .filter(o -> "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus()) && o.getAssignedStaff() != null)
                    .sorted(Comparator.comparing(o -> o.getAssignedAt() != null
                            ? o.getAssignedAt()
                            : (o.getOrderDate() != null ? o.getOrderDate() : now)))
                    .toList();

            for (Order o : pendingConfirmOrders) {
                User currentOwner = o.getAssignedStaff();
                if (currentOwner == null || currentOwner.getUserID() == null) continue;
                long ownerLoad = workload.getOrDefault(currentOwner.getUserID(), 1L);

                User bestCandidate = staffList.stream()
                        .filter(u -> !u.getUserID().equals(currentOwner.getUserID()))
                        .min(Comparator.comparingLong((User u) -> workload.getOrDefault(u.getUserID(), 0L))
                                .thenComparingInt(User::getUserID))
                        .orElse(null);
                if (bestCandidate == null) continue;

                long candidateLoad = workload.getOrDefault(bestCandidate.getUserID(), 0L);
                if (candidateLoad >= ownerLoad) continue;

                LocalDateTime assignedTime = o.getAssignedAt() != null
                        ? o.getAssignedAt()
                        : (o.getOrderDate() != null ? o.getOrderDate() : now);
                boolean overdueSla = assignedTime.isBefore(slaCutoff);
                boolean candidateCompletelyFreeAndOwnerBusy = (candidateLoad == 0 && ownerLoad >= 2);
                boolean manualRebalanceGap = (ignoreSlaThreshold && (ownerLoad - candidateLoad) >= 2)
                        || (ignoreSlaThreshold && candidateLoad == 0 && ownerLoad >= 1);

                if (overdueSla || candidateCompletelyFreeAndOwnerBusy || manualRebalanceGap) {
                    o.setAssignedStaff(bestCandidate);
                    o.setAssignedAt(now);
                    orderRepository.save(o);
                    workload.put(currentOwner.getUserID(), Math.max(0L, ownerLoad - 1));
                    workload.put(bestCandidate.getUserID(), candidateLoad + 1);

                    String reason;
                    if (overdueSla) {
                        reason = displayName(currentOwner) + " chưa xác nhận quá " + slaMinutes + " phút trong khi "
                                + displayName(bestCandidate) + " đang rảnh (" + candidateLoad + " đơn)";
                    } else if (candidateCompletelyFreeAndOwnerBusy) {
                        reason = displayName(bestCandidate) + " đã xử lý xong hết đơn (0 đơn) trong khi "
                                + displayName(currentOwner) + " còn " + ownerLoad + " đơn đang chờ";
                    } else {
                        reason = "cân bằng tải thủ công từ " + displayName(currentOwner) + " (" + ownerLoad + " đơn) sang "
                                + displayName(bestCandidate) + " (" + candidateLoad + " đơn)";
                    }

                    saveHistory(o, o.getStatus(), o.getStatus(), actor,
                            "Tự động điều phối lại đơn hàng",
                            "Chuyển đơn từ " + displayName(currentOwner) + " sang " + displayName(bestCandidate)
                                    + " do " + reason + ".");
                    reassigned++;
                }
            }
        }

        return new AutoDispatchResult(newlyAssigned, reassigned);
    }

    @Override
    @Transactional
    public List<AgentOrderAction> autoProcessPendingOrdersByAgent(boolean ignoreDelay, String triggeredBy) {
        StoreSetting setting = null;
        if (storeSettingRepository != null) {
            try {
                setting = storeSettingRepository.findTopByOrderByIdAsc().orElse(null);
            } catch (Exception ignored) {
            }
        }
        boolean enabled = (setting == null || !Boolean.FALSE.equals(setting.getAutoProcessOrders()));
        if (!ignoreDelay && !enabled) {
            return List.of();
        }
        int delayMinutes = (setting != null && setting.getAutoProcessDelayMinutes() != null
                && setting.getAutoProcessDelayMinutes() >= 1)
                ? setting.getAutoProcessDelayMinutes()
                : 15;

        LocalDateTime now = LocalDateTime.now();
        // Mô hình Bán tự động chuẩn thực tế (Human-in-the-loop):
        // AI Agent CHỈ tự động bước 1 (Chờ xác nhận -> Chờ xử lý) sau khi đợi khách >1 phút kịp hủy đơn
        // và kiểm tra đơn hợp lệ; các bước Đang giao & Hoàn tất bắt buộc nhân viên/Admin xác nhận thủ công theo giao nhận thực tế.
        LocalDateTime pendingConfirmCutoff = now.minusSeconds(Math.max(delayMinutes * 60L, 60L) + 15L);
        String agentActor = (triggeredBy != null && !triggeredBy.isBlank())
                ? triggeredBy
                : "🤖 AI Agent FlareHub";

        List<Order> candidates = orderRepository.findAllPrioritized().stream()
                .filter(Order::isVisibleInAdmin)
                .filter(o -> !o.isAwaitingCustomerCheckoutConfirm())
                .filter(o -> "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus()))
                .toList();

        List<AgentOrderAction> executed = new ArrayList<>();
        for (Order o : candidates) {
            LocalDateTime lastChange = o.getStatusUpdatedAt() != null
                    ? o.getStatusUpdatedAt()
                    : (o.getOrderDate() != null ? o.getOrderDate() : now);

            if (!ignoreDelay && !lastChange.isBefore(pendingConfirmCutoff)) {
                continue;
            }

            String fromSt = o.getStatus();
            String toSt = "PENDING";
            String actionTitle = "AI Agent tự động xác nhận đơn hàng";
            String note = ignoreDelay
                    ? "AI Agent đã kiểm tra thông tin đơn hợp lệ, xác nhận đơn và chuyển sang Chờ xử lý (bước giao hàng & hoàn tất do nhân viên xác nhận thực tế)."
                    : ("Sau " + delayMinutes + " phút đợi khách kiểm tra/hủy đơn & nhân viên chưa kịp duyệt — AI Agent đã tự động xác nhận đơn sang Chờ xử lý (khâu giao hàng & hoàn tất do nhân viên thao tác thủ công).");

            o.setStatus(toSt);
            o.setStatusUpdatedAt(now);
            if (o.getAssignedStaff() == null) {
                User staff = pickLeastBusyStaff();
                if (staff != null) {
                    o.setAssignedStaff(staff);
                    o.setAssignedAt(now);
                }
            }
            Order savedOrder = orderRepository.save(o);
            saveHistory(savedOrder, fromSt, toSt, agentActor, actionTitle, note);
            executed.add(new AgentOrderAction(
                    o.getOrderID(),
                    fromSt,
                    toSt,
                    actionTitle,
                    displayName(o.getUser())
            ));
        }

        return executed;
    }

    @Override
    public List<Order> getOrdersByUser(Integer userId) {
        return orderRepository.findOrdersForCustomerOrBehalf(userId);
    }

    @Override
    public Order getById(Integer orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng #" + orderId));
    }

    @Override
    @Transactional
    public Order updateStatus(Integer orderId, String status) {
        return updateStatus(orderId, status, "Quản trị viên", null);
    }

    @Override
    @Transactional
    public Order updateStatus(Integer orderId, String status, String updatedBy, String note) {
        if (!List.of("PENDING_CONFIRMATION", "PENDING", "SHIPPING", "COMPLETED", "CANCELLED").contains(status)) {
            throw new IllegalStateException("Trạng thái không hợp lệ: " + status);
        }

        Order order = getById(orderId);
        String old = order.getStatus();
        if (old.equals(status)) {
            return order;
        }

        if ("CANCELLED".equals(old)) {
            throw new IllegalStateException("Đơn hàng #" + orderId + " đã bị hủy, không thể thay đổi trạng thái!");
        }
        if ("COMPLETED".equals(old)) {
            throw new IllegalStateException("Đơn hàng #" + orderId + " đã hoàn thành thành công, không thể thay đổi trạng thái!");
        }
        if (order.isAwaitingCustomerCheckoutConfirm() && !"CANCELLED".equals(status)) {
            throw new IllegalStateException("Đơn hàng #" + orderId + " chưa được khách hàng ấn xác nhận hoàn tất đặt hàng!");
        }

        // State machine
        if ("PENDING_CONFIRMATION".equals(old)) {
            if (!"PENDING".equals(status) && !"SHIPPING".equals(status) && !"CANCELLED".equals(status)) {
                throw new IllegalStateException("Từ trạng thái 'Chờ xác nhận', đơn hàng phải được chuyển sang 'Đã xác nhận (Chờ xử lý)', 'Đang giao' hoặc 'Hủy đơn'!");
            }
        } else if ("PENDING".equals(old)) {
            if (!"SHIPPING".equals(status) && !"CANCELLED".equals(status)) {
                throw new IllegalStateException("Từ trạng thái 'Chờ xử lý', đơn hàng phải được chuyển sang 'Đang giao hàng' hoặc 'Hủy đơn'!");
            }
        } else if ("SHIPPING".equals(old)) {
            if (!"COMPLETED".equals(status) && !"CANCELLED".equals(status)) {
                throw new IllegalStateException("Từ trạng thái 'Đang giao hàng', đơn hàng chỉ có thể chuyển sang 'Giao thành công' hoặc 'Hủy/Hoàn hàng'!");
            }
        }

        String actionTitle;
        if ("PENDING".equals(status)) {
            actionTitle = "Xác nhận đơn hàng & Chuẩn bị hàng";
            if (note == null || note.isBlank()) {
                note = "Đơn hàng đã được xác nhận bởi quản trị viên/nhân viên. Đang tiến hành kiểm tra và đóng gói thiết bị.";
            }
        } else if ("SHIPPING".equals(status)) {
            actionTitle = "Bàn giao vận chuyển & Bắt đầu giao hàng";
            if (note == null || note.isBlank()) {
                note = "Kỹ thuật viên FlareHub đã xuất kho và đang trên đường giao thiết bị đến khách hàng.";
            }
        } else if ("COMPLETED".equals(status)) {
            actionTitle = "Giao hàng thành công & Hoàn tất đơn";
            if (note == null || note.isBlank()) {
                note = "Đơn hàng đã giao hoàn thành. Hệ thống đã gửi thông báo yêu cầu khách hàng xác nhận đã nhận hàng và đánh giá sản phẩm.";
            }
            if (!"RECEIVED".equalsIgnoreCase(order.getDeliveryConfirmationStatus())) {
                order.setDeliveryConfirmationStatus("PENDING_CONFIRM");
            }
            Payment payment = paymentRepository.findByOrder_OrderID(orderId);
            if (payment != null && "PENDING".equals(payment.getStatus())) {
                payment.setStatus("SUCCESS");
                payment.setPaymentDate(LocalDateTime.now());
                if (payment.getTransactionCode() == null || payment.getTransactionCode().isBlank()) {
                    payment.setTransactionCode("SETTLED_ON_DELIVERY_" + System.currentTimeMillis());
                }
                paymentRepository.save(payment);
            }
            // Nếu đơn hàng có đăng ký hóa đơn đỏ VAT, tự động ký số & phát hành HĐĐT khi giao hoàn tất
            if (order.hasVatInvoiceRequest() && !order.isVatInvoiceIssued()) {
                LocalDateTime issuedTime = LocalDateTime.now();
                order.setVatStatus("ISSUED");
                order.setVatIssuedAt(issuedTime);
                if (order.getVatInvoiceNumber() == null || order.getVatInvoiceNumber().isBlank()) {
                    order.setVatInvoiceNumber(InvoiceHelper.formatInvoiceNumber(order.getOrderID()));
                }
                if (order.getVatTaxAuthorityCode() == null || order.getVatTaxAuthorityCode().isBlank()) {
                    order.setVatTaxAuthorityCode(InvoiceHelper.generateTaxAuthorityCode(
                            order.getOrderID(), order.getVatTaxCode(), issuedTime));
                }
            }
        } else if ("CANCELLED".equals(status)) {
            actionTitle = "Hủy đơn hàng & Hoàn trả tồn kho";
            if (note == null || note.isBlank()) {
                note = "Đơn hàng đã hủy bởi quản trị viên. Toàn bộ thiết bị đã được tự động hoàn lại kho.";
            }
            restoreOrderResources(order);
        } else {
            actionTitle = "Cập nhật trạng thái sang " + status;
        }

        order.setStatus(status);
        order.setStatusUpdatedAt(LocalDateTime.now());
        Order updated = orderRepository.save(order);

        saveHistory(updated, old, status, updatedBy, actionTitle, note);

        // Tự động tích điểm F-Member (1 điểm / 100.000đ) khi đơn hàng hoàn thành
        if ("COMPLETED".equals(status) && loyaltyPointService != null) {
            try {
                loyaltyPointService.earnPointsForCompletedOrder(updated);
            } catch (Exception ignored) {
            }
        }

        // Khi nhân viên vừa hoàn thành / đóng 1 đơn → tự động kiểm tra kéo đơn đang bị tồn từ người chậm xử lý sang cho người vừa rảnh!
        if (("COMPLETED".equals(status) || "CANCELLED".equals(status)) && storeSettingRepository != null) {
            try {
                autoDispatchAndRebalance(false, "Hệ thống Tự động điều phối");
            } catch (Exception ignored) {
            }
        }
        return updated;
    }

    @Override
    @Transactional
    public Order confirmDeliveryByCustomer(Integer orderId, Integer userId, boolean received, String issueNote) {
        Order order = getById(orderId);
        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(userId);
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(userId);
        if (!isOwner && !isOrderer) {
            throw new IllegalStateException("Bạn không có quyền xác nhận đơn hàng #" + orderId);
        }
        if (!"COMPLETED".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalStateException("Chỉ có thể xác nhận nhận hàng khi đơn hàng đã ở trạng thái Hoàn thành.");
        }

        String customerLabel = displayName(order.getUser());
        order.setDeliveryConfirmedAt(LocalDateTime.now());
        if (received) {
            order.setDeliveryConfirmationStatus("RECEIVED");
            order.setDeliveryIssueNote(null);
            Order saved = orderRepository.save(order);
            saveHistory(saved, "COMPLETED", "COMPLETED", customerLabel,
                    "Khách hàng xác nhận đã nhận được hàng",
                    "Khách hàng xác nhận đã nhận đủ hàng nguyên vẹn cho đơn #" + orderId + ".");
            return saved;
        } else {
            String cleanNote = (issueNote != null && !issueNote.trim().isEmpty())
                    ? issueNote.trim()
                    : "Khách hàng phản hồi chưa nhận được hàng dù đơn đã báo giao hoàn thành.";
            if (cleanNote.length() > 450) {
                cleanNote = cleanNote.substring(0, 450);
            }
            order.setDeliveryConfirmationStatus("NOT_RECEIVED");
            order.setDeliveryIssueNote(cleanNote);
            Order saved = orderRepository.save(order);
            saveHistory(saved, "COMPLETED", "COMPLETED", customerLabel,
                    "Khách hàng báo CHƯA nhận được hàng",
                    "Phản hồi từ khách hàng: " + cleanNote);
            return saved;
        }
    }

    @Override
    @Transactional
    public Order confirmCheckoutOrder(Integer orderId, Integer userId) {
        Order order = getById(orderId);
        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(userId);
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(userId);
        if (!isOwner && !isOrderer) {
            throw new IllegalStateException("Bạn không có quyền xác nhận đơn hàng #" + orderId);
        }
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalStateException("Đơn hàng #" + orderId + " đã bị hủy do hết thời gian hoặc bạn đã thoát phiên đặt hàng. Vui lòng đặt lại!");
        }
        if (!"PENDING_CONFIRMATION".equalsIgnoreCase(order.getStatus())) {
            return order;
        }
        if (!Boolean.TRUE.equals(order.getCheckoutConfirmed())) {
            order.setCheckoutConfirmed(true);
            order.setStatusUpdatedAt(LocalDateTime.now());
            if (order.getAssignedStaff() == null) {
                User autoStaff = pickLeastBusyStaff();
                if (autoStaff != null) {
                    order.setAssignedStaff(autoStaff);
                    order.setAssignedAt(LocalDateTime.now());
                }
            }
            order = orderRepository.save(order);
            incrementFlashSaleSlotsForOrder(order);
            String customerLabel = displayName(order.getUser());
            String confirmNote = "Khách hàng đã hoàn tất xác nhận thông tin đặt hàng cho đơn #" + orderId + ".";
            if (order.getAssignedStaff() != null) {
                confirmNote += " · Tự động phân công cho: " + displayName(order.getAssignedStaff()) + ".";
            }
            saveHistory(order, "PENDING_CONFIRMATION", "PENDING_CONFIRMATION", customerLabel,
                    "Khách hàng xác nhận hoàn tất đặt hàng", confirmNote);
        }
        return order;
    }

    @Override
    @Transactional
    public boolean discardUnconfirmedOrder(Integer orderId, Integer userId) {
        if (orderId == null) {
            return false;
        }
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || !order.isAwaitingCustomerCheckoutConfirm()) {
            return false;
        }
        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(userId);
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(userId);
        if (!isOwner && !isOrderer) {
            return false;
        }

        // Hoàn tồn kho & lượt sử dụng voucher trước khi xóa đơn tạm chưa xác nhận
        if (order.getOrderDetails() != null) {
            for (OrderDetail d : order.getOrderDetails()) {
                if (d.getProduct() != null) {
                    productService.restoreStock(d.getProduct().getProductID(), d.getVariantID(), d.getQuantity());
                }
            }
        }
        if (order.getVoucher() != null) {
            voucherRepository.decreaseUsedCount(order.getVoucher().getVoucherID());
        }

        Payment payment = paymentRepository.findByOrder_OrderID(orderId);
        if (payment != null) {
            paymentRepository.delete(payment);
        }
        orderStatusHistoryRepository.deleteByOrder_OrderID(orderId);
        orderRepository.delete(order);
        return true;
    }

    @Override
    @Transactional
    public boolean cancelAbandonedCheckoutOrder(Integer orderId, String reason) {
        if (orderId == null) {
            return false;
        }
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || !"PENDING_CONFIRMATION".equalsIgnoreCase(order.getStatus())) {
            return false;
        }
        if (Boolean.TRUE.equals(order.getCheckoutConfirmed())) {
            return false;
        }
        Payment payment = paymentRepository.findByOrder_OrderID(orderId);
        if (payment != null && "SUCCESS".equalsIgnoreCase(payment.getStatus())) {
            return false;
        }
        boolean isUnconfirmedCheckout = Boolean.FALSE.equals(order.getCheckoutConfirmed());
        boolean isPendingVnPay = payment != null
                && "VNPAY".equalsIgnoreCase(payment.getMethod())
                && "PENDING".equalsIgnoreCase(payment.getStatus());
        if (!isUnconfirmedCheckout && !isPendingVnPay) {
            return false;
        }

        restoreOrderResources(order);
        order.setStatus("CANCELLED");
        Order saved = orderRepository.save(order);

        String cleanNote = (reason != null && !reason.isBlank())
                ? reason.trim()
                : "Tự động hủy đơn do khách thoát hoặc tắt trang web khi chưa hoàn tất đặt hàng.";
        saveHistory(saved, "PENDING_CONFIRMATION", "CANCELLED", "Hệ thống tự động",
                "Tự động hủy đơn do thoát/tắt web khi đặt hàng", cleanNote);
        return true;
    }

    @Override
    @Transactional
    public int cancelAbandonedCheckoutOrdersForUser(Integer userId, String reason) {
        if (userId == null) {
            return 0;
        }
        java.util.LinkedHashSet<Integer> candidateOrderIds = new java.util.LinkedHashSet<>();
        List<Order> unconfirmed = orderRepository.findUnconfirmedCheckoutOrdersForUser(userId);
        if (unconfirmed != null) {
            for (Order o : unconfirmed) {
                if (o.getOrderID() != null) {
                    candidateOrderIds.add(o.getOrderID());
                }
            }
        }
        List<Payment> owned = paymentRepository.findByMethodAndStatusAndOrder_User_UserID("VNPAY", "PENDING", userId);
        if (owned != null) {
            for (Payment p : owned) {
                if (p.getOrder() != null && p.getOrder().getOrderID() != null) {
                    candidateOrderIds.add(p.getOrder().getOrderID());
                }
            }
        }
        List<Payment> behalf = paymentRepository.findByMethodAndStatusAndOrder_OrderedByUser_UserID("VNPAY", "PENDING", userId);
        if (behalf != null) {
            for (Payment p : behalf) {
                if (p.getOrder() != null && p.getOrder().getOrderID() != null) {
                    candidateOrderIds.add(p.getOrder().getOrderID());
                }
            }
        }
        int cancelled = 0;
        for (Integer oid : candidateOrderIds) {
            if (cancelAbandonedCheckoutOrder(oid, reason)) {
                cancelled++;
            }
        }
        return cancelled;
    }

    @Override
    @Transactional
    public int cancelExpiredUnconfirmedOrders(int maxMinutes) {
        int safeMinutes = Math.max(1, maxMinutes);
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(safeMinutes);
        java.util.LinkedHashSet<Integer> expiredOrderIds = new java.util.LinkedHashSet<>();

        List<Order> unconfirmed = orderRepository.findUnconfirmedCheckoutOrders();
        if (unconfirmed != null) {
            for (Order o : unconfirmed) {
                if (o.getOrderID() != null && o.getOrderDate() != null && o.getOrderDate().isBefore(cutoff)) {
                    expiredOrderIds.add(o.getOrderID());
                }
            }
        }
        List<Payment> pendingPayments = paymentRepository.findByMethodAndStatus("VNPAY", "PENDING");
        if (pendingPayments != null) {
            for (Payment p : pendingPayments) {
                Order o = p.getOrder();
                if (o != null
                        && o.getOrderID() != null
                        && "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus())
                        && o.getOrderDate() != null
                        && o.getOrderDate().isBefore(cutoff)) {
                    expiredOrderIds.add(o.getOrderID());
                }
            }
        }

        int cancelled = 0;
        for (Integer oid : expiredOrderIds) {
            if (cancelAbandonedCheckoutOrder(oid,
                    "Tự động hủy đơn do quá " + safeMinutes + " phút chưa hoàn tất thao tác đặt hàng / thanh toán.")) {
                cancelled++;
            }
        }
        return cancelled;
    }

    @Override
    @Transactional
    public Order recordAbandonedDraftOrder(Integer userId, Cart cart, String shippingAddress,
                                           String paymentMethod, String reason) {
        if (userId == null || cart == null || cart.getItems() == null || cart.getItems().isEmpty()) {
            return null;
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return null;
        }

        Order order = new Order();
        order.setUser(user);
        order.setShippingAddress(shippingAddress != null && !shippingAddress.trim().isEmpty()
                ? shippingAddress.trim()
                : "Chưa hoàn tất nhập địa chỉ (thoát giữa chừng)");
        order.setStatus("CANCELLED");
        order.setCheckoutConfirmed(false);
        order.setOrderDate(LocalDateTime.now());

        List<OrderDetail> details = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : cart.getItems().values()) {
            Product product;
            try {
                product = productService.getById(item.getProductId());
            } catch (Exception e) {
                continue;
            }
            OrderDetail detail = new OrderDetail();
            detail.setOrder(order);
            detail.setProduct(product);
            detail.setVariantID(item.getVariantId());
            detail.setVariantInfo(item.getVariantName());
            detail.setQuantity(item.getQuantity());
            BigDecimal price = item.getPrice() != null ? item.getPrice() : product.getPrice();
            detail.setPrice(price);
            details.add(detail);
            total = total.add(price.multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        if (details.isEmpty()) {
            return null;
        }

        order.setTotalAmount(total.max(BigDecimal.ZERO));
        order.setOrderDetails(details);
        Order saved = orderRepository.save(order);

        String method = ("VNPAY".equalsIgnoreCase(paymentMethod)) ? "VNPAY" : "CASH";
        Payment payment = new Payment();
        payment.setOrder(saved);
        payment.setMethod(method);
        payment.setStatus("CANCELLED");
        paymentRepository.save(payment);

        String cleanNote = (reason != null && !reason.isBlank())
                ? reason.trim()
                : "Tự động hủy đơn do khách thoát hoặc đóng trang web khi đang thao tác đặt hàng.";
        saveHistory(saved, null, "CANCELLED", "Hệ thống tự động",
                "Tự động hủy đơn do thoát/tắt web khi đặt hàng", cleanNote);
        return saved;
    }

    @Override
    @Transactional
    public boolean cancelAbandonedVnPayOrder(Integer orderId, String reason) {
        if (orderId == null) {
            return false;
        }
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || !"PENDING_CONFIRMATION".equalsIgnoreCase(order.getStatus())) {
            return false;
        }
        Payment payment = paymentRepository.findByOrder_OrderID(orderId);
        if (payment == null
                || !"VNPAY".equalsIgnoreCase(payment.getMethod())
                || !"PENDING".equalsIgnoreCase(payment.getStatus())) {
            return false;
        }

        restoreOrderResources(order);
        order.setStatus("CANCELLED");
        Order saved = orderRepository.save(order);

        String cleanNote = (reason != null && !reason.isBlank())
                ? reason.trim()
                : "Tự động hủy đơn do khách đóng hoặc rời khỏi trang thanh toán VNPay trước khi hoàn tất.";
        saveHistory(saved, "PENDING_CONFIRMATION", "CANCELLED", "Hệ thống tự động",
                "Tự động hủy đơn chưa thanh toán VNPay", cleanNote);
        return true;
    }

    @Override
    @Transactional
    public int cancelAbandonedVnPayOrdersForUser(Integer userId, String reason) {
        if (userId == null) {
            return 0;
        }
        java.util.LinkedHashSet<Integer> candidateOrderIds = new java.util.LinkedHashSet<>();
        List<Payment> owned = paymentRepository.findByMethodAndStatusAndOrder_User_UserID("VNPAY", "PENDING", userId);
        if (owned != null) {
            for (Payment p : owned) {
                if (p.getOrder() != null && p.getOrder().getOrderID() != null) {
                    candidateOrderIds.add(p.getOrder().getOrderID());
                }
            }
        }
        List<Payment> behalf = paymentRepository.findByMethodAndStatusAndOrder_OrderedByUser_UserID("VNPAY", "PENDING", userId);
        if (behalf != null) {
            for (Payment p : behalf) {
                if (p.getOrder() != null && p.getOrder().getOrderID() != null) {
                    candidateOrderIds.add(p.getOrder().getOrderID());
                }
            }
        }
        int cancelled = 0;
        for (Integer oid : candidateOrderIds) {
            if (cancelAbandonedVnPayOrder(oid, reason)) {
                cancelled++;
            }
        }
        return cancelled;
    }

    @Override
    @Transactional
    public int cancelExpiredUnpaidVnPayOrders(int maxMinutes) {
        int safeMinutes = Math.max(1, maxMinutes);
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(safeMinutes);
        List<Payment> pendingPayments = paymentRepository.findByMethodAndStatus("VNPAY", "PENDING");
        if (pendingPayments == null || pendingPayments.isEmpty()) {
            return 0;
        }
        int cancelled = 0;
        for (Payment p : pendingPayments) {
            Order o = p.getOrder();
            if (o != null
                    && o.getOrderID() != null
                    && "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus())
                    && o.getOrderDate() != null
                    && o.getOrderDate().isBefore(cutoff)) {
                if (cancelAbandonedVnPayOrder(o.getOrderID(),
                        "Tự động hủy đơn do quá " + safeMinutes + " phút chưa hoàn tất thanh toán trên cổng VNPay.")) {
                    cancelled++;
                }
            }
        }
        return cancelled;
    }

    @Override
    @Transactional
    public void addOrderNote(Integer orderId, String updatedBy, String note) {
        Order order = getById(orderId);
        saveHistory(order, order.getStatus(), order.getStatus(), updatedBy, "Ghi chú tiến độ", note);
    }

    @Override
    public List<OrderStatusHistory> getOrderHistories(Integer orderId) {
        return orderStatusHistoryRepository.findByOrder_OrderIDOrderByCreatedAtDesc(orderId);
    }

    @Override
    @Transactional
    public void markPaymentSuccess(Integer orderId, String transactionCode) {
        Payment payment = paymentRepository.findByOrder_OrderID(orderId);
        if (payment != null && "PENDING".equals(payment.getStatus())) {
            payment.setStatus("SUCCESS");
            payment.setTransactionCode(transactionCode);
            payment.setPaymentDate(LocalDateTime.now());
            paymentRepository.save(payment);

            Order order = getById(orderId);
            boolean wasConfirmed = Boolean.TRUE.equals(order.getCheckoutConfirmed());
            order.setCheckoutConfirmed(true);
            if (order.getAssignedStaff() == null) {
                User autoStaff = pickLeastBusyStaff();
                if (autoStaff != null) {
                    order.setAssignedStaff(autoStaff);
                    order.setAssignedAt(LocalDateTime.now());
                }
            }
            orderRepository.save(order);
            if (!wasConfirmed) {
                incrementFlashSaleSlotsForOrder(order);
            }
            saveHistory(order, order.getStatus(), order.getStatus(), "Cổng thanh toán",
                    "Xác nhận thanh toán thành công",
                    "Đã nhận đủ tiền qua cổng thanh toán / tiền mặt. Mã GD: " + transactionCode);
        }
    }

    @Override
    public List<Order> getAll() {
        return orderRepository.findAllPrioritized();
    }

    @Override
    public List<Order> getAllPrioritized() {
        return orderRepository.findAllPrioritized();
    }

    @Override
    public List<Order> getOrdersByStatus(String status) {
        return orderRepository.findByStatusOrderByOrderDateDesc(status);
    }

    @Override
    public long countByStatus(String status) {
        return orderRepository.countByStatus(status);
    }

    private void applyVoucherIfPresent(Order order, String voucherCode, BigDecimal total) {
        if (voucherCode != null && !voucherCode.trim().isEmpty()) {
            Voucher voucher = voucherService.validateForScope(voucherCode, total, Voucher.SCOPE_ORDER);
            if (voucherRepository.increaseUsedCount(voucher.getVoucherID()) == 0) {
                throw new IllegalStateException("Mã khuyến mãi đã hết lượt sử dụng");
            }
            BigDecimal discount = voucherService.calculateDiscount(voucher, total);
            order.setVoucher(voucher);
            order.setDiscountAmount(discount);
        }
    }

    private void applyFreeShipVoucherIfPresent(Order order, String freeShipCode, BigDecimal goodsTotal, BigDecimal shippingFee) {
        if (freeShipCode != null && !freeShipCode.trim().isEmpty()) {
            Voucher fsVoucher = voucherService.validateForScope(freeShipCode, goodsTotal, Voucher.SCOPE_FREESHIP);
            if (voucherRepository.increaseUsedCount(fsVoucher.getVoucherID()) == 0) {
                throw new IllegalStateException("Mã miễn phí vận chuyển đã hết lượt sử dụng");
            }
            BigDecimal shipDiscount = voucherService.calculateShippingDiscount(fsVoucher, shippingFee);
            order.setFreeShipVoucher(fsVoucher);
            order.setShippingDiscount(shipDiscount);
        } else {
            order.setFreeShipVoucher(null);
            order.setShippingDiscount(BigDecimal.ZERO);
        }
    }

    private void restoreOrderResources(Order order) {
        if (order.getOrderDetails() != null) {
            for (OrderDetail d : order.getOrderDetails()) {
                productService.restoreStock(d.getProduct().getProductID(), d.getVariantID(), d.getQuantity());
            }
        }
        if (order.getVoucher() != null) {
            voucherRepository.decreaseUsedCount(order.getVoucher().getVoucherID());
        }
        if (order.getFreeShipVoucher() != null) {
            voucherRepository.decreaseUsedCount(order.getFreeShipVoucher().getVoucherID());
        }
        Payment payment = paymentRepository.findByOrder_OrderID(order.getOrderID());
        if (payment != null && !"CANCELLED".equals(payment.getStatus())) {
            payment.setStatus("CANCELLED");
            paymentRepository.save(payment);
        }
    }

    private void saveHistory(Order order, String fromStatus, String toStatus,
                             String updatedBy, String actionTitle, String note) {
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setFromStatus(fromStatus);
        history.setToStatus(toStatus);
        history.setUpdatedBy(updatedBy != null && !updatedBy.isBlank() ? updatedBy : "Quản trị viên");
        history.setActionTitle(actionTitle);
        history.setNote(note);
        history.setCreatedAt(LocalDateTime.now());
        orderStatusHistoryRepository.save(history);
    }

    @Override
    @Transactional
    public void updateVatInvoice(Integer orderId, String companyName, String taxCode, String vatEmail) {
        updateVatInvoice(orderId, companyName, taxCode, null, vatEmail, null, "Khách hàng");
    }

    @Override
    @Transactional
    public Order updateVatInvoice(Integer orderId, String companyName, String taxCode, String vatAddress,
                                  String vatEmail, String vatBuyerName, String requestedBy) {
        if (orderId == null) {
            throw new IllegalStateException("Không xác định được đơn hàng cần xuất hóa đơn VAT.");
        }
        Order order = getById(orderId);
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalStateException("Đơn hàng đã hủy không thể yêu cầu xuất hóa đơn đỏ VAT.");
        }
        String cleanCompany = companyName != null ? companyName.trim() : "";
        String cleanTax = InvoiceHelper.normalizeTaxCode(taxCode);
        if (cleanCompany.isEmpty()) {
            throw new IllegalStateException("Vui lòng nhập đầy đủ Tên Công ty / Đơn vị xuất hóa đơn.");
        }
        if (!InvoiceHelper.isValidTaxCode(cleanTax)) {
            throw new IllegalStateException("Mã số thuế (MST) không đúng định dạng Việt Nam (gồm 10 chữ số hoặc 10 số + gạch nối + 3 số chi nhánh).");
        }
        String cleanAddress = (vatAddress != null && !vatAddress.trim().isEmpty())
                ? vatAddress.trim()
                : (order.getVatAddress() != null && !order.getVatAddress().isBlank()
                ? order.getVatAddress()
                : order.getShippingAddress());
        String cleanEmail = (vatEmail != null && !vatEmail.trim().isEmpty())
                ? vatEmail.trim()
                : (order.getUser() != null ? order.getUser().getEmail() : null);
        String cleanBuyer = (vatBuyerName != null && !vatBuyerName.trim().isEmpty())
                ? vatBuyerName.trim()
                : (order.getUser() != null ? displayName(order.getUser()) : null);

        order.setVatCompanyName(cleanCompany.length() > 200 ? cleanCompany.substring(0, 200) : cleanCompany);
        order.setVatTaxCode(cleanTax);
        order.setVatAddress(cleanAddress != null && cleanAddress.length() > 350 ? cleanAddress.substring(0, 350) : cleanAddress);
        order.setVatEmail(cleanEmail != null && cleanEmail.length() > 120 ? cleanEmail.substring(0, 120) : cleanEmail);
        order.setVatBuyerName(cleanBuyer != null && cleanBuyer.length() > 120 ? cleanBuyer.substring(0, 120) : cleanBuyer);

        if (order.getVatInvoiceNumber() == null || order.getVatInvoiceNumber().isBlank()) {
            order.setVatInvoiceNumber(InvoiceHelper.formatInvoiceNumber(order.getOrderID()));
        }

        boolean autoIssueNow = "COMPLETED".equalsIgnoreCase(order.getStatus()) || order.isVatInvoiceIssued();
        if (autoIssueNow) {
            LocalDateTime issuedAt = order.getVatIssuedAt() != null ? order.getVatIssuedAt() : LocalDateTime.now();
            order.setVatStatus("ISSUED");
            order.setVatIssuedAt(issuedAt);
            if (order.getVatTaxAuthorityCode() == null || order.getVatTaxAuthorityCode().isBlank()) {
                order.setVatTaxAuthorityCode(InvoiceHelper.generateTaxAuthorityCode(order.getOrderID(), cleanTax, issuedAt));
            }
        } else {
            order.setVatStatus("REQUESTED");
            if (order.getVatTaxAuthorityCode() == null || order.getVatTaxAuthorityCode().isBlank()) {
                order.setVatTaxAuthorityCode(InvoiceHelper.generateTaxAuthorityCode(order.getOrderID(), cleanTax, LocalDateTime.now()));
            }
        }

        Order saved = orderRepository.save(order);
        String actor = (requestedBy != null && !requestedBy.isBlank()) ? requestedBy : "Khách hàng";
        String title = "ISSUED".equalsIgnoreCase(saved.getVatStatus())
                ? "Phát hành Hóa đơn đỏ VAT (HĐĐT)"
                : "Đăng ký xuất Hóa đơn đỏ VAT";
        String detail = "Đơn vị: " + saved.getVatCompanyName() + " | MST: " + saved.getVatTaxCode()
                + (saved.getVatEmail() != null && !saved.getVatEmail().isBlank() ? " | Email nhận HĐĐT: " + saved.getVatEmail() : "")
                + ("ISSUED".equalsIgnoreCase(saved.getVatStatus()) ? " | Số HĐ: " + saved.getVatInvoiceNumber() : "");
        saveHistory(saved, saved.getStatus(), saved.getStatus(), actor, title, detail);
        return saved;
    }

    @Override
    @Transactional
    public Order issueVatInvoice(Integer orderId, String issuedBy) {
        Order order = getById(orderId);
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalStateException("Không thể phát hành hóa đơn đỏ cho đơn hàng đã hủy.");
        }
        if (!order.hasVatInvoiceRequest()) {
            throw new IllegalStateException("Đơn hàng chưa có thông tin Công ty & Mã số thuế để phát hành hóa đơn đỏ VAT.");
        }
        LocalDateTime now = LocalDateTime.now();
        order.setVatStatus("ISSUED");
        order.setVatIssuedAt(now);
        if (order.getVatInvoiceNumber() == null || order.getVatInvoiceNumber().isBlank()) {
            order.setVatInvoiceNumber(InvoiceHelper.formatInvoiceNumber(order.getOrderID()));
        }
        if (order.getVatTaxAuthorityCode() == null || order.getVatTaxAuthorityCode().isBlank()) {
            order.setVatTaxAuthorityCode(InvoiceHelper.generateTaxAuthorityCode(order.getOrderID(), order.getVatTaxCode(), now));
        }
        Order saved = orderRepository.save(order);
        String actor = (issuedBy != null && !issuedBy.isBlank()) ? issuedBy : "Kế toán FlareHub";
        saveHistory(saved, saved.getStatus(), saved.getStatus(), actor,
                "Ký số & Phát hành Hóa đơn đỏ VAT (HĐĐT)",
                "Đã phát hành HĐĐT Mẫu " + InvoiceHelper.VAT_TEMPLATE_NO + " - Ký hiệu " + InvoiceHelper.VAT_SERIAL_NO
                        + " - Số " + saved.getVatInvoiceNumber()
                        + " cho " + saved.getVatCompanyName() + " (MST: " + saved.getVatTaxCode() + ").");
        return saved;
    }

    private String displayName(User user) {
        if (user == null) return "Khách hàng";
        return (user.getFullName() != null && !user.getFullName().isBlank()) ? user.getFullName() : user.getUsername();
    }
}
