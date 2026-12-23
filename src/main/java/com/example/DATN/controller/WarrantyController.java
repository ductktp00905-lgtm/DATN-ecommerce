package com.example.DATN.controller;

import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderDetail;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.User;
import com.example.DATN.entity.UserAddress;
import com.example.DATN.entity.WarrantyRequest;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.UserAddressRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WarrantyRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Trang Tra cứu bảo hành điện tử & Gửi yêu cầu bảo hành / Đổi mới 1-1 trong 30 ngày cho khách hàng.
 */
@Controller
@RequestMapping("/warranty")
public class WarrantyController {

    private static final int DEFAULT_WARRANTY_MONTHS = 24;
    private static final int EXCHANGE_30_DAYS = 30;
    private static final Pattern PHONE_PATTERN = Pattern.compile("(0\\d{8,10})");

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WarrantyRequestRepository warrantyRequestRepository;

    @Autowired(required = false)
    private UserAddressRepository userAddressRepository;

    public record WarrantyDeviceItem(
            Integer orderId,
            Integer productId,
            String productName,
            String productImage,
            String variantInfo,
            Integer quantity,
            LocalDateTime purchaseDate,
            LocalDateTime warrantyExpiry,
            int warrantyMonths,
            boolean underWarranty,
            long remainingWarrantyDays,
            boolean exchange30Eligible,
            long remainingExchangeDays,
            String customerName,
            String customerPhone
    ) {}

