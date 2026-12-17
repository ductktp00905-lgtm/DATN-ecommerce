package com.example.DATN.config;

import com.example.DATN.entity.StoreSetting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GlobalControllerAdviceTest {

    @Test
    void extractSafeGoogleMapsUrl_acceptsGoogleMapsEmbed() {
        String iframe = "<iframe src=\"https://www.google.com/maps/embed?pb=123\" width=\"600\"></iframe>";
        assertEquals("https://www.google.com/maps/embed?pb=123",
                GlobalControllerAdvice.extractSafeGoogleMapsUrl(iframe));
    }

    @Test
    void extractSafeGoogleMapsUrl_rejectsJavascriptAndThirdPartyUrls() {
        assertNull(GlobalControllerAdvice.extractSafeGoogleMapsUrl("<iframe src=\"javascript:alert(1)\"></iframe>"));
        assertNull(GlobalControllerAdvice.extractSafeGoogleMapsUrl("https://evil.com/maps/embed"));
        assertNull(GlobalControllerAdvice.extractSafeGoogleMapsUrl("https://www.google.com/search?q=test"));
    }

    @Test
    void resolveSafeMapEmbedUrl_fallsBackToAddressWhenCustomUrlInvalid() {
        StoreSetting setting = new StoreSetting();
        setting.setAddress("134 Nguyen Thai Hoc, Quan 1");
        setting.setMapEmbedUrl("https://evil.com/bad");

        String resolved = GlobalControllerAdvice.resolveSafeMapEmbedUrl(setting);
        assertTrue(resolved.startsWith("https://maps.google.com/maps?q="));
        assertTrue(resolved.contains("output=embed"));
    }
}
