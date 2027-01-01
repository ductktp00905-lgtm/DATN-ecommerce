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
        model.addAttribute("whatsappOtpReady", realOtpDeliveryService != null && realOtpDeliveryService.isWhatsAppOtpConfigured());
        model.addAttribute("zaloOtpReady", realOtpDeliveryService != null && realOtpDeliveryService.isZaloOtpConfigured());
        model.addAttribute("facebookMessengerReady", realOtpDeliveryService != null && realOtpDeliveryService.isFacebookMessengerConfigured());
        model.addAttribute("tiktokOtpReady", realOtpDeliveryService != null && realOtpDeliveryService.isTikTokOtpConfigured());
        model.addAttribute("googleOAuthReady", realOtpDeliveryService != null && realOtpDeliveryService.isGoogleOAuthConfigured());
        model.addAttribute("facebookOAuthReady", realOtpDeliveryService != null && realOtpDeliveryService.isFacebookOAuthConfigured());
        model.addAttribute("tiktokOAuthReady", realOtpDeliveryService != null && realOtpDeliveryService.isTikTokOAuthConfigured());
        model.addAttribute("zaloOAuthReady", realOtpDeliveryService != null && realOtpDeliveryService.isZaloOAuthConfigured());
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
     * Lưu cấu hình Cổng gửi mã OTP thật theo từng nền tảng (Email/Gmail, WhatsApp Cloud API,
     * Zalo ZNS, Facebook Messenger, TikTok, SMS) & OAuth2 chính thức (Google / Facebook / TikTok / Zalo).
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
                                   @RequestParam(required = false, defaultValue = "") String facebookPageAccessToken,
                                   @RequestParam(required = false, defaultValue = "") String facebookOtpWebhookUrl,
                                   @RequestParam(required = false, defaultValue = "") String whatsappPhoneNumberId,
                                   @RequestParam(required = false, defaultValue = "") String whatsappAccessToken,
                                   @RequestParam(required = false, defaultValue = "") String whatsappTemplateName,
                                   @RequestParam(required = false, defaultValue = "") String zaloAppId,
                                   @RequestParam(required = false, defaultValue = "") String zaloAppSecret,
                                   @RequestParam(required = false, defaultValue = "") String zaloOaAccessToken,
                                   @RequestParam(required = false, defaultValue = "") String zaloZnsTemplateId,
                                   @RequestParam(required = false, defaultValue = "") String zaloWebhookUrl,
                                   @RequestParam(required = false, defaultValue = "") String tiktokClientKey,
                                   @RequestParam(required = false, defaultValue = "") String tiktokClientSecret,
                                   @RequestParam(required = false, defaultValue = "") String tiktokOtpWebhookUrl,
                                   Principal principal,
                                   RedirectAttributes ra) {
        StoreSetting setting = storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new);
        setting.setSmtpHost(smtpHost != null && !smtpHost.isBlank() ? smtpHost.trim() : "smtp.gmail.com");
        setting.setSmtpPort((smtpPort != null && smtpPort > 0 && smtpPort <= 65535) ? smtpPort : 587);
        setting.setSmtpUsername(smtpUsername != null ? smtpUsername.trim() : "");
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
        if (facebookPageAccessToken != null && !facebookPageAccessToken.trim().isEmpty()) {
            setting.setFacebookPageAccessToken(facebookPageAccessToken.trim());
        }
        setting.setFacebookOtpWebhookUrl(facebookOtpWebhookUrl != null ? facebookOtpWebhookUrl.trim() : "");

        setting.setWhatsappPhoneNumberId(whatsappPhoneNumberId != null ? whatsappPhoneNumberId.trim() : "");
        if (whatsappAccessToken != null && !whatsappAccessToken.trim().isEmpty()) {
            setting.setWhatsappAccessToken(whatsappAccessToken.trim());
        }
        setting.setWhatsappTemplateName(whatsappTemplateName != null ? whatsappTemplateName.trim() : "");

        setting.setZaloAppId(zaloAppId != null ? zaloAppId.trim() : "");
        if (zaloAppSecret != null && !zaloAppSecret.trim().isEmpty()) {
            setting.setZaloAppSecret(zaloAppSecret.trim());
        }
        if (zaloOaAccessToken != null && !zaloOaAccessToken.trim().isEmpty()) {
            setting.setZaloOaAccessToken(zaloOaAccessToken.trim());
        }
        setting.setZaloZnsTemplateId(zaloZnsTemplateId != null ? zaloZnsTemplateId.trim() : "");
        setting.setZaloWebhookUrl(zaloWebhookUrl != null ? zaloWebhookUrl.trim() : "");

        setting.setTiktokClientKey(tiktokClientKey != null ? tiktokClientKey.trim() : "");
        if (tiktokClientSecret != null && !tiktokClientSecret.trim().isEmpty()) {
            setting.setTiktokClientSecret(tiktokClientSecret.trim());
        }
        setting.setTiktokOtpWebhookUrl(tiktokOtpWebhookUrl != null ? tiktokOtpWebhookUrl.trim() : "");

        setting.setUpdatedAt(LocalDateTime.now());
        storeSettingRepository.save(setting);

        String adminUser = (principal != null) ? principal.getName() : "admin";
        adminActionLogRepository.save(new AdminActionLog(
                adminUser, null, "STORE_SYSTEM", "UPDATE_OTP_GATEWAY",
                "Cập nhật cổng gửi OTP & OAuth2 đa nền tảng (SMTP / WhatsApp / Zalo / Facebook / TikTok / SMS)"
        ));
        ra.addFlashAttribute("successMessage", "✅ Đã lưu cấu hình Cổng OTP & OAuth2 đa nền tảng thành công! Có hiệu lực ngay lập tức.");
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
                ? "✅ Đã gửi tin nhắn SMS OTP thử nghiệm THÀNH CÔNG tới " + testPhone + "! Hãy kiểm tra điện thoại."
                : out.errorMessage());
        return res;
    }

    /** Gửi thử OTP thật trực tiếp theo từng nền tảng: WHATSAPP | ZALO | FACEBOOK | TIKTOK. */
    @PostMapping("/test-platform-otp")
    @ResponseBody
    public Map<String, Object> testPlatformOtp(@RequestParam String platform, @RequestParam String target) {
        Map<String, Object> res = new LinkedHashMap<>();
        if (realOtpDeliveryService == null) {
            res.put("ok", false);
            res.put("message", "Dịch vụ gửi OTP nền tảng chưa sẵn sàng.");
            return res;
        }
        String prov = platform != null ? platform.trim().toUpperCase() : "";
        String cleanTarget = target != null ? target.trim() : "";
        if (cleanTarget.isEmpty()) {
            res.put("ok", false);
            res.put("message", "Vui lòng nhập SĐT / PSID / Tài khoản đích để gửi thử OTP.");
            return res;
        }
        String sampleCode = String.format("%06d", RANDOM.nextInt(1_000_000));
        RealOtpDeliveryService.DeliveryResult out = switch (prov) {
            case "WHATSAPP" -> realOtpDeliveryService.sendWhatsAppOtp(cleanTarget, sampleCode);
            case "ZALO" -> realOtpDeliveryService.sendZaloOtp(cleanTarget, sampleCode);
            case "FACEBOOK" -> realOtpDeliveryService.sendFacebookMessengerOtp(cleanTarget, cleanTarget, sampleCode);
            case "TIKTOK" -> realOtpDeliveryService.sendTikTokOtp(cleanTarget, cleanTarget, sampleCode);
            default -> RealOtpDeliveryService.DeliveryResult.fail(prov, "Nền tảng kiểm thử không hợp lệ.");
        };
        res.put("ok", out.delivered());
        res.put("message", out.delivered()
                ? "✅ Đã gửi OTP thử nghiệm THÀNH CÔNG trực tiếp về nền tảng " + prov + " (" + cleanTarget + ")!"
                : out.errorMessage());
        return res;
    }
}
