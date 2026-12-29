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
    void syncDefaultVariantImages_upgradesToRealisticElectronicsFinishesSeeds48ProductsAndPreservesCustomUploads() throws Exception {
        Category c1 = new Category(1, "Tivi & Thiết bị nghe nhìn");
        Category c5 = new Category(5, "Robot & Thiết bị thông minh");
        when(categoryRepository.findAll()).thenReturn(List.of(c1, c5));
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        Product robotProd = new Product();
        robotProd.setProductID(10);
        robotProd.setName("Robot Hút Bụi Lau Nhà Dreame L10s Ultra Tự Giặt Giẻ");
        robotProd.setImageURL("/uploads/products/robot-dreame-l10s.svg");

        Product washerProd = new Product();
        washerProd.setProductID(31);
        washerProd.setName("Máy Giặt Samsung Bespoke AI EcoBubble 12 Kg");
        washerProd.setImageURL("/uploads/products/washer-samsung-white.svg");

        Product customProd = new Product();
        customProd.setProductID(99);
        customProd.setName("Sản Phẩm Tự Thêm");
        customProd.setImageURL("/uploads/products/custom-admin-logo.svg");

        ProductImage galleryImg = new ProductImage();
        galleryImg.setImageURL("/uploads/products/robot-dreame-l10s.svg");

        ProductImage sideGalleryImg = new ProductImage();
        sideGalleryImg.setImageURL("/uploads/products/tv-samsung-crystal-side.svg");

        ProductVariant blackRobot = new ProductVariant();
        blackRobot.setSku("RB-DRM-BLK");
        blackRobot.setImageURL("/uploads/products/robot-dreame-l10s.svg");

        // Old toy-colored variant should be automatically cleaned up to realistic electronics finish
        ProductVariant oldToyVariant = new ProductVariant();
        oldToyVariant.setSku("RB-ROB-ROS");
        oldToyVariant.setVariantName("Trạm Đa Năng - Hồng Rose Gold");
        oldToyVariant.setAttributeColor("Hồng Rose Gold");
        oldToyVariant.setColorHex("#db7093");
        oldToyVariant.setImageURL("/uploads/products/robot-roborock-qrevo-rose.jpg");

        // Custom admin-uploaded image must NEVER be overwritten
        ProductVariant customPhotoVariant = new ProductVariant();
        customPhotoVariant.setSku("FR-LG-BLK");
        customPhotoVariant.setImageURL("/uploads/products/custom-admin-photo.jpg");

        when(productRepository.findAll()).thenReturn(List.of(robotProd, washerProd, customProd));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productImageRepository.findAll()).thenReturn(List.of(galleryImg, sideGalleryImg));
        when(variantRepository.findAll()).thenReturn(List.of(blackRobot, oldToyVariant, customPhotoVariant));

        DataInitializer initializer = new DataInitializer();
        CommandLineRunner runner = initializer.syncDefaultVariantImages(
                categoryRepository, productRepository, productImageRepository, variantRepository);
        runner.run();

        assertEquals("/uploads/products/robot-dreame-l10s.jpg", robotProd.getImageURL());
        assertEquals("/uploads/products/washer-samsung-white.jpg", washerProd.getImageURL());
        assertEquals("/uploads/products/custom-admin-logo.svg", customProd.getImageURL());
        assertEquals("/uploads/products/robot-dreame-l10s.jpg", galleryImg.getImageURL());
        assertEquals("/uploads/products/tv-samsung-crystal-side.jpg", sideGalleryImg.getImageURL());
        assertEquals("/uploads/products/robot-dreame-l10s-black.jpg", blackRobot.getImageURL());
        assertEquals("Kem Sữa", oldToyVariant.getAttributeColor());
        assertEquals("#d6cfc4", oldToyVariant.getColorHex());
        assertEquals("/uploads/products/robot-roborock-qrevo-beige.jpg", oldToyVariant.getImageURL());
        assertEquals("/uploads/products/custom-admin-photo.jpg", customPhotoVariant.getImageURL());

        // 12 missing categories created out of 14
        verify(categoryRepository, times(12)).save(any(Category.class));
        // 2 existing seed products upgraded + 56 remaining new products seeded (out of 57 SP 16..72) = 58 saves
        verify(productRepository, times(58)).save(any(Product.class));
        verify(productRepository, never()).save(customProd);
        verify(variantRepository).save(blackRobot);
        verify(variantRepository).save(oldToyVariant);
        verify(variantRepository, never()).save(customPhotoVariant);
        verify(variantRepository, atLeast(240)).save(any(ProductVariant.class));
    }
}
