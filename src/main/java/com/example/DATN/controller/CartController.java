package com.example.DATN.controller;

import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.entity.FlashSale;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.repository.FlashSaleRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.service.ProductService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/cart")
public class CartController {

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductVariantRepository variantRepository;

    @Autowired(required = false)
    private FlashSaleRepository flashSaleRepository;

    private Cart getCart(HttpSession session) {
        Cart cart = (Cart) session.getAttribute("cart");
        if (cart == null) {
            cart = new Cart();
            session.setAttribute("cart", cart);
        }
        return cart;
    }

    @GetMapping
    public String viewCart(HttpSession session, Model model) {
        model.addAttribute("cart", getCart(session));
        return "cart/cart";
    }

    private String tryAddToCart(Integer productId, Integer variantId, Integer quantity,
                                String selectedVariantLabel, String selectedVariantImage,
                                HttpSession session) {
        if (quantity == null || quantity < 1) {
            return "Số lượng phải lớn hơn 0";
        }
        Product product = productService.getById(productId);
        if (Boolean.FALSE.equals(product.getIsActive())) {
            return "Sản phẩm '" + product.getName() + "' hiện đã ngừng kinh doanh";
        }
        Cart cart = getCart(session);

        ProductVariant variant = null;
        if (variantId != null) {
            variant = variantRepository.findById(variantId).orElse(null);
        } else if (product.getVariants() != null && !product.getVariants().isEmpty()) {
            variant = product.getVariants().stream()
                    .filter(v -> Boolean.TRUE.equals(v.getIsDefault()))
                    .findFirst()
                    .orElse(product.getVariants().get(0));
            variantId = variant.getVariantID();
        }

        String itemKey = productId + (variantId != null ? "_" + variantId : "");
        CartItem inCart = cart.getItems().get(itemKey);
        int currentInCart = (inCart == null ? 0 : inCart.getQuantity());
        int total = quantity + currentInCart;

        BigDecimal price = product.getPrice();
        String variantName = null;
        String imageUrl = product.getImageURL();
        int maxStock = product.getStock();

        if (variant != null) {
            price = variant.getPrice();
            variantName = variant.getVariantName();
            maxStock = variant.getStock();
            if (variant.getImageURL() != null && !variant.getImageURL().isBlank()) {
                imageUrl = variant.getImageURL();
            }
        }
        if (selectedVariantLabel != null && !selectedVariantLabel.trim().isEmpty()) {
            String cleanLabel = selectedVariantLabel.trim();
            variantName = cleanLabel.length() > 120 ? cleanLabel.substring(0, 120) : cleanLabel;
        }
        if (selectedVariantImage != null && selectedVariantImage.trim().startsWith("/uploads/")) {
            imageUrl = selectedVariantImage.trim();
        }

        if (total > maxStock) {
            String label = variant != null ? ("'" + product.getName() + " (" + variantName + ")'") : ("'" + product.getName() + "'");
            return label + " chỉ còn " + maxStock + " sản phẩm trong kho (trong giỏ đã có " + currentInCart + ")";
        }

        // Tự động áp dụng giá Flash Sale Giờ Vàng nếu sản phẩm đang chạy chương trình
        if (flashSaleRepository != null && price != null) {
            FlashSale runningFs = flashSaleRepository.findByProduct_ProductIDAndActiveTrue(product.getProductID())
                    .stream()
                    .filter(FlashSale::isCurrentlyRunning)
                    .findFirst()
                    .orElse(null);
            if (runningFs != null && runningFs.getDiscountPercent() != null && runningFs.getDiscountPercent() > 0) {
                int pct = Math.max(1, Math.min(80, runningFs.getDiscountPercent()));
                BigDecimal discounted = price.multiply(BigDecimal.valueOf(100 - pct))
                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                        .divide(new BigDecimal("10000"), 0, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("10000"));
                if (discounted.compareTo(BigDecimal.ZERO) > 0 && discounted.compareTo(price) < 0) {
                    price = discounted;
                    String fsTag = "⚡ Flash Sale -" + pct + "%";
                    variantName = (variantName != null && !variantName.isBlank())
                            ? (variantName + " · " + fsTag)
                            : fsTag;
                }
            }
        }

        cart.addItem(new CartItem(product.getProductID(), variantId, product.getName(),
                variantName, price, quantity, imageUrl));
        return null;
    }

    @PostMapping("/add")
    public String addToCart(@RequestParam Integer productId,
                            @RequestParam(required = false) Integer variantId,
                            @RequestParam Integer quantity,
                            @RequestParam(required = false) String selectedVariantLabel,
                            @RequestParam(required = false) String selectedVariantImage,
                            HttpSession session, RedirectAttributes ra) {
        String error = tryAddToCart(productId, variantId, quantity, selectedVariantLabel, selectedVariantImage, session);
        if (error != null) {
            ra.addFlashAttribute("cartError", error);
        }
        return "redirect:/cart";
    }

