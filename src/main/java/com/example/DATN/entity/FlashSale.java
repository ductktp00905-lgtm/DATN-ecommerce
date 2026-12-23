package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Chương trình Flash Sale Giờ Vàng (giảm giá theo % có khung giờ đếm ngược & giới hạn suất bán).
 */
@Entity
@Table(name = "FlashSales")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FlashSale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer flashSaleID;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @Column(name = "discount_percent", nullable = false)
    private Integer discountPercent = 15;

    @Column(name = "slot_limit", nullable = false)
    private Integer slotLimit = 20;

    @Column(name = "sold_slots", nullable = false)
    private Integer soldSlots = 0;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime = LocalDateTime.now();

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime = LocalDateTime.now().plusHours(12);

    @Column(name = "is_active", nullable = false)
    private Boolean active = true;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public boolean isCurrentlyRunning() {
        if (!Boolean.TRUE.equals(active)) return false;
        LocalDateTime now = LocalDateTime.now();
        if (startTime != null && now.isBefore(startTime)) return false;
        if (endTime != null && now.isAfter(endTime)) return false;
        int sold = soldSlots != null ? soldSlots : 0;
        int limit = slotLimit != null ? slotLimit : 0;
        return limit <= 0 || sold < limit;
    }

    public BigDecimal getSalePrice() {
        BigDecimal base = (product != null && product.getMinPrice() != null) ? product.getMinPrice() : BigDecimal.ZERO;
        int pct = discountPercent != null ? Math.max(1, Math.min(80, discountPercent)) : 0;
        BigDecimal discounted = base.multiply(BigDecimal.valueOf(100 - pct))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        // Làm tròn về bội số 10.000đ cho đẹp giá điện máy
        return discounted.divide(BigDecimal.valueOf(10000), 0, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(10000));
    }

    public int getSoldPercent() {
        int limit = slotLimit != null && slotLimit > 0 ? slotLimit : 1;
        int sold = soldSlots != null ? Math.max(0, soldSlots) : 0;
        return Math.min(100, Math.round((sold * 100f) / limit));
    }
}
