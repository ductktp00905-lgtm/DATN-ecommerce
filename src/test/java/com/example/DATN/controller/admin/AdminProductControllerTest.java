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
        assertEquals("/uploads/products/tv-samsung-crystal.jpg", added.getImageURL());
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
}
