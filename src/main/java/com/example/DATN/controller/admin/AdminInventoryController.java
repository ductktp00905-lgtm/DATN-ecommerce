package com.example.DATN.controller.admin;

import com.example.DATN.dto.BestSellerStockDTO;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.StockHistory;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.StockHistoryRepository;
import com.example.DATN.service.CategoryService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    @Autowired(required = false)
    private StockHistoryRepository stockHistoryRepository;

    @Autowired
    private CategoryService categoryService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private String normalizeText(String raw) {
        if (raw == null) return "";
        String lower = raw.trim().toLowerCase(Locale.ROOT)
                .replace('đ', 'd')
                .replace('Đ', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("\\s+", " ");
    }

    private String currentActorName() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getName() != null && !auth.getName().isBlank()) {
            return auth.getName();
        }
        return "admin";
    }

    private void recordHistory(Product product,
                               ProductVariant variant,
                               String actionType,
                               int qtyChange,
                               int beforeStock,
                               int afterStock,
                               String note) {
        if (stockHistoryRepository == null || product == null) return;
        StockHistory h = new StockHistory();
        h.setProduct(product);
        if (variant != null) {
            h.setVariantId(variant.getVariantID());
            h.setVariantName(variant.getVariantName());
        }
        h.setActionType(actionType);
        h.setQuantityChange(qtyChange);
        h.setBeforeStock(beforeStock);
        h.setAfterStock(afterStock);
        h.setTotalProductStockAfter(product.getTotalVariantStock());
        h.setPerformedBy(currentActorName());
        h.setNote(note);
        h.setCreatedAt(LocalDateTime.now());
        stockHistoryRepository.save(h);
    }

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
                            @RequestParam(required = false) Integer historyProductId,
                            @RequestParam(required = false) String historyKeyword,
                            @RequestParam(required = false, defaultValue = "ALL") String historyAction,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate historyFrom,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate historyTo,
                            @RequestParam(defaultValue = "1") int historyPage,
                            @RequestParam(defaultValue = "10") int historySize,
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

        // Bảng tồn kho chi tiết (lọc theo loại + trạng thái + từ khóa không phân biệt dấu)
        // Nếu vừa nhập kho / sửa tồn 1 sản phẩm (highlightId), luôn ghim sản phẩm đó lên đầu bảng để dễ kiểm tra ngay
        String normKw = normalizeText(keyword);
        String cleanId = normKw.startsWith("#") ? normKw.substring(1).trim() : normKw;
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
                .filter(p -> {
                    if (normKw.isEmpty() || (highlightId != null && highlightId.equals(p.getProductID()))) return true;
                    String pid = String.valueOf(p.getProductID());
                    if (!cleanId.isEmpty() && cleanId.equals(pid)) return true;
                    String hay = "#" + pid + " " + pid + " " + normalizeText(p.getName());
                    for (String tok : normKw.split(" ")) {
                        if (!tok.isEmpty() && !hay.contains(tok)) return false;
                    }
                    return true;
                })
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

        // Lịch sử nhập hàng & thay đổi tồn kho (có lọc theo mã/tên sản phẩm, loại thao tác, từ ngày - đến ngày)
        List<StockHistory> rawHistory = List.of();
        if (stockHistoryRepository != null) {
            rawHistory = (historyProductId != null)
                    ? stockHistoryRepository.findByProduct_ProductIDOrderByCreatedAtDesc(historyProductId)
                    : stockHistoryRepository.findAllByOrderByCreatedAtDesc();
        }
        String normHistKw = normalizeText(historyKeyword);
        String cleanHistId = normHistKw.startsWith("#") ? normHistKw.substring(1).trim() : normHistKw;
        List<StockHistory> filteredHistory = rawHistory.stream()
                .filter(h -> {
                    if (historyProductId != null || normHistKw.isEmpty()) return true;
                    Product hp = h.getProduct();
                    String pid = (hp != null && hp.getProductID() != null) ? String.valueOf(hp.getProductID()) : "";
                    if (!cleanHistId.isEmpty() && cleanHistId.equals(pid)) return true;
                    String hay = "#" + pid + " " + pid + " "
                            + normalizeText(hp != null ? hp.getName() : "") + " "
                            + normalizeText(h.getVariantName());
                    for (String tok : normHistKw.split(" ")) {
                        if (!tok.isEmpty() && !hay.contains(tok)) return false;
                    }
                    return true;
                })
                .filter(h -> historyAction == null || "ALL".equalsIgnoreCase(historyAction)
                        || historyAction.equalsIgnoreCase(h.getActionType()))
                .filter(h -> historyFrom == null
                        || (h.getCreatedAt() != null && !h.getCreatedAt().toLocalDate().isBefore(historyFrom)))
                .filter(h -> historyTo == null
                        || (h.getCreatedAt() != null && !h.getCreatedAt().toLocalDate().isAfter(historyTo)))
                .toList();
        PaginationUtil.PageResult<StockHistory> historyPageResult = PaginationUtil.paginate(filteredHistory, historyPage, historySize);

        String historySearchDisplay = historyKeyword != null ? historyKeyword.trim() : "";
        if (historyProductId != null && historySearchDisplay.isEmpty()) {
            historySearchDisplay = all.stream()
                    .filter(p -> historyProductId.equals(p.getProductID()))
                    .findFirst()
                    .map(p -> "#" + p.getProductID() + " - " + p.getName())
                    .orElse("#" + historyProductId);
        }

        List<Map<String, Object>> historyProductOptions = all.stream()
                .sorted(Comparator.comparing(Product::getProductID, Comparator.nullsLast(Integer::compareTo)))
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", p.getProductID());
                    m.put("name", p.getName() != null ? p.getName() : "");
                    m.put("stock", effectiveStock(p));
                    return m;
                })
                .toList();

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("highlightId", highlightId);
        model.addAttribute("historyProductOptions", historyProductOptions);
        model.addAttribute("stockHistories", historyPageResult.content());
        model.addAttribute("historyPageResult", historyPageResult);
        model.addAttribute("historyProductId", historyProductId);
        model.addAttribute("historyKeyword", historySearchDisplay);
        model.addAttribute("historyAction", historyAction != null ? historyAction : "ALL");
        model.addAttribute("historyFrom", historyFrom);
        model.addAttribute("historyTo", historyTo);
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

            recordHistory(product, target, "RESTOCK", addQuantity, current, updatedVarStock,
                    "Nhập thêm +" + addQuantity + " chiếc cho biến thể " + target.getVariantName());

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

            recordHistory(product, null, "RESTOCK", addQuantity, current, updatedStock,
                    "Nhập thêm +" + addQuantity + " chiếc vào kho");

            ra.addFlashAttribute("successMessage",
                    "Đã nhập thêm +" + addQuantity + " chiếc cho sản phẩm #" + product.getProductID()
                            + " — \"" + product.getName() + "\": " + current + " → " + updatedStock + " chiếc.");
            ra.addFlashAttribute("updatedSummary",
                    "Vừa nhập thêm +" + addQuantity + " (" + current + " → " + updatedStock + " chiếc)");
        }
        return "redirect:/admin/inventory?threshold=" + threshold + "&highlightId=" + product.getProductID();
    }

    @PostMapping("/export")
    @Transactional
    public String exportStock(@RequestParam Integer productId,
                              @RequestParam(required = false) Integer variantId,
                              @RequestParam(required = false) Integer exportQuantity,
                              @RequestParam(required = false) Integer quantity,
                              @RequestParam(required = false, defaultValue = "5") Integer threshold,
                              RedirectAttributes ra) {
        Integer qty = exportQuantity != null ? exportQuantity : quantity;
        if (qty == null || qty <= 0 || qty > 100000) {
            ra.addFlashAttribute("errorMessage", "Số lượng xuất kho phải lớn hơn 0 (tối đa 100.000).");
            return "redirect:/admin/inventory?threshold=" + threshold;
        }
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
            if (qty > oldStock) {
                ra.addFlashAttribute("errorMessage",
                        "Không thể xuất " + qty + " chiếc cho sản phẩm #" + product.getProductID()
                                + " (" + target.getVariantName() + ") vì tồn hiện tại chỉ còn " + oldStock + " chiếc.");
                return "redirect:/admin/inventory?threshold=" + threshold + "&highlightId=" + product.getProductID();
            }
            int newStock = oldStock - qty;
            target.setStock(newStock);
            productVariantRepository.save(target);
            product.setStock(product.getTotalVariantStock());
            productRepository.save(product);

            recordHistory(product, target, "EXPORT", -qty, oldStock, newStock,
                    "Xuất kho -" + qty + " chiếc cho biến thể " + target.getVariantName());

            ra.addFlashAttribute("successMessage",
                    "Đã xuất kho -" + qty + " chiếc cho sản phẩm #" + product.getProductID()
                            + " — \"" + product.getName() + "\" (" + target.getVariantName() + "): "
                            + oldStock + " → " + newStock + " chiếc (Tổng tồn SP #"
                            + product.getProductID() + ": " + product.getStock() + " chiếc).");
            ra.addFlashAttribute("updatedSummary",
                    "Vừa xuất kho -" + qty + " (" + target.getVariantName() + ": " + oldStock + " → " + newStock + ")");
        } else {
            int oldStock = product.getStock() != null ? product.getStock() : 0;
            if (qty > oldStock) {
                ra.addFlashAttribute("errorMessage",
                        "Không thể xuất " + qty + " chiếc cho sản phẩm #" + product.getProductID()
                                + " vì tồn hiện tại chỉ còn " + oldStock + " chiếc.");
                return "redirect:/admin/inventory?threshold=" + threshold + "&highlightId=" + product.getProductID();
            }
            int newStock = oldStock - qty;
            product.setStock(newStock);
            productRepository.save(product);

            recordHistory(product, null, "EXPORT", -qty, oldStock, newStock,
                    "Xuất kho -" + qty + " chiếc");

            ra.addFlashAttribute("successMessage",
                    "Đã xuất kho -" + qty + " chiếc cho sản phẩm #" + product.getProductID()
                            + " — \"" + product.getName() + "\": " + oldStock + " → " + newStock + " chiếc.");
            ra.addFlashAttribute("updatedSummary",
                    "Vừa xuất kho -" + qty + " (" + oldStock + " → " + newStock + " chiếc)");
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

            recordHistory(product, target, "ADJUST", newQuantity - oldStock, oldStock, newQuantity,
                    "Sửa lại tồn kho biến thể " + target.getVariantName() + " (" + oldStock + " → " + newQuantity + ")");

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

            recordHistory(product, null, "ADJUST", newQuantity - oldStock, oldStock, newQuantity,
                    "Sửa lại tồn kho sản phẩm (" + oldStock + " → " + newQuantity + ")");

            ra.addFlashAttribute("successMessage",
                    "Đã sửa tồn kho sản phẩm #" + product.getProductID() + " — \"" + product.getName()
                            + "\": " + oldStock + " → " + product.getStock() + " chiếc.");
            ra.addFlashAttribute("updatedSummary",
                    "Vừa sửa tồn (" + oldStock + " → " + product.getStock() + " chiếc)");
        }
        return "redirect:/admin/inventory?threshold=" + threshold + "&highlightId=" + product.getProductID();
    }

    @GetMapping("/history/{productId}")
    @ResponseBody
    public Map<String, Object> getProductStockHistory(@PathVariable Integer productId) {
        Map<String, Object> res = new LinkedHashMap<>();
        Product product = productRepository.findById(productId).orElse(null);
        if (product == null) {
            res.put("ok", false);
            res.put("message", "Không tìm thấy sản phẩm #" + productId);
            return res;
        }
        List<StockHistory> list = stockHistoryRepository != null
                ? stockHistoryRepository.findByProduct_ProductIDOrderByCreatedAtDesc(productId)
                : List.of();

        List<Map<String, Object>> entries = new ArrayList<>();
        for (StockHistory h : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("historyId", h.getHistoryID());
            row.put("date", h.getCreatedAt() != null ? h.getCreatedAt().format(DATE_FMT) : "");
            row.put("time", h.getCreatedAt() != null ? h.getCreatedAt().format(TIME_FMT) : "");
            row.put("variantName", h.getVariantName() != null ? h.getVariantName() : "Sản phẩm chính");
            row.put("actionType", h.getActionType());
            row.put("actionLabel", h.getActionLabel());
            row.put("quantityChange", h.getQuantityChange());
            row.put("beforeStock", h.getBeforeStock());
            row.put("afterStock", h.getAfterStock());
            row.put("totalProductStockAfter", h.getTotalProductStockAfter());
            row.put("performedBy", h.getPerformedBy() != null ? h.getPerformedBy() : "Hệ thống");
            row.put("note", h.getNote() != null ? h.getNote() : "");
            entries.add(row);
        }

        res.put("ok", true);
        res.put("productId", product.getProductID());
        res.put("productName", product.getName());
        res.put("totalStock", product.getTotalVariantStock());
        res.put("entries", entries);
        return res;
    }
}
