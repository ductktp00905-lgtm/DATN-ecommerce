package com.example.DATN.controller.admin;

import com.example.DATN.entity.ImportReceipt;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.User;
import com.example.DATN.repository.ImportReceiptRepository;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Báo cáo Tài chính: Doanh thu, Chi phí nhập kho, Chiết khấu Voucher, Lợi nhuận ước tính
 * & Hiệu suất doanh số theo nhân viên + Xuất Excel (CSV UTF-8).
 */
@Controller
@RequestMapping("/admin/revenue")
public class AdminRevenueController {

    private static final DateTimeFormatter DAY_LABEL_FMT = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter CSV_DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public record RevenueBar(String label, BigDecimal amount, int orderCount, int heightPct) {}

    public record StaffSalesRow(String staffName, String role, int completedOrders, BigDecimal revenue) {}

    @Autowired
    private OrderRepository orderRepository;

    @Autowired(required = false)
    private PaymentRepository paymentRepository;

    @Autowired(required = false)
    private ImportReceiptRepository importReceiptRepository;

    private LocalDate[] resolveDateRange(String period, LocalDate fromDate, LocalDate toDate) {
        LocalDate today = LocalDate.now();
        if (fromDate != null || toDate != null) {
            LocalDate start = fromDate != null ? fromDate : LocalDate.of(2020, 1, 1);
            LocalDate end = toDate != null ? toDate : today;
            if (start.isAfter(end)) {
                LocalDate tmp = start;
                start = end;
                end = tmp;
            }
            return new LocalDate[]{start, end};
        }
        String p = period != null ? period.trim().toLowerCase() : "all";
        return switch (p) {
            case "week" -> new LocalDate[]{today.minusDays(6), today};
            case "month" -> new LocalDate[]{today.withDayOfMonth(1), today};
            case "year" -> new LocalDate[]{today.withDayOfYear(1), today};
            default -> new LocalDate[]{null, null};
        };
    }

