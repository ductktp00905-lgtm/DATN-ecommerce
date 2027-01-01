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
    void passwordLogin_sendsRealEmailOtpNeverExposesDemoOtpAndEnforcesAttempts() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AtomicReference<String> mailOut = new AtomicReference<>();
        AuthController ctrl = buildRealAuthController(encoder, true, false, mailOut, null);

        // Chặn tuyệt đối POST /auth/login trực tiếp không qua OTP
        assertEquals("redirect:/auth/login?otpRequired=true", ctrl.blockDirectPasswordLoginWithoutOtp());

        User realUser = new User();
        realUser.setUserID(10);
        realUser.setUsername("thephong");
        realUser.setPassword(encoder.encode("MatKhauThat@123"));
        realUser.setPhone("0912673648");
        realUser.setEmail("thephong@gmail.com");
        realUser.setFullName("Thế Phong");
        realUser.setRole("CUSTOMER");
        realUser.setIsActive(true);

        when(userRepository.findByUsername("thephong")).thenReturn(Optional.of(realUser));
        when(userRepository.findById(10)).thenReturn(Optional.of(realUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // 1) Sai mật khẩu -> từ chối, không gửi mail
        Map<String, Object> badPass = ctrl.sendPasswordLoginOtp("thephong", "sai-mat-khau", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, badPass.get("ok"));
        assertNull(mailOut.get());

        // 2) Đúng mật khẩu -> gửi Email OTP THẬT & TUYỆT ĐỐI KHÔNG trả demoOtp ra JSON!
        Map<String, Object> sent = ctrl.sendPasswordLoginOtp("thephong", "MatKhauThat@123", "EMAIL", req, session);
        assertEquals(Boolean.TRUE, sent.get("ok"));
        assertFalse(sent.containsKey("demoOtp"), "TUYỆT ĐỐI không được trả mã OTP về JSON trình duyệt!");
        assertEquals("EMAIL", sent.get("deliveryChannel"));
        assertNotNull(mailOut.get());

        String serverOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertEquals(6, serverOtp.length());
        assertTrue(mailOut.get().contains(serverOtp), "Email thật gửi đi phải chứa đúng mã OTP 6 chữ số");
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        // 3) Nhập sai OTP -> báo còn 4 lần thử
        String wrongCode = "000000".equals(serverOtp) ? "111111" : "000000";
        Map<String, Object> wrongOtp = ctrl.verifyUniversalLoginOtp(wrongCode, req, session);
        assertEquals(Boolean.FALSE, wrongOtp.get("ok"));
        assertTrue(String.valueOf(wrongOtp.get("message")).contains("4"));

        // 4) Gửi lại ngay lập tức -> chặn bằng cooldown 60 giây
        Map<String, Object> tooFast = ctrl.resendPendingOtp(req, session);
        assertEquals(Boolean.FALSE, tooFast.get("ok"));
        assertNotNull(tooFast.get("cooldownSeconds"));

        // 5) Nhập đúng OTP lấy từ Email -> đăng nhập thành công & đánh dấu emailVerified=true
        Map<String, Object> ok = ctrl.verifyUniversalLoginOtp(serverOtp, req, session);
        assertEquals(Boolean.TRUE, ok.get("ok"));
        assertEquals("/home", ok.get("redirectUrl"));
        assertEquals(Boolean.TRUE, realUser.getEmailVerified());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        assertNull(session.getAttribute(AuthController.SESSION_OTP_CODE));
    }

    @Test
    void socialAndEmailLogin_rejectNonExistentFakeDomainsMissingPasswordAndAllowVerifiedRealAccount() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AtomicReference<String> mailOut = new AtomicReference<>();
        AtomicReference<String> smsOut = new AtomicReference<>();
        AuthController ctrl = buildRealAuthController(encoder, true, true, mailOut, smsOut);

        // Chặn tuyệt đối endpoint /auth/social-login bỏ qua OTP
        Map<String, Object> blockedDirect = ctrl.blockDirectSocialLoginWithoutOtp();
        assertEquals(Boolean.FALSE, blockedDirect.get("ok"));
        assertEquals(Boolean.TRUE, blockedDirect.get("requireOtp"));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // 1) Nhập Email tên miền KHÔNG TỒN TẠI trên DNS MX -> từ chối ngay!
        Map<String, Object> fakeDomain = ctrl.checkAccountExists("GOOGLE", "abc@khongtontai9999.vn");
        assertEquals(Boolean.FALSE, fakeDomain.get("ok"));
        assertTrue(String.valueOf(fakeDomain.get("message")).contains("DNS MX"));

        // 2) Nhập SĐT ảo (0999999999) -> từ chối ngay!
        Map<String, Object> fakePhone = ctrl.checkAccountExists("WHATSAPP", "0999999999");
        assertEquals(Boolean.FALSE, fakePhone.get("ok"));

        // 3) Nhập Gmail hợp lệ nhưng KHÔNG TỒN TẠI tài khoản trong DB -> TỪ CHỐI (không tự tạo nick ảo!)
        when(userRepository.findByEmail("nguoila@gmail.com")).thenReturn(Optional.empty());
        Map<String, Object> missingUser = ctrl.sendSocialLoginOtp("GOOGLE", "nguoila@gmail.com", "AnyPass123", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, missingUser.get("ok"));
        assertEquals(Boolean.TRUE, missingUser.get("accountNotFound"));
        verify(userRepository, never()).save(any(User.class));

        // 4) Tài khoản thật có trong DB nhưng KHÔNG nhập mật khẩu / sai mật khẩu -> TỪ CHỐI!
        User realCustomer = new User();
        realCustomer.setUserID(55);
        realCustomer.setUsername("minhanh");
        realCustomer.setPassword(encoder.encode("RealPass#2026"));
        realCustomer.setEmail("minhanh@gmail.com");
        realCustomer.setPhone("0988123456");
        realCustomer.setFullName("Nguyễn Minh Anh");
        realCustomer.setRole("CUSTOMER");
        realCustomer.setIsActive(true);

        when(userRepository.findByEmail("minhanh@gmail.com")).thenReturn(Optional.of(realCustomer));
        when(userRepository.findByPhone("0988123456")).thenReturn(Optional.of(realCustomer));
        when(userRepository.findById(55)).thenReturn(Optional.of(realCustomer));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> noPass = ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, noPass.get("ok"));
        assertEquals(Boolean.TRUE, noPass.get("passwordRequired"));

        Map<String, Object> badPass = ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "WrongPass", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, badPass.get("ok"));

        // 5) Đúng tài khoản Google thật + Đúng mật khẩu -> Gửi Email OTP thật & xác thực thành công
        Map<String, Object> ggSent = ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "RealPass#2026", "EMAIL", req, session);
        assertEquals(Boolean.TRUE, ggSent.get("ok"));
        assertFalse(ggSent.containsKey("demoOtp"));
        String ggOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(mailOut.get().contains(ggOtp));

        // Đã qua 61s -> gửi lại mã OTP mới thành công
        session.setAttribute(AuthController.SESSION_OTP_LAST_SENT, LocalDateTime.now().minusSeconds(65));
        Map<String, Object> ggResent = ctrl.resendPendingOtp(req, session);
        assertEquals(Boolean.TRUE, ggResent.get("ok"));
        assertFalse(ggResent.containsKey("demoOtp"));
        String ggFreshOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        Map<String, Object> ggVerified = ctrl.verifyUniversalLoginOtp(ggFreshOtp, req, session);
        assertEquals(Boolean.TRUE, ggVerified.get("ok"));
        assertEquals("GOOGLE", ggVerified.get("provider"));

        // 6) WhatsApp với SĐT thật + Đúng mật khẩu -> gửi SMS thật qua cổng SMS & xác thực thành công
        Map<String, Object> waSent = ctrl.sendSocialLoginOtp("WHATSAPP", "0988123456", "RealPass#2026", "SMS", req, session);
        assertEquals(Boolean.TRUE, waSent.get("ok"));
        assertEquals("SMS", waSent.get("deliveryChannel"));
        assertFalse(waSent.containsKey("demoOtp"));
        String waOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(smsOut.get().contains("0988123456") && smsOut.get().contains(waOtp));
        Map<String, Object> waOk = ctrl.verifyUniversalLoginOtp(waOtp, req, session);
        assertEquals(Boolean.TRUE, waOk.get("ok"));
        assertEquals(Boolean.TRUE, realCustomer.getPhoneVerified());
    }

    @Test
    void unconfiguredSmtp_blocksCustomerInsteadOfShowingFakeOtpOnScreen() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AuthController ctrl = buildRealAuthController(encoder, false, false, null, null);

        User customer = new User();
        customer.setUserID(70);
        customer.setUsername("khachhang");
        customer.setPassword(encoder.encode("Pass1234!"));
        customer.setEmail("khachhang@gmail.com");
        customer.setRole("CUSTOMER");
        customer.setIsActive(true);
        when(userRepository.findByEmail("khachhang@gmail.com")).thenReturn(Optional.of(customer));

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
