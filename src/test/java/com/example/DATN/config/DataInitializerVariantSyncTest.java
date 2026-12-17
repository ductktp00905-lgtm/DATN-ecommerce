package com.example.DATN.config;

import com.example.DATN.entity.ProductVariant;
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
    private ProductVariantRepository variantRepository;

    @Test
    void syncDefaultVariantImages_updatesOldSharedSvgsAndPreservesCustomUploads() throws Exception {
        ProductVariant blackRobot = new ProductVariant();
        blackRobot.setSku("RB-DRM-BLK");
        blackRobot.setImageURL("/uploads/products/robot-dreame-l10s.svg");

        ProductVariant customPhotoVariant = new ProductVariant();
        customPhotoVariant.setSku("FR-LG-BLK");
        customPhotoVariant.setImageURL("/uploads/products/custom-admin-photo.jpg");

        when(variantRepository.findAll()).thenReturn(List.of(blackRobot, customPhotoVariant));

        DataInitializer initializer = new DataInitializer();
        CommandLineRunner runner = initializer.syncDefaultVariantImages(variantRepository);
        runner.run();

        assertEquals("/uploads/products/robot-dreame-l10s-black.svg", blackRobot.getImageURL());
        assertEquals("/uploads/products/custom-admin-photo.jpg", customPhotoVariant.getImageURL());
        verify(variantRepository).save(blackRobot);
        verify(variantRepository, never()).save(customPhotoVariant);
    }
}
