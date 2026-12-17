/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.example.DATN.controller.admin;

/**
 *
 * @author LENOVO
 */

import com.example.DATN.dto.BestSellerDTO;
import com.example.DATN.dto.CategoryRevenueDTO;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.service.CategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Controller
@RequestMapping("/admin/best-sellers")
public class AdminBestSellerController {

    private static final DateTimeFormatter DISPLAY_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryService categoryService;

    private record DateRangeResolution(
            String period,
            LocalDate refDate,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime start,
            LocalDateTime end,
            String rangeLabel
    ) {}

    private DateRangeResolution resolveRange(String period, LocalDate date, LocalDate from, LocalDate to) {
        LocalDate ref = (date != null) ? date : LocalDate.now();
        LocalDate startDate = null;
        LocalDate endDate = null; // tính cả ngày này
        String normalizedPeriod = (period == null) ? "all" : period.trim().toLowerCase();

        switch (normalizedPeriod) {
            case "day":
                startDate = ref;
                endDate = ref;
                break;
            case "week":
                startDate = ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                endDate = startDate.plusDays(6);
                break;
            case "month":
                startDate = ref.with(TemporalAdjusters.firstDayOfMonth());
                endDate = ref.with(TemporalAdjusters.lastDayOfMonth());
                break;
            case "year":
                startDate = ref.with(TemporalAdjusters.firstDayOfYear());
                endDate = ref.with(TemporalAdjusters.lastDayOfYear());
                break;
            case "custom":
                startDate = from;
                endDate = to;
                if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
                    LocalDate tmp = startDate;
                    startDate = endDate;
                    endDate = tmp;
                }
                break;
            default:
                normalizedPeriod = "all";
                break;
        }

        LocalDateTime start = (startDate != null ? startDate : LocalDate.of(2000, 1, 1)).atStartOfDay();
        LocalDateTime end = (endDate != null ? endDate : LocalDate.of(2100, 1, 1)).plusDays(1).atStartOfDay();

        String rangeLabel;
        if (startDate == null && endDate == null) {
            rangeLabel = "Toàn bộ thời gian";
        } else if (startDate != null && startDate.equals(endDate)) {
            rangeLabel = "Ngày " + startDate.format(DISPLAY_DATE_FMT);
        } else {
            rangeLabel = (startDate != null ? startDate.format(DISPLAY_DATE_FMT) : "...")
                    + " → "
                    + (endDate != null ? endDate.format(DISPLAY_DATE_FMT) : "...");
        }

        return new DateRangeResolution(normalizedPeriod, ref, startDate, endDate, start, end, rangeLabel);
    }

    @GetMapping
    public String stats(@RequestParam(defaultValue = "all") String period,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                        @RequestParam(required = false) Integer categoryId,
                        @RequestParam(defaultValue = "10") Integer limit,
                        Model model) {

        DateRangeResolution range = resolveRange(period, date, from, to);
        int safeLimit = (limit == null) ? 10 : Math.max(1, Math.min(limit, 100));

        List<CategoryRevenueDTO> revenueByCategory = productRepository.findRevenueByCategory(range.start(), range.end());
        BigDecimal totalRevenue = revenueByCategory.stream()
                .map(CategoryRevenueDTO::totalRevenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long totalUnitsSold = revenueByCategory.stream()
                .mapToLong(c -> c.totalQuantity() != null ? c.totalQuantity() : 0L)
                .sum();

        List<BestSellerDTO> stats = productRepository.findBestSellerStats(
                range.start(), range.end(), categoryId, PageRequest.of(0, safeLimit));

        model.addAttribute("revenueByCategory", revenueByCategory);
        model.addAttribute("totalRevenue", totalRevenue);
        model.addAttribute("totalUnitsSold", totalUnitsSold);
        model.addAttribute("stats", stats);
        model.addAttribute("categories", categoryService.getAll());
        model.addAttribute("period", range.period());
        model.addAttribute("refDate", range.refDate());
        model.addAttribute("from", "custom".equals(range.period()) ? range.startDate() : from);
        model.addAttribute("to", "custom".equals(range.period()) ? range.endDate() : to);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("limit", safeLimit);
        model.addAttribute("rangeLabel", range.rangeLabel());
        return "admin/best-seller";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(defaultValue = "all") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(defaultValue = "10") Integer limit) {

        DateRangeResolution range = resolveRange(period, date, from, to);
        int safeLimit = (limit == null) ? 10 : Math.max(1, Math.min(limit, 100));

        List<BestSellerDTO> stats = productRepository.findBestSellerStats(
                range.start(), range.end(), categoryId, PageRequest.of(0, safeLimit));
        List<CategoryRevenueDTO> revenueByCategory = productRepository.findRevenueByCategory(range.start(), range.end());
        BigDecimal totalRevenue = revenueByCategory.stream()
                .map(CategoryRevenueDTO::totalRevenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // UTF-8 BOM để Excel hiển thị đúng tiếng Việt
        sb.append("BAO CAO THONG KE BAN CHAY & DOANH SO\n");
        sb.append("Ky bao cao,").append(csvEscape(range.rangeLabel())).append('\n');
        sb.append("Tong doanh thu (VND),").append(totalRevenue.toPlainString()).append("\n\n");

        sb.append("TOP SAN PHAM BAN CHAY\n");
        sb.append("Hang,Ma SP,Ten san pham,Danh muc,So luong ban,Doanh thu (VND)\n");
        int rank = 1;
        for (BestSellerDTO s : stats) {
            sb.append(rank++).append(',')
                    .append(s.productId()).append(',')
                    .append(csvEscape(s.name())).append(',')
                    .append(csvEscape(s.categoryName())).append(',')
                    .append(s.totalQuantity()).append(',')
                    .append(s.totalRevenue() != null ? s.totalRevenue().toPlainString() : "0")
                    .append('\n');
        }

        sb.append("\nDOANH THU THEO DANH MUC\n");
        sb.append("Danh muc,So luong ban,Doanh thu (VND),Ty trong (%)\n");
        for (CategoryRevenueDTO c : revenueByCategory) {
            BigDecimal rev = c.totalRevenue() != null ? c.totalRevenue() : BigDecimal.ZERO;
            String pct = totalRevenue.compareTo(BigDecimal.ZERO) > 0
                    ? rev.multiply(BigDecimal.valueOf(100)).divide(totalRevenue, 1, RoundingMode.HALF_UP).toPlainString()
                    : "0.0";
            sb.append(csvEscape(c.categoryName())).append(',')
                    .append(c.totalQuantity()).append(',')
                    .append(rev.toPlainString()).append(',')
                    .append(pct).append('\n');
        }

        String fileName = "thong-ke-ban-chay-" + LocalDate.now().format(FILE_DATE_FMT) + ".csv";
        byte[] content = sb.toString().getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(content);
    }

    private String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = value;
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                sanitized = "'" + sanitized;
            }
        }
        if (sanitized.contains(",") || sanitized.contains("\"") || sanitized.contains("\n") || sanitized.contains("\r")) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }
}
