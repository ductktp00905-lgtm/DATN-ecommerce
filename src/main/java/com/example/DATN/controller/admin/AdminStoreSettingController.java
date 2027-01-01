package com.example.DATN.controller.admin;

import com.example.DATN.config.GlobalControllerAdvice;
import com.example.DATN.entity.AdminActionLog;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.AdminActionLogRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.service.AccountVerificationService;
import com.example.DATN.service.RealOtpDeliveryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/admin/store-settings")
public class AdminStoreSettingController {

    private static final Pattern SIMPLE_EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    private StoreSettingRepository storeSettingRepository;

    @Autowired
    private AdminActionLogRepository adminActionLogRepository;

    @Autowired(required = false)
    private RealOtpDeliveryService realOtpDeliveryService;

    @Autowired(required = false)
    private AccountVerificationService accountVerificationService;

    @GetMapping
    public String showForm(Model model) {
        StoreSetting setting = storeSettingRepository.findTopByOrderByIdAsc().orElseGet(() -> {
            StoreSetting def = new StoreSetting();
            return storeSettingRepository.save(def);
        });
        model.addAttribute("setting", setting);
        model.addAttribute("emailOtpReady", realOtpDeliveryService != null && realOtpDeliveryService.isEmailSmtpConfigured());
        model.addAttribute("smsOtpReady", realOtpDeliveryService != null && realOtpDeliveryService.isSmsGatewayConfigured());
        model.addAttribute("googleOAuthReady", realOtpDeliveryService != null && realOtpDeliveryService.isGoogleOAuthConfigured());
        model.addAttribute("facebookOAuthReady", realOtpDeliveryService != null && realOtpDeliveryService.isFacebookOAuthConfigured());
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

    /**
     * Lưu cấu hình Cổng gửi mã OTP thật (Gmail SMTP / SMS / WhatsApp) & OAuth2 Google / Facebook.
     * Có hiệu lực ngay lập tức mà không cần khởi động lại máy chủ!
     */
    @PostMapping("/otp-gateway")
    public String updateOtpGateway(@RequestParam(required = false, defaultValue = "smtp.gmail.com") String smtpHost,
                                   @RequestParam(required = false, defaultValue = "587") Integer smtpPort,
                                   @RequestParam(required = false, defaultValue = "") String smtpUsername,
                                   @RequestParam(required = false, defaultValue = "") String smtpPassword,
                                   @RequestParam(required = false, defaultValue = "FlareHub Security") String smtpFromName,
                                   @RequestParam(required = false, defaultValue = "NONE") String smsProvider,
                                   @RequestParam(required = false, defaultValue = "") String smsApiKey,
                                   @RequestParam(required = false, defaultValue = "") String smsApiSecret,
                                   @RequestParam(required = false, defaultValue = "") String smsSender,
                                   @RequestParam(required = false, defaultValue = "") String smsWebhookUrl,
                                   @RequestParam(required = false, defaultValue = "") String googleClientId,
                                   @RequestParam(required = false, defaultValue = "") String googleClientSecret,
                                   @RequestParam(required = false, defaultValue = "") String facebookClientId,
                                   @RequestParam(required = false, defaultValue = "") String facebookClientSecret,
                                   Principal principal,
                                   RedirectAttributes ra) {
        StoreSetting setting = storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new);
        setting.setSmtpHost(smtpHost != null && !smtpHost.isBlank() ? smtpHost.trim() : "smtp.gmail.com");
        setting.setSmtpPort((smtpPort != null && smtpPort > 0 && smtpPort <= 65535) ? smtpPort : 587);
        setting.setSmtpUsername(smtpUsername != null ? smtpUsername.trim() : "");
        // Chỉ ghi đè mật khẩu SMTP nếu Admin có nhập mới (tránh xóa nhầm khi lưu phần khác)
        if (smtpPassword != null && !smtpPassword.trim().isEmpty()) {
            setting.setSmtpPassword(smtpPassword.replaceAll("\\s+", ""));
        }
        setting.setSmtpFromName(smtpFromName != null && !smtpFromName.isBlank() ? smtpFromName.trim() : "FlareHub Security");

        setting.setSmsProvider(smsProvider != null ? smsProvider.trim().toUpperCase() : "NONE");
        setting.setSmsApiKey(smsApiKey != null ? smsApiKey.trim() : "");
        if (smsApiSecret != null && !smsApiSecret.trim().isEmpty()) {
            setting.setSmsApiSecret(smsApiSecret.trim());
        }
        setting.setSmsSender(smsSender != null ? smsSender.trim() : "");
        setting.setSmsWebhookUrl(smsWebhookUrl != null ? smsWebhookUrl.trim() : "");

        setting.setGoogleClientId(googleClientId != null ? googleClientId.trim() : "");
        if (googleClientSecret != null && !googleClientSecret.trim().isEmpty()) {
            setting.setGoogleClientSecret(googleClientSecret.trim());
        }
        setting.setFacebookClientId(facebookClientId != null ? facebookClientId.trim() : "");
        if (facebookClientSecret != null && !facebookClientSecret.trim().isEmpty()) {
            setting.setFacebookClientSecret(facebookClientSecret.trim());
        }
        setting.setUpdatedAt(LocalDateTime.now());
        storeSettingRepository.save(setting);

        String adminUser = (principal != null) ? principal.getName() : "admin";
        adminActionLogRepository.save(new AdminActionLog(
                adminUser, null, "STORE_SYSTEM", "UPDATE_OTP_GATEWAY",
                "Cập nhật cổng gửi OTP thật (SMTP: " + setting.getSmtpUsername() + ", SMS: " + setting.getSmsProvider() + ")"
        ));
        ra.addFlashAttribute("successMessage", "✅ Đã lưu cấu hình Cổng gửi mã OTP thật (Email SMTP / SMS / OAuth2)! Bạn có thể bấm nút Gửi thử ngay bên dưới.");
        return "redirect:/admin/store-settings#otpGatewaySection";
    }

