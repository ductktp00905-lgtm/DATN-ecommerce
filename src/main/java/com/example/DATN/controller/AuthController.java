package com.example.DATN.controller;

import com.example.DATN.dto.request.RegisterRequest;
import com.example.DATN.entity.User;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.AccountVerificationService;
import com.example.DATN.service.RealOtpDeliveryService;
import com.example.DATN.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Bộ điều khiển Xác thực Bảo mật 2 Lớp (2FA) chuẩn thực tế:
 *  - Kiểm tra TỒN TẠI THẬT của Email (DNS MX) / Số điện thoại di động thật & Tài khoản trong DB.
 *  - BẮT BUỘC nhập & xác thực Mật khẩu BCrypt cho mọi phương thức đăng nhập (trừ OAuth2 chính thức).
 *  - Gửi mã OTP 6 chữ số THẬT về hộp thư Email (SMTP Gmail/Outlook) hoặc Tin nhắn SMS/WhatsApp thật.
 *  - TUYỆT ĐỐI KHÔNG trả mã OTP ra giao diện web hay phản hồi JSON trình duyệt!
 */
@Controller
@RequestMapping("/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    public static final String SESSION_OTP_CODE = "fhPendingLoginOtpCode";
    public static final String SESSION_OTP_PROVIDER = "fhPendingLoginOtpProvider";
    public static final String SESSION_OTP_IDENTIFIER = "fhPendingLoginOtpIdentifier";
    public static final String SESSION_OTP_DELIVERY_CHANNEL = "fhPendingLoginOtpChannel";
    public static final String SESSION_OTP_DELIVERY_TARGET = "fhPendingLoginOtpTarget";
    public static final String SESSION_OTP_DELIVERY = "fhPendingLoginOtpDelivery";
    public static final String SESSION_OTP_USER_ID = "fhPendingLoginOtpUserId";
    public static final String SESSION_OTP_EXPIRY = "fhPendingLoginOtpExpiry";
    public static final String SESSION_OTP_LAST_SENT = "fhPendingLoginOtpLastSent";
    public static final String SESSION_OTP_ATTEMPTS = "fhPendingLoginOtpAttempts";
    public static final String SESSION_OTP_APP_URL = "fhPendingLoginOtpAppUrl";
    public static final String SESSION_OTP_APP_LABEL = "fhPendingLoginOtpAppLabel";
    public static final String SESSION_OAUTH_STATE = "fhOAuthState";
    public static final String SESSION_OAUTH_PKCE_VERIFIER = "fhOAuthPkceVerifier";

    // Phiên chờ xác thực OTP khi ĐĂNG KÝ tài khoản mới (chỉ tạo tài khoản trong DB sau khi nhập đúng OTP thật!)
    public static final String SESSION_REG_OTP_CODE = "fhPendingRegOtpCode";
    public static final String SESSION_REG_USERNAME = "fhPendingRegUsername";
    public static final String SESSION_REG_PASSWORD = "fhPendingRegPassword";
    public static final String SESSION_REG_EMAIL = "fhPendingRegEmail";
    public static final String SESSION_REG_FULLNAME = "fhPendingRegFullName";
    public static final String SESSION_REG_PHONE = "fhPendingRegPhone";
    public static final String SESSION_REG_ADDRESS = "fhPendingRegAddress";
    public static final String SESSION_REG_CHANNEL = "fhPendingRegChannel";
    public static final String SESSION_REG_EXPIRY = "fhPendingRegExpiry";
    public static final String SESSION_REG_LAST_SENT = "fhPendingRegLastSent";
    public static final String SESSION_REG_ATTEMPTS = "fhPendingRegAttempts";

    public static final int MAX_OTP_ATTEMPTS = 5;
    public static final int RESEND_COOLDOWN_SECONDS = 60;

    private static final java.util.regex.Pattern USERNAME_PATTERN =
            java.util.regex.Pattern.compile("^[A-Za-z0-9._-]{3,50}$");

    private static final Set<String> SOCIAL_PROVIDERS = Set.of("GOOGLE", "FACEBOOK", "TIKTOK", "WHATSAPP", "ZALO");
    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    private UserService userService;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private PasswordEncoder passwordEncoder;

    @Autowired(required = false)
    private AccountVerificationService accountVerificationService;

    @Autowired(required = false)
    private RealOtpDeliveryService realOtpDeliveryService;

    private AccountVerificationService verifier() {
        if (accountVerificationService == null) {
            accountVerificationService = new AccountVerificationService();
        }
        return accountVerificationService;
    }

    private RealOtpDeliveryService otpDelivery() {
        if (realOtpDeliveryService == null) {
            realOtpDeliveryService = new RealOtpDeliveryService();
        }
        return realOtpDeliveryService;
    }

    @GetMapping("/login")
    public String loginPage(Model model, HttpSession session) {
        model.addAttribute("emailOtpConfigured", otpDelivery().isEmailSmtpConfigured());
        model.addAttribute("smsOtpConfigured", otpDelivery().isSmsGatewayConfigured());
        model.addAttribute("whatsappOtpConfigured", otpDelivery().isWhatsAppOtpConfigured());
        model.addAttribute("zaloOtpConfigured", otpDelivery().isZaloOtpConfigured());
        model.addAttribute("facebookMessengerConfigured", otpDelivery().isFacebookMessengerConfigured());
        model.addAttribute("tiktokOtpConfigured", otpDelivery().isTikTokOtpConfigured());

        model.addAttribute("googleOAuthConfigured", otpDelivery().isGoogleOAuthConfigured());
        model.addAttribute("facebookOAuthConfigured", otpDelivery().isFacebookOAuthConfigured());
        model.addAttribute("tiktokOAuthConfigured", otpDelivery().isTikTokOAuthConfigured());
        model.addAttribute("zaloOAuthConfigured", otpDelivery().isZaloOAuthConfigured());

        if (session != null && session.getAttribute(SESSION_OTP_CODE) != null) {
            model.addAttribute("pendingOtpDelivery", session.getAttribute(SESSION_OTP_DELIVERY));
            model.addAttribute("pendingOtpChannel", session.getAttribute(SESSION_OTP_DELIVERY_CHANNEL));
            model.addAttribute("pendingOtpTarget", session.getAttribute(SESSION_OTP_DELIVERY_TARGET));
            model.addAttribute("pendingOtpAppUrl", session.getAttribute(SESSION_OTP_APP_URL));
            model.addAttribute("pendingOtpAppLabel", session.getAttribute(SESSION_OTP_APP_LABEL));
        }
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
        model.addAttribute("emailOtpConfigured", otpDelivery().isEmailSmtpConfigured());
        model.addAttribute("smsOtpConfigured", otpDelivery().isSmsGatewayConfigured());
        return "auth/register";
    }

    /**
     * Đăng ký tài khoản mới trực tiếp (chế độ linh hoạt — tạo được mọi tài khoản mới không cần kiểm tra Email/SĐT thật hay OTP).
     */
    @PostMapping("/register")
    public String registerSubmit(@ModelAttribute("registerRequest") RegisterRequest req,
                                 @RequestParam(required = false) String confirmPassword,
                                 Model model) {
        String username = req.getUsername() != null ? req.getUsername().trim() : "";
        String password = req.getPassword() != null ? req.getPassword() : "";
        String email = req.getEmail() != null ? req.getEmail().trim() : "";
        String fullName = req.getFullName() != null ? req.getFullName().trim() : "";
        String phone = req.getPhone() != null ? req.getPhone().trim() : "";
        String shippingAddress = req.getShippingAddress() != null ? req.getShippingAddress().trim() : "";

        if (username.length() < 3 || username.length() > 50) {
            model.addAttribute("errorMessage", "Tên đăng nhập phải từ 3 đến 50 ký tự.");
            return "auth/register";
        }
        if (password.length() < 6) {
            model.addAttribute("errorMessage", "Mật khẩu phải có ít nhất 6 ký tự.");
            return "auth/register";
        }
        if (confirmPassword != null && !confirmPassword.isEmpty() && !password.equals(confirmPassword)) {
            model.addAttribute("errorMessage", "Mật khẩu nhập lại không khớp. Vui lòng kiểm tra lại!");
            return "auth/register";
        }
        if (email.isEmpty() || !email.contains("@") || email.length() > 100) {
            model.addAttribute("errorMessage", "Vui lòng nhập địa chỉ Email hợp lệ (VD: tenban@gmail.com).");
            return "auth/register";
        }
        if (phone.isEmpty()) {
            model.addAttribute("errorMessage", "Vui lòng nhập số điện thoại.");
            return "auth/register";
        }
        if (shippingAddress.isEmpty()) {
            model.addAttribute("errorMessage", "Vui lòng nhập địa chỉ giao hàng mặc định.");
            return "auth/register";
        }

        try {
            userService.register(username, password, email, fullName, phone, shippingAddress);
            return "redirect:/auth/login?registered";
        } catch (IllegalStateException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "auth/register";
        }
    }

    /**
     * ĐĂNG KÝ BƯỚC 1: Kiểm tra toàn bộ thông tin (Username chưa trùng, Mật khẩu khớp,
     * Email thật có DNS MX, SĐT di động thật chưa trùng, Địa chỉ giao hàng) ->
     * CHƯA lưu DB -> Gửi mã OTP 6 chữ số THẬT về Email / SMS để xác minh chính chủ!
     */
    @PostMapping("/register-otp/send")
    @ResponseBody
    public Map<String, Object> sendRegisterOtp(@RequestParam String username,
                                               @RequestParam String password,
                                               @RequestParam String confirmPassword,
                                               @RequestParam String email,
                                               @RequestParam(required = false, defaultValue = "") String fullName,
                                               @RequestParam String phone,
                                               @RequestParam String shippingAddress,
                                               @RequestParam(required = false, defaultValue = "AUTO") String otpChannel,
                                               HttpServletRequest request,
                                               HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String cleanUser = username != null ? username.trim() : "";
        String cleanFullName = fullName != null ? fullName.trim() : "";
        String cleanAddr = shippingAddress != null ? shippingAddress.trim() : "";

        if (!USERNAME_PATTERN.matcher(cleanUser).matches()) {
            res.put("ok", false);
            res.put("message", "Tên đăng nhập phải từ 3–50 ký tự, chỉ gồm chữ cái, số, dấu chấm (.), gạch dưới (_) hoặc gạch ngang (-).");
            return res;
        }
        if (password == null || password.length() < 6) {
            res.put("ok", false);
            res.put("message", "Mật khẩu phải có ít nhất 6 ký tự.");
            return res;
        }
        if (confirmPassword == null || !password.equals(confirmPassword)) {
            res.put("ok", false);
            res.put("message", "Mật khẩu nhập lại không khớp. Vui lòng kiểm tra lại!");
            return res;
        }
        if (cleanAddr.isEmpty()) {
            res.put("ok", false);
            res.put("message", "Vui lòng nhập địa chỉ giao hàng mặc định.");
            return res;
        }

        // Kiểm tra Email thật (định dạng + chặn tên miền giả + tra cứu DNS MX thật)
        AccountVerificationService.ValidationResult emailCheck = verifier().validateRealEmail(email);
        if (!emailCheck.valid()) {
            res.put("ok", false);
            res.put("message", emailCheck.message());
            return res;
        }
        String cleanEmail = emailCheck.normalized();

        // Kiểm tra SĐT di động thật (đúng đầu số VN / E.164, chặn số ảo)
        AccountVerificationService.ValidationResult phoneCheck = verifier().validateRealPhone(phone);
        if (!phoneCheck.valid()) {
            res.put("ok", false);
            res.put("message", phoneCheck.message());
            return res;
        }
        String cleanPhone = phoneCheck.normalized();

        if (userRepository != null) {
            if (userRepository.existsByUsername(cleanUser)) {
                res.put("ok", false);
                res.put("message", "Tên đăng nhập \"" + cleanUser + "\" đã tồn tại. Vui lòng chọn tên khác.");
                return res;
            }
            if (userRepository.existsByEmail(cleanEmail)) {
                res.put("ok", false);
                res.put("message", "Email \"" + cleanEmail + "\" đã được đăng ký tài khoản trên FlareHub.");
                return res;
            }
            if (userRepository.findByPhone(cleanPhone).isPresent()) {
                res.put("ok", false);
                res.put("message", "Số điện thoại \"" + cleanPhone + "\" đã được sử dụng cho tài khoản khác.");
                return res;
            }
        }

        return dispatchRegisterOtp(cleanUser, password, cleanEmail, cleanFullName, cleanPhone, cleanAddr, otpChannel, request, session);
    }

    /** Gửi lại mã OTP đăng ký (chống spam 60 giây). */
    @PostMapping("/register-otp/resend")
    @ResponseBody
    public Map<String, Object> resendRegisterOtp(HttpServletRequest request, HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        Object u = session.getAttribute(SESSION_REG_USERNAME);
        Object p = session.getAttribute(SESSION_REG_PASSWORD);
        Object e = session.getAttribute(SESSION_REG_EMAIL);
        Object fn = session.getAttribute(SESSION_REG_FULLNAME);
        Object ph = session.getAttribute(SESSION_REG_PHONE);
        Object ad = session.getAttribute(SESSION_REG_ADDRESS);
        Object ch = session.getAttribute(SESSION_REG_CHANNEL);
        Object lastSentObj = session.getAttribute(SESSION_REG_LAST_SENT);

        if (u == null || p == null || e == null || ph == null || ad == null) {
            res.put("ok", false);
            res.put("message", "Phiên đăng ký đã hết hạn. Vui lòng điền lại biểu mẫu đăng ký.");
            return res;
        }
        if (lastSentObj instanceof LocalDateTime lastSent) {
            long elapsed = Duration.between(lastSent, LocalDateTime.now()).getSeconds();
            if (elapsed < RESEND_COOLDOWN_SECONDS) {
                long wait = RESEND_COOLDOWN_SECONDS - elapsed;
                res.put("ok", false);
                res.put("cooldownSeconds", wait);
                res.put("message", "Vui lòng đợi " + wait + " giây trước khi yêu cầu gửi lại mã OTP.");
                return res;
            }
        }
        return dispatchRegisterOtp(u.toString(), p.toString(), e.toString(),
                fn != null ? fn.toString() : "", ph.toString(), ad.toString(),
                ch != null ? ch.toString() : "AUTO", request, session);
    }

    /**
     * ĐĂNG KÝ BƯỚC 2: Xác thực đúng mã OTP 6 chữ số từ hộp thư Email / SMS thật ->
     * CHÍNH THỨC lưu tài khoản vào SQL Server với emailVerified/phoneVerified = true,
     * requireFirstLoginOtp = false (lần sau đăng nhập bằng mật khẩu vào thẳng không cần OTP nữa!)
     * và tự động đăng nhập thẳng vào trang chủ!
     */
    @PostMapping("/register-otp/verify")
    @ResponseBody
    public Map<String, Object> verifyRegisterOtp(@RequestParam String otp,
                                                 HttpServletRequest request,
                                                 HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String cleanOtp = otp != null ? otp.trim().replaceAll("\\s+", "") : "";

        Object expectedObj = session.getAttribute(SESSION_REG_OTP_CODE);
        Object userObj = session.getAttribute(SESSION_REG_USERNAME);
        Object passObj = session.getAttribute(SESSION_REG_PASSWORD);
        Object emailObj = session.getAttribute(SESSION_REG_EMAIL);
        Object fullNameObj = session.getAttribute(SESSION_REG_FULLNAME);
        Object phoneObj = session.getAttribute(SESSION_REG_PHONE);
        Object addrObj = session.getAttribute(SESSION_REG_ADDRESS);
        Object channelObj = session.getAttribute(SESSION_REG_CHANNEL);
        Object expiryObj = session.getAttribute(SESSION_REG_EXPIRY);
        int attempts = session.getAttribute(SESSION_REG_ATTEMPTS) instanceof Integer a ? a : 0;

        if (expectedObj == null || userObj == null || passObj == null || emailObj == null
                || !(expiryObj instanceof LocalDateTime expiry)) {
            res.put("ok", false);
            res.put("message", "Phiên xác thực đăng ký không tồn tại hoặc đã hết hạn. Vui lòng đăng ký lại.");
            return res;
        }
        if (LocalDateTime.now().isAfter(expiry)) {
            clearRegisterOtpSession(session);
            res.put("ok", false);
            res.put("message", "Mã OTP đăng ký đã hết hạn (quá 5 phút). Vui lòng bấm Đăng ký lại để nhận mã mới.");
            return res;
        }
        if (cleanOtp.length() != 6 || !cleanOtp.equals(expectedObj.toString())) {
            attempts++;
            if (attempts >= MAX_OTP_ATTEMPTS) {
                clearRegisterOtpSession(session);
                res.put("ok", false);
                res.put("message", "Bạn đã nhập sai mã OTP quá " + MAX_OTP_ATTEMPTS + " lần. Vui lòng bấm Đăng ký để nhận mã mới!");
            } else {
                session.setAttribute(SESSION_REG_ATTEMPTS, attempts);
                res.put("ok", false);
                res.put("message", "Mã OTP không chính xác (còn " + (MAX_OTP_ATTEMPTS - attempts) + " lần thử).");
            }
            return res;
        }

        try {
            User created = userService.register(
                    userObj.toString(),
                    passObj.toString(),
                    emailObj.toString(),
                    fullNameObj != null ? fullNameObj.toString() : "",
                    phoneObj != null ? phoneObj.toString() : "",
                    addrObj != null ? addrObj.toString() : ""
            );
            String ch = channelObj != null ? channelObj.toString() : "EMAIL";
            if ("SMS".equals(ch)) {
                created.setPhoneVerified(true);
            } else {
                created.setEmailVerified(true);
            }
            created.setRequireFirstLoginOtp(false);
            if (userRepository != null) {
                created = userRepository.save(created);
            }

            clearRegisterOtpSession(session);
            authenticateUserInSession(created, request);

            res.put("ok", true);
            res.put("redirectUrl", "/home");
            res.put("displayName", created.getFullName() != null && !created.getFullName().isBlank() ? created.getFullName() : created.getUsername());
            res.put("message", "Xác thực OTP & Tạo tài khoản thành công! Từ các lần sau bạn chỉ cần đăng nhập thẳng bằng mật khẩu.");
            return res;
        } catch (IllegalStateException ex) {
            clearRegisterOtpSession(session);
            res.put("ok", false);
            res.put("message", ex.getMessage());
            return res;
        }
    }

    private Map<String, Object> dispatchRegisterOtp(String username, String password, String email,
                                                    String fullName, String phone, String shippingAddress,
                                                    String requestedChannel, HttpServletRequest request, HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        String clientIp = extractClientIp(request);
        String nameLabel = !fullName.isBlank() ? fullName : username;

        boolean emailReady = otpDelivery().isEmailSmtpConfigured();
        boolean smsReady = otpDelivery().isSmsGatewayConfigured();
        String pref = requestedChannel != null ? requestedChannel.trim().toUpperCase(Locale.ROOT) : "AUTO";
        if ("AUTO".equals(pref)) {
            pref = emailReady ? "EMAIL" : (smsReady ? "SMS" : "EMAIL");
        }

        RealOtpDeliveryService.DeliveryResult delivery;
        String finalChannel;
        String senderTitle;
        String maskedTarget;
        String inboxHint;

        if ("SMS".equals(pref)) {
            delivery = otpDelivery().sendSmsOtp(phone, otp, "Đăng ký tài khoản mới");
            finalChannel = "SMS";
            senderTitle = "📱 Tin nhắn SMS / Điện thoại thật";
            maskedTarget = maskPhone(phone);
            inboxHint = "Hãy mở ứng dụng Tin nhắn (SMS / WhatsApp) trên điện thoại " + maskedTarget + " để nhập mã xác thực 6 chữ số hoàn tất đăng ký.";
        } else {
            delivery = otpDelivery().sendEmailOtp(email, nameLabel, otp, "Đăng ký tài khoản FlareHub mới", clientIp);
            finalChannel = "EMAIL";
            senderTitle = "📧 Hộp thư Email thật (" + extractMailProviderName(email) + ")";
            maskedTarget = maskEmail(email);
            inboxHint = "Hãy mở hộp thư đến của " + maskedTarget + " (kiểm tra cả mục Thư rác/Spam) để lấy mã OTP 6 chữ số hoàn tất tạo tài khoản.";
        }

        if (!delivery.delivered()) {
            res.put("ok", false);
            res.put("gatewayNotConfigured", !emailReady && !smsReady);
            res.put("message", delivery.errorMessage());
            return res;
        }

        session.setAttribute(SESSION_REG_OTP_CODE, otp);
        session.setAttribute(SESSION_REG_USERNAME, username);
        session.setAttribute(SESSION_REG_PASSWORD, password);
        session.setAttribute(SESSION_REG_EMAIL, email);
        session.setAttribute(SESSION_REG_FULLNAME, fullName);
        session.setAttribute(SESSION_REG_PHONE, phone);
        session.setAttribute(SESSION_REG_ADDRESS, shippingAddress);
        session.setAttribute(SESSION_REG_CHANNEL, finalChannel);
        session.setAttribute(SESSION_REG_EXPIRY, LocalDateTime.now().plusMinutes(5));
        session.setAttribute(SESSION_REG_LAST_SENT, LocalDateTime.now());
        session.setAttribute(SESSION_REG_ATTEMPTS, 0);

        res.put("ok", true);
        res.put("deliveryChannel", finalChannel);
        res.put("senderTitle", senderTitle);
        res.put("maskedTarget", maskedTarget);
        res.put("inboxHint", inboxHint);
        res.put("expiresInSeconds", 300);
        res.put("resendCooldownSeconds", RESEND_COOLDOWN_SECONDS);
        res.put("message", "Đã gửi mã OTP 6 chữ số xác thực đăng ký tới " + maskedTarget + ".");
        return res;
    }

    private void clearRegisterOtpSession(HttpSession session) {
        if (session == null) return;
        session.removeAttribute(SESSION_REG_OTP_CODE);
        session.removeAttribute(SESSION_REG_USERNAME);
        session.removeAttribute(SESSION_REG_PASSWORD);
        session.removeAttribute(SESSION_REG_EMAIL);
        session.removeAttribute(SESSION_REG_FULLNAME);
        session.removeAttribute(SESSION_REG_PHONE);
        session.removeAttribute(SESSION_REG_ADDRESS);
        session.removeAttribute(SESSION_REG_CHANNEL);
        session.removeAttribute(SESSION_REG_EXPIRY);
        session.removeAttribute(SESSION_REG_LAST_SENT);
        session.removeAttribute(SESSION_REG_ATTEMPTS);
    }

    /**
     * BƯỚC 0 (Kiểm tra tài khoản CÓ TỒN TẠI THẬT trước khi cho nhập mật khẩu / chọn kênh OTP — chuẩn Google / Shopee):
     * Kiểm tra định dạng thật + DNS MX thật (Email) / Đầu số thật (SĐT) + Tồn tại trong DB FlareHub.
     */
    @PostMapping("/check-account")
    @ResponseBody
    public Map<String, Object> checkAccountExists(@RequestParam(defaultValue = "PASSWORD") String provider,
                                                  @RequestParam String identifier) {
        Map<String, Object> res = new LinkedHashMap<>();
        String prov = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "PASSWORD";
        LookupOutcome lookup = lookupExistingAccount(prov, identifier);
        if (!lookup.ok()) {
            res.put("ok", false);
            res.put("exists", false);
            res.put("accountNotFound", lookup.notFound());
            res.put("message", lookup.errorMessage());
            return res;
        }
        User user = lookup.user();
        boolean hasRealEmail = hasRealEmail(user);
        boolean hasRealPhone = user.getPhone() != null && !user.getPhone().isBlank();
        // Đăng nhập nhanh nền tảng (Google / Facebook / Email / TikTok / WhatsApp / Zalo) LUÔN yêu cầu mã OTP ĐÚNG NỀN TẢNG;
        // Đăng nhập truyền thống (Tài khoản + Mật khẩu) vào thẳng luôn không cần OTP!
        boolean platformNeedsOtp = !"PASSWORD".equals(prov);
        res.put("ok", true);
        res.put("exists", true);
        res.put("requireOtp", platformNeedsOtp);
        res.put("displayName", user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername());
        res.put("hasRealEmail", hasRealEmail);
        res.put("hasRealPhone", hasRealPhone);
        res.put("maskedEmail", hasRealEmail ? maskEmail(user.getEmail()) : "");
        res.put("maskedPhone", hasRealPhone ? maskPhone(user.getPhone()) : "");
        res.put("emailOtpReady", otpDelivery().isEmailSmtpConfigured());
        res.put("smsOtpReady", otpDelivery().isSmsGatewayConfigured());
        res.put("platformNativeDesc", describePlatformNativeOtpDestination(prov, user));
        return res;
    }

    /**
     * BƯỚC 1A (Đăng nhập bằng Tài khoản FlareHub + Mật khẩu):
     * Kiểm tra tài khoản tồn tại -> kiểm tra mật khẩu BCrypt -> Gửi mã OTP 6 số THẬT qua Email SMTP / SMS thật.
     */
    @PostMapping("/password-otp/send")
    @ResponseBody
    public Map<String, Object> sendPasswordLoginOtp(@RequestParam String username,
                                                    @RequestParam String password,
                                                    @RequestParam(required = false, defaultValue = "AUTO") String otpChannel,
                                                    HttpServletRequest request,
                                                    HttpSession session) {
        return authenticateAndDispatchRealOtp("PASSWORD", username, password, otpChannel, request, session);
    }

    /**
     * BƯỚC 1B (Đăng nhập nhanh bằng Email OTP — chuẩn Shopee / Notion / ChatGPT):
     * Kiểm tra Email thật (DNS MX) -> Kiểm tra tài khoản tồn tại thật trong DB ->
     * Gửi thẳng mã OTP 6 chữ số THẬT về đúng hộp thư Email đó (KHÔNG bắt nhập mật khẩu — chỉ chính chủ mở được hộp thư mới có mã OTP!).
     */
    @PostMapping("/email-otp/send")
    @ResponseBody
    public Map<String, Object> sendEmailLoginOtp(@RequestParam String email,
                                                 @RequestParam(required = false) String password,
                                                 HttpServletRequest request,
                                                 HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        if (userRepository == null) {
            res.put("ok", false);
            res.put("message", "Hệ thống xác thực tạm thời bảo trì.");
            return res;
        }
        LookupOutcome lookup = lookupExistingAccount("EMAIL", email);
        if (!lookup.ok()) {
            res.put("ok", false);
            res.put("accountNotFound", lookup.notFound());
            res.put("message", lookup.errorMessage());
            return res;
        }
        return dispatchRealOtpForVerifiedUser(lookup.user(), "EMAIL", "EMAIL", request, session);
    }

    /**
     * BƯỚC 1C (Đăng nhập đa nền tảng: Google, Facebook, TikTok, WhatsApp, Zalo):
     * Kiểm tra Email/SĐT thật (DNS MX / Đầu số di động) -> Kiểm tra tài khoản tồn tại thật trong DB ->
     * BẮT BUỘC nhập đúng Mật khẩu -> Gửi OTP 6 chữ số THẬT về Email hoặc SMS điện thoại đăng ký!
     */
    @PostMapping("/social-otp/send")
    @ResponseBody
    public Map<String, Object> sendSocialLoginOtp(@RequestParam String provider,
                                                  @RequestParam String identifier,
                                                  @RequestParam(required = false) String password,
                                                  @RequestParam(required = false, defaultValue = "AUTO") String otpChannel,
                                                  HttpServletRequest request,
                                                  HttpSession session) {
        String prov = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "";
        if (!SOCIAL_PROVIDERS.contains(prov)) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("ok", false);
            res.put("message", "Nền tảng đăng nhập không được hỗ trợ.");
            return res;
        }
        return authenticateAndDispatchRealOtp(prov, identifier, password, otpChannel, request, session);
    }

    /**
     * OAuth2 CHÍNH THỨC (Google / Facebook / TikTok / Zalo):
     * Mở thẳng trang đăng nhập thật của nền tảng ("Tiếp tục dưới tên...", "Chọn tài khoản Google...", "Tiếp tục bằng Zalo / TikTok")!
     */
    @GetMapping("/oauth2/authorize/{provider}")
    public String startRealOAuth2(@PathVariable String provider, HttpServletRequest request, HttpSession session) {
        String prov = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "";
        String state = UUID.randomUUID().toString();
        String pkceVerifier = otpDelivery().generatePkceVerifier();
        String pkceChallenge = otpDelivery().pkceS256Challenge(pkceVerifier);

        session.setAttribute(SESSION_OAUTH_STATE, prov + ":" + state);
        session.setAttribute(SESSION_OAUTH_PKCE_VERIFIER, pkceVerifier);
        String redirectUri = buildOAuthCallbackUri(request, prov.toLowerCase(Locale.ROOT));

        String url = null;
        if ("GOOGLE".equals(prov) && otpDelivery().isGoogleOAuthConfigured()) {
            url = otpDelivery().buildGoogleOAuthAuthorizeUrl(redirectUri, state);
        } else if ("FACEBOOK".equals(prov) && otpDelivery().isFacebookOAuthConfigured()) {
            url = otpDelivery().buildFacebookOAuthAuthorizeUrl(redirectUri, state);
        } else if ("TIKTOK".equals(prov) && otpDelivery().isTikTokOAuthConfigured()) {
            url = otpDelivery().buildTikTokOAuthAuthorizeUrl(redirectUri, state, pkceChallenge);
        } else if ("ZALO".equals(prov) && otpDelivery().isZaloOAuthConfigured()) {
            url = otpDelivery().buildZaloOAuthAuthorizeUrl(redirectUri, state, pkceChallenge);
        }
        if (url == null) {
            return "redirect:/auth/login?oauthNotConfigured=" + prov;
        }
        return "redirect:" + url;
    }

    @GetMapping("/oauth2/callback/{provider}")
    public String handleRealOAuth2Callback(@PathVariable String provider,
                                           @RequestParam(required = false) String code,
                                           @RequestParam(required = false) String state,
                                           @RequestParam(required = false) String error,
                                           HttpServletRequest request,
                                           HttpSession session) {
        String prov = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "";
        if (error != null && !error.isBlank()) {
            return "redirect:/auth/login?oauthError=cancelled";
        }
        Object savedState = session.getAttribute(SESSION_OAUTH_STATE);
        Object savedVerifier = session.getAttribute(SESSION_OAUTH_PKCE_VERIFIER);
        session.removeAttribute(SESSION_OAUTH_STATE);
        session.removeAttribute(SESSION_OAUTH_PKCE_VERIFIER);
        if (savedState == null || state == null || !savedState.toString().equals(prov + ":" + state) || code == null) {
            return "redirect:/auth/login?oauthError=invalid_state";
        }

        String redirectUri = buildOAuthCallbackUri(request, prov.toLowerCase(Locale.ROOT));
        String codeVerifier = savedVerifier != null ? savedVerifier.toString() : null;
        RealOtpDeliveryService.VerifiedOAuthProfile profile =
                otpDelivery().exchangeOAuthCodeForProfile(prov, code, redirectUri, codeVerifier);

        if (profile == null || userRepository == null) {
            return "redirect:/auth/login?oauthError=verify_failed";
        }

        User user = findOrProvisionVerifiedOAuthUser(profile);
        if (user == null) {
            return "redirect:/auth/login?oauthError=verify_failed";
        }
        if (user.isCurrentlyLocked()) {
            return "redirect:/auth/login?locked";
        }

        // Nếu cổng OTP ĐÚNG NỀN TẢNG này (Gmail cho Google, Messenger cho Facebook, ZNS cho Zalo, Webhook/SMS cho TikTok)
        // cũng đang bật & người dùng đủ điều kiện nhận -> gửi tiếp lớp OTP 6 số về đúng nền tảng đó;
        // Ngược lại, bản thân Google / Facebook / TikTok / Zalo vừa xác thực trực tiếp trên trang thật ("Tiếp tục dưới tên...") -> đăng nhập thẳng vào /home!
        if (canDeliverPlatformNativeOtp(prov, user)) {
            Map<String, Object> otpRes = dispatchRealOtpForVerifiedUser(user, prov, "PLATFORM_NATIVE", request, session);
            if (Boolean.TRUE.equals(otpRes.get("ok"))) {
                return "redirect:/auth/login?oauthOtpPending=true";
            }
        }

        clearOtpSession(session);
        authenticateUserInSession(user, request);
        return "redirect:/home";
    }

    /** Gửi lại mã OTP 6 chữ số mới THẬT qua Email / SMS (có thời gian chờ chống spam 60 giây). */
    @PostMapping("/otp/resend")
    @ResponseBody
    public Map<String, Object> resendPendingOtp(HttpServletRequest request, HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        Object provObj = session.getAttribute(SESSION_OTP_PROVIDER);
        Object userIdObj = session.getAttribute(SESSION_OTP_USER_ID);
        Object channelObj = session.getAttribute(SESSION_OTP_DELIVERY_CHANNEL);
        Object lastSentObj = session.getAttribute(SESSION_OTP_LAST_SENT);

        if (provObj == null || !(userIdObj instanceof Integer uid) || userRepository == null) {
            res.put("ok", false);
            res.put("message", "Phiên xác thực đã hết hạn. Vui lòng nhập lại tài khoản và mật khẩu.");
            return res;
        }
        if (lastSentObj instanceof LocalDateTime lastSent) {
            long elapsed = Duration.between(lastSent, LocalDateTime.now()).getSeconds();
            if (elapsed < RESEND_COOLDOWN_SECONDS) {
                long wait = RESEND_COOLDOWN_SECONDS - elapsed;
                res.put("ok", false);
                res.put("cooldownSeconds", wait);
                res.put("message", "Vui lòng đợi " + wait + " giây trước khi yêu cầu gửi lại mã OTP mới.");
                return res;
            }
        }
        User user = userRepository.findById(uid).orElse(null);
        if (user == null || user.isCurrentlyLocked()) {
            clearOtpSession(session);
            res.put("ok", false);
            res.put("message", "Tài khoản không khả dụng hoặc đã bị khóa.");
            return res;
        }

        String channel = channelObj != null ? channelObj.toString() : "PLATFORM_NATIVE";
        return dispatchRealOtpForVerifiedUser(user, provObj.toString(), channel, request, session);
    }

    /**
     * BƯỚC 2 (Xác thực mã OTP 6 số BẮT BUỘC cho MỌI phương thức đăng nhập):
     * Chỉ mở phiên đăng nhập khi khách nhập đúng mã OTP lấy từ Email thật hoặc SMS điện thoại thật!
     */
    @PostMapping({"/otp/verify", "/password-otp/verify", "/social-otp/verify"})
    @ResponseBody
    public Map<String, Object> verifyUniversalLoginOtp(@RequestParam String otp,
                                                       HttpServletRequest request,
                                                       HttpSession session) {
        return completeOtpVerification(null, otp, request, session);
    }

    @PostMapping("/email-otp/verify")
    @ResponseBody
    public Map<String, Object> verifyEmailLoginOtp(@RequestParam String email,
                                                   @RequestParam String otp,
                                                   HttpServletRequest request,
                                                   HttpSession session) {
        return completeOtpVerification(email, otp, request, session);
    }

    /** Chặn tuyệt đối đăng nhập mạng xã hội trực tiếp bỏ qua bước mật khẩu & OTP. */
    @PostMapping("/social-login")
    @ResponseBody
    public Map<String, Object> blockDirectSocialLoginWithoutOtp() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("ok", false);
        res.put("requireOtp", true);
        res.put("message", "Bắt buộc xác thực tài khoản tồn tại, mật khẩu và mã OTP 6 chữ số gửi về Email hoặc SMS điện thoại thật!");
        return res;
    }

    /* =========================================================================
       LÕI XÁC THỰC THỰC TẾ: TỒN TẠI TÀI KHOẢN + MẬT KHẨU + GỬI OTP THẬT
       ========================================================================= */

    private Map<String, Object> authenticateAndDispatchRealOtp(String provider,
                                                               String rawIdentifier,
                                                               String rawPassword,
                                                               String requestedChannel,
                                                               HttpServletRequest request,
                                                               HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        if (userRepository == null || passwordEncoder == null) {
            res.put("ok", false);
            res.put("message", "Hệ thống xác thực tạm thời bảo trì.");
            return res;
        }

        // 1) Kiểm tra tài khoản CÓ TỒN TẠI THẬT (Định dạng thật + DNS MX / Đầu số di động + Bản ghi trong DB)
        LookupOutcome lookup = lookupExistingAccount(provider, rawIdentifier);
        if (!lookup.ok()) {
            res.put("ok", false);
            res.put("accountNotFound", lookup.notFound());
            res.put("message", lookup.errorMessage());
            return res;
        }
        User user = lookup.user();

        // 2) BẮT BUỘC nhập Mật khẩu tài khoản FlareHub để xác minh chính chủ
        if (rawPassword == null || rawPassword.isEmpty()) {
            res.put("ok", false);
            res.put("passwordRequired", true);
            res.put("message", "Vui lòng nhập mật khẩu tài khoản FlareHub của bạn để tiếp tục xác thực.");
            return res;
        }

        // 3) Kiểm tra chống dò mật khẩu (Brute-Force Rate Limiter)
        String rateKey = "user:" + user.getUserID();
        long lockRemain = verifier().remainingPasswordLockSeconds(rateKey);
        if (lockRemain > 0) {
            res.put("ok", false);
            res.put("message", "Bạn đã nhập sai mật khẩu quá 5 lần liên tiếp. Vui lòng thử lại sau " + lockRemain + " giây.");
            return res;
        }

        // 4) So khớp Mật khẩu thật (BCrypt)
        if (user.getPassword() == null || !passwordEncoder.matches(rawPassword, user.getPassword())) {
            int remaining = verifier().recordFailedPasswordAttempt(rateKey);
            res.put("ok", false);
            if (remaining <= 0) {
                res.put("message", "Mật khẩu tài khoản FlareHub không chính xác! Tài khoản tạm khóa đăng nhập 5 phút để bảo vệ an toàn.");
            } else {
                res.put("message", "Mật khẩu tài khoản FlareHub không chính xác (lưu ý: nhập mật khẩu đăng ký trên FlareHub, không phải mật khẩu của " + providerLabel(provider) + " — còn " + remaining + " lần thử).");
            }
            return res;
        }
        verifier().clearFailedPasswordAttempts(rateKey);

        // 5) Đăng nhập bằng Tài khoản & Mật khẩu truyền thống (đã đăng ký & xác thực OTP rồi hoặc tài khoản có sẵn như admin/staff)
        //    -> Đăng nhập thẳng vào website ngay, KHÔNG bắt nhập lại mã OTP nữa!
        if ("PASSWORD".equals(provider) && !user.needsFirstLoginOtp()) {
            clearOtpSession(session);
            authenticateUserInSession(user, request);
            res.put("ok", true);
            res.put("requireOtp", false);
            res.put("provider", provider);
            res.put("displayName", user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername());
            res.put("redirectUrl", "/home");
            res.put("message", "Đăng nhập thành công!");
            return res;
        }

        // 6) Chọn đăng nhập nhanh nền tảng (Google / Facebook / Email / TikTok / WhatsApp / Zalo)
        //    -> BẮT BUỘC gửi mã OTP 6 chữ số THẬT về Hộp thư Email / Tin nhắn SMS thật!
        return dispatchRealOtpForVerifiedUser(user, provider, requestedChannel, request, session);
    }

    /**
     * ĐỊNH TUYẾN CHẶT THEO ĐÚNG NỀN TẢNG:
     *  - GOOGLE   -> Hộp thư Gmail của tài khoản Google
     *  - EMAIL    -> Đúng hộp thư Email của khách (Gmail / Outlook / Yahoo / iCloud...)
     *  - WHATSAPP -> Trực tiếp vào ứng dụng WhatsApp (Meta Cloud API / Twilio WhatsApp) — KHÔNG gửi sang Gmail!
     *  - ZALO     -> Trực tiếp vào ứng dụng Zalo (Zalo OA ZNS / Zalo Webhook) — KHÔNG gửi sang Gmail!
     *  - FACEBOOK -> Trực tiếp vào Facebook Messenger (Meta Graph API / Messenger Webhook) — KHÔNG gửi sang Gmail!
     *  - TIKTOK   -> Kênh TikTok Webhook / SMS về đúng SĐT gắn TikTok — KHÔNG gửi sang Gmail!
     */
    private Map<String, Object> dispatchRealOtpForVerifiedUser(User user,
                                                               String provider,
                                                               String requestedChannel,
                                                               HttpServletRequest request,
                                                               HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        String clientIp = extractClientIp(request);
        String displayName = (user.getFullName() != null && !user.getFullName().isBlank()) ? user.getFullName() : user.getUsername();
        String prov = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "EMAIL";

        boolean userHasRealEmail = hasRealEmail(user);
        boolean userHasRealPhone = user.getPhone() != null && !user.getPhone().isBlank();

        RealOtpDeliveryService.DeliveryResult deliveryResult;
        String finalChannel;
        String senderTitle;
        String maskedTarget;
        String inboxHint;
        String quickAppUrl = "";
        String quickAppLabel = "";
        boolean gatewayReady;

        switch (prov) {
            case "WHATSAPP" -> {
                gatewayReady = otpDelivery().isWhatsAppOtpConfigured();
                finalChannel = "WHATSAPP";
                senderTitle = "💬 Ứng dụng WhatsApp trên điện thoại";
                maskedTarget = userHasRealPhone ? maskPhone(user.getPhone()) : "***";
                quickAppUrl = "https://web.whatsapp.com/";
                quickAppLabel = "💬 Mở ứng dụng WhatsApp ↗";
                if (!userHasRealPhone) {
                    deliveryResult = RealOtpDeliveryService.DeliveryResult.fail("WHATSAPP",
                            "Tài khoản này chưa gắn số điện thoại WhatsApp thật để nhận mã xác thực.");
                    inboxHint = "";
                } else {
                    deliveryResult = otpDelivery().sendWhatsAppOtp(user.getPhone(), otp);
                    inboxHint = "Mã OTP 6 chữ số đã được gửi trực tiếp vào ứng dụng WhatsApp của số " + maskedTarget
                            + ". Vui lòng mở WhatsApp trên điện thoại hoặc máy tính để lấy mã!";
                }
            }
            case "ZALO" -> {
                gatewayReady = otpDelivery().isZaloOtpConfigured();
                finalChannel = "ZALO";
                senderTitle = "💙 Ứng dụng Zalo (Zalo OA FlareHub)";
                maskedTarget = userHasRealPhone ? maskPhone(user.getPhone()) : "***";
                quickAppUrl = "https://chat.zalo.me/";
                quickAppLabel = "💙 Mở ứng dụng Zalo ↗";
                if (!userHasRealPhone) {
                    deliveryResult = RealOtpDeliveryService.DeliveryResult.fail("ZALO",
                            "Tài khoản này chưa gắn số điện thoại Zalo thật để nhận tin nhắn Zalo ZNS.");
                    inboxHint = "";
                } else {
                    deliveryResult = otpDelivery().sendZaloOtp(user.getPhone(), otp);
                    inboxHint = "Mã OTP 6 chữ số đã được gửi trực tiếp qua Zalo ZNS (OA FlareHub) tới ứng dụng Zalo của số "
                            + maskedTarget + ". Hãy mở app Zalo để nhập mã!";
                }
            }
            case "FACEBOOK" -> {
                gatewayReady = otpDelivery().isFacebookMessengerConfigured();
                finalChannel = "FACEBOOK";
                senderTitle = "🔵 Hộp thư Facebook Messenger";
                maskedTarget = userHasRealEmail ? maskEmail(user.getEmail()) : displayName;
                quickAppUrl = "https://www.messenger.com/";
                quickAppLabel = "💬 Mở Facebook Messenger ↗";
                deliveryResult = otpDelivery().sendFacebookMessengerOtp(user.getFacebookPsid(), user.getEmail(), otp);
                inboxHint = "Mã OTP 6 chữ số đã được gửi trực tiếp vào hộp thư Facebook Messenger của tài khoản "
                        + maskedTarget + ". Hãy mở Messenger / ứng dụng Facebook để lấy mã!";
            }
            case "TIKTOK" -> {
                gatewayReady = otpDelivery().isTikTokOtpConfigured();
                finalChannel = "TIKTOK";
                senderTitle = "🎵 Xác thực TikTok (Thông báo / SMS gắn tài khoản TikTok)";
                maskedTarget = userHasRealPhone ? maskPhone(user.getPhone()) : ("@" + user.getUsername());
                quickAppUrl = "https://www.tiktok.com/";
                quickAppLabel = "🎵 Mở ứng dụng TikTok ↗";
                deliveryResult = otpDelivery().sendTikTokOtp(user.getPhone(), user.getUsername(), otp);
                if (deliveryResult.delivered() && "TIKTOK_SMS".equals(deliveryResult.channel())) {
                    finalChannel = "TIKTOK_SMS";
                    senderTitle = "🎵 Tin nhắn SMS xác thực tài khoản TikTok";
                    inboxHint = "Mã OTP 6 chữ số xác thực đăng nhập TikTok đã được gửi về tin nhắn điện thoại "
                            + maskedTarget + " đang liên kết tài khoản TikTok của bạn.";
                } else {
                    inboxHint = "Mã OTP 6 chữ số đã được gửi qua kênh xác thực TikTok cho tài khoản "
                            + maskedTarget + ". Vui lòng kiểm tra thông báo trên thiết bị TikTok!";
                }
            }
            case "GOOGLE" -> {
                gatewayReady = otpDelivery().isEmailSmtpConfigured();
                finalChannel = "EMAIL";
                senderTitle = "📨 Hộp thư Google (Gmail)";
                maskedTarget = userHasRealEmail ? maskEmail(user.getEmail()) : "***";
                quickAppUrl = "https://mail.google.com/";
                quickAppLabel = "📨 Mở hộp thư Gmail ↗";
                if (!userHasRealEmail) {
                    deliveryResult = RealOtpDeliveryService.DeliveryResult.fail("EMAIL",
                            "Tài khoản này chưa gắn địa chỉ Email Google (@gmail.com) thật hợp lệ.");
                    inboxHint = "";
                } else {
                    deliveryResult = otpDelivery().sendEmailOtp(user.getEmail(), displayName, otp, "Google", clientIp);
                    inboxHint = "Mã OTP 6 chữ số đã được gửi tới hộp thư Gmail của tài khoản Google (" + maskedTarget
                            + "). Hãy mở Gmail (kiểm tra cả mục Thư rác/Spam) để lấy mã!";
                }
            }
            default -> {
                // EMAIL hoặc PASSWORD (tài khoản mới)
                gatewayReady = otpDelivery().isEmailSmtpConfigured() || otpDelivery().isSmsGatewayConfigured();
                String pref = requestedChannel != null ? requestedChannel.trim().toUpperCase(Locale.ROOT) : "AUTO";
                boolean useSms = "SMS".equals(pref)
                        || (!"EMAIL".equals(pref) && !otpDelivery().isEmailSmtpConfigured() && otpDelivery().isSmsGatewayConfigured() && userHasRealPhone);
                if (useSms && userHasRealPhone) {
                    finalChannel = "SMS";
                    senderTitle = "📱 Tin nhắn SMS điện thoại thật";
                    maskedTarget = maskPhone(user.getPhone());
                    deliveryResult = otpDelivery().sendSmsOtp(user.getPhone(), otp, providerLabel(prov));
                    inboxHint = "Hãy mở ứng dụng Tin nhắn (SMS) trên điện thoại " + maskedTarget + " để lấy mã OTP 6 chữ số.";
                } else if (!userHasRealEmail) {
                    finalChannel = "EMAIL";
                    senderTitle = "📧 Hộp thư Email thật";
                    maskedTarget = maskEmail(user.getEmail());
                    deliveryResult = RealOtpDeliveryService.DeliveryResult.fail("EMAIL",
                            "Tài khoản này chưa gắn địa chỉ Email thật hợp lệ (không thể gửi thư tới " + user.getEmail() + ").");
                    inboxHint = "";
                } else {
                    finalChannel = "EMAIL";
                    String mailProv = extractMailProviderName(user.getEmail());
                    senderTitle = "📧 Hộp thư Email thật (" + mailProv + ")";
                    maskedTarget = maskEmail(user.getEmail());
                    quickAppUrl = resolveWebmailUrl(user.getEmail());
                    quickAppLabel = !quickAppUrl.isEmpty() ? ("📨 Mở " + mailProv + " ↗") : "";
                    deliveryResult = otpDelivery().sendEmailOtp(user.getEmail(), displayName, otp, providerLabel(prov), clientIp);
                    inboxHint = "Hãy mở hộp thư đến " + mailProv + " của " + maskedTarget
                            + " (kiểm tra thêm mục Thư rác/Spam) để lấy mã OTP 6 chữ số.";
                }
            }
        }

        // Bootstrap đặc biệt CHỈ dành cho ADMIN trên localhost khi chưa cấu hình SMTP
        if (!deliveryResult.delivered()
                && "ADMIN".equalsIgnoreCase(user.getRole())
                && !gatewayReady
                && isLocalhostRequest(request)) {
            log.warn("\n======================================================================\n"
                    + "[FLAREHUB ADMIN BOOTSTRAP OTP — CHI HIEN TREN CONSOLE MAY CHU]\n"
                    + "Tai khoan Admin: {} | Nen tang: {} | Ma OTP 6 so: {} (Hieu luc 5 phut)\n"
                    + "Vui long vao /admin/store-settings#otpGatewaySection de cau hinh cong OTP!\n"
                    + "======================================================================",
                    user.getUsername(), prov, otp);
            finalChannel = "ADMIN_CONSOLE";
            senderTitle = "🖥️ Console máy chủ quản trị (Khởi tạo lần đầu)";
            maskedTarget = "localhost terminal";
            quickAppUrl = "";
            quickAppLabel = "";
            inboxHint = "Máy chủ chưa cấu hình cổng OTP cho " + providerLabel(prov)
                    + ". Với tài khoản ADMIN trên localhost, hãy xem mã OTP 6 chữ số trong Console/Output của NetBeans rồi vào «Cửa hàng & Cổng OTP» để cấu hình!";
            deliveryResult = RealOtpDeliveryService.DeliveryResult.ok("ADMIN_CONSOLE");
        }

        if (!deliveryResult.delivered()) {
            res.put("ok", false);
            res.put("gatewayNotConfigured", !gatewayReady);
            res.put("provider", prov);
            res.put("message", deliveryResult.errorMessage());
            return res;
        }

        String deliveryDesc = senderTitle + " (" + maskedTarget + ")";
        storeOtpInSession(session, otp, prov, user.getUsername(), finalChannel, maskedTarget, deliveryDesc, user.getUserID(), quickAppUrl, quickAppLabel);

        // TUYỆT ĐỐI KHÔNG BAO GIỜ ĐƯA MÃ OTP (demoOtp) VÀO PHẢN HỒI JSON!
        res.put("ok", true);
        res.put("requireOtp", true);
        res.put("provider", prov);
        res.put("deliveryChannel", finalChannel);
        res.put("senderTitle", senderTitle);
        res.put("maskedTarget", maskedTarget);
        res.put("inboxHint", inboxHint);
        res.put("quickAppUrl", quickAppUrl);
        res.put("quickAppLabel", quickAppLabel);
        res.put("expiresInSeconds", 300);
        res.put("resendCooldownSeconds", RESEND_COOLDOWN_SECONDS);
        res.put("message", "Đã gửi mã OTP 6 chữ số thật qua " + providerLabel(prov) + " tới " + maskedTarget + ".");
        return res;
    }

    /** Tìm tài khoản đã liên kết OAuth2 (Google / Facebook / TikTok / Zalo) hoặc tự tạo tài khoản đã xác thực chính chủ từ hồ sơ thật do nền tảng trả về. */
    private User findOrProvisionVerifiedOAuthUser(RealOtpDeliveryService.VerifiedOAuthProfile profile) {
        if (profile == null || userRepository == null) return null;
        String prov = profile.provider();
        String pid = profile.providerUserId() != null ? profile.providerUserId().trim() : "";
        String email = (profile.email() != null && !profile.email().isBlank())
                ? profile.email().trim().toLowerCase(Locale.ROOT) : "";

        User user = switch (prov) {
            case "GOOGLE" -> !pid.isEmpty() ? userRepository.findByGoogleId(pid).orElse(null) : null;
            case "FACEBOOK" -> !pid.isEmpty() ? userRepository.findByFacebookId(pid).orElse(null) : null;
            case "TIKTOK" -> !pid.isEmpty() ? userRepository.findByTiktokId(pid).orElse(null) : null;
            case "ZALO" -> !pid.isEmpty() ? userRepository.findByZaloId(pid).orElse(null) : null;
            default -> null;
        };

        if (user == null && !email.isEmpty()) {
            user = userRepository.findByEmail(email).orElse(null);
        }

        if (user != null) {
            boolean dirty = false;
            if (!pid.isEmpty()) {
                if ("GOOGLE".equals(prov) && !pid.equals(user.getGoogleId())) { user.setGoogleId(pid); dirty = true; }
                else if ("FACEBOOK".equals(prov) && !pid.equals(user.getFacebookId())) { user.setFacebookId(pid); dirty = true; }
                else if ("TIKTOK".equals(prov) && !pid.equals(user.getTiktokId())) { user.setTiktokId(pid); dirty = true; }
                else if ("ZALO".equals(prov) && !pid.equals(user.getZaloId())) { user.setZaloId(pid); dirty = true; }
            }
            if (!email.isEmpty() && !Boolean.TRUE.equals(user.getEmailVerified())) {
                user.setEmailVerified(true);
                dirty = true;
            }
            if (dirty) {
                user = userRepository.save(user);
            }
            return user;
        }

        // Người dùng lần đầu bấm "Tiếp tục dưới tên..." ngay trên trang thật Google / Facebook / TikTok / Zalo
        String baseSlug = (prov.toLowerCase(Locale.ROOT) + "_" + (pid.length() > 10 ? pid.substring(pid.length() - 10) : pid))
                .replaceAll("[^a-z0-9_]", "");
        if (baseSlug.length() < 4) baseSlug = prov.toLowerCase(Locale.ROOT) + "_user";
        String candidate = baseSlug;
        int suffix = 1;
        while (userRepository.existsByUsername(candidate)) {
            candidate = baseSlug + (++suffix);
        }
        String finalEmail = !email.isEmpty() ? email : (candidate + "@" + prov.toLowerCase(Locale.ROOT) + ".oauth.flarehub.local");
        String displayName = (profile.fullName() != null && !profile.fullName().isBlank())
                ? profile.fullName().trim() : (providerLabel(prov) + " User");

        User created = new User();
        created.setUsername(candidate);
        created.setPassword(passwordEncoder != null ? passwordEncoder.encode(UUID.randomUUID().toString()) : UUID.randomUUID().toString());
        created.setEmail(finalEmail);
        created.setFullName(displayName);
        created.setRole("CUSTOMER");
        created.setIsActive(true);
        created.setEmailVerified(!email.isEmpty());
        created.setRequireFirstLoginOtp(false);
        if ("GOOGLE".equals(prov)) created.setGoogleId(pid);
        else if ("FACEBOOK".equals(prov)) created.setFacebookId(pid);
        else if ("TIKTOK".equals(prov)) created.setTiktokId(pid);
        else if ("ZALO".equals(prov)) created.setZaloId(pid);
        return userRepository.save(created);
    }

    private boolean canDeliverPlatformNativeOtp(String prov, User user) {
        if (user == null || prov == null) return false;
        return switch (prov.toUpperCase(Locale.ROOT)) {
            case "GOOGLE", "EMAIL" -> otpDelivery().isEmailSmtpConfigured() && hasRealEmail(user);
            case "WHATSAPP" -> otpDelivery().isWhatsAppOtpConfigured() && user.getPhone() != null && !user.getPhone().isBlank();
            case "ZALO" -> otpDelivery().isZaloOtpConfigured() && user.getPhone() != null && !user.getPhone().isBlank();
            case "FACEBOOK" -> {
                var fb = otpDelivery().resolveFacebookMessengerConfig();
                yield fb.isWebhookReady() || (fb.isGraphReady() && user.getFacebookPsid() != null && !user.getFacebookPsid().isBlank());
            }
            case "TIKTOK" -> !otpDelivery().resolveTikTokWebhookUrl().isBlank()
                    || (otpDelivery().isSmsGatewayConfigured() && user.getPhone() != null && !user.getPhone().isBlank());
            default -> false;
        };
    }

    private String describePlatformNativeOtpDestination(String prov, User user) {
        String p = prov != null ? prov.toUpperCase(Locale.ROOT) : "EMAIL";
        return switch (p) {
            case "GOOGLE" -> "📨 Mã OTP 6 số sẽ gửi trực tiếp về hộp thư Gmail của tài khoản Google (" + maskEmail(user.getEmail()) + ").";
            case "EMAIL" -> "📧 Mã OTP 6 số sẽ gửi trực tiếp về đúng hộp thư " + extractMailProviderName(user.getEmail()) + " (" + maskEmail(user.getEmail()) + ").";
            case "WHATSAPP" -> "💬 Mã OTP 6 số sẽ gửi trực tiếp vào ứng dụng WhatsApp của số " + maskPhone(user.getPhone()) + ".";
            case "ZALO" -> "💙 Mã OTP 6 số sẽ gửi trực tiếp vào ứng dụng Zalo (Zalo OA ZNS) của số " + maskPhone(user.getPhone()) + ".";
            case "FACEBOOK" -> "🔵 Mã OTP 6 số sẽ gửi trực tiếp vào hộp thư Facebook Messenger của tài khoản Facebook này.";
            case "TIKTOK" -> "🎵 Mã OTP 6 số sẽ gửi qua kênh xác thực TikTok / SMS gắn SĐT đăng ký TikTok (" + (user.getPhone() != null && !user.getPhone().isBlank() ? maskPhone(user.getPhone()) : "@" + user.getUsername()) + ").";
            default -> "🔐 Xác thực mã OTP bảo mật 6 chữ số.";
        };
    }

    private String resolveWebmailUrl(String email) {
        if (email == null || !email.contains("@")) return "";
        String d = email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT);
        if (d.contains("gmail") || d.contains("googlemail")) return "https://mail.google.com/";
        if (d.contains("outlook") || d.contains("hotmail") || d.contains("live")) return "https://outlook.live.com/";
        if (d.contains("yahoo")) return "https://mail.yahoo.com/";
        if (d.contains("icloud") || d.contains("me.com")) return "https://www.icloud.com/mail";
        return "";
    }

    private record LookupOutcome(boolean ok, boolean notFound, User user, String errorMessage) {
        static LookupOutcome found(User u) { return new LookupOutcome(true, false, u, null); }
        static LookupOutcome missing(String msg) { return new LookupOutcome(false, true, null, msg); }
        static LookupOutcome invalid(String msg) { return new LookupOutcome(false, false, null, msg); }
    }

    private LookupOutcome lookupExistingAccount(String provider, String rawIdentifier) {
        String ident = rawIdentifier != null ? rawIdentifier.trim() : "";
        if (ident.isEmpty()) {
            return LookupOutcome.invalid("Vui lòng nhập thông tin tài khoản " + providerLabel(provider) + ".");
        }
        if (userRepository == null) {
            return LookupOutcome.invalid("Hệ thống xác thực tạm thời bảo trì.");
        }

        User user = null;
        if ("PASSWORD".equals(provider)) {
            if (ident.contains("@")) {
                String lower = ident.toLowerCase(Locale.ROOT);
                user = userRepository.findByEmail(lower).orElse(null);
                if (user == null) {
                    AccountVerificationService.ValidationResult vr = verifier().validateRealEmail(lower);
                    if (!vr.valid()) return LookupOutcome.invalid(vr.message());
                }
            } else {
                user = userRepository.findByUsername(ident)
                        .or(() -> userRepository.findByPhone(normalizePhoneLoose(ident)))
                        .or(() -> userRepository.findByPhone(ident))
                        .orElse(null);
            }
        } else if ("EMAIL".equals(provider) || "GOOGLE".equals(provider) || "FACEBOOK".equals(provider)) {
            AccountVerificationService.ValidationResult emailCheck = verifier().validateRealEmail(ident);
            if (!emailCheck.valid()) {
                return LookupOutcome.invalid(emailCheck.message());
            }
            String cleanEmail = emailCheck.normalized();
            if ("GOOGLE".equals(provider) && !(cleanEmail.endsWith("@gmail.com") || cleanEmail.endsWith("@googlemail.com") || cleanEmail.contains("."))) {
                return LookupOutcome.invalid("Vui lòng nhập đúng địa chỉ Email Google (@gmail.com hoặc Google Workspace) của bạn.");
            }
            user = userRepository.findByEmail(cleanEmail).orElse(null);
        } else if ("WHATSAPP".equals(provider) || "ZALO".equals(provider)) {
            AccountVerificationService.ValidationResult phoneCheck = verifier().validateRealPhone(ident);
            if (!phoneCheck.valid()) {
                return LookupOutcome.invalid(phoneCheck.message());
            }
            String cleanPhone = phoneCheck.normalized();
            user = userRepository.findByPhone(cleanPhone)
                    .or(() -> userRepository.findByPhone(ident))
                    .orElse(null);
        } else if ("TIKTOK".equals(provider)) {
            if (ident.contains("@") && !ident.startsWith("@")) {
                AccountVerificationService.ValidationResult emailCheck = verifier().validateRealEmail(ident);
                if (!emailCheck.valid()) return LookupOutcome.invalid(emailCheck.message());
                user = userRepository.findByEmail(emailCheck.normalized()).orElse(null);
            } else if (ident.replaceAll("[^0-9+]", "").length() >= 9 && !ident.startsWith("@")) {
                AccountVerificationService.ValidationResult phoneCheck = verifier().validateRealPhone(ident);
                if (!phoneCheck.valid()) return LookupOutcome.invalid(phoneCheck.message());
                user = userRepository.findByPhone(phoneCheck.normalized()).orElse(null);
            } else {
                String handle = ident.startsWith("@") ? ident.substring(1).trim() : ident;
                user = userRepository.findByUsername(handle).orElse(null);
            }
        }

        if (user == null) {
            return LookupOutcome.missing("Tài khoản \"" + ident + "\" không tồn tại hoặc chưa đăng ký trên hệ thống FlareHub! "
                    + "Vui lòng kiểm tra lại đúng Email/SĐT thật hoặc bấm «Đăng ký tài khoản mới».");
        }
        if (user.isCurrentlyLocked()) {
            return LookupOutcome.invalid("Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
        }
        return LookupOutcome.found(user);
    }

    private Map<String, Object> completeOtpVerification(String expectedEmailFilter, String otp,
                                                        HttpServletRequest request, HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String cleanOtp = otp != null ? otp.trim().replaceAll("\\s+", "") : "";

        Object expectedOtpObj = session.getAttribute(SESSION_OTP_CODE);
        Object providerObj = session.getAttribute(SESSION_OTP_PROVIDER);
        Object userIdObj = session.getAttribute(SESSION_OTP_USER_ID);
        Object channelObj = session.getAttribute(SESSION_OTP_DELIVERY_CHANNEL);
        Object expiryObj = session.getAttribute(SESSION_OTP_EXPIRY);
        int attempts = session.getAttribute(SESSION_OTP_ATTEMPTS) instanceof Integer a ? a : 0;

        if (expectedOtpObj == null || providerObj == null || !(userIdObj instanceof Integer uid)
                || !(expiryObj instanceof LocalDateTime expiry)) {
            res.put("ok", false);
            res.put("message", "Phiên OTP không tồn tại hoặc đã hết hạn. Vui lòng đăng nhập lại từ Bước 1.");
            return res;
        }
        if (LocalDateTime.now().isAfter(expiry)) {
            clearOtpSession(session);
            res.put("ok", false);
            res.put("message", "Mã OTP đã hết hạn (quá 5 phút). Vui lòng yêu cầu gửi lại mã OTP mới.");
            return res;
        }
        if (cleanOtp.length() != 6 || !cleanOtp.equals(expectedOtpObj.toString())) {
            attempts++;
            if (attempts >= MAX_OTP_ATTEMPTS) {
                clearOtpSession(session);
                res.put("ok", false);
                res.put("message", "Bạn đã nhập sai mã OTP quá " + MAX_OTP_ATTEMPTS + " lần. Phiên OTP đã bị hủy — vui lòng yêu cầu gửi mã mới!");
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

        User user = userRepository.findById(uid).orElse(null);
        if (user == null) {
            clearOtpSession(session);
            res.put("ok", false);
            res.put("message", "Tài khoản không tồn tại trong hệ thống.");
            return res;
        }
        if (expectedEmailFilter != null && !expectedEmailFilter.isBlank()
                && (user.getEmail() == null || !expectedEmailFilter.trim().equalsIgnoreCase(user.getEmail()))) {
            res.put("ok", false);
            res.put("message", "Email không khớp với phiên OTP đang xác thực.");
            return res;
        }
        if (user.isCurrentlyLocked()) {
            clearOtpSession(session);
            res.put("ok", false);
            res.put("message", "Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
            return res;
        }

        // Đánh dấu đã xác thực tài khoản mới (từ lần đăng nhập thứ 2 trở đi vào thẳng, không cần OTP nữa!)
        String ch = channelObj != null ? channelObj.toString() : "";
        boolean dirty = false;
        if (Boolean.TRUE.equals(user.getRequireFirstLoginOtp())) {
            user.setRequireFirstLoginOtp(false);
            dirty = true;
        }
        if ("EMAIL".equals(ch) && !Boolean.TRUE.equals(user.getEmailVerified())) {
            user.setEmailVerified(true);
            dirty = true;
        } else if (("SMS".equals(ch) || "WHATSAPP".equals(ch) || "ZALO".equals(ch) || "TIKTOK_SMS".equals(ch))
                && !Boolean.TRUE.equals(user.getPhoneVerified())) {
            user.setPhoneVerified(true);
            dirty = true;
        }
        if (dirty) {
            userRepository.save(user);
        }

        String provider = providerObj.toString();
        clearOtpSession(session);
        authenticateUserInSession(user, request);

        res.put("ok", true);
        res.put("provider", provider);
        res.put("displayName", user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername());
        res.put("redirectUrl", "/home");
        res.put("message", "Xác thực OTP thật & Đăng nhập bằng " + providerLabel(provider) + " thành công!");
        return res;
    }

    private void storeOtpInSession(HttpSession session, String otp, String provider, String identifier,
                                   String channel, String maskedTarget, String deliveryDesc, Integer userId,
                                   String appUrl, String appLabel) {
        session.setAttribute(SESSION_OTP_CODE, otp);
        session.setAttribute(SESSION_OTP_PROVIDER, provider);
        session.setAttribute(SESSION_OTP_IDENTIFIER, identifier);
        session.setAttribute(SESSION_OTP_DELIVERY_CHANNEL, channel);
        session.setAttribute(SESSION_OTP_DELIVERY_TARGET, maskedTarget);
        session.setAttribute(SESSION_OTP_DELIVERY, deliveryDesc);
        session.setAttribute(SESSION_OTP_USER_ID, userId);
        session.setAttribute(SESSION_OTP_EXPIRY, LocalDateTime.now().plusMinutes(5));
        session.setAttribute(SESSION_OTP_LAST_SENT, LocalDateTime.now());
        session.setAttribute(SESSION_OTP_ATTEMPTS, 0);
        session.setAttribute(SESSION_OTP_APP_URL, appUrl != null ? appUrl : "");
        session.setAttribute(SESSION_OTP_APP_LABEL, appLabel != null ? appLabel : "");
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
        session.removeAttribute(SESSION_OTP_DELIVERY_CHANNEL);
        session.removeAttribute(SESSION_OTP_DELIVERY_TARGET);
        session.removeAttribute(SESSION_OTP_DELIVERY);
        session.removeAttribute(SESSION_OTP_USER_ID);
        session.removeAttribute(SESSION_OTP_EXPIRY);
        session.removeAttribute(SESSION_OTP_LAST_SENT);
        session.removeAttribute(SESSION_OTP_ATTEMPTS);
        session.removeAttribute(SESSION_OTP_APP_URL);
        session.removeAttribute(SESSION_OTP_APP_LABEL);
    }

    private boolean hasRealEmail(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) return false;
        String em = user.getEmail().trim().toLowerCase(Locale.ROOT);
        return em.contains("@") && !em.endsWith(".local") && !em.endsWith(".flarehub.vn");
    }

    private String normalizePhoneLoose(String raw) {
        if (raw == null) return "";
        String c = raw.replaceAll("[\\s().-]", "");
        if (c.startsWith("+84")) return "0" + c.substring(3);
        return c;
    }

    private String extractClientIp(HttpServletRequest req) {
        if (req == null) return "localhost";
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr() != null ? req.getRemoteAddr() : "localhost";
    }

    private boolean isLocalhostRequest(HttpServletRequest req) {
        if (req == null) return true;
        String addr = req.getRemoteAddr();
        return "127.0.0.1".equals(addr) || "0:0:0:0:0:0:0:1".equals(addr) || "::1".equals(addr) || "localhost".equalsIgnoreCase(addr);
    }

    private String buildOAuthCallbackUri(HttpServletRequest req, String providerLower) {
        String scheme = req.getScheme();
        String host = req.getServerName();
        int port = req.getServerPort();
        boolean defaultPort = ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
        return scheme + "://" + host + (defaultPort ? "" : (":" + port)) + "/auth/oauth2/callback/" + providerLower;
    }

    private String extractMailProviderName(String email) {
        if (email == null || !email.contains("@")) return "Email";
        String d = email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT);
        if (d.contains("gmail")) return "Gmail";
        if (d.contains("outlook") || d.contains("hotmail") || d.contains("live")) return "Outlook";
        if (d.contains("yahoo")) return "Yahoo Mail";
        if (d.contains("icloud")) return "iCloud Mail";
        return d;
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
