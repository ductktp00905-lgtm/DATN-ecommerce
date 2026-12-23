package com.example.DATN.service;

import com.example.DATN.entity.Order;
import com.example.DATN.entity.PointTransaction;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.PointTransactionRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.VoucherRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Nghiệp vụ Tích điểm Thành viên & Hạng F-Member VIP:
 * - Tích điểm tự động khi đơn hoàn thành: 1 điểm / 100.000 ₫ (chống cộng trùng theo mã đơn).
 * - Thưởng +20 điểm khi khách gửi đánh giá sản phẩm đã mua.
 * - Đổi điểm lấy Voucher giảm giá thật dùng ngay lúc thanh toán.
 * - Quản trị viên thưởng / điều chỉnh điểm cho khách hàng.
 */
@Service
public class LoyaltyPointService {

    public static final BigDecimal VND_PER_POINT = new BigDecimal("100000");
    public static final int REVIEW_REWARD_POINTS = 20;

    public record RedeemOption(String code, String title, int costPoints, BigDecimal discountValue, BigDecimal minOrderAmount) {}

    public static final List<RedeemOption> REDEEM_OPTIONS = List.of(
            new RedeemOption("V50K", "Voucher giảm 50.000 ₫", 100, new BigDecimal("50000"), new BigDecimal("500000")),
            new RedeemOption("V120K", "Voucher giảm 120.000 ₫", 200, new BigDecimal("120000"), new BigDecimal("1000000")),
            new RedeemOption("V350K", "Voucher giảm 350.000 ₫", 500, new BigDecimal("350000"), new BigDecimal("3000000")),
            new RedeemOption("V800K", "Voucher giảm 800.000 ₫", 1000, new BigDecimal("800000"), new BigDecimal("6000000"))
    );

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PointTransactionRepository pointTransactionRepository;

    @Autowired
    private VoucherRepository voucherRepository;

    @Transactional
    public int earnPointsForCompletedOrder(Order order) {
        if (order == null || order.getUser() == null || order.getUser().getUserID() == null) return 0;
        if (order.getOrderID() == null || order.getTotalAmount() == null) return 0;

        String ref = "#" + order.getOrderID();
        Integer uid = order.getUser().getUserID();
        if (pointTransactionRepository.existsByUser_UserIDAndTransactionTypeAndReferenceCode(uid, "EARN_ORDER", ref)) {
            return 0;
        }

        int earned = order.getTotalAmount().divide(VND_PER_POINT, 0, RoundingMode.DOWN).intValue();
        if (earned <= 0) {
            earned = 1; // Đơn nhỏ vẫn thưởng tối thiểu 1 điểm tri ân
        }

        User user = userRepository.findById(uid).orElse(order.getUser());
        int newBalance = user.getSafeLoyaltyPoints() + earned;
        int newLifetime = user.getSafeLifetimePoints() + earned;
        user.setLoyaltyPoints(newBalance);
        user.setLifetimePoints(newLifetime);
        userRepository.save(user);

        PointTransaction tx = new PointTransaction();
        tx.setUser(user);
        tx.setPointsChange(earned);
        tx.setBalanceAfter(newBalance);
        tx.setTransactionType("EARN_ORDER");
        tx.setReferenceCode(ref);
        tx.setDescription("Tích +" + earned + " điểm F-Member từ đơn hàng hoàn thành " + ref);
        tx.setCreatedAt(LocalDateTime.now());
        pointTransactionRepository.save(tx);
        return earned;
    }

