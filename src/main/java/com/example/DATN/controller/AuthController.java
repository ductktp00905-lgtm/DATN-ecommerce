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

    public static final String SESSION_OTP_CODE = "fhEmailLoginOtpCode";
    public static final String SESSION_OTP_EMAIL = "fhEmailLoginOtpEmail";
    public static final String SESSION_OTP_EXPIRY = "fhEmailLoginOtpExpiry";

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Set<String> SUPPORTED_PROVIDERS = Set.of("GOOGLE", "FACEBOOK", "TIKTOK", "WHATSAPP", "ZALO");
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

    /** Bước 1: Gửi mã OTP 6 số đăng nhập bằng Email (hiệu lực 5 phút). */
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
        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        session.setAttribute(SESSION_OTP_CODE, otp);
        session.setAttribute(SESSION_OTP_EMAIL, cleanEmail);
        session.setAttribute(SESSION_OTP_EXPIRY, LocalDateTime.now().plusMinutes(5));

        res.put("ok", true);
        res.put("email", cleanEmail);
        res.put("demoOtp", otp);
        res.put("message", "Đã gửi mã xác thực 6 số tới " + cleanEmail + " (hiệu lực 5 phút).");
        return res;
    }

    /** Bước 2: Xác thực OTP Email & đăng nhập tự động (tạo tài khoản mới nếu Email chưa đăng ký). */
    @PostMapping("/email-otp/verify")
    @ResponseBody
    public Map<String, Object> verifyEmailLoginOtp(@RequestParam String email,
                                                   @RequestParam String otp,
                                                   @RequestParam(required = false) String fullName,
                                                   HttpServletRequest request,
                                                   HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        String cleanEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        String cleanOtp = otp != null ? otp.trim() : "";

        Object expectedOtp = session.getAttribute(SESSION_OTP_CODE);
        Object expectedEmail = session.getAttribute(SESSION_OTP_EMAIL);
        Object expiryObj = session.getAttribute(SESSION_OTP_EXPIRY);

        if (expectedOtp == null || expectedEmail == null || !(expiryObj instanceof LocalDateTime expiry)) {
            res.put("ok", false);
            res.put("message", "Chưa có mã OTP hợp lệ. Vui lòng bấm \"Gửi mã OTP\" trước.");
            return res;
        }
        if (LocalDateTime.now().isAfter(expiry)) {
            clearOtpSession(session);
            res.put("ok", false);
            res.put("message", "Mã OTP đã hết hạn (quá 5 phút). Vui lòng yêu cầu mã mới.");
            return res;
        }
        if (!cleanEmail.equalsIgnoreCase(expectedEmail.toString()) || !cleanOtp.equals(expectedOtp.toString())) {
            res.put("ok", false);
            res.put("message", "Mã OTP không chính xác. Vui lòng kiểm tra lại 6 chữ số.");
            return res;
        }

        if (userRepository == null) {
            res.put("ok", false);
            res.put("message", "Hệ thống đăng nhập Email đang bảo trì.");
            return res;
        }

        boolean isNew = false;
        User user = userRepository.findByEmail(cleanEmail).orElse(null);
        if (user == null) {
            String baseName = cleanEmail.substring(0, cleanEmail.indexOf('@'));
            String cleanDisplay = (fullName != null && !fullName.trim().isEmpty())
                    ? fullName.trim() : beautifyName(baseName);
            user = createSocialOrEmailCustomer("email_" + slugify(baseName), cleanEmail, cleanDisplay, null, true, false);
            isNew = true;
        } else if (user.isCurrentlyLocked()) {
            res.put("ok", false);
            res.put("message", "Tài khoản này đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
            return res;
        }

        clearOtpSession(session);
        authenticateUserInSession(user, request);

        res.put("ok", true);
        res.put("isNewAccount", isNew);
        res.put("displayName", user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername());
        res.put("redirectUrl", "/home");
        res.put("message", "Đăng nhập bằng Email thành công!");
        return res;
    }

    /** Đăng nhập nhanh đa nền tảng: Google, Facebook, TikTok, WhatsApp, Zalo. */
    @PostMapping("/social-login")
    @ResponseBody
    public Map<String, Object> socialLogin(@RequestParam String provider,
                                           @RequestParam String identifier,
                                           @RequestParam(required = false) String displayName,
                                           HttpServletRequest request) {
        Map<String, Object> res = new LinkedHashMap<>();
        String prov = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "";
        String ident = identifier != null ? identifier.trim() : "";

        if (!SUPPORTED_PROVIDERS.contains(prov)) {
            res.put("ok", false);
            res.put("message", "Phương thức đăng nhập không được hỗ trợ.");
            return res;
        }
        if (ident.isEmpty()) {
            res.put("ok", false);
            res.put("message", "Vui lòng nhập thông tin tài khoản để tiếp tục.");
            return res;
        }
        if (userRepository == null) {
            res.put("ok", false);
            res.put("message", "Hệ thống đăng nhập mạng xã hội tạm thời không khả dụng.");
            return res;
        }

        User user = null;
        boolean isNew = false;

        if ("WHATSAPP".equals(prov) || "ZALO".equals(prov)) {
            String digits = ident.replaceAll("[^0-9+]", "");
            if (digits.replace("+", "").length() < 9 || digits.replace("+", "").length() > 15) {
                res.put("ok", false);
                res.put("message", "Vui lòng nhập số điện thoại " + providerLabel(prov) + " hợp lệ (9–15 chữ số).");
                return res;
            }
            user = userRepository.findByPhone(digits).orElse(null);
            if (user == null) {
                String prefix = "WHATSAPP".equals(prov) ? "wa_" : "zalo_";
                String cleanDigits = digits.replace("+", "");
                String synthEmail = prefix + cleanDigits + "@social.flarehub.vn";
                user = userRepository.findByEmail(synthEmail).orElse(null);
                if (user == null) {
                    String name = (displayName != null && !displayName.trim().isEmpty())
                            ? displayName.trim() : (providerLabel(prov) + " User " + cleanDigits.substring(Math.max(0, cleanDigits.length() - 4)));
                    user = createSocialOrEmailCustomer(prefix + cleanDigits, synthEmail, name, digits, false, true);
                    isNew = true;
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
            String email = EMAIL_PATTERN.matcher(ident).matches()
                    ? ident.toLowerCase(Locale.ROOT)
                    : ("tt_" + slug + "@tiktok.flarehub.vn");
            user = userRepository.findByEmail(email).orElse(null);
            if (user == null) {
                String name = (displayName != null && !displayName.trim().isEmpty())
                        ? displayName.trim() : ("TikTok @" + handle);
                user = createSocialOrEmailCustomer("tt_" + slug, email, name, null, true, false);
                isNew = true;
            }
        } else {
            // GOOGLE hoặc FACEBOOK
            String cleanEmail = EMAIL_PATTERN.matcher(ident).matches()
                    ? ident.toLowerCase(Locale.ROOT)
                    : (slugify(ident) + ("GOOGLE".equals(prov) ? "@gmail.com" : "@facebook.flarehub.vn"));
            if (!EMAIL_PATTERN.matcher(cleanEmail).matches()) {
                res.put("ok", false);
                res.put("message", "Vui lòng nhập Email tài khoản " + providerLabel(prov) + " hợp lệ.");
                return res;
            }
            user = userRepository.findByEmail(cleanEmail).orElse(null);
            if (user == null) {
                String prefix = "GOOGLE".equals(prov) ? "gg_" : "fb_";
                String base = cleanEmail.substring(0, cleanEmail.indexOf('@'));
                String name = (displayName != null && !displayName.trim().isEmpty())
                        ? displayName.trim() : beautifyName(base);
                user = createSocialOrEmailCustomer(prefix + slugify(base), cleanEmail, name, null, true, false);
                isNew = true;
            }
        }

        if (user.isCurrentlyLocked()) {
            res.put("ok", false);
            res.put("message", "Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ quản trị viên.");
            return res;
        }

        authenticateUserInSession(user, request);

        res.put("ok", true);
        res.put("provider", prov);
        res.put("isNewAccount", isNew);
        res.put("displayName", user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername());
        res.put("redirectUrl", "/home");
        res.put("message", "Đăng nhập bằng " + providerLabel(prov) + " thành công!");
        return res;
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
        session.removeAttribute(SESSION_OTP_EMAIL);
        session.removeAttribute(SESSION_OTP_EXPIRY);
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
            case "GOOGLE" -> "Google";
            case "FACEBOOK" -> "Facebook";
            case "TIKTOK" -> "TikTok";
            case "WHATSAPP" -> "WhatsApp";
            case "ZALO" -> "Zalo";
            default -> prov;
        };
    }
}