    private User resolveLoggedInUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return userRepository.findByUsername(auth.getName()).orElse(null);
    }

    private String extractPhoneFromOrder(Order order) {
        if (order == null) return "";
        if (order.getShippingAddress() != null) {
            Matcher m = PHONE_PATTERN.matcher(order.getShippingAddress());
            if (m.find()) {
                return m.group(1);
            }
        }
        if (order.getUser() != null && order.getUser().getPhone() != null && !order.getUser().getPhone().isBlank()) {
            return order.getUser().getPhone().trim();
        }
        return "";
    }

    private String extractCustomerNameFromOrder(Order order) {
        if (order == null) return "Khách hàng";
        if (order.getUser() != null) {
            if (order.getUser().getFullName() != null && !order.getUser().getFullName().isBlank()) {
                return order.getUser().getFullName().trim();
            }
            if (order.getUser().getUsername() != null && !order.getUser().getUsername().isBlank()) {
                return order.getUser().getUsername().trim();
            }
        }
        return "Khách hàng";
    }

    private String normalizeDigits(String input) {
        if (input == null) return "";
        return input.replaceAll("[^0-9]", "");
    }

    @GetMapping
    public String warrantyPage(@RequestParam(required = false) String query,
                               Authentication auth,
                               Model model) {
        User currentUser = resolveLoggedInUser(auth);
        String cleanQuery = query != null ? query.trim() : "";
        boolean hasSearched = !cleanQuery.isEmpty();

        List<Order> matchedOrders = new ArrayList<>();
        Map<Integer, WarrantyRequest> claimMap = new LinkedHashMap<>();

        if (hasSearched) {
            String digits = normalizeDigits(cleanQuery);
            boolean looksLikeOrderId = cleanQuery.startsWith("#") || (!digits.isEmpty() && digits.length() <= 7 && !digits.startsWith("0"));

            if (looksLikeOrderId && !digits.isEmpty()) {
                try {
                    Integer oid = Integer.valueOf(digits);
                    orderRepository.findById(oid).ifPresent(o -> {
                        if ("COMPLETED".equalsIgnoreCase(o.getStatus()) && o.isVisibleInAdmin()) {
                            matchedOrders.add(o);
                        }
                    });
                    for (WarrantyRequest wr : warrantyRequestRepository.findByOrder_OrderIDOrderByCreatedAtDesc(oid)) {
                        claimMap.put(wr.getWarrantyID(), wr);
                    }
                } catch (NumberFormatException ignored) {
                }
            }

            if (matchedOrders.isEmpty() && digits.length() >= 8) {
                List<Order> completedOrders = orderRepository.findByStatusOrderByOrderDateDesc("COMPLETED");
                for (Order o : completedOrders) {
                    if (!o.isVisibleInAdmin()) continue;
                    String addrDigits = normalizeDigits(o.getShippingAddress());
                    String userPhoneDigits = o.getUser() != null ? normalizeDigits(o.getUser().getPhone()) : "";
                    if (addrDigits.contains(digits) || (!userPhoneDigits.isEmpty() && userPhoneDigits.contains(digits))) {
                        matchedOrders.add(o);
                    }
                }
                for (WarrantyRequest wr : warrantyRequestRepository.findByCustomerPhoneContainingOrderByCreatedAtDesc(digits)) {
                    claimMap.put(wr.getWarrantyID(), wr);
                }
            }
        } else if (currentUser != null) {
            List<Order> userOrders = orderRepository.findOrdersForCustomerOrBehalf(currentUser.getUserID());
            for (Order o : userOrders) {
                if ("COMPLETED".equalsIgnoreCase(o.getStatus()) && o.isVisibleInAdmin()) {
                    matchedOrders.add(o);
                }
            }
            for (WarrantyRequest wr : warrantyRequestRepository.findByUser_UserIDOrderByCreatedAtDesc(currentUser.getUserID())) {
                claimMap.put(wr.getWarrantyID(), wr);
            }
        }

        LocalDateTime now = LocalDateTime.now();
        List<WarrantyDeviceItem> devices = new ArrayList<>();
        Set<Integer> seenOrderIds = new LinkedHashSet<>();
        for (Order o : matchedOrders) {
            if (o.getOrderID() == null || !seenOrderIds.add(o.getOrderID())) continue;
            LocalDateTime purchaseDate = o.getOrderDate() != null ? o.getOrderDate() : now;
            LocalDateTime expiry = purchaseDate.plusMonths(DEFAULT_WARRANTY_MONTHS);
            LocalDateTime exchangeDeadline = purchaseDate.plusDays(EXCHANGE_30_DAYS);
            long remWarranty = Math.max(0L, ChronoUnit.DAYS.between(now, expiry));
            long remExchange = Math.max(0L, ChronoUnit.DAYS.between(now, exchangeDeadline));
            boolean underWarranty = expiry.isAfter(now);
            boolean exchangeEligible = exchangeDeadline.isAfter(now);
            String cName = extractCustomerNameFromOrder(o);
            String cPhone = extractPhoneFromOrder(o);

            if (o.getOrderDetails() != null) {
                for (OrderDetail d : o.getOrderDetails()) {
                    if (d.getProduct() == null) continue;
                    Product p = d.getProduct();
                    String img = p.getImageURL();
                    if (d.getVariantID() != null && p.getVariants() != null) {
                        for (var v : p.getVariants()) {
                            if (d.getVariantID().equals(v.getVariantID())
                                    && v.getImageURL() != null && !v.getImageURL().isBlank()) {
                                img = v.getImageURL();
                                break;
                            }
                        }
                    }
                    devices.add(new WarrantyDeviceItem(
                            o.getOrderID(),
                            p.getProductID(),
                            p.getName(),
                            img,
                            d.getVariantInfo(),
                            d.getQuantity() != null ? d.getQuantity() : 1,
                            purchaseDate,
                            expiry,
                            DEFAULT_WARRANTY_MONTHS,
                            underWarranty,
                            remWarranty,
                            exchangeEligible,
                            remExchange,
                            cName,
                            cPhone
                    ));
                }
            }
        }

        String prefillName = "";
        String prefillPhone = "";
        String prefillAddress = "";
        if (currentUser != null) {
            prefillName = (currentUser.getFullName() != null && !currentUser.getFullName().isBlank())
                    ? currentUser.getFullName().trim() : currentUser.getUsername();
            prefillPhone = currentUser.getPhone() != null ? currentUser.getPhone().trim() : "";
            if (userAddressRepository != null) {
                List<UserAddress> addrs = userAddressRepository.findByUser_UserIDOrderByIsDefaultDescCreatedAtDesc(currentUser.getUserID());
                if (addrs != null && !addrs.isEmpty()) {
                    UserAddress def = addrs.get(0);
                    if (def.getDetailAddress() != null) prefillAddress = def.getDetailAddress().trim();
                    if (prefillPhone.isEmpty() && def.getPhone() != null) prefillPhone = def.getPhone().trim();
                }
            }
        }

        model.addAttribute("query", cleanQuery);
        model.addAttribute("hasSearched", hasSearched);
        model.addAttribute("devices", devices);
        model.addAttribute("warrantyRequests", new ArrayList<>(claimMap.values()));
        model.addAttribute("loggedInUser", currentUser);
        model.addAttribute("prefillName", prefillName);
        model.addAttribute("prefillPhone", prefillPhone);
        model.addAttribute("prefillAddress", prefillAddress);
        return "warranty/warranty";
    }

    @PostMapping("/submit")
    public String submitWarranty(@RequestParam Integer orderId,
                                 @RequestParam Integer productId,
                                 @RequestParam(required = false) String variantInfo,
                                 @RequestParam(defaultValue = "WARRANTY") String requestType,
                                 @RequestParam String customerName,
                                 @RequestParam String customerPhone,
                                 @RequestParam String issueDescription,
                                 Authentication auth,
                                 RedirectAttributes redirectAttributes) {
        String cleanPhone = customerPhone != null ? customerPhone.trim() : "";
        String cleanName = customerName != null ? customerName.trim() : "";
        String cleanIssue = issueDescription != null ? issueDescription.trim() : "";
        String normalizedType = "EXCHANGE_30D".equalsIgnoreCase(requestType) ? "EXCHANGE_30D" : "WARRANTY";

        if (cleanName.isEmpty() || cleanPhone.isEmpty() || cleanIssue.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Vui lòng nhập đầy đủ Họ tên, Số điện thoại liên hệ và Mô tả tình trạng lỗi thiết bị.");
            return "redirect:/warranty?query=" + orderId;
        }

        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (orderOpt.isEmpty() || !"COMPLETED".equalsIgnoreCase(orderOpt.get().getStatus())) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Chỉ áp dụng đăng ký bảo hành điện tử cho đơn hàng đã giao hoàn thành.");
            return "redirect:/warranty?query=" + orderId;
        }
        Order order = orderOpt.get();

        boolean productInOrder = order.getOrderDetails() != null && order.getOrderDetails().stream()
                .anyMatch(d -> d.getProduct() != null && productId.equals(d.getProduct().getProductID()));
        if (!productInOrder) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Sản phẩm không thuộc đơn hàng #" + orderId + ".");
            return "redirect:/warranty?query=" + orderId;
        }

        Product product = productRepository.findById(productId).orElse(null);
        if (product == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy thông tin sản phẩm.");
            return "redirect:/warranty?query=" + orderId;
        }

        LocalDateTime purchaseDate = order.getOrderDate() != null ? order.getOrderDate() : LocalDateTime.now();
        if ("EXCHANGE_30D".equals(normalizedType) && purchaseDate.plusDays(EXCHANGE_30_DAYS).isBefore(LocalDateTime.now())) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Đơn hàng #" + orderId + " đã quá hạn 30 ngày đổi mới 1-1. Vui lòng chọn hình thức Bảo hành sửa chữa chính hãng (24 tháng).");
            return "redirect:/warranty?query=" + orderId;
        }

        User currentUser = resolveLoggedInUser(auth);
        WarrantyRequest req = new WarrantyRequest();
        req.setOrder(order);
        req.setProduct(product);
        req.setUser(currentUser != null ? currentUser : order.getUser());
        req.setVariantInfo(variantInfo != null && !variantInfo.isBlank() ? variantInfo.trim() : null);
        req.setCustomerName(cleanName);
        req.setCustomerPhone(cleanPhone);
        req.setRequestType(normalizedType);
        req.setIssueDescription(cleanIssue.length() > 580 ? cleanIssue.substring(0, 580) : cleanIssue);
        req.setStatus("PENDING");
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());

        WarrantyRequest saved = warrantyRequestRepository.save(req);

        redirectAttributes.addFlashAttribute("successMessage",
                "Đã tiếp nhận phiếu #" + saved.getWarrantyID() + " (" + saved.getRequestTypeLabel()
                        + ") cho sản phẩm \"" + product.getName() + "\"! Kỹ thuật viên FlareHub sẽ liên hệ số "
                        + cleanPhone + " trong thời gian sớm nhất.");
        return "redirect:/warranty?query=" + orderId;
    }
}
