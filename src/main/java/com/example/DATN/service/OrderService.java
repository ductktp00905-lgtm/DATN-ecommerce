package com.example.DATN.service;

import com.example.DATN.dto.Cart;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderStatusHistory;
import java.util.List;

public interface OrderService {
    Order checkout(Integer userId, Cart cart, String shippingAddress, String paymentMethod, String voucherCode);
    Order checkout(Integer userId, Cart cart, String shippingAddress, String paymentMethod, String voucherCode,
                   boolean orderBehalf, String behalfCustomerIdentifier,
                   String behalfRecipientName, String behalfRecipientPhone);
    Order checkout(Integer userId, Cart cart, String shippingAddress, String paymentMethod,
                   String voucherCode, String freeShipVoucherCode,
                   boolean orderBehalf, String behalfCustomerIdentifier,
                   String behalfRecipientName, String behalfRecipientPhone);
    Order cancelByCustomer(Integer orderId, Integer userId, String reason);
    record AutoDispatchResult(int newlyAssignedCount, int reassignedCount) {
        public int totalMoved() {
            return newlyAssignedCount + reassignedCount;
        }
    }

    record AgentOrderAction(Integer orderId, String fromStatus, String toStatus, String actionLabel, String customerName) {}

    Order assignOrder(Integer orderId, Integer staffId, String assignedBy);
    int distributeUnassignedOrders(String distributedBy);
    AutoDispatchResult autoDispatchAndRebalance(boolean ignoreSlaThreshold, String triggeredBy);
    List<AgentOrderAction> autoProcessPendingOrdersByAgent(boolean ignoreDelay, String triggeredBy);
    List<Order> getOrdersByUser(Integer userId);
    Order getById(Integer orderId);
    Order updateStatus(Integer orderId, String status);
    Order updateStatus(Integer orderId, String status, String updatedBy, String note);
    void addOrderNote(Integer orderId, String updatedBy, String note);
    void updateVatInvoice(Integer orderId, String companyName, String taxCode, String vatEmail);
    Order updateVatInvoice(Integer orderId, String companyName, String taxCode, String vatAddress,
                           String vatEmail, String vatBuyerName, String requestedBy);
    Order issueVatInvoice(Integer orderId, String issuedBy);
    List<OrderStatusHistory> getOrderHistories(Integer orderId);
    List<Order> getAll();
    List<Order> getAllPrioritized();
    List<Order> getOrdersByStatus(String status);
    long countByStatus(String status);
    void markPaymentSuccess(Integer orderId, String transactionCode);
    Order confirmDeliveryByCustomer(Integer orderId, Integer userId, boolean received, String issueNote);
    Order confirmCheckoutOrder(Integer orderId, Integer userId);
    boolean discardUnconfirmedOrder(Integer orderId, Integer userId);
    boolean cancelAbandonedCheckoutOrder(Integer orderId, String reason);
    int cancelAbandonedCheckoutOrdersForUser(Integer userId, String reason);
    int cancelExpiredUnconfirmedOrders(int maxMinutes);
    Order recordAbandonedDraftOrder(Integer userId, Cart cart, String shippingAddress, String paymentMethod, String reason);
    boolean cancelAbandonedVnPayOrder(Integer orderId, String reason);
    int cancelAbandonedVnPayOrdersForUser(Integer userId, String reason);
    int cancelExpiredUnpaidVnPayOrders(int maxMinutes);
}
