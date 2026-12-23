package com.example.DATN.service;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.TradeInRequest;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.TradeInRequestRepository;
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
 * Nghiệp vụ Thu cũ đổi mới / Lên đời thiết bị (Trade-in):
 * - Định giá thiết bị cũ theo ngành hàng & tình trạng máy (Loại 1 / Loại 2 / Loại 3).
 * - Tính trợ giá lên đời (tối đa 2.000.000 ₫ tùy phân khúc sản phẩm mới).
 * - Khi Admin duyệt hồ sơ, tự động sinh mã Voucher giảm giá thật (TRADEIN-XXXXXX) để khách đặt máy mới.
 */
@Service
public class TradeInService {

    public static final List<String> DEVICE_CATEGORIES = List.of(
            "Tivi / Smart TV",
            "Tủ lạnh / Tủ đông",
            "Máy giặt / Máy sấy",
            "Điều hòa / Máy lạnh",
            "Laptop / PC / Màn hình",
            "Robot hút bụi / Lọc không khí",
            "Gia dụng nhà bếp / Khác"
    );

    public record TradeInQuote(
            BigDecimal estimatedTradeInValue,
            BigDecimal subsidyBonus,
            BigDecimal totalTradeInOffer,
            BigDecimal targetProductPrice,
            BigDecimal estimatedTopUp
    ) {}

    @Autowired
    private TradeInRequestRepository tradeInRequestRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private VoucherRepository voucherRepository;

    public BigDecimal referencePriceForCategory(String category) {
        String c = category != null ? category.toLowerCase(Locale.ROOT) : "";
        if (c.contains("tivi")) return new BigDecimal("12000000");
        if (c.contains("tủ lạnh") || c.contains("tủ đông")) return new BigDecimal("11000000");
        if (c.contains("máy giặt") || c.contains("máy sấy")) return new BigDecimal("9500000");
        if (c.contains("điều hòa") || c.contains("máy lạnh")) return new BigDecimal("9000000");
        if (c.contains("laptop") || c.contains("pc")) return new BigDecimal("14000000");
        if (c.contains("robot") || c.contains("lọc")) return new BigDecimal("6500000");
        return new BigDecimal("4500000");
    }

    private BigDecimal roundToTenThousand(BigDecimal val) {
        if (val == null) return BigDecimal.ZERO;
        BigDecimal unit = new BigDecimal("10000");
        return val.divide(unit, 0, RoundingMode.HALF_UP).multiply(unit);
    }

    public TradeInQuote estimate(Integer targetProductId, String oldDeviceCategory, String conditionGrade) {
        BigDecimal targetPrice = BigDecimal.ZERO;
        if (targetProductId != null) {
            Product target = productRepository.findById(targetProductId).orElse(null);
            if (target != null) {
                targetPrice = target.getMinPrice() != null ? target.getMinPrice()
                        : (target.getPrice() != null ? target.getPrice() : BigDecimal.ZERO);
            }
        }

        BigDecimal baseRef = referencePriceForCategory(oldDeviceCategory);
        if (targetPrice.compareTo(BigDecimal.ZERO) > 0) {
            // Neo thêm vào phân khúc sản phẩm khách muốn lên đời để định giá hợp lý
            baseRef = baseRef.add(targetPrice).divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP);
        }

        BigDecimal rate;
        if ("GRADE_1".equalsIgnoreCase(conditionGrade)) {
            rate = new BigDecimal("0.42");
        } else if ("GRADE_2".equalsIgnoreCase(conditionGrade)) {
            rate = new BigDecimal("0.30");
        } else {
            rate = new BigDecimal("0.18");
        }

        BigDecimal rawTradeIn = roundToTenThousand(baseRef.multiply(rate));
        if (targetPrice.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal maxTradeIn = roundToTenThousand(targetPrice.multiply(new BigDecimal("0.55")));
            if (rawTradeIn.compareTo(maxTradeIn) > 0) {
                rawTradeIn = maxTradeIn;
            }
        }
        if (rawTradeIn.compareTo(new BigDecimal("300000")) < 0) {
            rawTradeIn = new BigDecimal("300000");
        }

        BigDecimal subsidy;
        BigDecimal tierRef = targetPrice.compareTo(BigDecimal.ZERO) > 0 ? targetPrice : baseRef;
        if (tierRef.compareTo(new BigDecimal("18000000")) >= 0) {
            subsidy = new BigDecimal("2000000");
        } else if (tierRef.compareTo(new BigDecimal("10000000")) >= 0) {
            subsidy = new BigDecimal("1200000");
        } else if (tierRef.compareTo(new BigDecimal("5000000")) >= 0) {
            subsidy = new BigDecimal("700000");
        } else {
            subsidy = new BigDecimal("400000");
        }

