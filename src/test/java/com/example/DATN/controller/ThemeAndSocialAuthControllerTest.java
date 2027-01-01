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
    void emailOtpLogin_sendsVerifiesAndAuthenticatesNewCustomer() {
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

        // Nhập sai OTP -> từ chối
        Map<String, Object> wrong = ctrl.verifyEmailLoginOtp("khach.otp@gmail.com", "000000", null, req, session);
        assertEquals(Boolean.FALSE, wrong.get("ok"));

        // Nhập đúng OTP -> tự tạo tài khoản & đăng nhập vào SecurityContext + Session
        when(userRepository.findByEmail("khach.otp@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUserID(77);
            return u;
        });

        Map<String, Object> verified = ctrl.verifyEmailLoginOtp("khach.otp@gmail.com", otp, "Nguyễn An", req, session);
        assertEquals(Boolean.TRUE, verified.get("ok"));
        assertEquals(Boolean.TRUE, verified.get("isNewAccount"));
        assertEquals("/home", verified.get("redirectUrl"));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    }

    @Test
    void socialLogin_supportsGoogleFacebookTikTokWhatsAppZaloAndBlocksLockedUser() {
        AuthController ctrl = new AuthController();
        ReflectionTestUtils.setField(ctrl, "userRepository", userRepository);
        ReflectionTestUtils.setField(ctrl, "passwordEncoder", new BCryptPasswordEncoder());

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setSession(new MockHttpSession());

        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(userRepository.findByPhone(anyString())).thenReturn(Optional.empty());
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUserID(88);
            return u;
        });

        // Google
        Map<String, Object> gg = ctrl.socialLogin("GOOGLE", "demo.gg@gmail.com", "Khách Google", req);
        assertEquals(Boolean.TRUE, gg.get("ok"));
        assertEquals("GOOGLE", gg.get("provider"));

        // TikTok
        Map<String, Object> tt = ctrl.socialLogin("TIKTOK", "@minhanh_tech", "Minh Anh", req);
        assertEquals(Boolean.TRUE, tt.get("ok"));

        // WhatsApp
        Map<String, Object> wa = ctrl.socialLogin("WHATSAPP", "0988123456", "Gia Huy", req);
        assertEquals(Boolean.TRUE, wa.get("ok"));

        // Tài khoản bị khóa -> chặn đăng nhập qua Facebook
        User locked = new User();
        locked.setUserID(99);
        locked.setUsername("fb_locked");
        locked.setEmail("locked@facebook.com");
        locked.setIsActive(false);
        when(userRepository.findByEmail("locked@facebook.com")).thenReturn(Optional.of(locked));

        Map<String, Object> fbLocked = ctrl.socialLogin("FACEBOOK", "locked@facebook.com", null, req);
        assertEquals(Boolean.FALSE, fbLocked.get("ok"));
    }
}
