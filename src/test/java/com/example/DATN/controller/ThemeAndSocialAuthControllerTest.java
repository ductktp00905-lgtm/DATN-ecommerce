package com.example.DATN.controller;

import com.example.DATN.controller.admin.AdminThemeController;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.AccountVerificationService;
import com.example.DATN.service.RealOtpDeliveryService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ThemeAndSocialAuthControllerTest {

    @Mock private StoreSettingRepository storeSettingRepository;
    @Mock private UserRepository userRepository;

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
    void existingAdminAndVerifiedCustomer_loginDirectlyWithoutOtp() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        // Ngay cả khi chưa cấu hình SMTP, Admin & tài khoản có sẵn vẫn đăng nhập thẳng sau khi khớp mật khẩu!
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

        // Sai mật khẩu vẫn bị từ chối
        Map<String, Object> bad = ctrl.sendPasswordLoginOtp("admin", "wrong", "AUTO", req, session);
        assertEquals(Boolean.FALSE, bad.get("ok"));
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        // Đúng mật khẩu -> vào thẳng không cần OTP!
        Map<String, Object> ok = ctrl.sendPasswordLoginOtp("admin", "admin123", "AUTO", req, session);
        assertEquals(Boolean.TRUE, ok.get("ok"));
        assertEquals(Boolean.FALSE, ok.get("requireOtp"));
        assertEquals("/home", ok.get("redirectUrl"));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    }

    @Test
    void newlyRegisteredAccount_requiresRealEmailOtpOnceThenLogsInDirectlyNextTime() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AtomicReference<String> mailOut = new AtomicReference<>();
        AuthController ctrl = buildRealAuthController(encoder, true, false, mailOut, null);

        assertEquals("redirect:/auth/login?otpRequired=true", ctrl.blockDirectPasswordLoginWithoutOtp());

        // Tài khoản MỚI TẠO -> requireFirstLoginOtp = true
        User newUser = new User();
        newUser.setUserID(10);
        newUser.setUsername("khachmoi");
        newUser.setPassword(encoder.encode("MatKhauThat@123"));
        newUser.setPhone("0912673648");
        newUser.setEmail("khachmoi@gmail.com");
        newUser.setFullName("Khách Mới");
        newUser.setRole("CUSTOMER");
        newUser.setIsActive(true);
        newUser.setRequireFirstLoginOtp(true);

        when(userRepository.findByUsername("khachmoi")).thenReturn(Optional.of(newUser));
        when(userRepository.findById(10)).thenReturn(Optional.of(newUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // 1) Lần đầu đăng nhập -> BẮT BUỘC gửi Email OTP thật, KHÔNG trả demoOtp ra JSON!
        Map<String, Object> sent = ctrl.sendPasswordLoginOtp("khachmoi", "MatKhauThat@123", "EMAIL", req, session);
        assertEquals(Boolean.TRUE, sent.get("ok"));
        assertEquals(Boolean.TRUE, sent.get("requireOtp"));
        assertFalse(sent.containsKey("demoOtp"), "TUYỆT ĐỐI không được trả mã OTP về JSON trình duyệt!");
        assertEquals("EMAIL", sent.get("deliveryChannel"));

        String serverOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertEquals(6, serverOtp.length());
        assertTrue(mailOut.get().contains(serverOtp));
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        // 2) Nhập sai OTP -> báo còn 4 lần thử & gửi lại quá nhanh bị chặn cooldown 60s
        String wrongCode = "000000".equals(serverOtp) ? "111111" : "000000";
        Map<String, Object> wrongOtp = ctrl.verifyUniversalLoginOtp(wrongCode, req, session);
        assertEquals(Boolean.FALSE, wrongOtp.get("ok"));
        assertTrue(String.valueOf(wrongOtp.get("message")).contains("4"));
        assertEquals(Boolean.FALSE, ctrl.resendPendingOtp(req, session).get("ok"));

        // 3) Nhập đúng OTP -> đăng nhập thành công & tắt cờ requireFirstLoginOtp
        Map<String, Object> ok = ctrl.verifyUniversalLoginOtp(serverOtp, req, session);
        assertEquals(Boolean.TRUE, ok.get("ok"));
        assertEquals(Boolean.TRUE, newUser.getEmailVerified());
        assertEquals(Boolean.FALSE, newUser.getRequireFirstLoginOtp());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());

        // 4) Đăng nhập LẦN THỨ 2 -> vào thẳng luôn, KHÔNG cần OTP nữa!
        SecurityContextHolder.clearContext();
        MockHttpSession session2 = new MockHttpSession();
        req.setSession(session2);
        Map<String, Object> secondLogin = ctrl.sendPasswordLoginOtp("khachmoi", "MatKhauThat@123", "AUTO", req, session2);
        assertEquals(Boolean.TRUE, secondLogin.get("ok"));
        assertEquals(Boolean.FALSE, secondLogin.get("requireOtp"));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void socialAndEmailLogin_rejectFakeDomainsNonExistentAndMissingPasswordAndRequireOtpOnlyForNewAccounts() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AtomicReference<String> mailOut = new AtomicReference<>();
        AtomicReference<String> smsOut = new AtomicReference<>();
        AuthController ctrl = buildRealAuthController(encoder, true, true, mailOut, smsOut);

        Map<String, Object> blockedDirect = ctrl.blockDirectSocialLoginWithoutOtp();
        assertEquals(Boolean.FALSE, blockedDirect.get("ok"));
        assertEquals(Boolean.TRUE, blockedDirect.get("requireOtp"));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // 1) Tên miền Email không tồn tại trên DNS MX -> từ chối
        Map<String, Object> fakeDomain = ctrl.checkAccountExists("GOOGLE", "abc@khongtontai9999.vn");
        assertEquals(Boolean.FALSE, fakeDomain.get("ok"));
        assertTrue(String.valueOf(fakeDomain.get("message")).contains("DNS MX"));

        // 2) SĐT ảo -> từ chối
        assertEquals(Boolean.FALSE, ctrl.checkAccountExists("WHATSAPP", "0999999999").get("ok"));

        // 3) Tài khoản chưa tồn tại trong DB -> từ chối (không tự tạo nick ảo)
        when(userRepository.findByEmail("nguoila@gmail.com")).thenReturn(Optional.empty());
        Map<String, Object> missingUser = ctrl.sendSocialLoginOtp("GOOGLE", "nguoila@gmail.com", "AnyPass123", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, missingUser.get("ok"));
        assertEquals(Boolean.TRUE, missingUser.get("accountNotFound"));
        verify(userRepository, never()).save(any(User.class));

        // 4) Tài khoản mới (requireFirstLoginOtp = true) đăng nhập Google -> bắt buộc mật khẩu + OTP thật
        User newGoogleUser = new User();
        newGoogleUser.setUserID(55);
        newGoogleUser.setUsername("minhanh");
        newGoogleUser.setPassword(encoder.encode("RealPass#2026"));
        newGoogleUser.setEmail("minhanh@gmail.com");
        newGoogleUser.setPhone("0988123456");
        newGoogleUser.setFullName("Nguyễn Minh Anh");
        newGoogleUser.setRole("CUSTOMER");
        newGoogleUser.setIsActive(true);
        newGoogleUser.setRequireFirstLoginOtp(true);

        when(userRepository.findByEmail("minhanh@gmail.com")).thenReturn(Optional.of(newGoogleUser));
        when(userRepository.findByPhone("0988123456")).thenReturn(Optional.of(newGoogleUser));
        when(userRepository.findById(55)).thenReturn(Optional.of(newGoogleUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(Boolean.FALSE, ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "", "EMAIL", req, session).get("ok"));
        assertEquals(Boolean.FALSE, ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "WrongPass", "EMAIL", req, session).get("ok"));

        Map<String, Object> ggSent = ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "RealPass#2026", "EMAIL", req, session);
        assertEquals(Boolean.TRUE, ggSent.get("ok"));
        assertEquals(Boolean.TRUE, ggSent.get("requireOtp"));
        assertFalse(ggSent.containsKey("demoOtp"));

        // Đã qua 65s -> gửi lại mã mới & xác thực thành công
        session.setAttribute(AuthController.SESSION_OTP_LAST_SENT, LocalDateTime.now().minusSeconds(65));
        Map<String, Object> ggResent = ctrl.resendPendingOtp(req, session);
        assertEquals(Boolean.TRUE, ggResent.get("ok"));
        String ggFreshOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        Map<String, Object> ggVerified = ctrl.verifyUniversalLoginOtp(ggFreshOtp, req, session);
        assertEquals(Boolean.TRUE, ggVerified.get("ok"));
        assertEquals(Boolean.FALSE, newGoogleUser.getRequireFirstLoginOtp());

        // 5) Lần sau đăng nhập WhatsApp bằng đúng tài khoản đã xác thực đó -> vào thẳng không cần OTP!
        SecurityContextHolder.clearContext();
        Map<String, Object> waDirect = ctrl.sendSocialLoginOtp("WHATSAPP", "0988123456", "RealPass#2026", "SMS", req, session);
        assertEquals(Boolean.TRUE, waDirect.get("ok"));
        assertEquals(Boolean.FALSE, waDirect.get("requireOtp"));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void unconfiguredSmtp_blocksNewCustomerAccountInsteadOfShowingFakeOtpOnScreen() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AuthController ctrl = buildRealAuthController(encoder, false, false, null, null);

        User newCustomer = new User();
        newCustomer.setUserID(70);
        newCustomer.setUsername("khachhang");
        newCustomer.setPassword(encoder.encode("Pass1234!"));
        newCustomer.setEmail("khachhang@gmail.com");
        newCustomer.setRole("CUSTOMER");
        newCustomer.setIsActive(true);
        newCustomer.setRequireFirstLoginOtp(true);
        when(userRepository.findByEmail("khachhang@gmail.com")).thenReturn(Optional.of(newCustomer));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        Map<String, Object> res = ctrl.sendEmailLoginOtp("khachhang@gmail.com", "Pass1234!", req, session);
        assertEquals(Boolean.FALSE, res.get("ok"));
        assertEquals(Boolean.TRUE, res.get("gatewayNotConfigured"));
        assertFalse(res.containsKey("demoOtp"));
        assertNull(session.getAttribute(AuthController.SESSION_OTP_CODE));
    }
}
