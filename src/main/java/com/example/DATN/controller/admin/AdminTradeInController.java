package com.example.DATN.controller.admin;

import com.example.DATN.entity.TradeInRequest;
import com.example.DATN.repository.TradeInRequestRepository;
import com.example.DATN.service.TradeInService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/admin/trade-in")
public class AdminTradeInController {

    @Autowired
    private TradeInRequestRepository tradeInRequestRepository;

    @Autowired
    private TradeInService tradeInService;

    @GetMapping
    public String list(@RequestParam(required = false, defaultValue = "ALL") String status,
                       @RequestParam(required = false) String keyword,
                       Model model) {
        List<TradeInRequest> all = tradeInRequestRepository.findAllByOrderByCreatedAtDesc();

        long pendingCount = all.stream().filter(r -> "PENDING".equalsIgnoreCase(r.getStatus())).count();
        long approvedCount = all.stream().filter(r -> "APPROVED".equalsIgnoreCase(r.getStatus())).count();
        long completedCount = all.stream().filter(r -> "COMPLETED".equalsIgnoreCase(r.getStatus())).count();
        long rejectedCount = all.stream().filter(r -> "REJECTED".equalsIgnoreCase(r.getStatus())).count();

        String cleanKw = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";
        List<TradeInRequest> filtered = all.stream()
                .filter(r -> "ALL".equalsIgnoreCase(status) || status.equalsIgnoreCase(r.getStatus()))
                .filter(r -> {
                    if (cleanKw.isEmpty()) return true;
                    String hay = ((r.getTradeInID() != null ? "#" + r.getTradeInID() : "") + " "
                            + (r.getCustomerName() != null ? r.getCustomerName() : "") + " "
                            + (r.getCustomerPhone() != null ? r.getCustomerPhone() : "") + " "
                            + (r.getOldDeviceName() != null ? r.getOldDeviceName() : "") + " "
                            + (r.getGeneratedVoucherCode() != null ? r.getGeneratedVoucherCode() : ""))
                            .toLowerCase(Locale.ROOT);
                    return hay.contains(cleanKw);
                })
                .toList();

        model.addAttribute("requests", filtered);
        model.addAttribute("statusFilter", status);
        model.addAttribute("keyword", keyword);
        model.addAttribute("totalCount", all.size());
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("approvedCount", approvedCount);
        model.addAttribute("completedCount", completedCount);
        model.addAttribute("rejectedCount", rejectedCount);
        return "admin/tradein-manage";
    }

    @PostMapping("/{id}/update")
    public String update(@PathVariable Integer id,
                         @RequestParam String status,
                         @RequestParam(required = false) BigDecimal customOffer,
                         @RequestParam(required = false) String adminNote,
                         RedirectAttributes ra) {
        try {
            TradeInRequest updated = tradeInService.updateStatus(id, status, customOffer, adminNote);
            String msg = "Đã cập nhật hồ sơ Thu cũ đổi mới #" + updated.getTradeInID()
                    + " → " + updated.getStatusLabel();
            if (updated.getGeneratedVoucherCode() != null && !updated.getGeneratedVoucherCode().isBlank()) {
                msg += " · Mã trợ giá: " + updated.getGeneratedVoucherCode();
            }
            ra.addFlashAttribute("successMessage", msg);
        } catch (IllegalStateException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/trade-in";
    }
}
