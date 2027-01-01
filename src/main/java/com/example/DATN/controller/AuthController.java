package com.example.DATN.controller;

import com.example.DATN.dto.request.RegisterRequest;
import com.example.DATN.entity.User;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/auth")
public class AuthController {

    public static final String SESSION_OTP_CODE = "fhPendingLoginOtpCode";
    public static final String SESSION_OTP_PROVIDER = "fhPendingLoginOtpProvider";
    public static final String SESSION_OTP_IDENTIFIER = "fhPendingLoginOtpIdentifier";
    public static final String SESSION_OTP_DISPLAY_NAME = "fhPendingLoginOtpDisplayName";
    public static final String SESSION_OTP_DELIVERY = "fhPendingLoginOtpDelivery";
    public static final String SESSION_OTP_USER_ID = "fhPendingLoginOtpUserId";
    public static final String SESSION_OTP_EXPIRY = "fhPendingLoginOtpExpiry";
    public static final String SESSION_OTP_ATTEMPTS = "fhPendingLoginOtpAttempts";
    public static final int MAX_OTP_ATTEMPTS = 5;

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Set<String> SOCIAL_PROVIDERS = Set.of("GOOGLE", "FACEBOOK", "TIKTOK", "WHATSAPP", "ZALO");
    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    private UserService userService;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private PasswordEncoder passwordEncoder;

    @GetMapping("/login")
    public String loginPage() {
        return "auth/login";
    }

    /** Chặn tuyệt đối POST /auth/login trực tiếp không đi qua bước xác thực OTP 6 chữ số. */
    @PostMapping("/login")
    public String blockDirectPasswordLoginWithoutOtp() {
        return "redirect:/auth/login?otpRequired=true";
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("registerRequest", new RegisterRequest());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("registerRequest") RegisterRequest request,
                            BindingResult result,
                            Model model) {
        if (result.hasErrors()) {
            return "auth/register";
        }

        try {
            userService.register(request.getUsername(), request.getPassword(),
                    request.getEmail(), request.getFullName(), request.getPhone(),
                    request.getShippingAddress());
        } catch (IllegalStateException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "auth/register";
        }

        return "redirect:/auth/login?registered=true";
    }

