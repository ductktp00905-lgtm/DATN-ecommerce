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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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
    public static final int EXTRA_SPIN_COST_POINTS = 30;
    public static final int[] CHECKIN_REWARDS = {5, 10, 15, 20, 25, 30, 50};

    public record RedeemOption(String code, String title, int costPoints, BigDecimal discountValue, BigDecimal minOrderAmount) {}
    public record CheckInResult(int streakDay, int pointsEarned, int newBalance) {}
    public record SpinPrize(int index, String label, int rewardPoints, BigDecimal voucherDiscount, BigDecimal voucherMinOrder, int weight) {}
    public record SpinResult(int prizeIndex, String prizeLabel, int pointsDelta, String voucherCode, int newBalance, boolean freeSpinUsed, String message) {}

    public static final List<SpinPrize> WHEEL_PRIZES = List.of(
            new SpinPrize(0, "+10 điểm F-Member", 10, null, null, 28),
            new SpinPrize(1, "Voucher 30.000 ₫", 0, new BigDecimal("30000"), new BigDecimal("300000"), 18),
            new SpinPrize(2, "+30 điểm F-Member", 30, null, null, 20),
            new SpinPrize(3, "Voucher 100.000 ₫", 0, new BigDecimal("100000"), new BigDecimal("1000000"), 10),
            new SpinPrize(4, "+50 điểm F-Member", 50, null, null, 12),
            new SpinPrize(5, "Quà an ủi +5 điểm", 5, null, null, 12)
    );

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

    /**
     * Điểm danh hằng ngày theo chuỗi 7 ngày (+5, +10, +15, +20, +25, +30, +50 điểm).
     */
    @Transactional
    public CheckInResult dailyCheckIn(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy tài khoản người dùng."));

        LocalDate today = LocalDate.now();
        if (user.getLastCheckInDate() != null && user.getLastCheckInDate().equals(today)) {
            throw new IllegalStateException("Bạn đã điểm danh nhận điểm hôm nay rồi! Hãy quay lại vào ngày mai nhé.");
        }

        int nextStreak;
        if (user.getLastCheckInDate() != null && user.getLastCheckInDate().equals(today.minusDays(1))) {
            nextStreak = (user.getSafeCheckInStreak() % 7) + 1;
        } else {
            nextStreak = 1;
        }
        int reward = CHECKIN_REWARDS[nextStreak - 1];
        int newBalance = user.getSafeLoyaltyPoints() + reward;
        int newLifetime = user.getSafeLifetimePoints() + reward;

        user.setLastCheckInDate(today);
        user.setCheckInStreak(nextStreak);
        user.setLoyaltyPoints(newBalance);
        user.setLifetimePoints(newLifetime);
        userRepository.save(user);

        PointTransaction tx = new PointTransaction();
        tx.setUser(user);
        tx.setPointsChange(reward);
        tx.setBalanceAfter(newBalance);
        tx.setTransactionType("DAILY_CHECKIN");
        tx.setReferenceCode("CHK-" + today);
        tx.setDescription("Điểm danh Ngày " + nextStreak + "/7 — Nhận +" + reward + " điểm F-Member");
        tx.setCreatedAt(LocalDateTime.now());
        pointTransactionRepository.save(tx);

        return new CheckInResult(nextStreak, reward, newBalance);
    }

    /**
     * Vòng quay may mắn F-Member:
     * - Mỗi ngày miễn phí 1 lượt đầu tiên.
     * - Quay thêm tốn 30 điểm / lượt.
     * - Nếu trúng ô Voucher sẽ phát hành mã giảm giá thật (SPIN-XXXXXX, HSD 30 ngày).
     */
    @Transactional
    public SpinResult spinLuckyWheel(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy tài khoản người dùng."));

        LocalDate today = LocalDate.now();
        boolean isFree = user.getLastSpinDate() == null || !user.getLastSpinDate().equals(today);
        int cost = isFree ? 0 : EXTRA_SPIN_COST_POINTS;

        int current = user.getSafeLoyaltyPoints();
        if (current < cost) {
            throw new IllegalStateException("Bạn đã hết lượt quay miễn phí hôm nay và cần " + EXTRA_SPIN_COST_POINTS
                    + " điểm để quay thêm (hiện có " + current + " điểm).");
        }

        int totalWeight = WHEEL_PRIZES.stream().mapToInt(SpinPrize::weight).sum();
        int roll = ThreadLocalRandom.current().nextInt(totalWeight);
        SpinPrize picked = WHEEL_PRIZES.get(0);
        int acc = 0;
        for (SpinPrize p : WHEEL_PRIZES) {
            acc += p.weight();
            if (roll < acc) {
                picked = p;
                break;
            }
        }

        int delta = picked.rewardPoints() - cost;
        int newBalance = Math.max(0, current + delta);
        user.setLoyaltyPoints(newBalance);
        if (picked.rewardPoints() > 0) {
            user.setLifetimePoints(user.getSafeLifetimePoints() + picked.rewardPoints());
        }
        if (isFree) {
            user.setLastSpinDate(today);
        }
        userRepository.save(user);

        String voucherCode = null;
        if (picked.voucherDiscount() != null && picked.voucherDiscount().compareTo(BigDecimal.ZERO) > 0) {
            voucherCode = "SPIN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
            Voucher v = new Voucher();
            v.setCode(voucherCode);
            v.setDiscountType("AMOUNT");
            v.setDiscountValue(picked.voucherDiscount());
            v.setMinOrderAmount(picked.voucherMinOrder() != null ? picked.voucherMinOrder() : BigDecimal.ZERO);
            v.setQuantity(1);
            v.setUsedCount(0);
            v.setStartDate(LocalDateTime.now().minusMinutes(1));
            v.setEndDate(LocalDateTime.now().plusDays(30));
            v.setActive(true);
            voucherRepository.save(v);
        }

        String desc = "Vòng quay may mắn" + (isFree ? " (Miễn phí)" : " (-" + cost + "đ)")
                + ": Trúng " + picked.label()
                + (voucherCode != null ? (" — Mã: " + voucherCode) : "");

        PointTransaction tx = new PointTransaction();
        tx.setUser(user);
        tx.setPointsChange(delta);
        tx.setBalanceAfter(newBalance);
        tx.setTransactionType("LUCKY_SPIN");
        tx.setReferenceCode(voucherCode != null ? voucherCode : ("SPIN-" + today));
        tx.setDescription(desc);
        tx.setCreatedAt(LocalDateTime.now());
        pointTransactionRepository.save(tx);

        String msg = voucherCode != null
                ? ("🎉 Chúc mừng bạn trúng " + picked.label() + "! Mã giảm giá thật của bạn: " + voucherCode)
                : ("🎉 Chúc mừng bạn quay trúng " + picked.label() + "!");

        return new SpinResult(picked.index(), picked.label(), delta, voucherCode, newBalance, isFree, msg);
    }
}
