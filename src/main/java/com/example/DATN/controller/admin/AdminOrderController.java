package com.example.DATN.controller.admin;

import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderDetail;
import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.OrderService;
import com.example.DATN.util.InvoiceHelper;
import com.example.DATN.util.PaginationUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/orders")
public class AdminOrderController {

    private static final List<String> ACTIVE_STATUSES = List.of("PENDING_CONFIRMATION", "PENDING", "SHIPPING");

    @Autowired
    private OrderService orderService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired(required = false)
    private StoreSettingRepository storeSettingRepository;

    @Autowired(required = false)
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    /**
     * Endpoint nhẹ cho trang Quản lý đơn hàng & Tổng quan (Admin/STAFF) tự động phát hiện
     * đơn mới vừa được khách xác nhận đặt hàng (hoặc thay đổi trạng thái) mà không cần tải lại trang.
     */
    @GetMapping("/live-signature")
    @ResponseBody
    public Map<String, Object> liveSignature(@RequestParam(required = false) Integer orderId) {
        orderService.cancelExpiredUnconfirmedOrders(3);
        List<Order> visibleOrders = orderService.getAllPrioritized().stream()
                .filter(Order::isVisibleInAdmin)
                .toList();

        int latestOrderId = 0;
        long pendingConfirmCount = 0;
        StringBuilder sigBuilder = new StringBuilder();
        for (Order o : visibleOrders) {
            int oid = o.getOrderID() != null ? o.getOrderID() : 0;
            if (oid > latestOrderId) {
                latestOrderId = oid;
            }
            if ("PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus())) {
                pendingConfirmCount++;
            }
            sigBuilder.append(oid)
                    .append(':')
                    .append(o.getStatus() != null ? o.getStatus() : "")
                    .append(':')
                    .append(o.getAssignedStaff() != null ? o.getAssignedStaff().getUserID() : 0)
                    .append(':')
                    .append(o.getDeliveryConfirmationStatus() != null ? o.getDeliveryConfirmationStatus() : "")
                    .append(':')
                    .append(o.getVatStatus() != null ? o.getVatStatus() : "")
                    .append(':')
                    .append(o.getDeliveryIssueNote() != null ? o.getDeliveryIssueNote().hashCode() : 0)
                    .append(';');
        }

        if (orderId != null) {
            Payment pay = paymentRepository != null ? paymentRepository.findByOrder_OrderID(orderId) : null;
            List<OrderStatusHistory> hist = orderService.getOrderHistories(orderId);
            sigBuilder.append("|detail:")
                    .append(pay != null ? pay.getStatus() : "")
                    .append(':')
                    .append(hist != null ? hist.size() : 0);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("signature", visibleOrders.size() + "-" + latestOrderId + "-" + Integer.toHexString(sigBuilder.toString().hashCode()));
        res.put("latestOrderId", latestOrderId);
        res.put("allCount", visibleOrders.size());
        res.put("pendingConfirmationCount", pendingConfirmCount);
        if (orderId != null) {
            String targetStatus = visibleOrders.stream()
                    .filter(o -> orderId.equals(o.getOrderID()))
                    .map(Order::getStatus)
                    .findFirst()
                    .orElse("");
            res.put("orderStatus", targetStatus);
        }

        // Thông tin thao tác tự động gần nhất của AI Agent để phát hiệu ứng con trỏ chuột Agent trên trang quản trị
        int latestAgentHistoryId = 0;
        int latestAgentOrderId = 0;
        String latestAgentActionTitle = "";
        String latestAgentToStatus = "";
        if (orderStatusHistoryRepository != null) {
            var latestAgent = orderStatusHistoryRepository.findFirstByUpdatedByContainingOrderByHistoryIdDesc("AI Agent");
            if (latestAgent.isPresent()) {
                OrderStatusHistory h = latestAgent.get();
                latestAgentHistoryId = h.getHistoryId() != null ? h.getHistoryId() : 0;
                latestAgentOrderId = (h.getOrder() != null && h.getOrder().getOrderID() != null) ? h.getOrder().getOrderID() : 0;
                latestAgentActionTitle = h.getActionTitle() != null ? h.getActionTitle() : "AI Agent tự động xử lý đơn";
                latestAgentToStatus = h.getToStatus() != null ? h.getToStatus() : "";
            }
        }
        res.put("latestAgentHistoryId", latestAgentHistoryId);
        res.put("latestAgentOrderId", latestAgentOrderId);
        res.put("latestAgentActionTitle", latestAgentActionTitle);
        res.put("latestAgentToStatus", latestAgentToStatus);
        return res;
    }

    @GetMapping
    public String list(@RequestParam(required = false, defaultValue = "ALL") String status,
                       @RequestParam(required = false, defaultValue = "ALL") String staffFilter,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Authentication authentication,
                       Principal principal,
                       Model model) {
        orderService.cancelExpiredUnconfirmedOrders(3);
        List<Order> allOrders = orderService.getAllPrioritized().stream()
                .filter(Order::isVisibleInAdmin)
                .toList();
        List<Order> orders = allOrders;

        if (status != null && !status.equalsIgnoreCase("ALL") && !status.trim().isEmpty()) {
            String st = status.trim().toUpperCase();
            if ("VAT_REQUEST".equals(st)) {
                orders = orders.stream()
                        .filter(o -> o.hasVatInvoiceRequest() && !"CANCELLED".equalsIgnoreCase(o.getStatus()))
                        .toList();
            } else {
                orders = orders.stream().filter(o -> st.equalsIgnoreCase(o.getStatus())).toList();
            }
        }

        if (staffFilter != null && !"ALL".equalsIgnoreCase(staffFilter.trim())) {
            String sf = staffFilter.trim();
            if ("UNASSIGNED".equalsIgnoreCase(sf)) {
                orders = orders.stream().filter(o -> o.getAssignedStaff() == null).toList();
            } else if ("MINE".equalsIgnoreCase(sf) && principal != null) {
                String me = principal.getName();
                orders = orders.stream()
                        .filter(o -> o.getAssignedStaff() != null && me.equals(o.getAssignedStaff().getUsername()))
                        .toList();
            } else {
                try {
                    Integer staffId = Integer.valueOf(sf);
                    orders = orders.stream()
                            .filter(o -> o.getAssignedStaff() != null && staffId.equals(o.getAssignedStaff().getUserID()))
                            .toList();
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim().toLowerCase();
            String cleanId = kw.startsWith("#") ? kw.substring(1).trim() : kw;
            orders = orders.stream().filter(o -> {
                if (String.valueOf(o.getOrderID()).contains(cleanId)) return true;
                if (o.getUser() != null) {
                    if (o.getUser().getFullName() != null && o.getUser().getFullName().toLowerCase().contains(kw)) return true;
                    if (o.getUser().getUsername() != null && o.getUser().getUsername().toLowerCase().contains(kw)) return true;
                    if (o.getUser().getPhone() != null && o.getUser().getPhone().contains(kw)) return true;
                }
                return false;
            }).toList();
        }

        List<User> staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("ADMIN", "STAFF"));
        Map<User, Long> staffWorkloads = new LinkedHashMap<>();
        for (User s : staffList) {
            staffWorkloads.put(s, orderRepository.countByAssignedStaff_UserIDAndStatusIn(s.getUserID(), ACTIVE_STATUSES));
        }
        long unassignedActiveCount = allOrders.stream()
                .filter(o -> o.getAssignedStaff() == null && ACTIVE_STATUSES.contains(o.getStatus()))
                .count();

        PaginationUtil.PageResult<Order> pageResult = PaginationUtil.paginate(orders, page, size);

        model.addAttribute("orders", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("currentStatus", status != null ? status.toUpperCase() : "ALL");
        model.addAttribute("staffFilter", staffFilter != null ? staffFilter : "ALL");
        model.addAttribute("keyword", keyword != null ? keyword : "");

        model.addAttribute("pendingConfirmationCount", allOrders.stream().filter(o -> "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus())).count());
        model.addAttribute("pendingCount", allOrders.stream().filter(o -> "PENDING".equalsIgnoreCase(o.getStatus())).count());
        model.addAttribute("shippingCount", allOrders.stream().filter(o -> "SHIPPING".equalsIgnoreCase(o.getStatus())).count());
        model.addAttribute("completedCount", allOrders.stream().filter(o -> "COMPLETED".equalsIgnoreCase(o.getStatus())).count());
        model.addAttribute("cancelledCount", allOrders.stream().filter(o -> "CANCELLED".equalsIgnoreCase(o.getStatus())).count());
        model.addAttribute("vatRequestCount", allOrders.stream()
                .filter(o -> o.hasVatInvoiceRequest() && !"CANCELLED".equalsIgnoreCase(o.getStatus()))
                .count());
        model.addAttribute("pendingVatCount", allOrders.stream()
                .filter(o -> o.hasVatInvoiceRequest() && !o.isVatInvoiceIssued() && !"CANCELLED".equalsIgnoreCase(o.getStatus()))
                .count());
        model.addAttribute("allCount", allOrders.size());
        model.addAttribute("staffList", staffList);
        model.addAttribute("staffWorkloads", staffWorkloads);
        model.addAttribute("unassignedActiveCount", unassignedActiveCount);
        model.addAttribute("isAdmin", isAdmin(authentication));

        StoreSetting setting = (storeSettingRepository != null)
                ? storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new)
                : new StoreSetting();
        model.addAttribute("autoAssignEnabled", !Boolean.FALSE.equals(setting.getAutoAssignOrders()));
        model.addAttribute("autoReassignMinutes",
                setting.getAutoReassignMinutes() != null && setting.getAutoReassignMinutes() >= 1
                        ? setting.getAutoReassignMinutes() : 5);
        model.addAttribute("autoProcessEnabled", !Boolean.FALSE.equals(setting.getAutoProcessOrders()));
        model.addAttribute("autoProcessDelayMinutes",
                setting.getAutoProcessDelayMinutes() != null && setting.getAutoProcessDelayMinutes() >= 2
                        ? setting.getAutoProcessDelayMinutes() : 15);

        return "admin/order-manage";
    }

    @PostMapping("/distribute")
    public String distributeOrders(Authentication authentication, Principal principal, RedirectAttributes ra) {
        if (!isAdmin(authentication)) {
            ra.addFlashAttribute("errorMessage", "Chỉ Quản trị viên (ADMIN) mới có quyền chia đều đơn hàng.");
            return "redirect:/admin/orders";
        }
        String adminUser = principal != null ? principal.getName() : "admin";
        try {
            int count = orderService.distributeUnassignedOrders(adminUser);
            if (count == 0) {
                ra.addFlashAttribute("successMessage", "Tất cả đơn hàng đang xử lý đều đã được phân công cho nhân viên.");
            } else {
                ra.addFlashAttribute("successMessage", "Đã chia đều " + count + " đơn hàng cho các nhân viên đang hoạt động!");
            }
        } catch (IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/orders";
    }

    @PostMapping("/auto-dispatch-config")
    public String updateAutoDispatchConfig(@RequestParam(defaultValue = "false") boolean autoAssignOrders,
                                           @RequestParam(defaultValue = "5") int autoReassignMinutes,
                                           Authentication authentication,
                                           RedirectAttributes ra) {
        if (!isAdmin(authentication)) {
            ra.addFlashAttribute("errorMessage", "Chỉ Quản trị viên (ADMIN) mới có quyền cấu hình chế độ Tự động chia & điều phối đơn hàng.");
            return "redirect:/admin/orders";
        }
        int safeMinutes = Math.max(1, Math.min(120, autoReassignMinutes));
        if (storeSettingRepository != null) {
            StoreSetting setting = storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new);
            setting.setAutoAssignOrders(autoAssignOrders);
            setting.setAutoReassignMinutes(safeMinutes);
            setting.setUpdatedAt(LocalDateTime.now());
            storeSettingRepository.save(setting);
        }
        ra.addFlashAttribute("successMessage", autoAssignOrders
                ? "Đã BẬT chế độ Tự động chia & điều phối lại đơn 24/7 (tự chuyển đơn chậm quá " + safeMinutes + " phút sang nhân viên rảnh hơn)."
                : "Đã TẠM TẮT chế độ Tự động chia & điều phối lại đơn tự động.");
        return "redirect:/admin/orders";
    }

    @PostMapping("/rebalance-now")
    public String rebalanceNow(Authentication authentication, Principal principal, RedirectAttributes ra) {
        if (!isAdmin(authentication)) {
            ra.addFlashAttribute("errorMessage", "Chỉ Quản trị viên (ADMIN) mới có quyền kích hoạt điều phối cân tải đơn hàng.");
            return "redirect:/admin/orders";
        }
        String adminUser = principal != null ? principal.getName() : "admin";
        OrderService.AutoDispatchResult res = orderService.autoDispatchAndRebalance(true, adminUser + " (Điều phối cân tải)");
        if (res == null || res.totalMoved() == 0) {
            ra.addFlashAttribute("successMessage", "Tải đơn hàng giữa các nhân viên hiện đã cân bằng, không cần điều chuyển thêm.");
        } else {
            ra.addFlashAttribute("successMessage",
                    "Đã điều phối thông minh: chia mới " + res.newlyAssignedCount()
                            + " đơn & tự động chuyển " + res.reassignedCount()
                            + " đơn tồn sang nhân viên đang rảnh hơn!");
        }
        return "redirect:/admin/orders";
    }

    @PostMapping("/auto-agent-config")
    public String updateAutoAgentConfig(@RequestParam(defaultValue = "false") boolean autoProcessOrders,
                                        @RequestParam(defaultValue = "15") int autoProcessDelayMinutes,
                                        Authentication authentication,
                                        RedirectAttributes ra) {
        if (!isAdmin(authentication)) {
            ra.addFlashAttribute("errorMessage", "Chỉ Quản trị viên (ADMIN) mới có quyền cấu hình AI Agent tự động xử lý hóa đơn.");
            return "redirect:/admin/orders";
        }
        int safeDelay = Math.max(2, Math.min(120, autoProcessDelayMinutes));
        if (storeSettingRepository != null) {
            StoreSetting setting = storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new);
            setting.setAutoProcessOrders(autoProcessOrders);
            setting.setAutoProcessDelayMinutes(safeDelay);
            setting.setUpdatedAt(LocalDateTime.now());
            storeSettingRepository.save(setting);
        }
        ra.addFlashAttribute("successMessage", autoProcessOrders
                ? "Đã BẬT AI Agent tự động duyệt đơn chờ (Chờ xác nhận → Chờ xử lý sau " + safeDelay + " phút; bước giao hàng & hoàn tất vẫn do nhân viên xác nhận thực tế)."
                : "Đã TẠM TẮT AI Agent duyệt đơn tự động (Admin/Nhân viên duyệt thủ công 100%).");
        return "redirect:/admin/orders";
    }

    @GetMapping("/agent-next-target")
    @ResponseBody
    public Map<String, Object> getNextAgentOrderTarget(@RequestParam(defaultValue = "false") boolean ignoreDelay) {
        Map<String, Object> res = new LinkedHashMap<>();
        StoreSetting setting = (storeSettingRepository != null)
                ? storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new)
                : new StoreSetting();
        boolean enabled = !Boolean.FALSE.equals(setting.getAutoProcessOrders());
        int delayMinutes = (setting.getAutoProcessDelayMinutes() != null && setting.getAutoProcessDelayMinutes() >= 2)
                ? setting.getAutoProcessDelayMinutes() : 15;

        res.put("enabled", enabled);
        res.put("delayMinutes", delayMinutes);
        if (!ignoreDelay && !enabled) {
            res.put("found", false);
            return res;
        }

        // Chuẩn nghiệp vụ thực tế (Human-in-the-loop): AI Agent CHỈ tự động duyệt đơn Chờ xác nhận (PENDING_CONFIRMATION -> PENDING).
        // Các bước bàn giao vận chuyển (Đang giao) & xác nhận giao thành công (Hoàn tất) bắt buộc Admin/Nhân viên xác nhận thủ công.
        long pendingConfirmTriggerSec = Math.max(30L, delayMinutes * 60L - 55L);
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(pendingConfirmTriggerSec);

        List<Order> candidates = orderService.getAllPrioritized().stream()
                .filter(Order::isVisibleInAdmin)
                .filter(o -> "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus()))
                .filter(o -> {
                    if (ignoreDelay) return true;
                    LocalDateTime lastTouch = o.getStatusUpdatedAt() != null ? o.getStatusUpdatedAt() : o.getOrderDate();
                    return lastTouch != null && !lastTouch.isAfter(cutoff);
                })
                .toList();

        if (candidates.isEmpty()) {
            res.put("found", false);
            res.put("message", "Hiện không có đơn Chờ xác nhận nào cần AI Agent duyệt. Các bước giao hàng & hoàn tất sẽ do nhân viên xác nhận thủ công theo thực tế.");
            return res;
        }

        Order next = candidates.get(0);
        res.put("found", true);
        res.put("orderId", next.getOrderID());
        res.put("status", next.getStatus());
        res.put("remainingCount", candidates.size());
        res.put("customerName", next.getUser() != null
                ? (next.getUser().getFullName() != null && !next.getUser().getFullName().isBlank()
                ? next.getUser().getFullName() : next.getUser().getUsername())
                : "Khách hàng");
        return res;
    }

    @PostMapping("/agent-process-now")
    public Object runAgentProcessNow(Authentication authentication,
                                     HttpServletRequest request,
                                     RedirectAttributes ra) {
        boolean isAjax = "XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))
                || (request.getHeader("Accept") != null && request.getHeader("Accept").contains("application/json"));
        if (!isAdmin(authentication)) {
            if (isAjax) {
                return ResponseEntity.status(403).body(Map.of("ok", false, "message", "Chỉ ADMIN mới có quyền kích hoạt AI Agent xử lý đơn."));
            }
            ra.addFlashAttribute("errorMessage", "Chỉ Quản trị viên (ADMIN) mới có quyền kích hoạt AI Agent xử lý đơn.");
            return "redirect:/admin/orders";
        }
        List<OrderService.AgentOrderAction> actions = orderService.autoProcessPendingOrdersByAgent(true, "🤖 AI Agent FlareHub");
        if (isAjax) {
            List<Map<String, Object>> actionList = actions.stream().map(a -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("orderId", a.orderId());
                m.put("fromStatus", a.fromStatus());
                m.put("toStatus", a.toStatus());
                m.put("actionLabel", a.actionLabel());
                m.put("customerName", a.customerName());
                return m;
            }).toList();
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "processedCount", actions.size(),
                    "actions", actionList,
                    "message", actions.isEmpty()
                            ? "Hiện không có đơn Chờ xác nhận hoặc Chờ xử lý nào cần AI Agent thao tác."
                            : ("AI Agent đã tự động xử lý trạng thái cho " + actions.size() + " đơn hàng!")
            ));
        }
        if (actions.isEmpty()) {
            ra.addFlashAttribute("successMessage", "Hiện không có đơn Chờ xác nhận nào cần AI Agent duyệt (các bước giao hàng & hoàn tất do nhân viên thao tác thủ công).");
        } else {
            ra.addFlashAttribute("successMessage", "🤖 AI Agent đã tự động xác nhận " + actions.size() + " đơn hàng chờ duyệt sang trạng thái Chờ xử lý!");
        }
        return "redirect:/admin/orders";
    }

