package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "TradeInRequests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TradeInRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer tradeInID;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "UserID")
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "TargetProductID")
    private Product targetProduct;

    @Column(name = "customer_name", nullable = false, columnDefinition = "NVARCHAR(120)")
    private String customerName;

    @Column(name = "customer_phone", nullable = false, length = 30)
    private String customerPhone;

    @Column(name = "old_device_category", nullable = false, columnDefinition = "NVARCHAR(100)")
    private String oldDeviceCategory;

    @Column(name = "old_device_name", nullable = false, columnDefinition = "NVARCHAR(200)")
    private String oldDeviceName;

    /**
     * GRADE_1: Đẹp như mới (95-99%), hoạt động hoàn hảo
     * GRADE_2: Trầy xước nhẹ, hoạt động ổn định
     * GRADE_3: Cũ / móp nhẹ hoặc lỗi nhỏ cần kỹ thuật kiểm tra
     */
    @Column(name = "condition_grade", nullable = false, length = 20)
    private String conditionGrade = "GRADE_1";

    @Column(name = "old_device_note", columnDefinition = "NVARCHAR(500)")
    private String oldDeviceNote;

    @Column(name = "estimated_trade_in_value", precision = 18, scale = 2)
    private BigDecimal estimatedTradeInValue = BigDecimal.ZERO;

    @Column(name = "subsidy_bonus", precision = 18, scale = 2)
    private BigDecimal subsidyBonus = BigDecimal.ZERO;

    @Column(name = "total_trade_in_offer", precision = 18, scale = 2)
    private BigDecimal totalTradeInOffer = BigDecimal.ZERO;

    @Column(name = "target_product_price", precision = 18, scale = 2)
    private BigDecimal targetProductPrice = BigDecimal.ZERO;

    @Column(name = "estimated_top_up", precision = 18, scale = 2)
    private BigDecimal estimatedTopUp = BigDecimal.ZERO;

    /**
     * PENDING | APPROVED | COMPLETED | REJECTED
     */
    @Column(nullable = false, length = 25)
    private String status = "PENDING";

    @Column(name = "generated_voucher_code", length = 60)
    private String generatedVoucherCode;

    @Column(name = "admin_note", columnDefinition = "NVARCHAR(500)")
    private String adminNote;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Transient
    public String getConditionLabel() {
        if ("GRADE_1".equalsIgnoreCase(conditionGrade)) return "Loại 1 — Đẹp như mới (95–99%)";
        if ("GRADE_2".equalsIgnoreCase(conditionGrade)) return "Loại 2 — Trầy xước nhẹ, dùng tốt";
        return "Loại 3 — Ngoại hình cũ / cần kiểm tra";
    }

    @Transient
    public String getStatusLabel() {
        if ("APPROVED".equalsIgnoreCase(status)) return "Đã duyệt & Cấp mã trợ giá";
        if ("COMPLETED".equalsIgnoreCase(status)) return "Đã hoàn tất lên đời";
        if ("REJECTED".equalsIgnoreCase(status)) return "Từ chối";
        return "Chờ thẩm định";
    }

    @Transient
    public String getStatusBadgeColor() {
        if ("APPROVED".equalsIgnoreCase(status)) return "#059669";
        if ("COMPLETED".equalsIgnoreCase(status)) return "#2563EB";
        if ("REJECTED".equalsIgnoreCase(status)) return "#DC2626";
        return "#D97706";
    }
}
