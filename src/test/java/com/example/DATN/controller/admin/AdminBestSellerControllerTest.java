package com.example.DATN.controller.admin;

import com.example.DATN.dto.BestSellerDTO;
import com.example.DATN.dto.CategoryRevenueDTO;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.service.CategoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBestSellerControllerTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryService categoryService;

    @InjectMocks
    private AdminBestSellerController controller;

    @Test
    void stats_dayPeriod_queriesExactSingleDay() {
        LocalDate ref = LocalDate.of(2026, 12, 18);
        when(categoryService.getAll()).thenReturn(List.of());
        when(productRepository.findRevenueByCategory(any(), any())).thenReturn(List.of(
                new CategoryRevenueDTO("Tivi", 3L, new BigDecimal("30000000"))
        ));
        when(productRepository.findBestSellerStats(any(), any(), eq(null), any(Pageable.class))).thenReturn(List.of(
                new BestSellerDTO(1, "Smart TV 4K", "Tivi", 3L, new BigDecimal("30000000"))
        ));

        Model model = new ExtendedModelMap();
        String view = controller.stats("day", ref, null, null, null, 10, model);

        assertEquals("admin/best-seller", view);
        assertEquals("day", model.getAttribute("period"));
        assertEquals("Ngày 18/12/2026", model.getAttribute("rangeLabel"));
        assertEquals(new BigDecimal("30000000"), model.getAttribute("totalRevenue"));
        assertEquals(3L, model.getAttribute("totalUnitsSold"));

        ArgumentCaptor<LocalDateTime> startCap = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> endCap = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(productRepository).findRevenueByCategory(startCap.capture(), endCap.capture());
        assertEquals(ref.atStartOfDay(), startCap.getValue());
        assertEquals(ref.plusDays(1).atStartOfDay(), endCap.getValue());
    }

    @Test
    void stats_customPeriod_swapsInvertedDates() {
        LocalDate from = LocalDate.of(2026, 12, 20);
        LocalDate to = LocalDate.of(2026, 12, 10);
        when(categoryService.getAll()).thenReturn(List.of());
        when(productRepository.findRevenueByCategory(any(), any())).thenReturn(List.of());
        when(productRepository.findBestSellerStats(any(), any(), eq(null), any(Pageable.class))).thenReturn(List.of());

        Model model = new ExtendedModelMap();
        controller.stats("custom", null, from, to, null, 10, model);

        assertEquals("custom", model.getAttribute("period"));
        assertEquals(to, model.getAttribute("from"));
        assertEquals(from, model.getAttribute("to"));
        assertEquals("10/12/2026 → 20/12/2026", model.getAttribute("rangeLabel"));
    }

    @Test
    void exportCsv_returnsUtf8BomAndEscapesFormulaCells() {
        when(productRepository.findBestSellerStats(any(), any(), eq(null), any(Pageable.class))).thenReturn(List.of(
                new BestSellerDTO(1, "=SUM(A1:A2)", "Tivi", 2L, new BigDecimal("10000000"))
        ));
        when(productRepository.findRevenueByCategory(any(), any())).thenReturn(List.of(
                new CategoryRevenueDTO("Tivi", 2L, new BigDecimal("10000000"))
        ));

        ResponseEntity<byte[]> resp = controller.exportCsv("all", null, null, null, null, 10);

        assertEquals(200, resp.getStatusCode().value());
        assertNotNull(resp.getBody());
        String csv = new String(resp.getBody(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("'=SUM(A1:A2)"));
        assertTrue(csv.contains("100.0"));
    }
}