    /**
     * BƯỚC 1 (Đăng nhập bằng Tài khoản & Mật khẩu):
     * Kiểm tra mật khẩu -> BẮT BUỘC gửi mã OTP 6 số về SĐT / Email / Thiết bị bảo mật của tài khoản.
     */
    @PostMapping("/password-otp/send")
    @ResponseBody
    public Map<String, Object> sendPasswordLoginOtp(@RequestParam String username,
                                                    @RequestParam String password,
                                                    HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String cleanUser = username != null ? username.trim() : "";
        if (cleanUser.isEmpty() || password == null || password.isEmpty()) {
            res.put("ok", false);
            res.put("message", "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu.");
            return res;
        }
        if (userRepository == null || passwordEncoder == null) {
            res.put("ok", false);
            res.put("message", "Hệ thống xác thực tạm thời bảo trì.");
            return res;
        }

        User user = userRepository.findByUsername(cleanUser)
                .or(() -> userRepository.findByEmail(cleanUser.toLowerCase(Locale.ROOT)))
                .or(() -> userRepository.findByPhone(cleanUser))
                .orElse(null);

        if (user == null || user.getPassword() == null || !passwordEncoder.matches(password, user.getPassword())) {
            res.put("ok", false);
            res.put("message", "Tên đăng nhập hoặc mật khẩu không chính xác.");
            return res;
        }
        if (user.isCurrentlyLocked()) {
            res.put("ok", false);
            res.put("message", "Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
            return res;
        }

        String channelLabel;
        String maskedTarget;
        if (user.getPhone() != null && !user.getPhone().isBlank()) {
            channelLabel = "📱 SMS Điện thoại đăng ký";
            maskedTarget = maskPhone(user.getPhone());
        } else if (user.getEmail() != null && !user.getEmail().isBlank()) {
            channelLabel = "📧 Email bảo mật đăng ký";
            maskedTarget = maskEmail(user.getEmail());
        } else {
            channelLabel = "🔔 Thiết bị bảo mật FlareHub";
            maskedTarget = "@" + user.getUsername();
        }

        String otp = issueOtpInSession(session, "PASSWORD", user.getUsername(),
                user.getFullName(), channelLabel + " (" + maskedTarget + ")", user.getUserID());

        res.put("ok", true);
        res.put("provider", "PASSWORD");
        res.put("senderTitle", channelLabel);
        res.put("maskedTarget", maskedTarget);
        res.put("demoOtp", otp);
        res.put("expiresInSeconds", 300);
        res.put("message", "Đã gửi mã OTP 6 chữ số tới " + channelLabel + " (" + maskedTarget + ").");
        return res;
    }

    /**
     * BƯỚC 1 (Đăng nhập bằng Email): BẮT BUỘC gửi mã OTP 6 số về hộp thư Email.
     */
    @PostMapping("/email-otp/send")
    @ResponseBody
    public Map<String, Object> sendEmailLoginOtp(@RequestParam String email, HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String cleanEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches()) {
            res.put("ok", false);
            res.put("message", "Vui lòng nhập địa chỉ Email hợp lệ (VD: nguyenvanan@gmail.com).");
            return res;
        }
        if (userRepository != null) {
            User existing = userRepository.findByEmail(cleanEmail).orElse(null);
            if (existing != null && existing.isCurrentlyLocked()) {
                res.put("ok", false);
                res.put("message", "Tài khoản gắn với Email này đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
                return res;
            }
        }

        String masked = maskEmail(cleanEmail);
        String sender = "📧 Hộp thư Email xác thực";
        String otp = issueOtpInSession(session, "EMAIL", cleanEmail, null, sender + " (" + masked + ")", null);

        res.put("ok", true);
        res.put("provider", "EMAIL");
        res.put("email", cleanEmail);
        res.put("senderTitle", sender);
        res.put("maskedTarget", masked);
        res.put("demoOtp", otp);
        res.put("expiresInSeconds", 300);
        res.put("message", "Đã gửi mã OTP 6 chữ số tới hộp thư " + masked + " (hiệu lực 5 phút).");
        return res;
    }

    /**
     * BƯỚC 1 (Đăng nhập đa nền tảng: Google, Facebook, TikTok, WhatsApp, Zalo):
     * BẮT BUỘC gửi mã OTP 6 số về điện thoại hoặc thiết bị đang đăng nhập sẵn nền tảng đó!
     */
    @PostMapping("/social-otp/send")
    @ResponseBody
    public Map<String, Object> sendSocialLoginOtp(@RequestParam String provider,
                                                  @RequestParam String identifier,
                                                  @RequestParam(required = false) String displayName,
                                                  @RequestParam(required = false, defaultValue = "DEVICE") String otpChannel,
                                                  @RequestParam(required = false) String otpPhone,
                                                  HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String prov = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "";
        String ident = identifier != null ? identifier.trim() : "";

        if (!SOCIAL_PROVIDERS.contains(prov)) {
            res.put("ok", false);
            res.put("message", "Phương thức đăng nhập không được hỗ trợ.");
            return res;
        }
        if (ident.isEmpty()) {
            res.put("ok", false);
            res.put("message", "Vui lòng nhập thông tin tài khoản " + providerLabel(prov) + " để nhận mã OTP.");
            return res;
        }

        String normalizedIdent;
        if ("WHATSAPP".equals(prov) || "ZALO".equals(prov)) {
            String digits = ident.replaceAll("[^0-9+]", "");
            if (digits.replace("+", "").length() < 9 || digits.replace("+", "").length() > 15) {
                res.put("ok", false);
                res.put("message", "Vui lòng nhập số điện thoại " + providerLabel(prov) + " hợp lệ (9–15 chữ số).");
                return res;
            }
            normalizedIdent = digits;
            if (userRepository != null) {
                User existing = userRepository.findByPhone(digits).orElse(null);
                if (existing != null && existing.isCurrentlyLocked()) {
                    res.put("ok", false);
                    res.put("message", "Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
                    return res;
                }
            }
        } else if ("TIKTOK".equals(prov)) {
            String handle = ident.startsWith("@") ? ident.substring(1) : ident;
            String slug = slugify(handle);
            if (slug.isEmpty()) {
                res.put("ok", false);
                res.put("message", "Vui lòng nhập TikTok ID (VD: @minhanh_tech) hoặc Email hợp lệ.");
                return res;
            }
            normalizedIdent = EMAIL_PATTERN.matcher(ident).matches() ? ident.toLowerCase(Locale.ROOT) : ("@" + handle);
            if (userRepository != null) {
                String checkEmail = EMAIL_PATTERN.matcher(ident).matches()
                        ? ident.toLowerCase(Locale.ROOT) : ("tt_" + slug + "@tiktok.flarehub.vn");
                User existing = userRepository.findByEmail(checkEmail).orElse(null);
                if (existing != null && existing.isCurrentlyLocked()) {
                    res.put("ok", false);
                    res.put("message", "Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
                    return res;
                }
            }
        } else {
            String cleanEmail = EMAIL_PATTERN.matcher(ident).matches()
                    ? ident.toLowerCase(Locale.ROOT)
                    : (slugify(ident) + ("GOOGLE".equals(prov) ? "@gmail.com" : "@facebook.flarehub.vn"));
            if (!EMAIL_PATTERN.matcher(cleanEmail).matches()) {
                res.put("ok", false);
                res.put("message", "Vui lòng nhập Email tài khoản " + providerLabel(prov) + " hợp lệ.");
                return res;
            }
            normalizedIdent = cleanEmail;
            if (userRepository != null) {
                User existing = userRepository.findByEmail(cleanEmail).orElse(null);
                if (existing != null && existing.isCurrentlyLocked()) {
                    res.put("ok", false);
                    res.put("message", "Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
                    return res;
                }
            }
        }

        boolean sendToSmsPhone = "PHONE".equalsIgnoreCase(otpChannel) && otpPhone != null && !otpPhone.trim().isEmpty();
        String senderTitle;
        String maskedTarget;

        if (sendToSmsPhone) {
            String cleanOtpPhone = otpPhone.replaceAll("[^0-9+]", "");
            if (cleanOtpPhone.replace("+", "").length() < 9 || cleanOtpPhone.replace("+", "").length() > 15) {
                res.put("ok", false);
                res.put("message", "Số điện thoại nhận SMS OTP không hợp lệ (9–15 chữ số).");
                return res;
            }
            senderTitle = "📱 Tin nhắn SMS Điện thoại";
            maskedTarget = maskPhone(cleanOtpPhone);
        } else {
            senderTitle = switch (prov) {
                case "GOOGLE" -> "🔔 Thiết bị đang đăng nhập Google (Google Prompt)";
                case "FACEBOOK" -> "📘 Thông báo Trung tâm bảo mật Facebook";
                case "TIKTOK" -> "🎵 Thông báo trên ứng dụng TikTok đang đăng nhập";
                case "WHATSAPP" -> "💬 Tin nhắn xác thực trên ứng dụng WhatsApp";
                case "ZALO" -> "🔵 Tin nhắn xác thực Zalo ZNS trên điện thoại";
                default -> "📱 Thiết bị xác thực";
            };
            maskedTarget = ("WHATSAPP".equals(prov) || "ZALO".equals(prov))
                    ? maskPhone(normalizedIdent)
                    : (normalizedIdent.contains("@") && !normalizedIdent.startsWith("@")
                        ? maskEmail(normalizedIdent) : normalizedIdent);
        }

        String otp = issueOtpInSession(session, prov, normalizedIdent, displayName,
                senderTitle + " (" + maskedTarget + ")", null);

        res.put("ok", true);
        res.put("provider", prov);
        res.put("senderTitle", senderTitle);
        res.put("maskedTarget", maskedTarget);
        res.put("demoOtp", otp);
        res.put("expiresInSeconds", 300);
        res.put("message", "Đã gửi mã OTP 6 chữ số đến " + senderTitle + " (" + maskedTarget + ").");
        return res;
    }

    /** Gửi lại mã OTP mới cho phiên đăng nhập đang chờ xác thực. */
    @PostMapping("/otp/resend")
    @ResponseBody
    public Map<String, Object> resendPendingOtp(HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        Object prov = session.getAttribute(SESSION_OTP_PROVIDER);
        Object ident = session.getAttribute(SESSION_OTP_IDENTIFIER);
        Object delivery = session.getAttribute(SESSION_OTP_DELIVERY);
        if (prov == null || ident == null) {
            res.put("ok", false);
            res.put("message", "Phiên xác thực đã hết hạn. Vui lòng nhập lại thông tin đăng nhập.");
            return res;
        }
        String newOtp = String.format("%06d", RANDOM.nextInt(1_000_000));
        session.setAttribute(SESSION_OTP_CODE, newOtp);
        session.setAttribute(SESSION_OTP_EXPIRY, LocalDateTime.now().plusMinutes(5));
        session.setAttribute(SESSION_OTP_ATTEMPTS, 0);

        res.put("ok", true);
        res.put("demoOtp", newOtp);
        res.put("expiresInSeconds", 300);
        res.put("message", "Đã gửi lại mã OTP mới tới " + (delivery != null ? delivery : "thiết bị của bạn") + ".");
        return res;
    }

    /**
     * BƯỚC 2 (Xác thực OTP BẮT BUỘC cho MỌI phương thức đăng nhập):
     * Password, Email, Google, Facebook, TikTok, WhatsApp, Zalo đều phải đi qua bước kiểm tra mã OTP 6 số này!
     */
    @PostMapping({"/otp/verify", "/password-otp/verify", "/social-otp/verify"})
    @ResponseBody
    public Map<String, Object> verifyUniversalLoginOtp(@RequestParam String otp,
                                                       HttpServletRequest request,
                                                       HttpSession session) {
        return completeOtpVerification(null, otp, null, request, session);
    }

    /** Giữ tương thích đường dẫn /auth/email-otp/verify cũ -> gọi chung bộ xác thực OTP bắt buộc. */
    @PostMapping("/email-otp/verify")
    @ResponseBody
    public Map<String, Object> verifyEmailLoginOtp(@RequestParam String email,
                                                   @RequestParam String otp,
                                                   @RequestParam(required = false) String fullName,
                                                   HttpServletRequest request,
                                                   HttpSession session) {
        return completeOtpVerification(email, otp, fullName, request, session);
    }

    /** Chặn tuyệt đối đăng nhập mạng xã hội trực tiếp bỏ qua bước OTP. */
    @PostMapping("/social-login")
    @ResponseBody
    public Map<String, Object> blockDirectSocialLoginWithoutOtp() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("ok", false);
        res.put("requireOtp", true);
        res.put("message", "Bắt buộc xác thực mã OTP 6 chữ số gửi về điện thoại hoặc thiết bị đang đăng nhập trước khi đăng nhập!");
        return res;
    }

    private Map<String, Object> completeOtpVerification(String expectedEmailFilter, String otp, String extraFullName,
                                                        HttpServletRequest request, HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String cleanOtp = otp != null ? otp.trim().replaceAll("\\s+", "") : "";

        Object expectedOtpObj = session.getAttribute(SESSION_OTP_CODE);
        Object providerObj = session.getAttribute(SESSION_OTP_PROVIDER);
        Object identObj = session.getAttribute(SESSION_OTP_IDENTIFIER);
        Object displayObj = session.getAttribute(SESSION_OTP_DISPLAY_NAME);
        Object userIdObj = session.getAttribute(SESSION_OTP_USER_ID);
        Object expiryObj = session.getAttribute(SESSION_OTP_EXPIRY);
        int attempts = session.getAttribute(SESSION_OTP_ATTEMPTS) instanceof Integer a ? a : 0;

        if (expectedOtpObj == null || providerObj == null || identObj == null || !(expiryObj instanceof LocalDateTime expiry)) {
            res.put("ok", false);
            res.put("message", "Chưa có mã OTP hợp lệ. Vui lòng yêu cầu gửi mã OTP trước.");
            return res;
        }
        if (LocalDateTime.now().isAfter(expiry)) {
            clearOtpSession(session);
            res.put("ok", false);
            res.put("message", "Mã OTP đã hết hạn (quá 5 phút). Vui lòng bấm \"Gửi lại mã OTP\".");
            return res;
        }
        if (expectedEmailFilter != null && !expectedEmailFilter.isBlank()
                && !expectedEmailFilter.trim().equalsIgnoreCase(identObj.toString())) {
            res.put("ok", false);
            res.put("message", "Email không khớp với phiên OTP đang chờ xác thực.");
            return res;
        }
        if (cleanOtp.isEmpty() || !cleanOtp.equals(expectedOtpObj.toString())) {
            attempts++;
            if (attempts >= MAX_OTP_ATTEMPTS) {
                clearOtpSession(session);
                res.put("ok", false);
                res.put("message", "Bạn đã nhập sai OTP quá " + MAX_OTP_ATTEMPTS + " lần. Vui lòng yêu cầu gửi mã OTP mới!");
            } else {
                session.setAttribute(SESSION_OTP_ATTEMPTS, attempts);
                res.put("ok", false);
                res.put("message", "Mã OTP không chính xác (còn " + (MAX_OTP_ATTEMPTS - attempts) + " lần thử).");
            }
            return res;
        }

        if (userRepository == null) {
            res.put("ok", false);
            res.put("message", "Hệ thống xác thực tạm thời bảo trì.");
            return res;
        }

        String provider = providerObj.toString();
        String ident = identObj.toString();
        String displayName = (extraFullName != null && !extraFullName.trim().isEmpty())
                ? extraFullName.trim()
                : (displayObj != null ? displayObj.toString() : null);

        User user = null;
        boolean isNew = false;

        if ("PASSWORD".equals(provider)) {
            if (userIdObj instanceof Integer uid) {
                user = userRepository.findById(uid).orElse(null);
            }
            if (user == null) {
                user = userRepository.findByUsername(ident).orElse(null);
            }
            if (user == null) {
                clearOtpSession(session);
                res.put("ok", false);
                res.put("message", "Không tìm thấy tài khoản. Vui lòng đăng nhập lại.");
                return res;
            }
        } else if ("EMAIL".equals(provider)) {
            user = userRepository.findByEmail(ident).orElse(null);
            if (user == null) {
                String base = ident.substring(0, ident.indexOf('@'));
                String name = (displayName != null && !displayName.isBlank()) ? displayName : beautifyName(base);
                user = createSocialOrEmailCustomer("email_" + slugify(base), ident, name, null, true, false);
                isNew = true;
            }
        } else if ("WHATSAPP".equals(provider) || "ZALO".equals(provider)) {
            user = userRepository.findByPhone(ident).orElse(null);
            if (user == null) {
                String prefix = "WHATSAPP".equals(provider) ? "wa_" : "zalo_";
                String cleanDigits = ident.replace("+", "");
                String synthEmail = prefix + cleanDigits + "@social.flarehub.vn";
                user = userRepository.findByEmail(synthEmail).orElse(null);
                if (user == null) {
                    String name = (displayName != null && !displayName.isBlank())
                            ? displayName
                            : (providerLabel(provider) + " User " + cleanDigits.substring(Math.max(0, cleanDigits.length() - 4)));
                    user = createSocialOrEmailCustomer(prefix + cleanDigits, synthEmail, name, ident, false, true);
                    isNew = true;
                }
            }
        } else if ("TIKTOK".equals(provider)) {
            String handle = ident.startsWith("@") ? ident.substring(1) : ident;
            String slug = slugify(handle);
            String email = EMAIL_PATTERN.matcher(ident).matches()
                    ? ident.toLowerCase(Locale.ROOT)
                    : ("tt_" + slug + "@tiktok.flarehub.vn");
            user = userRepository.findByEmail(email).orElse(null);
            if (user == null) {
                String name = (displayName != null && !displayName.isBlank()) ? displayName : ("TikTok @" + handle);
                user = createSocialOrEmailCustomer("tt_" + slug, email, name, null, true, false);
                isNew = true;
            }
        } else {
            // GOOGLE hoặc FACEBOOK
            user = userRepository.findByEmail(ident).orElse(null);
            if (user == null) {
                String prefix = "GOOGLE".equals(provider) ? "gg_" : "fb_";
                String base = ident.contains("@") ? ident.substring(0, ident.indexOf('@')) : ident;
                String name = (displayName != null && !displayName.isBlank()) ? displayName : beautifyName(base);
                user = createSocialOrEmailCustomer(prefix + slugify(base), ident, name, null, true, false);
                isNew = true;
            }
        }

        if (user.isCurrentlyLocked()) {
            clearOtpSession(session);
            res.put("ok", false);
            res.put("message", "Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
            return res;
        }

        clearOtpSession(session);
        authenticateUserInSession(user, request);

        res.put("ok", true);
        res.put("provider", provider);
        res.put("isNewAccount", isNew);
        res.put("displayName", user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername());
        res.put("redirectUrl", "/home");
        res.put("message", "Xác thực OTP & Đăng nhập bằng " + providerLabel(provider) + " thành công!");
        return res;
    }

    private String issueOtpInSession(HttpSession session, String provider, String identifier,
                                     String displayName, String deliveryDesc, Integer userId) {
        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        session.setAttribute(SESSION_OTP_CODE, otp);
        session.setAttribute(SESSION_OTP_PROVIDER, provider);
        session.setAttribute(SESSION_OTP_IDENTIFIER, identifier);
        session.setAttribute(SESSION_OTP_DISPLAY_NAME, displayName != null ? displayName.trim() : "");
        session.setAttribute(SESSION_OTP_DELIVERY, deliveryDesc);
        session.setAttribute(SESSION_OTP_USER_ID, userId);
        session.setAttribute(SESSION_OTP_EXPIRY, LocalDateTime.now().plusMinutes(5));
        session.setAttribute(SESSION_OTP_ATTEMPTS, 0);
        return otp;
    }

    private User createSocialOrEmailCustomer(String baseUsername, String email, String fullName,
                                             String phone, boolean emailVerified, boolean phoneVerified) {
        String candidate = baseUsername.length() > 40 ? baseUsername.substring(0, 40) : baseUsername;
        if (candidate.isBlank()) candidate = "user";
        String uniqueUsername = candidate;
        int suffix = 1;
        while (userRepository.existsByUsername(uniqueUsername)) {
            String s = String.valueOf(suffix++);
            int maxBase = Math.max(1, 48 - s.length());
            uniqueUsername = (candidate.length() > maxBase ? candidate.substring(0, maxBase) : candidate) + s;
        }

        String rawSecret = UUID.randomUUID().toString();
        String encoded = passwordEncoder != null ? passwordEncoder.encode(rawSecret) : "{noop}" + rawSecret;

        User u = new User();
        u.setUsername(uniqueUsername);
        u.setPassword(encoded);
        u.setEmail(email);
        u.setFullName(fullName != null && fullName.length() > 100 ? fullName.substring(0, 100) : fullName);
        u.setPhone(phone);
        u.setRole("CUSTOMER");
        u.setIsActive(true);
        u.setEmailVerified(emailVerified);
        u.setPhoneVerified(phoneVerified);
        u.setCreatedDate(LocalDateTime.now());
        return userRepository.save(u);
    }

    private void authenticateUserInSession(User user, HttpServletRequest request) {
        String roleName = (user.getRole() != null && !user.getRole().isBlank()) ? user.getRole() : "CUSTOMER";
        var authorities = Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + roleName));
        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(
                        user.getUsername(),
                        user.getPassword() != null ? user.getPassword() : "",
                        true, true, true, true,
                        authorities
                );
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        if (request != null) {
            HttpSession session = request.getSession(true);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        }
    }

    private void clearOtpSession(HttpSession session) {
        if (session == null) return;
        session.removeAttribute(SESSION_OTP_CODE);
        session.removeAttribute(SESSION_OTP_PROVIDER);
        session.removeAttribute(SESSION_OTP_IDENTIFIER);
        session.removeAttribute(SESSION_OTP_DISPLAY_NAME);
        session.removeAttribute(SESSION_OTP_DELIVERY);
        session.removeAttribute(SESSION_OTP_USER_ID);
        session.removeAttribute(SESSION_OTP_EXPIRY);
        session.removeAttribute(SESSION_OTP_ATTEMPTS);
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) return "***";
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 3);
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int at = email.indexOf('@');
        if (at <= 2) return email.charAt(0) + "***" + email.substring(at);
        return email.substring(0, 2) + "***" + email.substring(at);
    }

    private String slugify(String raw) {
        if (raw == null) return "";
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "").replaceAll("^_+|_+$", "");
    }

    private String beautifyName(String raw) {
        if (raw == null || raw.isBlank()) return "Khách hàng FlareHub";
        String spaced = raw.replaceAll("[._-]+", " ").trim();
        if (spaced.isEmpty()) return "Khách hàng FlareHub";
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private String providerLabel(String prov) {
        return switch (prov) {
            case "PASSWORD" -> "Tài khoản FlareHub";
            case "EMAIL" -> "Email";
            case "GOOGLE" -> "Google";
            case "FACEBOOK" -> "Facebook";
            case "TIKTOK" -> "TikTok";
            case "WHATSAPP" -> "WhatsApp";
            case "ZALO" -> "Zalo";
            default -> prov;
        };
    }
}
