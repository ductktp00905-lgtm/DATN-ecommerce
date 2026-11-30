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
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/admin/products")
/**
 * Controller quản trị danh mục sản phẩm: thêm mới, cập nhật thông tin và quản lý biến thể.
 * @author Tuấn Anh
 */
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

    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Integer categoryId,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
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

        PaginationUtil.PageResult<Product> pageResult = PaginationUtil.paginate(products, page, size);
        model.addAttribute("products", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("categories", categoryService.getAll());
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
            ra.addFlashAttribute("errorMessage", "TĂªn sáº£n pháº©m khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng");
            return "redirect:/admin/products/new";
        }

        // Táº£i áº£nh chĂ­nh tá»« mĂ¡y náº¿u cĂ³
        if (mainImageFile != null && !mainImageFile.isEmpty()) {
            String uploadedUrl = fileUploadService.saveFile(mainImageFile);
            product.setImageURL(uploadedUrl);
        }

        // Tá»± Ä‘á»™ng tĂ­nh toĂ¡n giĂ¡ & tá»“n kho náº¿u sáº£n pháº©m cĂ³ cĂ¡c biáº¿n thá»ƒ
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
            ra.addFlashAttribute("errorMessage", "GiĂ¡ sáº£n pháº©m khĂ´ng há»£p lá»‡ (khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng hoáº·c Ă¢m)");
            return "redirect:/admin/products/new";
        }
        if (product.getStock() == null || product.getStock() < 0) {
            ra.addFlashAttribute("errorMessage", "Sá»‘ lÆ°á»£ng tá»“n kho khĂ´ng há»£p lá»‡ (khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng hoáº·c Ă¢m)");
            return "redirect:/admin/products/new";
        }

        product.setName(product.getName().trim());
        product.setCategory(categoryService.getById(categoryId));
        Product savedProduct = productService.create(product);

        // LÆ°u áº£nh Ä‘áº¡i diá»‡n vĂ o gallery
        if (savedProduct.getImageURL() != null && !savedProduct.getImageURL().isBlank()) {
            ProductImage primaryImg = new ProductImage();
            primaryImg.setProduct(savedProduct);
            primaryImg.setImageURL(savedProduct.getImageURL());
            primaryImg.setDisplayOrder(1);
            primaryImg.setIsPrimary(true);
            productImageRepository.save(primaryImg);
        }

        // LÆ°u danh sĂ¡ch file áº£nh chi tiáº¿t táº£i lĂªn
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

        // LÆ°u cĂ¡c biáº¿n thá»ƒ náº¿u cĂ³
        if (variantNames != null && !variantNames.isEmpty()) {
            for (int i = 0; i < variantNames.size(); i++) {
                String vName = variantNames.get(i);
                if (vName != null && !vName.trim().isEmpty()) {
                    ProductVariant pv = new ProductVariant();
                    pv.setProduct(savedProduct);
                    pv.setVariantName(vName.trim());
                    pv.setAttributeSize(attributeSizes != null && i < attributeSizes.size() ? attributeSizes.get(i) : null);
                    pv.setAttributeColor(attributeColors != null && i < attributeColors.size() ? attributeColors.get(i) : null);
                    pv.setColorHex(colorHexes != null && i < colorHexes.size() ? colorHexes.get(i) : null);
                    BigDecimal p = (variantPrices != null && i < variantPrices.size() && variantPrices.get(i) != null)
                            ? variantPrices.get(i) : savedProduct.getPrice();
                    pv.setPrice(p);
                    Integer s = (variantStocks != null && i < variantStocks.size() && variantStocks.get(i) != null)
                            ? variantStocks.get(i) : 0;
                    pv.setStock(s);
                    pv.setSku(variantSkus != null && i < variantSkus.size() ? variantSkus.get(i) : null);
                    pv.setImageURL(savedProduct.getImageURL());
                    pv.setIsDefault(i == 0);
                    productVariantRepository.save(pv);
                }
            }
        }

        ra.addFlashAttribute("successMessage", "ThĂªm sáº£n pháº©m má»›i thĂ nh cĂ´ng!");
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
            ra.addFlashAttribute("errorMessage", "TĂªn sáº£n pháº©m khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng");
            return "redirect:/admin/products/edit/" + id;
        }

        // Táº£i áº£nh chĂ­nh má»›i tá»« mĂ¡y náº¿u cĂ³
        if (mainImageFile != null && !mainImageFile.isEmpty()) {
            String uploadedUrl = fileUploadService.saveFile(mainImageFile);
            existing.setImageURL(uploadedUrl);
        }

        // Tá»± Ä‘á»™ng tĂ­nh toĂ¡n giĂ¡ & tá»“n kho náº¿u sáº£n pháº©m cĂ³ cĂ¡c biáº¿n thá»ƒ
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
            ra.addFlashAttribute("errorMessage", "GiĂ¡ sáº£n pháº©m khĂ´ng há»£p lá»‡ (khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng hoáº·c Ă¢m)");
            return "redirect:/admin/products/edit/" + id;
        }
        if (product.getStock() == null || product.getStock() < 0) {
            ra.addFlashAttribute("errorMessage", "Sá»‘ lÆ°á»£ng tá»“n kho khĂ´ng há»£p lá»‡ (khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng hoáº·c Ă¢m)");
            return "redirect:/admin/products/edit/" + id;
        }

        existing.setName(product.getName().trim());
        existing.setDescription(product.getDescription());
        existing.setPrice(product.getPrice());
        existing.setStock(product.getStock());
        existing.setCategory(categoryService.getById(categoryId));
        productService.update(id, existing);

        // Upload thĂªm áº£nh gallery chi tiáº¿t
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

        // Cáº­p nháº­t danh sĂ¡ch biáº¿n thá»ƒ náº¿u cĂ³ nháº­p liá»‡u
        if (variantNames != null && !variantNames.isEmpty()) {
            productVariantRepository.deleteByProduct_ProductID(id);
            for (int i = 0; i < variantNames.size(); i++) {
                String vName = variantNames.get(i);
                if (vName != null && !vName.trim().isEmpty()) {
                    ProductVariant pv = new ProductVariant();
                    pv.setProduct(existing);
                    pv.setVariantName(vName.trim());
                    pv.setAttributeSize(attributeSizes != null && i < attributeSizes.size() ? attributeSizes.get(i) : null);
                    pv.setAttributeColor(attributeColors != null && i < attributeColors.size() ? attributeColors.get(i) : null);
                    pv.setColorHex(colorHexes != null && i < colorHexes.size() ? colorHexes.get(i) : null);
                    BigDecimal p = (variantPrices != null && i < variantPrices.size() && variantPrices.get(i) != null)
                            ? variantPrices.get(i) : existing.getPrice();
                    pv.setPrice(p);
                    Integer s = (variantStocks != null && i < variantStocks.size() && variantStocks.get(i) != null)
                            ? variantStocks.get(i) : 0;
                    pv.setStock(s);
                    pv.setSku(variantSkus != null && i < variantSkus.size() ? variantSkus.get(i) : null);
                    pv.setImageURL(existing.getImageURL());
                    pv.setIsDefault(i == 0);
                    productVariantRepository.save(pv);
                }
            }
        }

        ra.addFlashAttribute("successMessage", "Cáº­p nháº­t sáº£n pháº©m thĂ nh cĂ´ng!");
        return "redirect:/admin/products";
    }

    @PostMapping("/delete/{id}")
    @Transactional
    public String delete(@PathVariable Integer id, RedirectAttributes ra) {
        if (orderDetailRepository.existsByProduct_ProductID(id)) {
            ra.addFlashAttribute("errorMessage",
                    "KhĂ´ng thá»ƒ xĂ³a: sáº£n pháº©m Ä‘Ă£ cĂ³ trong Ä‘Æ¡n hĂ ng. HĂ£y Ä‘áº·t tá»“n kho vá» 0 thay vĂ¬ xĂ³a.");
            return "redirect:/admin/products";
        }
        wishlistRepository.deleteByProduct_ProductID(id);
        reviewRepository.deleteByProduct_ProductID(id);
        productVariantRepository.deleteByProduct_ProductID(id);
        productImageRepository.deleteByProduct_ProductID(id);
        productService.delete(id);
        ra.addFlashAttribute("successMessage", "ÄĂ£ xĂ³a sáº£n pháº©m thĂ nh cĂ´ng!");
        return "redirect:/admin/products";
    }
}

