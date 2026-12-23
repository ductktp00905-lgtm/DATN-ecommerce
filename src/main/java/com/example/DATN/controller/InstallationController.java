package com.example.DATN.controller;

import com.example.DATN.entity.InstallationBooking;
import com.example.DATN.entity.User;
import com.example.DATN.repository.InstallationBookingRepository;
import com.example.DATN.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Trang Đặt lịch Lắp đặt, Bảo trì & Vệ sinh điện máy tại nhà (chuẩn Dịch vụ Tận Tâm siêu thị điện máy).
 */
@Controller
@RequestMapping("/installation")
public class InstallationController {

    @Autowired
    private InstallationBookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    private User resolveLoggedInUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return userRepository.findByUsername(auth.getName()).orElse(null);
    }

    @GetMapping
    public String page(@RequestParam(required = false) String phone,
                       @RequestParam(required = false) String device,
                       @RequestParam(required = false) Integer orderId,
                       Authentication auth,
                       Model model) {
        User currentUser = resolveLoggedInUser(auth);
        String cleanPhone = phone != null ? phone.trim() : "";

        List<InstallationBooking> myBookings;
        if (!cleanPhone.isEmpty()) {
            myBookings = bookingRepository.findByCustomerPhoneContainingOrderByCreatedAtDesc(cleanPhone);
        } else if (currentUser != null) {
            myBookings = bookingRepository.findByUser_UserIDOrderByCreatedAtDesc(currentUser.getUserID());
        } else {
            myBookings = List.of();
        }

        model.addAttribute("loggedInUser", currentUser);
        model.addAttribute("lookupPhone", cleanPhone);
        model.addAttribute("prefillDevice", device != null ? device : "");
        model.addAttribute("prefillOrderId", orderId);
        model.addAttribute("minDate", LocalDate.now());
        model.addAttribute("defaultDate", LocalDate.now().plusDays(1));
        model.addAttribute("bookings", myBookings);
        return "installation/booking";
    }

    @PostMapping("/book")
    public String submitBooking(@RequestParam String serviceType,
                                @RequestParam String deviceInfo,
                                @RequestParam String customerName,
                                @RequestParam String customerPhone,
                                @RequestParam String address,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate preferredDate,
                                @RequestParam String timeSlot,
                                @RequestParam(required = false) Integer orderId,
                                @RequestParam(required = false) String note,
                                Authentication auth,
                                RedirectAttributes ra) {
        String cName = customerName != null ? customerName.trim() : "";
        String cPhone = customerPhone != null ? customerPhone.trim() : "";
        String cAddr = address != null ? address.trim() : "";
        String cDev = deviceInfo != null ? deviceInfo.trim() : "";

        if (cName.isEmpty() || cPhone.isEmpty() || cAddr.isEmpty() || cDev.isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Vui lòng điền đầy đủ Thiết bị, Họ tên, SĐT và Địa chỉ lắp đặt/bảo trì.");
            return "redirect:/installation";
        }
        if (preferredDate == null || preferredDate.isBefore(LocalDate.now())) {
            ra.addFlashAttribute("errorMessage", "Ngày hẹn lắp đặt phải từ hôm nay trở đi.");
            return "redirect:/installation";
        }

        User currentUser = resolveLoggedInUser(auth);
        InstallationBooking booking = new InstallationBooking();
        booking.setUser(currentUser);
        booking.setOrderId(orderId);
        booking.setServiceType(serviceType != null && !serviceType.isBlank() ? serviceType.trim() : "INSTALL_TV_FRIDGE_WASHER");
        booking.setDeviceInfo(cDev.length() > 190 ? cDev.substring(0, 190) : cDev);
        booking.setCustomerName(cName.length() > 110 ? cName.substring(0, 110) : cName);
        booking.setCustomerPhone(cPhone.length() > 28 ? cPhone.substring(0, 28) : cPhone);
        booking.setAddress(cAddr.length() > 380 ? cAddr.substring(0, 380) : cAddr);
        booking.setPreferredDate(preferredDate);
        booking.setTimeSlot(timeSlot != null && !timeSlot.isBlank() ? timeSlot.trim() : "08:00 - 10:00");
        booking.setNote(note != null && !note.trim().isEmpty()
                ? (note.trim().length() > 380 ? note.trim().substring(0, 380) : note.trim()) : null);
        booking.setStatus("PENDING");
        booking.setCreatedAt(LocalDateTime.now());
        booking.setUpdatedAt(LocalDateTime.now());

        InstallationBooking saved = bookingRepository.save(booking);
        ra.addFlashAttribute("successMessage",
                "Đã tiếp nhận lịch hẹn #" + saved.getBookingID() + " (" + saved.getServiceTypeLabel()
                        + ") vào khung giờ " + saved.getTimeSlot() + " ngày " + saved.getPreferredDate()
                        + "! Kỹ thuật viên FlareHub sẽ gọi xác nhận tới số " + cPhone + ".");
        return "redirect:/installation?phone=" + cPhone;
    }
}
