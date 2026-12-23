package com.example.DATN.controller.admin;

import com.example.DATN.entity.InstallationBooking;
import com.example.DATN.entity.User;
import com.example.DATN.repository.InstallationBookingRepository;
import com.example.DATN.repository.UserRepository;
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
 * Trang quản lý Lịch Lắp đặt & Bảo trì Điện máy tại nhà (Admin & STAFF).
 */
@Controller
@RequestMapping("/admin/installations")
public class AdminInstallationController {

    private static final Set<String> VALID_STATUSES = Set.of(
            "PENDING", "ASSIGNED", "IN_PROGRESS", "COMPLETED", "CANCELLED"
    );

    @Autowired
    private InstallationBookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    @GetMapping
    public String list(@RequestParam(required = false, defaultValue = "ALL") String status,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Model model) {
        List<InstallationBooking> all = bookingRepository.findAllByOrderByCreatedAtDesc();

        long pendingCount = all.stream().filter(b -> "PENDING".equalsIgnoreCase(b.getStatus())).count();
        long assignedCount = all.stream().filter(b -> "ASSIGNED".equalsIgnoreCase(b.getStatus())).count();
        long inProgressCount = all.stream().filter(b -> "IN_PROGRESS".equalsIgnoreCase(b.getStatus())).count();
        long completedCount = all.stream().filter(b -> "COMPLETED".equalsIgnoreCase(b.getStatus())).count();

        String cleanSt = status != null ? status.trim().toUpperCase(Locale.ROOT) : "ALL";
        String cleanKw = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";

        List<InstallationBooking> filtered = all.stream()
                .filter(b -> "ALL".equals(cleanSt) || cleanSt.equalsIgnoreCase(b.getStatus()))
                .filter(b -> {
                    if (cleanKw.isEmpty()) return true;
                    String kwNoHash = cleanKw.startsWith("#") ? cleanKw.substring(1) : cleanKw;
                    if (b.getBookingID() != null && String.valueOf(b.getBookingID()).equals(kwNoHash)) return true;
                    if (b.getCustomerName() != null && b.getCustomerName().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    if (b.getCustomerPhone() != null && b.getCustomerPhone().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    if (b.getDeviceInfo() != null && b.getDeviceInfo().toLowerCase(Locale.ROOT).contains(cleanKw)) return true;
                    return false;
                })
                .toList();

        PaginationUtil.PageResult<InstallationBooking> pageResult = PaginationUtil.paginate(filtered, page, size);

        model.addAttribute("bookings", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("selectedStatus", cleanSt);
        model.addAttribute("keyword", keyword);
        model.addAttribute("totalCount", all.size());
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("assignedCount", assignedCount);
        model.addAttribute("inProgressCount", inProgressCount);
        model.addAttribute("completedCount", completedCount);
        return "admin/installation-manage";
    }

    @PostMapping("/{id}/update")
    public String update(@PathVariable Integer id,
                         @RequestParam String status,
                         @RequestParam(required = false) String technicianName,
                         @RequestParam(required = false) String adminNote,
                         @RequestParam(required = false, defaultValue = "ALL") String returnStatus,
                         Principal principal,
                         RedirectAttributes ra) {
        String normSt = status != null ? status.trim().toUpperCase(Locale.ROOT) : "";
        if (!VALID_STATUSES.contains(normSt)) {
            ra.addFlashAttribute("errorMessage", "Trạng thái lịch lắp đặt không hợp lệ.");
            return "redirect:/admin/installations?status=" + returnStatus;
        }
        InstallationBooking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy lịch lắp đặt #" + id);
            return "redirect:/admin/installations?status=" + returnStatus;
        }

        booking.setStatus(normSt);
        if (technicianName != null && !technicianName.trim().isEmpty()) {
            booking.setTechnicianName(technicianName.trim());
        } else if (principal != null && (booking.getTechnicianName() == null || booking.getTechnicianName().isBlank())) {
            User actor = userRepository.findByUsername(principal.getName()).orElse(null);
            booking.setTechnicianName(actor != null && actor.getFullName() != null && !actor.getFullName().isBlank()
                    ? actor.getFullName() : principal.getName());
        }
        if (adminNote != null) {
            String cleanNote = adminNote.trim();
            booking.setAdminNote(cleanNote.length() > 380 ? cleanNote.substring(0, 380) : cleanNote);
        }
        booking.setUpdatedAt(LocalDateTime.now());
        bookingRepository.save(booking);

        ra.addFlashAttribute("successMessage",
                "Đã cập nhật lịch lắp đặt #" + booking.getBookingID() + " sang \"" + booking.getStatusLabel() + "\".");
        return "redirect:/admin/installations?status=" + returnStatus;
    }
}
