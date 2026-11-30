package com.example.DATN.service;

import com.example.DATN.entity.Voucher;
import java.math.BigDecimal;

/**
 * Interface quản lý mã giảm giá, kiểm tra điều kiện áp dụng và khấu trừ khuyến mãi.
 * @author Tuấn Anh
 */
public interface VoucherService {
    Voucher validate(String code, BigDecimal orderTotal);          // nĂ©m IllegalStateException náº¿u khĂ´ng há»£p lá»‡
    BigDecimal calculateDiscount(Voucher voucher, BigDecimal orderTotal);
}
