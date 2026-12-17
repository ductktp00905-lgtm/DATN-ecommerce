package com.example.DATN.config;

import com.example.DATN.entity.Category;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductImage;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.CategoryRepository;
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

    private record ProductSeed(
            String categoryName,
            String name,
            String description,
            long price,
            int stock,
            String imageUrl
    ) {}

    private record VariantSeed(
            Integer legacyProductId,
            String productName,
            String sku,
            String variantName,
            String size,
            String color,
            String colorHex,
            long price,
            int stock,
            String imageUrl,
            boolean isDefault
    ) {
        static VariantSeed ofId(int productId, String sku, String variantName, String size, String color,
                                String colorHex, long price, int stock, String imageUrl, boolean isDefault) {
            return new VariantSeed(productId, null, sku, variantName, size, color, colorHex, price, stock, imageUrl, isDefault);
        }

        static VariantSeed ofName(String productName, String sku, String variantName, String size, String color,
                                  String colorHex, long price, int stock, String imageUrl, boolean isDefault) {
            return new VariantSeed(null, productName, sku, variantName, size, color, colorHex, price, stock, imageUrl, isDefault);
        }
    }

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
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            ProductImageRepository productImageRepository,
            ProductVariantRepository variantRepository) {
        return args -> {
            try {
                // 0. Đảm bảo đầy đủ 8 danh mục điện máy & gia dụng thông minh
                List<String> targetCategories = List.of(
                        "Tivi & Thiết bị nghe nhìn",
                        "Tủ lạnh & Tủ đông",
                        "Máy giặt & Máy sấy",
                        "Điều hòa & Làm mát",
                        "Robot & Thiết bị thông minh",
                        "Gia dụng nhà bếp",
                        "Lọc khí & Chăm sóc sức khỏe",
                        "An ninh & Nhà thông minh"
                );
                Map<String, Category> categoryByName = new HashMap<>();
                for (Category c : categoryRepository.findAll()) {
                    if (c.getCategoryName() != null) {
                        categoryByName.put(c.getCategoryName().trim().toLowerCase(Locale.ROOT), c);
                    }
                }
                int addedCategories = 0;
                for (String catName : targetCategories) {
                    String key = catName.toLowerCase(Locale.ROOT);
                    if (!categoryByName.containsKey(key)) {
                        Category nc = new Category();
                        nc.setCategoryName(catName);
                        Category savedCat = categoryRepository.save(nc);
                        categoryByName.put(key, savedCat != null ? savedCat : nc);
                        addedCategories++;
                    }
                }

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
                Map<Integer, Product> productById = new HashMap<>();
                Map<String, Product> productByName = new HashMap<>();
                int updatedProducts = 0;
                for (Product p : allProducts) {
                    if (p.getProductID() != null) {
                        productById.put(p.getProductID(), p);
                    }
                    if (p.getName() != null) {
                        productByName.put(p.getName().trim().toLowerCase(Locale.ROOT), p);
                    }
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

                // 1b. Tự động bổ sung 9 sản phẩm mới (nâng tổng danh mục từ 15 lên 24 sản phẩm đa ngành hàng)
                List<ProductSeed> newProductSeeds = List.of(
                        new ProductSeed(
                                "Gia dụng nhà bếp",
                                "Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS",
                                "Mặt kính Schott Ceran cao cấp nhập khẩu Đức chịu lực chịu nhiệt 1000°C, 2 vùng nấu cảm ứng từ PowerBoost gia nhiệt siêu tốc, 9 mức công suất trượt DirectSelect cùng khóa trẻ em và cảnh báo nhiệt dư an toàn tuyệt đối.",
                                12490000L, 48, "/uploads/products/cooktop-bosch-black.svg"
                        ),
                        new ProductSeed(
                                "Gia dụng nhà bếp",
                                "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F",
                                "Công nghệ áp suất kép Twin Pressure độc quyền Hàn Quốc tùy chọn nấu áp suất cực cao cho gạo dẻo hoặc không áp suất cho cơm tơi, lòng nồi phủ men X-Wall Black Shine siêu bền cùng 16 chế độ nấu thông minh.",
                                7890000L, 55, "/uploads/products/ricecooker-cuckoo-black.svg"
                        ),
                        new ProductSeed(
                                "Gia dụng nhà bếp",
                                "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo",
                                "Tích hợp cối xay hạt thép không gỉ 13 cấp độ mịn, áp suất bơm chuẩn Ý 15 Bar chiết xuất lớp crema hoàn hảo, hệ thống đánh bọt sữa LatteCrema tự động pha Espresso, Cappuccino, Latte chỉ với một chạm.",
                                15990000L, 38, "/uploads/products/coffee-delonghi-black.svg"
                        ),
                        new ProductSeed(
                                "Lọc khí & Chăm sóc sức khỏe",
                                "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09",
                                "Công nghệ Air Multiplier tạo luồng gió mát êm ái không cánh an toàn cho trẻ nhỏ, màng lọc HEPA H13 kết hợp cảm biến xúc tác khử Formaldehyde liên tục, lọc sạch 99.95% bụi siêu mịn 0.1 micron và điều khiển qua app MyDyson.",
                                16490000L, 42, "/uploads/products/fan-dyson-white.svg"
                        ),
                        new ProductSeed(
                                "Lọc khí & Chăm sóc sức khỏe",
                                "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi",
                                "Hệ thống 10 lõi lọc Smax công suất mạnh mẽ tích hợp màng RO Purifim Mỹ loại bỏ 99.99% vi khuẩn & kim loại nặng, 2 vòi 3 chế độ Nóng - Lạnh - Tinh khiết cùng công nghệ AioTec giám sát chất lượng nước qua điện thoại.",
                                8290000L, 52, "/uploads/products/water-karofi-black.svg"
                        ),
                        new ProductSeed(
                                "Lọc khí & Chăm sóc sức khỏe",
                                "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter",
                                "Giải pháp 2 trong 1 cho mùa nồm ẩm: Công suất hút ẩm mạnh mẽ 16–20 lít/ngày kết hợp công nghệ Plasmacluster Ion mật độ cao diệt nấm mốc, vi khuẩn và chế độ sấy quần áo nhanh không ám mùi.",
                                6990000L, 46, "/uploads/products/dehumidifier-sharp-white.svg"
                        ),
                        new ProductSeed(
                                "An ninh & Nhà thông minh",
                                "Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI",
                                "Camera góc siêu rộng 162° độ phân giải 2K sắc nét, nhận diện khuôn mặt AI cục bộ phân biệt người thân và khách lạ, hỗ trợ Apple HomeKit Secure Video, Google Home, đàm thoại 2 chiều và dùng pin hoặc nguồn trực tiếp linh hoạt.",
                                2890000L, 60, "/uploads/products/doorbell-aqara-grey.svg"
                        ),
                        new ProductSeed(
                                "An ninh & Nhà thông minh",
                                "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi",
                                "Thiết kế tay cầm Push-Pull hiện đại, tích hợp sẵn mô-đun Wi-Fi cấp mã PIN một lần từ xa, cảm biến vân tay bán dẫn FPC siêu nhạy 0.5 giây, tự động chốt khóa an toàn và cảnh báo cạy phá qua ứng dụng Philips EasyKey.",
                                6890000L, 44, "/uploads/products/smartlock-philips-black.svg"
                        ),
                        new ProductSeed(
                                "Tivi & Thiết bị nghe nhìn",
                                "Smart Tivi LG OLED evo C4 4K 144Hz Gaming",
                                "Tấm nền OLED evo tự phát sáng cho màu đen tuyệt đối và độ sáng tăng cường Brightness Booster, bộ xử lý AI α9 Gen7 4K, tần số quét 144Hz hỗ trợ G-Sync/FreeSync chuẩn Gaming cùng Dolby Vision & Dolby Atmos sống động.",
                                28990000L, 36, "/uploads/products/tv-lg-oled-black.svg"
                        )
                );

                int addedProducts = 0;
                for (ProductSeed ps : newProductSeeds) {
                    String key = ps.name().trim().toLowerCase(Locale.ROOT);
                    if (productByName.containsKey(key)) continue;
                    Category cat = categoryByName.get(ps.categoryName().toLowerCase(Locale.ROOT));
                    if (cat == null) continue;
                    Product np = new Product();
                    np.setCategory(cat);
                    np.setName(ps.name());
                    np.setDescription(ps.description());
                    np.setPrice(BigDecimal.valueOf(ps.price()));
                    np.setStock(ps.stock());
                    np.setImageURL(ps.imageUrl());
                    np.setIsActive(true);
                    np.setCreatedDate(LocalDateTime.now());
                    np.setUpdatedDate(LocalDateTime.now());
                    Product savedProd = productRepository.save(np);
                    Product actual = savedProd != null ? savedProd : np;
                    if (actual.getProductID() != null) {
                        productById.put(actual.getProductID(), actual);
                    }
                    productByName.put(key, actual);

                    ProductImage primaryImg = new ProductImage();
                    primaryImg.setProduct(actual);
                    primaryImg.setImageURL(ps.imageUrl());
                    primaryImg.setDisplayOrder(1);
                    primaryImg.setIsPrimary(true);
                    productImageRepository.save(primaryImg);
                    addedProducts++;
                }

                // 2. Danh sách đầy đủ 184 biến thể đa màu sắc cho tất cả 24 sản phẩm (6-9 biến thể/SP, 3-6 màu sắc/SP)
                List<VariantSeed> seeds = List.of(
                        // SP 1: Smart Tivi Samsung Crystal UHD 4K (9 biến thể — 3 kích thước × 3 màu viền)
                        VariantSeed.ofId(1, "SAM-TV-43", "43 inch - Đen Titan", "43 inch", "Đen Titan", "#1e293b", 8490000L, 20, "/uploads/products/tv-samsung-crystal-43.jpg", false),
                        VariantSeed.ofId(1, "SAM-TV-43-SLV", "43 inch - Bạc Titan", "43 inch", "Bạc Titan", "#94a3b8", 8790000L, 14, "/uploads/products/tv-samsung-crystal-43-silver.jpg", false),
                        VariantSeed.ofId(1, "SAM-TV-43-GLD", "43 inch - Vàng Champagne", "43 inch", "Vàng Champagne", "#ca8a04", 8990000L, 11, "/uploads/products/tv-samsung-crystal-43-gold.jpg", false),
                        VariantSeed.ofId(1, "SAM-TV-55", "55 inch - Đen Titan", "55 inch", "Đen Titan", "#1e293b", 11990000L, 15, "/uploads/products/tv-samsung-crystal-55.jpg", true),
                        VariantSeed.ofId(1, "SAM-TV-55-SLV", "55 inch - Bạc Titan", "55 inch", "Bạc Titan", "#94a3b8", 12390000L, 12, "/uploads/products/tv-samsung-crystal-55-silver.jpg", false),
                        VariantSeed.ofId(1, "SAM-TV-55-GLD", "55 inch - Vàng Champagne", "55 inch", "Vàng Champagne", "#ca8a04", 12690000L, 10, "/uploads/products/tv-samsung-crystal-55-gold.jpg", false),
                        VariantSeed.ofId(1, "SAM-TV-65", "65 inch - Đen Titan", "65 inch", "Đen Titan", "#1e293b", 15490000L, 10, "/uploads/products/tv-samsung-crystal-65.jpg", false),
                        VariantSeed.ofId(1, "SAM-TV-65-SLV", "65 inch - Bạc Titan", "65 inch", "Bạc Titan", "#94a3b8", 15990000L, 8, "/uploads/products/tv-samsung-crystal-65-silver.jpg", false),
                        VariantSeed.ofId(1, "SAM-TV-65-GLD", "65 inch - Vàng Champagne", "65 inch", "Vàng Champagne", "#ca8a04", 16290000L, 7, "/uploads/products/tv-samsung-crystal-65-gold.jpg", false),

                        // SP 2: Google Tivi Sony 4K Bravia X75K (9 biến thể — 3 kích thước × 3 màu viền)
                        VariantSeed.ofId(2, "SNY-TV-50", "50 inch - Đen Carbon", "50 inch", "Đen Carbon", "#111827", 10990000L, 15, "/uploads/products/tv-sony-bravia-50.jpg", false),
                        VariantSeed.ofId(2, "SNY-TV-50-SLV", "50 inch - Xám Bạc", "50 inch", "Xám Bạc", "#94a3b8", 11390000L, 10, "/uploads/products/tv-sony-bravia-50-silver.jpg", false),
                        VariantSeed.ofId(2, "SNY-TV-50-NVY", "50 inch - Xanh Navy", "50 inch", "Xanh Navy", "#1e3a8a", 11590000L, 9, "/uploads/products/tv-sony-bravia-50-navy.jpg", false),
                        VariantSeed.ofId(2, "SNY-TV-65", "65 inch - Đen Carbon", "65 inch", "Đen Carbon", "#111827", 16890000L, 12, "/uploads/products/tv-sony-bravia-65.jpg", true),
                        VariantSeed.ofId(2, "SNY-TV-65-SLV", "65 inch - Xám Bạc", "65 inch", "Xám Bạc", "#94a3b8", 17290000L, 9, "/uploads/products/tv-sony-bravia-65-silver.jpg", false),
                        VariantSeed.ofId(2, "SNY-TV-65-NVY", "65 inch - Xanh Navy", "65 inch", "Xanh Navy", "#1e3a8a", 17590000L, 8, "/uploads/products/tv-sony-bravia-65-navy.jpg", false),
                        VariantSeed.ofId(2, "SNY-TV-75", "75 inch - Đen Carbon", "75 inch", "Đen Carbon", "#111827", 24990000L, 8, "/uploads/products/tv-sony-bravia-75.jpg", false),
                        VariantSeed.ofId(2, "SNY-TV-75-SLV", "75 inch - Xám Bạc", "75 inch", "Xám Bạc", "#94a3b8", 25490000L, 6, "/uploads/products/tv-sony-bravia-75-silver.jpg", false),
                        VariantSeed.ofId(2, "SNY-TV-75-NVY", "75 inch - Xanh Navy", "75 inch", "Xanh Navy", "#1e3a8a", 25890000L, 5, "/uploads/products/tv-sony-bravia-75-navy.jpg", false),

                        // SP 3: Loa Thanh Soundbar Samsung 3.1.2 (8 biến thể — 5 màu sắc)
                        VariantSeed.ofId(3, "SND-SAM-BLK", "Tiêu chuẩn 360W - Đen Huyền Bí", "Tiêu chuẩn 360W", "Đen Huyền Bí", "#0f172a", 4890000L, 20, "/uploads/products/soundbar-samsung.jpg", true),
                        VariantSeed.ofId(3, "SND-SAM-SLV", "Tiêu chuẩn 360W - Bạc Titan", "Tiêu chuẩn 360W", "Bạc Titan", "#94a3b8", 5190000L, 10, "/uploads/products/soundbar-samsung-silver.jpg", false),
                        VariantSeed.ofId(3, "SND-SAM-GLD", "Tiêu chuẩn 360W - Vàng Đồng Gold", "Tiêu chuẩn 360W", "Vàng Đồng Gold", "#ca8a04", 5390000L, 9, "/uploads/products/soundbar-samsung-gold.jpg", false),
                        VariantSeed.ofId(3, "SND-SAM-NVY", "Tiêu chuẩn 360W - Xanh Navy", "Tiêu chuẩn 360W", "Xanh Navy", "#1e3a8a", 5290000L, 11, "/uploads/products/soundbar-samsung-navy.jpg", false),
                        VariantSeed.ofId(3, "SND-SAM-WHT", "Tiêu chuẩn 360W - Trắng Sứ", "Tiêu chuẩn 360W", "Trắng Sứ", "#f8fafc", 5190000L, 12, "/uploads/products/soundbar-samsung-white.jpg", false),
                        VariantSeed.ofId(3, "SND-SAM-PRO-BLK", "Kèm Loa Vệ Tinh - Đen Huyền Bí", "Kèm Loa Vệ Tinh", "Đen Huyền Bí", "#0f172a", 6990000L, 12, "/uploads/products/soundbar-samsung.jpg", false),
                        VariantSeed.ofId(3, "SND-SAM-PRO-SLV", "Kèm Loa Vệ Tinh - Bạc Titan", "Kèm Loa Vệ Tinh", "Bạc Titan", "#94a3b8", 7290000L, 8, "/uploads/products/soundbar-samsung-silver.jpg", false),
                        VariantSeed.ofId(3, "SND-SAM-PRO-GLD", "Kèm Loa Vệ Tinh - Vàng Đồng Gold", "Kèm Loa Vệ Tinh", "Vàng Đồng Gold", "#ca8a04", 7490000L, 7, "/uploads/products/soundbar-samsung-gold.jpg", false),

                        // SP 4: Tủ Lạnh LG Side By Side (8 biến thể — 5 màu sắc)
                        VariantSeed.ofId(4, "FR-LG-SLV", "519 Lít - Bạc Thép", "519 Lít", "Bạc Thép", "#94a3b8", 13990000L, 15, "/uploads/products/fridge-lg-sidebyside.jpg", true),
                        VariantSeed.ofId(4, "FR-LG-BLK", "519 Lít - Đen Gương", "519 Lít", "Đen Gương", "#1e293b", 14990000L, 10, "/uploads/products/fridge-lg-sidebyside-black.jpg", false),
                        VariantSeed.ofId(4, "FR-LG-NVY", "519 Lít - Xanh Navy Bespoke", "519 Lít", "Xanh Navy Bespoke", "#1e3a8a", 15490000L, 9, "/uploads/products/fridge-lg-sidebyside-navy.jpg", false),
                        VariantSeed.ofId(4, "FR-LG-BEI", "519 Lít - Kem Beige", "519 Lít", "Kem Beige", "#d6c2a5", 15290000L, 10, "/uploads/products/fridge-lg-sidebyside-beige.jpg", false),
                        VariantSeed.ofId(4, "FR-LG-GLD", "519 Lít - Vàng Champagne", "519 Lít", "Vàng Champagne", "#ca8a04", 15790000L, 8, "/uploads/products/fridge-lg-sidebyside-gold.jpg", false),
                        VariantSeed.ofId(4, "FR-LG-635-SLV", "635 Lít - Bạc Thép", "635 Lít", "Bạc Thép", "#94a3b8", 17990000L, 9, "/uploads/products/fridge-lg-sidebyside.jpg", false),
                        VariantSeed.ofId(4, "FR-LG-635-BLK", "635 Lít - Đen Gương", "635 Lít", "Đen Gương", "#1e293b", 18990000L, 7, "/uploads/products/fridge-lg-sidebyside-black.jpg", false),
                        VariantSeed.ofId(4, "FR-LG-635-NVY", "635 Lít - Xanh Navy Bespoke", "635 Lít", "Xanh Navy Bespoke", "#1e3a8a", 19490000L, 6, "/uploads/products/fridge-lg-sidebyside-navy.jpg", false),

                        // SP 5: Tủ Lạnh Panasonic Inverter (8 biến thể — 5 màu sắc)
                        VariantSeed.ofId(5, "FR-PAN-SLV", "322 Lít - Ánh Kim Bạc", "322 Lít", "Ánh Kim Bạc", "#cbd5e1", 9790000L, 12, "/uploads/products/fridge-panasonic.jpg", true),
                        VariantSeed.ofId(5, "FR-PAN-BLK", "322 Lít - Đen Ánh Kim", "322 Lít", "Đen Ánh Kim", "#0f172a", 10290000L, 8, "/uploads/products/fridge-panasonic-black.jpg", false),
                        VariantSeed.ofId(5, "FR-PAN-EMR", "322 Lít - Xanh Ngọc Bích", "322 Lít", "Xanh Ngọc Bích", "#0f766e", 10590000L, 9, "/uploads/products/fridge-panasonic-emerald.jpg", false),
                        VariantSeed.ofId(5, "FR-PAN-GLD", "322 Lít - Vàng Champagne", "322 Lít", "Vàng Champagne", "#ca8a04", 10690000L, 8, "/uploads/products/fridge-panasonic-gold.jpg", false),
                        VariantSeed.ofId(5, "FR-PAN-BEI", "322 Lít - Kem Sữa Pastel", "322 Lít", "Kem Sữa Pastel", "#e5d5bc", 10490000L, 10, "/uploads/products/fridge-panasonic-beige.jpg", false),
                        VariantSeed.ofId(5, "FR-PAN-410-SLV", "410 Lít - Ánh Kim Bạc", "410 Lít", "Ánh Kim Bạc", "#cbd5e1", 12490000L, 10, "/uploads/products/fridge-panasonic.jpg", false),
                        VariantSeed.ofId(5, "FR-PAN-410-BLK", "410 Lít - Đen Ánh Kim", "410 Lít", "Đen Ánh Kim", "#0f172a", 12990000L, 7, "/uploads/products/fridge-panasonic-black.jpg", false),
                        VariantSeed.ofId(5, "FR-PAN-410-EMR", "410 Lít - Xanh Ngọc Bích", "410 Lít", "Xanh Ngọc Bích", "#0f766e", 13290000L, 6, "/uploads/products/fridge-panasonic-emerald.jpg", false),

                        // SP 6: Máy Giặt Cửa Ngang LG AI DD (9 biến thể — 5 màu sắc)
                        VariantSeed.ofId(6, "WM-LG-9W", "9.0 Kg - Trắng Sứ", "9.0 Kg", "Trắng Sứ", "#ffffff", 8690000L, 12, "/uploads/products/washing-machine-lg.jpg", true),
                        VariantSeed.ofId(6, "WM-LG-9G", "9.0 Kg - Xám Khói", "9.0 Kg", "Xám Khói", "#475569", 8990000L, 10, "/uploads/products/washing-machine-lg-grey.jpg", false),
                        VariantSeed.ofId(6, "WM-LG-9NVY", "9.0 Kg - Xanh Navy", "9.0 Kg", "Xanh Navy", "#1e3a8a", 9290000L, 9, "/uploads/products/washing-machine-lg-navy.jpg", false),
                        VariantSeed.ofId(6, "WM-LG-9BEI", "9.0 Kg - Kem Beige", "9.0 Kg", "Kem Beige", "#d6c2a5", 9190000L, 8, "/uploads/products/washing-machine-lg-beige.jpg", false),
                        VariantSeed.ofId(6, "WM-LG-9SLV", "9.0 Kg - Bạc Titan", "9.0 Kg", "Bạc Titan", "#94a3b8", 9090000L, 11, "/uploads/products/washing-machine-lg-silver.jpg", false),
                        VariantSeed.ofId(6, "WM-LG-10W", "10.5 Kg - Trắng Sứ", "10.5 Kg", "Trắng Sứ", "#ffffff", 10490000L, 11, "/uploads/products/washing-machine-lg.jpg", false),
                        VariantSeed.ofId(6, "WM-LG-10G", "10.5 Kg - Xám Khói", "10.5 Kg", "Xám Khói", "#475569", 10990000L, 8, "/uploads/products/washing-machine-lg-10kg-grey.jpg", false),
                        VariantSeed.ofId(6, "WM-LG-12W", "12.0 Kg - Trắng Sứ", "12.0 Kg", "Trắng Sứ", "#ffffff", 12990000L, 9, "/uploads/products/washing-machine-lg.jpg", false),
                        VariantSeed.ofId(6, "WM-LG-12G", "12.0 Kg - Xám Khói", "12.0 Kg", "Xám Khói", "#475569", 13490000L, 6, "/uploads/products/washing-machine-lg-10kg-grey.jpg", false),

                        // SP 7: Máy Giặt Sấy Electrolux UltimateCare (8 biến thể — 5 màu sắc)
                        VariantSeed.ofId(7, "WM-ELX-W", "Giặt 10kg/Sấy 7kg - Trắng", "Giặt 10kg/Sấy 7kg", "Trắng Tinh Khôi", "#ffffff", 14290000L, 10, "/uploads/products/washing-machine-electrolux-white.jpg", true),
                        VariantSeed.ofId(7, "WM-ELX-G", "Giặt 10kg/Sấy 7kg - Xám", "Giặt 10kg/Sấy 7kg", "Xám Titan", "#334155", 15190000L, 8, "/uploads/products/washing-machine-electrolux.jpg", false),
                        VariantSeed.ofId(7, "WM-ELX-NVY", "Giặt 10kg/Sấy 7kg - Xanh Navy", "Giặt 10kg/Sấy 7kg", "Xanh Navy", "#1e3a8a", 15490000L, 7, "/uploads/products/washing-machine-electrolux-navy.jpg", false),
                        VariantSeed.ofId(7, "WM-ELX-GLD", "Giặt 10kg/Sấy 7kg - Vàng Champagne", "Giặt 10kg/Sấy 7kg", "Vàng Champagne", "#ca8a04", 15690000L, 6, "/uploads/products/washing-machine-electrolux-gold.jpg", false),
                        VariantSeed.ofId(7, "WM-ELX-MNT", "Giặt 10kg/Sấy 7kg - Xanh Bạc Hà", "Giặt 10kg/Sấy 7kg", "Xanh Bạc Hà", "#14b8a6", 15390000L, 9, "/uploads/products/washing-machine-electrolux-mint.jpg", false),
                        VariantSeed.ofId(7, "WM-ELX-11W", "Giặt 11kg/Sấy 7kg - Trắng", "Giặt 11kg/Sấy 7kg", "Trắng Tinh Khôi", "#ffffff", 16490000L, 8, "/uploads/products/washing-machine-electrolux-white.jpg", false),
                        VariantSeed.ofId(7, "WM-ELX-11G", "Giặt 11kg/Sấy 7kg - Xám", "Giặt 11kg/Sấy 7kg", "Xám Titan", "#334155", 17290000L, 6, "/uploads/products/washing-machine-electrolux.jpg", false),
                        VariantSeed.ofId(7, "WM-ELX-11NVY", "Giặt 11kg/Sấy 7kg - Xanh Navy", "Giặt 11kg/Sấy 7kg", "Xanh Navy", "#1e3a8a", 17590000L, 5, "/uploads/products/washing-machine-electrolux-navy.jpg", false),

                        // SP 8: Điều Hòa Daikin Inverter (9 biến thể — 4 màu sắc + gói lắp đặt)
                        VariantSeed.ofId(8, "AC-DKN-10", "1.0 HP (9000 BTU) - Trắng Ngọc", "1.0 HP (9000 BTU)", "Trắng Ngọc", "#f8fafc", 9290000L, 18, "/uploads/products/ac-daikin-inverter.svg", true),
                        VariantSeed.ofId(8, "AC-DKN-10-PRO", "1.0 HP - Kèm Lắp Đặt + Ống Đồng", "1.0 HP (9000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e0f2fe", 10190000L, 15, "/uploads/products/ac-daikin-inverter.svg", false),
                        VariantSeed.ofId(8, "AC-DKN-10-SLV", "1.0 HP - Bạc Titan", "1.0 HP (9000 BTU)", "Bạc Titan", "#94a3b8", 9690000L, 12, "/uploads/products/ac-daikin-silver.svg", false),
                        VariantSeed.ofId(8, "AC-DKN-10-GLD", "1.0 HP - Vàng Champagne", "1.0 HP (9000 BTU)", "Vàng Champagne", "#d4af37", 9890000L, 10, "/uploads/products/ac-daikin-gold.svg", false),
                        VariantSeed.ofId(8, "AC-DKN-10-MNT", "1.0 HP - Xanh Bạc Hà", "1.0 HP (9000 BTU)", "Xanh Bạc Hà", "#14b8a6", 9790000L, 11, "/uploads/products/ac-daikin-mint.svg", false),
                        VariantSeed.ofId(8, "AC-DKN-15", "1.5 HP (12000 BTU) - Trắng Ngọc", "1.5 HP (12000 BTU)", "Trắng Ngọc", "#f8fafc", 11490000L, 14, "/uploads/products/ac-daikin-inverter-15.svg", false),
                        VariantSeed.ofId(8, "AC-DKN-15-PRO", "1.5 HP - Kèm Lắp Đặt + Ống Đồng", "1.5 HP (12000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e0f2fe", 12390000L, 12, "/uploads/products/ac-daikin-inverter-15.svg", false),
                        VariantSeed.ofId(8, "AC-DKN-20", "2.0 HP (18000 BTU) - Trắng Ngọc", "2.0 HP (18000 BTU)", "Trắng Ngọc", "#f8fafc", 17990000L, 8, "/uploads/products/ac-daikin-inverter-20.svg", false),
                        VariantSeed.ofId(8, "AC-DKN-20-PRO", "2.0 HP - Kèm Lắp Đặt + Ống Đồng", "2.0 HP (18000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e0f2fe", 18990000L, 7, "/uploads/products/ac-daikin-inverter-20.svg", false),

                        // SP 9: Điều Hòa Panasonic Nanoe-X (8 biến thể — 4 màu sắc + gói lắp đặt)
                        VariantSeed.ofId(9, "AC-PAN-10", "1.0 HP (9000 BTU) - Trắng Sứ", "1.0 HP (9000 BTU)", "Trắng Sứ", "#ffffff", 10490000L, 18, "/uploads/products/ac-panasonic-nanoe.svg", true),
                        VariantSeed.ofId(9, "AC-PAN-10-PRO", "1.0 HP - Kèm Gói Vật Tư Lắp Đặt", "1.0 HP (9000 BTU)", "Trắng Sứ (Gói Lắp Đặt)", "#e0f2fe", 11390000L, 14, "/uploads/products/ac-panasonic-nanoe.svg", false),
                        VariantSeed.ofId(9, "AC-PAN-10-SLV", "1.0 HP - Bạc Ánh Kim", "1.0 HP (9000 BTU)", "Bạc Ánh Kim", "#94a3b8", 10890000L, 11, "/uploads/products/ac-panasonic-silver.svg", false),
                        VariantSeed.ofId(9, "AC-PAN-10-GLD", "1.0 HP - Vàng Gold", "1.0 HP (9000 BTU)", "Vàng Gold", "#ca8a04", 11090000L, 9, "/uploads/products/ac-panasonic-gold.svg", false),
                        VariantSeed.ofId(9, "AC-PAN-10-NVY", "1.0 HP - Xanh Navy", "1.0 HP (9000 BTU)", "Xanh Navy", "#1e3a8a", 10990000L, 10, "/uploads/products/ac-panasonic-navy.svg", false),
                        VariantSeed.ofId(9, "AC-PAN-15", "1.5 HP (12000 BTU) - Trắng Sứ", "1.5 HP (12000 BTU)", "Trắng Sứ", "#ffffff", 12890000L, 12, "/uploads/products/ac-panasonic-nanoe-15.svg", false),
                        VariantSeed.ofId(9, "AC-PAN-15-PRO", "1.5 HP - Kèm Gói Vật Tư Lắp Đặt", "1.5 HP (12000 BTU)", "Trắng Sứ (Gói Lắp Đặt)", "#e0f2fe", 13790000L, 10, "/uploads/products/ac-panasonic-nanoe-15.svg", false),
                        VariantSeed.ofId(9, "AC-PAN-15-SLV", "1.5 HP - Bạc Ánh Kim", "1.5 HP (12000 BTU)", "Bạc Ánh Kim", "#94a3b8", 13290000L, 8, "/uploads/products/ac-panasonic-silver.svg", false),

                        // SP 10: Robot Dreame L10s Ultra (8 biến thể — 5 màu sắc)
                        VariantSeed.ofId(10, "RB-DRM-WHT", "Tiêu Chuẩn - Trắng Ceramic", "Tiêu Chuẩn", "Trắng Ceramic", "#ffffff", 12990000L, 14, "/uploads/products/robot-dreame-l10s.jpg", true),
                        VariantSeed.ofId(10, "RB-DRM-BLK", "Tiêu Chuẩn - Đen Mờ", "Tiêu Chuẩn", "Đen Mờ", "#1e293b", 13490000L, 8, "/uploads/products/robot-dreame-l10s-black.jpg", false),
                        VariantSeed.ofId(10, "RB-DRM-GLD", "Tiêu Chuẩn - Vàng Champagne", "Tiêu Chuẩn", "Vàng Champagne", "#ca8a04", 13790000L, 9, "/uploads/products/robot-dreame-l10s-gold.jpg", false),
                        VariantSeed.ofId(10, "RB-DRM-NVY", "Tiêu Chuẩn - Xanh Navy", "Tiêu Chuẩn", "Xanh Navy", "#1e3a8a", 13690000L, 10, "/uploads/products/robot-dreame-l10s-navy.jpg", false),
                        VariantSeed.ofId(10, "RB-DRM-SLV", "Tiêu Chuẩn - Bạc Titan", "Tiêu Chuẩn", "Bạc Titan", "#94a3b8", 13390000L, 11, "/uploads/products/robot-dreame-l10s-silver.jpg", false),
                        VariantSeed.ofId(10, "RB-DRM-PRO-WHT", "Full Phụ Kiện 1 Năm - Trắng Ceramic", "Full Phụ Kiện 1 Năm", "Trắng Ceramic", "#ffffff", 13990000L, 10, "/uploads/products/robot-dreame-l10s.jpg", false),
                        VariantSeed.ofId(10, "RB-DRM-PRO-BLK", "Full Phụ Kiện 1 Năm - Đen Mờ", "Full Phụ Kiện 1 Năm", "Đen Mờ", "#1e293b", 14490000L, 9, "/uploads/products/robot-dreame-l10s-black.jpg", false),
                        VariantSeed.ofId(10, "RB-DRM-PRO-GLD", "Full Phụ Kiện 1 Năm - Vàng Champagne", "Full Phụ Kiện 1 Năm", "Vàng Champagne", "#ca8a04", 14790000L, 7, "/uploads/products/robot-dreame-l10s-gold.jpg", false),

                        // SP 11: Robot Roborock Q Revo (8 biến thể — 5 màu sắc)
                        VariantSeed.ofId(11, "RB-ROB-WHT", "Trạm Đa Năng - Trắng Tinh Khôi", "Trạm Đa Năng", "Trắng Tinh Khôi", "#ffffff", 13590000L, 12, "/uploads/products/robot-roborock-qrevo.jpg", true),
                        VariantSeed.ofId(11, "RB-ROB-BLK", "Trạm Đa Năng - Đen Carbon", "Trạm Đa Năng", "Đen Carbon", "#111827", 13990000L, 8, "/uploads/products/robot-roborock-qrevo-black.jpg", false),
                        VariantSeed.ofId(11, "RB-ROB-GLD", "Trạm Đa Năng - Vàng Gold", "Trạm Đa Năng", "Vàng Gold", "#ca8a04", 14290000L, 8, "/uploads/products/robot-roborock-qrevo-gold.jpg", false),
                        VariantSeed.ofId(11, "RB-ROB-SLV", "Trạm Đa Năng - Bạc Bạch Kim", "Trạm Đa Năng", "Bạc Bạch Kim", "#94a3b8", 13890000L, 10, "/uploads/products/robot-roborock-qrevo-silver.jpg", false),
                        VariantSeed.ofId(11, "RB-ROB-ROS", "Trạm Đa Năng - Hồng Rose Gold", "Trạm Đa Năng", "Hồng Rose Gold", "#db7093", 14390000L, 9, "/uploads/products/robot-roborock-qrevo-rose.jpg", false),
                        VariantSeed.ofId(11, "RB-ROB-PRO-WHT", "Kèm Combo Phụ Kiện - Trắng", "Kèm Combo Phụ Kiện", "Trắng Tinh Khôi", "#ffffff", 14490000L, 10, "/uploads/products/robot-roborock-qrevo.jpg", false),
                        VariantSeed.ofId(11, "RB-ROB-PRO-BLK", "Kèm Combo Phụ Kiện - Đen Carbon", "Kèm Combo Phụ Kiện", "Đen Carbon", "#111827", 14890000L, 7, "/uploads/products/robot-roborock-qrevo-black.jpg", false),
                        VariantSeed.ofId(11, "RB-ROB-PRO-ROS", "Kèm Combo Phụ Kiện - Hồng Rose Gold", "Kèm Combo Phụ Kiện", "Hồng Rose Gold", "#db7093", 15190000L, 6, "/uploads/products/robot-roborock-qrevo-rose.jpg", false),

                        // SP 12: Máy Lọc Không Khí Xiaomi 4 (8 biến thể — 5 màu sắc)
                        VariantSeed.ofId(12, "AP-MI-CMP", "Bản Compact (16-27m²) - Trắng", "Compact (16-27m²)", "Trắng Tinh Khôi", "#ffffff", 1890000L, 15, "/uploads/products/airpurifier-xiaomi-compact.svg", false),
                        VariantSeed.ofId(12, "AP-MI-CMP-SET", "Compact + Lõi HEPA - Trắng", "Compact + Lõi HEPA", "Trắng Tinh Khôi", "#f1f5f9", 2390000L, 12, "/uploads/products/airpurifier-xiaomi-compact.svg", false),
                        VariantSeed.ofId(12, "AP-MI-PRO", "Bản Pro (35-60m²) - Trắng Tinh Khôi", "Pro (35-60m²)", "Trắng Tinh Khôi", "#ffffff", 3990000L, 20, "/uploads/products/airpurifier-xiaomi-pro4.svg", true),
                        VariantSeed.ofId(12, "AP-MI-PRO-GRY", "Bản Pro (35-60m²) - Xám Titan", "Pro (35-60m²)", "Xám Titan", "#475569", 4190000L, 14, "/uploads/products/airpurifier-xiaomi-grey.svg", false),
                        VariantSeed.ofId(12, "AP-MI-PRO-MNT", "Bản Pro (35-60m²) - Xanh Bạc Hà", "Pro (35-60m²)", "Xanh Bạc Hà", "#10b981", 4190000L, 12, "/uploads/products/airpurifier-xiaomi-mint.svg", false),
                        VariantSeed.ofId(12, "AP-MI-PRO-BEI", "Bản Pro (35-60m²) - Kem Beige", "Pro (35-60m²)", "Kem Beige", "#d6c0a1", 4190000L, 11, "/uploads/products/airpurifier-xiaomi-beige.svg", false),
                        VariantSeed.ofId(12, "AP-MI-PRO-PNK", "Bản Pro (35-60m²) - Hồng Phấn Pastel", "Pro (35-60m²)", "Hồng Phấn Pastel", "#f472b6", 4290000L, 10, "/uploads/products/airpurifier-xiaomi-pink.svg", false),
                        VariantSeed.ofId(12, "AP-MI-PRO-SET", "Bản Pro + Lõi HEPA - Trắng", "Pro + Lõi HEPA", "Trắng Tinh Khôi", "#f1f5f9", 4690000L, 14, "/uploads/products/airpurifier-xiaomi-pro4.svg", false),

                        // SP 13: Nồi Chiên Không Dầu Philips (8 biến thể — 6 màu sắc)
                        VariantSeed.ofId(13, "AF-PHI-62", "6.2 Lít - Đen Viền Bạc", "6.2 Lít", "Đen Viền Bạc", "#94a3b8", 2790000L, 10, "/uploads/products/airfryer-philips-silver.svg", false),
                        VariantSeed.ofId(13, "AF-PHI-62-COP", "6.2 Lít - Đen Viền Đồng", "6.2 Lít", "Đen Viền Đồng", "#b45309", 2990000L, 12, "/uploads/products/airfryer-philips.svg", false),
                        VariantSeed.ofId(13, "AF-PHI-72", "7.2 Lít - Đen Viền Đồng", "7.2 Lít", "Đen Viền Đồng", "#b45309", 3490000L, 15, "/uploads/products/airfryer-philips.svg", true),
                        VariantSeed.ofId(13, "AF-PHI-72-SLV", "7.2 Lít - Đen Viền Bạc", "7.2 Lít", "Đen Viền Bạc", "#94a3b8", 3390000L, 11, "/uploads/products/airfryer-philips-silver.svg", false),
                        VariantSeed.ofId(13, "AF-PHI-72-WHT", "7.2 Lít - Trắng Kem", "7.2 Lít", "Trắng Kem", "#f8fafc", 3590000L, 12, "/uploads/products/airfryer-philips-white.svg", false),
                        VariantSeed.ofId(13, "AF-PHI-72-RED", "7.2 Lít - Đỏ Đô Ruby", "7.2 Lít", "Đỏ Đô Ruby", "#991b1b", 3690000L, 10, "/uploads/products/airfryer-philips-red.svg", false),
                        VariantSeed.ofId(13, "AF-PHI-72-MNT", "7.2 Lít - Xanh Bạc Hà", "7.2 Lít", "Xanh Bạc Hà", "#14b8a6", 3590000L, 9, "/uploads/products/airfryer-philips-mint.svg", false),
                        VariantSeed.ofId(13, "AF-PHI-72-NVY", "7.2 Lít - Xanh Navy", "7.2 Lít", "Xanh Navy", "#1e3a8a", 3650000L, 11, "/uploads/products/airfryer-philips-navy.svg", false),

                        // SP 14: Khóa Cửa Thông Minh Kaadas K20-F (8 biến thể — 5 màu sắc)
                        VariantSeed.ofId(14, "LK-KAA-BLK", "Tiêu Chuẩn - Đen Nhám Titan", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Đen Nhám Titan", "#1e1e1e", 7890000L, 10, "/uploads/products/smartlock-kaadas.jpg", true),
                        VariantSeed.ofId(14, "LK-KAA-COP", "Tiêu Chuẩn - Đồng Đỏ Cổ Điển", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Đồng Đỏ Cổ Điển", "#9a3412", 8290000L, 8, "/uploads/products/smartlock-kaadas-copper.jpg", false),
                        VariantSeed.ofId(14, "LK-KAA-GLD", "Tiêu Chuẩn - Vàng Champagne", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Vàng Champagne", "#ca8a04", 8490000L, 9, "/uploads/products/smartlock-kaadas-gold.jpg", false),
                        VariantSeed.ofId(14, "LK-KAA-SLV", "Tiêu Chuẩn - Bạc Titan", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Bạc Titan", "#94a3b8", 8090000L, 10, "/uploads/products/smartlock-kaadas-silver.jpg", false),
                        VariantSeed.ofId(14, "LK-KAA-NVY", "Tiêu Chuẩn - Xanh Slate Navy", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Xanh Slate Navy", "#1e3a8a", 8390000L, 7, "/uploads/products/smartlock-kaadas-navy.jpg", false),
                        VariantSeed.ofId(14, "LK-KAA-WIFI-BLK", "Kèm Wi-Fi + Lắp Đặt - Đen Nhám", "Kèm Wi-Fi + Lắp Đặt", "Đen Nhám Titan", "#1e1e1e", 8690000L, 9, "/uploads/products/smartlock-kaadas.jpg", false),
                        VariantSeed.ofId(14, "LK-KAA-WIFI-COP", "Kèm Wi-Fi + Lắp Đặt - Đồng Đỏ", "Kèm Wi-Fi + Lắp Đặt", "Đồng Đỏ Cổ Điển", "#9a3412", 9090000L, 7, "/uploads/products/smartlock-kaadas-copper.jpg", false),
                        VariantSeed.ofId(14, "LK-KAA-WIFI-GLD", "Kèm Wi-Fi + Lắp Đặt - Vàng Champagne", "Kèm Wi-Fi + Lắp Đặt", "Vàng Champagne", "#ca8a04", 9290000L, 6, "/uploads/products/smartlock-kaadas-gold.jpg", false),

                        // SP 15: Camera Ezviz C8W 4MP 2K+ (7 biến thể — 4 màu sắc)
                        VariantSeed.ofId(15, "CAM-EZV-0", "Chỉ Camera - Trắng Sứ", "Chỉ Camera", "Trắng Sứ", "#ffffff", 1190000L, 18, "/uploads/products/camera-ezviz-c8w.svg", false),
                        VariantSeed.ofId(15, "CAM-EZV-32", "Kèm Thẻ 32GB - Trắng Sứ", "Kèm Thẻ 32GB", "Trắng Sứ", "#ffffff", 1390000L, 15, "/uploads/products/camera-ezviz-c8w.svg", true),
                        VariantSeed.ofId(15, "CAM-EZV-32-BLK", "Kèm Thẻ 32GB - Đen Obsidian", "Kèm Thẻ 32GB", "Đen Obsidian", "#0f172a", 1450000L, 14, "/uploads/products/camera-ezviz-black.svg", false),
                        VariantSeed.ofId(15, "CAM-EZV-32-GRY", "Kèm Thẻ 32GB - Xám Titan", "Kèm Thẻ 32GB", "Xám Titan", "#475569", 1450000L, 12, "/uploads/products/camera-ezviz-grey.svg", false),
                        VariantSeed.ofId(15, "CAM-EZV-32-SLV", "Kèm Thẻ 32GB - Bạc Bạch Kim", "Kèm Thẻ 32GB", "Bạc Bạch Kim", "#cbd5e1", 1490000L, 10, "/uploads/products/camera-ezviz-silver.svg", false),
                        VariantSeed.ofId(15, "CAM-EZV-64", "Kèm Thẻ 64GB - Trắng Sứ", "Kèm Thẻ 64GB", "Trắng Sứ", "#ffffff", 1590000L, 15, "/uploads/products/camera-ezviz-c8w-64gb.svg", false),
                        VariantSeed.ofId(15, "CAM-EZV-128", "Kèm Thẻ 128GB - Trắng Sứ", "Kèm Thẻ 128GB", "Trắng Sứ", "#ffffff", 1850000L, 10, "/uploads/products/camera-ezviz-c8w-128gb.svg", false),

                        // SP 16: Bếp Từ Đôi Bosch Series 8 (6 biến thể — 4 màu viền)
                        VariantSeed.ofName("Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-BLK", "Tiêu Chuẩn - Đen Kính Schott", "Tiêu Chuẩn", "Đen Kính Schott", "#0f172a", 12490000L, 14, "/uploads/products/cooktop-bosch-black.svg", true),
                        VariantSeed.ofName("Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-GRY", "Tiêu Chuẩn - Xám Khói Titan", "Tiêu Chuẩn", "Xám Khói Titan", "#475569", 12890000L, 10, "/uploads/products/cooktop-bosch-grey.svg", false),
                        VariantSeed.ofName("Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-SLV", "Tiêu Chuẩn - Viền Inox Bạc", "Tiêu Chuẩn", "Viền Inox Bạc", "#cbd5e1", 12990000L, 12, "/uploads/products/cooktop-bosch-silver.svg", false),
                        VariantSeed.ofName("Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-GLD", "Tiêu Chuẩn - Viền Vàng Gold", "Tiêu Chuẩn", "Viền Vàng Gold", "#d4af37", 13490000L, 8, "/uploads/products/cooktop-bosch-gold.svg", false),
                        VariantSeed.ofName("Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-SET-BLK", "Kèm Bộ Nồi Inox - Đen Kính Schott", "Kèm Bộ Nồi Inox", "Đen Kính Schott", "#0f172a", 14290000L, 9, "/uploads/products/cooktop-bosch-black.svg", false),
                        VariantSeed.ofName("Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-SET-GLD", "Kèm Bộ Nồi Inox - Viền Vàng Gold", "Kèm Bộ Nồi Inox", "Viền Vàng Gold", "#d4af37", 15290000L, 6, "/uploads/products/cooktop-bosch-gold.svg", false),

                        // SP 17: Nồi Cơm Cao Tần IH Cuckoo (7 biến thể — 5 màu sắc)
                        VariantSeed.ofName("Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-BLK", "1.8 Lít - Đen Nhám", "1.8 Lít", "Đen Nhám", "#1f2937", 7890000L, 15, "/uploads/products/ricecooker-cuckoo-black.svg", true),
                        VariantSeed.ofName("Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-WHT", "1.8 Lít - Trắng Sứ", "1.8 Lít", "Trắng Sứ", "#f8fafc", 7990000L, 12, "/uploads/products/ricecooker-cuckoo-white.svg", false),
                        VariantSeed.ofName("Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-RED", "1.8 Lít - Đỏ Đô Ruby", "1.8 Lít", "Đỏ Đô Ruby", "#991b1b", 8290000L, 10, "/uploads/products/ricecooker-cuckoo-red.svg", false),
                        VariantSeed.ofName("Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-GLD", "1.8 Lít - Vàng Champagne", "1.8 Lít", "Vàng Champagne", "#ca8a04", 8490000L, 9, "/uploads/products/ricecooker-cuckoo-gold.svg", false),
                        VariantSeed.ofName("Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-NVY", "1.8 Lít - Xanh Navy", "1.8 Lít", "Xanh Navy", "#1e3a8a", 8190000L, 10, "/uploads/products/ricecooker-cuckoo-navy.svg", false),
                        VariantSeed.ofName("Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-10-WHT", "1.08 Lít - Trắng Sứ", "1.08 Lít", "Trắng Sứ", "#f8fafc", 6490000L, 11, "/uploads/products/ricecooker-cuckoo-white.svg", false),
                        VariantSeed.ofName("Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-10-RED", "1.08 Lít - Đỏ Đô Ruby", "1.08 Lít", "Đỏ Đô Ruby", "#991b1b", 6690000L, 8, "/uploads/products/ricecooker-cuckoo-red.svg", false),

                        // SP 18: Máy Pha Cà Phê DeLonghi Magnifica Evo (7 biến thể — 5 màu sắc)
                        VariantSeed.ofName("Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-BLK", "Tiêu Chuẩn - Đen Carbon", "Tiêu Chuẩn", "Đen Carbon", "#18181b", 15990000L, 10, "/uploads/products/coffee-delonghi-black.svg", true),
                        VariantSeed.ofName("Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-SLV", "Tiêu Chuẩn - Bạc Titan", "Tiêu Chuẩn", "Bạc Titan", "#94a3b8", 16490000L, 9, "/uploads/products/coffee-delonghi-silver.svg", false),
                        VariantSeed.ofName("Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-RED", "Tiêu Chuẩn - Đỏ Espresso", "Tiêu Chuẩn", "Đỏ Espresso", "#b91c1c", 16790000L, 8, "/uploads/products/coffee-delonghi-red.svg", false),
                        VariantSeed.ofName("Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-TEL", "Tiêu Chuẩn - Xanh Cổ Vịt", "Tiêu Chuẩn", "Xanh Cổ Vịt", "#0f766e", 16690000L, 7, "/uploads/products/coffee-delonghi-teal.svg", false),
                        VariantSeed.ofName("Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-CRM", "Tiêu Chuẩn - Kem Vintage", "Tiêu Chuẩn", "Kem Vintage", "#d6c0a1", 16590000L, 8, "/uploads/products/coffee-delonghi-cream.svg", false),
                        VariantSeed.ofName("Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-LAT-BLK", "Bản LatteCrema - Đen Carbon", "Có Bình LatteCrema", "Đen Carbon", "#18181b", 18990000L, 7, "/uploads/products/coffee-delonghi-black.svg", false),
                        VariantSeed.ofName("Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-LAT-SLV", "Bản LatteCrema - Bạc Titan", "Có Bình LatteCrema", "Bạc Titan", "#94a3b8", 19490000L, 6, "/uploads/products/coffee-delonghi-silver.svg", false),

                        // SP 19: Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09 (7 biến thể — 5 màu sắc)
                        VariantSeed.ofName("Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-WHT", "Tiêu Chuẩn - Trắng Bạc", "Tiêu Chuẩn", "Trắng Bạc", "#f8fafc", 16490000L, 12, "/uploads/products/fan-dyson-white.svg", true),
                        VariantSeed.ofName("Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-GLD", "Tiêu Chuẩn - Vàng Đồng Gold", "Tiêu Chuẩn", "Vàng Đồng Gold", "#d4af37", 17490000L, 10, "/uploads/products/fan-dyson-gold.svg", false),
                        VariantSeed.ofName("Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-NVY", "Tiêu Chuẩn - Xanh Phổ Prussian", "Tiêu Chuẩn", "Xanh Phổ Prussian", "#1e3a8a", 17890000L, 8, "/uploads/products/fan-dyson-navy.svg", false),
                        VariantSeed.ofName("Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-BLK", "Tiêu Chuẩn - Đen Niken", "Tiêu Chuẩn", "Đen Niken", "#1f2937", 16990000L, 11, "/uploads/products/fan-dyson-black.svg", false),
                        VariantSeed.ofName("Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-ROS", "Tiêu Chuẩn - Hồng Rose Gold", "Tiêu Chuẩn", "Hồng Rose Gold", "#db2777", 17590000L, 9, "/uploads/products/fan-dyson-rose.svg", false),
                        VariantSeed.ofName("Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-PRO-WHT", "Kèm Lõi HEPA - Trắng Bạc", "Kèm Lõi HEPA", "Trắng Bạc", "#f8fafc", 18290000L, 7, "/uploads/products/fan-dyson-white.svg", false),
                        VariantSeed.ofName("Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-PRO-GLD", "Kèm Lõi HEPA - Vàng Đồng Gold", "Kèm Lõi HEPA", "Vàng Đồng Gold", "#d4af37", 19290000L, 6, "/uploads/products/fan-dyson-gold.svg", false),

                        // SP 20: Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro (7 biến thể — 5 màu sắc)
                        VariantSeed.ofName("Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-BLK", "Tiêu Chuẩn - Đen Gương", "Tiêu Chuẩn", "Đen Gương", "#0f172a", 8290000L, 15, "/uploads/products/water-karofi-black.svg", true),
                        VariantSeed.ofName("Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-EMR", "Tiêu Chuẩn - Xanh Ngọc Bích", "Tiêu Chuẩn", "Xanh Ngọc Bích", "#047857", 8590000L, 12, "/uploads/products/water-karofi-emerald.svg", false),
                        VariantSeed.ofName("Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-WHT", "Tiêu Chuẩn - Trắng Ngọc Trai", "Tiêu Chuẩn", "Trắng Ngọc Trai", "#f8fafc", 8390000L, 14, "/uploads/products/water-karofi-white.svg", false),
                        VariantSeed.ofName("Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-GRY", "Tiêu Chuẩn - Xám Titan", "Tiêu Chuẩn", "Xám Titan", "#475569", 8490000L, 11, "/uploads/products/water-karofi-grey.svg", false),
                        VariantSeed.ofName("Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-GLD", "Tiêu Chuẩn - Vàng Champagne", "Tiêu Chuẩn", "Vàng Champagne", "#ca8a04", 8790000L, 9, "/uploads/products/water-karofi-gold.svg", false),
                        VariantSeed.ofName("Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-PRO-BLK", "Kèm Bộ Lõi 2 Năm - Đen Gương", "Kèm Bộ Lõi 2 Năm", "Đen Gương", "#0f172a", 9490000L, 10, "/uploads/products/water-karofi-black.svg", false),
                        VariantSeed.ofName("Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-PRO-EMR", "Kèm Bộ Lõi 2 Năm - Xanh Ngọc Bích", "Kèm Bộ Lõi 2 Năm", "Xanh Ngọc Bích", "#047857", 9790000L, 8, "/uploads/products/water-karofi-emerald.svg", false),

                        // SP 21: Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA (7 biến thể — 5 màu sắc)
                        VariantSeed.ofName("Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-WHT", "16 Lít/ngày - Trắng Sứ", "16 Lít/ngày", "Trắng Sứ", "#ffffff", 6990000L, 14, "/uploads/products/dehumidifier-sharp-white.svg", true),
                        VariantSeed.ofName("Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-GRY", "16 Lít/ngày - Xám Bạc", "16 Lít/ngày", "Xám Bạc", "#94a3b8", 7190000L, 11, "/uploads/products/dehumidifier-sharp-grey.svg", false),
                        VariantSeed.ofName("Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-MNT", "16 Lít/ngày - Xanh Bạc Hà", "16 Lít/ngày", "Xanh Bạc Hà", "#2dd4bf", 7290000L, 10, "/uploads/products/dehumidifier-sharp-mint.svg", false),
                        VariantSeed.ofName("Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-BEI", "16 Lít/ngày - Vàng Kem Pastel", "16 Lít/ngày", "Vàng Kem Pastel", "#e5c687", 7290000L, 9, "/uploads/products/dehumidifier-sharp-beige.svg", false),
                        VariantSeed.ofName("Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-NVY", "16 Lít/ngày - Xanh Navy", "16 Lít/ngày", "Xanh Navy", "#1e3a8a", 7390000L, 8, "/uploads/products/dehumidifier-sharp-navy.svg", false),
                        VariantSeed.ofName("Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-20-WHT", "20 Lít/ngày - Trắng Sứ", "20 Lít/ngày", "Trắng Sứ", "#ffffff", 8490000L, 9, "/uploads/products/dehumidifier-sharp-white.svg", false),
                        VariantSeed.ofName("Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-20-MNT", "20 Lít/ngày - Xanh Bạc Hà", "20 Lít/ngày", "Xanh Bạc Hà", "#2dd4bf", 8790000L, 7, "/uploads/products/dehumidifier-sharp-mint.svg", false),

                        // SP 22: Chuông Cửa Màn Hình Aqara G4 2K AI (6 biến thể — 4 màu sắc)
                        VariantSeed.ofName("Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-GRY", "Tiêu Chuẩn - Xám Không Gian", "Tiêu Chuẩn", "Xám Không Gian", "#475569", 2890000L, 18, "/uploads/products/doorbell-aqara-grey.svg", true),
                        VariantSeed.ofName("Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-BLK", "Tiêu Chuẩn - Đen Obsidian", "Tiêu Chuẩn", "Đen Obsidian", "#18181b", 2990000L, 15, "/uploads/products/doorbell-aqara-black.svg", false),
                        VariantSeed.ofName("Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f1f5f9", 2990000L, 14, "/uploads/products/doorbell-aqara-white.svg", false),
                        VariantSeed.ofName("Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-GLD", "Tiêu Chuẩn - Vàng Đồng", "Tiêu Chuẩn", "Vàng Đồng", "#ca8a04", 3190000L, 10, "/uploads/products/doorbell-aqara-gold.svg", false),
                        VariantSeed.ofName("Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-128-GRY", "Kèm Thẻ 128GB - Xám Không Gian", "Kèm Thẻ 128GB", "Xám Không Gian", "#475569", 3390000L, 12, "/uploads/products/doorbell-aqara-grey.svg", false),
                        VariantSeed.ofName("Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-128-BLK", "Kèm Thẻ 128GB - Đen Obsidian", "Kèm Thẻ 128GB", "Đen Obsidian", "#18181b", 3490000L, 10, "/uploads/products/doorbell-aqara-black.svg", false),

                        // SP 23: Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi (7 biến thể — 5 màu sắc)
                        VariantSeed.ofName("Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-BLK", "Tiêu Chuẩn - Đen Huyền Bí", "Tiêu Chuẩn", "Đen Huyền Bí", "#18181b", 6890000L, 14, "/uploads/products/smartlock-philips-black.svg", true),
                        VariantSeed.ofName("Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-COP", "Tiêu Chuẩn - Đồng Đỏ Cổ Điển", "Tiêu Chuẩn", "Đồng Đỏ Cổ Điển", "#9a3412", 7190000L, 10, "/uploads/products/smartlock-philips-copper.svg", false),
                        VariantSeed.ofName("Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-GLD", "Tiêu Chuẩn - Vàng Champagne", "Tiêu Chuẩn", "Vàng Champagne", "#d4af37", 7390000L, 9, "/uploads/products/smartlock-philips-gold.svg", false),
                        VariantSeed.ofName("Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-SLV", "Tiêu Chuẩn - Bạc Titan", "Tiêu Chuẩn", "Bạc Titan", "#94a3b8", 7090000L, 11, "/uploads/products/smartlock-philips-silver.svg", false),
                        VariantSeed.ofName("Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-NVY", "Tiêu Chuẩn - Xanh Navy", "Tiêu Chuẩn", "Xanh Navy", "#1e3a8a", 7290000L, 8, "/uploads/products/smartlock-philips-navy.svg", false),
                        VariantSeed.ofName("Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-INS-BLK", "Kèm Lắp Đặt - Đen Huyền Bí", "Kèm Lắp Đặt", "Đen Huyền Bí", "#18181b", 7590000L, 10, "/uploads/products/smartlock-philips-black.svg", false),
                        VariantSeed.ofName("Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-INS-GLD", "Kèm Lắp Đặt - Vàng Champagne", "Kèm Lắp Đặt", "Vàng Champagne", "#d4af37", 8090000L, 7, "/uploads/products/smartlock-philips-gold.svg", false),

                        // SP 24: Smart Tivi LG OLED evo C4 4K 144Hz Gaming (7 biến thể — 3 kích thước × 4 màu viền)
                        VariantSeed.ofName("Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-55-BLK", "55 inch - Đen Obsidian", "55 inch", "Đen Obsidian", "#0f172a", 28990000L, 10, "/uploads/products/tv-lg-oled-black.svg", true),
                        VariantSeed.ofName("Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-55-SLV", "55 inch - Bạc Bạch Kim", "55 inch", "Bạc Bạch Kim", "#cbd5e1", 29490000L, 8, "/uploads/products/tv-lg-oled-silver.svg", false),
                        VariantSeed.ofName("Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-55-GLD", "55 inch - Vàng Champagne", "55 inch", "Vàng Champagne", "#d4af37", 29990000L, 7, "/uploads/products/tv-lg-oled-gold.svg", false),
                        VariantSeed.ofName("Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-55-NVY", "55 inch - Xanh Navy Titan", "55 inch", "Xanh Navy Titan", "#1e3a8a", 29690000L, 8, "/uploads/products/tv-lg-oled-navy.svg", false),
                        VariantSeed.ofName("Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-65-BLK", "65 inch - Đen Obsidian", "65 inch", "Đen Obsidian", "#0f172a", 38990000L, 8, "/uploads/products/tv-lg-oled-black.svg", false),
                        VariantSeed.ofName("Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-65-SLV", "65 inch - Bạc Bạch Kim", "65 inch", "Bạc Bạch Kim", "#cbd5e1", 39490000L, 6, "/uploads/products/tv-lg-oled-silver.svg", false),
                        VariantSeed.ofName("Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-77-BLK", "77 inch - Đen Obsidian", "77 inch", "Đen Obsidian", "#0f172a", 58990000L, 5, "/uploads/products/tv-lg-oled-black.svg", false)
                );

                Map<String, VariantSeed> seedBySku = new HashMap<>();
                for (VariantSeed s : seeds) {
                    seedBySku.put(s.sku().toUpperCase(Locale.ROOT), s);
                }

                // Các ảnh seed cũ đã được nâng cấp sang ảnh riêng theo từng màu (ví dụ TV bản Bạc Titan)
                Set<String> upgradableSeedPhotos = Set.of(
                        "/uploads/products/tv-samsung-crystal-43.jpg",
                        "/uploads/products/tv-samsung-crystal-55.jpg",
                        "/uploads/products/tv-samsung-crystal-65.jpg",
                        "/uploads/products/tv-sony-bravia-50.jpg",
                        "/uploads/products/tv-sony-bravia-65.jpg",
                        "/uploads/products/tv-sony-bravia-75.jpg"
                );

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
                            || (current.startsWith("/uploads/products/") && current.endsWith(".svg"))
                            || upgradableSeedPhotos.contains(current));
                    if (isSeedManaged && !seed.imageUrl().equals(current)) {
                        v.setImageURL(seed.imageUrl());
                        variantRepository.save(v);
                        updatedVariants++;
                    }
                }

                // 2b. Tự động bổ sung các biến thể đa màu sắc mới cho toàn bộ 24 sản phẩm
                int addedVariants = 0;
                for (VariantSeed seed : seeds) {
                    if (existingSkus.contains(seed.sku().toUpperCase(Locale.ROOT))) {
                        continue;
                    }
                    Product parent = null;
                    if (seed.legacyProductId() != null) {
                        parent = productById.get(seed.legacyProductId());
                    }
                    if (parent == null && seed.productName() != null) {
                        parent = productByName.get(seed.productName().trim().toLowerCase(Locale.ROOT));
                    }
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

                if (addedCategories > 0 || addedProducts > 0 || updatedProducts > 0 || updatedVariants > 0 || addedVariants > 0) {
                    System.out.println(">>> Da dong bo danh muc (+" + addedCategories + "), san pham (+" + addedProducts
                            + ", cap nhat " + updatedProducts + "), bien the (cap nhat " + updatedVariants
                            + ", bo sung +" + addedVariants + " bien the da mau sac)");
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
