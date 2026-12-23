package com.example.DATN.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "SupportTickets")
public class SupportTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "TicketID")
    private Integer ticketID;

    @Column(name = "SessionKey", nullable = false, length = 120)
    private String sessionKey;

    @Column(name = "CustomerName", nullable = false, columnDefinition = "NVARCHAR(120)")
    private String customerName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CustomerID")
    private User customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "AssignedStaffID")
    private User assignedStaff;

    @Column(name = "Status", nullable = false, length = 20)
    private String status = "OPEN";

    @Column(name = "CreatedAt", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "UpdatedAt", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    // Trạng thái phiên AI Agent tự động hỗ trợ lên đơn hàng
    @Column(name = "ai_order_state", length = 30)
    private String aiOrderState;

    @Column(name = "ai_order_product_id")
    private Integer aiOrderProductId;

    @Column(name = "ai_order_variant_id")
    private Integer aiOrderVariantId;

    @Column(name = "ai_order_quantity")
    private Integer aiOrderQuantity;

    @Column(name = "ai_order_phone", length = 30)
    private String aiOrderPhone;

    @Column(name = "ai_order_address", columnDefinition = "NVARCHAR(400)")
    private String aiOrderAddress;

    @Column(name = "ai_order_payment_method", length = 20)
    private String aiOrderPaymentMethod;

    @OneToMany(mappedBy = "ticket", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<SupportMessage> messages = new ArrayList<>();

    public Integer getTicketID() { return ticketID; }
    public void setTicketID(Integer ticketID) { this.ticketID = ticketID; }

    public String getSessionKey() { return sessionKey; }
    public void setSessionKey(String sessionKey) { this.sessionKey = sessionKey; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public User getCustomer() { return customer; }
    public void setCustomer(User customer) { this.customer = customer; }

    public User getAssignedStaff() { return assignedStaff; }
    public void setAssignedStaff(User assignedStaff) { this.assignedStaff = assignedStaff; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<SupportMessage> getMessages() { return messages; }
    public void setMessages(List<SupportMessage> messages) { this.messages = messages; }

    public String getAiOrderState() { return aiOrderState; }
    public void setAiOrderState(String aiOrderState) { this.aiOrderState = aiOrderState; }

    public Integer getAiOrderProductId() { return aiOrderProductId; }
    public void setAiOrderProductId(Integer aiOrderProductId) { this.aiOrderProductId = aiOrderProductId; }

    public Integer getAiOrderVariantId() { return aiOrderVariantId; }
    public void setAiOrderVariantId(Integer aiOrderVariantId) { this.aiOrderVariantId = aiOrderVariantId; }

    public Integer getAiOrderQuantity() { return aiOrderQuantity; }
    public void setAiOrderQuantity(Integer aiOrderQuantity) { this.aiOrderQuantity = aiOrderQuantity; }

    public String getAiOrderPhone() { return aiOrderPhone; }
    public void setAiOrderPhone(String aiOrderPhone) { this.aiOrderPhone = aiOrderPhone; }

    public String getAiOrderAddress() { return aiOrderAddress; }
    public void setAiOrderAddress(String aiOrderAddress) { this.aiOrderAddress = aiOrderAddress; }

    public String getAiOrderPaymentMethod() { return aiOrderPaymentMethod; }
    public void setAiOrderPaymentMethod(String aiOrderPaymentMethod) { this.aiOrderPaymentMethod = aiOrderPaymentMethod; }

    public boolean hasActiveAiOrderDraft() {
        return aiOrderState != null && !aiOrderState.isBlank() && !"NONE".equalsIgnoreCase(aiOrderState);
    }

    public void clearAiOrderDraft() {
        this.aiOrderState = null;
        this.aiOrderProductId = null;
        this.aiOrderVariantId = null;
        this.aiOrderQuantity = null;
        this.aiOrderPhone = null;
        this.aiOrderAddress = null;
        this.aiOrderPaymentMethod = null;
    }
}
