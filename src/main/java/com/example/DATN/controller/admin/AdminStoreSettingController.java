package com.example.DATN.controller.admin;

import com.example.DATN.config.GlobalControllerAdvice;
import com.example.DATN.entity.AdminActionLog;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.AdminActionLogRepository;
import com.example.DATN.repository.StoreSettingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/admin/store-settings")
public class AdminStoreSettingController {

    private static final Pattern SIMPLE_EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @Autowired
    private StoreSettingRepository storeSettingRepository;

    @Autowired
    private AdminActionLogRepository adminActionLogRepository;

    @GetMapping
    public String showForm(Model model) {
        StoreSetting setting = storeSettingRepository.findTopByOrderByIdAsc().orElseGet(() -> {
            StoreSetting def = new StoreSetting();
            return storeSettingRepository.save(def);
        });
        model.addAttribute("setting", setting);
        return "admin/store-settings";
    }

    @PostMapping
    public String updateStoreSetting(@ModelAttribute StoreSetting form,
                                     Principal principal,
                                     RedirectAttributes ra) {
        String storeName = form.getStoreName() != null ? form.getStoreName().trim() : "";
        String address = form.getAddress() != null ? form.getAddress().trim() : "";
        String phone = form.getPhone() != null ? form.getPhone().trim() : "";
        String email = form.getEmail() != null ? form.getEmail().trim() : "";
        String openingHours = form.getOpeningHours() != null ? form.getOpeningHours().trim() : "";
        String rawMapUrl = form.getMapEmbedUrl() != null ? form.getMapEmbedUrl().trim() : "";

        if (storeName.isEmpty() || storeName.length() > 255) {
            ra.addFlashAttribute("errorMessage", "Tên cửa hàng không được để trống và tối đa 255 ký tự.");
            return "redirect:/admin/store-settings";
        }
        if (address.isEmpty() || address.length() > 500) {
            ra.addFlashAttribute("errorMessage", "Địa chỉ cửa hàng không được để trống và tối đa 500 ký tự.");
            return "redirect:/admin/store-settings";
        }
        if (phone.isEmpty() || phone.length() > 100) {
            ra.addFlashAttribute("errorMessage", "Hotline cửa hàng không được để trống và tối đa 100 ký tự.");
            return "redirect:/admin/store-settings";
        }
        if (!email.isEmpty() && (email.length() > 100 || !SIMPLE_EMAIL_PATTERN.matcher(email).matches())) {
            ra.addFlashAttribute("errorMessage", "Định dạng email hỗ trợ không hợp lệ.");
            return "redirect:/admin/store-settings";
        }
        if (openingHours.length() > 200) {
            ra.addFlashAttribute("errorMessage", "Giờ mở cửa tối đa 200 ký tự.");
            return "redirect:/admin/store-settings";
        }

        String validatedMapUrl = "";
        if (!rawMapUrl.isEmpty()) {
            String safeUrl = GlobalControllerAdvice.extractSafeGoogleMapsUrl(rawMapUrl);
            if (safeUrl == null) {
                ra.addFlashAttribute("errorMessage",
                        "URL nhúng bản đồ không hợp lệ. Vui lòng dán đúng link hoặc thẻ <iframe> từ Google Maps (google.com/maps hoặc maps.google.com).");
                return "redirect:/admin/store-settings";
            }
            validatedMapUrl = safeUrl;
        }

        StoreSetting setting = storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new);
        setting.setStoreName(storeName);
        setting.setAddress(address);
        setting.setPhone(phone);
        setting.setEmail(email);
        setting.setOpeningHours(openingHours);
        setting.setMapEmbedUrl(validatedMapUrl);
        setting.setUpdatedAt(LocalDateTime.now());

        storeSettingRepository.save(setting);

        // Ghi log hành động admin
        String adminUser = (principal != null) ? principal.getName() : "admin";
        String detail = "Cập nhật thông tin cửa hàng & bản đồ Google Maps: " + setting.getAddress();
        if (detail.length() > 500) {
            detail = detail.substring(0, 497) + "...";
        }
        adminActionLogRepository.save(new AdminActionLog(
                adminUser,
                null,
                "STORE_SYSTEM",
                "UPDATE_STORE_SETTINGS",
                detail
        ));

        ra.addFlashAttribute("successMessage", "Đã cập nhật thông tin cửa hàng & bản đồ Google Maps thành công!");
        return "redirect:/admin/store-settings";
    }
}
