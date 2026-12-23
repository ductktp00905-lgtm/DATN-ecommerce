package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Lịch sử tích điểm & đổi điểm F-Member của khách hàng.
 */
@Entity
@Table(name = "PointTransactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PointTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer transactionID;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "UserID", nullable = false)
    private User user;

    @Column(name = "points_change", nullable = false)
    private Integer pointsChange;

    @Column(name = "balance_after", nullable = false)
    private Integer balanceAfter;

    /**
     * EARN_ORDER = Tích điểm đơn hàng hoàn thành
     * EARN_REVIEW = Thưởng điểm đánh giá sản phẩm
     * REDEEM_VOUCHER = Đổi điểm lấy mã giảm giá
     * ADMIN_ADJUST = Quản trị viên thưởng / điều chỉnh điểm
     */
    @Column(name = "transaction_type", nullable = false, length = 30)
    private String transactionType;

    @Column(name = "reference_code", length = 60)
    private String referenceCode;

    @Column(name = "description", columnDefinition = "NVARCHAR(320)", nullable = false)
    private String description;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public String getTypeLabel() {
        if (transactionType == null) return "Giao dịch điểm";
        return switch (transactionType.toUpperCase()) {
            case "EARN_ORDER" -> "Tích điểm mua hàng";
            case "EARN_REVIEW" -> "Thưởng đánh giá SP";
            case "DAILY_CHECKIN" -> "Điểm danh hằng ngày";
            case "LUCKY_SPIN" -> "Vòng quay may mắn";
            case "REDEEM_VOUCHER" -> "Đổi Voucher giảm giá";
            case "ADMIN_ADJUST" -> "Quản trị viên điều chỉnh";
            default -> transactionType;
        };
    }
}
