package com.example.DATN.util;

import java.math.BigDecimal;

/**
 * Tính phí vận chuyển thực tế cho đơn hàng điện máy / công nghệ tại FlareHub.
 * Đơn hàng không còn tự động miễn phí ship — khách hàng áp dụng mã Free Ship riêng để giảm/miễn phí vận chuyển.
 */
public final class ShippingFeeHelper {

    public static final BigDecimal TIER_SMALL_LIMIT = new BigDecimal("2000000");
    public static final BigDecimal TIER_MEDIUM_LIMIT = new BigDecimal("10000000");

    public static final BigDecimal FEE_SMALL = new BigDecimal("30000");
    public static final BigDecimal FEE_MEDIUM = new BigDecimal("50000");
    public static final BigDecimal FEE_BULKY = new BigDecimal("80000");

    private ShippingFeeHelper() {}

    public static BigDecimal calculateShippingFee(BigDecimal goodsSubtotal) {
        if (goodsSubtotal == null || goodsSubtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        if (goodsSubtotal.compareTo(TIER_SMALL_LIMIT) < 0) {
            return FEE_SMALL;
        }
        if (goodsSubtotal.compareTo(TIER_MEDIUM_LIMIT) < 0) {
            return FEE_MEDIUM;
        }
        return FEE_BULKY;
    }

    public static String describeTier(BigDecimal goodsSubtotal) {
        if (goodsSubtotal == null || goodsSubtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return "Chưa có sản phẩm";
        }
        if (goodsSubtotal.compareTo(TIER_SMALL_LIMIT) < 0) {
            return "Giao hàng tiêu chuẩn nội thành (30.000 ₫) — Áp dụng mã Free Ship riêng nếu có";
        }
        if (goodsSubtotal.compareTo(TIER_MEDIUM_LIMIT) < 0) {
            return "Giao hàng điện máy chuyên dụng (50.000 ₫) — Áp dụng mã Free Ship riêng nếu có";
        }
        return "Giao hàng điện máy cồng kềnh & đồng kiểm tận nơi (80.000 ₫) — Áp dụng mã Free Ship riêng nếu có";
    }
}
