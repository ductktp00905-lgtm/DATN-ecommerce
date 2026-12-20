package com.example.DATN.controller.admin;

import com.example.DATN.entity.Category;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.StockHistory;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.StockHistoryRepository;
import com.example.DATN.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminInventoryControllerTest {

    @Mock private ProductRepository productRepository;
    @Mock private ProductVariantRepository productVariantRepository;
    @Mock private StockHistoryRepository stockHistoryRepository;
    @Mock private CategoryService categoryService;

    @InjectMocks
    private AdminInventoryController controller;

    @Test
    void inventory_autoFiltersLowStockAndOutOfStockProductsAndVariants() {
        Category tvCat = new Category(1, "Tivi");

        Product tv = new Product();
        tv.setProductID(1);
        tv.setName("Smart Tivi Samsung");
        tv.setCategory(tvCat);
        tv.setPrice(new BigDecimal("10000000"));
        tv.setIsActive(true);

        ProductVariant okVar = new ProductVariant();
        okVar.setVariantID(11);
        okVar.setProduct(tv);
        okVar.setVariantName("55 inch - Đen");
        okVar.setPrice(new BigDecimal("10000000"));
        okVar.setStock(20);

        ProductVariant lowVar = new ProductVariant();
        lowVar.setVariantID(12);
        lowVar.setProduct(tv);
        lowVar.setVariantName("65 inch - Bạc");
        lowVar.setPrice(new BigDecimal("14000000"));
        lowVar.setStock(3);

        tv.setVariants(new ArrayList<>(List.of(okVar, lowVar)));
        tv.setStock(23);

        Product outProduct = new Product();
        outProduct.setProductID(2);
        outProduct.setName("Loa Soundbar");
        outProduct.setCategory(tvCat);
        outProduct.setPrice(new BigDecimal("4000000"));
        outProduct.setStock(0);
        outProduct.setIsActive(true);

        when(productRepository.findAll()).thenReturn(List.of(tv, outProduct));
        when(productRepository.findForInventory(null)).thenReturn(List.of(outProduct, tv));
        when(productRepository.findAllBestSellerStock()).thenReturn(List.of());
        when(stockHistoryRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(categoryService.getAll()).thenReturn(List.of(tvCat));

        Model model = new ExtendedModelMap();
        String view = controller.inventory(null, "all", 5, null, null, null, null, "ALL", null, null, 1, 10, 1, 10, 1, 5, model);

        assertEquals("admin/inventory", view);
        assertEquals(2, model.getAttribute("restockCount"));
        assertEquals(1L, model.getAttribute("restockOutCount"));
        assertEquals(1L, model.getAttribute("restockLowCount"));

        @SuppressWarnings("unchecked")
        List<AdminInventoryController.RestockItem> restockItems =
                (List<AdminInventoryController.RestockItem>) model.getAttribute("restockItems");
        assertNotNull(restockItems);
        assertEquals(2, restockItems.size());
        // Out of stock (0) sorted first
        assertEquals(2, restockItems.get(0).productId());
        assertEquals(0, restockItems.get(0).currentStock());
        // Low stock variant (3) sorted second
        assertEquals(1, restockItems.get(1).productId());
        assertEquals(12, restockItems.get(1).variantId());
        assertEquals(3, restockItems.get(1).currentStock());
    }

    @Test
    void restock_increasesVariantStockAndSyncsProductTotal() {
        Product tv = new Product();
        tv.setProductID(1);
        tv.setName("Smart Tivi Samsung");
        tv.setStock(23);

        ProductVariant okVar = new ProductVariant();
        okVar.setVariantID(11);
        okVar.setVariantName("55 inch - Đen");
        okVar.setStock(20);

        ProductVariant lowVar = new ProductVariant();
        lowVar.setVariantID(12);
        lowVar.setVariantName("65 inch - Bạc");
        lowVar.setStock(3);

        tv.setVariants(new ArrayList<>(List.of(okVar, lowVar)));

        when(productRepository.findById(1)).thenReturn(Optional.of(tv));
        when(productVariantRepository.save(any(ProductVariant.class))).thenAnswer(i -> i.getArgument(0));
        when(productRepository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.restock(1, 12, 15, null, 5, ra);

        assertEquals("redirect:/admin/inventory?threshold=5&highlightId=1", view);
        assertEquals(18, lowVar.getStock());
        assertEquals(38, tv.getStock());
        String msg = String.valueOf(ra.getFlashAttributes().get("successMessage"));
        assertTrue(msg.contains("#1"), "Success message should include product ID #1");
        assertTrue(ra.getFlashAttributes().containsKey("updatedSummary"));
        verify(productVariantRepository).save(lowVar);
        verify(productRepository).save(tv);
        ArgumentCaptor<StockHistory> histCap = ArgumentCaptor.forClass(StockHistory.class);
        verify(stockHistoryRepository).save(histCap.capture());
        assertEquals("RESTOCK", histCap.getValue().getActionType());
        assertEquals(15, histCap.getValue().getQuantityChange());
        assertEquals(3, histCap.getValue().getBeforeStock());
        assertEquals(18, histCap.getValue().getAfterStock());
        assertNotNull(histCap.getValue().getCreatedAt());
    }

    @Test
    void adjustStock_setsExactStockAndRejectsNegative() {
        Product p = new Product();
        p.setProductID(2);
        p.setName("Loa Soundbar");
        p.setStock(10);

        when(productRepository.findById(2)).thenReturn(Optional.of(p));
        when(productRepository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        RedirectAttributesModelMap raOk = new RedirectAttributesModelMap();
        assertEquals("redirect:/admin/inventory?threshold=5&highlightId=2", controller.adjustStock(2, null, 4, null, 5, raOk));
        assertEquals(4, p.getStock());
        assertTrue(String.valueOf(raOk.getFlashAttributes().get("successMessage")).contains("#2"));

        RedirectAttributesModelMap raBad = new RedirectAttributesModelMap();
        assertEquals("redirect:/admin/inventory?threshold=5", controller.adjustStock(2, null, -1, null, 5, raBad));
        assertTrue(raBad.getFlashAttributes().containsKey("errorMessage"));
    }

    @Test
    void inventory_pinsHighlightedProductToTopOfDetailTable() {
        Category cat = new Category(1, "Tivi");
        Product lowP = new Product();
        lowP.setProductID(1);
        lowP.setName("SP Tồn Thấp");
        lowP.setCategory(cat);
        lowP.setPrice(new BigDecimal("1000000"));
        lowP.setStock(2);

        Product highP = new Product();
        highP.setProductID(41);
        highP.setName("Máy Rửa Bát Bosch");
        highP.setCategory(cat);
        highP.setPrice(new BigDecimal("23990000"));
        highP.setStock(42);

        when(productRepository.findAll()).thenReturn(List.of(lowP, highP));
        when(productRepository.findForInventory(null)).thenReturn(List.of(lowP, highP));
        when(productRepository.findAllBestSellerStock()).thenReturn(List.of());
        when(stockHistoryRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(categoryService.getAll()).thenReturn(List.of(cat));

        Model model = new ExtendedModelMap();
        controller.inventory(null, "all", 5, null, 41, null, null, "ALL", null, null, 1, 10, 1, 10, 1, 5, model);

        @SuppressWarnings("unchecked")
        List<Product> displayed = (List<Product>) model.getAttribute("products");
        assertNotNull(displayed);
        assertEquals(41, displayed.get(0).getProductID(), "Updated product #41 must jump to row #1");
    }

    @Test
    void getProductStockHistory_returnsTimelineWithDateAndTime() {
        Product p = new Product();
        p.setProductID(41);
        p.setName("Máy Rửa Bát Bosch");
        p.setStock(17);

        StockHistory h = new StockHistory();
        h.setHistoryID(1);
        h.setProduct(p);
        h.setVariantName("Tiêu Chuẩn - Xám Titan");
        h.setActionType("RESTOCK");
        h.setQuantityChange(10);
        h.setBeforeStock(7);
        h.setAfterStock(17);
        h.setTotalProductStockAfter(47);
        h.setPerformedBy("admin");
        h.setNote("Nhập thêm +10 chiếc");
        h.setCreatedAt(LocalDateTime.of(2026, 12, 20, 1, 15, 30));

        when(productRepository.findById(41)).thenReturn(Optional.of(p));
        when(stockHistoryRepository.findByProduct_ProductIDOrderByCreatedAtDesc(41)).thenReturn(List.of(h));

        Map<String, Object> res = controller.getProductStockHistory(41);
        assertEquals(Boolean.TRUE, res.get("ok"));
        assertEquals(41, res.get("productId"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> entries = (List<Map<String, Object>>) res.get("entries");
        assertEquals(1, entries.size());
        assertEquals("20/12/2026", entries.get(0).get("date"));
        assertEquals("01:15:30", entries.get(0).get("time"));
        assertEquals(10, entries.get(0).get("quantityChange"));
    }

    @Test
    void exportStock_deductsVariantStockLogsExportAndBlocksOverExport() {
        Product tv = new Product();
        tv.setProductID(29);
        tv.setName("Tủ Lạnh Toshiba");
        tv.setStock(20);

        ProductVariant v1 = new ProductVariant();
        v1.setVariantID(101);
        v1.setVariantName("511 Lít - Bạc Thép");
        v1.setStock(9);

        ProductVariant v2 = new ProductVariant();
        v2.setVariantID(102);
        v2.setVariantName("596 Lít - Đen Nhám");
        v2.setStock(11);
        tv.setVariants(new ArrayList<>(List.of(v1, v2)));

        when(productRepository.findById(29)).thenReturn(Optional.of(tv));
        when(productVariantRepository.save(any(ProductVariant.class))).thenAnswer(i -> i.getArgument(0));
        when(productRepository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        // Exporting more than current stock (15 > 9) is blocked
        RedirectAttributesModelMap raOver = new RedirectAttributesModelMap();
        assertEquals("redirect:/admin/inventory?threshold=5&highlightId=29", controller.exportStock(29, 101, null, 15, 5, raOver));
        assertTrue(raOver.getFlashAttributes().containsKey("errorMessage"));
        assertEquals(9, v1.getStock());

        // Valid export (-4) deducts variant stock, syncs product total, and logs EXPORT history
        RedirectAttributesModelMap raOk = new RedirectAttributesModelMap();
        assertEquals("redirect:/admin/inventory?threshold=5&highlightId=29", controller.exportStock(29, 101, null, 4, 5, raOk));
        assertEquals(5, v1.getStock());
        assertEquals(16, tv.getStock());
        assertTrue(String.valueOf(raOk.getFlashAttributes().get("successMessage")).contains("#29"));
        ArgumentCaptor<StockHistory> cap = ArgumentCaptor.forClass(StockHistory.class);
        verify(stockHistoryRepository).save(cap.capture());
        assertEquals("EXPORT", cap.getValue().getActionType());
        assertEquals(-4, cap.getValue().getQuantityChange());
        assertEquals(9, cap.getValue().getBeforeStock());
        assertEquals(5, cap.getValue().getAfterStock());
    }
}
