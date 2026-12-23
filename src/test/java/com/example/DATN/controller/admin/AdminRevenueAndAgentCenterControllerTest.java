package com.example.DATN.controller.admin;

import com.example.DATN.entity.ImportReceipt;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;
import com.example.DATN.repository.ImportReceiptRepository;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.SupportTicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminRevenueAndAgentCenterControllerTest {

    @Mock private OrderRepository orderRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private ImportReceiptRepository importReceiptRepository;
    @Mock private StoreSettingRepository storeSettingRepository;
    @Mock private OrderStatusHistoryRepository historyRepository;
    @Mock private SupportTicketRepository ticketRepository;

    private AdminRevenueController revenueController;
    private AdminAgentCenterController agentCenterController;

    @BeforeEach
    void setUp() {
        revenueController = new AdminRevenueController();
        ReflectionTestUtils.setField(revenueController, "orderRepository", orderRepository);
        ReflectionTestUtils.setField(revenueController, "paymentRepository", paymentRepository);
        ReflectionTestUtils.setField(revenueController, "importReceiptRepository", importReceiptRepository);

        agentCenterController = new AdminAgentCenterController();
        ReflectionTestUtils.setField(agentCenterController, "storeSettingRepository", storeSettingRepository);
        ReflectionTestUtils.setField(agentCenterController, "orderStatusHistoryRepository", historyRepository);
        ReflectionTestUtils.setField(agentCenterController, "supportTicketRepository", ticketRepository);
    }

    @Test
    void revenueReport_calculatesTotalsProfitImportCostAndPaymentBreakdown() {
        User staff = new User();
        staff.setUserID(2);
        staff.setUsername("staff1");
        staff.setFullName("Hoàng Bách Tùng");
        staff.setRole("STAFF");

        Order o1 = new Order();
        o1.setOrderID(101);
        o1.setStatus("COMPLETED");
        o1.setCheckoutConfirmed(true);
        o1.setTotalAmount(new BigDecimal("20000000"));
        o1.setDiscountAmount(new BigDecimal("500000"));
        o1.setOrderDate(LocalDateTime.now());
        o1.setAssignedStaff(staff);

        Payment p1 = new Payment();
        p1.setOrder(o1);
        p1.setMethod("VNPAY");

        ImportReceipt r1 = new ImportReceipt();
        r1.setTotalAmount(new BigDecimal("12000000"));
        r1.setCreatedAt(LocalDateTime.now());

        when(orderRepository.findAll()).thenReturn(List.of(o1));
        when(paymentRepository.findAll()).thenReturn(List.of(p1));
        when(importReceiptRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(r1));

        Model model = new ExtendedModelMap();
        String view = revenueController.report("all", null, null, model);

        assertEquals("admin/revenue-report", view);
        assertEquals(new BigDecimal("20000000"), model.getAttribute("totalRevenue"));
        assertEquals(new BigDecimal("12000000"), model.getAttribute("totalImportCost"));
        assertEquals(new BigDecimal("5000000"), model.getAttribute("estimatedGrossProfit"));
        assertEquals(new BigDecimal("8000000"), model.getAttribute("netCashFlow"));
        assertEquals(100, model.getAttribute("vnpayPct"));
    }

    @Test
    void revenueExportCsv_returnsUtf8BomCsvWithCompletedOrders() {
        Order o1 = new Order();
        o1.setOrderID(205);
        o1.setStatus("COMPLETED");
        o1.setCheckoutConfirmed(true);
        o1.setTotalAmount(new BigDecimal("15000000"));
        o1.setOrderDate(LocalDateTime.now());
        when(orderRepository.findAll()).thenReturn(List.of(o1));

        ResponseEntity<byte[]> resp = revenueController.exportCsv("all", null, null);
        assertEquals(200, resp.getStatusCode().value());
        String csv = new String(resp.getBody(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFFMaDon,"));
        assertTrue(csv.contains("#205"));
        assertTrue(csv.contains("15000000"));
    }

    @Test
    void agentCenter_filtersAiAgentAndAutoDispatchLogs() {
        StoreSetting s = new StoreSetting();
        s.setAutoProcessOrders(true);
        s.setAutoProcessDelayMinutes(2);
        when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(s));

        OrderStatusHistory h1 = new OrderStatusHistory();
        h1.setHistoryId(1);
        h1.setUpdatedBy("🤖 AI Agent FlareHub");
        h1.setActionTitle("AI Agent tự động xác nhận đơn hàng");
        h1.setCreatedAt(LocalDateTime.now());

        OrderStatusHistory h2 = new OrderStatusHistory();
        h2.setHistoryId(2);
        h2.setUpdatedBy("Hệ thống Tự động điều phối");
        h2.setActionTitle("Tự động điều phối lại đơn hàng");
        h2.setCreatedAt(LocalDateTime.now());

        OrderStatusHistory manual = new OrderStatusHistory();
        manual.setHistoryId(3);
        manual.setUpdatedBy("admin");
        manual.setActionTitle("Xác nhận đơn hàng");
        manual.setCreatedAt(LocalDateTime.now());

        when(historyRepository.findAll()).thenReturn(List.of(h1, h2, manual));
        when(ticketRepository.findAll()).thenReturn(List.of());

        Model model = new ExtendedModelMap();
        String view = agentCenterController.center("ALL", 1, 12, model);

        assertEquals("admin/agent-center", view);
        assertEquals(2, model.getAttribute("totalAutoLogs"));
        assertEquals(1L, model.getAttribute("agentOrderActionsCount"));
        assertEquals(1L, model.getAttribute("autoDispatchActionsCount"));
    }
}
