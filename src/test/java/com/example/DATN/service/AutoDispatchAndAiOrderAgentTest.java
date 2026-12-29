package com.example.DATN.service;

import com.example.DATN.controller.OrderController;
import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.VoucherRepository;
import com.example.DATN.service.impl.OrderServiceImpl;
import com.example.DATN.service.impl.VoucherServiceImpl;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AutoDispatchAndAiOrderAgentTest {

    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrderStatusHistoryRepository historyRepository;
    @Mock private StoreSettingRepository storeSettingRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private ProductRepository productRepository;
    @Mock private SupportTicketRepository ticketRepository;
    @Mock private OrderService mockOrderService;

    private OrderServiceImpl orderServiceImpl;
    private SupportAiOrderAgentService orderAgentService;

    @BeforeEach
    void setUp() {
        orderServiceImpl = new OrderServiceImpl();
        ReflectionTestUtils.setField(orderServiceImpl, "orderRepository", orderRepository);
        ReflectionTestUtils.setField(orderServiceImpl, "userRepository", userRepository);
        ReflectionTestUtils.setField(orderServiceImpl, "orderStatusHistoryRepository", historyRepository);
        ReflectionTestUtils.setField(orderServiceImpl, "storeSettingRepository", storeSettingRepository);
        ReflectionTestUtils.setField(orderServiceImpl, "paymentRepository", paymentRepository);

        orderAgentService = new SupportAiOrderAgentService();
        ReflectionTestUtils.setField(orderAgentService, "orderService", mockOrderService);
        ReflectionTestUtils.setField(orderAgentService, "productRepository", productRepository);
        ReflectionTestUtils.setField(orderAgentService, "orderRepository", orderRepository);
        ReflectionTestUtils.setField(orderAgentService, "ticketRepository", ticketRepository);
    }

    private User staff(int id, String username, String fullName) {
        User u = new User();
        u.setUserID(id);
        u.setUsername(username);
        u.setFullName(fullName);
        u.setRole("STAFF");
        u.setIsActive(true);
        return u;
    }

    private Order pendingConfirmOrder(int id, User assignedStaff, LocalDateTime assignedAt) {
        Order o = new Order();
        o.setOrderID(id);
        o.setStatus("PENDING_CONFIRMATION");
        o.setCheckoutConfirmed(true);
        o.setAssignedStaff(assignedStaff);
        o.setAssignedAt(assignedAt);
        o.setOrderDate(assignedAt);
        return o;
    }

    @Test
    void autoDispatchAndRebalance_movesStaleOrderFromBusyStaffAToFreeStaffB() {
        User staffA = staff(2, "staffA", "Ông A");
        User staffB = staff(3, "staffB", "Ông B");

        StoreSetting setting = new StoreSetting();
        setting.setAutoAssignOrders(true);
        setting.setAutoReassignMinutes(5);
        when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(setting));
        when(userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("STAFF")))
                .thenReturn(List.of(staffA, staffB));

        // Ông A ôm 1 đơn quá hạn 12 phút chưa xử lý, Ông B đang 0 đơn (đã làm xong hết việc)
        Order staleOrder = pendingConfirmOrder(501, staffA, LocalDateTime.now().minusMinutes(12));
        when(orderRepository.findAllPrioritized()).thenReturn(List.of(staleOrder));

        OrderService.AutoDispatchResult res = orderServiceImpl.autoDispatchAndRebalance(false, "Hệ thống 24/7");

        assertEquals(0, res.newlyAssignedCount());
        assertEquals(1, res.reassignedCount());
        assertEquals(staffB.getUserID(), staleOrder.getAssignedStaff().getUserID());
        verify(historyRepository).save(any(OrderStatusHistory.class));
    }

    @Test
    void autoDispatchAndRebalance_movesOrderImmediatelyWhenStaffBIsFreeAndStaffAHasMultiplePending() {
        User staffA = staff(2, "staffA", "Ông A");
        User staffB = staff(3, "staffB", "Ông B");

        StoreSetting setting = new StoreSetting();
        setting.setAutoAssignOrders(true);
        setting.setAutoReassignMinutes(30); // chưa quá 30 phút nhưng Ông B đang 0 đơn, Ông A đang 2 đơn
        when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(setting));
        when(userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("STAFF")))
                .thenReturn(List.of(staffA, staffB));

        Order o1 = pendingConfirmOrder(601, staffA, LocalDateTime.now().minusMinutes(2));
        Order o2 = pendingConfirmOrder(602, staffA, LocalDateTime.now().minusMinutes(1));
        when(orderRepository.findAllPrioritized()).thenReturn(List.of(o1, o2));

        OrderService.AutoDispatchResult res = orderServiceImpl.autoDispatchAndRebalance(false, "Hệ thống 24/7");

        assertEquals(1, res.reassignedCount());
        assertEquals(staffB.getUserID(), o1.getAssignedStaff().getUserID());
        assertEquals(staffA.getUserID(), o2.getAssignedStaff().getUserID());
    }

    @Test
    void autoDispatchAndRebalance_respectsDisabledToggleUnlessManualForce() {
        StoreSetting setting = new StoreSetting();
        setting.setAutoAssignOrders(false);
        setting.setAutoReassignMinutes(5);
        when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(setting));

        OrderService.AutoDispatchResult skipped = orderServiceImpl.autoDispatchAndRebalance(false, "Scheduler");
        assertEquals(0, skipped.totalMoved());
        verify(orderRepository, never()).findAllPrioritized();
    }

    @Test
    void aiOrderAgent_asksVariantQuantityShippingPaymentAndPlacesRealOrder() {
        Product fridge = new Product();
        fridge.setProductID(28);
        fridge.setName("Tủ Lạnh Hitachi Inverter 569 Lít");
        fridge.setPrice(new BigDecimal("24890000"));
        fridge.setStock(15);
        fridge.setIsActive(true);

        ProductVariant v1 = new ProductVariant();
        v1.setVariantID(101);
        v1.setVariantName("569 Lít - Đen Gương");
        v1.setAttributeSize("569 Lít");
        v1.setAttributeColor("Đen Gương");
        v1.setPrice(new BigDecimal("24890000"));
        v1.setStock(9);

        ProductVariant v2 = new ProductVariant();
        v2.setVariantID(102);
        v2.setVariantName("569 Lít - Bạc Inox");
        v2.setAttributeSize("569 Lít");
        v2.setAttributeColor("Bạc Inox");
        v2.setPrice(new BigDecimal("24990000"));
        v2.setStock(8);
        fridge.setVariants(List.of(v1, v2));

        User customer = new User();
        customer.setUserID(15);
        customer.setUsername("tuananh");
        customer.setFullName("Tuấn Anh");
        customer.setPhone("0987398292");

        SupportTicket ticket = new SupportTicket();
        ticket.setTicketID(77);
        ticket.setCustomer(customer);

        // Bước 1: Khách vừa hỏi tủ lạnh Hitachi xong -> nhắn "lên đơn giúp mình"
        var step1 = orderAgentService.tryHandleOrderingFlow(
                ticket, customer, "Lên đơn giúp mình", "len don giup minh", " len don giup minh ",
                List.of(fridge), List.of(), fridge);
        assertTrue(step1.isPresent());
        assertEquals(SupportAiOrderAgentService.STATE_AWAITING_VARIANT, ticket.getAiOrderState());
        assertTrue(step1.get().replyText().contains("569 Lít - Đen Gương"));

        // Bước 2: Khách chọn biến thể số 1 và số lượng 2 cái trong cùng 1 câu
        var step2 = orderAgentService.tryHandleOrderingFlow(
                ticket, customer, "Chọn bản 1, số lượng 2 cái", "chon ban 1 so luong 2 cai", " chon ban 1 so luong 2 cai ",
                List.of(fridge), List.of(), fridge);
        assertTrue(step2.isPresent());
        assertEquals(101, ticket.getAiOrderVariantId());
        assertEquals(2, ticket.getAiOrderQuantity());
        assertEquals(SupportAiOrderAgentService.STATE_AWAITING_SHIPPING, ticket.getAiOrderState());

        // Bước 3: Khách nhắn địa chỉ + thanh toán COD -> chuyển sang chờ xác nhận
        var step3 = orderAgentService.tryHandleOrderingFlow(
                ticket, customer, "Giao về 134 Nguyễn Thái Học, Q1, TP.HCM, thanh toán COD",
                "giao ve 134 nguyen thai hoc q1 tp hcm thanh toan cod",
                " giao ve 134 nguyen thai hoc q1 tp hcm thanh toan cod ",
                List.of(fridge), List.of(), fridge);
        assertTrue(step3.isPresent());
        assertEquals(SupportAiOrderAgentService.STATE_AWAITING_CONFIRM, ticket.getAiOrderState());
        assertTrue(step3.get().replyText().contains("XÁC NHẬN THÔNG TIN LÊN ĐƠN"));

        // Bước 4: Khách nhắn "Xác nhận" -> Agent tự động tạo đơn hàng thật!
        Order createdOrder = new Order();
        createdOrder.setOrderID(4200);
        createdOrder.setTotalAmount(new BigDecimal("49780000"));
        createdOrder.setAssignedStaff(staff(3, "staffB", "Hoàng Bách Tùng"));

        when(mockOrderService.checkout(eq(15), any(Cart.class), anyString(), eq("CASH"), isNull()))
                .thenReturn(createdOrder);
        when(mockOrderService.confirmCheckoutOrder(4200, 15)).thenReturn(createdOrder);

        var step4 = orderAgentService.tryHandleOrderingFlow(
                ticket, customer, "Xác nhận chốt đơn", "xac nhan chot don", " xac nhan chot don ",
                List.of(fridge), List.of(), fridge);
        assertTrue(step4.isPresent());
        assertTrue(step4.get().replyText().contains("#4200"));
        assertTrue(step4.get().replyText().contains("/orders/4200"));
        assertFalse(ticket.hasActiveAiOrderDraft());

        ArgumentCaptor<Cart> cartCaptor = ArgumentCaptor.forClass(Cart.class);
        verify(mockOrderService).checkout(eq(15), cartCaptor.capture(), anyString(), eq("CASH"), isNull());
        assertEquals(2, cartCaptor.getValue().getTotalItems());
        verify(mockOrderService).confirmCheckoutOrder(4200, 15);
    }

    @Test
    void aiOrderAgent_handlesCancelMidFlowCleanly() {
        User customer = new User();
        customer.setUserID(15);
        SupportTicket ticket = new SupportTicket();
        ticket.setTicketID(88);
        ticket.setAiOrderState(SupportAiOrderAgentService.STATE_AWAITING_QUANTITY);
        ticket.setAiOrderProductId(28);

        var res = orderAgentService.tryHandleOrderingFlow(
                ticket, customer, "Thôi hủy đặt giúp mình", "thoi huy dat giup minh", " thoi huy dat giup minh ",
                List.of(), List.of(), null);
        assertTrue(res.isPresent());
        assertFalse(ticket.hasActiveAiOrderDraft());
        assertTrue(res.get().replyText().toLowerCase().contains("hủy"));
    }

    @Test
    void autoProcessPendingOrdersByAgent_onlyConfirmsOverduePendingConfirmationAndLeavesShippingAndCompletionManual() {
        User staffA = staff(2, "staffA", "Ông A");
        StoreSetting setting = new StoreSetting();
        setting.setAutoProcessOrders(true);
        setting.setAutoProcessDelayMinutes(1);
        when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(setting));

        // Đơn 701: Chờ xác nhận đã quá 2 phút -> AI Agent tự động duyệt sang Chờ xử lý (PENDING)
        Order waitingConfirm = pendingConfirmOrder(701, staffA, LocalDateTime.now().minusMinutes(2));
        waitingConfirm.setStatusUpdatedAt(LocalDateTime.now().minusMinutes(2));

        // Đơn 702: Chờ xử lý (PENDING) -> BẮT BUỘC giữ nguyên để nhân viên đóng gói & bàn giao vận chuyển thủ công
        Order waitingPack = pendingConfirmOrder(702, staffA, LocalDateTime.now().minusMinutes(5));
        waitingPack.setStatus("PENDING");
        waitingPack.setStatusUpdatedAt(LocalDateTime.now().minusMinutes(3));

        // Đơn 704: Đang giao (SHIPPING) -> BẮT BUỘC giữ nguyên để nhân viên xác nhận giao thành công & thu tiền thật
        Order shipping = pendingConfirmOrder(704, staffA, LocalDateTime.now().minusMinutes(10));
        shipping.setStatus("SHIPPING");
        shipping.setStatusUpdatedAt(LocalDateTime.now().minusMinutes(5));

        // Đơn 703: Mới đặt 10 giây trước -> Chưa hết ~1 phút nên giữ nguyên để khách kịp hủy nếu đổi ý
        Order brandNew = pendingConfirmOrder(703, staffA, LocalDateTime.now().minusSeconds(10));
        brandNew.setStatusUpdatedAt(LocalDateTime.now().minusSeconds(10));

        when(orderRepository.findAllPrioritized()).thenReturn(List.of(waitingConfirm, waitingPack, shipping, brandNew));

        List<OrderService.AgentOrderAction> actions =
                orderServiceImpl.autoProcessPendingOrdersByAgent(false, "🤖 AI Agent FlareHub");

        assertEquals(1, actions.size());
        assertEquals(701, actions.get(0).orderId());
        assertEquals("PENDING", waitingConfirm.getStatus());
        assertEquals("PENDING", waitingPack.getStatus());
        assertEquals("SHIPPING", shipping.getStatus());
        assertEquals("PENDING_CONFIRMATION", brandNew.getStatus());
        verify(historyRepository, times(1)).save(any(OrderStatusHistory.class));
    }

    @Test
    void aiOrderAgent_switchesAwayFromOldSoundbarDraftWhenCustomerAsksForAirConditioner() {
        Product soundbar = new Product();
        soundbar.setProductID(10);
        soundbar.setName("Loa Thanh Soundbar Samsung Chuẩn 3.1.2 Kênh");
        soundbar.setPrice(new BigDecimal("4890000"));
        soundbar.setStock(19);
        soundbar.setIsActive(true);

        Product ac1 = new Product();
        ac1.setProductID(31);
        ac1.setName("Điều Hòa Daikin Inverter 1.5 HP FTKB35YVMV");
        ac1.setPrice(new BigDecimal("11490000"));
        ac1.setStock(12);
        ac1.setIsActive(true);

        Product ac2 = new Product();
        ac2.setProductID(32);
        ac2.setName("Điều Hòa Panasonic Inverter 1 HP CU/CS-PU9ZKH");
        ac2.setPrice(new BigDecimal("9990000"));
        ac2.setStock(10);
        ac2.setIsActive(true);

        User customer = new User();
        customer.setUserID(15);
        customer.setUsername("tuananh");

        SupportTicket ticket = new SupportTicket();
        ticket.setTicketID(99);
        ticket.setCustomer(customer);
        ticket.setAiOrderState(SupportAiOrderAgentService.STATE_AWAITING_VARIANT);
        ticket.setAiOrderProductId(10); // Đang kẹt nháp cũ là Loa Soundbar

        var res = orderAgentService.tryHandleOrderingFlow(
                ticket, customer,
                "tôi đang muốn mua điều hòa cơ mà",
                "toi dang muon mua dieu hoa co ma",
                " toi dang muon mua dieu hoa co ma ",
                List.of(soundbar, ac1, ac2),
                List.of(ac1, ac2),
                soundbar);

        assertTrue(res.isPresent());
        assertFalse(res.get().replyText().contains("Soundbar"), "Không được trả lời biến thể Loa Soundbar cũ");
        assertTrue(res.get().replyText().contains("Điều Hòa Daikin"));
        assertTrue(res.get().replyText().contains("Điều Hòa Panasonic"));
        assertEquals(SupportAiOrderAgentService.STATE_AWAITING_PRODUCT, ticket.getAiOrderState());
        assertNull(ticket.getAiOrderProductId());
    }

    @Test
    void findBestVoucher_picksHighestPublicVoucherAndProtectsOtherUsersPrivateVouchers() {
        VoucherRepository voucherRepo = mock(VoucherRepository.class);
        VoucherServiceImpl voucherSvc = new VoucherServiceImpl();
        ReflectionTestUtils.setField(voucherSvc, "voucherRepository", voucherRepo);

        OrderController ctrl = new OrderController();
        ReflectionTestUtils.setField(ctrl, "voucherRepository", voucherRepo);
        ReflectionTestUtils.setField(ctrl, "voucherService", voucherSvc);
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);

        User cust = new User();
        cust.setUserID(20);
        cust.setUsername("khachdemo");
        when(userRepository.findByUsername("khachdemo")).thenReturn(Optional.of(cust));

        Voucher vPublicSmall = new Voucher();
        vPublicSmall.setCode("SALE200K");
        vPublicSmall.setDiscountType("AMOUNT");
        vPublicSmall.setDiscountValue(new BigDecimal("200000"));
        vPublicSmall.setMinOrderAmount(new BigDecimal("1000000"));
        vPublicSmall.setQuantity(100);
        vPublicSmall.setUsedCount(5);
        vPublicSmall.setActive(true);

        Voucher vPublicBig = new Voucher();
        vPublicBig.setCode("GIAM10");
        vPublicBig.setDiscountType("PERCENT");
        vPublicBig.setDiscountValue(new BigDecimal("10"));
        vPublicBig.setMaxDiscount(new BigDecimal("1000000"));
        vPublicBig.setMinOrderAmount(new BigDecimal("5000000"));
        vPublicBig.setQuantity(100);
        vPublicBig.setUsedCount(1);
        vPublicBig.setActive(true);

        Voucher vOtherPrivate = new Voucher();
        vOtherPrivate.setCode("TRADEIN-OTHER999");
        vOtherPrivate.setDiscountType("AMOUNT");
        vOtherPrivate.setDiscountValue(new BigDecimal("5000000"));
        vOtherPrivate.setMinOrderAmount(BigDecimal.ZERO);
        vOtherPrivate.setQuantity(1);
        vOtherPrivate.setUsedCount(0);
        vOtherPrivate.setActive(true);

        when(voucherRepo.findAll()).thenReturn(List.of(vPublicSmall, vPublicBig, vOtherPrivate));

        Cart cart = new Cart();
        cart.addItem(new CartItem(1, 1, "Tivi 55 inch", "Đen", new BigDecimal("12000000"), 1, null));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("cart", cart);

        var auth = new UsernamePasswordAuthenticationToken("khachdemo", "N/A");
        var best = ctrl.findBestVoucher(session, auth);

        assertEquals(Boolean.TRUE, best.get("found"));
        assertEquals("GIAM10", best.get("code"));
        assertEquals(new BigDecimal("1000000"), best.get("discount"));
    }

    @Test
    void autoProcessPendingOrdersByAgent_givesCustomerFullMinuteGracePeriodToCancel() {
        User staffA = staff(2, "staffA", "Ông A");
        StoreSetting setting = new StoreSetting();
        setting.setAutoProcessOrders(true);
        setting.setAutoProcessDelayMinutes(1);
        when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(setting));

        // Đơn mới đặt 50 giây trước -> CHƯA quá 75s dự phòng nên Agent KHÔNG được tự xác nhận sớm (để khách kịp hủy)
        Order recentConfirm = pendingConfirmOrder(801, staffA, LocalDateTime.now().minusSeconds(50));
        recentConfirm.setStatusUpdatedAt(LocalDateTime.now().minusSeconds(50));

        when(orderRepository.findAllPrioritized()).thenReturn(List.of(recentConfirm));
        List<OrderService.AgentOrderAction> actions =
                orderServiceImpl.autoProcessPendingOrdersByAgent(false, "🤖 AI Agent FlareHub");

        assertTrue(actions.isEmpty());
        assertEquals("PENDING_CONFIRMATION", recentConfirm.getStatus());
    }
}
