package com.example.DATN.service;

import com.example.DATN.config.GlobalControllerAdvice;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.User;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.impl.OrderServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceDeliveryConfirmTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private OrderServiceImpl orderService;

    private User makeUser(int id, String username, String fullName) {
        User u = new User();
        u.setUserID(id);
        u.setUsername(username);
        u.setFullName(fullName);
        return u;
    }

    private Order makeOrder(int orderId, User owner, String status) {
        Order o = new Order();
        o.setOrderID(orderId);
        o.setUser(owner);
        o.setStatus(status);
        return o;
    }

    @Test
    void updateStatusToCompleted_setsPendingConfirmForCustomerNotification() {
        User customer = makeUser(5, "tungbach", "Tùng Bách");
        Order order = makeOrder(3121, customer, "SHIPPING");

        when(orderRepository.findById(3121)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findByOrder_OrderID(3121)).thenReturn(null);

        Order updated = orderService.updateStatus(3121, "COMPLETED", "admin", null);

        assertEquals("COMPLETED", updated.getStatus());
        assertEquals("PENDING_CONFIRM", updated.getDeliveryConfirmationStatus());
        verify(orderStatusHistoryRepository, times(1)).save(any(OrderStatusHistory.class));
    }

    @Test
    void confirmDeliveryByCustomer_receivedTrue_marksReceivedAndClearsIssueNote() {
        User customer = makeUser(5, "tungbach", "Tùng Bách");
        Order order = makeOrder(3121, customer, "COMPLETED");
        order.setDeliveryConfirmationStatus("NOT_RECEIVED");
        order.setDeliveryIssueNote("Chưa thấy shipper");

        when(orderRepository.findById(3121)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order saved = orderService.confirmDeliveryByCustomer(3121, 5, true, null);

        assertEquals("RECEIVED", saved.getDeliveryConfirmationStatus());
        assertNull(saved.getDeliveryIssueNote());
        assertNotNull(saved.getDeliveryConfirmedAt());
        verify(orderStatusHistoryRepository, times(1)).save(any(OrderStatusHistory.class));
    }

    @Test
    void confirmDeliveryByCustomer_receivedFalse_marksNotReceivedWithIssueNote() {
        User customer = makeUser(5, "tungbach", "Tùng Bách");
        Order order = makeOrder(3121, customer, "COMPLETED");
        order.setDeliveryConfirmationStatus("PENDING_CONFIRM");

        when(orderRepository.findById(3121)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order saved = orderService.confirmDeliveryByCustomer(3121, 5, false, "  Chưa thấy shipper giao  ");

        assertEquals("NOT_RECEIVED", saved.getDeliveryConfirmationStatus());
        assertEquals("Chưa thấy shipper giao", saved.getDeliveryIssueNote());
        assertNotNull(saved.getDeliveryConfirmedAt());
        verify(orderStatusHistoryRepository, times(1)).save(any(OrderStatusHistory.class));
    }

    @Test
    void confirmDeliveryByCustomer_rejectsNonOwner() {
        User customer = makeUser(5, "tungbach", "Tùng Bách");
        Order order = makeOrder(3121, customer, "COMPLETED");

        when(orderRepository.findById(3121)).thenReturn(Optional.of(order));

        assertThrows(IllegalStateException.class,
                () -> orderService.confirmDeliveryByCustomer(3121, 99, true, null));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void confirmDeliveryByCustomer_rejectsNonCompletedOrder() {
        User customer = makeUser(5, "tungbach", "Tùng Bách");
        Order order = makeOrder(3121, customer, "SHIPPING");

        when(orderRepository.findById(3121)).thenReturn(Optional.of(order));

        assertThrows(IllegalStateException.class,
                () -> orderService.confirmDeliveryByCustomer(3121, 5, true, null));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void globalAdvice_populatesPendingDeliveryNotificationCountForAuthenticatedCustomer() {
        User customer = makeUser(5, "tungbach", "Tùng Bách");
        Order pendingOrder = makeOrder(3121, customer, "COMPLETED");

        when(userRepository.findByUsername("tungbach")).thenReturn(Optional.of(customer));
        when(orderRepository.findCompletedAwaitingCustomerConfirmation(5)).thenReturn(List.of(pendingOrder));

        GlobalControllerAdvice advice = new GlobalControllerAdvice();
        ReflectionTestUtils.setField(advice, "userRepository", userRepository);
        ReflectionTestUtils.setField(advice, "orderRepository", orderRepository);

        Model model = new ExtendedModelMap();
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken("tungbach", "N/A", List.of());
        advice.populateDeliveryConfirmationNotifications(auth, model);

        assertEquals(1, model.getAttribute("pendingDeliveryConfirmCount"));
        List<?> list = (List<?>) model.getAttribute("pendingDeliveryOrders");
        assertNotNull(list);
        assertEquals(1, list.size());
    }
}