    @PostMapping("/add-ajax")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> addToCartAjax(@RequestParam Integer productId,
                                                             @RequestParam(required = false) Integer variantId,
                                                             @RequestParam Integer quantity,
                                                             @RequestParam(required = false) String selectedVariantLabel,
                                                             @RequestParam(required = false) String selectedVariantImage,
                                                             HttpSession session) {
        String error = tryAddToCart(productId, variantId, quantity, selectedVariantLabel, selectedVariantImage, session);
        if (error != null) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error
            ));
        }
        Cart cart = getCart(session);
        int cartCount = cart.getTotalItems();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "cartCount", cartCount,
                "distinctCount", cart.getItems().size(),
                "message", "Đã thêm sản phẩm vào giỏ hàng!"
        ));
    }

    /**
     * Thêm Combo "Mua kèm giảm thêm 5%" vào giỏ hàng chỉ với 1 click.
     */
    @PostMapping("/add-bundle")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> addBundleToCart(@RequestParam Integer primaryProductId,
                                                               @RequestParam(required = false) Integer primaryVariantId,
                                                               @RequestParam(defaultValue = "1") Integer primaryQuantity,
                                                               @RequestParam(required = false) List<Integer> companionIds,
                                                               HttpSession session) {
        String err = tryAddToCart(primaryProductId, primaryVariantId, primaryQuantity, null, null, session);
        if (err != null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", err));
        }

        int addedCount = 1;
        Cart cart = getCart(session);
        if (companionIds != null) {
            for (Integer cid : companionIds) {
                if (cid == null || cid.equals(primaryProductId)) continue;
                try {
                    Product comp = productService.getById(cid);
                    if (comp == null || Boolean.FALSE.equals(comp.getIsActive())) continue;
                    ProductVariant v = null;
                    Integer vId = null;
                    if (comp.getVariants() != null && !comp.getVariants().isEmpty()) {
                        v = comp.getVariants().stream()
                                .filter(pv -> pv.getStock() != null && pv.getStock() > 0)
                                .findFirst().orElse(null);
                        if (v == null) continue;
                        vId = v.getVariantID();
                    } else if (comp.getStock() == null || comp.getStock() <= 0) {
                        continue;
                    }
                    BigDecimal origPrice = (v != null && v.getPrice() != null) ? v.getPrice() : comp.getPrice();
                    BigDecimal discounted = origPrice.multiply(new BigDecimal("0.95"))
                            .divide(new BigDecimal("1000"), 0, RoundingMode.HALF_UP)
                            .multiply(new BigDecimal("1000"));
                    String vLabel = (v != null ? v.getVariantName() + " · " : "") + "Combo -5%";
                    String img = (v != null && v.getImageURL() != null && !v.getImageURL().isBlank())
                            ? v.getImageURL() : comp.getImageURL();
                    cart.addItem(new CartItem(comp.getProductID(), vId, comp.getName(), vLabel, discounted, 1, img));
                    addedCount++;
                } catch (Exception ignored) {
                }
            }
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "cartCount", cart.getTotalItems(),
                "addedCount", addedCount,
                "message", "🎉 Đã thêm Combo " + addedCount + " sản phẩm (giảm thêm 5% sản phẩm mua kèm) vào giỏ hàng!"
        ));
    }

    @PostMapping("/update")
    public String updateCart(@RequestParam(required = false) String cartKey,
                             @RequestParam(required = false) Integer productId,
                             @RequestParam Integer quantity,
                             HttpSession session, RedirectAttributes ra) {
        String key = cartKey != null ? cartKey : String.valueOf(productId);
        CartItem inCart = getCart(session).getItems().get(key);
        if (inCart != null) {
            int maxStock = 999;
            if (inCart.getVariantId() != null) {
                ProductVariant v = variantRepository.findById(inCart.getVariantId()).orElse(null);
                if (v != null) maxStock = v.getStock();
            } else {
                Product p = productService.getById(inCart.getProductId());
                if (p != null) maxStock = p.getStock();
            }

            if (quantity > maxStock) {
                ra.addFlashAttribute("cartError", "Số lượng vượt quá tồn kho hiện có (" + maxStock + ")");
                return "redirect:/cart";
            }
        }

        getCart(session).updateQuantity(key, quantity);
        return "redirect:/cart";
    }

    @PostMapping("/remove")
    public String removeFromCart(@RequestParam(required = false) String cartKey,
                                 @RequestParam(required = false) Integer productId,
                                 HttpSession session) {
        String key = cartKey != null ? cartKey : String.valueOf(productId);
        getCart(session).removeItem(key);
        return "redirect:/cart";
    }
}
