package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

@Entity
@Table(name = "Vouchers")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
public class Voucher {

    public static final String SCOPE_ORDER = "ORDER";
    public static final String SCOPE_FREESHIP = "FREESHIP";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer voucherID;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 20)
    private String discountType; // PERCENT hoặc AMOUNT

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal discountValue;

    @Column(precision = 18, scale = 2)
    private BigDecimal minOrderAmount = BigDecimal.ZERO;

    @Column(precision = 18, scale = 2)
    private BigDecimal maxDiscount; // trần giảm khi dùng PERCENT, null = không giới hạn

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false)
    private Integer usedCount = 0;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endDate;

    @Column(nullable = false)
    private Boolean active = true;

    /**
     * Phạm vi áp dụng tách biệt hoàn toàn:
     * - ORDER (mặc định): Mã giảm giá tiền hàng đơn hàng.
     * - FREESHIP: Mã miễn phí / giảm phí vận chuyển (độc lập, có thể dùng song song với mã giảm giá đơn hàng).
     */
    @Column(name = "VoucherScope", length = 20)
    private String voucherScope = SCOPE_ORDER;

    /** Constructor 11 tham số giữ tương thích ngược (mặc định SCOPE_ORDER). */
    public Voucher(Integer voucherID, String code, String discountType, BigDecimal discountValue,
                   BigDecimal minOrderAmount, BigDecimal maxDiscount, Integer quantity, Integer usedCount,
                   LocalDateTime startDate, LocalDateTime endDate, Boolean active) {
        this(voucherID, code, discountType, discountValue, minOrderAmount, maxDiscount,
                quantity, usedCount, startDate, endDate, active, SCOPE_ORDER);
    }

    public boolean isFreeShip() {
        return SCOPE_FREESHIP.equalsIgnoreCase(this.voucherScope);
    }

    public String getNormalizedScope() {
        return isFreeShip() ? SCOPE_FREESHIP : SCOPE_ORDER;
    }
}
