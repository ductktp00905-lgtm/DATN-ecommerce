package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "WarrantyRequests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class WarrantyRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer warrantyID;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "OrderID", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "UserID")
    private User user;

    @Column(name = "variant_info", columnDefinition = "NVARCHAR(150)")
    private String variantInfo;

    @Column(name = "customer_name", columnDefinition = "NVARCHAR(120)", nullable = false)
    private String customerName;

    @Column(name = "customer_phone", length = 30, nullable = false)
    private String customerPhone;

    /**
     * WARRANTY = Bảo hành sửa chữa chính hãng (12-24 tháng)
     * EXCHANGE_30D = Đổi mới 1-1 trong 30 ngày lỗi NSX
     */
    @Column(name = "request_type", length = 30, nullable = false)
    private String requestType = "WARRANTY";

    @Column(name = "issue_description", columnDefinition = "NVARCHAR(600)", nullable = false)
    private String issueDescription;

    /**
     * PENDING = Chờ tiếp nhận
     * PROCESSING = Đang kiểm tra / sửa chữa
     * APPROVED = Đã duyệt đổi mới / bảo hành
     * COMPLETED = Đã hoàn tất trả máy
     * REJECTED = Từ chối (ngoài điều kiện BH)
     */
    @Column(name = "status", length = 30, nullable = false)
    private String status = "PENDING";

    @Column(name = "admin_note", columnDefinition = "NVARCHAR(400)")
    private String adminNote;

    @Column(name = "handled_by", columnDefinition = "NVARCHAR(120)")
    private String handledBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public String getRequestTypeLabel() {
        if ("EXCHANGE_30D".equalsIgnoreCase(requestType)) {
            return "Đổi mới 1-1 (30 ngày)";
        }
        return "Bảo hành chính hãng";
    }

    public String getStatusLabel() {
        if (status == null) return "Chờ tiếp nhận";
        return switch (status.toUpperCase()) {
            case "PENDING" -> "Chờ tiếp nhận";
            case "PROCESSING" -> "Đang kiểm tra / sửa chữa";
            case "APPROVED" -> "Đã duyệt bảo hành / đổi mới";
            case "COMPLETED" -> "Đã hoàn tất trả máy";
            case "REJECTED" -> "Từ chối bảo hành";
            default -> status;
        };
    }
}
