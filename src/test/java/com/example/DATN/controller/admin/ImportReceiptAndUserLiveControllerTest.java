package com.example.DATN.controller.admin;

import com.example.DATN.entity.ImportReceipt;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.User;
import com.example.DATN.repository.ImportReceiptRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.StockHistoryRepository;
import com.example.DATN.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ImportReceiptAndUserLiveControllerTest {

    @Mock private ProductRepository productRepository;
    @Mock private ProductVariantRepository productVariantRepository;
    @Mock private StockHistoryRepository stockHistoryRepository;
    @Mock private ImportReceiptRepository importReceiptRepository;
    @Mock private UserRepository userRepository;

    private AdminInventoryController inventoryController;
    private AdminUserController userController;

    @BeforeEach
    void setUp() {
        inventoryController = new AdminInventoryController();
        ReflectionTestUtils.setField(inventoryController, "productRepository", productRepository);
        ReflectionTestUtils.setField(inventoryController, "productVariantRepository", productVariantRepository);
        ReflectionTestUtils.setField(inventoryController, "stockHistoryRepository", stockHistoryRepository);
        ReflectionTestUtils.setField(inventoryController, "importReceiptRepository", importReceiptRepository);

        userController = new AdminUserController();
        ReflectionTestUtils.setField(userController, "userRepository", userRepository);
    }

    @Test
    void restock_createsDetailedImportReceiptWithCodeSupplierAndTotalAmount() {
        Product tv = new Product();
        tv.setProductID(1);
        tv.setName("Smart Tivi Samsung 4K 55 inch");
        tv.setPrice(new BigDecimal("12000000"));
        tv.setStock(3);

        ProductVariant v = new ProductVariant();
        v.setVariantID(11);
        v.setVariantName("55 inch - Đen Nhám");
        v.setSku("TV-SS-55-DEN");
        v.setPrice(new BigDecimal("12000000"));
        v.setStock(3);
        tv.setVariants(List.of(v));

        when(productRepository.findById(1)).thenReturn(Optional.of(tv));
        when(importReceiptRepository.save(any(ImportReceipt.class))).thenAnswer(inv -> {
            ImportReceipt r = inv.getArgument(0);
            r.setReceiptID(55);
            return r;
        });

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = inventoryController.restock(
                1, 11, 10, null,
                "NPP Samsung Việt Nam", new BigDecimal("8500000"), "Nhập lô tháng 12", 5, ra);

        assertEquals("redirect:/admin/inventory?threshold=5&highlightId=1", view);
        assertEquals(13, v.getStock());
        assertEquals(55, ra.getFlashAttributes().get("createdReceiptId"));
        assertNotNull(ra.getFlashAttributes().get("createdReceiptCode"));

        ArgumentCaptor<ImportReceipt> captor = ArgumentCaptor.forClass(ImportReceipt.class);
        verify(importReceiptRepository).save(captor.capture());
        ImportReceipt saved = captor.getValue();
        assertTrue(saved.getReceiptCode().startsWith("PNK-"));
        assertEquals("NPP Samsung Việt Nam", saved.getSupplierName());
        assertEquals(new BigDecimal("8500000"), saved.getUnitImportPrice());
        assertEquals(new BigDecimal("85000000"), saved.getTotalAmount());
        assertEquals(3, saved.getStockBefore());
        assertEquals(13, saved.getStockAfter());

        when(importReceiptRepository.findById(55)).thenReturn(Optional.of(saved));
        Model model = new ExtendedModelMap();
        assertEquals("admin/import-receipt-detail", inventoryController.viewImportReceipt(55, model, ra));
        assertSame(saved, model.getAttribute("receipt"));
    }

    @Test
    void adminUserLiveSignature_detectsNewlyRegisteredUserImmediately() {
        User u1 = new User();
        u1.setUserID(1);
        u1.setUsername("admin");
        u1.setRole("ADMIN");
        u1.setIsActive(true);

        User u2 = new User();
        u2.setUserID(25);
        u2.setUsername("khachmoi");
        u2.setRole("CUSTOMER");
        u2.setIsActive(true);

        when(userRepository.findAll()).thenReturn(List.of(u1));
        Map<String, Object> before = userController.liveUsersSignature();

        when(userRepository.findAll()).thenReturn(List.of(u1, u2));
        Map<String, Object> after = userController.liveUsersSignature();

        assertNotEquals(before.get("signature"), after.get("signature"));
        assertEquals(2, after.get("totalUsers"));
        assertEquals(25, after.get("latestUserId"));
        assertEquals("khachmoi", after.get("latestUsername"));
    }
}
