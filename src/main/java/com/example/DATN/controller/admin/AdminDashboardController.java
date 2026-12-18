package com.example.DATN.controller.admin;

import com.example.DATN.dto.CategoryRevenueDTO;
import com.example.DATN.dto.CategoryShareDTO;
import com.example.DATN.dto.DailyRevenueDTO;
import com.example.DATN.dto.DashboardBestSellerDTO;
import com.example.DATN.dto.RecentOrderDTO;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductReview;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.UserRepository;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
public class AdminDashboardController {

    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private ProductReviewRepository reviewRepository;

    /** /admin/overview cũ -> chuyển về trang tổng quan duy nhất. */
    @GetMapping("/overview")
    public String overviewRedirect() {
        return "redirect:/admin/dashboard";
    }

    /** Trang tổng quan: số liệu thống kê & phân tích doanh số toàn diện (hỗ trợ lọc theo ngày). */
    @GetMapping("/dashboard")
    public String overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            Model model) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            LocalDate tmp = fromDate;
            fromDate = toDate;
            toDate = tmp;
        }

        final LocalDate filterFrom = fromDate;
        final LocalDate filterTo = toDate;
        boolean isFiltered = (filterFrom != null || filterTo != null);

        List<Order> allOrders = orderRepository.findAll().stream()
                .filter(o -> !o.isAwaitingCustomerCheckoutConfirm())
                .toList();
        List<Order> orders = isFiltered
                ? filterOrdersByDate(allOrders, filterFrom, filterTo)
                : allOrders;

        LocalDate today = LocalDate.now();
        Map<Integer, Payment> paymentMap = buildPaymentMap();

        // 1. Chỉ số Tài chính: Chỉ tính vào doanh thu khi đơn ĐÃ GIAO THÀNH CÔNG (COMPLETED) VÀ ĐÃ THANH TOÁN (SUCCESS/COMPLETED)
        BigDecimal completedRevenue = sumPaidRevenue(orders, paymentMap);

        BigDecimal pendingRevenue = orders.stream()
                .filter(o -> !"CANCELLED".equalsIgnoreCase(o.getStatus()) && !isPaidAndCompleted(o, paymentMap))
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal todayRevenue = allOrders.stream()
                .filter(o -> o.getOrderDate() != null && o.getOrderDate().toLocalDate().isEqual(today))
                .filter(o -> isPaidAndCompleted(o, paymentMap))
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // So sánh tăng trưởng doanh thu kỳ hiện tại với kỳ liền trước
        LocalDate compareEnd = (filterTo != null) ? filterTo : today;
        LocalDate compareStart = (filterFrom != null) ? filterFrom : compareEnd.minusDays(6);
        long spanDays = Math.max(1, ChronoUnit.DAYS.between(compareStart, compareEnd) + 1);
        LocalDate prevEnd = compareStart.minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(spanDays - 1);

        BigDecimal currentWindowRevenue = sumPaidRevenue(filterOrdersByDate(allOrders, compareStart, compareEnd), paymentMap);
        BigDecimal previousWindowRevenue = sumPaidRevenue(filterOrdersByDate(allOrders, prevStart, prevEnd), paymentMap);
        Double revenueGrowthPct = null;
        if (previousWindowRevenue.compareTo(BigDecimal.ZERO) > 0) {
            revenueGrowthPct = currentWindowRevenue.subtract(previousWindowRevenue)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(previousWindowRevenue, 1, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        // 2. Chỉ số Đơn hàng & Vận hành
        long totalOrders = orders.size();
        long pendingConfirmationOrders = orders.stream().filter(o -> "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus())).count();
        long pendingOrders = orders.stream().filter(o -> "PENDING".equalsIgnoreCase(o.getStatus())).count();
        long awaitingActionOrders = pendingConfirmationOrders + pendingOrders;
        long shippingOrders = orders.stream().filter(o -> "SHIPPING".equalsIgnoreCase(o.getStatus())).count();
        long completedOrders = orders.stream().filter(o -> "COMPLETED".equalsIgnoreCase(o.getStatus())).count();
        long paidCompletedOrders = orders.stream().filter(o -> isPaidAndCompleted(o, paymentMap)).count();
        long cancelledOrders = orders.stream().filter(o -> "CANCELLED".equalsIgnoreCase(o.getStatus())).count();

        double completionRate = totalOrders > 0
                ? Math.round(((double) completedOrders * 1000.0 / totalOrders)) / 10.0
                : 0.0;

        BigDecimal aov = paidCompletedOrders > 0
                ? completedRevenue.divide(BigDecimal.valueOf(paidCompletedOrders), 0, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // 3. Chỉ số Kho, Khách hàng & Đánh giá
        List<Product> activeProducts = productRepository.findAll().stream()
                .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                .toList();
        long totalProducts = activeProducts.size();
        long totalUsers = userRepository.count();
        long lowStockCount = activeProducts.stream()
                .filter(p -> p.getTotalVariantStock() <= 20)
                .count();

        List<ProductReview> allReviews = reviewRepository.findAll();
        long totalReviews = allReviews.size();
        long lowRatingReviews = allReviews.stream()
                .filter(r -> r.getRating() != null && r.getRating() <= 2)
                .count();
        double avgRating = allReviews.stream()
                .filter(r -> r.getRating() != null)
                .mapToInt(ProductReview::getRating)
                .average()
                .orElse(0.0);
        avgRating = Math.round(avgRating * 10.0) / 10.0;

        // 4. Biến động doanh thu theo ngày (mặc định 7 ngày gần nhất, hoặc theo khoảng lọc — gom nhóm 1 lần O(N))
        LocalDate chartEnd = (filterTo != null) ? filterTo : today;
        LocalDate chartStart = (filterFrom != null) ? filterFrom : chartEnd.minusDays(6);
        if (ChronoUnit.DAYS.between(chartStart, chartEnd) > 30) {
            chartStart = chartEnd.minusDays(30);
        }

        List<DailyRevenueDTO> dailyRevenues = buildDailyRevenues(orders, paymentMap, chartStart, chartEnd, today);
        DateTimeFormatter dFmt = DateTimeFormatter.ofPattern("dd/MM");
        String chartTitle = isFiltered
                ? "Biến động Doanh thu (" + chartStart.format(dFmt) + " - " + chartEnd.format(dFmt) + ")"
                : "Biến động Doanh thu 7 ngày gần nhất";

        // 5. Phân bổ doanh thu theo Danh mục sản phẩm (đồng bộ theo khoảng ngày lọc)
        LocalDateTime rangeStart = (filterFrom != null) ? filterFrom.atStartOfDay() : null;
        LocalDateTime rangeEndExclusive = (filterTo != null) ? filterTo.plusDays(1).atStartOfDay() : null;

        List<CategoryRevenueDTO> catRevenues = isFiltered
                ? productRepository.findActiveRevenueByCategoryByDateRange(rangeStart, rangeEndExclusive)
                : productRepository.findActiveRevenueByCategory();
        List<CategoryShareDTO> categoryShares = buildCategoryShares(catRevenues);

        // 6. Top 5 Sản phẩm Bán chạy nhất (đồng bộ theo khoảng ngày lọc & chỉ tính đơn đã hoàn thành + thanh toán)
        List<DashboardBestSellerDTO> bestSellers = isFiltered
                ? productRepository.findDashboardBestSellersByDateRange(rangeStart, rangeEndExclusive, PageRequest.of(0, 5))
                : productRepository.findDashboardBestSellers(PageRequest.of(0, 5));

        // 7. Thông tin thanh toán & Đơn hàng gần đây
        long codOrdersCount = orders.stream()
                .filter(o -> {
                    Payment p = paymentMap.get(o.getOrderID());
                    return p == null || "CASH".equalsIgnoreCase(p.getMethod());
                })
                .count();
        long vnpayOrdersCount = orders.stream()
                .filter(o -> {
                    Payment p = paymentMap.get(o.getOrderID());
                    return p != null && "VNPAY".equalsIgnoreCase(p.getMethod());
                })
                .count();

        List<Order> sortedOrders = orders.stream()
                .sorted(Comparator.comparing(Order::getOrderDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(6)
                .toList();

        List<RecentOrderDTO> recentOrders = sortedOrders.stream().map(o -> {
            String customerName = "Khách hàng #" + (o.getUser() != null ? o.getUser().getUserID() : "?");
            String customerPhone = "";
            if (o.getUser() != null) {
                if (o.getUser().getFullName() != null && !o.getUser().getFullName().isBlank()) {
                    customerName = o.getUser().getFullName();
                } else if (o.getUser().getUsername() != null) {
                    customerName = o.getUser().getUsername();
                }
                customerPhone = o.getUser().getPhone() != null ? o.getUser().getPhone() : "";
            }
            Payment p = paymentMap.get(o.getOrderID());
            String payMethod = (p != null && p.getMethod() != null) ? p.getMethod() : "CASH";
            String payStatus = isPaymentPaid(p) ? "ĐÃ THANH TOÁN" : "CHỜ THU TIỀN";

            return new RecentOrderDTO(
                    o.getOrderID(),
                    customerName,
                    customerPhone,
                    o.getOrderDate(),
                    o.getTotalAmount(),
                    payMethod,
                    payStatus,
                    o.getStatus()
            );
        }).toList();

        // Đẩy toàn bộ dữ liệu vào Model
        model.addAttribute("totalRevenue", completedRevenue);
        model.addAttribute("pendingRevenue", pendingRevenue);
        model.addAttribute("todayRevenue", todayRevenue);
        model.addAttribute("revenueGrowthPct", revenueGrowthPct);
        model.addAttribute("aov", aov);

        model.addAttribute("totalOrders", totalOrders);
        model.addAttribute("pendingConfirmationOrders", pendingConfirmationOrders);
        model.addAttribute("pendingOrders", pendingOrders);
        model.addAttribute("awaitingActionOrders", awaitingActionOrders);
        model.addAttribute("shippingOrders", shippingOrders);
        model.addAttribute("completedOrders", completedOrders);
        model.addAttribute("paidCompletedOrders", paidCompletedOrders);
        model.addAttribute("cancelledOrders", cancelledOrders);
        model.addAttribute("completionRate", completionRate);

        model.addAttribute("totalProducts", totalProducts);
        model.addAttribute("totalUsers", totalUsers);
        model.addAttribute("lowStockCount", lowStockCount);
        model.addAttribute("totalReviews", totalReviews);
        model.addAttribute("lowRatingReviews", lowRatingReviews);
        model.addAttribute("avgRating", avgRating);

        model.addAttribute("dailyRevenues", dailyRevenues);
        model.addAttribute("categoryShares", categoryShares);
        model.addAttribute("bestSellers", bestSellers);
        model.addAttribute("recentOrders", recentOrders);

        model.addAttribute("codOrdersCount", codOrdersCount);
        model.addAttribute("vnpayOrdersCount", vnpayOrdersCount);

        model.addAttribute("fromDate", filterFrom);
        model.addAttribute("toDate", filterTo);
        model.addAttribute("isFiltered", isFiltered);
        model.addAttribute("chartTitle", chartTitle);

        return "admin/dashboard";
    }

    /** Xuất báo cáo tổng quan Dashboard ra file CSV (UTF-8 BOM cho Excel). */
    @GetMapping("/dashboard/export")
    public ResponseEntity<byte[]> exportDashboardCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            LocalDate tmp = fromDate;
            fromDate = toDate;
            toDate = tmp;
        }

        boolean isFiltered = (fromDate != null || toDate != null);
        List<Order> allOrders = orderRepository.findAll().stream()
                .filter(o -> !o.isAwaitingCustomerCheckoutConfirm())
                .toList();
        List<Order> orders = isFiltered ? filterOrdersByDate(allOrders, fromDate, toDate) : allOrders;
        Map<Integer, Payment> paymentMap = buildPaymentMap();

        BigDecimal completedRevenue = sumPaidRevenue(orders, paymentMap);
        long completedOrders = orders.stream().filter(o -> "COMPLETED".equalsIgnoreCase(o.getStatus())).count();
        long cancelledOrders = orders.stream().filter(o -> "CANCELLED".equalsIgnoreCase(o.getStatus())).count();

        LocalDate today = LocalDate.now();
        LocalDate chartEnd = (toDate != null) ? toDate : today;
        LocalDate chartStart = (fromDate != null) ? fromDate : chartEnd.minusDays(6);
        if (ChronoUnit.DAYS.between(chartStart, chartEnd) > 30) {
            chartStart = chartEnd.minusDays(30);
        }
        List<DailyRevenueDTO> dailyRevenues = buildDailyRevenues(orders, paymentMap, chartStart, chartEnd, today);

        LocalDateTime rangeStart = (fromDate != null) ? fromDate.atStartOfDay() : null;
        LocalDateTime rangeEndExclusive = (toDate != null) ? toDate.plusDays(1).atStartOfDay() : null;
        List<CategoryRevenueDTO> catRevenues = isFiltered
                ? productRepository.findActiveRevenueByCategoryByDateRange(rangeStart, rangeEndExclusive)
                : productRepository.findActiveRevenueByCategory();
        List<CategoryShareDTO> categoryShares = buildCategoryShares(catRevenues);

        DateTimeFormatter dFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        String rangeText = isFiltered
                ? (fromDate != null ? fromDate.format(dFmt) : "...") + " - " + (toDate != null ? toDate.format(dFmt) : "...")
                : "Toan bo thoi gian";

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("BAO CAO TONG QUAN DASHBOARD - FLAREHUB\n");
        sb.append("Khoang thoi gian,").append(csvEscape(rangeText)).append('\n');
        sb.append("Doanh thu thuc te (VND),").append(completedRevenue.toPlainString()).append('\n');
        sb.append("Tong don hang,").append(orders.size()).append('\n');
        sb.append("Don hoan thanh,").append(completedOrders).append('\n');
        sb.append("Don da huy,").append(cancelledOrders).append("\n\n");

        sb.append("BIEN DONG DOANH THU THEO NGAY\n");
        sb.append("Ngay,So don hang,Doanh thu thuc te (VND)\n");
        for (DailyRevenueDTO d : dailyRevenues) {
            sb.append(d.date().format(dFmt)).append(',')
                    .append(d.orderCount()).append(',')
                    .append(d.revenue().toPlainString()).append('\n');
        }

        sb.append("\nDOANH THU THEO DANH MUC\n");
        sb.append("Danh muc,So luong ban,Doanh thu (VND),Ty trong (%)\n");
        for (CategoryShareDTO c : categoryShares) {
            sb.append(csvEscape(c.categoryName())).append(',')
                    .append(c.totalQuantity()).append(',')
                    .append(c.totalRevenue().toPlainString()).append(',')
                    .append(c.percentage()).append('\n');
        }

        String fileName = "bao-cao-tong-quan-" + today.format(FILE_DATE_FMT) + ".csv";
        byte[] content = sb.toString().getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(content);
    }

    private List<Order> filterOrdersByDate(List<Order> source, LocalDate from, LocalDate to) {
        return source.stream()
                .filter(o -> {
                    if (o.getOrderDate() == null) return false;
                    LocalDate d = o.getOrderDate().toLocalDate();
                    if (from != null && d.isBefore(from)) return false;
                    if (to != null && d.isAfter(to)) return false;
                    return true;
                })
                .toList();
    }

    private Map<Integer, Payment> buildPaymentMap() {
        List<Payment> payments = paymentRepository.findAll();
        return payments.stream()
                .filter(p -> p.getOrder() != null)
                .collect(Collectors.toMap(p -> p.getOrder().getOrderID(), p -> p, (p1, p2) -> p1));
    }

    private BigDecimal sumPaidRevenue(List<Order> orders, Map<Integer, Payment> paymentMap) {
        return orders.stream()
                .filter(o -> isPaidAndCompleted(o, paymentMap))
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<DailyRevenueDTO> buildDailyRevenues(
            List<Order> orders, Map<Integer, Payment> paymentMap,
            LocalDate chartStart, LocalDate chartEnd, LocalDate today) {

        Map<LocalDate, BigDecimal> revenueByDay = new HashMap<>();
        Map<LocalDate, Long> orderCountByDay = new HashMap<>();
        for (Order o : orders) {
            if (o.getOrderDate() == null) continue;
            LocalDate d = o.getOrderDate().toLocalDate();
            if (d.isBefore(chartStart) || d.isAfter(chartEnd)) continue;
            orderCountByDay.merge(d, 1L, Long::sum);
            if (isPaidAndCompleted(o, paymentMap) && o.getTotalAmount() != null) {
                revenueByDay.merge(d, o.getTotalAmount(), BigDecimal::add);
            }
        }

        List<LocalDate> chartDays = new ArrayList<>();
        BigDecimal maxDaily = BigDecimal.ZERO;
        for (LocalDate d = chartStart; !d.isAfter(chartEnd); d = d.plusDays(1)) {
            chartDays.add(d);
            BigDecimal rev = revenueByDay.getOrDefault(d, BigDecimal.ZERO);
            if (rev.compareTo(maxDaily) > 0) {
                maxDaily = rev;
            }
        }

        DateTimeFormatter dFmt = DateTimeFormatter.ofPattern("dd/MM");
        String[] dayNames = {"CN", "T2", "T3", "T4", "T5", "T6", "T7"};
        List<DailyRevenueDTO> dailyRevenues = new ArrayList<>(chartDays.size());
        for (LocalDate day : chartDays) {
            BigDecimal dayRev = revenueByDay.getOrDefault(day, BigDecimal.ZERO);
            long dayCount = orderCountByDay.getOrDefault(day, 0L);

            String label = day.isEqual(today)
                    ? "Hôm nay"
                    : (chartDays.size() <= 7 ? dayNames[day.getDayOfWeek().getValue() % 7] : day.format(dFmt));

            int heightPct = 0;
            if (dayRev.compareTo(BigDecimal.ZERO) > 0 && maxDaily.compareTo(BigDecimal.ZERO) > 0) {
                heightPct = Math.max(12, dayRev.multiply(BigDecimal.valueOf(100))
                        .divide(maxDaily, 0, RoundingMode.HALF_UP).intValue());
            }

            dailyRevenues.add(new DailyRevenueDTO(label, day.format(dFmt), day, dayRev, dayCount, heightPct));
        }
        return dailyRevenues;
    }

    private List<CategoryShareDTO> buildCategoryShares(List<CategoryRevenueDTO> catRevenues) {
        BigDecimal totalCatRevenue = catRevenues.stream()
                .map(CategoryRevenueDTO::totalRevenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String[] palette = {"#D70018", "#2563EB", "#16A34A", "#EA580C", "#8B5CF6", "#06B6D4", "#EC4899"};
        List<CategoryShareDTO> categoryShares = new ArrayList<>();
        for (int i = 0; i < catRevenues.size(); i++) {
            CategoryRevenueDTO c = catRevenues.get(i);
            double pct = totalCatRevenue.compareTo(BigDecimal.ZERO) > 0
                    ? c.totalRevenue().multiply(BigDecimal.valueOf(100))
                            .divide(totalCatRevenue, 1, RoundingMode.HALF_UP).doubleValue()
                    : 0.0;
            categoryShares.add(new CategoryShareDTO(
                    c.categoryName(),
                    c.totalQuantity(),
                    c.totalRevenue(),
                    pct,
                    palette[i % palette.length]
            ));
        }
        return categoryShares;
    }

    private boolean isPaymentPaid(Payment payment) {
        return payment != null && ("SUCCESS".equalsIgnoreCase(payment.getStatus())
                || "COMPLETED".equalsIgnoreCase(payment.getStatus()));
    }

    private boolean isPaidAndCompleted(Order order, Map<Integer, Payment> paymentMap) {
        if (order == null || !"COMPLETED".equalsIgnoreCase(order.getStatus())) {
            return false;
        }
        return isPaymentPaid(paymentMap.get(order.getOrderID()));
    }

    private String csvEscape(String value) {
        if (value == null) return "";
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
