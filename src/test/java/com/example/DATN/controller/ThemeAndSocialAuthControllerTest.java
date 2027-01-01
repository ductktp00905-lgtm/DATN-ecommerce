package com.example.DATN.controller;

import com.example.DATN.controller.admin.AdminThemeController;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.AccountVerificationService;
import com.example.DATN.service.RealOtpDeliveryService;
import com.example.DATN.service.UserService;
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

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ThemeAndSocialAuthControllerTest {

    @Mock private StoreSettingRepository storeSettingRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserService userService;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    private AuthController buildRealAuthController(BCryptPasswordEncoder encoder,
                                                   boolean smtpConfigured,
                                                   boolean smsConfigured,
                                                   AtomicReference<String> capturedEmailBody,
                                                   AtomicReference<String> capturedSmsText) {
        AccountVerificationService verifier = new AccountVerificationService();
        verifier.setDnsMxResolver(domain -> "gmail.com".equals(domain) || "facebook.com".equals(domain) || "company.vn".equals(domain));

        RealOtpDeliveryService delivery = new RealOtpDeliveryService();
        if (smtpConfigured) {
            ReflectionTestUtils.setField(delivery, "propSmtpUsername", "flarehub.otp@gmail.com");
            ReflectionTestUtils.setField(delivery, "propSmtpPassword", "abcd1234efgh5678");
            delivery.setMailTransport((cfg, to, subject, html) -> {
                if (capturedEmailBody != null) capturedEmailBody.set(subject + "\n" + html);
            });
        }
        if (smsConfigured) {
            ReflectionTestUtils.setField(delivery, "propSmsProvider", "TWILIO_SMS");
            ReflectionTestUtils.setField(delivery, "propSmsApiKey", "AC_TEST_SID");
            ReflectionTestUtils.setField(delivery, "propSmsApiSecret", "TEST_TOKEN");
            ReflectionTestUtils.setField(delivery, "propSmsSender", "+15005550006");
            delivery.setSmsTransport((cfg, toPhone, text) -> {
                if (capturedSmsText != null) capturedSmsText.set(toPhone + "::" + text);
            });
        }

        AuthController ctrl = new AuthController();
        ReflectionTestUtils.setField(ctrl, "userService", userService);
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);
        ReflectionTestUtils.setField(ctrl, "passwordEncoder", encoder);
        ReflectionTestUtils.setField(ctrl, "accountVerificationService", verifier);
        ReflectionTestUtils.setField(ctrl, "realOtpDeliveryService", delivery);
        return ctrl;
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

        RedirectAttributesModelMap ra2 = new RedirectAttributesModelMap();
        ctrl.resetGlobalTheme(ra2);
        assertEquals("default", setting.getSiteTheme());
        assertEquals("light", setting.getSiteThemeMode());
        assertEquals("", setting.getSiteThemeBanner());
    }

    @Test
    void registration_requiresRealEmailOtpBeforeSavingUserThenPasswordLoginSkipsOtp() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AtomicReference<String> mailOut = new AtomicReference<>();
        AuthController ctrl = buildRealAuthController(encoder, true, false, mailOut, null);

        // Chặn tạo tài khoản trực tiếp không qua OTP
        assertEquals("redirect:/auth/register?otpRequired=true", ctrl.blockDirectRegisterWithoutOtp());

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // 1) Mật khẩu nhập lại không khớp -> từ chối
        Map<String, Object> mismatch = ctrl.sendRegisterOtp("nguyenvanan", "Pass1234!", "KhacPass!", "nguyenvanan@gmail.com",
                "Nguyễn Văn An", "0988123456", "125 Cầu Giấy, Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, mismatch.get("ok"));

        // 2) Tên miền Email không tồn tại (DNS MX fail) -> từ chối
        Map<String, Object> badDomain = ctrl.sendRegisterOtp("nguyenvanan", "Pass1234!", "Pass1234!", "an@khongtontai999.vn",
                "Nguyễn Văn An", "0988123456", "125 Cầu Giấy, Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, badDomain.get("ok"));

        // 3) SĐT ảo -> từ chối
        Map<String, Object> badPhone = ctrl.sendRegisterOtp("nguyenvanan", "Pass1234!", "Pass1234!", "nguyenvanan@gmail.com",
                "Nguyễn Văn An", "0999999999", "125 Cầu Giấy, Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, badPhone.get("ok"));

        // 4) Thông tin hợp lệ -> gửi Email OTP thật, CHƯA lưu vào DB, KHÔNG trả demoOtp ra JSON!
        when(userRepository.existsByUsername("nguyenvanan")).thenReturn(false);
        when(userRepository.existsByEmail("nguyenvanan@gmail.com")).thenReturn(false);
        when(userRepository.findByPhone("0988123456")).thenReturn(Optional.empty());

        Map<String, Object> sent = ctrl.sendRegisterOtp("nguyenvanan", "Pass1234!", "Pass1234!", "nguyenvanan@gmail.com",
                "Nguyễn Văn An", "0988123456", "125 Cầu Giấy, Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.TRUE, sent.get("ok"));
        assertFalse(sent.containsKey("demoOtp"), "TUYỆT ĐỐI không được trả mã OTP về trình duyệt!");
        verify(userService, never()).register(any(), any(), any(), any(), any(), any());

        String regOtp = String.valueOf(session.getAttribute(AuthController.SESSION_REG_OTP_CODE));
        assertEquals(6, regOtp.length());
        assertTrue(mailOut.get().contains(regOtp));

        // Gửi lại ngay lập tức bị chặn cooldown 60 giây
        assertEquals(Boolean.FALSE, ctrl.resendRegisterOtp(req, session).get("ok"));

        // Sai mã OTP -> từ chối, vẫn chưa tạo user
        String wrong = "000000".equals(regOtp) ? "111111" : "000000";
        assertEquals(Boolean.FALSE, ctrl.verifyRegisterOtp(wrong, req, session).get("ok"));
        verify(userService, never()).register(any(), any(), any(), any(), any(), any());

        // 5) Nhập đúng mã OTP -> CHÍNH THỨC lưu tài khoản đã xác thực & tự động đăng nhập vào /home!
        User created = new User();
        created.setUserID(101);
        created.setUsername("nguyenvanan");
        created.setPassword(encoder.encode("Pass1234!"));
        created.setEmail("nguyenvanan@gmail.com");
        created.setPhone("0988123456");
        created.setFullName("Nguyễn Văn An");
        created.setRole("CUSTOMER");
        created.setIsActive(true);
        created.setRequireFirstLoginOtp(false);

        when(userService.register("nguyenvanan", "Pass1234!", "nguyenvanan@gmail.com",
                "Nguyễn Văn An", "0988123456", "125 Cầu Giấy, Hà Nội")).thenReturn(created);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> verified = ctrl.verifyRegisterOtp(regOtp, req, session);
        assertEquals(Boolean.TRUE, verified.get("ok"));
        assertEquals("/home", verified.get("redirectUrl"));
        assertEquals(Boolean.TRUE, created.getEmailVerified());
        assertEquals(Boolean.FALSE, created.getRequireFirstLoginOtp());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertNull(session.getAttribute(AuthController.SESSION_REG_OTP_CODE));

        // 6) Lần sau đăng nhập bằng Tài khoản & Mật khẩu truyền thống -> vào thẳng KHÔNG CẦN OTP NỮA!
        SecurityContextHolder.clearContext();
        MockHttpSession loginSession = new MockHttpSession();
        req.setSession(loginSession);
        when(userRepository.findByUsername("nguyenvanan")).thenReturn(Optional.of(created));

        Map<String, Object> directLogin = ctrl.sendPasswordLoginOtp("nguyenvanan", "Pass1234!", "AUTO", req, loginSession);
        assertEquals(Boolean.TRUE, directLogin.get("ok"));
        assertEquals(Boolean.FALSE, directLogin.get("requireOtp"));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void existingAdminAndVerifiedCustomer_passwordLoginGoesDirectlyWithoutOtp() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AuthController ctrl = buildRealAuthController(encoder, false, false, null, null);

        User admin = new User();
        admin.setUserID(1);
        admin.setUsername("admin");
        admin.setPassword(encoder.encode("admin123"));
        admin.setEmail("admin@flarehub.local");
        admin.setRole("ADMIN");
        admin.setIsActive(true);
        admin.setRequireFirstLoginOtp(false);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        assertEquals(Boolean.FALSE, ctrl.sendPasswordLoginOtp("admin", "wrong", "AUTO", req, session).get("ok"));
        Map<String, Object> ok = ctrl.sendPasswordLoginOtp("admin", "admin123", "AUTO", req, session);
        assertEquals(Boolean.TRUE, ok.get("ok"));
        assertEquals(Boolean.FALSE, ok.get("requireOtp"));
        assertEquals("/home", ok.get("redirectUrl"));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    }

    @Test
    void quickPlatformLogin_alwaysRequiresRealOtpAfterCheckingAccountAndPassword() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AtomicReference<String> mailOut = new AtomicReference<>();
        AtomicReference<String> smsOut = new AtomicReference<>();
        AuthController ctrl = buildRealAuthController(encoder, true, true, mailOut, smsOut);

        assertEquals(Boolean.FALSE, ctrl.blockDirectSocialLoginWithoutOtp().get("ok"));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // Chặn tên miền giả, SĐT ảo & tài khoản chưa tồn tại trong DB
        assertEquals(Boolean.FALSE, ctrl.checkAccountExists("GOOGLE", "abc@khongtontai9999.vn").get("ok"));
        assertEquals(Boolean.FALSE, ctrl.checkAccountExists("WHATSAPP", "0999999999").get("ok"));

        when(userRepository.findByEmail("nguoila@gmail.com")).thenReturn(Optional.empty());
        Map<String, Object> missing = ctrl.sendSocialLoginOtp("GOOGLE", "nguoila@gmail.com", "Pass123", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, missing.get("ok"));
        assertEquals(Boolean.TRUE, missing.get("accountNotFound"));

        // Tài khoản ĐÃ xác thực (requireFirstLoginOtp=false) nhưng chọn Đăng nhập nhanh qua Google / WhatsApp -> LUÔN bắt OTP!
        User verifiedUser = new User();
        verifiedUser.setUserID(55);
        verifiedUser.setUsername("minhanh");
        verifiedUser.setPassword(encoder.encode("RealPass#2026"));
        verifiedUser.setEmail("minhanh@gmail.com");
        verifiedUser.setPhone("0988123456");
        verifiedUser.setFullName("Nguyễn Minh Anh");
        verifiedUser.setRole("CUSTOMER");
        verifiedUser.setIsActive(true);
        verifiedUser.setEmailVerified(true);
        verifiedUser.setRequireFirstLoginOtp(false);

        when(userRepository.findByEmail("minhanh@gmail.com")).thenReturn(Optional.of(verifiedUser));
        when(userRepository.findByPhone("0988123456")).thenReturn(Optional.of(verifiedUser));
        when(userRepository.findById(55)).thenReturn(Optional.of(verifiedUser));
        lenient().when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        // Bắt buộc nhập đúng mật khẩu
        assertEquals(Boolean.FALSE, ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "", "EMAIL", req, session).get("ok"));
        assertEquals(Boolean.FALSE, ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "WrongPass", "EMAIL", req, session).get("ok"));

        // Google -> gửi Email OTP thật, KHÔNG trả demoOtp
        Map<String, Object> ggSent = ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "RealPass#2026", "EMAIL", req, session);
        assertEquals(Boolean.TRUE, ggSent.get("ok"));
        assertEquals(Boolean.TRUE, ggSent.get("requireOtp"));
        assertFalse(ggSent.containsKey("demoOtp"));

        session.setAttribute(AuthController.SESSION_OTP_LAST_SENT, LocalDateTime.now().minusSeconds(65));
        Map<String, Object> ggResent = ctrl.resendPendingOtp(req, session);
        assertEquals(Boolean.TRUE, ggResent.get("ok"));
        String ggOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(mailOut.get().contains(ggOtp));
        assertEquals(Boolean.TRUE, ctrl.verifyUniversalLoginOtp(ggOtp, req, session).get("ok"));

        // WhatsApp -> gửi SMS OTP thật & xác thực thành công
        SecurityContextHolder.clearContext();
        Map<String, Object> waSent = ctrl.sendSocialLoginOtp("WHATSAPP", "0988123456", "RealPass#2026", "SMS", req, session);
        assertEquals(Boolean.TRUE, waSent.get("ok"));
        assertEquals(Boolean.TRUE, waSent.get("requireOtp"));
        assertEquals("SMS", waSent.get("deliveryChannel"));
        String waOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(smsOut.get().contains("0988123456") && smsOut.get().contains(waOtp));
        assertEquals(Boolean.TRUE, ctrl.verifyUniversalLoginOtp(waOtp, req, session).get("ok"));
    }

    @Test
    void unconfiguredSmtp_blocksRegistrationAndQuickPlatformOtpInsteadOfShowingFakeCode() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AuthController ctrl = buildRealAuthController(encoder, false, false, null, null);

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // Chưa cấu hình Gmail SMTP -> Đăng ký mới báo lỗi rõ ràng, KHÔNG hiện mã giả & KHÔNG lưu tài khoản rác
        when(userRepository.existsByUsername("testuser")).thenReturn(false);
        when(userRepository.existsByEmail("testuser@gmail.com")).thenReturn(false);
        when(userRepository.findByPhone("0988123456")).thenReturn(Optional.empty());
        Map<String, Object> regFail = ctrl.sendRegisterOtp("testuser", "Pass1234!", "Pass1234!", "testuser@gmail.com",
                "Test", "0988123456", "Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, regFail.get("ok"));
        assertEquals(Boolean.TRUE, regFail.get("gatewayNotConfigured"));
        assertFalse(regFail.containsKey("demoOtp"));
        verify(userService, never()).register(any(), any(), any(), any(), any(), any());
    }
}
