package com.example.DATN.service;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.TradeInRequest;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.TradeInRequestRepository;
import com.example.DATN.repository.VoucherRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TradeInServiceTest {

    @Mock
    private TradeInRequestRepository tradeInRequestRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private VoucherRepository voucherRepository;

    @InjectMocks
    private TradeInService tradeInService;

    @Test
    void estimate_returnsHigherOfferForGrade1ThanGrade3() {
        Product tv = new Product();
        tv.setProductID(10);
        tv.setName("Smart TV OLED 65 inch");
        tv.setPrice(new BigDecimal("25000000"));
        when(productRepository.findById(10)).thenReturn(Optional.of(tv));

        TradeInService.TradeInQuote q1 = tradeInService.estimate(10, "Tivi / Smart TV", "GRADE_1");
        TradeInService.TradeInQuote q3 = tradeInService.estimate(10, "Tivi / Smart TV", "GRADE_3");

        assertTrue(q1.estimatedTradeInValue().compareTo(q3.estimatedTradeInValue()) > 0);
        assertEquals(new BigDecimal("2000000"), q1.subsidyBonus());
        assertEquals(tv.getPrice().subtract(q1.totalTradeInOffer()), q1.estimatedTopUp());
    }

    @Test
    void updateStatus_toApproved_autoGeneratesRealVoucherCode() {
        TradeInRequest req = new TradeInRequest();
        req.setTradeInID(7);
        req.setCustomerName("Nguyễn Văn A");
        req.setCustomerPhone("0909123456");
        req.setOldDeviceName("Tivi Samsung 50 inch");
        req.setTotalTradeInOffer(new BigDecimal("4500000"));
        req.setTargetProductPrice(new BigDecimal("18000000"));
        req.setStatus("PENDING");

        when(tradeInRequestRepository.findById(7)).thenReturn(Optional.of(req));
        when(voucherRepository.save(any(Voucher.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tradeInRequestRepository.save(any(TradeInRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeInRequest updated = tradeInService.updateStatus(7, "APPROVED", null, "Máy đẹp, duyệt thu ngay");

        assertEquals("APPROVED", updated.getStatus());
        assertNotNull(updated.getGeneratedVoucherCode());
        assertTrue(updated.getGeneratedVoucherCode().startsWith("TRADEIN-"));
        verify(voucherRepository, times(1)).save(any(Voucher.class));
    }
}
