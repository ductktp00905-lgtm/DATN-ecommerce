package com.example.DATN.controller;

import com.example.DATN.entity.PointTransaction;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.PointTransactionRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.LoyaltyPointService;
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

import java.util.List;

/**
 * Trung tâm Tích điểm Thành viên & Đổi quà F-Member VIP cho khách hàng.
 */
@Controller
@RequestMapping("/loyalty")
public class LoyaltyController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PointTransactionRepository pointTransactionRepository;

    @Autowired
    private LoyaltyPointService loyaltyPointService;

    private User resolveCurrentUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return userRepository.findByUsername(auth.getName()).orElse(null);
    }

    @GetMapping
    public String loyaltyPortal(Authentication auth, Model model) {
        User user = resolveCurrentUser(auth);
        List<PointTransaction> transactions = (user != null)
                ? pointTransactionRepository.findByUser_UserIDOrderByCreatedAtDesc(user.getUserID())
                : List.of();

        model.addAttribute("member", user);
        model.addAttribute("redeemOptions", LoyaltyPointService.REDEEM_OPTIONS);
        model.addAttribute("transactions", transactions);
        return "loyalty/loyalty";
    }

    @PostMapping("/redeem")
    public String redeemVoucher(@RequestParam String optionCode,
                                Authentication auth,
                                RedirectAttributes ra) {
        User user = resolveCurrentUser(auth);
        if (user == null) {
            ra.addFlashAttribute("errorMessage", "Vui lòng đăng nhập để đổi điểm F-Member lấy Voucher giảm giá.");
            return "redirect:/auth/login";
        }
        try {
            Voucher voucher = loyaltyPointService.redeemPointsForVoucher(user.getUserID(), optionCode);
            ra.addFlashAttribute("successMessage",
                    "Đổi điểm thành công! Mã Voucher độc quyền của bạn là: " + voucher.getCode()
                            + " (dùng ngay tại bước thanh toán, hiệu lực 30 ngày).");
            ra.addFlashAttribute("redeemedVoucherCode", voucher.getCode());
        } catch (IllegalStateException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/loyalty";
    }
}
