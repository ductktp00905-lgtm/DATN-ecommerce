package com.example.DATN.controller.admin;

import com.example.DATN.dto.BestSellerStockDTO;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.service.CategoryService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Controller
@RequestMapping("/admin/inventory")
public class AdminInventoryController {

    public record RestockItem(
            Integer productId,
            Integer variantId,
            String productName,
            String categoryName,
            String variantName,
            String sku,
            int currentStock,
            int totalProductStock,
            int suggestedQty
    ) {}

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private CategoryService categoryService;

    private int effectiveStock(Product p) {
        if (p == null) return 0;
        return p.getTotalVariantStock();
    }

    private BigDecimal effectiveValue(Product p) {
        if (p == null) return BigDecimal.ZERO;
        if (p.getVariants() != null && !p.getVariants().isEmpty()) {
            return p.getVariants().stream()
                    .map(v -> (v.getPrice() != null ? v.getPrice() : BigDecimal.ZERO)
                            .multiply(BigDecimal.valueOf(v.getStock() != null ? Math.max(0, v.getStock()) : 0)))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        BigDecimal price = p.getPrice() != null ? p.getPrice() : BigDecimal.ZERO;
        int stock = p.getStock() != null ? Math.max(0, p.getStock()) : 0;
        return price.multiply(BigDecimal.valueOf(stock));
    }

    private List<RestockItem> buildRestockCandidates(List<Product> products, int threshold) {
        List<RestockItem> items = new ArrayList<>();
        for (Product p : products) {
            if (Boolean.FALSE.equals(p.getIsActive())) continue;
            String catName = p.getCategory() != null ? p.getCategory().getCategoryName() : "Chưa phân loại";
            int totalStock = effectiveStock(p);

            if (p.getVariants() != null && !p.getVariants().isEmpty()) {
                for (ProductVariant v : p.getVariants()) {
                    int vStock = v.getStock() != null ? v.getStock() : 0;
                    if (vStock <= threshold) {
                        int suggested = Math.max(10, threshold * 2 - vStock);
                        items.add(new RestockItem(
                                p.getProductID(),
                                v.getVariantID(),
                                p.getName(),
                                catName,
                                v.getVariantName(),
                                v.getSku(),
                                vStock,
                                totalStock,
                                suggested
                        ));
                    }
                }
            } else if (totalStock <= threshold) {
                int suggested = Math.max(10, threshold * 2 - totalStock);
                items.add(new RestockItem(
                        p.getProductID(),
                        null,
                        p.getName(),
                        catName,
                        null,
                        null,
                        totalStock,
                        totalStock,
                        suggested
                ));
            }
        }
        items.sort(Comparator.comparingInt(RestockItem::currentStock)
                .thenComparingInt(RestockItem::totalProductStock)
                .thenComparing(RestockItem::productId, Comparator.nullsLast(Integer::compareTo)));
        return items;
    }

    @GetMapping
    public String inventory(@RequestParam(required = false) Integer categoryId,
                            @RequestParam(defaultValue = "all") String status,
                            @RequestParam(defaultValue = "5") Integer threshold,
                            @RequestParam(required = false) String keyword,
                            @RequestParam(required = false) Integer highlightId,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "10") int size,
                            @RequestParam(defaultValue = "1") int bestPage,
                            @RequestParam(defaultValue = "5") int bestSize,
                            Model model) {

        int safeThreshold = (threshold != null && threshold >= 1) ? Math.min(threshold, 500) : 5;

        // Số liệu tổng quan (trên toàn bộ sản phẩm đang hoạt động)
        List<Product> all = productRepository.findAll();
        long outCount = all.stream().filter(p -> !Boolean.FALSE.equals(p.getIsActive()) && effectiveStock(p) <= 0).count();
        long lowCount = all.stream().filter(p -> !Boolean.FALSE.equals(p.getIsActive())
                && effectiveStock(p) > 0 && effectiveStock(p) <= safeThreshold).count();
        long totalUnits = all.stream().mapToLong(this::effectiveStock).sum();
        BigDecimal totalValue = all.stream()
                .map(this::effectiveValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Tự động kiểm tra & lọc danh sách sản phẩm / biến thể sắp hết hoặc hết hàng cần nhập kho
        List<RestockItem> restockItems = buildRestockCandidates(all, safeThreshold);
        long restockOutCount = restockItems.stream().filter(r -> r.currentStock() <= 0).count();
        long restockLowCount = restockItems.stream().filter(r -> r.currentStock() > 0).count();

        // Bảng tồn kho chi tiết (lọc theo loại + trạng thái + từ khóa)
        // Nếu vừa nhập kho / sửa tồn 1 sản phẩm (highlightId), luôn ghim sản phẩm đó lên đầu bảng để dễ kiểm tra ngay
        String kw = keyword != null ? keyword.trim().toLowerCase() : "";
        String cleanId = kw.startsWith("#") ? kw.substring(1).trim() : kw;
        List<Product> filtered = new ArrayList<>(productRepository.findForInventory(categoryId).stream()
                .filter(p -> {
                    if (highlightId != null && highlightId.equals(p.getProductID())) {
                        return true;
                    }
                    int s = effectiveStock(p);
                    if ("out".equals(status)) return s <= 0;
                    if ("low".equals(status)) return s > 0 && s <= safeThreshold;
                    return true;
                })
                .filter(p -> kw.isEmpty()
                        || (highlightId != null && highlightId.equals(p.getProductID()))
                        || String.valueOf(p.getProductID()).equals(cleanId)
                        || (p.getName() != null && p.getName().toLowerCase().contains(kw)))
                .sorted(Comparator.comparingInt(this::effectiveStock))
                .toList());

        if (highlightId != null) {
            Product highlighted = null;
            for (int i = 0; i < filtered.size(); i++) {
                if (highlightId.equals(filtered.get(i).getProductID())) {
                    highlighted = filtered.remove(i);
                    break;
                }
            }
            if (highlighted == null) {
                highlighted = all.stream()
                        .filter(p -> highlightId.equals(p.getProductID()))
                        .findFirst()
                        .orElse(null);
            }
            if (highlighted != null) {
                filtered.add(0, highlighted);
            }
        }

        PaginationUtil.PageResult<Product> pageResult = PaginationUtil.paginate(filtered, page, size);
        PaginationUtil.PageResult<BestSellerStockDTO> bestSellerPageResult = PaginationUtil.paginate(
                productRepository.findAllBestSellerStock(), bestPage, bestSize);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("highlightId", highlightId);
        model.addAttribute("productCount", all.size());
        model.addAttribute("outCount", outCount);
        model.addAttribute("lowCount", lowCount);
        model.addAttribute("totalUnits", totalUnits);
        model.addAttribute("totalValue", totalValue);
        model.addAttribute("restockItems", restockItems);
        model.addAttribute("restockCount", restockItems.size());
        model.addAttribute("restockOutCount", restockOutCount);
        model.addAttribute("restockLowCount", restockLowCount);
        model.addAttribute("products", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("bestSellers", bestSellerPageResult.content());
        model.addAttribute("bestSellerPageResult", bestSellerPageResult);
        model.addAttribute("categories", categoryService.getAll());
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("status", status);
        model.addAttribute("threshold", safeThreshold);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        return "admin/inventory";
    }

    @PostMapping("/restock")
    @Transactional
    public String restock(@RequestParam Integer productId,
                          @RequestParam(required = false) Integer variantId,
                          @RequestParam(required = false) Integer addQuantity,
                          @RequestParam(required = false) Integer quantity,
                          @RequestParam(required = false, defaultValue = "5") Integer threshold,
                          RedirectAttributes ra) {
        Integer qty = addQuantity != null ? addQuantity : quantity;
        if (qty == null || qty <= 0 || qty > 100000) {
            ra.addFlashAttribute("errorMessage", "Số lượng nhập kho phải lớn hơn 0 (tối đa 100.000).");
            return "redirect:/admin/inventory?threshold=" + threshold;
        }
        addQuantity = qty;
        Product product = productRepository.findById(productId).orElse(null);
        if (product == null) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy sản phẩm #" + productId);
            return "redirect:/admin/inventory?threshold=" + threshold;
        }

        if (product.getVariants() != null && !product.getVariants().isEmpty()) {
            ProductVariant target = null;
            if (variantId != null) {
                target = product.getVariants().stream()
                        .filter(v -> variantId.equals(v.getVariantID()))
                        .findFirst()
                        .orElse(null);
            }
            if (target == null) {
                target = product.getVariants().stream()
                        .min(Comparator.comparingInt(v -> v.getStock() != null ? v.getStock() : 0))
                        .orElse(product.getVariants().get(0));
            }
            int current = target.getStock() != null ? target.getStock() : 0;
            int updatedVarStock = current + addQuantity;
            target.setStock(updatedVarStock);
            productVariantRepository.save(target);
            product.setStock(product.getTotalVariantStock());
            productRepository.save(product);

            ra.addFlashAttribute("successMessage",
                    "Đã nhập thêm +" + addQuantity + " chiếc cho sản phẩm #" + product.getProductID()
                            + " — \"" + product.getName() + "\" (" + target.getVariantName() + "): "
                            + current + " → " + updatedVarStock + " chiếc (Tổng tồn SP #"
                            + product.getProductID() + ": " + product.getStock() + " chiếc).");
            ra.addFlashAttribute("updatedSummary",
                    "Vừa nhập thêm +" + addQuantity + " (" + target.getVariantName() + ": " + current + " → " + updatedVarStock + ")");
        } else {
            int current = product.getStock() != null ? product.getStock() : 0;
            int updatedStock = current + addQuantity;
            product.setStock(updatedStock);
            productRepository.save(product);

            ra.addFlashAttribute("successMessage",
                    "Đã nhập thêm +" + addQuantity + " chiếc cho sản phẩm #" + product.getProductID()
                            + " — \"" + product.getName() + "\": " + current + " → " + updatedStock + " chiếc.");
            ra.addFlashAttribute("updatedSummary",
                    "Vừa nhập thêm +" + addQuantity + " (" + current + " → " + updatedStock + " chiếc)");
        }
        return "redirect:/admin/inventory?threshold=" + threshold + "&highlightId=" + product.getProductID();
    }

    @PostMapping("/adjust")
    @Transactional
    public String adjustStock(@RequestParam Integer productId,
                              @RequestParam(required = false) Integer variantId,
                              @RequestParam(required = false) Integer newQuantity,
                              @RequestParam(required = false) Integer quantity,
                              @RequestParam(required = false, defaultValue = "5") Integer threshold,
                              RedirectAttributes ra) {
        Integer qty = newQuantity != null ? newQuantity : quantity;
        if (qty == null || qty < 0 || qty > 100000) {
            ra.addFlashAttribute("errorMessage", "Số lượng tồn kho cập nhật phải từ 0 đến 100.000.");
            return "redirect:/admin/inventory?threshold=" + threshold;
        }
        newQuantity = qty;
        Product product = productRepository.findById(productId).orElse(null);
        if (product == null) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy sản phẩm #" + productId);
            return "redirect:/admin/inventory?threshold=" + threshold;
        }

        if (product.getVariants() != null && !product.getVariants().isEmpty()) {
            ProductVariant target = null;
            if (variantId != null) {
                target = product.getVariants().stream()
                        .filter(v -> variantId.equals(v.getVariantID()))
                        .findFirst()
                        .orElse(null);
            }
            if (target == null) {
                target = product.getVariants().get(0);
            }
            int oldStock = target.getStock() != null ? target.getStock() : 0;
            target.setStock(newQuantity);
            productVariantRepository.save(target);
            product.setStock(product.getTotalVariantStock());
            productRepository.save(product);

            ra.addFlashAttribute("successMessage",
                    "Đã sửa tồn kho sản phẩm #" + product.getProductID() + " — \"" + product.getName()
                            + "\" (" + target.getVariantName() + "): " + oldStock + " → " + target.getStock()
                            + " chiếc (Tổng tồn SP #" + product.getProductID() + ": " + product.getStock() + " chiếc).");
            ra.addFlashAttribute("updatedSummary",
                    "Vừa sửa tồn (" + target.getVariantName() + ": " + oldStock + " → " + target.getStock() + ")");
        } else {
            int oldStock = product.getStock() != null ? product.getStock() : 0;
            product.setStock(newQuantity);
            productRepository.save(product);

            ra.addFlashAttribute("successMessage",
                    "Đã sửa tồn kho sản phẩm #" + product.getProductID() + " — \"" + product.getName()
                            + "\": " + oldStock + " → " + product.getStock() + " chiếc.");
            ra.addFlashAttribute("updatedSummary",
                    "Vừa sửa tồn (" + oldStock + " → " + product.getStock() + " chiếc)");
        }
        return "redirect:/admin/inventory?threshold=" + threshold + "&highlightId=" + product.getProductID();
    }
}
