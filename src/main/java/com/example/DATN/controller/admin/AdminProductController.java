package com.example.DATN.controller.admin;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductImage;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.repository.OrderDetailRepository;
import com.example.DATN.repository.ProductImageRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.WishlistRepository;
import com.example.DATN.service.CategoryService;
import com.example.DATN.service.FileUploadService;
import com.example.DATN.service.ProductService;
import com.example.DATN.service.VariantImageColorizerService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/admin/products")
public class AdminProductController {

    @Autowired
    private ProductService productService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private WishlistRepository wishlistRepository;

    @Autowired
    private ProductReviewRepository reviewRepository;

    @Autowired
    private OrderDetailRepository orderDetailRepository;

    @Autowired
    private FileUploadService fileUploadService;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private ProductImageRepository productImageRepository;

    @Autowired
    private VariantImageColorizerService variantImageColorizerService;

    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Integer categoryId,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @RequestParam(defaultValue = "1") int catPage,
                       @RequestParam(defaultValue = "5") int catSize,
                       Model model) {
        List<Product> products = productService.getAll();

        if (categoryId != null) {
            products = products.stream()
                    .filter(p -> p.getCategory() != null && categoryId.equals(p.getCategory().getCategoryID()))
                    .toList();
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim().toLowerCase();
            String cleanId = kw.startsWith("#") ? kw.substring(1).trim() : kw;
            products = products.stream().filter(p -> {
                if (String.valueOf(p.getProductID()).equals(cleanId)) return true;
                if (p.getName() != null && p.getName().toLowerCase().contains(kw)) return true;
                if (p.getCategory() != null && p.getCategory().getCategoryName() != null
                        && p.getCategory().getCategoryName().toLowerCase().contains(kw)) return true;
                if (p.getVariants() != null) {
                    return p.getVariants().stream().anyMatch(v ->
                            (v.getVariantName() != null && v.getVariantName().toLowerCase().contains(kw))
                                    || (v.getSku() != null && v.getSku().toLowerCase().contains(kw)));
                }
                return false;
            }).toList();
        }

        var allCategories = categoryService.getAll();
        PaginationUtil.PageResult<com.example.DATN.entity.Category> catPageResult = PaginationUtil.paginate(allCategories, catPage, catSize);
        PaginationUtil.PageResult<Product> pageResult = PaginationUtil.paginate(products, page, size);
        model.addAttribute("products", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("pagedCategories", catPageResult.content());
        model.addAttribute("catPageResult", catPageResult);
        model.addAttribute("categories", allCategories);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("categoryId", categoryId);
        return "admin/product-manage";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("product", new Product());
        model.addAttribute("categories", categoryService.getAll());
        return "admin/product-form";
    }

    @PostMapping("/new")
    @Transactional
    public String create(@ModelAttribute Product product,
                         @RequestParam Integer categoryId,
                         @RequestParam(value = "mainImageFile", required = false) MultipartFile mainImageFile,
                         @RequestParam(value = "imageFiles", required = false) List<MultipartFile> imageFiles,
                         @RequestParam(value = "variantNames", required = false) List<String> variantNames,
                         @RequestParam(value = "attributeSizes", required = false) List<String> attributeSizes,
                         @RequestParam(value = "attributeColors", required = false) List<String> attributeColors,
                         @RequestParam(value = "colorHexes", required = false) List<String> colorHexes,
                         @RequestParam(value = "variantPrices", required = false) List<BigDecimal> variantPrices,
                         @RequestParam(value = "variantStocks", required = false) List<Integer> variantStocks,
                         @RequestParam(value = "variantSkus", required = false) List<String> variantSkus,
                         RedirectAttributes ra) {

        if (product.getName() == null || product.getName().trim().isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Tên sản phẩm không được để trống");
            return "redirect:/admin/products/new";
        }

        // Tải ảnh chính từ máy nếu có
        if (mainImageFile != null && !mainImageFile.isEmpty()) {
            String uploadedUrl = fileUploadService.saveFile(mainImageFile);
            product.setImageURL(uploadedUrl);
        }

        // Tự động tính toán giá & tồn kho nếu sản phẩm có các biến thể
        if (variantPrices != null && !variantPrices.isEmpty() && variantPrices.get(0) != null) {
            BigDecimal minP = variantPrices.stream().filter(p -> p != null).min(BigDecimal::compareTo).orElse(product.getPrice());
            if (minP != null) {
                product.setPrice(minP);
            }
        }
        if (variantStocks != null && !variantStocks.isEmpty()) {
            int totalS = variantStocks.stream().filter(s -> s != null).mapToInt(Integer::intValue).sum();
            if (totalS > 0 || (product.getStock() == null || product.getStock() <= 0)) {
                product.setStock(totalS);
            }
        }

        if (product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            ra.addFlashAttribute("errorMessage", "Giá sản phẩm không hợp lệ (không được để trống hoặc âm)");
            return "redirect:/admin/products/new";
        }
        if (product.getStock() == null || product.getStock() < 0) {
            ra.addFlashAttribute("errorMessage", "Số lượng tồn kho không hợp lệ (không được để trống hoặc âm)");
            return "redirect:/admin/products/new";
        }

        product.setName(product.getName().trim());
        product.setCategory(categoryService.getById(categoryId));
        Product savedProduct = productService.create(product);

        // Lưu ảnh đại diện vào gallery
        if (savedProduct.getImageURL() != null && !savedProduct.getImageURL().isBlank()) {
            ProductImage primaryImg = new ProductImage();
            primaryImg.setProduct(savedProduct);
            primaryImg.setImageURL(savedProduct.getImageURL());
            primaryImg.setDisplayOrder(1);
            primaryImg.setIsPrimary(true);
            productImageRepository.save(primaryImg);
        }

        // Lưu danh sách file ảnh chi tiết tải lên
        if (imageFiles != null) {
            int order = 2;
            for (MultipartFile file : imageFiles) {
                if (file != null && !file.isEmpty()) {
                    String path = fileUploadService.saveFile(file);
                    ProductImage pi = new ProductImage();
                    pi.setProduct(savedProduct);
                    pi.setImageURL(path);
                    pi.setDisplayOrder(order++);
                    pi.setIsPrimary(false);
                    productImageRepository.save(pi);
                }
            }
        }

        // Lưu các biến thể nếu có (tự sinh ảnh studio theo mã màu chọn cho biến thể màu khác)
        if (variantNames != null && !variantNames.isEmpty()) {
            String defaultHex = getAt(colorHexes, 0);
            String defaultColor = getAt(attributeColors, 0);
            for (int i = 0; i < variantNames.size(); i++) {
                String vName = variantNames.get(i);
                if (vName != null && !vName.trim().isEmpty()) {
                    ProductVariant pv = new ProductVariant();
                    pv.setProduct(savedProduct);
                    pv.setVariantName(vName.trim());
                    pv.setAttributeSize(attributeSizes != null && i < attributeSizes.size() ? attributeSizes.get(i) : null);
                    String vColor = attributeColors != null && i < attributeColors.size() ? attributeColors.get(i) : null;
                    String vHex = colorHexes != null && i < colorHexes.size() ? colorHexes.get(i) : null;
                    pv.setAttributeColor(vColor);
                    pv.setColorHex(vHex);
                    BigDecimal p = (variantPrices != null && i < variantPrices.size() && variantPrices.get(i) != null)
                            ? variantPrices.get(i) : savedProduct.getPrice();
                    pv.setPrice(p);
                    Integer s = (variantStocks != null && i < variantStocks.size() && variantStocks.get(i) != null)
                            ? variantStocks.get(i) : 0;
                    pv.setStock(Math.max(0, s));
                    String rawSku = (variantSkus != null && i < variantSkus.size()) ? variantSkus.get(i) : null;
                    pv.setSku(resolveNonBlankSku(rawSku, savedProduct.getProductID(), i + 1));
                    String variantImg = savedProduct.getImageURL();
                    if (i > 0 && variantImageColorizerService != null
                            && variantImageColorizerService.isDistinctColor(vHex, vColor, defaultHex, defaultColor)) {
                        variantImg = variantImageColorizerService.generateTintedVariantImage(
                                savedProduct.getImageURL(), savedProduct.getProductID(), vHex, vColor);
                    }
                    pv.setImageURL(variantImg);
                    pv.setIsDefault(i == 0);
                    productVariantRepository.save(pv);
                }
            }
        }

        ra.addFlashAttribute("successMessage", "Thêm sản phẩm mới thành công!");
        return "redirect:/admin/products";
    }

    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Integer id, Model model) {
        Product product = productService.getById(id);
        model.addAttribute("product", product);
        model.addAttribute("categories", categoryService.getAll());
        return "admin/product-form";
    }

    @PostMapping("/edit/{id}")
    @Transactional
    public String update(@PathVariable Integer id,
                         @ModelAttribute Product product,
                         @RequestParam Integer categoryId,
                         @RequestParam(value = "mainImageFile", required = false) MultipartFile mainImageFile,
                         @RequestParam(value = "imageFiles", required = false) List<MultipartFile> imageFiles,
                         @RequestParam(value = "variantIds", required = false) List<String> variantIds,
                         @RequestParam(value = "variantNames", required = false) List<String> variantNames,
                         @RequestParam(value = "attributeSizes", required = false) List<String> attributeSizes,
                         @RequestParam(value = "attributeColors", required = false) List<String> attributeColors,
                         @RequestParam(value = "colorHexes", required = false) List<String> colorHexes,
                         @RequestParam(value = "variantPrices", required = false) List<BigDecimal> variantPrices,
                         @RequestParam(value = "variantStocks", required = false) List<Integer> variantStocks,
                         @RequestParam(value = "variantSkus", required = false) List<String> variantSkus,
                         RedirectAttributes ra) {

        Product existing = productService.getById(id);

        if (product.getName() == null || product.getName().trim().isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Tên sản phẩm không được để trống");
            return "redirect:/admin/products/edit/" + id;
        }

        // Tải ảnh chính mới từ máy nếu có
        String oldMainImageUrl = existing.getImageURL();
        boolean mainImageReplaced = false;
        if (mainImageFile != null && !mainImageFile.isEmpty()) {
            String uploadedUrl = fileUploadService.saveFile(mainImageFile);
            existing.setImageURL(uploadedUrl);
            mainImageReplaced = true;
        }

        // Tự động tính toán giá & tồn kho nếu sản phẩm có các biến thể
        if (variantPrices != null && !variantPrices.isEmpty()) {
            BigDecimal minP = variantPrices.stream()
                    .filter(p -> p != null && p.compareTo(BigDecimal.ZERO) >= 0)
                    .min(BigDecimal::compareTo)
                    .orElse(product.getPrice());
            if (minP != null) {
                product.setPrice(minP);
            }
        }
        // Giữ nguyên tồn kho hiện tại khi sửa sản phẩm (mọi thay đổi tồn kho thực hiện qua trang /admin/inventory)
        Integer preservedStock = existing.getStock() != null ? existing.getStock() : 0;

        if (product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            ra.addFlashAttribute("errorMessage", "Giá sản phẩm không hợp lệ (không được để trống hoặc âm)");
            return "redirect:/admin/products/edit/" + id;
        }

        existing.setName(product.getName().trim());
        existing.setDescription(product.getDescription());
        existing.setPrice(product.getPrice());
        existing.setStock(preservedStock);
        existing.setCategory(categoryService.getById(categoryId));

        // Cập nhật biến thể tại chỗ (giữ nguyên variantID & ảnh biến thể cũ, tránh xung đột Hibernate cascade / SKU NOT NULL)
        List<ProductVariant> managedVariants = existing.getVariants();
        if (managedVariants == null) {
            managedVariants = new ArrayList<>();
            existing.setVariants(managedVariants);
        }
        Map<Integer, ProductVariant> existingById = new HashMap<>();
        for (ProductVariant v : managedVariants) {
            if (v.getVariantID() != null) {
                existingById.put(v.getVariantID(), v);
            }
        }

        Set<Integer> keptIds = new HashSet<>();
        List<ProductVariant> newlyAdded = new ArrayList<>();
        if (variantNames != null && !variantNames.isEmpty()) {
            String defaultHex = null;
            String defaultColor = null;
            for (int i = 0; i < variantNames.size(); i++) {
                if (variantNames.get(i) != null && !variantNames.get(i).trim().isEmpty()) {
                    defaultHex = trimToNull(getAt(colorHexes, i), 20);
                    defaultColor = trimToNull(getAt(attributeColors, i), 50);
                    break;
                }
            }

            int validIdx = 0;
            for (int i = 0; i < variantNames.size(); i++) {
                String vName = variantNames.get(i);
                if (vName == null || vName.trim().isEmpty()) {
                    continue;
                }
                Integer vId = parseOptionalInt(variantIds, i);
                ProductVariant pv = (vId != null) ? existingById.get(vId) : null;
                boolean isNew = (pv == null);
                String oldHex = isNew ? null : pv.getColorHex();
                if (isNew) {
                    pv = new ProductVariant();
                    pv.setProduct(existing);
                    pv.setImageURL(existing.getImageURL());
                } else {
                    keptIds.add(vId);
                }

                String newColor = trimToNull(getAt(attributeColors, i), 50);
                String hex = trimToNull(getAt(colorHexes, i), 20);
                String resolvedHex = (hex != null) ? hex : "#1e293b";

                pv.setVariantName(trimToNull(vName, 100));
                pv.setAttributeSize(trimToNull(getAt(attributeSizes, i), 50));
                pv.setAttributeColor(newColor);
                pv.setColorHex(resolvedHex);
                BigDecimal p = (variantPrices != null && i < variantPrices.size() && variantPrices.get(i) != null
                        && variantPrices.get(i).compareTo(BigDecimal.ZERO) >= 0)
                        ? variantPrices.get(i) : existing.getPrice();
                pv.setPrice(p);
                // Biến thể đã tồn tại: giữ nguyên tồn kho DB (chỉ được nhập/điều chỉnh tại mục Tồn kho).
                // Biến thể vừa thêm mới: nhận số tồn kho khởi tạo.
                if (isNew) {
                    Integer s = (variantStocks != null && i < variantStocks.size() && variantStocks.get(i) != null)
                            ? variantStocks.get(i) : 0;
                    pv.setStock(Math.max(0, s));
                } else if (pv.getStock() == null) {
                    pv.setStock(0);
                }
                pv.setSku(resolveNonBlankSku(getAt(variantSkus, i), id, validIdx + 1));
                pv.setIsDefault(validIdx == 0);

                // Nếu Admin vừa thay Ảnh đại diện mới hoặc ảnh biến thể cũ đang bị mất file, đồng bộ sang ảnh đại diện mới
                if (mainImageReplaced && (pv.getImageURL() == null || pv.getImageURL().isBlank()
                        || (oldMainImageUrl != null && oldMainImageUrl.equals(pv.getImageURL()))
                        || isMissingLocalUpload(pv.getImageURL()))) {
                    pv.setImageURL(existing.getImageURL());
                } else if (!isNew && isMissingLocalUpload(pv.getImageURL())
                        && existing.getImageURL() != null && !existing.getImageURL().isBlank()) {
                    pv.setImageURL(existing.getImageURL());
                }

                // Tự động tạo ảnh studio chuyển đúng màu khi thêm biến thể màu mới hoặc đổi mã màu trong Admin
                boolean colorChanged = !isNew && oldHex != null && !oldHex.equalsIgnoreCase(resolvedHex);
                boolean sharesBaseImage = pv.getImageURL() == null || pv.getImageURL().isBlank()
                        || pv.getImageURL().equals(existing.getImageURL())
                        || (variantImageColorizerService != null && variantImageColorizerService.isLegacyV1Generated(pv.getImageURL()));
                boolean distinctFromDefault = variantImageColorizerService != null
                        && variantImageColorizerService.isDistinctColor(resolvedHex, newColor, defaultHex, defaultColor);
                if (variantImageColorizerService != null && ((isNew && distinctFromDefault) || colorChanged || (sharesBaseImage && distinctFromDefault))) {
                    String tintedUrl = variantImageColorizerService.generateTintedVariantImage(
                            existing.getImageURL(), id, resolvedHex, newColor != null ? newColor : pv.getVariantName());
                    if (tintedUrl != null && !tintedUrl.isBlank()) {
                        pv.setImageURL(tintedUrl);
                    }
                }
                validIdx++;

                if (isNew) {
                    newlyAdded.add(pv);
                }
            }
            managedVariants.removeIf(v -> v.getVariantID() != null && !keptIds.contains(v.getVariantID()));
            managedVariants.addAll(newlyAdded);
            existing.setStock(existing.getTotalVariantStock());
        } else {
            managedVariants.clear();
        }

        productService.update(id, existing);

        // Upload thêm ảnh gallery chi tiết
        if (imageFiles != null) {
            int currentMaxOrder = existing.getImages() != null ? existing.getImages().size() + 1 : 1;
            for (MultipartFile file : imageFiles) {
                if (file != null && !file.isEmpty()) {
                    String path = fileUploadService.saveFile(file);
                    ProductImage pi = new ProductImage();
                    pi.setProduct(existing);
                    pi.setImageURL(path);
                    pi.setDisplayOrder(currentMaxOrder++);
                    pi.setIsPrimary(false);
                    productImageRepository.save(pi);
                }
            }
        }

        ra.addFlashAttribute("successMessage", "Cập nhật sản phẩm thành công!");
        return "redirect:/admin/products";
    }

    private String getAt(List<String> list, int index) {
        return (list != null && index >= 0 && index < list.size()) ? list.get(index) : null;
    }

    private Integer parseOptionalInt(List<String> list, int index) {
        String raw = getAt(list, index);
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String trimToNull(String value, int maxLen) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    private String resolveNonBlankSku(String rawSku, Integer productId, int seq) {
        if (rawSku != null && !rawSku.trim().isEmpty()) {
            String clean = rawSku.trim();
            return clean.length() > 100 ? clean.substring(0, 100) : clean;
        }
        String pid = (productId != null) ? String.valueOf(productId) : "NEW";
        long suffix = System.currentTimeMillis() % 100000L;
        return "SP" + pid + "-V" + seq + "-" + suffix;
    }

    private boolean isMissingLocalUpload(String url) {
        if (url == null || url.isBlank()) return false;
        if (!url.startsWith("/uploads/")) return false;
        try {
            java.nio.file.Path p = java.nio.file.Paths.get(url.substring(1));
            return !java.nio.file.Files.exists(p);
        } catch (Exception ex) {
            return false;
        }
    }

    @PostMapping("/{productId}/images/{imageId}/delete")
    @ResponseBody
    @Transactional
    public Map<String, Object> deleteGalleryImage(@PathVariable Integer productId,
                                                  @PathVariable Integer imageId) {
        Map<String, Object> res = new java.util.LinkedHashMap<>();
        Product product = productService.getById(productId);
        boolean removed = product.getImages() != null
                && product.getImages().removeIf(img -> imageId.equals(img.getImageID()));
        if (removed) {
            productService.update(productId, product);
        } else if (productImageRepository.existsById(imageId)) {
            productImageRepository.deleteById(imageId);
            removed = true;
        }
        res.put("ok", removed);
        res.put("deletedImageId", imageId);
        return res;
    }

    @PostMapping("/{productId}/images/delete-batch")
    @ResponseBody
    @Transactional
    public Map<String, Object> deleteGalleryImagesBatch(@PathVariable Integer productId,
                                                        @RequestParam(value = "imageIds", required = false) List<Integer> imageIds) {
        Map<String, Object> res = new java.util.LinkedHashMap<>();
        if (imageIds == null || imageIds.isEmpty()) {
            res.put("ok", true);
            res.put("deletedCount", 0);
            return res;
        }
        Set<Integer> targetIds = new HashSet<>(imageIds);
        Product product = productService.getById(productId);
        int deleted = 0;
        if (product.getImages() != null) {
            int before = product.getImages().size();
            product.getImages().removeIf(img -> img.getImageID() != null && targetIds.contains(img.getImageID()));
            deleted = before - product.getImages().size();
            if (deleted > 0) {
                productService.update(productId, product);
            }
        }
        res.put("ok", true);
        res.put("deletedCount", deleted);
        return res;
    }

    @PostMapping("/delete/{id}")
    @Transactional
    public String delete(@PathVariable Integer id, RedirectAttributes ra) {
        productService.delete(id);
        ra.addFlashAttribute("successMessage", "Đã ẩn sản phẩm thành công!");
        return "redirect:/admin/products";
    }

    @PostMapping("/restore/{id}")
    @Transactional
    public String restore(@PathVariable Integer id, RedirectAttributes ra) {
        productService.restore(id);
        ra.addFlashAttribute("successMessage", "Đã hiển thị lại sản phẩm thành công!");
        return "redirect:/admin/products";
    }
}
