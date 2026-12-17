package com.example.DATN.controller.admin;

import com.example.DATN.entity.AdminActionLog;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.AdminActionLogRepository;
import com.example.DATN.repository.StoreSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.security.Principal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminStoreSettingControllerTest {

    @Mock
    private StoreSettingRepository storeSettingRepository;

    @Mock
    private AdminActionLogRepository adminActionLogRepository;

    @InjectMocks
    private AdminStoreSettingController controller;

    @Test
    void updateStoreSetting_rejectsUnsafeMapUrl() {
        StoreSetting form = new StoreSetting();
        form.setStoreName("FlareHub");
        form.setAddress("134 Nguyen Thai Hoc, Q1");
        form.setPhone("1800.2097");
        form.setEmail("cskh@flarehub.vn");
        form.setMapEmbedUrl("<iframe src=\"https://evil.example.com/phish\"></iframe>");

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        Principal principal = () -> "admin";

        String view = controller.updateStoreSetting(form, principal, ra);

        assertEquals("redirect:/admin/store-settings", view);
        assertNotNull(ra.getFlashAttributes().get("errorMessage"));
        verify(storeSettingRepository, never()).save(any());
    }

    @Test
    void updateStoreSetting_rejectsInvalidEmail() {
        StoreSetting form = new StoreSetting();
        form.setStoreName("FlareHub");
        form.setAddress("134 Nguyen Thai Hoc, Q1");
        form.setPhone("1800.2097");
        form.setEmail("khong-phai-email");

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        controller.updateStoreSetting(form, () -> "admin", ra);

        assertNotNull(ra.getFlashAttributes().get("errorMessage"));
        verify(storeSettingRepository, never()).save(any());
    }

    @Test
    void updateStoreSetting_savesValidGoogleMapsIframeAndLogsAction() {
        StoreSetting existing = new StoreSetting();
        when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(existing));

        StoreSetting form = new StoreSetting();
        form.setStoreName("FlareHub Q1");
        form.setAddress("134 Nguyen Thai Hoc, Q1");
        form.setPhone("1800.2097");
        form.setEmail("cskh@flarehub.vn");
        form.setOpeningHours("08:00 - 21:30");
        form.setMapEmbedUrl("<iframe src=\"https://www.google.com/maps/embed?pb=!1m18\"></iframe>");

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.updateStoreSetting(form, () -> "admin", ra);

        assertEquals("redirect:/admin/store-settings", view);
        assertNotNull(ra.getFlashAttributes().get("successMessage"));
        assertEquals("https://www.google.com/maps/embed?pb=!1m18", existing.getMapEmbedUrl());
        verify(storeSettingRepository).save(existing);
        verify(adminActionLogRepository).save(any(AdminActionLog.class));
    }
}
