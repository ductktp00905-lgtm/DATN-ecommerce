package com.example.DATN.controller;

import com.example.DATN.config.VnPayAbandonedOrderInterceptor;
import com.example.DATN.controller.admin.AdminAccessDeniedController;
import com.example.DATN.controller.admin.AdminLiveNotificationController;
import com.example.DATN.controller.admin.AdminOrderController;
import com.example.DATN.controller.admin.AdminSupportController;
import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.entity.Category;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductReview;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.TradeInRequest;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.service.SupportAiAssistantService;
import com.example.DATN.service.SupportChatService;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.repository.TradeInRequestRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.VoucherRepository;
import com.example.DATN.service.OrderService;
import com.example.DATN.service.ProductService;
import com.example.DATN.service.impl.OrderServiceImpl;
import com.example.DATN.service.impl.VoucherServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SecurityCartAndVnPayTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Mock
    private ProductService productService;

    @Mock
    private ProductVariantRepository productVariantRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OrderService mockOrderService;

    @InjectMocks
    private OrderServiceImpl orderServiceImpl;

    @Test
    void staffCannotDistributeOrAssignOrders_adminCan() {
        AdminOrderController controller = new AdminOrderController();
        ReflectionTestUtils.setField(controller, "orderService", mockOrderService);
        ReflectionTestUtils.setField(controller, "paymentRepository", paymentRepository);
        ReflectionTestUtils.setField(controller, "userRepository", userRepository);
        ReflectionTestUtils.setField(controller, "orderRepository", orderRepository);

        var staffAuth = new UsernamePasswordAuthenticationToken(
                "hoangbachtung", "N/A", List.of(new SimpleGrantedAuthority("ROLE_STAFF")));
        var adminAuth = new UsernamePasswordAuthenticationToken(
                "admin", "N/A", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        RedirectAttributesModelMap staffRa = new RedirectAttributesModelMap();
        controller.distributeOrders(staffAuth, staffAuth, staffRa);
        assertTrue(staffRa.getFlashAttributes().containsKey("errorMessage"));
        verify(mockOrderService, never()).distributeUnassignedOrders(any());

        RedirectAttributesModelMap staffAssignRa = new RedirectAttributesModelMap();
        controller.assignOrder(4122, 2, "LIST", staffAuth, staffAuth, staffAssignRa);
        assertTrue(staffAssignRa.getFlashAttributes().containsKey("errorMessage"));
        verify(mockOrderService, never()).assignOrder(anyInt(), any(), any());

        when(mockOrderService.distributeUnassignedOrders("admin")).thenReturn(3);
        RedirectAttributesModelMap adminRa = new RedirectAttributesModelMap();
        controller.distributeOrders(adminAuth, adminAuth, adminRa);
        assertTrue(adminRa.getFlashAttributes().containsKey("successMessage"));
        verify(mockOrderService, times(1)).distributeUnassignedOrders("admin");

        when(mockOrderService.getAllPrioritized()).thenReturn(List.of());
        when(userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(anyList())).thenReturn(List.of());
        Model staffModel = new ExtendedModelMap();
        controller.list("ALL", "ALL", null, 1, 10, staffAuth, staffAuth, staffModel);
        assertEquals(false, staffModel.getAttribute("isAdmin"));
    }

    @Test
    void addToCartAjax_returnsUpdatedTotalItemsImmediately() {
        CartController cartController = new CartController();
        ReflectionTestUtils.setField(cartController, "productService", productService);
        ReflectionTestUtils.setField(cartController, "variantRepository", productVariantRepository);

        Product p = new Product();
        p.setProductID(10);
        p.setName("Điều hòa LG Inverter");
        p.setPrice(new BigDecimal("10990000"));
        p.setStock(15);
        p.setIsActive(true);
        when(productService.getById(10)).thenReturn(p);

        MockHttpSession session = new MockHttpSession();
        ResponseEntity<Map<String, Object>> r1 = cartController.addToCartAjax(10, null, 1, null, null, session);
        assertEquals(200, r1.getStatusCode().value());
        assertEquals(1, r1.getBody().get("cartCount"));

        ResponseEntity<Map<String, Object>> r2 = cartController.addToCartAjax(10, null, 2, null, null, session);
        assertEquals(200, r2.getStatusCode().value());
        assertEquals(3, r2.getBody().get("cartCount"));
    }

    @Test
    void cancelAbandonedVnPayOrder_cancelsPendingVnPayAndSkipsCodOrPaid() {
        Order vnpayOrder = new Order();
        vnpayOrder.setOrderID(5001);
        vnpayOrder.setStatus("PENDING_CONFIRMATION");
        vnpayOrder.setOrderDetails(List.of());

        Payment pendingVnpay = new Payment();
        pendingVnpay.setOrder(vnpayOrder);
        pendingVnpay.setMethod("VNPAY");
        pendingVnpay.setStatus("PENDING");

        when(orderRepository.findById(5001)).thenReturn(Optional.of(vnpayOrder));
        when(paymentRepository.findByOrder_OrderID(5001)).thenReturn(pendingVnpay);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        boolean cancelled = orderServiceImpl.cancelAbandonedVnPayOrder(5001, "Khách tắt tab VNPay");
        assertTrue(cancelled);
        assertEquals("CANCELLED", vnpayOrder.getStatus());
        assertEquals("CANCELLED", pendingVnpay.getStatus());
        verify(orderStatusHistoryRepository, times(1)).save(any(OrderStatusHistory.class));

        // COD order must NEVER be cancelled by VNPay abandonment logic
        Order codOrder = new Order();
        codOrder.setOrderID(5002);
        codOrder.setStatus("PENDING_CONFIRMATION");
        Payment codPayment = new Payment();
        codPayment.setOrder(codOrder);
        codPayment.setMethod("CASH");
        codPayment.setStatus("PENDING");

        when(orderRepository.findById(5002)).thenReturn(Optional.of(codOrder));
        when(paymentRepository.findByOrder_OrderID(5002)).thenReturn(codPayment);
        assertFalse(orderServiceImpl.cancelAbandonedVnPayOrder(5002, "test"));
        assertEquals("PENDING_CONFIRMATION", codOrder.getStatus());
    }

    @Test
    void vnPayAbandonedInterceptor_cancelsOnPageReturnButIgnoresAjaxPolling() {
        VnPayAbandonedOrderInterceptor interceptor = new VnPayAbandonedOrderInterceptor();
        ReflectionTestUtils.setField(interceptor, "orderService", mockOrderService);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(OrderController.SESSION_PENDING_VNPAY_ORDER_ID, 5001);

        // 1. Background AJAX poll must NOT cancel
        MockHttpServletRequest ajaxReq = new MockHttpServletRequest("GET", "/support/chat/poll");
        ajaxReq.setSession(session);
        ajaxReq.addHeader("X-Requested-With", "XMLHttpRequest");
        interceptor.preHandle(ajaxReq, new MockHttpServletResponse(), new Object());
        verify(mockOrderService, never()).cancelAbandonedVnPayOrder(anyInt(), anyString());
        assertEquals(5001, session.getAttribute(OrderController.SESSION_PENDING_VNPAY_ORDER_ID));

        // 2. Real browser navigation back to FlareHub MUST cancel immediately
        MockHttpServletRequest pageReq = new MockHttpServletRequest("GET", "/orders/history");
        pageReq.setSession(session);
        pageReq.addHeader("Accept", "text/html,application/xhtml+xml");
        interceptor.preHandle(pageReq, new MockHttpServletResponse(), new Object());
        verify(mockOrderService, times(1)).cancelAbandonedVnPayOrder(eq(5001), anyString());
        assertNull(session.getAttribute(OrderController.SESSION_PENDING_VNPAY_ORDER_ID));
    }

    @Test
    void cancelExpiredUnpaidVnPayOrders_cancelsOnlyOrdersOlderThanTimeout() {
        Order oldOrder = new Order();
        oldOrder.setOrderID(6001);
        oldOrder.setStatus("PENDING_CONFIRMATION");
        oldOrder.setOrderDate(LocalDateTime.now().minusMinutes(5));
        oldOrder.setOrderDetails(List.of());

        Payment oldPay = new Payment();
        oldPay.setOrder(oldOrder);
        oldPay.setMethod("VNPAY");
        oldPay.setStatus("PENDING");

        Order freshOrder = new Order();
        freshOrder.setOrderID(6002);
        freshOrder.setStatus("PENDING_CONFIRMATION");
        freshOrder.setOrderDate(LocalDateTime.now().minusSeconds(20));
        freshOrder.setOrderDetails(List.of());

        Payment freshPay = new Payment();
        freshPay.setOrder(freshOrder);
        freshPay.setMethod("VNPAY");
        freshPay.setStatus("PENDING");

        when(paymentRepository.findByMethodAndStatus("VNPAY", "PENDING")).thenReturn(List.of(oldPay, freshPay));
        when(orderRepository.findById(6001)).thenReturn(Optional.of(oldOrder));
        when(paymentRepository.findByOrder_OrderID(6001)).thenReturn(oldPay);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        int count = orderServiceImpl.cancelExpiredUnpaidVnPayOrders(3);
        assertEquals(1, count);
        assertEquals("CANCELLED", oldOrder.getStatus());
        assertEquals("PENDING_CONFIRMATION", freshOrder.getStatus());
    }

    @Test
    void cancelAbandonedCheckoutOrder_cancelsUnconfirmedCodButProtectsConfirmedCod() {
        Order unconfirmedCod = new Order();
        unconfirmedCod.setOrderID(7001);
        unconfirmedCod.setStatus("PENDING_CONFIRMATION");
        unconfirmedCod.setCheckoutConfirmed(false);
        unconfirmedCod.setOrderDetails(List.of());

        Payment codPay = new Payment();
        codPay.setOrder(unconfirmedCod);
        codPay.setMethod("CASH");
        codPay.setStatus("PENDING");

        when(orderRepository.findById(7001)).thenReturn(Optional.of(unconfirmedCod));
        when(paymentRepository.findByOrder_OrderID(7001)).thenReturn(codPay);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        assertTrue(orderServiceImpl.cancelAbandonedCheckoutOrder(7001, "Khách tắt tab COD"));
        assertEquals("CANCELLED", unconfirmedCod.getStatus());
        assertEquals("CANCELLED", codPay.getStatus());

        // Confirmed COD order must NEVER be auto-cancelled
        Order confirmedCod = new Order();
        confirmedCod.setOrderID(7002);
        confirmedCod.setStatus("PENDING_CONFIRMATION");
        confirmedCod.setCheckoutConfirmed(true);
        when(orderRepository.findById(7002)).thenReturn(Optional.of(confirmedCod));
        assertFalse(orderServiceImpl.cancelAbandonedCheckoutOrder(7002, "test"));
        assertEquals("PENDING_CONFIRMATION", confirmedCod.getStatus());
    }

    @Test
    void confirmCheckoutOrder_marksOrderConfirmed() {
        User customer = new User();
        customer.setUserID(5);
        customer.setUsername("tungbach");
        customer.setFullName("Tùng Bách");

        Order codOrder = new Order();
        codOrder.setOrderID(7003);
        codOrder.setUser(customer);
        codOrder.setStatus("PENDING_CONFIRMATION");
        codOrder.setCheckoutConfirmed(false);

        when(orderRepository.findById(7003)).thenReturn(Optional.of(codOrder));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order confirmed = orderServiceImpl.confirmCheckoutOrder(7003, 5);
        assertEquals(Boolean.TRUE, confirmed.getCheckoutConfirmed());
        assertEquals("PENDING_CONFIRMATION", confirmed.getStatus());
        verify(orderStatusHistoryRepository, times(1)).save(any(OrderStatusHistory.class));
    }

    @Test
    void recordAbandonedDraftOrder_createsCancelledOrderWithoutReducingStock() {
        User customer = new User();
        customer.setUserID(5);
        customer.setUsername("tungbach");

        Product p = new Product();
        p.setProductID(10);
        p.setName("Tivi Samsung 4K");
        p.setPrice(new BigDecimal("12000000"));
        p.setStock(5);

        Cart cart = new Cart();
        cart.addItem(new CartItem(10, null, "Tivi Samsung 4K", "55 inch", new BigDecimal("12000000"), 1, null));

        when(userRepository.findById(5)).thenReturn(Optional.of(customer));
        when(productService.getById(10)).thenReturn(p);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setOrderID(8001);
            return o;
        });

        Order cancelled = orderServiceImpl.recordAbandonedDraftOrder(
                5, cart, "Quận 7, TPHCM", "CASH", "Khách tắt tab khi đang thao tác đặt hàng");

        assertNotNull(cancelled);
        assertEquals("CANCELLED", cancelled.getStatus());
        assertEquals(new BigDecimal("12000000"), cancelled.getTotalAmount());
        verify(productService, never()).reduceStock(anyInt(), anyInt());
        verify(paymentRepository, times(1)).save(any(Payment.class));
        verify(orderStatusHistoryRepository, times(1)).save(any(OrderStatusHistory.class));
    }

    @Test
    void interceptor_cancelsPendingCheckoutOrderForCodOnPageReturn() {
        VnPayAbandonedOrderInterceptor interceptor = new VnPayAbandonedOrderInterceptor();
        ReflectionTestUtils.setField(interceptor, "orderService", mockOrderService);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(OrderController.SESSION_PENDING_CHECKOUT_ORDER_ID, 7001);

        MockHttpServletRequest pageReq = new MockHttpServletRequest("GET", "/products");
        pageReq.setSession(session);
        pageReq.addHeader("Accept", "text/html");

        interceptor.preHandle(pageReq, new MockHttpServletResponse(), new Object());

        verify(mockOrderService, times(1)).cancelAbandonedCheckoutOrder(eq(7001), anyString());
        assertNull(session.getAttribute(OrderController.SESSION_PENDING_CHECKOUT_ORDER_ID));
    }

    @Test
    void staffCanSwitchGeminiModel_customerCannot() {
        SupportAiAssistantService aiService = mock(SupportAiAssistantService.class);
        AdminSupportController supportController = new AdminSupportController();
        ReflectionTestUtils.setField(supportController, "userRepository", userRepository);
        ReflectionTestUtils.setField(supportController, "aiAssistantService", aiService);

        User staff = new User();
        staff.setUserID(2);
        staff.setUsername("hoangbachtung");
        staff.setRole("STAFF");

        when(userRepository.findByUsername("hoangbachtung")).thenReturn(Optional.of(staff));
        when(aiService.isGeminiConfigured()).thenReturn(true);
        when(aiService.testGeminiConnection()).thenReturn("OK:Xin chào");

        var staffPrincipal = new UsernamePasswordAuthenticationToken("hoangbachtung", "N/A");
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = supportController.updateAiConfig(null, "gemini-2.5-flash-lite", "save", staffPrincipal, ra);

        assertEquals("redirect:/admin/support", view);
        verify(aiService, times(1)).updateGeminiConfig(null, "gemini-2.5-flash-lite");
        assertTrue(ra.getFlashAttributes().containsKey("successMessage"));

        User customer = new User();
        customer.setUserID(9);
        customer.setUsername("khach");
        customer.setRole("CUSTOMER");
        when(userRepository.findByUsername("khach")).thenReturn(Optional.of(customer));
        RedirectAttributesModelMap custRa = new RedirectAttributesModelMap();
        supportController.updateAiConfig(null, "auto", "save",
                new UsernamePasswordAuthenticationToken("khach", "N/A"), custRa);
        assertTrue(custRa.getFlashAttributes().containsKey("errorMessage"));
    }

    @Test
    void adminAccessDeniedController_resolvesFeatureNamesAndActiveSidebarMenu() {
        AdminAccessDeniedController controller = new AdminAccessDeniedController();

        Model m1 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/store-settings", m1));
        assertEquals("Cửa hàng & Map", m1.getAttribute("featureName"));
        assertEquals("store", m1.getAttribute("activeMenu"));

        Model m2 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/users", m2));
        assertEquals("Quản lý Người dùng", m2.getAttribute("featureName"));
        assertEquals("users", m2.getAttribute("activeMenu"));

        Model m3 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/system/reset", m3));
        assertEquals("Reset dữ liệu hệ thống", m3.getAttribute("featureName"));
        assertEquals("reset", m3.getAttribute("activeMenu"));

        Model m4 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/products/new", m4));
        assertEquals("Thêm sản phẩm mới", m4.getAttribute("featureName"));
        assertEquals("products", m4.getAttribute("activeMenu"));

        Model m5 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/categories/edit/1", m5));
        assertEquals("Sửa danh mục sản phẩm", m5.getAttribute("featureName"));
        assertEquals("products", m5.getAttribute("activeMenu"));

        Model m6 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/categories/delete/1", m6));
        assertEquals("Xóa danh mục sản phẩm", m6.getAttribute("featureName"));
        assertEquals("products", m6.getAttribute("activeMenu"));

        Model m7 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/products/delete/5", m7));
        assertEquals("Ẩn / Xóa sản phẩm", m7.getAttribute("featureName"));
        assertEquals("products", m7.getAttribute("activeMenu"));

        Model m8 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/vouchers/new", m8));
        assertEquals("Thêm voucher mới", m8.getAttribute("featureName"));
        assertEquals("vouchers", m8.getAttribute("activeMenu"));

        Model m9 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/vouchers/edit/2", m9));
        assertEquals("Sửa mã khuyến mãi (Voucher)", m9.getAttribute("featureName"));
        assertEquals("vouchers", m9.getAttribute("activeMenu"));

        Model m10 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/vouchers/toggle/2", m10));
        assertEquals("Bật / Tắt mã khuyến mãi (Voucher)", m10.getAttribute("featureName"));
        assertEquals("vouchers", m10.getAttribute("activeMenu"));

        Model m11 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/inventory/restock", m11));
        assertEquals("Nhập kho hàng hóa", m11.getAttribute("featureName"));
        assertEquals("inventory", m11.getAttribute("activeMenu"));

        Model m12 = new ExtendedModelMap();
        assertEquals("admin/access-denied", controller.accessDenied("/admin/inventory/export", m12));
        assertEquals("Xuất / Hủy kho hàng hóa", m12.getAttribute("featureName"));
        assertEquals("inventory", m12.getAttribute("activeMenu"));
    }

    @Test
    void adminSupportPollAndReplyAjax_returnLiveTicketsAndMessages() {
        SupportTicketRepository ticketRepo = mock(SupportTicketRepository.class);
        SupportMessageRepository msgRepo = mock(SupportMessageRepository.class);
        ProductRepository prodRepo = mock(ProductRepository.class);
        SupportChatService chatSvc = mock(SupportChatService.class);

        AdminSupportController ctrl = new AdminSupportController();
        ReflectionTestUtils.setField(ctrl, "ticketRepository", ticketRepo);
        ReflectionTestUtils.setField(ctrl, "messageRepository", msgRepo);
        ReflectionTestUtils.setField(ctrl, "productRepository", prodRepo);
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);
        ReflectionTestUtils.setField(ctrl, "supportChatService", chatSvc);

        User staff = new User();
        staff.setUserID(2);
        staff.setUsername("hoangbachtung");
        staff.setFullName("Hoàng Bách Tùng");
        staff.setRole("STAFF");

        SupportTicket ticket = new SupportTicket();
        ticket.setTicketID(1002);
        ticket.setCustomerName("Tùng Bách");
        ticket.setStatus("OPEN");
        ticket.setAssignedStaff(staff);
        ticket.setUpdatedAt(LocalDateTime.now());

        SupportMessage msg = new SupportMessage();
        msg.setMessageID(55);
        msg.setTicket(ticket);
        msg.setSenderType("CUSTOMER");
        msg.setSenderName("Tùng Bách");
        msg.setContent("shop đang có ưu đãi gì không");
        msg.setCreatedAt(LocalDateTime.now());

        when(userRepository.findByUsername("hoangbachtung")).thenReturn(Optional.of(staff));
        when(ticketRepo.findByAssignedStaff_UserIDOrderByUpdatedAtDesc(2)).thenReturn(List.of(ticket));
        when(ticketRepo.findById(1002)).thenReturn(Optional.of(ticket));
        when(msgRepo.findByTicket_TicketIDOrderByCreatedAtAsc(1002)).thenReturn(List.of(msg));

        var staffPrincipal = new UsernamePasswordAuthenticationToken("hoangbachtung", "N/A");
        Map<String, Object> polled = ctrl.poll(1002, "ALL", staffPrincipal);
        assertEquals(1, polled.get("ticketCount"));
        List<?> messages = (List<?>) polled.get("messages");
        assertEquals(1, messages.size());

        Map<String, Object> replyRes = ctrl.replyAjax(1002, "Dạ hiện có mã GIAM10 ạ", null, "ALL", staffPrincipal);
        assertEquals(Boolean.TRUE, replyRes.get("ok"));
        verify(chatSvc, times(1)).sendStaffReply(1002, staff, "Dạ hiện có mã GIAM10 ạ", null);
    }

    @Test
    void cartSelectiveCheckout_keepsUnselectedItemsInCart() {
        Cart cart = new Cart();
        cart.addItem(new CartItem(16, 35, "Camera Ezviz", "128GB", new BigDecimal("1850000"), 1, null));
        cart.addItem(new CartItem(8, 18, "Điều Hòa Daikin", "1.0 HP", new BigDecimal("9290000"), 1, null));

        Cart selectedSubCart = cart.createSubCart(List.of("16_35"));
        assertEquals(1, selectedSubCart.getItems().size());
        assertEquals(new BigDecimal("1850000"), selectedSubCart.getTotalAmount());

        cart.removeItemsByKeys(List.of("16_35"));
        assertEquals(1, cart.getItems().size());
        assertTrue(cart.getItems().containsKey("8_18"));
        assertFalse(cart.getItems().containsKey("16_35"));
        assertEquals(new BigDecimal("9290000"), cart.getTotalAmount());
    }

    @Test
    void adminOrders_hidesUnconfirmedOrdersUntilCustomerConfirms() {
        AdminOrderController controller = new AdminOrderController();
        ReflectionTestUtils.setField(controller, "orderService", mockOrderService);
        ReflectionTestUtils.setField(controller, "paymentRepository", paymentRepository);
        ReflectionTestUtils.setField(controller, "userRepository", userRepository);
        ReflectionTestUtils.setField(controller, "orderRepository", orderRepository);

        Order unconfirmed = new Order();
        unconfirmed.setOrderID(4132);
        unconfirmed.setStatus("PENDING_CONFIRMATION");
        unconfirmed.setCheckoutConfirmed(false);

        Order confirmed = new Order();
        confirmed.setOrderID(4133);
        confirmed.setStatus("PENDING_CONFIRMATION");
        confirmed.setCheckoutConfirmed(true);

        when(mockOrderService.getAllPrioritized()).thenReturn(List.of(unconfirmed, confirmed));
        when(userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(anyList())).thenReturn(List.of());

        var adminAuth = new UsernamePasswordAuthenticationToken(
                "admin", "N/A", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        Model model = new ExtendedModelMap();
        controller.list("ALL", "ALL", null, 1, 10, adminAuth, adminAuth, model);

        List<?> visibleOrders = (List<?>) model.getAttribute("orders");
        assertEquals(1, visibleOrders.size());
        assertEquals(4133, ((Order) visibleOrders.get(0)).getOrderID());
        assertEquals(1L, model.getAttribute("pendingConfirmationCount"));

        when(mockOrderService.getById(4132)).thenReturn(unconfirmed);
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String detailView = controller.detail(4132, adminAuth, new ExtendedModelMap(), ra);
        assertEquals("redirect:/admin/orders", detailView);
        assertTrue(ra.getFlashAttributes().containsKey("errorMessage"));
    }

    @Test
    void discardUnconfirmedOrder_deletesDraftCompletelyAndNeverShowsInAdmin() {
        User customer = new User();
        customer.setUserID(5);

        Order draft = new Order();
        draft.setOrderID(4140);
        draft.setUser(customer);
        draft.setStatus("PENDING_CONFIRMATION");
        draft.setCheckoutConfirmed(false);
        draft.setOrderDetails(List.of());

        Payment pay = new Payment();
        pay.setOrder(draft);
        pay.setMethod("CASH");
        pay.setStatus("PENDING");

        when(orderRepository.findById(4140)).thenReturn(Optional.of(draft));
        when(paymentRepository.findByOrder_OrderID(4140)).thenReturn(pay);

        boolean discarded = orderServiceImpl.discardUnconfirmedOrder(4140, 5);
        assertTrue(discarded);
        verify(paymentRepository, times(1)).delete(pay);
        verify(orderStatusHistoryRepository, times(1)).deleteByOrder_OrderID(4140);
        verify(orderRepository, times(1)).delete(draft);

        // Confirmed-then-cancelled order IS visible in admin, while unconfirmed-cancelled is NOT
        Order unconfirmedCancelled = new Order();
        unconfirmedCancelled.setOrderID(4141);
        unconfirmedCancelled.setStatus("CANCELLED");
        unconfirmedCancelled.setCheckoutConfirmed(false);
        assertFalse(unconfirmedCancelled.isVisibleInAdmin());

        Order confirmedThenCancelled = new Order();
        confirmedThenCancelled.setOrderID(4142);
        confirmedThenCancelled.setStatus("CANCELLED");
        confirmedThenCancelled.setCheckoutConfirmed(true);
        assertTrue(confirmedThenCancelled.isVisibleInAdmin());
    }

    @Test
    void adminOrdersLiveSignature_changesImmediatelyWhenCustomerConfirmsNewOrder() {
        AdminOrderController controller = new AdminOrderController();
        ReflectionTestUtils.setField(controller, "orderService", mockOrderService);

        Order pendingDraft = new Order();
        pendingDraft.setOrderID(4145);
        pendingDraft.setStatus("PENDING_CONFIRMATION");
        pendingDraft.setCheckoutConfirmed(false);

        when(mockOrderService.getAllPrioritized()).thenReturn(List.of(pendingDraft));
        Map<String, Object> beforeConfirm = controller.liveSignature(null);
        assertEquals(0, beforeConfirm.get("allCount"));
        assertEquals(0, beforeConfirm.get("latestOrderId"));

        pendingDraft.setCheckoutConfirmed(true);
        Map<String, Object> afterConfirm = controller.liveSignature(null);
        assertEquals(1, afterConfirm.get("allCount"));
        assertEquals(4145, afterConfirm.get("latestOrderId"));
        assertEquals(1L, afterConfirm.get("pendingConfirmationCount"));
        assertNotEquals(beforeConfirm.get("signature"), afterConfirm.get("signature"));
    }

    @Test
    void customerOrdersLiveSignature_changesImmediatelyWhenAdminUpdatesStatus() {
        OrderController orderController = new OrderController();
        ReflectionTestUtils.setField(orderController, "orderService", mockOrderService);
        ReflectionTestUtils.setField(orderController, "userRepository", userRepository);
        ReflectionTestUtils.setField(orderController, "paymentRepository", paymentRepository);

        User customer = new User();
        customer.setUserID(11);
        customer.setUsername("tuananh");

        Order order = new Order();
        order.setOrderID(4130);
        order.setUser(customer);
        order.setStatus("PENDING_CONFIRMATION");
        order.setCheckoutConfirmed(true);

        when(userRepository.findByUsername("tuananh")).thenReturn(Optional.of(customer));
        when(mockOrderService.getOrdersByUser(11)).thenReturn(List.of(order));

        var custAuth = new UsernamePasswordAuthenticationToken(
                "tuananh", "N/A", List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));

        Map<String, Object> sig1 = orderController.customerOrdersLiveSignature(null, "MY", custAuth);
        assertEquals(0, sig1.get("pendingDeliveryConfirmCount"));

        // Admin confirms order -> customer live signature changes immediately
        order.setStatus("PENDING");
        Map<String, Object> sig2 = orderController.customerOrdersLiveSignature(null, "MY", custAuth);
        assertNotEquals(sig1.get("signature"), sig2.get("signature"));

        // Admin marks order COMPLETED -> customer pendingDeliveryConfirmCount increments to 1
        order.setStatus("COMPLETED");
        order.setDeliveryConfirmationStatus("PENDING_CONFIRM");
        Map<String, Object> sig3 = orderController.customerOrdersLiveSignature(null, "MY", custAuth);
        assertNotEquals(sig2.get("signature"), sig3.get("signature"));
        assertEquals(1, sig3.get("pendingDeliveryConfirmCount"));
    }

    @Test
    void crossPageLiveNotifications_reportsNewOrdersReviewsAndMessagesForBothAdminAndCustomer() {
        ProductReviewRepository revRepo = mock(ProductReviewRepository.class);
        SupportMessageRepository msgRepo = mock(SupportMessageRepository.class);
        SupportTicketRepository ticketRepo = mock(SupportTicketRepository.class);

        User customer = new User();
        customer.setUserID(11);
        customer.setUsername("tuananh");
        customer.setFullName("Tuấn Anh");

        User admin = new User();
        admin.setUserID(1);
        admin.setUsername("admin");
        admin.setRole("ADMIN");

        Order confirmedOrder = new Order();
        confirmedOrder.setOrderID(4150);
        confirmedOrder.setUser(customer);
        confirmedOrder.setStatus("PENDING_CONFIRMATION");
        confirmedOrder.setCheckoutConfirmed(true);

        Product prod = new Product();
        prod.setProductID(9);
        prod.setName("Loa Soundbar Samsung");

        ProductReview rev = new ProductReview();
        rev.setReviewID(88);
        rev.setUser(customer);
        rev.setProduct(prod);
        rev.setRating(5);

        SupportTicket ticket = new SupportTicket();
        ticket.setTicketID(1025);
        ticket.setCustomer(customer);

        SupportMessage custMsg = new SupportMessage();
        custMsg.setMessageID(201);
        custMsg.setTicket(ticket);
        custMsg.setSenderType("CUSTOMER");
        custMsg.setSenderName("Tuấn Anh");
        custMsg.setContent("Shop tư vấn giúp em");

        SupportMessage staffMsg = new SupportMessage();
        staffMsg.setMessageID(202);
        staffMsg.setTicket(ticket);
        staffMsg.setSenderType("ADMIN");
        staffMsg.setSenderName("Trịnh Khắc Đức (Admin)");
        staffMsg.setContent("Dạ shop hỗ trợ bạn ngay ạ");

        // 1. Admin cross-page notifications
        AdminLiveNotificationController adminNotifyCtrl = new AdminLiveNotificationController();
        ReflectionTestUtils.setField(adminNotifyCtrl, "orderService", mockOrderService);
        ReflectionTestUtils.setField(adminNotifyCtrl, "reviewRepository", revRepo);
        ReflectionTestUtils.setField(adminNotifyCtrl, "supportMessageRepository", msgRepo);
        ReflectionTestUtils.setField(adminNotifyCtrl, "userRepository", userRepository);

        when(mockOrderService.getAllPrioritized()).thenReturn(List.of(confirmedOrder));
        when(revRepo.findAllByOrderByCreatedDateDesc()).thenReturn(List.of(rev));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(msgRepo.findFirstBySenderTypeOrderByMessageIDDesc("CUSTOMER")).thenReturn(Optional.of(custMsg));

        Map<String, Object> adminRes = adminNotifyCtrl.pollNotifications(new UsernamePasswordAuthenticationToken("admin", "N/A"));
        assertEquals(4150, adminRes.get("latestOrderId"));
        assertEquals(88, adminRes.get("latestReviewId"));
        assertEquals(201, adminRes.get("latestCustomerMsgId"));
        assertEquals(1025, adminRes.get("latestCustomerMsgTicketId"));

        // 2. Customer cross-page notifications
        CustomerLiveNotificationController custNotifyCtrl = new CustomerLiveNotificationController();
        ReflectionTestUtils.setField(custNotifyCtrl, "orderService", mockOrderService);
        ReflectionTestUtils.setField(custNotifyCtrl, "userRepository", userRepository);
        ReflectionTestUtils.setField(custNotifyCtrl, "supportTicketRepository", ticketRepo);
        ReflectionTestUtils.setField(custNotifyCtrl, "supportMessageRepository", msgRepo);
        ReflectionTestUtils.setField(custNotifyCtrl, "reviewRepository", revRepo);

        when(userRepository.findByUsername("tuananh")).thenReturn(Optional.of(customer));
        when(mockOrderService.getOrdersByUser(11)).thenReturn(List.of(confirmedOrder));
        when(ticketRepo.findFirstByCustomer_UserIDOrderByUpdatedAtDesc(11)).thenReturn(Optional.of(ticket));
        when(msgRepo.findFirstByTicket_TicketIDAndSenderTypeInOrderByMessageIDDesc(1025, List.of("ADMIN", "STAFF")))
                .thenReturn(Optional.of(staffMsg));
        when(revRepo.findAll()).thenReturn(List.of(rev));

        var custAuth = new UsernamePasswordAuthenticationToken(
                "tuananh", "N/A", List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
        Map<String, Object> custRes = custNotifyCtrl.pollCustomerNotifications(custAuth, new MockHttpSession());
        assertEquals(true, custRes.get("authenticated"));
        assertEquals(202, custRes.get("latestStaffMsgId"));
        assertEquals(1L, custRes.get("myReviewCount"));
    }

    @Test
    void adminSupportProductSearch_findsProductsAndHighlightsMatchingVariants() {
        ProductRepository prodRepo = mock(ProductRepository.class);
        AdminSupportController ctrl = new AdminSupportController();
        ReflectionTestUtils.setField(ctrl, "productRepository", prodRepo);

        Category fridgeCat = new Category(2, "Tủ lạnh & Tủ đông");
        Product fridge = new Product();
        fridge.setProductID(4);
        fridge.setName("Tủ Lạnh Side By Side Inverter LG 519 Lít");
        fridge.setCategory(fridgeCat);
        fridge.setPrice(new BigDecimal("13990000"));
        fridge.setIsActive(true);

        ProductVariant vSilver = new ProductVariant();
        vSilver.setVariantID(101);
        vSilver.setProduct(fridge);
        vSilver.setVariantName("519 Lít - Bạc Thép");
        vSilver.setAttributeSize("519 Lít");
        vSilver.setAttributeColor("Bạc Thép");
        vSilver.setPrice(new BigDecimal("13990000"));
        vSilver.setStock(8);

        ProductVariant vBlack = new ProductVariant();
        vBlack.setVariantID(102);
        vBlack.setProduct(fridge);
        vBlack.setVariantName("635 Lít - Đen Gương");
        vBlack.setAttributeSize("635 Lít");
        vBlack.setAttributeColor("Đen Gương");
        vBlack.setPrice(new BigDecimal("18990000"));
        vBlack.setStock(5);
        fridge.setVariants(List.of(vSilver, vBlack));

        when(prodRepo.findAll()).thenReturn(List.of(fridge));

        List<Map<String, Object>> found = ctrl.searchProductsForSupport("tu lanh den guong");
        assertEquals(1, found.size());
        assertEquals(4, found.get(0).get("productId"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> variants = (List<Map<String, Object>>) found.get(0).get("variants");
        assertEquals(2, variants.size());
        // Matching variant ("635 Lít - Đen Gương") sorted first and flagged matched=true
        assertEquals(102, variants.get(0).get("variantId"));
        assertEquals(Boolean.TRUE, variants.get(0).get("matched"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void checkoutAvailableVouchers_returnsOnlyActiveShopAndOwnPersonalVouchersSortedByBestDeal() {
        VoucherRepository voucherRepo = mock(VoucherRepository.class);
        TradeInRequestRepository tradeInRepo = mock(TradeInRequestRepository.class);
        VoucherServiceImpl voucherSvc = new VoucherServiceImpl();

        OrderController ctrl = new OrderController();
        ReflectionTestUtils.setField(ctrl, "voucherRepository", voucherRepo);
        ReflectionTestUtils.setField(ctrl, "voucherService", voucherSvc);
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);
        ReflectionTestUtils.setField(ctrl, "tradeInRequestRepository", tradeInRepo);

        User cust = new User();
        cust.setUserID(21);
        cust.setUsername("khachhang");
        when(userRepository.findByUsername("khachhang")).thenReturn(Optional.of(cust));

        TradeInRequest myTradeIn = new TradeInRequest();
        myTradeIn.setGeneratedVoucherCode("TRADEIN-MINE99");
        when(tradeInRepo.findByUser_UserIDOrderByCreatedAtDesc(21)).thenReturn(List.of(myTradeIn));

        LocalDateTime now = LocalDateTime.now();

        // 1. Active eligible PERCENT voucher (10% max 2,000,000 -> on 10,000,000 = 1,000,000)
        Voucher vPercent = new Voucher(1, "GIAM10", "PERCENT", new BigDecimal("10"),
                new BigDecimal("2000000"), new BigDecimal("2000000"), 100, 10, now.minusDays(1), now.plusDays(10), true);
        // 2. Active eligible AMOUNT voucher (300,000)
        Voucher vSmall = new Voucher(2, "SALE300K", "AMOUNT", new BigDecimal("300000"),
                BigDecimal.ZERO, null, 50, 5, now.minusDays(1), now.plusDays(10), true);
        // 3. Active INELIGIBLE (needs 20,000,000 -> missing 10,000,000)
        Voucher vHighMin = new Voucher(3, "VIP2TR", "AMOUNT", new BigDecimal("2000000"),
                new BigDecimal("20000000"), null, 20, 0, now.minusDays(1), now.plusDays(10), true);
        // 4. Disabled by Admin (active = false) -> MUST NOT appear
        Voucher vDisabled = new Voucher(4, "TATROI", "AMOUNT", new BigDecimal("500000"),
                BigDecimal.ZERO, null, 50, 0, now.minusDays(1), now.plusDays(10), false);
        // 5. Expired -> MUST NOT appear
        Voucher vExpired = new Voucher(5, "HETHAN", "AMOUNT", new BigDecimal("500000"),
                BigDecimal.ZERO, null, 50, 0, now.minusDays(10), now.minusDays(1), true);
        // 6. Sold out -> MUST NOT appear
        Voucher vSoldOut = new Voucher(6, "HETLUOT", "AMOUNT", new BigDecimal("500000"),
                BigDecimal.ZERO, null, 5, 5, now.minusDays(1), now.plusDays(10), true);
        // 7. Customer's OWN private trade-in code (1,500,000 -> highest discount!) -> MUST appear with personal=true & bestChoice=true
        Voucher vMyTrade = new Voucher(7, "TRADEIN-MINE99", "AMOUNT", new BigDecimal("1500000"),
                BigDecimal.ZERO, null, 1, 0, now.minusDays(1), now.plusDays(10), true);
        // 8. OTHER user's private trade-in code -> MUST NOT appear in public list
        Voucher vOtherTrade = new Voucher(8, "TRADEIN-OTHER88", "AMOUNT", new BigDecimal("5000000"),
                BigDecimal.ZERO, null, 1, 0, now.minusDays(1), now.plusDays(10), true);

        when(voucherRepo.findAll()).thenReturn(List.of(
                vSmall, vDisabled, vExpired, vSoldOut, vHighMin, vOtherTrade, vPercent, vMyTrade
        ));

        MockHttpSession session = new MockHttpSession();
        Cart cart = new Cart();
        cart.addItem(new CartItem(1, 10, "Tivi Samsung", "55 inch", new BigDecimal("10000000"), 1, null));
        session.setAttribute("cart", cart);

        var auth = new UsernamePasswordAuthenticationToken("khachhang", "N/A");
        Map<String, Object> res = ctrl.listAvailableVouchers(session, auth);

        assertEquals(3, res.get("eligibleCount"));
        assertEquals(4, res.get("totalCount"));

        List<Map<String, Object>> vouchers = (List<Map<String, Object>>) res.get("vouchers");
        assertEquals(4, vouchers.size());
        // Sorted: TRADEIN-MINE99 (1.5tr, bestChoice) -> GIAM10 (1tr) -> SALE300K (300k) -> VIP2TR (ineligible, missing 10tr)
        assertEquals("TRADEIN-MINE99", vouchers.get(0).get("code"));
        assertEquals(Boolean.TRUE, vouchers.get(0).get("personal"));
        assertEquals(Boolean.TRUE, vouchers.get(0).get("bestChoice"));
        assertEquals("GIAM10", vouchers.get(1).get("code"));
        assertEquals(Boolean.TRUE, vouchers.get(1).get("eligible"));
        assertEquals("SALE300K", vouchers.get(2).get("code"));
        assertEquals("VIP2TR", vouchers.get(3).get("code"));
        assertEquals(Boolean.FALSE, vouchers.get(3).get("eligible"));
        assertEquals(new BigDecimal("10000000"), vouchers.get(3).get("missingAmount"));
    }
}
