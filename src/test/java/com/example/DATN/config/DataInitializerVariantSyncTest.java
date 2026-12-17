package com.example.DATN.config;

import com.example.DATN.entity.Category;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductImage;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.repository.CategoryRepository;
import com.example.DATN.repository.ProductImageRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductVariantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.CommandLineRunner;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataInitializerVariantSyncTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductImageRepository productImageRepository;
    @Mock
    private ProductVariantRepository variantRepository;

    @Test
    void syncDefaultVariantImages_upgradesSvgsSeedsNewCatalogAndPreservesCustomUploads() throws Exception {
        Category c1 = new Category(1, "Tivi & Thiết bị nghe nhìn");
        Category c5 = new Category(5, "Robot & Thiết bị thông minh");
        when(categoryRepository.findAll()).thenReturn(List.of(c1, c5));
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        Product robotProd = new Product();
        robotProd.setProductID(10);
        robotProd.setName("Robot Hút Bụi Lau Nhà Dreame L10s Ultra Tự Giặt Giẻ");
        robotProd.setImageURL("/uploads/products/robot-dreame-l10s.svg");

        ProductImage galleryImg = new ProductImage();
        galleryImg.setImageURL("/uploads/products/robot-dreame-l10s.svg");

        ProductVariant blackRobot = new ProductVariant();
        blackRobot.setSku("RB-DRM-BLK");
        blackRobot.setImageURL("/uploads/products/robot-dreame-l10s.svg");

        ProductVariant customPhotoVariant = new ProductVariant();
        customPhotoVariant.setSku("FR-LG-BLK");
        customPhotoVariant.setImageURL("/uploads/products/custom-admin-photo.jpg");

        when(productRepository.findAll()).thenReturn(List.of(robotProd));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productImageRepository.findAll()).thenReturn(List.of(galleryImg));
        when(variantRepository.findAll()).thenReturn(List.of(blackRobot, customPhotoVariant));

        DataInitializer initializer = new DataInitializer();
        CommandLineRunner runner = initializer.syncDefaultVariantImages(
                categoryRepository, productRepository, productImageRepository, variantRepository);
        runner.run();

        assertEquals("/uploads/products/robot-dreame-l10s.jpg", robotProd.getImageURL());
        assertEquals("/uploads/products/robot-dreame-l10s.jpg", galleryImg.getImageURL());
        assertEquals("/uploads/products/robot-dreame-l10s-black.jpg", blackRobot.getImageURL());
        assertEquals("/uploads/products/custom-admin-photo.jpg", customPhotoVariant.getImageURL());

        // 6 missing categories created out of 8 target categories
        verify(categoryRepository, times(6)).save(any(Category.class));
        // 1 existing product upgraded + 9 new products seeded = 10 saves
        verify(productRepository, times(10)).save(any(Product.class));
        verify(variantRepository).save(blackRobot);
        verify(variantRepository, never()).save(customPhotoVariant);
        // Product 10 has 8 variants (1 existed -> 7 added + 1 updated) + 9 new products have 61 variants -> 69 variant saves total
        verify(variantRepository, atLeast(68)).save(any(ProductVariant.class));
    }
}
