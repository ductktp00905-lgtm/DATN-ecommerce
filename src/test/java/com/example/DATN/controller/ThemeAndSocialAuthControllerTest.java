package com.example.DATN.controller;

import com.example.DATN.controller.admin.AdminThemeController;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ThemeAndSocialAuthControllerTest {

    @Mock private StoreSettingRepository storeSettingRepository;
    @Mock private UserRepository userRepository;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminThemeController_savesHolidayThemeAndExposesGlobalApi() {
        StoreSetting setting = new StoreSetting();
        when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(setting));
        when(storeSettingRepository.save(any(StoreSetting.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminThemeController ctrl = new AdminThemeController();
        ReflectionTestUtils.setField(ctrl, "storeSettingRepository", storeSettingRepository);

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = ctrl.saveGlobalTheme("tet2027", "dark", "Chúc Mừng Năm Mới 2027!", "#B91C1C", "#FBBF24", "tet", ra);
        assertEquals("redirect:/admin/themes", view);
        assertTrue(ra.getFlashAttributes().containsKey("successMessage"));
        assertEquals("tet2027", setting.getSiteTheme());
        assertEquals("dark", setting.getSiteThemeMode());
        assertEquals("Chúc Mừng Năm Mới 2027!", setting.getSiteThemeBanner());

        Map<String, Object> global = ctrl.getGlobalTheme();
        assertEquals("tet2027", global.get("theme"));
        assertEquals("dark", global.get("mode"));
        assertEquals("Chúc Mừng Năm Mới 2027!", global.get("banner"));

        // Reset về mặc định
        RedirectAttributesModelMap ra2 = new RedirectAttributesModelMap();
        ctrl.resetGlobalTheme(ra2);
        assertEquals("default", setting.getSiteTheme());
        assertEquals("light", setting.getSiteThemeMode());
        assertEquals("", setting.getSiteThemeBanner());
    }

    @Test
    void passwordLogin_blocksDirectBypassAndRequiresOtpVerification() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AuthController ctrl = new AuthController();
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);
        ReflectionTestUtils.setField(ctrl, "passwordEncoder", encoder);

        // Chặn tuyệt đối POST /auth/login trực tiếp không qua OTP
        assertEquals("redirect:/auth/login?otpRequired=true", ctrl.blockDirectPasswordLoginWithoutOtp());

        User admin = new User();
        admin.setUserID(1);
        admin.setUsername("admin");
        admin.setPassword(encoder.encode("secret123"));
        admin.setPhone("0988111222");
        admin.setEmail("admin@flarehub.vn");
        admin.setFullName("Quản trị viên");
        admin.setRole("ADMIN");
        admin.setIsActive(true);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userRepository.findById(1)).thenReturn(Optional.of(admin));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // Sai mật khẩu -> từ chối, không phát OTP
        Map<String, Object> badPass = ctrl.sendPasswordLoginOtp("admin", "wrong-pass", session);
        assertEquals(Boolean.FALSE, badPass.get("ok"));
        assertNull(session.getAttribute(AuthController.SESSION_OTP_CODE));

        // Đúng mật khẩu -> phát OTP 6 số về SĐT đăng ký (chưa đăng nhập ngay!)
        Map<String, Object> sent = ctrl.sendPasswordLoginOtp("admin", "secret123", session);
        assertEquals(Boolean.TRUE, sent.get("ok"));
        assertEquals("PASSWORD", sent.get("provider"));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        String otp = String.valueOf(sent.get("demoOtp"));
        assertEquals(6, otp.length());

        // Nhập sai OTP -> từ chối & còn 4 lần thử
        String wrongCode = "000000".equals(otp) ? "111111" : "000000";
        Map<String, Object> wrongOtp = ctrl.verifyUniversalLoginOtp(wrongCode, req, session);
        assertEquals(Boolean.FALSE, wrongOtp.get("ok"));
        assertTrue(String.valueOf(wrongOtp.get("message")).contains("4"));
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        // Nhập đúng OTP -> xác thực thành công vào SecurityContext + HttpSession
        Map<String, Object> ok = ctrl.verifyUniversalLoginOtp(otp, req, session);
        assertEquals(Boolean.TRUE, ok.get("ok"));
        assertEquals("PASSWORD", ok.get("provider"));
        assertEquals("/home", ok.get("redirectUrl"));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        assertNull(session.getAttribute(AuthController.SESSION_OTP_CODE));
    }

    @Test
    void emailOtpLogin_sendsVerifiesAndEnforcesMaxAttempts() {
        AuthController ctrl = new AuthController();
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);
        ReflectionTestUtils.setField(ctrl, "passwordEncoder", new BCryptPasswordEncoder());

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // Email sai định dạng -> từ chối
        Map<String, Object> bad = ctrl.sendEmailLoginOtp("not-an-email", session);
        assertEquals(Boolean.FALSE, bad.get("ok"));

        // Gửi OTP hợp lệ
        Map<String, Object> sent = ctrl.sendEmailLoginOtp("khach.otp@gmail.com", session);
        assertEquals(Boolean.TRUE, sent.get("ok"));
        String otp = String.valueOf(sent.get("demoOtp"));
        assertEquals(6, otp.length());

        // Nhập sai 5 lần liên tiếp -> hủy phiên OTP bắt gửi lại
        String badCode = "000000".equals(otp) ? "999999" : "000000";
        for (int i = 0; i < AuthController.MAX_OTP_ATTEMPTS; i++) {
            Map<String, Object> wrong = ctrl.verifyEmailLoginOtp("khach.otp@gmail.com", badCode, null, req, session);
            assertEquals(Boolean.FALSE, wrong.get("ok"));
        }
        assertNull(session.getAttribute(AuthController.SESSION_OTP_CODE));

        // Gửi mã mới và xác thực thành công
        Map<String, Object> resent = ctrl.sendEmailLoginOtp("khach.otp@gmail.com", session);
        assertEquals(Boolean.TRUE, resent.get("ok"));
        String freshOtp = String.valueOf(resent.get("demoOtp"));

        when(userRepository.findByEmail("khach.otp@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUserID(77);
            return u;
        });

        Map<String, Object> verified = ctrl.verifyEmailLoginOtp("khach.otp@gmail.com", freshOtp, "Nguyễn An", req, session);
        assertEquals(Boolean.TRUE, verified.get("ok"));
        assertEquals(Boolean.TRUE, verified.get("isNewAccount"));
        assertEquals("/home", verified.get("redirectUrl"));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    }

    @Test
    void socialLogin_blocksDirectBypassAndRequiresOtpForAllProviders() {
        AuthController ctrl = new AuthController();
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);
        ReflectionTestUtils.setField(ctrl, "passwordEncoder", new BCryptPasswordEncoder());

        // Chặn tuyệt đối endpoint /auth/social-login bỏ qua OTP
        Map<String, Object> blockedDirect = ctrl.blockDirectSocialLoginWithoutOtp();
        assertEquals(Boolean.FALSE, blockedDirect.get("ok"));
        assertEquals(Boolean.TRUE, blockedDirect.get("requireOtp"));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        lenient().when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        lenient().when(userRepository.findByPhone(anyString())).thenReturn(Optional.empty());
        lenient().when(userRepository.existsByUsername(anyString())).thenReturn(false);
        lenient().when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUserID(88);
            return u;
        });

        // 1) Google qua Thiết bị đã đăng nhập (Google Prompt) + Gửi lại mã OTP + Xác thực OTP
        Map<String, Object> ggSend = ctrl.sendSocialLoginOtp("GOOGLE", "demo.gg@gmail.com", "Khách Google", "DEVICE", null, session);
        assertEquals(Boolean.TRUE, ggSend.get("ok"));
        assertTrue(String.valueOf(ggSend.get("senderTitle")).contains("Google"));
        Map<String, Object> ggResend = ctrl.resendPendingOtp(session);
        assertEquals(Boolean.TRUE, ggResend.get("ok"));
        Map<String, Object> ggOk = ctrl.verifyUniversalLoginOtp(String.valueOf(ggResend.get("demoOtp")), req, session);
        assertEquals(Boolean.TRUE, ggOk.get("ok"));
        assertEquals("GOOGLE", ggOk.get("provider"));

        // 2) TikTok chọn nhận OTP qua SMS Điện thoại
        Map<String, Object> ttSend = ctrl.sendSocialLoginOtp("TIKTOK", "@minhanh_tech", "Minh Anh", "PHONE", "0912345678", session);
        assertEquals(Boolean.TRUE, ttSend.get("ok"));
        assertTrue(String.valueOf(ttSend.get("senderTitle")).contains("SMS"));
        Map<String, Object> ttOk = ctrl.verifyUniversalLoginOtp(String.valueOf(ttSend.get("demoOtp")), req, session);
        assertEquals(Boolean.TRUE, ttOk.get("ok"));
        assertEquals("TIKTOK", ttOk.get("provider"));

        // 3) WhatsApp nhận OTP trên ứng dụng WhatsApp
        Map<String, Object> waSend = ctrl.sendSocialLoginOtp("WHATSAPP", "0988123456", "Gia Huy", "DEVICE", null, session);
        assertEquals(Boolean.TRUE, waSend.get("ok"));
        assertTrue(String.valueOf(waSend.get("senderTitle")).contains("WhatsApp"));
        Map<String, Object> waOk = ctrl.verifyUniversalLoginOtp(String.valueOf(waSend.get("demoOtp")), req, session);
        assertEquals(Boolean.TRUE, waOk.get("ok"));
        assertEquals("WHATSAPP", waOk.get("provider"));

        // 4) Zalo nhận OTP qua Zalo ZNS
        Map<String, Object> zaloSend = ctrl.sendSocialLoginOtp("ZALO", "0909888777", "Khánh Linh", "DEVICE", null, session);
        assertEquals(Boolean.TRUE, zaloSend.get("ok"));
        assertTrue(String.valueOf(zaloSend.get("senderTitle")).contains("Zalo"));
        Map<String, Object> zaloOk = ctrl.verifyUniversalLoginOtp(String.valueOf(zaloSend.get("demoOtp")), req, session);
        assertEquals(Boolean.TRUE, zaloOk.get("ok"));
        assertEquals("ZALO", zaloOk.get("provider"));

        // 5) Tài khoản Facebook bị khóa -> chặn ngay từ bước gửi OTP
        User locked = new User();
        locked.setUserID(99);
        locked.setUsername("fb_locked");
        locked.setEmail("locked@facebook.com");
        locked.setIsActive(false);
        when(userRepository.findByEmail("locked@facebook.com")).thenReturn(Optional.of(locked));

        Map<String, Object> fbLocked = ctrl.sendSocialLoginOtp("FACEBOOK", "locked@facebook.com", null, "DEVICE", null, session);
        assertEquals(Boolean.FALSE, fbLocked.get("ok"));
        assertNull(session.getAttribute(AuthController.SESSION_OTP_CODE));
    }
}