        BigDecimal totalOffer = rawTradeIn.add(subsidy);
        if (targetPrice.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal maxOffer = roundToTenThousand(targetPrice.multiply(new BigDecimal("0.70")));
            if (totalOffer.compareTo(maxOffer) > 0) {
                totalOffer = maxOffer;
            }
        }
        BigDecimal topUp = targetPrice.compareTo(BigDecimal.ZERO) > 0
                ? targetPrice.subtract(totalOffer).max(BigDecimal.ZERO)
                : BigDecimal.ZERO;

        return new TradeInQuote(rawTradeIn, subsidy, totalOffer, targetPrice, topUp);
    }

    @Transactional
    public TradeInRequest submitRequest(User user,
                                        Integer targetProductId,
                                        String customerName,
                                        String customerPhone,
                                        String oldDeviceCategory,
                                        String oldDeviceName,
                                        String conditionGrade,
                                        String oldDeviceNote) {
        String cleanName = customerName != null ? customerName.trim() : "";
        String cleanPhone = customerPhone != null ? customerPhone.trim() : "";
        String cleanOldName = oldDeviceName != null ? oldDeviceName.trim() : "";
        if (cleanName.isEmpty() || cleanPhone.isEmpty() || cleanOldName.isEmpty()) {
            throw new IllegalStateException("Vui lòng nhập đầy đủ họ tên, số điện thoại và tên thiết bị cũ.");
        }

        String grade = ("GRADE_1".equalsIgnoreCase(conditionGrade)
                || "GRADE_2".equalsIgnoreCase(conditionGrade)
                || "GRADE_3".equalsIgnoreCase(conditionGrade))
                ? conditionGrade.toUpperCase(Locale.ROOT) : "GRADE_1";

        Product target = targetProductId != null ? productRepository.findById(targetProductId).orElse(null) : null;
        TradeInQuote quote = estimate(target != null ? target.getProductID() : null, oldDeviceCategory, grade);

        TradeInRequest req = new TradeInRequest();
        req.setUser(user);
        req.setTargetProduct(target);
        req.setCustomerName(cleanName);
        req.setCustomerPhone(cleanPhone);
        req.setOldDeviceCategory(oldDeviceCategory != null && !oldDeviceCategory.isBlank()
                ? oldDeviceCategory.trim() : "Gia dụng nhà bếp / Khác");
        req.setOldDeviceName(cleanOldName);
        req.setConditionGrade(grade);
        req.setOldDeviceNote(oldDeviceNote != null ? oldDeviceNote.trim() : "");
        req.setEstimatedTradeInValue(quote.estimatedTradeInValue());
        req.setSubsidyBonus(quote.subsidyBonus());
        req.setTotalTradeInOffer(quote.totalTradeInOffer());
        req.setTargetProductPrice(quote.targetProductPrice());
        req.setEstimatedTopUp(quote.estimatedTopUp());
        req.setStatus("PENDING");
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        return tradeInRequestRepository.save(req);
    }

    @Transactional
    public TradeInRequest updateStatus(Integer tradeInId, String newStatus, BigDecimal customOffer, String adminNote) {
        TradeInRequest req = tradeInRequestRepository.findById(tradeInId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy hồ sơ thu cũ đổi mới #" + tradeInId));

        String normalized = newStatus != null ? newStatus.trim().toUpperCase(Locale.ROOT) : "PENDING";
        if (!List.of("PENDING", "APPROVED", "COMPLETED", "REJECTED").contains(normalized)) {
            throw new IllegalStateException("Trạng thái hồ sơ không hợp lệ.");
        }

        if (customOffer != null && customOffer.compareTo(BigDecimal.ZERO) > 0) {
            req.setTotalTradeInOffer(customOffer);
            if (req.getTargetProductPrice() != null && req.getTargetProductPrice().compareTo(BigDecimal.ZERO) > 0) {
                req.setEstimatedTopUp(req.getTargetProductPrice().subtract(customOffer).max(BigDecimal.ZERO));
            }
        }

        req.setStatus(normalized);
        if (adminNote != null) {
            req.setAdminNote(adminNote.trim());
        }
        req.setUpdatedAt(LocalDateTime.now());

        // Tự động phát hành Voucher trợ giá thật khi duyệt hồ sơ
        if ("APPROVED".equals(normalized)
                && (req.getGeneratedVoucherCode() == null || req.getGeneratedVoucherCode().isBlank())
                && req.getTotalTradeInOffer() != null
                && req.getTotalTradeInOffer().compareTo(BigDecimal.ZERO) > 0) {
            String code = "TRADEIN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
            Voucher v = new Voucher();
            v.setCode(code);
            v.setDiscountType("AMOUNT");
            v.setDiscountValue(req.getTotalTradeInOffer());
            v.setMinOrderAmount(BigDecimal.ZERO);
            v.setQuantity(1);
            v.setUsedCount(0);
            v.setStartDate(LocalDateTime.now().minusMinutes(1));
            v.setEndDate(LocalDateTime.now().plusDays(30));
            v.setActive(true);
            voucherRepository.save(v);
            req.setGeneratedVoucherCode(code);
        }

        return tradeInRequestRepository.save(req);
    }
}
