package com.example.DATN.controller.admin;

import com.example.DATN.entity.AdminActionLog;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.ProductReview;
import com.example.DATN.entity.User;
import com.example.DATN.repository.AdminActionLogRepository;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WishlistRepository;
import com.example.DATN.util.PaginationUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/admin/users")
/**
 * Controller quản lý tài khoản khách hàng, nhân viên và phân quyền vai trò người dùng.
 * @author Tuấn Anh
 */
public class AdminUserController {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("^(0|\\+84)\\d{9}$");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Autowired private UserRepository userRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private WishlistRepository wishlistRepository;
    @Autowired private ProductReviewRepository reviewRepository;
    @Autowired private AdminActionLogRepository logRepository;

    // ================= Tiá»‡n Ă­ch =================

    private void log(Authentication auth, User target, String action, String detail) {
        logRepository.save(new AdminActionLog(auth.getName(), target.getUserID(),
                target.getUsername(), action, detail));
    }

    private boolean isSelf(Authentication auth, User u) {
        return u.getUsername().equals(auth.getName());
    }

    private static boolean has(String field, String kw) {
        return field != null && field.toLowerCase().contains(kw);
    }

    // ================= Danh sĂ¡ch + tĂ¬m kiáº¿m =================

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String role,
                       @RequestParam(required = false) String status,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Authentication auth, Model model) {
        List<User> all = userRepository.findAll();

        // Tá»± má»Ÿ khĂ³a cĂ¡c tĂ i khoáº£n Ä‘Ă£ háº¿t thá»i háº¡n khĂ³a
        LocalDateTime now = LocalDateTime.now();
        for (User u : all) {
            if (Boolean.FALSE.equals(u.getIsActive()) && u.getLockedUntil() != null
                    && !u.getLockedUntil().isAfter(now)) {
                u.setIsActive(true);
                u.setLockedUntil(null);
                u.setLockReason(null);
                userRepository.save(u);
            }
        }

        String kw = q == null ? "" : q.trim().toLowerCase();
        List<User> users = all.stream()
                .filter(u -> kw.isEmpty()
                        || String.valueOf(u.getUserID()).equals(kw)
                        || has(u.getUsername(), kw) || has(u.getFullName(), kw)
                        || has(u.getEmail(), kw) || has(u.getPhone(), kw))
                .filter(u -> role == null || role.isBlank() || role.equals(u.getRole()))
                .filter(u -> {
                    if (status == null || status.isBlank()) return true;
                    return switch (status) {
                        case "active" -> !u.isCurrentlyLocked();
                        case "locked" -> u.isCurrentlyLocked();
                        case "deletion" -> Boolean.TRUE.equals(u.getDeletionRequested());
                        default -> true;
                    };
                })
                .sorted(Comparator.comparing(User::getUserID))
                .toList();

        PaginationUtil.PageResult<User> pageResult = PaginationUtil.paginate(users, page, size);

        model.addAttribute("users", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("totalUsers", all.size());
        model.addAttribute("pendingDeletes",
                all.stream().filter(u -> Boolean.TRUE.equals(u.getDeletionRequested())).count());
        model.addAttribute("q", q);
        model.addAttribute("role", role);
        model.addAttribute("status", status);
        model.addAttribute("currentUsername", auth.getName());
        return "admin/user-manage";
    }

    // ================= Xem & chá»‰nh sá»­a thĂ´ng tin =================

    @PostMapping("/update/{id}")
    public String update(@PathVariable Integer id,
                         @RequestParam String fullName,
                         @RequestParam String email,
                         @RequestParam(required = false) String phone,
                         Authentication auth, RedirectAttributes ra) {
        User u = userRepository.findById(id).orElseThrow();
        fullName = fullName.trim();
        email = email.trim();
        String newPhone = (phone == null || phone.isBlank()) ? null : phone.trim();

        if (fullName.isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Há» tĂªn khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng");
            return "redirect:/admin/users";
        }
        if (!EMAIL.matcher(email).matches()) {
            ra.addFlashAttribute("errorMessage", "Email khĂ´ng há»£p lá»‡");
            return "redirect:/admin/users";
        }
        final String em = email;
        if (userRepository.findByEmail(em).filter(o -> !o.getUserID().equals(id)).isPresent()) {
            ra.addFlashAttribute("errorMessage", "Email Ä‘Ă£ Ä‘Æ°á»£c dĂ¹ng bá»Ÿi tĂ i khoáº£n khĂ¡c");
            return "redirect:/admin/users";
        }
        if (newPhone != null && !PHONE.matcher(newPhone).matches()) {
            ra.addFlashAttribute("errorMessage", "Sá»‘ Ä‘iá»‡n thoáº¡i khĂ´ng há»£p lá»‡");
            return "redirect:/admin/users";
        }

        List<String> changes = new ArrayList<>();
        if (!fullName.equals(u.getFullName())) {
            changes.add("Há» tĂªn: " + u.getFullName() + " â†’ " + fullName);
            u.setFullName(fullName);
        }
        if (!email.equals(u.getEmail())) {
            changes.add("Email: " + u.getEmail() + " â†’ " + email);
            u.setEmail(email);
            u.setEmailVerified(false);
            u.setEmailVerifyCode(null);
            u.setEmailVerifyExpiry(null);
        }
        if (!java.util.Objects.equals(newPhone, u.getPhone())) {
            changes.add("SÄT: " + (u.getPhone() == null ? "â€”" : u.getPhone()) + " â†’ " + (newPhone == null ? "â€”" : newPhone));
            u.setPhone(newPhone);
            u.setPhoneVerified(false);
            u.setPhoneVerifyCode(null);
            u.setPhoneVerifyExpiry(null);
        }

        if (changes.isEmpty()) {
            ra.addFlashAttribute("errorMessage", "KhĂ´ng cĂ³ thay Ä‘á»•i nĂ o");
            return "redirect:/admin/users";
        }
        userRepository.save(u);
        log(auth, u, "Sá»­a thĂ´ng tin", String.join("; ", changes));
        ra.addFlashAttribute("successMessage", "ÄĂ£ cáº­p nháº­t thĂ´ng tin " + u.getUsername());
        return "redirect:/admin/users";
    }

    // ================= PhĂ¢n quyá»n =================

    @PostMapping("/change-role/{id}")
    public String changeRole(@PathVariable Integer id, @RequestParam String role,
                             Authentication auth, RedirectAttributes ra) {
        User u = userRepository.findById(id).orElseThrow();
        if (!role.equals("ADMIN") && !role.equals("STAFF") && !role.equals("CUSTOMER")) {
            ra.addFlashAttribute("errorMessage", "Vai trĂ² khĂ´ng há»£p lá»‡");
        } else if (isSelf(auth, u)) {
            ra.addFlashAttribute("errorMessage", "KhĂ´ng thá»ƒ tá»± Ä‘á»•i quyá»n cá»§a chĂ­nh mĂ¬nh");
        } else if (!role.equals(u.getRole())) {
            String old = u.getRole();
            u.setRole(role);
            userRepository.save(u);
            log(auth, u, "PhĂ¢n quyá»n", old + " â†’ " + role);
            ra.addFlashAttribute("successMessage", u.getUsername() + " Ä‘Ă£ chuyá»ƒn sang " + role);
        }
        return "redirect:/admin/users";
    }

    // ================= KhĂ³a / má»Ÿ khĂ³a =================

    @PostMapping("/lock/{id}")
    public String lock(@PathVariable Integer id,
                       @RequestParam int days,                 // 0 = vÄ©nh viá»…n
                       @RequestParam(required = false) String reason,
                       Authentication auth, RedirectAttributes ra) {
        User u = userRepository.findById(id).orElseThrow();
        if (isSelf(auth, u)) {
            ra.addFlashAttribute("errorMessage", "KhĂ´ng thá»ƒ tá»± khĂ³a tĂ i khoáº£n cá»§a mĂ¬nh");
            return "redirect:/admin/users";
        }
        if (days < 0 || days > 3650) days = 0;

        String r = (reason == null || reason.isBlank()) ? null
                : reason.trim().substring(0, Math.min(reason.trim().length(), 300));
        u.setIsActive(false);
        u.setLockedUntil(days > 0 ? LocalDateTime.now().plusDays(days) : null);
        u.setLockReason(r);
        userRepository.save(u);

        String time = days > 0 ? "Ä‘áº¿n " + u.getLockedUntil().format(FMT) + " (" + days + " ngĂ y)" : "vÄ©nh viá»…n";
        log(auth, u, "KhĂ³a tĂ i khoáº£n", time + (r != null ? ". LĂ½ do: " + r : ""));
        ra.addFlashAttribute("successMessage", "ÄĂ£ khĂ³a " + u.getUsername() + " " + time);
        return "redirect:/admin/users";
    }

    @PostMapping("/unlock/{id}")
    public String unlock(@PathVariable Integer id, Authentication auth, RedirectAttributes ra) {
        User u = userRepository.findById(id).orElseThrow();
        u.setIsActive(true);
        u.setLockedUntil(null);
        u.setLockReason(null);
        userRepository.save(u);
        log(auth, u, "Má»Ÿ khĂ³a", "Má»Ÿ khĂ³a thá»§ cĂ´ng");
        ra.addFlashAttribute("successMessage", "ÄĂ£ má»Ÿ khĂ³a " + u.getUsername());
        return "redirect:/admin/users";
    }

    // ================= Lá»‹ch sá»­ mua hĂ ng =================

    @GetMapping("/{id}/orders")
    public String orders(@PathVariable Integer id, Model model) {
        User u = userRepository.findById(id).orElseThrow();
        List<Order> orders = orderRepository.findByUser_UserIDOrderByOrderDateDesc(id);
        BigDecimal spent = orders.stream()
                .filter(o -> "COMPLETED".equals(o.getStatus()))
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        model.addAttribute("target", u);
        model.addAttribute("orders", orders);
        model.addAttribute("spent", spent);
        return "admin/user-orders";
    }

    // ================= Lá»‹ch sá»­ hoáº¡t Ä‘á»™ng & quáº£n trá»‹ =================

    @Getter @AllArgsConstructor
    public static class UserEvent {
        private LocalDateTime time;
        private String group;   // "Hoáº¡t Ä‘á»™ng" | "Quáº£n trá»‹"
        private String text;
    }

    @GetMapping("/{id}/history")
    public String history(@PathVariable Integer id, Model model) {
        User u = userRepository.findById(id).orElseThrow();
        List<UserEvent> events = new ArrayList<>();

        if (u.getCreatedDate() != null) {
            events.add(new UserEvent(u.getCreatedDate(), "Hoáº¡t Ä‘á»™ng", "Táº¡o tĂ i khoáº£n"));
        }
        for (Order o : orderRepository.findByUser_UserIDOrderByOrderDateDesc(id)) {
            events.add(new UserEvent(o.getOrderDate(), "Hoáº¡t Ä‘á»™ng",
                    "Äáº·t Ä‘Æ¡n #" + o.getOrderID() + " (" + o.getTotalAmount().toBigInteger() + " Ä‘) - " + o.getStatus()));
        }
        for (ProductReview r : reviewRepository.findByUser_UserID(id)) {
            events.add(new UserEvent(r.getCreatedDate(), "Hoáº¡t Ä‘á»™ng",
                    "ÄĂ¡nh giĂ¡ " + r.getRating() + " sao: " + r.getProduct().getName()));
        }
        for (AdminActionLog l : logRepository.findByTargetUserIDOrderByCreatedDateDesc(id)) {
            events.add(new UserEvent(l.getCreatedDate(), "Quáº£n trá»‹",
                    l.getAction() + ": " + l.getDetail() + " (bá»Ÿi " + l.getAdminUsername() + ")"));
        }
        events.removeIf(e -> e.getTime() == null);
        events.sort(Comparator.comparing(UserEvent::getTime).reversed());

        model.addAttribute("target", u);
        model.addAttribute("events", events);
        return "admin/user-history";
    }

    @GetMapping("/logs")
    public String allLogs(Model model) {
        model.addAttribute("logs", logRepository.findTop200ByOrderByCreatedDateDesc());
        return "admin/user-logs";
    }

    // ================= YĂªu cáº§u xĂ³a tĂ i khoáº£n =================

    @PostMapping("/approve-delete/{id}")
    @Transactional
    public String approveDelete(@PathVariable Integer id, Authentication auth) {
        User user = userRepository.findById(id).orElseThrow();
        if (!Boolean.TRUE.equals(user.getDeletionRequested()) || "ADMIN".equals(user.getRole())) {
            return "redirect:/admin/users";
        }

        // Giá»¯ Ä‘Æ¡n hĂ ng (doanh thu, tá»“n kho) nhÆ°ng gá»¡ má»i thĂ´ng tin liĂªn quan tá»›i ngÆ°á»i dĂ¹ng
        List<Order> orders = orderRepository.findByUser_UserID(id);
        for (Order o : orders) {
            o.setUser(null);
            o.setShippingAddress(null);
        }
        orderRepository.saveAll(orders);
        orderRepository.flush();

        wishlistRepository.deleteByUser_UserID(id);
        reviewRepository.deleteByUser_UserID(id);

        log(auth, user, "XĂ³a tĂ i khoáº£n", "Cháº¥p thuáº­n yĂªu cáº§u xĂ³a; giá»¯ " + orders.size() + " Ä‘Æ¡n hĂ ng (áº©n danh)");
        userRepository.delete(user);
        return "redirect:/admin/users";
    }

    @PostMapping("/reject-delete/{id}")
    public String rejectDelete(@PathVariable Integer id, Authentication auth) {
        User user = userRepository.findById(id).orElseThrow();
        user.setDeletionRequested(false);
        user.setDeletionRequestedDate(null);
        user.setDeletionReason(null);
        userRepository.save(user);
        log(auth, user, "Tá»« chá»‘i xĂ³a", "Tá»« chá»‘i yĂªu cáº§u xĂ³a tĂ i khoáº£n");
        return "redirect:/admin/users";
    }
}
