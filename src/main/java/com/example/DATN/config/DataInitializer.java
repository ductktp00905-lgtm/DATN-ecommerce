package com.example.DATN.config;

import com.example.DATN.config.CatalogSeedData.ProductSeed;
import com.example.DATN.config.CatalogSeedData.VariantSeed;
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
import java.util.Objects;
import java.util.Set;

@Configuration
public class DataInitializer {

    private static final Set<String> KNOWN_SEED_PREFIXES = Set.of(
            "/uploads/products/tv-",
            "/uploads/products/soundbar-",
            "/uploads/products/fridge-",
            "/uploads/products/freezer-",
            "/uploads/products/washing-machine-",
            "/uploads/products/washer-",
            "/uploads/products/dryer-",
            "/uploads/products/ac-",
            "/uploads/products/fan-",
            "/uploads/products/robot-",
            "/uploads/products/vacuum-",
            "/uploads/products/airpurifier-",
            "/uploads/products/purifier-",
            "/uploads/products/airfryer-",
            "/uploads/products/smartlock-",
            "/uploads/products/camera-",
            "/uploads/products/cooktop-",
            "/uploads/products/ricecooker-",
            "/uploads/products/coffee-",
            "/uploads/products/water-",
            "/uploads/products/dehumidifier-",
            "/uploads/products/doorbell-",
            "/uploads/products/dishwasher-",
            "/uploads/products/microwave-",
            "/uploads/products/oven-",
            "/uploads/products/flosser-",
            "/uploads/products/hub-",
            "/uploads/products/laptop-",
            "/uploads/products/monitor-",
            "/uploads/products/phone-",
            "/uploads/products/tablet-",
            "/uploads/products/headphone-",
            "/uploads/products/earbuds-",
            "/uploads/products/speaker-",
            "/uploads/products/projector-",
            "/uploads/products/console-",
            "/uploads/products/waterheater-",
            "/uploads/products/bidet-",
            "/uploads/products/bathheater-",
            "/uploads/products/hairdryer-",
            "/uploads/products/toothbrush-",
            "/uploads/products/shaver-",
            "/uploads/products/steamer-"
    );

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
                admin.setEmailVerified(true);
                admin.setRequireFirstLoginOtp(false);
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
            if (voucherRepository.findByCodeIgnoreCase("FLARE500K").isEmpty()) {
                Voucher v3 = new Voucher();
                v3.setCode("FLARE500K");
                v3.setDiscountType("AMOUNT");
                v3.setDiscountValue(BigDecimal.valueOf(500000));
                v3.setMinOrderAmount(BigDecimal.valueOf(10000000));
                v3.setQuantity(80);
                v3.setActive(true);
                v3.setStartDate(LocalDateTime.now().minusDays(1));
                v3.setEndDate(LocalDateTime.now().plusMonths(6));
                voucherRepository.save(v3);
            }
            if (voucherRepository.findByCodeIgnoreCase("VIP1TR").isEmpty()) {
                Voucher v4 = new Voucher();
                v4.setCode("VIP1TR");
                v4.setDiscountType("AMOUNT");
                v4.setDiscountValue(BigDecimal.valueOf(1000000));
                v4.setMinOrderAmount(BigDecimal.valueOf(25000000));
                v4.setQuantity(50);
                v4.setActive(true);
                v4.setVoucherScope(Voucher.SCOPE_ORDER);
                v4.setStartDate(LocalDateTime.now().minusDays(1));
                v4.setEndDate(LocalDateTime.now().plusMonths(6));
                voucherRepository.save(v4);
            }
            // Chuẩn hóa voucherScope cho dữ liệu cũ chưa có trường này
            for (Voucher existing : voucherRepository.findAll()) {
                if (existing.getVoucherScope() == null || existing.getVoucherScope().isBlank()) {
                    existing.setVoucherScope(Voucher.SCOPE_ORDER);
                    voucherRepository.save(existing);
                }
            }
            // Khởi tạo bộ mã Miễn Phí Vận Chuyển (FREESHIP) tách riêng với mã giảm giá đơn hàng
            if (voucherRepository.findByCodeIgnoreCase("FREESHIP30K").isEmpty()) {
                Voucher fs1 = new Voucher();
                fs1.setCode("FREESHIP30K");
                fs1.setVoucherScope(Voucher.SCOPE_FREESHIP);
                fs1.setDiscountType("AMOUNT");
                fs1.setDiscountValue(BigDecimal.valueOf(30000));
                fs1.setMinOrderAmount(BigDecimal.ZERO);
                fs1.setQuantity(200);
                fs1.setActive(true);
                fs1.setStartDate(LocalDateTime.now().minusDays(1));
                fs1.setEndDate(LocalDateTime.now().plusMonths(6));
                voucherRepository.save(fs1);
            }
            if (voucherRepository.findByCodeIgnoreCase("FREESHIP50K").isEmpty()) {
                Voucher fs2 = new Voucher();
                fs2.setCode("FREESHIP50K");
                fs2.setVoucherScope(Voucher.SCOPE_FREESHIP);
                fs2.setDiscountType("AMOUNT");
                fs2.setDiscountValue(BigDecimal.valueOf(50000));
                fs2.setMinOrderAmount(BigDecimal.valueOf(2000000));
                fs2.setQuantity(150);
                fs2.setActive(true);
                fs2.setStartDate(LocalDateTime.now().minusDays(1));
                fs2.setEndDate(LocalDateTime.now().plusMonths(6));
                voucherRepository.save(fs2);
            }
            if (voucherRepository.findByCodeIgnoreCase("FREESHIPMAX").isEmpty()) {
                Voucher fs3 = new Voucher();
                fs3.setCode("FREESHIPMAX");
                fs3.setVoucherScope(Voucher.SCOPE_FREESHIP);
                fs3.setDiscountType("PERCENT");
                fs3.setDiscountValue(BigDecimal.valueOf(100));
                fs3.setMaxDiscount(BigDecimal.valueOf(80000));
                fs3.setMinOrderAmount(BigDecimal.valueOf(5000000));
                fs3.setQuantity(100);
                fs3.setActive(true);
                fs3.setStartDate(LocalDateTime.now().minusDays(1));
                fs3.setEndDate(LocalDateTime.now().plusMonths(6));
                voucherRepository.save(fs3);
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
                setting.setAutoProcessDelayMinutes(15);
                setting.setUpdatedAt(LocalDateTime.now());
                storeSettingRepository.save(setting);
                System.out.println(">>> Da khoi tao thong tin cua hang & ban do FlareHub");
            } else {
                storeSettingRepository.findTopByOrderByIdAsc().ifPresent(existing -> {
                    if (existing.getAutoProcessDelayMinutes() == null || existing.getAutoProcessDelayMinutes() < 2) {
                        existing.setAutoProcessDelayMinutes(15);
                        existing.setUpdatedAt(LocalDateTime.now());
                        storeSettingRepository.save(existing);
                        System.out.println(">>> Da cap nhat thoi gian cho AI Agent duyet don mac dinh len 15 phut (chuan thuc te)");
                    }
                });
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
                Map<String, Category> categoryByName = new HashMap<>();
                for (Category c : categoryRepository.findAll()) {
                    if (c.getCategoryName() != null) {
                        categoryByName.put(c.getCategoryName().trim().toLowerCase(Locale.ROOT), c);
                    }
                }
                int addedCategories = 0;
                for (String catName : CatalogSeedData.categories()) {
                    String key = catName.toLowerCase(Locale.ROOT);
                    if (!categoryByName.containsKey(key)) {
                        Category nc = new Category();
                        nc.setCategoryName(catName);
                        Category savedCat = categoryRepository.save(nc);
                        categoryByName.put(key, savedCat != null ? savedCat : nc);
                        addedCategories++;
                    }
                }

                // 1. Nâng cấp toàn bộ ảnh sản phẩm & thư viện ảnh seed-managed từ SVG cũ sang ảnh studio (.jpg)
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
                    String next = upgradeSeedSvgToPhoto(p.getImageURL());
                    if (next != null) {
                        p.setImageURL(next);
                        productRepository.save(p);
                        updatedProducts++;
                    }
                }
                for (ProductImage pi : productImageRepository.findAll()) {
                    String next = upgradeSeedSvgToPhoto(pi.getImageURL());
                    if (next != null) {
                        pi.setImageURL(next);
                        productImageRepository.save(pi);
                    }
                }

