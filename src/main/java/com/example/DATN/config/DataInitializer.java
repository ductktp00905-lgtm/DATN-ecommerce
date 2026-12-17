package com.example.DATN.config;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductImage;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.ProductImageRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.VoucherRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Configuration
public class DataInitializer {

    private record VariantSeed(
            int productId,
            String sku,
            String variantName,
            String size,
            String color,
            String colorHex,
            long price,
            int stock,
            String imageUrl,
            boolean isDefault
    ) {}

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
    CommandLineRunner syncDefaultVariantImages(
            ProductRepository productRepository,
            ProductImageRepository productImageRepository,
            ProductVariantRepository variantRepository) {
        return args -> {
            try {
                // 1. Nâng cấp ảnh chính của sản phẩm & thư viện ảnh từ SVG mẫu sang ảnh studio chân thực (.jpg)
                Map<String, String> svgToPhoto = Map.ofEntries(
                        Map.entry("/uploads/products/tv-samsung-crystal.svg", "/uploads/products/tv-samsung-crystal.jpg"),
                        Map.entry("/uploads/products/tv-sony-bravia.svg", "/uploads/products/tv-sony-bravia.jpg"),
                        Map.entry("/uploads/products/soundbar-samsung.svg", "/uploads/products/soundbar-samsung.jpg"),
                        Map.entry("/uploads/products/fridge-lg-sidebyside.svg", "/uploads/products/fridge-lg-sidebyside.jpg"),
                        Map.entry("/uploads/products/fridge-panasonic.svg", "/uploads/products/fridge-panasonic.jpg"),
                        Map.entry("/uploads/products/washing-machine-lg.svg", "/uploads/products/washing-machine-lg.jpg"),
                        Map.entry("/uploads/products/washing-machine-electrolux.svg", "/uploads/products/washing-machine-electrolux.jpg"),
                        Map.entry("/uploads/products/robot-dreame-l10s.svg", "/uploads/products/robot-dreame-l10s.jpg"),
                        Map.entry("/uploads/products/robot-roborock-qrevo.svg", "/uploads/products/robot-roborock-qrevo.jpg"),
                        Map.entry("/uploads/products/smartlock-kaadas.svg", "/uploads/products/smartlock-kaadas.jpg")
                );

                List<Product> allProducts = productRepository.findAll();
                Map<Integer, Product> productMap = new HashMap<>();
                int updatedProducts = 0;
                for (Product p : allProducts) {
                    productMap.put(p.getProductID(), p);
                    String next = p.getImageURL() != null ? svgToPhoto.get(p.getImageURL().trim()) : null;
                    if (next != null) {
                        p.setImageURL(next);
                        productRepository.save(p);
                        updatedProducts++;
                    }
                }
                for (ProductImage pi : productImageRepository.findAll()) {
                    String next = pi.getImageURL() != null ? svgToPhoto.get(pi.getImageURL().trim()) : null;
                    if (next != null) {
                        pi.setImageURL(next);
                        productImageRepository.save(pi);
                    }
                }

                // 2. Danh sách đầy đủ 68 biến thể phong phú chuẩn Shopee cho tất cả 15 sản phẩm (4-6 biến thể/SP)
                List<VariantSeed> seeds = List.of(
                        // SP 1: Smart Tivi Samsung Crystal UHD 4K (6 biến thể)
                        new VariantSeed(1, "SAM-TV-43", "43 inch - Đen Titan", "43 inch", "Đen Titan", "#1e293b", 8490000L, 20, "/uploads/products/tv-samsung-crystal-43.jpg", false),
                        new VariantSeed(1, "SAM-TV-43-SLV", "43 inch - Bạc Titan", "43 inch", "Bạc Titan", "#94a3b8", 8790000L, 14, "/uploads/products/tv-samsung-crystal-43.jpg", false),
                        new VariantSeed(1, "SAM-TV-55", "55 inch - Đen Titan", "55 inch", "Đen Titan", "#1e293b", 11990000L, 15, "/uploads/products/tv-samsung-crystal-55.jpg", true),
                        new VariantSeed(1, "SAM-TV-55-SLV", "55 inch - Bạc Titan", "55 inch", "Bạc Titan", "#94a3b8", 12390000L, 12, "/uploads/products/tv-samsung-crystal-55.jpg", false),
                        new VariantSeed(1, "SAM-TV-65", "65 inch - Đen Titan", "65 inch", "Đen Titan", "#1e293b", 15490000L, 10, "/uploads/products/tv-samsung-crystal-65.jpg", false),
                        new VariantSeed(1, "SAM-TV-65-SLV", "65 inch - Bạc Titan", "65 inch", "Bạc Titan", "#94a3b8", 15990000L, 8, "/uploads/products/tv-samsung-crystal-65.jpg", false),

                        // SP 2: Google Tivi Sony 4K Bravia X75K (6 biến thể)
                        new VariantSeed(2, "SNY-TV-50", "50 inch - Đen Carbon", "50 inch", "Đen Carbon", "#111827", 10990000L, 15, "/uploads/products/tv-sony-bravia-50.jpg", false),
                        new VariantSeed(2, "SNY-TV-50-SLV", "50 inch - Xám Bạc", "50 inch", "Xám Bạc", "#94a3b8", 11390000L, 10, "/uploads/products/tv-sony-bravia-50.jpg", false),
                        new VariantSeed(2, "SNY-TV-65", "65 inch - Đen Carbon", "65 inch", "Đen Carbon", "#111827", 16890000L, 12, "/uploads/products/tv-sony-bravia-65.jpg", true),
                        new VariantSeed(2, "SNY-TV-65-SLV", "65 inch - Xám Bạc", "65 inch", "Xám Bạc", "#94a3b8", 17290000L, 9, "/uploads/products/tv-sony-bravia-65.jpg", false),
                        new VariantSeed(2, "SNY-TV-75", "75 inch - Đen Carbon", "75 inch", "Đen Carbon", "#111827", 24990000L, 8, "/uploads/products/tv-sony-bravia-75.jpg", false),
                        new VariantSeed(2, "SNY-TV-75-SLV", "75 inch - Xám Bạc", "75 inch", "Xám Bạc", "#94a3b8", 25490000L, 6, "/uploads/products/tv-sony-bravia-75.jpg", false),

                        // SP 3: Loa Thanh Soundbar Samsung 3.1.2 (4 biến thể)
                        new VariantSeed(3, "SND-SAM-BLK", "Tiêu chuẩn 360W - Đen Huyền Bí", "Tiêu chuẩn 360W", "Đen Huyền Bí", "#0f172a", 4890000L, 20, "/uploads/products/soundbar-samsung.jpg", true),
                        new VariantSeed(3, "SND-SAM-SLV", "Tiêu chuẩn 360W - Bạc Titan", "Tiêu chuẩn 360W", "Bạc Titan", "#94a3b8", 5190000L, 10, "/uploads/products/soundbar-samsung-silver.jpg", false),
                        new VariantSeed(3, "SND-SAM-PRO-BLK", "Kèm Loa Vệ Tinh - Đen Huyền Bí", "Kèm Loa Vệ Tinh", "Đen Huyền Bí", "#0f172a", 6990000L, 12, "/uploads/products/soundbar-samsung.jpg", false),
                        new VariantSeed(3, "SND-SAM-PRO-SLV", "Kèm Loa Vệ Tinh - Bạc Titan", "Kèm Loa Vệ Tinh", "Bạc Titan", "#94a3b8", 7290000L, 8, "/uploads/products/soundbar-samsung-silver.jpg", false),

                        // SP 4: Tủ Lạnh LG Side By Side (4 biến thể)
                        new VariantSeed(4, "FR-LG-SLV", "519 Lít - Bạc Thép", "519 Lít", "Bạc Thép", "#94a3b8", 13990000L, 15, "/uploads/products/fridge-lg-sidebyside.jpg", true),
                        new VariantSeed(4, "FR-LG-BLK", "519 Lít - Đen Gương", "519 Lít", "Đen Gương", "#1e293b", 14990000L, 10, "/uploads/products/fridge-lg-sidebyside-black.jpg", false),
                        new VariantSeed(4, "FR-LG-635-SLV", "635 Lít - Bạc Thép", "635 Lít", "Bạc Thép", "#94a3b8", 17990000L, 9, "/uploads/products/fridge-lg-sidebyside.jpg", false),
                        new VariantSeed(4, "FR-LG-635-BLK", "635 Lít - Đen Gương", "635 Lít", "Đen Gương", "#1e293b", 18990000L, 7, "/uploads/products/fridge-lg-sidebyside-black.jpg", false),

                        // SP 5: Tủ Lạnh Panasonic Inverter (4 biến thể)
                        new VariantSeed(5, "FR-PAN-SLV", "322 Lít - Ánh Kim Bạc", "322 Lít", "Ánh Kim Bạc", "#cbd5e1", 9790000L, 12, "/uploads/products/fridge-panasonic.jpg", true),
                        new VariantSeed(5, "FR-PAN-BLK", "322 Lít - Đen Ánh Kim", "322 Lít", "Đen Ánh Kim", "#0f172a", 10290000L, 8, "/uploads/products/fridge-panasonic-black.jpg", false),
                        new VariantSeed(5, "FR-PAN-410-SLV", "410 Lít - Ánh Kim Bạc", "410 Lít", "Ánh Kim Bạc", "#cbd5e1", 12490000L, 10, "/uploads/products/fridge-panasonic.jpg", false),
                        new VariantSeed(5, "FR-PAN-410-BLK", "410 Lít - Đen Ánh Kim", "410 Lít", "Đen Ánh Kim", "#0f172a", 12990000L, 7, "/uploads/products/fridge-panasonic-black.jpg", false),

                        // SP 6: Máy Giặt Cửa Ngang LG AI DD (6 biến thể)
                        new VariantSeed(6, "WM-LG-9W", "9.0 Kg - Trắng Sứ", "9.0 Kg", "Trắng Sứ", "#ffffff", 8690000L, 12, "/uploads/products/washing-machine-lg.jpg", true),
                        new VariantSeed(6, "WM-LG-9G", "9.0 Kg - Xám Khói", "9.0 Kg", "Xám Khói", "#475569", 8990000L, 10, "/uploads/products/washing-machine-lg-grey.jpg", false),
                        new VariantSeed(6, "WM-LG-10W", "10.5 Kg - Trắng Sứ", "10.5 Kg", "Trắng Sứ", "#ffffff", 10490000L, 11, "/uploads/products/washing-machine-lg.jpg", false),
                        new VariantSeed(6, "WM-LG-10G", "10.5 Kg - Xám Khói", "10.5 Kg", "Xám Khói", "#475569", 10990000L, 8, "/uploads/products/washing-machine-lg-10kg-grey.jpg", false),
                        new VariantSeed(6, "WM-LG-12W", "12.0 Kg - Trắng Sứ", "12.0 Kg", "Trắng Sứ", "#ffffff", 12990000L, 9, "/uploads/products/washing-machine-lg.jpg", false),
                        new VariantSeed(6, "WM-LG-12G", "12.0 Kg - Xám Khói", "12.0 Kg", "Xám Khói", "#475569", 13490000L, 6, "/uploads/products/washing-machine-lg-10kg-grey.jpg", false),

                        // SP 7: Máy Giặt Sấy Electrolux UltimateCare (4 biến thể)
                        new VariantSeed(7, "WM-ELX-W", "Giặt 10kg/Sấy 7kg - Trắng", "Giặt 10kg/Sấy 7kg", "Trắng Tinh Khôi", "#ffffff", 14290000L, 10, "/uploads/products/washing-machine-electrolux-white.jpg", true),
                        new VariantSeed(7, "WM-ELX-G", "Giặt 10kg/Sấy 7kg - Xám", "Giặt 10kg/Sấy 7kg", "Xám Titan", "#334155", 15190000L, 8, "/uploads/products/washing-machine-electrolux.jpg", false),
                        new VariantSeed(7, "WM-ELX-11W", "Giặt 11kg/Sấy 7kg - Trắng", "Giặt 11kg/Sấy 7kg", "Trắng Tinh Khôi", "#ffffff", 16490000L, 8, "/uploads/products/washing-machine-electrolux-white.jpg", false),
                        new VariantSeed(7, "WM-ELX-11G", "Giặt 11kg/Sấy 7kg - Xám", "Giặt 11kg/Sấy 7kg", "Xám Titan", "#334155", 17290000L, 6, "/uploads/products/washing-machine-electrolux.jpg", false),

                        // SP 8: Điều Hòa Daikin Inverter (6 biến thể)
                        new VariantSeed(8, "AC-DKN-10", "1.0 HP (9000 BTU) - Tiêu Chuẩn", "1.0 HP (9000 BTU)", "Trắng Ngọc", "#f8fafc", 9290000L, 18, "/uploads/products/ac-daikin-inverter.svg", true),
                        new VariantSeed(8, "AC-DKN-10-PRO", "1.0 HP - Kèm Lắp Đặt + Ống Đồng", "1.0 HP (9000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e0f2fe", 10190000L, 15, "/uploads/products/ac-daikin-inverter.svg", false),
                        new VariantSeed(8, "AC-DKN-15", "1.5 HP (12000 BTU) - Tiêu Chuẩn", "1.5 HP (12000 BTU)", "Trắng Ngọc", "#f8fafc", 11490000L, 14, "/uploads/products/ac-daikin-inverter-15.svg", false),
                        new VariantSeed(8, "AC-DKN-15-PRO", "1.5 HP - Kèm Lắp Đặt + Ống Đồng", "1.5 HP (12000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e0f2fe", 12390000L, 12, "/uploads/products/ac-daikin-inverter-15.svg", false),
                        new VariantSeed(8, "AC-DKN-20", "2.0 HP (18000 BTU) - Tiêu Chuẩn", "2.0 HP (18000 BTU)", "Trắng Ngọc", "#f8fafc", 17990000L, 8, "/uploads/products/ac-daikin-inverter-20.svg", false),
                        new VariantSeed(8, "AC-DKN-20-PRO", "2.0 HP - Kèm Lắp Đặt + Ống Đồng", "2.0 HP (18000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e0f2fe", 18990000L, 7, "/uploads/products/ac-daikin-inverter-20.svg", false),

                        // SP 9: Điều Hòa Panasonic Nanoe-X (4 biến thể)
                        new VariantSeed(9, "AC-PAN-10", "1.0 HP (9000 BTU) - Trắng Sứ", "1.0 HP (9000 BTU)", "Trắng Sứ", "#ffffff", 10490000L, 18, "/uploads/products/ac-panasonic-nanoe.svg", true),
                        new VariantSeed(9, "AC-PAN-10-PRO", "1.0 HP - Kèm Gói Vật Tư Lắp Đặt", "1.0 HP (9000 BTU)", "Trắng Sứ (Gói Lắp Đặt)", "#e0f2fe", 11390000L, 14, "/uploads/products/ac-panasonic-nanoe.svg", false),
                        new VariantSeed(9, "AC-PAN-15", "1.5 HP (12000 BTU) - Trắng Sứ", "1.5 HP (12000 BTU)", "Trắng Sứ", "#ffffff", 12890000L, 12, "/uploads/products/ac-panasonic-nanoe-15.svg", false),
                        new VariantSeed(9, "AC-PAN-15-PRO", "1.5 HP - Kèm Gói Vật Tư Lắp Đặt", "1.5 HP (12000 BTU)", "Trắng Sứ (Gói Lắp Đặt)", "#e0f2fe", 13790000L, 10, "/uploads/products/ac-panasonic-nanoe-15.svg", false),

                        // SP 10: Robot Dreame L10s Ultra (4 biến thể)
                        new VariantSeed(10, "RB-DRM-WHT", "Tiêu Chuẩn - Trắng Ceramic", "Tiêu Chuẩn", "Trắng Ceramic", "#ffffff", 12990000L, 14, "/uploads/products/robot-dreame-l10s.jpg", true),
                        new VariantSeed(10, "RB-DRM-BLK", "Tiêu Chuẩn - Đen Mờ", "Tiêu Chuẩn", "Đen Mờ", "#1e293b", 13490000L, 8, "/uploads/products/robot-dreame-l10s-black.jpg", false),
                        new VariantSeed(10, "RB-DRM-PRO-WHT", "Full Phụ Kiện 1 Năm - Trắng Ceramic", "Full Phụ Kiện 1 Năm", "Trắng Ceramic", "#ffffff", 13990000L, 10, "/uploads/products/robot-dreame-l10s.jpg", false),
                        new VariantSeed(10, "RB-DRM-PRO-BLK", "Full Phụ Kiện 1 Năm - Đen Mờ", "Full Phụ Kiện 1 Năm", "Đen Mờ", "#1e293b", 14490000L, 9, "/uploads/products/robot-dreame-l10s-black.jpg", false),

                        // SP 11: Robot Roborock Q Revo (4 biến thể)
                        new VariantSeed(11, "RB-ROB-WHT", "Trạm Đa Năng - Trắng Tinh Khôi", "Trạm Đa Năng", "Trắng Tinh Khôi", "#ffffff", 13590000L, 12, "/uploads/products/robot-roborock-qrevo.jpg", true),
                        new VariantSeed(11, "RB-ROB-BLK", "Trạm Đa Năng - Đen Carbon", "Trạm Đa Năng", "Đen Carbon", "#111827", 13990000L, 8, "/uploads/products/robot-roborock-qrevo-black.jpg", false),
                        new VariantSeed(11, "RB-ROB-PRO-WHT", "Kèm Combo Khăn + Nước Lau - Trắng", "Kèm Combo Phụ Kiện", "Trắng Tinh Khôi", "#ffffff", 14490000L, 10, "/uploads/products/robot-roborock-qrevo.jpg", false),
                        new VariantSeed(11, "RB-ROB-PRO-BLK", "Kèm Combo Khăn + Nước Lau - Đen", "Kèm Combo Phụ Kiện", "Đen Carbon", "#111827", 14890000L, 7, "/uploads/products/robot-roborock-qrevo-black.jpg", false),

                        // SP 12: Máy Lọc Không Khí Xiaomi 4 (4 biến thể)
                        new VariantSeed(12, "AP-MI-CMP", "Bản Compact (16-27m²) - Trắng", "Compact (16-27m²)", "Trắng Tinh Khôi", "#ffffff", 1890000L, 15, "/uploads/products/airpurifier-xiaomi-compact.svg", false),
                        new VariantSeed(12, "AP-MI-CMP-SET", "Compact + 1 Lõi Lọc HEPA - Trắng", "Compact + Lõi HEPA", "Trắng Tinh Khôi", "#f1f5f9", 2390000L, 12, "/uploads/products/airpurifier-xiaomi-compact.svg", false),
                        new VariantSeed(12, "AP-MI-PRO", "Bản Pro (35-60m²) - Trắng", "Pro (35-60m²)", "Trắng Tinh Khôi", "#ffffff", 3990000L, 20, "/uploads/products/airpurifier-xiaomi-pro4.svg", true),
                        new VariantSeed(12, "AP-MI-PRO-SET", "Bản Pro + 1 Lõi Lọc HEPA - Trắng", "Pro + Lõi HEPA", "Trắng Tinh Khôi", "#f1f5f9", 4690000L, 14, "/uploads/products/airpurifier-xiaomi-pro4.svg", false),

                        // SP 13: Nồi Chiên Không Dầu Philips (4 biến thể)
                        new VariantSeed(13, "AF-PHI-62", "6.2 Lít - Đen Viền Bạc", "6.2 Lít", "Đen Viền Bạc", "#94a3b8", 2790000L, 10, "/uploads/products/airfryer-philips-silver.svg", false),
                        new VariantSeed(13, "AF-PHI-62-COP", "6.2 Lít - Đen Viền Đồng", "6.2 Lít", "Đen Viền Đồng", "#b45309", 2990000L, 12, "/uploads/products/airfryer-philips.svg", false),
                        new VariantSeed(13, "AF-PHI-72", "7.2 Lít - Đen Viền Đồng", "7.2 Lít", "Đen Viền Đồng", "#b45309", 3490000L, 15, "/uploads/products/airfryer-philips.svg", true),
                        new VariantSeed(13, "AF-PHI-72-SLV", "7.2 Lít - Đen Viền Bạc", "7.2 Lít", "Đen Viền Bạc", "#94a3b8", 3390000L, 11, "/uploads/products/airfryer-philips-silver.svg", false),

                        // SP 14: Khóa Cửa Thông Minh Kaadas K20-F (4 biến thể)
                        new VariantSeed(14, "LK-KAA-BLK", "3D Face ID - Đen Nhám Titan", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Đen Nhám Titan", "#1e1e1e", 7890000L, 10, "/uploads/products/smartlock-kaadas.jpg", true),
                        new VariantSeed(14, "LK-KAA-COP", "3D Face ID - Đồng Đỏ Cổ Điển", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Đồng Đỏ Cổ Điển", "#9a3412", 8290000L, 8, "/uploads/products/smartlock-kaadas-copper.jpg", false),
                        new VariantSeed(14, "LK-KAA-WIFI-BLK", "Bản Wi-Fi App - Đen Nhám Titan", "Kèm Wi-Fi + Lắp Đặt", "Đen Nhám Titan", "#1e1e1e", 8690000L, 9, "/uploads/products/smartlock-kaadas.jpg", false),
                        new VariantSeed(14, "LK-KAA-WIFI-COP", "Bản Wi-Fi App - Đồng Đỏ Cổ Điển", "Kèm Wi-Fi + Lắp Đặt", "Đồng Đỏ Cổ Điển", "#9a3412", 9090000L, 7, "/uploads/products/smartlock-kaadas-copper.jpg", false),

                        // SP 15: Camera Ezviz C8W 4MP 2K+ (4 biến thể)
                        new VariantSeed(15, "CAM-EZV-0", "Chỉ Camera (Không Thẻ) - Trắng Sứ", "Chỉ Camera", "Trắng Sứ", "#ffffff", 1190000L, 18, "/uploads/products/camera-ezviz-c8w.svg", false),
                        new VariantSeed(15, "CAM-EZV-32", "Kèm Thẻ 32GB - Trắng Sứ", "Kèm Thẻ 32GB", "Trắng Sứ", "#ffffff", 1390000L, 15, "/uploads/products/camera-ezviz-c8w.svg", true),
                        new VariantSeed(15, "CAM-EZV-64", "Kèm Thẻ 64GB - Trắng Sứ", "Kèm Thẻ 64GB", "Trắng Sứ", "#ffffff", 1590000L, 15, "/uploads/products/camera-ezviz-c8w-64gb.svg", false),
                        new VariantSeed(15, "CAM-EZV-128", "Kèm Thẻ 128GB - Trắng Sứ", "Kèm Thẻ 128GB", "Trắng Sứ", "#ffffff", 1850000L, 10, "/uploads/products/camera-ezviz-c8w-128gb.svg", false)
                );

                Map<String, VariantSeed> seedBySku = new HashMap<>();
                for (VariantSeed s : seeds) {
                    seedBySku.put(s.sku().toUpperCase(Locale.ROOT), s);
                }

                // 2a. Đồng bộ ảnh mới cho các biến thể đã tồn tại (không ghi đè ảnh Admin tự upload)
                List<ProductVariant> existingVariants = variantRepository.findAll();
                Set<String> existingSkus = new HashSet<>();
                int updatedVariants = 0;
                for (ProductVariant v : existingVariants) {
                    if (v.getSku() == null) continue;
                    String key = v.getSku().trim().toUpperCase(Locale.ROOT);
                    existingSkus.add(key);
                    VariantSeed seed = seedBySku.get(key);
                    if (seed == null) continue;
                    String current = v.getImageURL();
                    boolean isSeedManaged = (current == null || current.isBlank()
                            || (current.startsWith("/uploads/products/") && current.endsWith(".svg")));
                    if (isSeedManaged && !seed.imageUrl().equals(current)) {
                        v.setImageURL(seed.imageUrl());
                        variantRepository.save(v);
                        updatedVariants++;
                    }
                }

                // 2b. Tự động bổ sung các biến thể mới (nếu DB cũ mới chỉ có 2-3 biến thể/SP)
                int addedVariants = 0;
                for (VariantSeed seed : seeds) {
                    if (existingSkus.contains(seed.sku().toUpperCase(Locale.ROOT))) {
                        continue;
                    }
                    Product parent = productMap.get(seed.productId());
                    if (parent == null) continue;
                    ProductVariant nv = new ProductVariant();
                    nv.setProduct(parent);
                    nv.setSku(seed.sku());
                    nv.setVariantName(seed.variantName());
                    nv.setAttributeSize(seed.size());
                    nv.setAttributeColor(seed.color());
                    nv.setColorHex(seed.colorHex());
                    nv.setPrice(BigDecimal.valueOf(seed.price()));
                    nv.setStock(seed.stock());
                    nv.setImageURL(seed.imageUrl());
                    nv.setIsDefault(seed.isDefault());
                    variantRepository.save(nv);
                    addedVariants++;
                }

                if (updatedProducts > 0 || updatedVariants > 0 || addedVariants > 0) {
                    System.out.println(">>> Da dong bo " + updatedProducts + " san pham, cap nhat " + updatedVariants
                            + " anh bien the & bo sung " + addedVariants + " bien the moi");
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
