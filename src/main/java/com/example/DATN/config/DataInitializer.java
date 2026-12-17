package com.example.DATN.config;

import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.StoreSettingRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.VoucherRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.example.DATN.entity.User;
import com.example.DATN.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner createDefaultAdmin(UserRepository userRepository, PasswordEncoder encoder) {
        return args -> {
            if (!userRepository.existsByUsername("admin")) {
                User admin = new User();
                admin.setUsername("admin");
                admin.setPassword(encoder.encode("admin123"));
                admin.setEmail("admin@flarehub.local");
                admin.setFullName("Administrator");
                admin.setRole("ADMIN");
                admin.setIsActive(true);
                userRepository.save(admin);
                System.out.println(">>> Da tao tai khoan admin / admin123");
            }
        };
    }

    @Bean
    CommandLineRunner createSampleVouchers(VoucherRepository voucherRepository) {
        return args -> {
            if (voucherRepository.count() == 0) {
                Voucher v1 = new Voucher();
                v1.setCode("GIAM10");
                v1.setDiscountType("PERCENT");
                v1.setDiscountValue(BigDecimal.valueOf(10));
                v1.setMinOrderAmount(BigDecimal.valueOf(500000));
                v1.setMaxDiscount(BigDecimal.valueOf(2000000));
                v1.setQuantity(100);
                v1.setStartDate(LocalDateTime.now());
                v1.setEndDate(LocalDateTime.now().plusMonths(6));
                voucherRepository.save(v1);

                Voucher v2 = new Voucher();
                v2.setCode("SALE200K");
                v2.setDiscountType("AMOUNT");
                v2.setDiscountValue(BigDecimal.valueOf(200000));
                v2.setMinOrderAmount(BigDecimal.valueOf(2000000));
                v2.setQuantity(50);
                v2.setStartDate(LocalDateTime.now());
                v2.setEndDate(LocalDateTime.now().plusMonths(6));
                voucherRepository.save(v2);
            }
        };
    }

    @Bean
    CommandLineRunner createDefaultStoreSetting(StoreSettingRepository storeSettingRepository) {
        return args -> {
            if (storeSettingRepository.count() == 0) {
                StoreSetting setting = new StoreSetting();
                setting.setStoreName("FlareHub Flagship Store — TP. Hồ Chí Minh");
                setting.setAddress("Số 134 Nguyễn Thái Học, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh");
                setting.setPhone("1800.2097 - 098.123.4567");
                setting.setEmail("cskh@flarehub.vn");
                setting.setOpeningHours("08:00 - 21:30 (Cả Thứ 7, CN & Ngày lễ)");
                setting.setMapEmbedUrl("");
                setting.setUpdatedAt(LocalDateTime.now());
                storeSettingRepository.save(setting);
                System.out.println(">>> Da khoi tao thong tin cua hang & ban do FlareHub");
            }
        };
    }

    @Bean
    CommandLineRunner syncDefaultVariantImages(ProductVariantRepository variantRepository) {
        return args -> {
            try {
                Map<String, String> skuToImage = Map.ofEntries(
                        Map.entry("SAM-TV-43", "/uploads/products/tv-samsung-crystal-43.svg"),
                        Map.entry("SAM-TV-55", "/uploads/products/tv-samsung-crystal.svg"),
                        Map.entry("SAM-TV-65", "/uploads/products/tv-samsung-crystal-65.svg"),
                        Map.entry("SNY-TV-50", "/uploads/products/tv-sony-bravia-50.svg"),
                        Map.entry("SNY-TV-65", "/uploads/products/tv-sony-bravia.svg"),
                        Map.entry("SNY-TV-75", "/uploads/products/tv-sony-bravia-75.svg"),
                        Map.entry("SND-SAM-BLK", "/uploads/products/soundbar-samsung.svg"),
                        Map.entry("SND-SAM-SLV", "/uploads/products/soundbar-samsung-silver.svg"),
                        Map.entry("FR-LG-SLV", "/uploads/products/fridge-lg-sidebyside.svg"),
                        Map.entry("FR-LG-BLK", "/uploads/products/fridge-lg-sidebyside-black.svg"),
                        Map.entry("FR-PAN-SLV", "/uploads/products/fridge-panasonic.svg"),
                        Map.entry("FR-PAN-BLK", "/uploads/products/fridge-panasonic-black.svg"),
                        Map.entry("WM-LG-9W", "/uploads/products/washing-machine-lg.svg"),
                        Map.entry("WM-LG-9G", "/uploads/products/washing-machine-lg-grey.svg"),
                        Map.entry("WM-LG-10G", "/uploads/products/washing-machine-lg-10kg-grey.svg"),
                        Map.entry("WM-ELX-W", "/uploads/products/washing-machine-electrolux-white.svg"),
                        Map.entry("WM-ELX-G", "/uploads/products/washing-machine-electrolux.svg"),
                        Map.entry("AC-DKN-10", "/uploads/products/ac-daikin-inverter.svg"),
                        Map.entry("AC-DKN-15", "/uploads/products/ac-daikin-inverter-15.svg"),
                        Map.entry("AC-DKN-20", "/uploads/products/ac-daikin-inverter-20.svg"),
                        Map.entry("AC-PAN-10", "/uploads/products/ac-panasonic-nanoe.svg"),
                        Map.entry("AC-PAN-15", "/uploads/products/ac-panasonic-nanoe-15.svg"),
                        Map.entry("RB-DRM-WHT", "/uploads/products/robot-dreame-l10s.svg"),
                        Map.entry("RB-DRM-BLK", "/uploads/products/robot-dreame-l10s-black.svg"),
                        Map.entry("RB-ROB-WHT", "/uploads/products/robot-roborock-qrevo.svg"),
                        Map.entry("RB-ROB-BLK", "/uploads/products/robot-roborock-qrevo-black.svg"),
                        Map.entry("AP-MI-PRO", "/uploads/products/airpurifier-xiaomi-pro4.svg"),
                        Map.entry("AP-MI-CMP", "/uploads/products/airpurifier-xiaomi-compact.svg"),
                        Map.entry("AF-PHI-72", "/uploads/products/airfryer-philips.svg"),
                        Map.entry("AF-PHI-62", "/uploads/products/airfryer-philips-silver.svg"),
                        Map.entry("LK-KAA-BLK", "/uploads/products/smartlock-kaadas.svg"),
                        Map.entry("LK-KAA-COP", "/uploads/products/smartlock-kaadas-copper.svg"),
                        Map.entry("CAM-EZV-32", "/uploads/products/camera-ezviz-c8w.svg"),
                        Map.entry("CAM-EZV-64", "/uploads/products/camera-ezviz-c8w-64gb.svg"),
                        Map.entry("CAM-EZV-128", "/uploads/products/camera-ezviz-c8w-128gb.svg")
                );

                List<ProductVariant> variants = variantRepository.findAll();
                int updated = 0;
                for (ProductVariant v : variants) {
                    if (v.getSku() == null) continue;
                    String target = skuToImage.get(v.getSku().trim().toUpperCase(Locale.ROOT));
                    if (target == null) continue;
                    String current = v.getImageURL();
                    boolean isDefaultSvg = (current == null || current.isBlank()
                            || (current.startsWith("/uploads/products/") && current.endsWith(".svg")));
                    if (isDefaultSvg && !target.equals(current)) {
                        v.setImageURL(target);
                        variantRepository.save(v);
                        updated++;
                    }
                }
                if (updated > 0) {
                    System.out.println(">>> Da dong bo hinh anh rieng cho " + updated + " bien the san pham");
                }
            } catch (Exception ignored) {
            }
        };
    }

    @Bean
    CommandLineRunner ensureSupportChatUnicodeColumns(JdbcTemplate jdbcTemplate) {
        return args -> {
            try {
                String sqlCheck = "SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = ? AND COLUMN_NAME = ?";
                String custType = jdbcTemplate.query(sqlCheck, rs -> rs.next() ? rs.getString(1) : null, "SupportTickets", "CustomerName");
                if ("varchar".equalsIgnoreCase(custType)) {
                    jdbcTemplate.execute("ALTER TABLE SupportTickets ALTER COLUMN CustomerName NVARCHAR(120) NOT NULL");
                }
                String senderType = jdbcTemplate.query(sqlCheck, rs -> rs.next() ? rs.getString(1) : null, "SupportMessages", "SenderName");
                if ("varchar".equalsIgnoreCase(senderType)) {
                    jdbcTemplate.execute("ALTER TABLE SupportMessages ALTER COLUMN SenderName NVARCHAR(120) NOT NULL");
                }
                String contentType = jdbcTemplate.query(sqlCheck, rs -> rs.next() ? rs.getString(1) : null, "SupportMessages", "Content");
                if ("varchar".equalsIgnoreCase(contentType)) {
                    jdbcTemplate.execute("ALTER TABLE SupportMessages ALTER COLUMN Content NVARCHAR(2000) NOT NULL");
                }
            } catch (Exception ignored) {
            }
        };
    }
}