    @Transactional
    public int earnPointsForReview(User user, Integer productId, String productName) {
        if (user == null || user.getUserID() == null || productId == null) return 0;
        String ref = "REV-SP" + productId;
        Integer uid = user.getUserID();
        if (pointTransactionRepository.existsByUser_UserIDAndTransactionTypeAndReferenceCode(uid, "EARN_REVIEW", ref)) {
            return 0;
        }
        User fresh = userRepository.findById(uid).orElse(user);
        int newBalance = fresh.getSafeLoyaltyPoints() + REVIEW_REWARD_POINTS;
        int newLifetime = fresh.getSafeLifetimePoints() + REVIEW_REWARD_POINTS;
        fresh.setLoyaltyPoints(newBalance);
        fresh.setLifetimePoints(newLifetime);
        userRepository.save(fresh);

        PointTransaction tx = new PointTransaction();
        tx.setUser(fresh);
        tx.setPointsChange(REVIEW_REWARD_POINTS);
        tx.setBalanceAfter(newBalance);
        tx.setTransactionType("EARN_REVIEW");
        tx.setReferenceCode(ref);
        tx.setDescription("Thưởng +" + REVIEW_REWARD_POINTS + " điểm đánh giá sản phẩm: "
                + (productName != null ? productName : ("#" + productId)));
        tx.setCreatedAt(LocalDateTime.now());
        pointTransactionRepository.save(tx);
        return REVIEW_REWARD_POINTS;
    }

    @Transactional
    public Voucher redeemPointsForVoucher(Integer userId, String optionCode) {
        RedeemOption opt = REDEEM_OPTIONS.stream()
                .filter(o -> o.code().equalsIgnoreCase(optionCode))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Gói đổi điểm không hợp lệ."));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy tài khoản người dùng."));

        int current = user.getSafeLoyaltyPoints();
        if (current < opt.costPoints()) {
            throw new IllegalStateException("Bạn cần tối thiểu " + opt.costPoints()
                    + " điểm để đổi " + opt.title() + " (hiện có " + current + " điểm).");
        }

        int newBalance = current - opt.costPoints();
        user.setLoyaltyPoints(newBalance);
        userRepository.save(user);

        String voucherCode = "FMEM-" + opt.code() + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
        Voucher v = new Voucher();
        v.setCode(voucherCode);
        v.setDiscountType("AMOUNT");
        v.setDiscountValue(opt.discountValue());
        v.setMinOrderAmount(opt.minOrderAmount());
        v.setQuantity(1);
        v.setUsedCount(0);
        v.setStartDate(LocalDateTime.now().minusMinutes(1));
        v.setEndDate(LocalDateTime.now().plusDays(30));
        v.setActive(true);
        Voucher savedVoucher = voucherRepository.save(v);

        PointTransaction tx = new PointTransaction();
        tx.setUser(user);
        tx.setPointsChange(-opt.costPoints());
        tx.setBalanceAfter(newBalance);
        tx.setTransactionType("REDEEM_VOUCHER");
        tx.setReferenceCode(savedVoucher.getCode());
        tx.setDescription("Đổi " + opt.costPoints() + " điểm lấy " + opt.title() + " — Mã: " + savedVoucher.getCode());
        tx.setCreatedAt(LocalDateTime.now());
        pointTransactionRepository.save(tx);

        return savedVoucher;
    }

    @Transactional
    public PointTransaction adminAdjustPoints(Integer userId, int deltaPoints, String reason, String adminName) {
        if (deltaPoints == 0) {
            throw new IllegalStateException("Số điểm điều chỉnh phải khác 0.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy người dùng #" + userId));

        int current = user.getSafeLoyaltyPoints();
        int newBalance = Math.max(0, current + deltaPoints);
        user.setLoyaltyPoints(newBalance);
        if (deltaPoints > 0) {
            user.setLifetimePoints(user.getSafeLifetimePoints() + deltaPoints);
        }
        userRepository.save(user);

        String cleanReason = (reason != null && !reason.trim().isEmpty())
                ? reason.trim()
                : (deltaPoints > 0 ? "Quản trị viên thưởng điểm tri ân" : "Quản trị viên điều chỉnh điểm");

        PointTransaction tx = new PointTransaction();
        tx.setUser(user);
        tx.setPointsChange(deltaPoints);
        tx.setBalanceAfter(newBalance);
        tx.setTransactionType("ADMIN_ADJUST");
        tx.setReferenceCode("ADMIN-" + (adminName != null ? adminName : "admin"));
        tx.setDescription(cleanReason + " (bởi " + (adminName != null ? adminName : "admin") + ")");
        tx.setCreatedAt(LocalDateTime.now());
        return pointTransactionRepository.save(tx);
    }
}
