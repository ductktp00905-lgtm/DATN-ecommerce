package com.example.DATN.controller;

import com.example.DATN.entity.FlashSale;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductQuestion;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.FlashSaleRepository;
import com.example.DATN.repository.ProductQuestionRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.VoucherRepository;
import com.example.DATN.repository.WishlistRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.example.DATN.service.CategoryService;
import com.example.DATN.service.ProductService;
import com.example.DATN.service.VariantImageColorizerService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import com.example.DATN.dto.RatingStatDTO;
import com.example.DATN.repository.ProductReviewRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/products")
public class ProductController {

    @Autowired
    private ProductService productService;

    @Autowired
    private CategoryService categoryService;

    // SỬA: thêm 2 field
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WishlistRepository wishlistRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private VariantImageColorizerService variantImageColorizerService;
    
    @Autowired
    private ProductReviewRepository reviewRepository;

    @Autowired(required = false)
    private FlashSaleRepository flashSaleRepository;

    @Autowired(required = false)
    private ProductQuestionRepository productQuestionRepository;

    @Autowired(required = false)
    private VoucherRepository voucherRepository;

    @Value("${app.review.recommend-min-rating:4.0}")
    private double recommendMinRating;

    @Value("${app.review.recommend-min-reviews:1}")
    private long recommendMinReviews;

    private static final List<String> KNOWN_BRANDS = List.of(
            "Apple", "Samsung", "LG", "Sony", "Daikin", "Panasonic", "Bosch", "Electrolux",
            "Philips", "Xiaomi", "Dyson", "Toshiba", "Hitachi", "Casper", "Mitsubishi",
            "Dreame", "Roborock", "Ecovacs", "Cuckoo", "DeLonghi", "Karofi", "Kaadas",
            "Ezviz", "Aqara", "Sanaky", "AO Smith", "Sharp", "ASUS", "Lenovo", "JBL",
            "Anker", "Ariston", "Toto", "Yeelight", "Oral-B", "Sunhouse", "Kangaroo"
    );