    private List<Order> filterCompletedOrders(LocalDate start, LocalDate end) {
        List<Order> all = orderRepository.findAll();
        return all.stream()
                .filter(Order::isVisibleInAdmin)
                .filter(o -> "COMPLETED".equalsIgnoreCase(o.getStatus()))
                .filter(o -> {
                    if (o.getOrderDate() == null) return start == null && end == null;
                    LocalDate d = o.getOrderDate().toLocalDate();
                    if (start != null && d.isBefore(start)) return false;
                    if (end != null && d.isAfter(end)) return false;
                    return true;
                })
                .sorted(Comparator.comparing(Order::getOrderDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private List<ImportReceipt> filterImportReceipts(LocalDate start, LocalDate end) {
        if (importReceiptRepository == null) return List.of();
        return importReceiptRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(r -> {
                    if (r.getCreatedAt() == null) return start == null && end == null;
                    LocalDate d = r.getCreatedAt().toLocalDate();
                    if (start != null && d.isBefore(start)) return false;
                    if (end != null && d.isAfter(end)) return false;
                    return true;
                })
                .toList();
    }

    @GetMapping
    public String report(@RequestParam(required = false, defaultValue = "all") String period,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
                         Model model) {
        LocalDate[] range = resolveDateRange(period, fromDate, toDate);
        LocalDate start = range[0];
        LocalDate end = range[1];

        List<Order> completedOrders = filterCompletedOrders(start, end);
        List<ImportReceipt> receipts = filterImportReceipts(start, end);

        BigDecimal totalRevenue = completedOrders.stream()
                .map(o -> o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalDiscount = completedOrders.stream()
                .map(o -> o.getDiscountAmount() != null ? o.getDiscountAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalImportCost = receipts.stream()
                .map(r -> r.getTotalAmount() != null ? r.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Lợi nhuận gộp ước tính (biên lợi nhuận bán lẻ điện máy ~25% trên doanh thu sau chiết khấu)
        BigDecimal estimatedGrossProfit = totalRevenue.multiply(new BigDecimal("0.25"))
                .setScale(0, RoundingMode.HALF_UP);
        // Dòng tiền thuần = Doanh thu thu về - Chi phí nhập kho thực tế trong kỳ
        BigDecimal netCashFlow = totalRevenue.subtract(totalImportCost);

        BigDecimal avgOrderValue = completedOrders.isEmpty()
                ? BigDecimal.ZERO
                : totalRevenue.divide(BigDecimal.valueOf(completedOrders.size()), 0, RoundingMode.HALF_UP);

        // Phân tích phương thức thanh toán (COD vs VNPay)
        BigDecimal codRevenue = BigDecimal.ZERO;
        BigDecimal vnpayRevenue = BigDecimal.ZERO;
        int codCount = 0;
        int vnpayCount = 0;
        Map<Integer, String> payMethodByOrder = new HashMap<>();
        if (paymentRepository != null) {
            for (Payment p : paymentRepository.findAll()) {
                if (p.getOrder() != null && p.getOrder().getOrderID() != null && p.getMethod() != null) {
                    payMethodByOrder.put(p.getOrder().getOrderID(), p.getMethod());
                }
            }
        }
        for (Order o : completedOrders) {
            BigDecimal amt = o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO;
            String m = payMethodByOrder.getOrDefault(o.getOrderID(), "CASH");
            if ("VNPAY".equalsIgnoreCase(m)) {
                vnpayRevenue = vnpayRevenue.add(amt);
                vnpayCount++;
            } else {
                codRevenue = codRevenue.add(amt);
                codCount++;
            }
        }
        int totalPayCount = codCount + vnpayCount;
        int vnpayPct = totalPayCount > 0 ? Math.round((vnpayCount * 100f) / totalPayCount) : 0;
        int codPct = totalPayCount > 0 ? (100 - vnpayPct) : 0;

        // Biểu đồ cột doanh thu theo ngày (12 ngày có giao dịch gần nhất)
        Map<LocalDate, BigDecimal> dailyRev = new TreeMap<>();
        Map<LocalDate, Integer> dailyCnt = new TreeMap<>();
        for (Order o : completedOrders) {
            LocalDate d = o.getOrderDate() != null ? o.getOrderDate().toLocalDate() : LocalDate.now();
            BigDecimal amt = o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO;
            dailyRev.merge(d, amt, BigDecimal::add);
            dailyCnt.merge(d, 1, Integer::sum);
        }
        List<LocalDate> dates = new ArrayList<>(dailyRev.keySet());
        if (dates.size() > 12) {
            dates = dates.subList(dates.size() - 12, dates.size());
        }
        BigDecimal maxDayRev = dates.stream()
                .map(d -> dailyRev.getOrDefault(d, BigDecimal.ZERO))
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ONE);
        if (maxDayRev.compareTo(BigDecimal.ZERO) <= 0) {
            maxDayRev = BigDecimal.ONE;
        }
        List<RevenueBar> chartBars = new ArrayList<>();
        for (LocalDate d : dates) {
            BigDecimal amt = dailyRev.getOrDefault(d, BigDecimal.ZERO);
            int pct = amt.multiply(BigDecimal.valueOf(100))
                    .divide(maxDayRev, 0, RoundingMode.HALF_UP)
                    .intValue();
            chartBars.add(new RevenueBar(d.format(DAY_LABEL_FMT), amt, dailyCnt.getOrDefault(d, 0), Math.max(8, pct)));
        }

        // Hiệu suất doanh số theo nhân viên phụ trách
        Map<String, StaffSalesRow> staffMap = new LinkedHashMap<>();
        for (Order o : completedOrders) {
            User st = o.getAssignedStaff();
            String key = st != null ? ("U_" + st.getUserID()) : "UNASSIGNED";
            String name = st != null
                    ? ((st.getFullName() != null && !st.getFullName().isBlank()) ? st.getFullName() : st.getUsername())
                    : "Chưa phân công";
            String role = st != null && st.getRole() != null ? st.getRole() : "—";
            BigDecimal amt = o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO;
            StaffSalesRow cur = staffMap.get(key);
            if (cur == null) {
                staffMap.put(key, new StaffSalesRow(name, role, 1, amt));
            } else {
                staffMap.put(key, new StaffSalesRow(name, role, cur.completedOrders() + 1, cur.revenue().add(amt)));
            }
        }
        List<StaffSalesRow> staffSales = staffMap.values().stream()
                .sorted(Comparator.comparing(StaffSalesRow::revenue).reversed())
                .toList();

        model.addAttribute("period", (fromDate != null || toDate != null) ? "custom" : period);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("completedOrderCount", completedOrders.size());
        model.addAttribute("importReceiptCount", receipts.size());
        model.addAttribute("totalRevenue", totalRevenue);
        model.addAttribute("totalImportCost", totalImportCost);
        model.addAttribute("totalDiscount", totalDiscount);
        model.addAttribute("estimatedGrossProfit", estimatedGrossProfit);
        model.addAttribute("netCashFlow", netCashFlow);
        model.addAttribute("avgOrderValue", avgOrderValue);
        model.addAttribute("codRevenue", codRevenue);
        model.addAttribute("vnpayRevenue", vnpayRevenue);
        model.addAttribute("codCount", codCount);
        model.addAttribute("vnpayCount", vnpayCount);
        model.addAttribute("codPct", codPct);
        model.addAttribute("vnpayPct", vnpayPct);
        model.addAttribute("chartBars", chartBars);
        model.addAttribute("staffSales", staffSales);
        return "admin/revenue-report";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false, defaultValue = "all") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        LocalDate[] range = resolveDateRange(period, fromDate, toDate);
        List<Order> completedOrders = filterCompletedOrders(range[0], range[1]);

        StringBuilder csv = new StringBuilder();
        csv.append('\uFEFF'); // UTF-8 BOM để Excel hiển thị chuẩn tiếng Việt
        csv.append("MaDon,NgayDat,KhachHang,NhanVienPhuTrach,GiamGiaVoucher,ThanhTien,TrangThai\n");
        for (Order o : completedOrders) {
            String dt = o.getOrderDate() != null ? o.getOrderDate().format(CSV_DT_FMT) : "";
            String cust = (o.getUser() != null && o.getUser().getFullName() != null)
                    ? o.getUser().getFullName().replace(",", " ") : "Khach hang";
            String staff = (o.getAssignedStaff() != null && o.getAssignedStaff().getFullName() != null)
                    ? o.getAssignedStaff().getFullName().replace(",", " ") : "Chua phan cong";
            BigDecimal disc = o.getDiscountAmount() != null ? o.getDiscountAmount() : BigDecimal.ZERO;
            BigDecimal tot = o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO;
            csv.append("#").append(o.getOrderID()).append(',')
                    .append(dt).append(',')
                    .append(cust).append(',')
                    .append(staff).append(',')
                    .append(disc.toBigInteger()).append(',')
                    .append(tot.toBigInteger()).append(',')
                    .append("HOAN_THANH\n");
        }

        String fileName = "bao-cao-doanh-thu-flarehub-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }
}
