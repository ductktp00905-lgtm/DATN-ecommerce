package com.example.DATN.controller.admin;

import com.example.DATN.entity.User;
import com.example.DATN.entity.WarrantyRequest;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WarrantyRequestRepository;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Trang quản lý Bảo hành điện tử & Đổi trả 1-1 (30 ngày) dành cho Admin và Nhân viên (STAFF).
 */
@Controller
@RequestMapping("/admin/warranties")
public class AdminWarrantyController {

    private static final Set<String> VALID_STATUSES = Set.of(
            "PENDING", "PROCESSING", "APPROVED", "COMPLETED", "REJECTED"
    );

    @Autowired
    private WarrantyRequestRepository warrantyRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @GetMapping
    public String list(@RequestParam(required = false, defaultValue = "ALL") String status,
                       @RequestParam(required = false, defaultValue = "ALL") String type,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Model model) {
        List<WarrantyRequest> all = warrantyRequestRepository.findAllByOrderByCreatedAtDesc();

        long pendingCount = all.stream().filter(w -> "PENDING".equalsIgnoreCase(w.getStatus())).count();
        long processingCount = all.stream().filter(w -> "PROCESSING".equalsIgnoreCase(w.getStatus())).count();
        long approvedCount = all.stream().filter(w -> "APPROVED".equalsIgnoreCase(w.getStatus())).count();
        long completedCount = all.stream().filter(w -> "COMPLETED".equalsIgnoreCase(w.getStatus())).count();
        long rejectedCount = all.stream().filter(w -> "REJECTED".equalsIgnoreCase(w.getStatus())).count();

        String cleanStatus = status != null ? status.trim().toUpperCase(Locale.ROOT) : "ALL";
        String cleanType = type != null ? type.trim().toUpperCase(Locale.ROOT) : "ALL";
        String cleanKw = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";

        List<WarrantyRequest> filtered = all.stream()
                .filter(w -> "ALL".equals(cleanStatus) || cleanStatus.equalsIgnoreCase(w.getStatus()))
                .filter(w -> "ALL".equals(cleanType) || cleanType.equalsIgnoreCase(w.getRequestType()))
                .filter(w -> {
                    if (cleanKw.isEmpty()) return true;
                    String kwNoHash = cleanKw.startsWith("#") ? cleanKw.substring(1) : cleanKw;
                    if (w.getWarrantyID() != null && String.valueOf(w.getWarrantyID()).equals(kwNoHash)) return true;
                    if (w.getOrder() != null && w.getOrder().getOrderID() != null
                            && String.valueOf(w.getOrder().getOrderID()).equals(kwNoHash)) return true;
                    if (w.getCustomerName() != null && w.getCustomerName().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    if (w.getCustomerPhone() != null && w.getCustomerPhone().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    if (w.getProduct() != null && w.getProduct().getName() != null
                            && w.getProduct().getName().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    return false;
                })
                .toList();

        PaginationUtil.PageResult<WarrantyRequest> pageResult = PaginationUtil.paginate(filtered, page, size);

        model.addAttribute("warranties", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("selectedStatus", cleanStatus);
        model.addAttribute("selectedType", cleanType);
        model.addAttribute("keyword", keyword);
        model.addAttribute("totalCount", all.size());
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("processingCount", processingCount);
        model.addAttribute("approvedCount", approvedCount);
        model.addAttribute("completedCount", completedCount);
        model.addAttribute("rejectedCount", rejectedCount);

        return "admin/warranty-manage";
    }

    @PostMapping("/{id}/update")
    public String updateStatus(@PathVariable Integer id,
                               @RequestParam String status,
                               @RequestParam(required = false) String adminNote,
                               @RequestParam(required = false, defaultValue = "ALL") String returnStatus,
                               Principal principal,
                               RedirectAttributes redirectAttributes) {
        String normalized = status != null ? status.trim().toUpperCase(Locale.ROOT) : "";
        if (!VALID_STATUSES.contains(normalized)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Trạng thái bảo hành không hợp lệ.");
            return "redirect:/admin/warranties?status=" + returnStatus;
        }

        WarrantyRequest req = warrantyRequestRepository.findById(id).orElse(null);
        if (req == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy phiếu bảo hành #" + id + ".");
            return "redirect:/admin/warranties?status=" + returnStatus;
        }

        String actorName = "Quản trị viên";
        if (principal != null) {
            User actor = userRepository.findByUsername(principal.getName()).orElse(null);
            if (actor != null) {
                actorName = (actor.getFullName() != null && !actor.getFullName().isBlank())
                        ? actor.getFullName() : actor.getUsername();
            } else {
                actorName = principal.getName();
            }
        }

        req.setStatus(normalized);
        if (adminNote != null) {
            String note = adminNote.trim();
            req.setAdminNote(note.length() > 380 ? note.substring(0, 380) : note);
        }
        req.setHandledBy(actorName);
        req.setUpdatedAt(LocalDateTime.now());
        warrantyRequestRepository.save(req);

        redirectAttributes.addFlashAttribute("successMessage",
                "Đã cập nhật phiếu bảo hành #" + req.getWarrantyID() + " sang trạng thái \"" + req.getStatusLabel() + "\".");
        return "redirect:/admin/warranties?status=" + returnStatus;
    }
}