    private static final Pattern CAPACITY_OR_SIZE_PATTERN = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?\\s*(?:inch|lít|lit|l\\b|kg|hp|w\\b|btu|ngăn|cánh|gb|tb))",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    public static String detectBrand(Product product) {
        if (product == null || product.getName() == null) return "Chính hãng FlareHub";
        String haystack = (product.getName() + " " + (product.getDescription() != null ? product.getDescription() : ""))
                .toLowerCase(Locale.ROOT);
        if (haystack.contains("macbook") || haystack.contains("iphone") || haystack.contains("ipad")
                || haystack.contains("airpods") || haystack.contains("homepod")) {
            return "Apple";
        }
        for (String b : KNOWN_BRANDS) {
            if (haystack.contains(b.toLowerCase(Locale.ROOT))) {
                return b;
            }
        }
        return "Chính hãng FlareHub";
    }

    public static Map<String, String> extractProductSpecs(Product product) {
        Map<String, String> specs = new LinkedHashMap<>();
        if (product == null) return specs;

        specs.put("Thương hiệu", detectBrand(product));
        specs.put("Danh mục", product.getCategory() != null ? product.getCategory().getCategoryName() : "Điện máy & Gia dụng");

        // Kích thước / dung tích từ biến thể hoặc tên sản phẩm
        List<String> sizes = product.getUniqueSizes();
        if (sizes != null && !sizes.isEmpty()) {
            specs.put("Phiên bản / Dung tích", String.join(", ", sizes));
        } else {
            String text = (product.getName() != null ? product.getName() : "") + " "
                    + (product.getDescription() != null ? product.getDescription() : "");
            Matcher m = CAPACITY_OR_SIZE_PATTERN.matcher(text);
            Set<String> found = new LinkedHashSet<>();
            while (m.find() && found.size() < 3) {
                found.add(m.group(1).trim());
            }
            specs.put("Phiên bản / Dung tích", found.isEmpty() ? "Tiêu chuẩn chính hãng" : String.join(" · ", found));
        }

        // Màu sắc
        List<String> colors = product.getUniqueColors();
        if (colors != null && !colors.isEmpty()) {
            specs.put("Màu sắc có sẵn", String.join(", ", colors));
        }

        // Công nghệ nổi bật trích xuất từ tên & mô tả
        String hay = ((product.getName() != null ? product.getName() : "") + " "
                + (product.getDescription() != null ? product.getDescription() : "")).toLowerCase(Locale.ROOT);
        List<String> techTags = new ArrayList<>();
        if (hay.contains("inverter")) techTags.add("Inverter tiết kiệm điện");
        if (hay.contains("oled")) techTags.add("Màn hình OLED tự phát sáng");
        else if (hay.contains("qled") || hay.contains("mini led")) techTags.add("Màn hình QLED / Mini LED");
        else if (hay.contains("4k") || hay.contains("uhd")) techTags.add("Độ phân giải 4K UHD");
        if (hay.contains("ai dd") || hay.contains("ai ")) techTags.add("Cảm biến thông minh AI");
        if (hay.contains("heat pump") || hay.contains("bơm nhiệt")) techTags.add("Sấy bơm nhiệt Heat Pump");
        if (hay.contains("hepa")) techTags.add("Màng lọc bụi mịn HEPA");
        if (hay.contains("ro")) techTags.add("Công nghệ lọc thẩm thấu ngược RO");
        if (hay.contains("cao tần") || hay.contains("ih")) techTags.add("Gia nhiệt cao tần IH");
        if (hay.contains("wi-fi") || hay.contains("wifi") || hay.contains("smart") || hay.contains("thông minh")) {
            techTags.add("Điều khiển thông minh qua App");
        }
        specs.put("Công nghệ nổi bật", techTags.isEmpty() ? "Tiết kiệm điện · Vận hành êm ái" : String.join(" · ", techTags));

        BigDecimal minP = product.getMinPrice() != null ? product.getMinPrice() : BigDecimal.ZERO;
        BigDecimal monthly = minP.divide(BigDecimal.valueOf(12), 0, RoundingMode.HALF_UP);
        NumberFormat vnFmt = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
        specs.put("Trả góp 0%", "Chỉ từ " + vnFmt.format(monthly) + " ₫/tháng (kỳ hạn 12 tháng)");
        specs.put("Bảo hành điện tử", "24 tháng chính hãng tại nhà");
        specs.put("Đổi trả", "1 đổi 1 trong 30 ngày nếu lỗi NSX");
        int stockVal = product.getStock() != null ? product.getStock() : 0;
        specs.put("Tình trạng kho", stockVal > 0 ? ("Còn hàng (" + stockVal + " chiếc)") : "Tạm hết hàng");

        return specs;
    }

    /**
     * Endpoint nhẹ giúp trang Sản phẩm & Chi tiết sản phẩm tự đồng bộ khi Admin thêm/sửa sản phẩm, biến thể, giá hoặc tồn kho.
     */
    @GetMapping("/live-signature")
    @ResponseBody
    public Map<String, Object> liveCatalogSignature(@RequestParam(required = false) Integer productId) {
        Map<String, Object> res = new HashMap<>();
        StringBuilder sb = new StringBuilder();
        if (productId != null) {
            try {
                Product p = productService.getById(productId);
                sb.append(p.getProductID()).append('|')
                        .append(p.getName()).append('|')
                        .append(p.getPrice()).append('|')
                        .append(p.getStock()).append('|')
                        .append(p.getIsActive()).append('|')
                        .append(p.getImageURL()).append('|');
                if (p.getVariants() != null) {
                    for (ProductVariant v : p.getVariants()) {
                        sb.append(v.getVariantID()).append(':')
                                .append(v.getVariantName()).append(':')
                                .append(v.getPrice()).append(':')
                                .append(v.getStock()).append(':')
                                .append(v.getColorHex()).append(':')
                                .append(v.getImageURL()).append(';');
                    }
                }
                if (flashSaleRepository != null) {
                    for (FlashSale fs : flashSaleRepository.findByProduct_ProductIDAndActiveTrue(productId)) {
                        sb.append("|fs:").append(fs.getFlashSaleID()).append(':').append(fs.getSalePrice()).append(':').append(fs.getSoldSlots());
                    }
                }
                if (productQuestionRepository != null) {
                    for (ProductQuestion pq : productQuestionRepository.findByProduct_ProductIDOrderByCreatedAtDesc(productId)) {
                        sb.append("|q:").append(pq.getQuestionID()).append(':').append(pq.getAnswerText() != null ? pq.getAnswerText().hashCode() : 0);
                    }
                }
            } catch (Exception e) {
                sb.append("missing:").append(productId);
            }
        } else {
            List<Product> active = productService.getAll().stream()
                    .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                    .toList();
            int catCount = categoryService.getAll().size();
            sb.append("cats:").append(catCount).append("|n:").append(active.size()).append('|');
            for (Product p : active) {
                sb.append(p.getProductID()).append(':')
                        .append(p.getPrice()).append(':')
                        .append(p.getStock()).append(':')
                        .append(p.getName() != null ? p.getName().hashCode() : 0).append(':')
                        .append(p.getImageURL() != null ? p.getImageURL().hashCode() : 0).append(';');
            }
            if (flashSaleRepository != null) {
                for (FlashSale fs : flashSaleRepository.findByActiveTrueOrderByEndTimeAsc()) {
                    sb.append("|fs:").append(fs.getFlashSaleID()).append(':').append(fs.getSalePrice()).append(':').append(fs.getSoldSlots());
                }
            }
        }
        res.put("signature", Integer.toHexString(sb.toString().hashCode()) + "-" + sb.length());
        return res;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                        @RequestParam(required = false) Integer categoryId,
                        @RequestParam(required = false) BigDecimal minPrice,
                        @RequestParam(required = false) BigDecimal maxPrice,
                        @RequestParam(required = false) String brand,
                        @RequestParam(required = false, defaultValue = "default") String sort,
                        @RequestParam(defaultValue = "1") int page,
                        @RequestParam(defaultValue = "12") int size,
                        Model model) {

        List<Product> filteredBase = productService.filter(keyword, categoryId, minPrice, maxPrice);

        // Danh sách thương hiệu hiện có trong danh mục/kết quả để hiển thị pill lọc nhanh
        Set<String> availableBrandSet = new LinkedHashSet<>();
        List<Product> brandSource = categoryId != null
                ? productService.filter(null, categoryId, null, null)
                : productService.getAll();
        for (Product p : brandSource) {
            if (Boolean.FALSE.equals(p.getIsActive())) continue;
            String detected = detectBrand(p);
            if (!"Chính hãng FlareHub".equals(detected)) {
                availableBrandSet.add(detected);
            }
        }

        String cleanBrand = brand != null ? brand.trim() : "";
        List<Product> allProducts = new ArrayList<>(filteredBase);
        if (!cleanBrand.isEmpty()) {
            String lowerBrand = cleanBrand.toLowerCase(Locale.ROOT);
            allProducts = new ArrayList<>(allProducts.stream()
                    .filter(p -> {
                        String n = p.getName() != null ? p.getName().toLowerCase(Locale.ROOT) : "";
                        String d = p.getDescription() != null ? p.getDescription().toLowerCase(Locale.ROOT) : "";
                        return n.contains(lowerBrand) || d.contains(lowerBrand);
                    })
                    .toList());
        }

        String cleanSort = sort != null ? sort.trim().toLowerCase(Locale.ROOT) : "default";
        switch (cleanSort) {
            case "price_asc" -> allProducts.sort(Comparator.comparing(
                    p -> p.getMinPrice() != null ? p.getMinPrice() : BigDecimal.ZERO));
            case "price_desc" -> allProducts.sort(Comparator.comparing(
                    (Product p) -> p.getMinPrice() != null ? p.getMinPrice() : BigDecimal.ZERO).reversed());
            case "newest" -> allProducts.sort(Comparator.comparing(
                    (Product p) -> p.getProductID() != null ? p.getProductID() : 0).reversed());
            default -> {
                // giữ nguyên thứ tự mặc định
            }
        }

        PaginationUtil.PageResult<Product> pageResult = PaginationUtil.paginate(allProducts, page, size);
        List<Product> products = pageResult.content();

        model.addAttribute("products", products);
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("categories", categoryService.getAll());
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("selectedBrand", cleanBrand.isEmpty() ? null : cleanBrand);
        model.addAttribute("selectedSort", cleanSort);
        model.addAttribute("availableBrands", new ArrayList<>(availableBrandSet));        // Top bán chạy + sản phẩm có điểm đánh giá cao (chưa nằm trong top)
        List<Product> featured = new ArrayList<>(productService.getBestSellingProducts());
        Set<Integer> seen = new HashSet<>();
        featured.forEach(p -> seen.add(p.getProductID()));
        for (Product p : reviewRepository.findHighRatedProducts(
                recommendMinRating, recommendMinReviews, PageRequest.of(0, 4))) {
            if (seen.add(p.getProductID())) {
                featured.add(p);
            }
        }
        model.addAttribute("bestSellingProducts", featured);

        Map<Integer, RatingStatDTO> ratings = new HashMap<>();
        // Lấy điểm đánh giá cho cả sản phẩm nổi bật lẫn toàn bộ sản phẩm trong lưới
        Set<Integer> ratingIds = new HashSet<>();
        featured.forEach(p -> ratingIds.add(p.getProductID()));
        products.forEach(p -> ratingIds.add(p.getProductID()));
        if (!ratingIds.isEmpty()) {
            for (RatingStatDTO s : reviewRepository.findRatingStats(new ArrayList<>(ratingIds))) {
                ratings.put(s.productId(), s);
            }
        }
        model.addAttribute("ratings", ratings);

        // Nạp danh sách Flash Sale Giờ Vàng đang chạy (tự khởi tạo 4 deal mẫu thực tế nếu DB chưa có)
        List<FlashSale> runningFlashSales = loadRunningFlashSales(brandSource);
        long flashSaleEndEpochMs = runningFlashSales.stream()
                .map(FlashSale::getEndTime)
                .filter(t -> t != null && t.isAfter(LocalDateTime.now()))
                .min(Comparator.naturalOrder())
                .map(t -> t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                .orElse(0L);
        model.addAttribute("flashSales", runningFlashSales);
        model.addAttribute("flashSaleEndEpochMs", flashSaleEndEpochMs);

        // Đếm số lượng sản phẩm active theo từng danh mục cho dải chọn nhanh 14 ngành hàng
        Map<Integer, Long> categoryCounts = new HashMap<>();
        List<Product> allCatalogActive = productService.getAll();
        if (allCatalogActive != null) {
            for (Product p : allCatalogActive) {
                if (p == null || Boolean.FALSE.equals(p.getIsActive()) || p.getCategory() == null) continue;
                Integer cid = p.getCategory().getCategoryID();
                if (cid != null) {
                    categoryCounts.merge(cid, 1L, Long::sum);
                }
            }
        }
        model.addAttribute("categoryCounts", categoryCounts);

        // Nạp các Voucher công khai đang hoạt động của shop cho khu vực "Săn Voucher Độc Quyền"
        model.addAttribute("activePublicVouchers", loadActivePublicVouchers());
        return "product/list";
    }

    private List<Voucher> loadActivePublicVouchers() {
        if (voucherRepository == null) return List.of();
        try {
            LocalDateTime now = LocalDateTime.now();
            return voucherRepository.findAll().stream()
                    .filter(v -> v != null && Boolean.TRUE.equals(v.getActive()) && v.getCode() != null && !v.getCode().isBlank())
                    .filter(v -> v.getStartDate() == null || !now.isBefore(v.getStartDate()))
                    .filter(v -> v.getEndDate() == null || !now.isAfter(v.getEndDate()))
                    .filter(v -> {
                        int qty = v.getQuantity() != null ? v.getQuantity() : 0;
                        int used = v.getUsedCount() != null ? v.getUsedCount() : 0;
                        return used < qty;
                    })
                    .filter(v -> {
                        String up = v.getCode().trim().toUpperCase(Locale.ROOT);
                        return !up.startsWith("TRADEIN-") && !up.startsWith("FMEM-") && !up.startsWith("WHEEL-");
                    })
                    .limit(4)
                    .toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<FlashSale> loadRunningFlashSales(List<Product> fallbackProducts) {
        if (flashSaleRepository == null) return List.of();
        try {
            List<FlashSale> allSales = flashSaleRepository.findAllByOrderByCreatedAtDesc();
            if (allSales.isEmpty() && fallbackProducts != null && !fallbackProducts.isEmpty()) {
                List<Product> activePool = fallbackProducts.stream()
                        .filter(p -> !Boolean.FALSE.equals(p.getIsActive()) && p.getTotalVariantStock() > 0)
                        .limit(4)
                        .toList();
                int[] discounts = {15, 18, 12, 20};
                int[] soldSamples = {11, 14, 7, 16};
                for (int i = 0; i < activePool.size(); i++) {
                    FlashSale fs = new FlashSale();
                    fs.setProduct(activePool.get(i));
                    fs.setDiscountPercent(discounts[i % discounts.length]);
                    fs.setSlotLimit(20);
                    fs.setSoldSlots(soldSamples[i % soldSamples.length]);
                    fs.setStartTime(LocalDateTime.now().minusHours(1));
                    fs.setEndTime(LocalDateTime.now().plusHours(8));
                    fs.setActive(true);
                    fs.setCreatedAt(LocalDateTime.now());
                    flashSaleRepository.save(fs);
                }
            }
            return flashSaleRepository.findByActiveTrueOrderByEndTimeAsc().stream()
                    .filter(FlashSale::isCurrentlyRunning)
                    .filter(fs -> fs.getProduct() != null && !Boolean.FALSE.equals(fs.getProduct().getIsActive()))
                    .limit(4)
                    .toList();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    // SỬA: thêm tham số Authentication và tính inWishlist
    @GetMapping("/{id}")
    public String detail(@PathVariable Integer id, Authentication auth, Model model) {
        Product product = productService.getById(id);
        if (Boolean.FALSE.equals(product.getIsActive())) {
            return "redirect:/products";
        }

        ensureCustomVariantColorImages(product);
        model.addAttribute("product", product);

        boolean inWishlist = false;
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            inWishlist = userRepository.findByUsername(auth.getName())
                    .map(u -> wishlistRepository.existsByUser_UserIDAndProduct_ProductID(
                            u.getUserID(), product.getProductID()))
                    .orElse(false);
        }
        model.addAttribute("inWishlist", inWishlist);

        List<RatingStatDTO> statList = reviewRepository.findRatingStats(List.of(product.getProductID()));
        if (!statList.isEmpty()) {
            RatingStatDTO stat = statList.get(0);
            double avg = stat.avg() != null ? Math.round(stat.avg() * 10.0) / 10.0 : 0.0;
            model.addAttribute("avgRating", avg);
            model.addAttribute("reviewCount", stat.count() != null ? stat.count() : 0L);
        } else {
            model.addAttribute("avgRating", 0.0);
            model.addAttribute("reviewCount", 0L);
        }

        model.addAttribute("relatedProducts",
                productService.getRelatedProducts(
                        product.getCategory().getCategoryID(),
                        product.getProductID()));
        model.addAttribute("productSpecs", extractProductSpecs(product));
        model.addAttribute("productBrand", detectBrand(product));

        // Gợi ý Combo "Mua kèm giảm thêm 5%" (ưu tiên thiết bị bổ trợ còn hàng khác sản phẩm hiện tại)
        List<Product> comboCandidates = productService.getAll().stream()
                .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                .filter(p -> !product.getProductID().equals(p.getProductID()))
                .filter(p -> p.getTotalVariantStock() > 0)
                .sorted(Comparator
                        .comparingInt((Product p) -> (p.getCategory() != null && product.getCategory() != null
                                && !p.getCategory().getCategoryID().equals(product.getCategory().getCategoryID())) ? 0 : 1)
                        .thenComparing(p -> p.getMinPrice() != null ? p.getMinPrice() : BigDecimal.ZERO))
                .limit(3)
                .toList();
        model.addAttribute("comboProducts", comboCandidates);
        Map<Integer, Long> comboSalePrices = new LinkedHashMap<>();
        for (Product cp : comboCandidates) {
            BigDecimal mp = cp.getMinPrice() != null ? cp.getMinPrice() : (cp.getPrice() != null ? cp.getPrice() : BigDecimal.ZERO);
            long saleVal = Math.round((mp.doubleValue() * 0.95) / 1000.0) * 1000L;
            comboSalePrices.put(cp.getProductID(), Math.max(0L, saleVal));
        }
        model.addAttribute("comboSalePrices", comboSalePrices);
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            model.addAttribute("currentMember", userRepository.findByUsername(auth.getName()).orElse(null));
        }

        // Flash Sale hiện hành của sản phẩm (nếu có)
        FlashSale activeFlashSale = null;
        if (flashSaleRepository != null) {
            activeFlashSale = flashSaleRepository.findByProduct_ProductIDAndActiveTrue(product.getProductID()).stream()
                    .filter(FlashSale::isCurrentlyRunning)
                    .findFirst()
                    .orElse(null);
        }
        model.addAttribute("activeFlashSale", activeFlashSale);

        // Hỏi đáp kỹ thuật công khai (Q&A) của sản phẩm
        List<ProductQuestion> questions = (productQuestionRepository != null)
                ? productQuestionRepository.findByProduct_ProductIDOrderByCreatedAtDesc(product.getProductID())
                : List.of();
        boolean isStaffOrAdmin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_STAFF".equals(a.getAuthority()));
        model.addAttribute("productQuestions", questions);
        model.addAttribute("isStaffOrAdmin", isStaffOrAdmin);

        return "product/detail";
    }

    /**
     * Khách hàng đặt câu hỏi kỹ thuật công khai (Q&A) ngay dưới trang chi tiết sản phẩm.
     */
    @PostMapping("/{id}/questions")
    public String askProductQuestion(@PathVariable Integer id,
                                     @RequestParam(required = false) String askerName,
                                     @RequestParam String questionText,
                                     Authentication auth,
                                     RedirectAttributes ra) {
        if (productQuestionRepository == null) {
            return "redirect:/products/" + id;
        }
        String cleanQ = questionText != null ? questionText.trim() : "";
        if (cleanQ.length() < 4) {
            ra.addFlashAttribute("errorMessage", "Vui lòng nhập câu hỏi tối thiểu 4 ký tự.");
            return "redirect:/products/" + id + "#productQaSection";
        }
        Product product = productService.getById(id);
        User currentUser = null;
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            currentUser = userRepository.findByUsername(auth.getName()).orElse(null);
        }
        String name = (askerName != null && !askerName.trim().isEmpty())
                ? askerName.trim()
                : (currentUser != null && currentUser.getFullName() != null && !currentUser.getFullName().isBlank()
                ? currentUser.getFullName()
                : (currentUser != null ? currentUser.getUsername() : "Khách hàng quan tâm"));

        ProductQuestion pq = new ProductQuestion();
        pq.setProduct(product);
        pq.setUser(currentUser);
        pq.setAskerName(name.length() > 110 ? name.substring(0, 110) : name);
        pq.setQuestionText(cleanQ.length() > 580 ? cleanQ.substring(0, 580) : cleanQ);
        pq.setCreatedAt(LocalDateTime.now());
        productQuestionRepository.save(pq);

        ra.addFlashAttribute("successMessage", "Đã gửi câu hỏi về sản phẩm! Kỹ thuật viên FlareHub sẽ phản hồi sớm nhất.");
        return "redirect:/products/" + id + "#productQaSection";
    }

    /**
     * Admin / Nhân viên phản hồi trực tiếp câu hỏi Q&A ngay dưới trang chi tiết sản phẩm.
     */
    @PostMapping("/{id}/questions/{questionId}/answer")
    public String answerProductQuestion(@PathVariable Integer id,
                                        @PathVariable Integer questionId,
                                        @RequestParam String answerText,
                                        Authentication auth,
                                        RedirectAttributes ra) {
        boolean isStaffOrAdmin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_STAFF".equals(a.getAuthority()));
        if (!isStaffOrAdmin || productQuestionRepository == null) {
            return "redirect:/products/" + id + "#productQaSection";
        }
        String cleanAns = answerText != null ? answerText.trim() : "";
        if (cleanAns.isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Nội dung câu trả lời không được để trống.");
            return "redirect:/products/" + id + "#productQaSection";
        }
        ProductQuestion pq = productQuestionRepository.findById(questionId).orElse(null);
        if (pq != null) {
            User actor = userRepository.findByUsername(auth.getName()).orElse(null);
            String actorLabel = (actor != null && actor.getFullName() != null && !actor.getFullName().isBlank())
                    ? actor.getFullName() : auth.getName();
            pq.setAnswerText(cleanAns.length() > 980 ? cleanAns.substring(0, 980) : cleanAns);
            pq.setAnsweredBy(actorLabel + " · FlareHub");
            pq.setAnsweredAt(LocalDateTime.now());
            productQuestionRepository.save(pq);
            ra.addFlashAttribute("successMessage", "Đã đăng câu trả lời tư vấn cho khách hàng!");
        }
        return "redirect:/products/" + id + "#productQaSection";
    }

    /**
     * Trang So sánh thông số 2–3 sản phẩm điện máy cạnh nhau (giống Điện Máy Xanh / CellphoneS).
     */
    @GetMapping("/compare")
    public String compare(@RequestParam(required = false) String ids, Model model) {
        List<Product> compareProducts = new ArrayList<>();
        Set<Integer> uniqueIds = new LinkedHashSet<>();

        if (ids != null && !ids.isBlank()) {
            for (String token : ids.split(",")) {
                if (uniqueIds.size() >= 3) break;
                try {
                    Integer pid = Integer.valueOf(token.trim());
                    if (uniqueIds.add(pid)) {
                        Product p = productService.getById(pid);
                        if (p != null && !Boolean.FALSE.equals(p.getIsActive())) {
                            compareProducts.add(p);
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        }

        Map<Integer, Map<String, String>> compareSpecs = new LinkedHashMap<>();
        List<String> specKeys = List.of(
                "Thương hiệu",
                "Danh mục",
                "Phiên bản / Dung tích",
                "Màu sắc có sẵn",
                "Công nghệ nổi bật",
                "Trả góp 0%",
                "Bảo hành điện tử",
                "Đổi trả",
                "Tình trạng kho"
        );
        for (Product p : compareProducts) {
            compareSpecs.put(p.getProductID(), extractProductSpecs(p));
        }

        Map<Integer, RatingStatDTO> compareRatings = new HashMap<>();
        if (!compareProducts.isEmpty() && reviewRepository != null) {
            List<Integer> pids = compareProducts.stream().map(Product::getProductID).toList();
            for (RatingStatDTO stat : reviewRepository.findRatingStats(pids)) {
                compareRatings.put(stat.productId(), stat);
            }
        }

        Integer lowestPriceId = null;
        if (compareProducts.size() >= 2) {
            lowestPriceId = compareProducts.stream()
                    .filter(p -> p.getMinPrice() != null)
                    .min(Comparator.comparing(Product::getMinPrice))
                    .map(Product::getProductID)
                    .orElse(null);
        }

        List<Product> catalogOptions = productService.getAll().stream()
                .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                .filter(p -> !uniqueIds.contains(p.getProductID()))
                .toList();

        model.addAttribute("compareProducts", compareProducts);
        model.addAttribute("compareSpecs", compareSpecs);
        model.addAttribute("specKeys", specKeys);
        model.addAttribute("compareRatings", compareRatings);
        model.addAttribute("lowestPriceId", lowestPriceId);
        model.addAttribute("catalogOptions", catalogOptions);
        model.addAttribute("currentIdsParam", compareProducts.stream()
                .map(p -> String.valueOf(p.getProductID()))
                .reduce((a, b) -> a + "," + b)
                .orElse(""));
        return "product/compare";
    }

    /**
     * API tìm kiếm nhanh sản phẩm theo mã #ID hoặc từ khóa (có/không dấu tiếng Việt)
     * phục vụ ô chọn sản phẩm dạng gợi ý tức thì (Thu cũ đổi mới, Flash Sale, So sánh...).
     */
    @GetMapping("/quick-search")
    @ResponseBody
    public Map<String, Object> quickSearchProducts(@RequestParam(required = false) String q,
                                                   @RequestParam(defaultValue = "12") int limit,
                                                   @RequestParam(required = false) String excludeIds) {
        int safeLimit = Math.max(1, Math.min(25, limit));
        Set<Integer> excluded = new HashSet<>();
        if (excludeIds != null && !excludeIds.isBlank()) {
            for (String tk : excludeIds.split(",")) {
                try {
                    excluded.add(Integer.valueOf(tk.trim()));
                } catch (Exception ignored) {
                }
            }
        }

        String normQ = normalizeSearchVi(q);
        String cleanId = normQ.startsWith("#") ? normQ.substring(1).trim() : normQ;
        String[] tokens = normQ.isEmpty() ? new String[0] : normQ.split(" ");

        record ScoredProduct(Product product, int priority) {}
        List<ScoredProduct> matched = new ArrayList<>();
        for (Product p : productService.getAll()) {
            if (Boolean.FALSE.equals(p.getIsActive())) continue;
            if (excluded.contains(p.getProductID())) continue;

            if (tokens.length == 0) {
                matched.add(new ScoredProduct(p, 2));
                continue;
            }
            String idStr = String.valueOf(p.getProductID());
            if (!cleanId.isEmpty() && idStr.equals(cleanId)) {
                matched.add(new ScoredProduct(p, 0));
                continue;
            }
            StringBuilder hay = new StringBuilder();
            hay.append('#').append(idStr).append(' ').append(idStr).append(' ');
            if (p.getName() != null) hay.append(normalizeSearchVi(p.getName())).append(' ');
            if (p.getCategory() != null && p.getCategory().getCategoryName() != null) {
                hay.append(normalizeSearchVi(p.getCategory().getCategoryName())).append(' ');
            }
            if (p.getVariants() != null) {
                for (ProductVariant v : p.getVariants()) {
                    if (v.getVariantName() != null) hay.append(normalizeSearchVi(v.getVariantName())).append(' ');
                    if (v.getSku() != null) hay.append(normalizeSearchVi(v.getSku())).append(' ');
                }
            }
            String hayStr = hay.toString();
            boolean allMatch = true;
            for (String tk : tokens) {
                if (tk.isEmpty()) continue;
                String tkClean = tk.startsWith("#") ? tk.substring(1) : tk;
                if (!hayStr.contains(tk) && (tkClean.isEmpty() || !hayStr.contains(tkClean))) {
                    allMatch = false;
                    break;
                }
            }
            if (allMatch) {
                int prio = (p.getName() != null && normalizeSearchVi(p.getName()).startsWith(normQ)) ? 1 : 2;
                matched.add(new ScoredProduct(p, prio));
            }
        }

        matched.sort(Comparator.comparingInt(ScoredProduct::priority)
                .thenComparing(sp -> sp.product().getProductID()));

        List<Map<String, Object>> items = new ArrayList<>();
        int take = Math.min(safeLimit, matched.size());
        for (int i = 0; i < take; i++) {
            Product p = matched.get(i).product();
            BigDecimal displayPrice = p.getMinPrice() != null ? p.getMinPrice()
                    : (p.getPrice() != null ? p.getPrice() : BigDecimal.ZERO);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getProductID());
            m.put("name", p.getName());
            m.put("categoryName", p.getCategory() != null ? p.getCategory().getCategoryName() : "Điện máy");
            m.put("price", displayPrice.longValue());
            m.put("imageURL", p.getImageURL() != null ? p.getImageURL() : "");
            m.put("stock", p.getTotalVariantStock());
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("total", matched.size());
        resp.put("items", items);
        return resp;
    }

    private String normalizeSearchVi(String s) {
        if (s == null) return "";
        String lower = s.toLowerCase(Locale.ROOT).replace('đ', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * Tự động sinh ảnh studio chuyển màu cho các biến thể Admin thêm trước đó nếu ảnh biến thể vẫn trùng ảnh gốc
     * trong khi màu sắc khác với biến thể mặc định.
     */
    private void ensureCustomVariantColorImages(Product product) {
        if (product == null || product.getVariants() == null || product.getVariants().isEmpty()
                || product.getImageURL() == null || product.getImageURL().isBlank()
                || variantImageColorizerService == null) {
            return;
        }
        ProductVariant defaultVariant = product.getVariants().stream()
                .filter(v -> Boolean.TRUE.equals(v.getIsDefault()))
                .findFirst()
                .orElse(product.getVariants().get(0));
        String defaultHex = defaultVariant.getColorHex();
        String defaultColor = defaultVariant.getAttributeColor();

        for (ProductVariant v : product.getVariants()) {
            boolean needsAutoTint = v.getImageURL() == null || v.getImageURL().isBlank()
                    || v.getImageURL().equals(product.getImageURL())
                    || variantImageColorizerService.isLegacyV1Generated(v.getImageURL());
            if (!needsAutoTint) continue;
            if (!variantImageColorizerService.isDistinctColor(v.getColorHex(), v.getAttributeColor(), defaultHex, defaultColor)) {
                continue;
            }
            String label = (v.getAttributeColor() != null && !v.getAttributeColor().isBlank())
                    ? v.getAttributeColor() : v.getVariantName();
            String tinted = variantImageColorizerService.generateTintedVariantImage(
                    product.getImageURL(), product.getProductID(), v.getColorHex(), label);
            if (tinted != null && !tinted.equals(v.getImageURL())) {
                v.setImageURL(tinted);
                if (productVariantRepository != null) {
                    productVariantRepository.save(v);
                }
            }
        }
    }

}