    @PostMapping("/{id}/assign")
    public String assignOrder(@PathVariable Integer id,
                              @RequestParam(required = false) Integer staffId,
                              @RequestParam(required = false, defaultValue = "LIST") String redirectTo,
                              Authentication authentication,
                              Principal principal,
                              RedirectAttributes ra) {
        if (!isAdmin(authentication)) {
            ra.addFlashAttribute("errorMessage", "Chỉ Quản trị viên (ADMIN) mới có quyền phân công/chia đơn hàng.");
            return "DETAIL".equalsIgnoreCase(redirectTo) ? "redirect:/admin/orders/" + id : "redirect:/admin/orders";
        }
        String adminUser = principal != null ? principal.getName() : "admin";
        try {
            orderService.assignOrder(id, staffId, adminUser);
            ra.addFlashAttribute("successMessage", "Đã cập nhật nhân viên phụ trách cho đơn hàng #" + id);
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        if ("DETAIL".equalsIgnoreCase(redirectTo)) {
            return "redirect:/admin/orders/" + id;
        }
        return "redirect:/admin/orders";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Integer id,
                         Authentication authentication,
                         Model model,
                         RedirectAttributes ra) {
        orderService.cancelExpiredUnconfirmedOrders(3);
        Order order = orderService.getById(id);
        if (!order.isVisibleInAdmin()) {
            ra.addFlashAttribute("errorMessage",
                    "Đơn hàng #" + id + " chưa từng được khách hàng xác nhận hoàn tất đặt hàng nên không hiển thị trong trang quản trị.");
            return "redirect:/admin/orders";
        }
        Payment payment = paymentRepository.findByOrder_OrderID(id);
        List<OrderStatusHistory> histories = orderService.getOrderHistories(id);
        List<User> staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("ADMIN", "STAFF"));

        BigDecimal subtotal = BigDecimal.ZERO;
        if (order.getOrderDetails() != null) {
            for (OrderDetail d : order.getOrderDetails()) {
                if (d.getPrice() != null && d.getQuantity() != null) {
                    subtotal = subtotal.add(d.getPrice().multiply(BigDecimal.valueOf(d.getQuantity())));
                }
            }
        }

        LocalDateTime lastTouch = order.getStatusUpdatedAt() != null ? order.getStatusUpdatedAt() : order.getOrderDate();
        long orderUpdatedEpochMs = lastTouch != null
                ? lastTouch.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : System.currentTimeMillis();
        StoreSetting setting = (storeSettingRepository != null)
                ? storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new)
                : new StoreSetting();
        int autoDelayMinutes = (setting.getAutoProcessDelayMinutes() != null && setting.getAutoProcessDelayMinutes() >= 2)
                ? setting.getAutoProcessDelayMinutes() : 15;

