package com.example.DATN.controller.admin;

import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderDetail;
import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.User;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.OrderService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/orders")
/**
 * Controller quản lý quy trình đơn hàng và chuyển đổi trạng thái giao hàng phía Admin.
 * @author Tuấn Anh
 */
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

    @GetMapping
    public String list(@RequestParam(required = false, defaultValue = "ALL") String status,
                       @RequestParam(required = false, defaultValue = "ALL") String staffFilter,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Principal principal,
                       Model model) {
        List<Order> allOrders = orderService.getAllPrioritized();
        List<Order> orders = allOrders;

        if (status != null && !status.equalsIgnoreCase("ALL") && !status.trim().isEmpty()) {
            String st = status.trim().toUpperCase();
            orders = orders.stream().filter(o -> st.equalsIgnoreCase(o.getStatus())).toList();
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

        model.addAttribute("pendingConfirmationCount", orderService.countByStatus("PENDING_CONFIRMATION"));
        model.addAttribute("pendingCount", orderService.countByStatus("PENDING"));
        model.addAttribute("shippingCount", orderService.countByStatus("SHIPPING"));
        model.addAttribute("completedCount", orderService.countByStatus("COMPLETED"));
        model.addAttribute("cancelledCount", orderService.countByStatus("CANCELLED"));
        model.addAttribute("allCount", allOrders.size());
        model.addAttribute("staffList", staffList);
        model.addAttribute("staffWorkloads", staffWorkloads);
        model.addAttribute("unassignedActiveCount", unassignedActiveCount);

        return "admin/order-manage";
    }

    @PostMapping("/distribute")
    public String distributeOrders(Principal principal, RedirectAttributes ra) {
        String adminUser = principal != null ? principal.getName() : "admin";
        try {
            int count = orderService.distributeUnassignedOrders(adminUser);
            if (count == 0) {
                ra.addFlashAttribute("successMessage", "Táº¥t cáº£ Ä‘Æ¡n hĂ ng Ä‘ang xá»­ lĂ½ Ä‘á»u Ä‘Ă£ Ä‘Æ°á»£c phĂ¢n cĂ´ng cho nhĂ¢n viĂªn.");
            } else {
                ra.addFlashAttribute("successMessage", "ÄĂ£ chia Ä‘á»u " + count + " Ä‘Æ¡n hĂ ng cho cĂ¡c nhĂ¢n viĂªn Ä‘ang hoáº¡t Ä‘á»™ng!");
            }
        } catch (IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/orders";
    }

    @PostMapping("/{id}/assign")
    public String assignOrder(@PathVariable Integer id,
                              @RequestParam(required = false) Integer staffId,
                              @RequestParam(required = false, defaultValue = "LIST") String redirectTo,
                              Principal principal,
                              RedirectAttributes ra) {
        String adminUser = principal != null ? principal.getName() : "admin";
        try {
            orderService.assignOrder(id, staffId, adminUser);
            ra.addFlashAttribute("successMessage", "ÄĂ£ cáº­p nháº­t nhĂ¢n viĂªn phá»¥ trĂ¡ch cho Ä‘Æ¡n hĂ ng #" + id);
        } catch (RuntimeException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        if ("DETAIL".equalsIgnoreCase(redirectTo)) {
            return "redirect:/admin/orders/" + id;
        }
        return "redirect:/admin/orders";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Integer id, Model model) {
        Order order = orderService.getById(id);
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

        model.addAttribute("order", order);
        model.addAttribute("payment", payment);
        model.addAttribute("histories", histories);
        model.addAttribute("subtotal", subtotal);
        model.addAttribute("staffList", staffList);

        return "admin/order-detail";
    }

    @PostMapping("/update-status/{id}")
    public String updateStatus(@PathVariable Integer id,
                               @RequestParam String status,
                               @RequestParam(required = false) String note,
                               @RequestParam(required = false, defaultValue = "ALL") String currentFilter,
                               Principal principal,
                               RedirectAttributes ra) {
        String adminUser = principal != null ? principal.getName() : "admin";
        try {
            orderService.updateStatus(id, status, adminUser, note);
            ra.addFlashAttribute("successMessage", "ÄĂ£ cáº­p nháº­t tráº¡ng thĂ¡i Ä‘Æ¡n hĂ ng #" + id + " thĂ nh cĂ´ng!");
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
            ra.addFlashAttribute("errorMessage", "Ná»™i dung ghi chĂº khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng");
            return "redirect:/admin/orders/" + id;
        }
        String adminUser = principal != null ? principal.getName() : "admin";
        orderService.addOrderNote(id, adminUser, note.trim());
        ra.addFlashAttribute("successMessage", "ÄĂ£ lÆ°u ghi chĂº tiáº¿n Ä‘á»™ thĂ nh cĂ´ng!");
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

        orderService.addOrderNote(id, adminUser, "XĂ¡c nháº­n Ä‘Ă£ thu Ä‘á»§ tiá»n máº·t (COD). MĂ£ biĂªn nháº­n: " + code);

        ra.addFlashAttribute("successMessage", "ÄĂ£ xĂ¡c nháº­n thu tiá»n thĂ nh cĂ´ng cho Ä‘Æ¡n hĂ ng #" + id + "!");
        return "redirect:/admin/orders/" + id;
    }
}