    /** Gửi thử Email OTP thật ngay tới hộp thư Admin để kiểm tra kết nối Gmail SMTP. */
    @PostMapping("/test-email-otp")
    @ResponseBody
    public Map<String, Object> testRealEmailOtp(@RequestParam String testEmail) {
        Map<String, Object> res = new LinkedHashMap<>();
        if (realOtpDeliveryService == null) {
            res.put("ok", false);
            res.put("message", "Dịch vụ gửi Email OTP chưa sẵn sàng.");
            return res;
        }
        if (accountVerificationService != null) {
            AccountVerificationService.ValidationResult vr = accountVerificationService.validateRealEmail(testEmail);
            if (!vr.valid()) {
                res.put("ok", false);
                res.put("message", vr.message());
                return res;
            }
            testEmail = vr.normalized();
        }
        String sampleCode = String.format("%06d", RANDOM.nextInt(1_000_000));
        RealOtpDeliveryService.DeliveryResult out = realOtpDeliveryService.sendEmailOtp(
                testEmail, "Quản trị viên FlareHub", sampleCode, "Kiểm thử kết nối SMTP", "Admin Portal");
        res.put("ok", out.delivered());
        res.put("message", out.delivered()
                ? "✅ Đã gửi Email OTP thử nghiệm THÀNH CÔNG tới " + testEmail + "! Hãy mở hộp thư Gmail để kiểm tra."
                : out.errorMessage());
        return res;
    }

    /** Gửi thử SMS / WhatsApp OTP thật ngay tới điện thoại Admin. */
    @PostMapping("/test-sms-otp")
    @ResponseBody
    public Map<String, Object> testRealSmsOtp(@RequestParam String testPhone) {
        Map<String, Object> res = new LinkedHashMap<>();
        if (realOtpDeliveryService == null) {
            res.put("ok", false);
            res.put("message", "Dịch vụ gửi SMS OTP chưa sẵn sàng.");
            return res;
        }
        if (accountVerificationService != null) {
            AccountVerificationService.ValidationResult vr = accountVerificationService.validateRealPhone(testPhone);
            if (!vr.valid()) {
                res.put("ok", false);
                res.put("message", vr.message());
                return res;
            }
            testPhone = vr.normalized();
        }
        String sampleCode = String.format("%06d", RANDOM.nextInt(1_000_000));
        RealOtpDeliveryService.DeliveryResult out = realOtpDeliveryService.sendSmsOtp(testPhone, sampleCode, "Kiểm thử SMS");
        res.put("ok", out.delivered());
        res.put("message", out.delivered()
                ? "✅ Đã gửi tin nhắn SMS/WhatsApp OTP thử nghiệm THÀNH CÔNG tới " + testPhone + "! Hãy kiểm tra điện thoại."
                : out.errorMessage());
        return res;
    }
}
