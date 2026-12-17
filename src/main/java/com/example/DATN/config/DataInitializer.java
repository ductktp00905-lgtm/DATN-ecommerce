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
            "/uploads/products/hub-"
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

                // 1. Nâng cấp ảnh chính của sản phẩm & thư viện ảnh từ SVG cũ sang ảnh studio (.jpg)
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