        InvoiceHelper.InvoiceDocument invoiceDoc = InvoiceHelper.buildDocument(
                order, payment, setting, order.hasVatInvoiceRequest() ? "vat" : "retail");

        populateAdminDefaultVatProfile(order, setting, model);

        model.addAttribute("order", order);
        model.addAttribute("payment", payment);
        model.addAttribute("histories", histories);
        model.addAttribute("subtotal", subtotal);
        model.addAttribute("staffList", staffList);
        model.addAttribute("isAdmin", isAdmin(authentication));
        model.addAttribute("orderUpdatedEpochMs", orderUpdatedEpochMs);
        model.addAttribute("autoProcessDelayMinutes", autoDelayMinutes);
        model.addAttribute("invoiceDoc", invoiceDoc);

        return "admin/order-detail";
    }

    private void populateAdminDefaultVatProfile(Order order, StoreSetting setting, Model model) {
        model.addAttribute("vatSellerLegalName", InvoiceHelper.SELLER_LEGAL_NAME);
        model.addAttribute("vatSellerTaxCode", InvoiceHelper.SELLER_TAX_CODE);
        model.addAttribute("vatSellerAddress",
                (setting != null && setting.getAddress() != null && !setting.getAddress().isBlank())
                        ? setting.getAddress() : InvoiceHelper.SELLER_DEFAULT_ADDRESS);

        User customer = order != null ? order.getUser() : null;
        String displayName = (customer != null && customer.getFullName() != null && !customer.getFullName().isBlank())
                ? customer.getFullName().trim()
                : (customer != null && customer.getUsername() != null ? customer.getUsername() : "Khách hàng");
        String defaultEmail = (customer != null && customer.getEmail() != null && !customer.getEmail().isBlank())
                ? customer.getEmail().trim() : "ketoan@flarehub.vn";
        String rawAddr = (order != null && order.getShippingAddress() != null) ? order.getShippingAddress().trim() : "";
        int noteIdx = rawAddr.indexOf("(Ghi chú:");
        if (noteIdx > 0) {
            rawAddr = rawAddr.substring(0, noteIdx).trim();
        }
        String defaultAddr = !rawAddr.isBlank() ? rawAddr : "Quận 1, TP. Hồ Chí Minh";

        Order prevVatOrder = null;
        if (customer != null && customer.getUserID() != null) {
            try {
                List<Order> custOrders = orderService.getOrdersByUser(customer.getUserID());
                if (custOrders != null) {
                    prevVatOrder = custOrders.stream()
                            .filter(o -> o != null && o.hasVatInvoiceRequest())
                            .findFirst()
                            .orElse(null);
                }
            } catch (Exception ignored) {
            }
        }

        if (prevVatOrder != null) {
            model.addAttribute("defaultVatTaxCode", prevVatOrder.getVatTaxCode());
            model.addAttribute("defaultVatCompanyName", prevVatOrder.getVatCompanyName());
            model.addAttribute("defaultVatAddress",
                    (prevVatOrder.getVatAddress() != null && !prevVatOrder.getVatAddress().isBlank())
                            ? prevVatOrder.getVatAddress() : defaultAddr);
            model.addAttribute("defaultVatEmail",
                    (prevVatOrder.getVatEmail() != null && !prevVatOrder.getVatEmail().isBlank())
                            ? prevVatOrder.getVatEmail() : defaultEmail);
            model.addAttribute("defaultVatBuyerName",
                    (prevVatOrder.getVatBuyerName() != null && !prevVatOrder.getVatBuyerName().isBlank())
                            ? prevVatOrder.getVatBuyerName() : displayName);
        } else {
            int uid = (customer != null && customer.getUserID() != null) ? Math.abs(customer.getUserID()) % 99999 : 1;
            model.addAttribute("defaultVatTaxCode", String.format("0316%06d", 890000 + uid));
            model.addAttribute("defaultVatCompanyName",
                    "CÔNG TY TNHH THƯƠNG MẠI & DỊCH VỤ " + displayName.toUpperCase(java.util.Locale.ROOT));
            model.addAttribute("defaultVatAddress", defaultAddr);
            model.addAttribute("defaultVatEmail", defaultEmail);
            model.addAttribute("defaultVatBuyerName", displayName);
        }
    }

    @GetMapping("/{id}/invoice")
    public String viewOfficialInvoice(@PathVariable Integer id,
                                      @RequestParam(required = false) String type,
                                      Model model,
                                      RedirectAttributes ra) {
        Order order = orderService.getById(id);
        if (!order.isVisibleInAdmin()) {
            ra.addFlashAttribute("errorMessage",
                    "Đơn hàng #" + id + " chưa từng được khách hàng xác nhận hoàn tất đặt hàng.");
            return "redirect:/admin/orders";
        }
        Payment payment = paymentRepository.findByOrder_OrderID(id);
        StoreSetting setting = (storeSettingRepository != null)
                ? storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new)
                : new StoreSetting();
        InvoiceHelper.InvoiceDocument doc = InvoiceHelper.buildDocument(order, payment, setting, type);

        model.addAttribute("order", order);
        model.addAttribute("payment", payment);
        model.addAttribute("doc", doc);
        model.addAttribute("isAdminView", true);
        model.addAttribute("backUrl", "/admin/orders/" + id);
        model.addAttribute("xmlUrl", "/admin/orders/" + id + "/invoice/xml" + (doc.vatMode() ? "?type=vat" : "?type=retail"));
        model.addAttribute("switchBaseUrl", "/admin/orders/" + id + "/invoice");
        return "order/invoice";
    }

    @GetMapping("/{id}/invoice/xml")
    public ResponseEntity<byte[]> downloadInvoiceXml(@PathVariable Integer id,
                                                     @RequestParam(required = false) String type) {
        Order order = orderService.getById(id);
        Payment payment = paymentRepository.findByOrder_OrderID(id);
        StoreSetting setting = (storeSettingRepository != null)
                ? storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new)
                : new StoreSetting();
        InvoiceHelper.InvoiceDocument doc = InvoiceHelper.buildDocument(order, payment, setting, type);
        String xml = InvoiceHelper.buildElectronicInvoiceXml(doc);
        byte[] payload = xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String fileName = "HoaDonDienTu_" + doc.serialNo() + "_" + doc.invoiceNumber() + ".xml";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType("application/xml; charset=UTF-8"))
                .body(payload);
    }

    @PostMapping("/{id}/issue-vat")
    public String issueVatInvoice(@PathVariable Integer id,
                                  @RequestParam(required = false) String vatCompanyName,
                                  @RequestParam(required = false) String vatTaxCode,
                                  @RequestParam(required = false) String vatAddress,
                                  @RequestParam(required = false) String vatEmail,
                                  @RequestParam(required = false) String vatBuyerName,
                                  Principal principal,
                                  RedirectAttributes ra) {
        String actor = principal != null ? principal.getName() : "admin";
        try {
            if (vatCompanyName != null && !vatCompanyName.trim().isEmpty()
                    && vatTaxCode != null && !vatTaxCode.trim().isEmpty()) {
                orderService.updateVatInvoice(id, vatCompanyName, vatTaxCode, vatAddress, vatEmail, vatBuyerName, actor);
            }
            Order issued = orderService.issueVatInvoice(id, actor);
            ra.addFlashAttribute("successMessage",
                    "Đã ký số & phát hành Hóa đơn đỏ VAT (Mẫu " + InvoiceHelper.VAT_TEMPLATE_NO
                            + " · Ký hiệu " + InvoiceHelper.VAT_SERIAL_NO
                            + " · Số " + issued.getVatInvoiceNumber() + ") cho đơn hàng #" + id + "!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/update-status/{id}")
    public String updateStatus(@PathVariable Integer id,
                               @RequestParam String status,
                               @RequestParam(required = false) String note,
                               @RequestParam(required = false, defaultValue = "ALL") String currentFilter,
                               @RequestParam(defaultValue = "false") boolean agentActor,
                               Principal principal,
                               RedirectAttributes ra) {
        String adminUser = agentActor
                ? "🤖 AI Agent FlareHub"
                : (principal != null ? principal.getName() : "admin");
        try {
            orderService.updateStatus(id, status, adminUser, note);
            ra.addFlashAttribute("successMessage", agentActor
                    ? ("🤖 AI Agent đã tự động cập nhật trạng thái đơn hàng #" + id + " thành công!")
                    : ("Đã cập nhật trạng thái đơn hàng #" + id + " thành công!"));
        } catch (IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        if ("DETAIL".equalsIgnoreCase(currentFilter)) {
            return "redirect:/admin/orders/" + id;
        }
        return "redirect:/admin/orders?status=" + currentFilter;
    }

    @PostMapping("/{id}/add-note")
    public String addNote(@PathVariable Integer id,
                          @RequestParam String note,
                          Principal principal,
                          RedirectAttributes ra) {
        if (note == null || note.trim().isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Nội dung ghi chú không được để trống");
            return "redirect:/admin/orders/" + id;
        }
        String adminUser = principal != null ? principal.getName() : "admin";
        orderService.addOrderNote(id, adminUser, note.trim());
        ra.addFlashAttribute("successMessage", "Đã lưu ghi chú tiến độ thành công!");
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/{id}/mark-paid")
    @Transactional
    public String markPaid(@PathVariable Integer id, Principal principal, RedirectAttributes ra) {
        String adminUser = principal != null ? principal.getName() : "admin";
        Payment payment = paymentRepository.findByOrder_OrderID(id);
        if (payment == null) {
            payment = new Payment();
            payment.setOrder(orderService.getById(id));
            payment.setMethod("CASH");
        }
        payment.setStatus("SUCCESS");
        payment.setPaymentDate(LocalDateTime.now());
        String code = "CASH_" + System.currentTimeMillis();
        payment.setTransactionCode(code);
        paymentRepository.save(payment);

        orderService.addOrderNote(id, adminUser, "Xác nhận đã thu đủ tiền mặt (COD). Mã biên nhận: " + code);

        ra.addFlashAttribute("successMessage", "Đã xác nhận thu tiền thành công cho đơn hàng #" + id + "!");
        return "redirect:/admin/orders/" + id;
    }
}
