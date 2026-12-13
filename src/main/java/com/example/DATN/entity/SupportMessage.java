package com.example.DATN.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "SupportMessages")
public class SupportMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MessageID")
    private Integer messageID;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "TicketID", nullable = false)
    private SupportTicket ticket;

    @Column(name = "SenderType", nullable = false, length = 20)
    private String senderType; // CUSTOMER, STAFF, ADMIN, SYSTEM

    @Column(name = "SenderName", nullable = false, columnDefinition = "NVARCHAR(120)")
    private String senderName;

    @Column(name = "Content", nullable = false, columnDefinition = "NVARCHAR(2000)")
    private String content;

    @Column(name = "ProductID")
    private Integer productId;

    @Column(name = "CreatedAt", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Integer getMessageID() { return messageID; }
    public void setMessageID(Integer messageID) { this.messageID = messageID; }

    public SupportTicket getTicket() { return ticket; }
    public void setTicket(SupportTicket ticket) { this.ticket = ticket; }

    public String getSenderType() { return senderType; }
    public void setSenderType(String senderType) { this.senderType = senderType; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Integer getProductId() { return productId; }
    public void setProductId(Integer productId) { this.productId = productId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
