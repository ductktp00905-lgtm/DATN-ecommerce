package com.example.DATN.controller.admin;

import com.example.DATN.entity.PointTransaction;
import com.example.DATN.entity.User;
import com.example.DATN.repository.PointTransactionRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.LoyaltyPointService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Trang Quản lý Tích điểm & Thành viên VIP F-Member (ADMIN-only).
 */
@Controller
@RequestMapping("/admin/loyalty")
public class AdminLoyaltyController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PointTransactionRepository pointTransactionRepository;

    @Autowired
    private LoyaltyPointService loyaltyPointService;

    @GetMapping
    public String list(@RequestParam(required = false, defaultValue = "ALL") String tier,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Model model) {
        List<User> allUsers = userRepository.findAll();

        long diamondCount = allUsers.stream().filter(u -> "F-Diamond".equals(u.getMemberTier())).count();
        long goldCount = allUsers.stream().filter(u -> "F-Gold".equals(u.getMemberTier())).count();
        long silverCount = allUsers.stream().filter(u -> "F-Silver".equals(u.getMemberTier())).count();
        long newCount = allUsers.stream().filter(u -> "F-New".equals(u.getMemberTier())).count();
        long totalCirculatingPoints = allUsers.stream().mapToLong(User::getSafeLoyaltyPoints).sum();

        String cleanTier = tier != null ? tier.trim() : "ALL";
        String cleanKw = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";

        List<User> filteredMembers = allUsers.stream()
                .filter(u -> "ALL".equalsIgnoreCase(cleanTier) || cleanTier.equalsIgnoreCase(u.getMemberTier()))
                .filter(u -> {
                    if (cleanKw.isEmpty()) return true;
                    if (u.getUsername() != null && u.getUsername().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    if (u.getFullName() != null && u.getFullName().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    if (u.getPhone() != null && u.getPhone().contains(cleanKw)) return true;
                    if (u.getEmail() != null && u.getEmail().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    return false;
                })
                .sorted(Comparator.comparingInt(User::getSafeLifetimePoints).reversed()
                        .thenComparingInt(User::getSafeLoyaltyPoints).reversed())
                .toList();

        PaginationUtil.PageResult<User> pageResult = PaginationUtil.paginate(filteredMembers, page, size);
        List<PointTransaction> recentTx = pointTransactionRepository.findAllByOrderByCreatedAtDesc().stream()
                .limit(20)
                .toList();

        model.addAttribute("members", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("recentTransactions", recentTx);
        model.addAttribute("selectedTier", cleanTier);
        model.addAttribute("keyword", keyword);
        model.addAttribute("diamondCount", diamondCount);
        model.addAttribute("goldCount", goldCount);
        model.addAttribute("silverCount", silverCount);
        model.addAttribute("newCount", newCount);
        model.addAttribute("totalCirculatingPoints", totalCirculatingPoints);
        return "admin/loyalty-manage";
    }

    @PostMapping("/adjust")
    public String adjustPoints(@RequestParam Integer userId,
                               @RequestParam Integer deltaPoints,
                               @RequestParam(required = false) String reason,
                               Principal principal,
                               RedirectAttributes ra) {
        String adminName = principal != null ? principal.getName() : "admin";
        try {
            PointTransaction tx = loyaltyPointService.adminAdjustPoints(userId, deltaPoints, reason, adminName);
            ra.addFlashAttribute("successMessage",
                    "Đã " + (deltaPoints > 0 ? "cộng +" : "trừ ") + deltaPoints
                            + " điểm cho tài khoản " + tx.getUser().getUsername()
                            + " (Số dư mới: " + tx.getBalanceAfter() + " điểm · Hạng: " + tx.getUser().getMemberTier() + ").");
        } catch (IllegalStateException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/loyalty";
    }
}
