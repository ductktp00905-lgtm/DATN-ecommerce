package com.example.DATN.controller;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.UserRepository;       // SỬA: thêm import
import com.example.DATN.repository.WishlistRepository;   // SỬA: thêm import
import org.springframework.security.authentication.AnonymousAuthenticationToken; // SỬA
import org.springframework.security.core.Authentication; // SỬA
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
import java.util.List;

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

    @Value("${app.review.recommend-min-rating:4.0}")
    private double recommendMinRating;

    @Value("${app.review.recommend-min-reviews:1}")
    private long recommendMinReviews;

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
        }
        res.put("signature", Integer.toHexString(sb.toString().hashCode()) + "-" + sb.length());
        return res;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                        @RequestParam(required = false) Integer categoryId,
                        @RequestParam(required = false) BigDecimal minPrice,
                        @RequestParam(required = false) BigDecimal maxPrice,
                        @RequestParam(defaultValue = "1") int page,
                        @RequestParam(defaultValue = "12") int size,
                        Model model) {

        List<Product> allProducts = productService.filter(keyword, categoryId, minPrice, maxPrice);
        PaginationUtil.PageResult<Product> pageResult = PaginationUtil.paginate(allProducts, page, size);
        List<Product> products = pageResult.content();

        model.addAttribute("products", products);
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("categories", categoryService.getAll());
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);        // Top bán chạy + sản phẩm có điểm đánh giá cao (chưa nằm trong top)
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
        return "product/list";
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

        return "product/detail";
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