package com.example.DATN.service;

import com.example.DATN.controller.OrderController;
import com.example.DATN.controller.admin.AdminAttendanceController;
import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.entity.*;
import com.example.DATN.repository.*;
import com.example.DATN.service.impl.OrderServiceImpl;
import com.example.DATN.service.impl.StaffAttendanceServiceImpl;
import com.example.DATN.service.impl.VoucherServiceImpl;
import com.example.DATN.util.ShippingFeeHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShippingFreeShipAndAttendanceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProductService productService;
    @Mock private PaymentRepository paymentRepository;
    @Mock private VoucherRepository voucherRepository;
    @Mock private OrderStatusHistoryRepository historyRepository;
    @Mock private StaffAttendanceRepository attendanceRepository;

    @InjectMocks
    private OrderServiceImpl orderService;

    @Test
    void shippingFeeHelper_calculatesRealTiers_neverDefaultFree() {
        assertEquals(new BigDecimal("30000"), ShippingFeeHelper.calculateShippingFee(new BigDecimal("990000")));
        assertEquals(new BigDecimal("50000"), ShippingFeeHelper.calculateShippingFee(new BigDecimal("5000000")));
        assertEquals(new BigDecimal("80000"), ShippingFeeHelper.calculateShippingFee(new BigDecimal("15000000")));
        assertEquals(BigDecimal.ZERO, ShippingFeeHelper.calculateShippingFee(BigDecimal.ZERO));
    }

    @Test
    void voucherService_enforcesStrictSeparationBetweenOrderAndFreeShip() {
        VoucherServiceImpl svc = new VoucherServiceImpl();
        ReflectionTestUtils.setField(svc, "voucherRepository", voucherRepository);

        LocalDateTime now = LocalDateTime.now();
        Voucher orderV = new Voucher(1, "GIAM10", "PERCENT", BigDecimal.TEN,
                BigDecimal.ZERO, new BigDecimal("2000000"), 100, 0,
                now.minusDays(1), now.plusDays(10), true, Voucher.SCOPE_ORDER);
        Voucher freeShipV = new Voucher(2, "FREESHIP50K", "AMOUNT", new BigDecimal("50000"),
                new BigDecimal("2000000"), null, 100, 0,
                now.minusDays(1), now.plusDays(10), true, Voucher.SCOPE_FREESHIP);

        when(voucherRepository.findByCodeIgnoreCase("GIAM10")).thenReturn(Optional.of(orderV));
        when(voucherRepository.findByCodeIgnoreCase("FREESHIP50K")).thenReturn(Optional.of(freeShipV));

        // Đúng loại -> hợp lệ
        assertEquals("GIAM10", svc.validateForScope("GIAM10", new BigDecimal("5000000"), Voucher.SCOPE_ORDER).getCode());
        assertEquals("FREESHIP50K", svc.validateForScope("FREESHIP50K", new BigDecimal("5000000"), Voucher.SCOPE_FREESHIP).getCode());

        // Nhập chéo loại -> phải báo lỗi tách riêng rõ ràng
        assertThrows(IllegalStateException.class, () ->
                svc.validateForScope("FREESHIP50K", new BigDecimal("5000000"), Voucher.SCOPE_ORDER));
        assertThrows(IllegalStateException.class, () ->
                svc.validateForScope("GIAM10", new BigDecimal("5000000"), Voucher.SCOPE_FREESHIP));

        // Giảm phí ship không vượt quá phí vận chuyển thực tế
        assertEquals(new BigDecimal("30000"), svc.calculateShippingDiscount(freeShipV, new BigDecimal("30000")));
        assertEquals(new BigDecimal("50000"), svc.calculateShippingDiscount(freeShipV, new BigDecimal("80000")));
    }

    @Test
    void checkout_addsShippingFeeAndAllowsIndependentOrderAndFreeShipVouchers() {
        VoucherServiceImpl voucherSvc = new VoucherServiceImpl();
        ReflectionTestUtils.setField(voucherSvc, "voucherRepository", voucherRepository);
        ReflectionTestUtils.setField(orderService, "voucherService", voucherSvc);

        User cust = new User();
        cust.setUserID(10);
        cust.setUsername("khach");
        cust.setLoyaltyPoints(0);
        when(userRepository.findById(10)).thenReturn(Optional.of(cust));

        Product prod = new Product();
        prod.setProductID(1);
        prod.setName("Máy giặt LG");
        prod.setPrice(new BigDecimal("5000000"));
        when(productService.getById(1)).thenReturn(prod);

        LocalDateTime now = LocalDateTime.now();
        Voucher orderV = new Voucher(1, "SALE200K", "AMOUNT", new BigDecimal("200000"),
                BigDecimal.ZERO, null, 50, 0, now.minusDays(1), now.plusDays(10), true, Voucher.SCOPE_ORDER);
        Voucher freeShipV = new Voucher(2, "FREESHIP50K", "AMOUNT", new BigDecimal("50000"),
                new BigDecimal("2000000"), null, 50, 0, now.minusDays(1), now.plusDays(10), true, Voucher.SCOPE_FREESHIP);

        when(voucherRepository.findByCodeIgnoreCase("SALE200K")).thenReturn(Optional.of(orderV));
        when(voucherRepository.findByCodeIgnoreCase("FREESHIP50K")).thenReturn(Optional.of(freeShipV));
        when(voucherRepository.increaseUsedCount(anyInt())).thenReturn(1);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setOrderID(901);
            return o;
        });

        Cart cart = new Cart();
        cart.addItem(new CartItem(1, null, "Máy giặt LG", null, new BigDecimal("5000000"), 1, null));

        // 1. Không dùng mã Free Ship -> cộng đủ 50.000đ tiền ship
        Order oNoFs = orderService.checkout(10, cart, "123 Lê Lợi", "CASH", null, null, false, null, null, null);
        assertEquals(new BigDecimal("50000"), oNoFs.getShippingFee());
        assertEquals(BigDecimal.ZERO, oNoFs.getShippingDiscount());
        assertEquals(new BigDecimal("5050000"), oNoFs.getTotalAmount());

        // 2. Dùng song song CẢ SALE200K (đơn hàng) + FREESHIP50K (vận chuyển)
        Order oBoth = orderService.checkout(10, cart, "123 Lê Lợi", "CASH", "SALE200K", "FREESHIP50K", false, null, null, null);
        assertEquals("SALE200K", oBoth.getVoucher().getCode());
        assertEquals("FREESHIP50K", oBoth.getFreeShipVoucher().getCode());
        assertEquals(new BigDecimal("200000"), oBoth.getDiscountAmount());
        assertEquals(new BigDecimal("50000"), oBoth.getShippingFee());
        assertEquals(new BigDecimal("50000"), oBoth.getShippingDiscount());
        assertEquals(BigDecimal.ZERO, oBoth.getFinalShippingFee());
        assertEquals(new BigDecimal("4800000"), oBoth.getTotalAmount());
    }

    @Test
    @SuppressWarnings("unchecked")
    void checkoutAvailableVouchers_separatesOrderAndFreeShipLists() {
        VoucherServiceImpl voucherSvc = new VoucherServiceImpl();
        OrderController ctrl = new OrderController();
        ReflectionTestUtils.setField(ctrl, "voucherRepository", voucherRepository);
        ReflectionTestUtils.setField(ctrl, "voucherService", voucherSvc);
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);

        User cust = new User();
        cust.setUserID(21);
        cust.setUsername("khach");
        when(userRepository.findByUsername("khach")).thenReturn(Optional.of(cust));

        LocalDateTime now = LocalDateTime.now();
        Voucher vOrder = new Voucher(1, "GIAM10", "PERCENT", BigDecimal.TEN,
                BigDecimal.ZERO, new BigDecimal("2000000"), 100, 0, now.minusDays(1), now.plusDays(10), true, Voucher.SCOPE_ORDER);
        Voucher vFs = new Voucher(2, "FREESHIP50K", "AMOUNT", new BigDecimal("50000"),
                BigDecimal.ZERO, null, 100, 0, now.minusDays(1), now.plusDays(10), true, Voucher.SCOPE_FREESHIP);
        when(voucherRepository.findAll()).thenReturn(List.of(vOrder, vFs));

        MockHttpSession session = new MockHttpSession();
        Cart cart = new Cart();
        cart.addItem(new CartItem(1, null, "Tivi", null, new BigDecimal("5000000"), 1, null));
        session.setAttribute("cart", cart);

        Map<String, Object> res = ctrl.listAvailableVouchers(session, new UsernamePasswordAuthenticationToken("khach", "N/A"));
        List<Map<String, Object>> orderList = (List<Map<String, Object>>) res.get("vouchers");
        List<Map<String, Object>> fsList = (List<Map<String, Object>>) res.get("freeShipVouchers");

        assertEquals(1, orderList.size());
        assertEquals("GIAM10", orderList.get(0).get("code"));
        assertEquals(1, fsList.size());
        assertEquals("FREESHIP50K", fsList.get(0).get("code"));
        assertEquals(new BigDecimal("50000"), res.get("shippingFee"));
    }

    @Test
    void staffAttendance_checkInCheckOutSummaryAndRoleGuard() {
        StaffAttendanceServiceImpl attSvc = new StaffAttendanceServiceImpl();
        ReflectionTestUtils.setField(attSvc, "attendanceRepository", attendanceRepository);

        User staff = new User();
        staff.setUserID(5);
        staff.setUsername("nhanvien1");
        staff.setFullName("Nguyễn Văn A");
        staff.setRole("STAFF");

        when(attendanceRepository.findByUser_UserIDAndWorkDate(eq(5), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(attendanceRepository.save(any(StaffAttendance.class))).thenAnswer(inv -> inv.getArgument(0));

        StaffAttendance inRec = attSvc.checkIn(staff, StaffAttendance.SHIFT_FULL, "Đúng giờ", "127.0.0.1");
        assertNotNull(inRec.getCheckInTime());
        assertEquals(StaffAttendance.SHIFT_FULL, inRec.getShiftName());
        assertFalse(inRec.isCheckedOut());

        // Chấm công lần 2 trong ngày -> chặn
        when(attendanceRepository.findByUser_UserIDAndWorkDate(eq(5), any(LocalDate.class)))
                .thenReturn(Optional.of(inRec));
        assertThrows(IllegalStateException.class, () ->
                attSvc.checkIn(staff, StaffAttendance.SHIFT_FULL, "", "127.0.0.1"));

        // Chấm công ra về
        inRec.setCheckInTime(LocalDateTime.now().minusMinutes(125));
        StaffAttendance outRec = attSvc.checkOut(staff, "Hoàn thành ca");
        assertTrue(outRec.isCheckedOut());
        assertTrue(outRec.getWorkedMinutes() >= 120);

        StaffAttendanceService.MonthlySummary sum = attSvc.computeSummary(List.of(outRec));
        assertEquals(1, sum.totalDays());
        assertEquals(1, sum.completedDays());

        // Kiểm tra phân quyền Controller:
        // 1) STAFF không được sửa công / xuất CSV toàn đội
        AdminAttendanceController ctrl = new AdminAttendanceController();
        ReflectionTestUtils.setField(ctrl, "attendanceService", attSvc);
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);

        var staffAuth = new UsernamePasswordAuthenticationToken(
                "nhanvien1", "N/A", List.of(new SimpleGrantedAuthority("ROLE_STAFF")));
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        ctrl.adminAdjust(1, "HANH_CHINH", "ON_TIME", "08:00", "17:30", "test", "2027-01", staffAuth, ra);
        assertTrue(ra.getFlashAttributes().containsKey("errorMessage"));

        ResponseEntity<byte[]> csvResp = ctrl.exportCsv("2027-01", null, staffAuth);
        assertEquals(403, csvResp.getStatusCode().value());

        // 2) ADMIN (Chủ cửa hàng) KHÔNG được chấm công vào ca / ra về — chỉ xem & quản lý bảng công
        var adminAuth = new UsernamePasswordAuthenticationToken(
                "admin", "N/A", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        RedirectAttributesModelMap raAdminIn = new RedirectAttributesModelMap();
        assertEquals("redirect:/admin/attendance", ctrl.checkIn("HANH_CHINH", "", null, adminAuth, raAdminIn));
        assertTrue(raAdminIn.getFlashAttributes().containsKey("errorMessage"));

        RedirectAttributesModelMap raAdminOut = new RedirectAttributesModelMap();
        assertEquals("redirect:/admin/attendance", ctrl.checkOut("", adminAuth, raAdminOut));
        assertTrue(raAdminOut.getFlashAttributes().containsKey("errorMessage"));
    }
}
