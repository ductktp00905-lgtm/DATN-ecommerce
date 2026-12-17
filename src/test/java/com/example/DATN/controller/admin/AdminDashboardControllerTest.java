package com.example.DATN.controller.admin;

import com.example.DATN.dto.CategoryRevenueDTO;
import com.example.DATN.dto.DashboardBestSellerDTO;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductReview;
import com.example.DATN.entity.User;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminDashboardControllerTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private ProductReviewRepository reviewRepository;

    @InjectMocks
    private AdminDashboardController controller;

    private Order makeOrder(int id, String status, BigDecimal amount, LocalDateTime date) {
        User u = new User();
        u.setUserID(10);
        u.setUsername("khach1");
        u.setFullName("Nguyen Van A");

        Order o = new Order();
        o.setOrderID(id);
        o.setUser(u);
        o.setStatus(status);
        o.setTotalAmount(amount);
        o.setOrderDate(date);
        return o;
    }

    private Payment makePayment(Order order, String method, String status) {
        Payment p = new Payment();
        p.setOrder(order);
        p.setMethod(method);
        p.setStatus(status);
        return p;
    }

    @Test
    void overview_countsOnlyCompletedAndPaidOrdersForRevenueAndLowStock() {
        LocalDateTime now = LocalDateTime.now();
        Order o1 = makeOrder(1, "COMPLETED", new BigDecimal("5000000"), now);
        Order o2 = makeOrder(2, "SHIPPING", new BigDecimal("2000000"), now);
        Order o3 = makeOrder(3, "CANCELLED", new BigDecimal("3000000"), now);
        Order o4 = makeOrder(4, "PENDING_CONFIRMATION", new BigDecimal("1000000"), now);

        Payment p1 = makePayment(o1, "VNPAY", "SUCCESS");
        Payment p2 = makePayment(o2, "CASH", "PENDING");

        Product lowStockProd = new Product();
        lowStockProd.setProductID(1);
        lowStockProd.setStock(5);
        lowStockProd.setIsActive(true);

        Product okStockProd = new Product();
        okStockProd.setProductID(2);
        okStockProd.setStock(50);
        okStockProd.setIsActive(true);

        ProductReview r1 = new ProductReview();
        r1.setRating(5);
        ProductReview r2 = new ProductReview();
        r2.setRating(2);

        when(orderRepository.findAll()).thenReturn(List.of(o1, o2, o3, o4));
        when(paymentRepository.findAll()).thenReturn(List.of(p1, p2));
        when(productRepository.findAll()).thenReturn(List.of(lowStockProd, okStockProd));
        when(userRepository.count()).thenReturn(12L);
        when(reviewRepository.findAll()).thenReturn(List.of(r1, r2));
        when(productRepository.findActiveRevenueByCategory()).thenReturn(List.of(
                new CategoryRevenueDTO("Tivi", 1L, new BigDecimal("5000000"))
        ));
        when(productRepository.findDashboardBestSellers(any(Pageable.class))).thenReturn(List.of(
                new DashboardBestSellerDTO(1, "TV", "Tivi", "", 1L, new BigDecimal("5000000"), 5)
        ));

        Model model = new ExtendedModelMap();
        String view = controller.overview(null, null, model);

        assertEquals("admin/dashboard", view);
        assertEquals(new BigDecimal("5000000"), model.getAttribute("totalRevenue"));
        assertEquals(new BigDecimal("3000000"), model.getAttribute("pendingRevenue"));
        assertEquals(1L, model.getAttribute("lowStockCount"));
        assertEquals(1L, model.getAttribute("awaitingActionOrders"));
        assertEquals(2L, model.getAttribute("totalReviews"));
        assertEquals(1L, model.getAttribute("lowRatingReviews"));
        assertEquals(3.5, model.getAttribute("avgRating"));
    }

    @Test
    void overview_withDateFilter_usesDateRangeQueriesForCategoryAndBestSellers() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 10);

        when(orderRepository.findAll()).thenReturn(List.of());
        when(paymentRepository.findAll()).thenReturn(List.of());
        when(productRepository.findAll()).thenReturn(List.of());
        when(userRepository.count()).thenReturn(0L);
        when(reviewRepository.findAll()).thenReturn(List.of());
        when(productRepository.findActiveRevenueByCategoryByDateRange(any(), any())).thenReturn(List.of());
        when(productRepository.findDashboardBestSellersByDateRange(any(), any(), any(Pageable.class))).thenReturn(List.of());

        Model model = new ExtendedModelMap();
        controller.overview(from, to, model);

        verify(productRepository).findActiveRevenueByCategoryByDateRange(from.atStartOfDay(), to.plusDays(1).atStartOfDay());
        verify(productRepository).findDashboardBestSellersByDateRange(any(), any(), any(Pageable.class));
        assertEquals(Boolean.TRUE, model.getAttribute("isFiltered"));
    }

    @Test
    void exportDashboardCsv_returnsValidCsvReport() {
        when(orderRepository.findAll()).thenReturn(List.of());
        when(paymentRepository.findAll()).thenReturn(List.of());
        when(productRepository.findActiveRevenueByCategory()).thenReturn(List.of());

        ResponseEntity<byte[]> resp = controller.exportDashboardCsv(null, null);
        assertEquals(200, resp.getStatusCode().value());
        String csv = new String(resp.getBody(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("BAO CAO TONG QUAN DASHBOARD"));
    }
}
