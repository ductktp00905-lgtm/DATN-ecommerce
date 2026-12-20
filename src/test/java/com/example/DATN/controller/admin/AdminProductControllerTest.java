package com.example.DATN.controller.admin;

import com.example.DATN.entity.Category;
import com.example.DATN.entity.Product;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminProductControllerTest {

    @Mock private ProductService productService;
    @Mock private CategoryService categoryService;
    @Mock private WishlistRepository wishlistRepository;
    @Mock private ProductReviewRepository reviewRepository;
    @Mock private OrderDetailRepository orderDetailRepository;
    @Mock private FileUploadService fileUploadService;
    @Mock private ProductVariantRepository productVariantRepository;
    @Mock private ProductImageRepository productImageRepository;
    @Mock private VariantImageColorizerService variantImageColorizerService;

    @InjectMocks
    private AdminProductController controller;

    @Test
    void update_addsNewVariantWithBlankSkuInPlaceAndPreservesExistingVariantImages() {
        Category cat = new Category(1, "Tivi & Thiết bị nghe nhìn");
        Product existing = new Product();
        existing.setProductID(1);
        existing.setName("Smart Tivi Samsung");
        existing.setPrice(new BigDecimal("8490000"));
        existing.setStock(20);
        existing.setImageURL("/uploads/products/tv-samsung-crystal.jpg");

        ProductVariant v1 = new ProductVariant();
        v1.setVariantID(10);
        v1.setProduct(existing);
        v1.setSku("SAM-TV-43");
        v1.setVariantName("43 inch - Đen Titan");
        v1.setImageURL("/uploads/products/tv-samsung-crystal-43.jpg");
        v1.setPrice(new BigDecimal("8490000"));
        v1.setStock(20);
        existing.setVariants(new ArrayList<>(List.of(v1)));

        when(productService.getById(1)).thenReturn(existing);
        when(categoryService.getById(1)).thenReturn(cat);
        when(variantImageColorizerService.isDistinctColor("#1e293b", "Đen Titan", "#1e293b", "Đen Titan")).thenReturn(false);
        when(variantImageColorizerService.isDistinctColor("#475569", "Xám Titan", "#1e293b", "Đen Titan")).thenReturn(true);
        when(variantImageColorizerService.generateTintedVariantImage("/uploads/products/tv-samsung-crystal.jpg", 1, "#475569", "Xám Titan"))
                .thenReturn("/uploads/products/var2-p1-tv-samsung-crystal-475569.jpg");

        Product formProduct = new Product();
        formProduct.setName("Smart Tivi Samsung");
        formProduct.setPrice(new BigDecimal("8490000"));
        formProduct.setStock(20);

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.update(
                1, formProduct, 1, null, null,
                List.of("10", ""),
                List.of("43 inch - Đen Titan", "75 inch - Xám Titan"),
                List.of("43 inch", "75 inch"),
                List.of("Đen Titan", "Xám Titan"),
                List.of("#1e293b", "#475569"),
                List.of(new BigDecimal("8490000"), new BigDecimal("21990000")),
                List.of(20, 5),
                List.of("SAM-TV-43", ""),
                ra
        );

        assertEquals("redirect:/admin/products", view);
        assertEquals(2, existing.getVariants().size());
        // Existing variant preserved ID and studio image URL
        assertEquals(10, existing.getVariants().get(0).getVariantID());
        assertEquals("/uploads/products/tv-samsung-crystal-43.jpg", existing.getVariants().get(0).getImageURL());
        // Newly added variant has auto-generated non-blank SKU and default product image
        ProductVariant added = existing.getVariants().get(1);
        assertNull(added.getVariantID());
        assertEquals("75 inch - Xám Titan", added.getVariantName());
        assertNotNull(added.getSku());
        assertFalse(added.getSku().isBlank());
        assertEquals("/uploads/products/var2-p1-tv-samsung-crystal-475569.jpg", added.getImageURL());
        // Total stock synced = 20 + 5 = 25
        assertEquals(25, existing.getStock());
        // Never calls deleteByProduct_ProductID (avoids Hibernate cascade / FK / unique crash)
        verify(productVariantRepository, never()).deleteByProduct_ProductID(any());
        verify(productService).update(1, existing);
    }

    @Test
    void webMvcConfig_raisesTomcatMultipartPartLimitForMultiVariantForms() {
        com.example.DATN.config.WebMvcConfig cfg = new com.example.DATN.config.WebMvcConfig();
        org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory factory =
                new org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory();
        cfg.tomcatMultipartLimitCustomizer().customize(factory);

        org.apache.catalina.connector.Connector connector = new org.apache.catalina.connector.Connector();
        factory.getConnectorCustomizers().forEach(c -> c.customize(connector));

        assertTrue(connector.getMaxPartCount() >= 1000, "Tomcat maxPartCount must allow 10+ variants in multipart/form-data");
        assertTrue(connector.getMaxParameterCount() >= 2000);
    }

    @Test
    void colorizerService_generatesRealTintedJpgForAdminAddedPinkVariant() throws Exception {
        VariantImageColorizerService svc = new VariantImageColorizerService();
        assertTrue(svc.isDistinctColor("#ec4899", "Hồng", "#94a3b8", "Bạc Thép"));
        assertFalse(svc.isDistinctColor("#94a3b8", "Bạc Thép", "#94a3b8", "Bạc Thép"));

        String url = svc.generateTintedVariantImage("/uploads/products/fridge-lg-sidebyside.jpg", 4, "#ec4899", "Hồng");
        assertNotNull(url);
        assertTrue(url.startsWith("/uploads/products/var2-p4-"), "Should generate a distinct tinted studio JPG URL");
        assertTrue(svc.isLegacyV1Generated("/uploads/products/var-p7-old.jpg"));
        assertFalse(svc.isLegacyV1Generated(url));
        java.nio.file.Path generatedFile = java.nio.file.Paths.get(url.substring(1));
        assertTrue(java.nio.file.Files.exists(generatedFile), "Generated JPG must exist on disk");
        assertTrue(java.nio.file.Files.size(generatedFile) > 5000, "Generated JPG must be a valid non-empty image");
        java.nio.file.Files.deleteIfExists(generatedFile);
    }

    @Test
    void list_setsIsAdminTrueForAdminAndFalseForStaff() {
        when(productService.getAll()).thenReturn(List.of());
        when(categoryService.getAll()).thenReturn(List.of());

        try {
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            "hoangbachtung", "N/A",
                            List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_STAFF"))
                    )
            );
            org.springframework.ui.Model staffModel = new org.springframework.ui.ExtendedModelMap();
            assertEquals("admin/product-manage", controller.list(null, null, 1, 10, 1, 5, staffModel));
            assertEquals(Boolean.FALSE, staffModel.getAttribute("isAdmin"));

            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            "admin", "N/A",
                            List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))
                    )
            );
            org.springframework.ui.Model adminModel = new org.springframework.ui.ExtendedModelMap();
            assertEquals("admin/product-manage", controller.list(null, null, 1, 10, 1, 5, adminModel));
            assertEquals(Boolean.TRUE, adminModel.getAttribute("isAdmin"));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    void update_preservesExistingStockWhenEditingProduct() {
        Category cat = new Category(1, "Tivi");
        Product existing = new Product();
        existing.setProductID(1);
        existing.setName("Smart Tivi");
        existing.setPrice(new BigDecimal("10000000"));
        existing.setStock(20);
        existing.setImageURL("/uploads/products/tv.jpg");

        ProductVariant v1 = new ProductVariant();
        v1.setVariantID(10);
        v1.setProduct(existing);
        v1.setSku("TV-10");
        v1.setVariantName("55 inch");
        v1.setPrice(new BigDecimal("10000000"));
        v1.setStock(20);
        existing.setVariants(new ArrayList<>(List.of(v1)));

        when(productService.getById(1)).thenReturn(existing);
        when(categoryService.getById(1)).thenReturn(cat);

        Product formProduct = new Product();
        formProduct.setName("Smart Tivi Pro");
        formProduct.setPrice(new BigDecimal("10000000"));
        formProduct.setStock(999); // Attempt to tamper stock from product edit page

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.update(
                1, formProduct, 1, null, null,
                List.of("10"),
                List.of("55 inch"),
                List.of("55 inch"),
                List.of("Đen"),
                List.of("#1e293b"),
                List.of(new BigDecimal("10000000")),
                List.of(999), // Attempt to tamper existing variant stock
                List.of("TV-10"),
                ra
        );

        assertEquals("redirect:/admin/products", view);
        assertEquals(20, existing.getVariants().get(0).getStock(), "Existing variant stock must remain unchanged from product edit");
        assertEquals(20, existing.getStock(), "Total product stock must remain unchanged from product edit");
    }

    @Test
    void deleteGalleryImage_andBatchDelete_removeBrokenImagesFromProduct() {
        Product product = new Product();
        product.setProductID(9);
        product.setName("PC Gaming");

        com.example.DATN.entity.ProductImage img1 = new com.example.DATN.entity.ProductImage(101, product, "/uploads/products/broken1.jpg", 1, false);
        com.example.DATN.entity.ProductImage img2 = new com.example.DATN.entity.ProductImage(102, product, "/uploads/products/broken2.jpg", 2, false);
        com.example.DATN.entity.ProductImage img3 = new com.example.DATN.entity.ProductImage(103, product, "/uploads/products/good.jpg", 3, false);
        product.setImages(new ArrayList<>(List.of(img1, img2, img3)));

        when(productService.getById(9)).thenReturn(product);

        var singleRes = controller.deleteGalleryImage(9, 101);
        assertEquals(Boolean.TRUE, singleRes.get("ok"));
        assertEquals(2, product.getImages().size());

        var batchRes = controller.deleteGalleryImagesBatch(9, List.of(102));
        assertEquals(Boolean.TRUE, batchRes.get("ok"));
        assertEquals(1, batchRes.get("deletedCount"));
        assertEquals(1, product.getImages().size());
        assertEquals(103, product.getImages().get(0).getImageID());
    }
}