                // 1b. Tự động bổ sung các sản phẩm mở rộng (SP 16..48 -> đủ 48 sản phẩm, 4 trang)
                int addedProducts = 0;
                for (ProductSeed ps : CatalogSeedData.newProducts()) {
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

                // 2. Đồng bộ & bổ sung toàn bộ biến thể tông màu điện tử chân thực cho 48 sản phẩm
                List<VariantSeed> seeds = CatalogSeedData.variants();
                Map<String, VariantSeed> seedBySku = new HashMap<>();
                for (VariantSeed s : seeds) {
                    seedBySku.put(s.sku().toUpperCase(Locale.ROOT), s);
                }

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
                    if (!isSeedManagedImage(current)) {
                        // Bảo toàn ảnh do Admin tự tải lên
                        continue;
                    }
                    boolean changed = false;
                    if (!Objects.equals(seed.imageUrl(), current)) {
                        v.setImageURL(seed.imageUrl());
                        changed = true;
                    }
                    if (!Objects.equals(seed.variantName(), v.getVariantName())) {
                        v.setVariantName(seed.variantName());
                        changed = true;
                    }
                    if (!Objects.equals(seed.size(), v.getAttributeSize())) {
                        v.setAttributeSize(seed.size());
                        changed = true;
                    }
                    if (!Objects.equals(seed.color(), v.getAttributeColor())) {
                        v.setAttributeColor(seed.color());
                        changed = true;
                    }
                    if (!Objects.equals(seed.colorHex(), v.getColorHex())) {
                        v.setColorHex(seed.colorHex());
                        changed = true;
                    }
                    if (changed) {
                        variantRepository.save(v);
                        updatedVariants++;
                    }
                }

                int addedVariants = 0;
                for (VariantSeed seed : seeds) {
                    if (existingSkus.contains(seed.sku().toUpperCase(Locale.ROOT))) {
                        continue;
                    }
                    Product parent = null;
                    if (seed.productName() != null) {
                        parent = productByName.get(seed.productName().trim().toLowerCase(Locale.ROOT));
                    }
                    if (parent == null && seed.legacyProductId() != null) {
                        parent = productById.get(seed.legacyProductId());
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
                            + ", bo sung +" + addedVariants + " bien the mau dien tu chan thuc)");
                }
            } catch (Exception ignored) {
            }
        };
    }

    private String upgradeSeedSvgToPhoto(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) return null;
        String trimmed = imageUrl.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".svg")) return null;
        for (String prefix : KNOWN_SEED_PREFIXES) {
            if (lower.startsWith(prefix)) {
                return trimmed.substring(0, trimmed.length() - 4) + ".jpg";
            }
        }
        return null;
    }

    private boolean isSeedManagedImage(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) return true;
        String lower = imageUrl.trim().toLowerCase(Locale.ROOT);
        for (String prefix : KNOWN_SEED_PREFIXES) {
            if (lower.startsWith(prefix)) return true;
        }
        return false;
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
