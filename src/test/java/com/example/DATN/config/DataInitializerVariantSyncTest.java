package com.example.DATN.config;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductImage;
import com.example.DATN.entity.ProductVariant;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataInitializerVariantSyncTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductImageRepository productImageRepository;
    @Mock
    private ProductVariantRepository variantRepository;

    @Test
    void syncDefaultVariantImages_upgradesDefaultSvgsToPhotosAndPreservesCustomUploads() throws Exception {
        Product robotProd = new Product();
        robotProd.setProductID(10);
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
        when(productImageRepository.findAll()).thenReturn(List.of(galleryImg));
        when(variantRepository.findAll()).thenReturn(List.of(blackRobot, customPhotoVariant));

        DataInitializer initializer = new DataInitializer();
        CommandLineRunner runner = initializer.syncDefaultVariantImages(
                productRepository, productImageRepository, variantRepository);
        runner.run();

        assertEquals("/uploads/products/robot-dreame-l10s.jpg", robotProd.getImageURL());
        assertEquals("/uploads/products/robot-dreame-l10s.jpg", galleryImg.getImageURL());
        assertEquals("/uploads/products/robot-dreame-l10s-black.jpg", blackRobot.getImageURL());
        assertEquals("/uploads/products/custom-admin-photo.jpg", customPhotoVariant.getImageURL());
        verify(productRepository).save(robotProd);
        verify(productImageRepository).save(galleryImg);
        verify(variantRepository).save(blackRobot);
        verify(variantRepository, never()).save(customPhotoVariant);
        // Product 10 has 4 Shopee variants in total; 1 already existed (RB-DRM-BLK), so 3 missing variants should be added
        verify(variantRepository, times(4)).save(any(ProductVariant.class));
    }
}
