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
import java.util.concurrent.ConcurrentHashMap;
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
                                                   boolean nativePlatformsConfigured,
                                                   AtomicReference<String> capturedEmailBody,
                                                   AtomicReference<String> capturedSmsText,
                                                   Map<String, String> capturedPlatformOut) {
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
        if (nativePlatformsConfigured) {
            ReflectionTestUtils.setField(delivery, "propWhatsappPhoneNumberId", "105551234567890");
            ReflectionTestUtils.setField(delivery, "propWhatsappAccessToken", "EAAG_TEST_WA_TOKEN");
            ReflectionTestUtils.setField(delivery, "propZaloOaAccessToken", "ZALO_OA_TEST_TOKEN");
            ReflectionTestUtils.setField(delivery, "propZaloZnsTemplateId", "302918");
            ReflectionTestUtils.setField(delivery, "propFacebookPageAccessToken", "EAAG_TEST_FB_PAGE_TOKEN");
            ReflectionTestUtils.setField(delivery, "propTiktokOtpWebhookUrl", "https://hooks.flarehub.vn/tiktok-otp");
            delivery.setPlatformTransport((platform, target, otpCode, text) -> {
                if (capturedPlatformOut != null) {
                    capturedPlatformOut.put(platform, target + "::" + otpCode + "::" + text);
                }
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
        AuthController ctrl = buildRealAuthController(encoder, true, false, false, mailOut, null, null);

        assertEquals("redirect:/auth/register?otpRequired=true", ctrl.blockDirectRegisterWithoutOtp());

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        Map<String, Object> mismatch = ctrl.sendRegisterOtp("nguyenvanan", "Pass1234!", "KhacPass!", "nguyenvanan@gmail.com",
                "Nguyễn Văn An", "0988123456", "125 Cầu Giấy, Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, mismatch.get("ok"));

        Map<String, Object> badDomain = ctrl.sendRegisterOtp("nguyenvanan", "Pass1234!", "Pass1234!", "an@khongtontai999.vn",
                "Nguyễn Văn An", "0988123456", "125 Cầu Giấy, Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, badDomain.get("ok"));

        Map<String, Object> badPhone = ctrl.sendRegisterOtp("nguyenvanan", "Pass1234!", "Pass1234!", "nguyenvanan@gmail.com",
                "Nguyễn Văn An", "0999999999", "125 Cầu Giấy, Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.FALSE, badPhone.get("ok"));

        when(userRepository.existsByUsername("nguyenvanan")).thenReturn(false);
        when(userRepository.existsByEmail("nguyenvanan@gmail.com")).thenReturn(false);
        when(userRepository.findByPhone("0988123456")).thenReturn(Optional.empty());

        Map<String, Object> sent = ctrl.sendRegisterOtp("nguyenvanan", "Pass1234!", "Pass1234!", "nguyenvanan@gmail.com",
                "Nguyễn Văn An", "0988123456", "125 Cầu Giấy, Hà Nội", "EMAIL", req, session);
        assertEquals(Boolean.TRUE, sent.get("ok"));
        assertFalse(sent.containsKey("demoOtp"));
        verify(userService, never()).register(any(), any(), any(), any(), any(), any());

        String regOtp = String.valueOf(session.getAttribute(AuthController.SESSION_REG_OTP_CODE));
        assertEquals(6, regOtp.length());
        assertTrue(mailOut.get().contains(regOtp));

        assertEquals(Boolean.FALSE, ctrl.resendRegisterOtp(req, session).get("ok"));

        String wrong = "000000".equals(regOtp) ? "111111" : "000000";
        assertEquals(Boolean.FALSE, ctrl.verifyRegisterOtp(wrong, req, session).get("ok"));
        verify(userService, never()).register(any(), any(), any(), any(), any(), any());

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

        // Lần sau đăng nhập truyền thống bằng Tài khoản + Mật khẩu -> vào thẳng KHÔNG CẦN OTP!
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
        AuthController ctrl = buildRealAuthController(encoder, false, false, false, null, null, null);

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
    void quickPlatformLogin_routesStrictlyToEachNativePlatformNeverFallingBackToGmail() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AtomicReference<String> mailOut = new AtomicReference<>();
        Map<String, String> platformOut = new ConcurrentHashMap<>();
        AuthController ctrl = buildRealAuthController(encoder, true, false, true, mailOut, null, platformOut);

        assertEquals(Boolean.FALSE, ctrl.blockDirectSocialLoginWithoutOtp().get("ok"));

        User verifiedUser = new User();
        verifiedUser.setUserID(55);
        verifiedUser.setUsername("minhanh");
        verifiedUser.setPassword(encoder.encode("RealPass#2026"));
        verifiedUser.setEmail("minhanh@gmail.com");
        verifiedUser.setPhone("0988123456");
        verifiedUser.setFacebookPsid("FB_PSID_88990011");
        verifiedUser.setFullName("Nguyễn Minh Anh");
        verifiedUser.setRole("CUSTOMER");
        verifiedUser.setIsActive(true);
        verifiedUser.setEmailVerified(true);
        verifiedUser.setRequireFirstLoginOtp(false);

        when(userRepository.findByEmail("minhanh@gmail.com")).thenReturn(Optional.of(verifiedUser));
        when(userRepository.findByPhone("0988123456")).thenReturn(Optional.of(verifiedUser));
        when(userRepository.findByUsername("minhanh")).thenReturn(Optional.of(verifiedUser));
        when(userRepository.findById(55)).thenReturn(Optional.of(verifiedUser));
        lenient().when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // 1) WHATSAPP -> gửi trực tiếp vào ứng dụng WhatsApp, KHÔNG đụng vào Gmail!
        Map<String, Object> waSent = ctrl.sendSocialLoginOtp("WHATSAPP", "0988123456", "RealPass#2026", "PLATFORM_NATIVE", req, session);
        assertEquals(Boolean.TRUE, waSent.get("ok"));
        assertEquals("WHATSAPP", waSent.get("deliveryChannel"));
        assertEquals("https://web.whatsapp.com/", waSent.get("quickAppUrl"));
        assertNull(mailOut.get(), "WhatsApp tuyệt đối không được gửi nhầm sang Gmail!");
        String waOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(platformOut.get("WHATSAPP").contains(waOtp));
        assertEquals(Boolean.TRUE, ctrl.verifyUniversalLoginOtp(waOtp, req, session).get("ok"));

        // 2) ZALO -> gửi trực tiếp vào Zalo ZNS, KHÔNG đụng vào Gmail!
        SecurityContextHolder.clearContext();
        Map<String, Object> zaloSent = ctrl.sendSocialLoginOtp("ZALO", "0988123456", "RealPass#2026", "PLATFORM_NATIVE", req, session);
        assertEquals(Boolean.TRUE, zaloSent.get("ok"));
        assertEquals("ZALO", zaloSent.get("deliveryChannel"));
        assertEquals("https://chat.zalo.me/", zaloSent.get("quickAppUrl"));
        assertNull(mailOut.get(), "Zalo tuyệt đối không được gửi nhầm sang Gmail!");
        String zaloOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(platformOut.get("ZALO").contains(zaloOtp));
        assertEquals(Boolean.TRUE, ctrl.verifyUniversalLoginOtp(zaloOtp, req, session).get("ok"));

        // 3) FACEBOOK -> gửi trực tiếp vào Facebook Messenger, KHÔNG đụng vào Gmail!
        SecurityContextHolder.clearContext();
        Map<String, Object> fbSent = ctrl.sendSocialLoginOtp("FACEBOOK", "minhanh@gmail.com", "RealPass#2026", "PLATFORM_NATIVE", req, session);
        assertEquals(Boolean.TRUE, fbSent.get("ok"));
        assertEquals("FACEBOOK", fbSent.get("deliveryChannel"));
        assertEquals("https://www.messenger.com/", fbSent.get("quickAppUrl"));
        assertNull(mailOut.get(), "Facebook tuyệt đối không được gửi nhầm sang Gmail!");
        String fbOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(platformOut.get("FACEBOOK").contains("FB_PSID_88990011") && platformOut.get("FACEBOOK").contains(fbOtp));
        assertEquals(Boolean.TRUE, ctrl.verifyUniversalLoginOtp(fbOtp, req, session).get("ok"));

        // 4) TIKTOK -> gửi trực tiếp vào kênh TikTok, KHÔNG đụng vào Gmail!
        SecurityContextHolder.clearContext();
        Map<String, Object> ttSent = ctrl.sendSocialLoginOtp("TIKTOK", "@minhanh", "RealPass#2026", "PLATFORM_NATIVE", req, session);
        assertEquals(Boolean.TRUE, ttSent.get("ok"));
        assertEquals("TIKTOK", ttSent.get("deliveryChannel"));
        assertEquals("https://www.tiktok.com/", ttSent.get("quickAppUrl"));
        assertNull(mailOut.get(), "TikTok tuyệt đối không được gửi nhầm sang Gmail!");
        String ttOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(platformOut.get("TIKTOK").contains(ttOtp));
        assertEquals(Boolean.TRUE, ctrl.verifyUniversalLoginOtp(ttOtp, req, session).get("ok"));

        // 5) GOOGLE -> gửi đúng về Gmail của Google
        SecurityContextHolder.clearContext();
        Map<String, Object> ggSent = ctrl.sendSocialLoginOtp("GOOGLE", "minhanh@gmail.com", "RealPass#2026", "PLATFORM_NATIVE", req, session);
        assertEquals(Boolean.TRUE, ggSent.get("ok"));
        assertEquals("EMAIL", ggSent.get("deliveryChannel"));
        assertEquals("https://mail.google.com/", ggSent.get("quickAppUrl"));
        session.setAttribute(AuthController.SESSION_OTP_LAST_SENT, LocalDateTime.now().minusSeconds(65));
        assertEquals(Boolean.TRUE, ctrl.resendPendingOtp(req, session).get("ok"));
        String ggOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(mailOut.get().contains(ggOtp));
        assertEquals(Boolean.TRUE, ctrl.verifyUniversalLoginOtp(ggOtp, req, session).get("ok"));

        // 5b) EMAIL OTP (không cần mật khẩu — chỉ cần Email thật đã đăng ký + mã OTP 6 số từ hộp thư)
        SecurityContextHolder.clearContext();
        mailOut.set(null);
        Map<String, Object> emailOtpSent = ctrl.sendEmailLoginOtp("minhanh@gmail.com", null, req, session);
        assertEquals(Boolean.TRUE, emailOtpSent.get("ok"));
        assertEquals("EMAIL", emailOtpSent.get("deliveryChannel"));
        assertFalse(emailOtpSent.containsKey("demoOtp"));
        String emailOtp = String.valueOf(session.getAttribute(AuthController.SESSION_OTP_CODE));
        assertTrue(mailOut.get().contains(emailOtp));
        assertEquals(Boolean.TRUE, ctrl.verifyEmailLoginOtp("minhanh@gmail.com", emailOtp, req, session).get("ok"));

        // 6) KIỂM TRA CHỐNG ĐẨY NHẦM SANG GMAIL: Chỉ bật Gmail SMTP (KHÔNG bật cổng WhatsApp/Zalo/Facebook/TikTok)
        //    -> Khi chọn WhatsApp / Zalo / Facebook / TikTok phải báo thiếu cổng nền tảng đó, TUYỆT ĐỐI KHÔNG âm thầm gửi Gmail!
        AtomicReference<String> mailOnlyOut = new AtomicReference<>();
        AuthController mailOnlyCtrl = buildRealAuthController(encoder, true, false, false, mailOnlyOut, null, null);
        assertEquals(Boolean.FALSE, mailOnlyCtrl.sendSocialLoginOtp("WHATSAPP", "0988123456", "RealPass#2026", "AUTO", req, session).get("ok"));
        assertEquals(Boolean.FALSE, mailOnlyCtrl.sendSocialLoginOtp("ZALO", "0988123456", "RealPass#2026", "AUTO", req, session).get("ok"));
        assertEquals(Boolean.FALSE, mailOnlyCtrl.sendSocialLoginOtp("FACEBOOK", "minhanh@gmail.com", "RealPass#2026", "AUTO", req, session).get("ok"));
        assertEquals(Boolean.FALSE, mailOnlyCtrl.sendSocialLoginOtp("TIKTOK", "@minhanh", "RealPass#2026", "AUTO", req, session).get("ok"));
        assertNull(mailOnlyOut.get(), "KHÔNG BAO GIỜ được tự ý đẩy OTP của WhatsApp/Zalo/Facebook/TikTok sang Gmail!");
    }

    @Test
    void officialOAuth2_redirectsToRealPlatformConsentAndProvisionsVerifiedUserOnCallback() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AuthController ctrl = buildRealAuthController(encoder, false, false, false, null, null, null);
        RealOtpDeliveryService delivery = (RealOtpDeliveryService) ReflectionTestUtils.getField(ctrl, "realOtpDeliveryService");
        assertNotNull(delivery);
        ReflectionTestUtils.setField(delivery, "propGoogleClientId", "GG_CLIENT_ID");
        ReflectionTestUtils.setField(delivery, "propGoogleClientSecret", "GG_SECRET");
        ReflectionTestUtils.setField(delivery, "propFacebookClientId", "FB_APP_ID");
        ReflectionTestUtils.setField(delivery, "propFacebookClientSecret", "FB_SECRET");
        ReflectionTestUtils.setField(delivery, "propTiktokClientKey", "TT_CLIENT_KEY");
        ReflectionTestUtils.setField(delivery, "propTiktokClientSecret", "TT_SECRET");
        ReflectionTestUtils.setField(delivery, "propZaloAppId", "ZALO_APP_ID");
        ReflectionTestUtils.setField(delivery, "propZaloAppSecret", "ZALO_SECRET");

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setScheme("http");
        req.setServerName("localhost");
        req.setServerPort(8080);
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

        // 1) Bấm Facebook -> mở thẳng trang thật facebook.com/v19.0/dialog/oauth ("Tiếp tục dưới tên...")
        String fbRedirect = ctrl.startRealOAuth2("facebook", req, session);
        assertTrue(fbRedirect.startsWith("redirect:https://www.facebook.com/v19.0/dialog/oauth?client_id=FB_APP_ID"));
        String fbStateFull = String.valueOf(session.getAttribute(AuthController.SESSION_OAUTH_STATE));
        String fbState = fbStateFull.substring("FACEBOOK:".length());

        // Bấm TikTok & Zalo -> mở thẳng trang thật TikTok v2 & Zalo v4 kèm PKCE code_challenge
        String ttRedirect = ctrl.startRealOAuth2("tiktok", req, new MockHttpSession());
        assertTrue(ttRedirect.startsWith("redirect:https://www.tiktok.com/v2/auth/authorize/?client_key=TT_CLIENT_KEY"));
        assertTrue(ttRedirect.contains("code_challenge="));
        String zaloRedirect = ctrl.startRealOAuth2("zalo", req, new MockHttpSession());
        assertTrue(zaloRedirect.startsWith("redirect:https://oauth.zaloapp.com/v4/permission?app_id=ZALO_APP_ID"));
        assertTrue(zaloRedirect.contains("code_challenge="));

        // 2) Khi khách bấm "Tiếp tục dưới tên Nguyễn Minh Khôi" trên Facebook -> callback trả hồ sơ thật
        delivery.setOAuthProfileExchanger((prov, code, redirectUri, verifier) ->
                new RealOtpDeliveryService.VerifiedOAuthProfile("FACEBOOK", "102299887766", "khoi.fb@gmail.com", "Nguyễn Minh Khôi"));
        when(userRepository.findByFacebookId("102299887766")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("khoi.fb@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUserID(777);
            return u;
        });

        String callbackView = ctrl.handleRealOAuth2Callback("facebook", "REAL_FB_CODE_123", fbState, null, req, session);
        assertEquals("redirect:/home", callbackView);
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void unconfiguredSmtp_blocksRegistrationAndQuickPlatformOtpInsteadOfShowingFakeCode() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AuthController ctrl = buildRealAuthController(encoder, false, false, false, null, null, null);

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        req.setSession(session);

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
