package com.example.DATN.service;

import com.example.DATN.entity.Order;
import com.example.DATN.entity.PointTransaction;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.PointTransactionRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.VoucherRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoyaltyPointServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PointTransactionRepository pointTransactionRepository;
    @Mock private VoucherRepository voucherRepository;

    private LoyaltyPointService loyaltyService;

    @BeforeEach
    void setUp() {
        loyaltyService = new LoyaltyPointService();
        ReflectionTestUtils.setField(loyaltyService, "userRepository", userRepository);
        ReflectionTestUtils.setField(loyaltyService, "pointTransactionRepository", pointTransactionRepository);
        ReflectionTestUtils.setField(loyaltyService, "voucherRepository", voucherRepository);
    }

    @Test
    void earnPointsForCompletedOrder_awards1PointPer100kAndPreventsDuplicates() {
        User u = new User();
        u.setUserID(5);
        u.setUsername("khachvip");
        u.setLoyaltyPoints(50);
        u.setLifetimePoints(50);

        Order o = new Order();
        o.setOrderID(4300);
        o.setUser(u);
        o.setTotalAmount(new BigDecimal("20000000")); // 20 triệu -> +200 điểm -> tổng 250 -> lên hạng F-Silver!

        when(pointTransactionRepository.existsByUser_UserIDAndTransactionTypeAndReferenceCode(5, "EARN_ORDER", "#4300"))
                .thenReturn(false);
        when(userRepository.findById(5)).thenReturn(Optional.of(u));

        int earned = loyaltyService.earnPointsForCompletedOrder(o);

        assertEquals(200, earned);
        assertEquals(250, u.getSafeLoyaltyPoints());
        assertEquals(250, u.getSafeLifetimePoints());
        assertEquals("F-Silver", u.getMemberTier());
        verify(pointTransactionRepository).save(any(PointTransaction.class));

        // Gọi lại lần 2 phải bỏ qua không cộng trùng
        when(pointTransactionRepository.existsByUser_UserIDAndTransactionTypeAndReferenceCode(5, "EARN_ORDER", "#4300"))
                .thenReturn(true);
        assertEquals(0, loyaltyService.earnPointsForCompletedOrder(o));
    }

    @Test
    void earnPointsForReview_awards20Points() {
        User u = new User();
        u.setUserID(6);
        u.setLoyaltyPoints(0);
        u.setLifetimePoints(0);

        when(pointTransactionRepository.existsByUser_UserIDAndTransactionTypeAndReferenceCode(6, "EARN_REVIEW", "REV-SP1"))
                .thenReturn(false);
        when(userRepository.findById(6)).thenReturn(Optional.of(u));

        int earned = loyaltyService.earnPointsForReview(u, 1, "Smart Tivi Samsung");

        assertEquals(20, earned);
        assertEquals(20, u.getSafeLoyaltyPoints());
        verify(pointTransactionRepository).save(any(PointTransaction.class));
    }

    @Test
    void redeemPointsForVoucher_deductsAvailablePointsKeepsLifetimeTierAndCreatesRealVoucher() {
        User u = new User();
        u.setUserID(7);
        u.setUsername("goldmember");
        u.setLoyaltyPoints(250);
        u.setLifetimePoints(1200); // F-Gold

        when(userRepository.findById(7)).thenReturn(Optional.of(u));
        when(voucherRepository.save(any(Voucher.class))).thenAnswer(inv -> inv.getArgument(0));

        Voucher v = loyaltyService.redeemPointsForVoucher(7, "V120K");

        assertNotNull(v);
        assertTrue(v.getCode().startsWith("FMEM-V120K-"));
        assertEquals(new BigDecimal("120000"), v.getDiscountValue());
        assertEquals(50, u.getSafeLoyaltyPoints()); // 250 - 200
        assertEquals(1200, u.getSafeLifetimePoints()); // Hạng F-Gold giữ nguyên!
        assertEquals("F-Gold", u.getMemberTier());
    }

    @Test
    void redeemPointsForVoucher_rejectsWhenInsufficientPoints() {
        User u = new User();
        u.setUserID(8);
        u.setLoyaltyPoints(40);
        when(userRepository.findById(8)).thenReturn(Optional.of(u));

        assertThrows(IllegalStateException.class, () -> loyaltyService.redeemPointsForVoucher(8, "V50K"));
    }
}
