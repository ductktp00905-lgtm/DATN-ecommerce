package com.example.DATN.service;

import com.example.DATN.controller.I18nController;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class I18nTranslationServiceTest {

    @Test
    void translateBatch_batchesAndCachesInMemory() {
        I18nTranslationService service = new I18nTranslationService();
        AtomicInteger calls = new AtomicInteger();

        service.setRemoteTranslator((text, tl) -> {
            calls.incrementAndGet();
            assertEquals("en", tl);
            String[] lines = text.split("\\r?\\n");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) sb.append('\n');
                sb.append("EN:").append(lines[i]);
            }
            return sb.toString();
        });

        Map<String, String> first = service.translateBatch("en", List.of(
                "Tủ Lạnh Side By Side Inverter LG 519 Lít",
                "Nồi Chiên Không Dầu Philips 7.2 Lít",
                "Tủ Lạnh Side By Side Inverter LG 519 Lít"
        ));
        assertEquals(2, first.size());
        assertEquals("EN:Tủ Lạnh Side By Side Inverter LG 519 Lít", first.get("Tủ Lạnh Side By Side Inverter LG 519 Lít"));
        assertEquals("EN:Nồi Chiên Không Dầu Philips 7.2 Lít", first.get("Nồi Chiên Không Dầu Philips 7.2 Lít"));
        assertEquals(1, calls.get(), "Phải gộp lô thành 1 lần gọi dịch duy nhất");

        // Lần gọi thứ 2 phải trúng RAM cache 100% (không gọi mạng)
        Map<String, String> second = service.translateBatch("en", List.of("Nồi Chiên Không Dầu Philips 7.2 Lít"));
        assertEquals("EN:Nồi Chiên Không Dầu Philips 7.2 Lít", second.get("Nồi Chiên Không Dầu Philips 7.2 Lít"));
        assertEquals(1, calls.get(), "Lần 2 phải lấy từ bộ nhớ đệm RAM");
    }

    @Test
    void translateBatch_fallsBackPerItemWhenLineCountMismatches() {
        I18nTranslationService service = new I18nTranslationService();
        service.setRemoteTranslator((text, tl) -> {
            if (text.contains("\n")) {
                return "Mismatched single line";
            }
            return "ZH:" + text;
        });

        Map<String, String> out = service.translateBatch("zh", List.of("Máy Giặt LG", "Điều Hòa Daikin"));
        assertEquals("ZH:Máy Giặt LG", out.get("Máy Giặt LG"));
        assertEquals("ZH:Điều Hòa Daikin", out.get("Điều Hòa Daikin"));
    }

    @Test
    void controller_rejectsUnsupportedLangAndReturnsTranslationsForSupportedLang() {
        I18nTranslationService service = new I18nTranslationService();
        service.setRemoteTranslator((text, tl) -> tl.toUpperCase() + ":" + text);
        I18nController controller = new I18nController();
        ReflectionTestUtils.setField(controller, "translationService", service);

        I18nController.TranslateRequest badReq = new I18nController.TranslateRequest();
        badReq.targetLang = "vi";
        badReq.texts = List.of("Xin chào");
        Map<String, Object> bad = controller.translateBatch(badReq);
        assertEquals(Boolean.FALSE, bad.get("ok"));

        I18nController.TranslateRequest okReq = new I18nController.TranslateRequest();
        okReq.targetLang = "ja";
        okReq.texts = List.of("Giao siêu tốc 2H");
        Map<String, Object> ok = controller.translateBatch(okReq);
        assertEquals(Boolean.TRUE, ok.get("ok"));
        assertEquals("ja", ok.get("lang"));
        @SuppressWarnings("unchecked")
        Map<String, String> translations = (Map<String, String>) ok.get("translations");
        assertEquals("JA:Giao siêu tốc 2H", translations.get("Giao siêu tốc 2H"));
    }

    @Test
    void parseGoogleTranslateJson_handlesMultiSegmentEscapesAndUnicode() {
        String sample = "[[[\"Side-by-Side \\\"LG\\\" Refrigerator\\n\",\"Tủ lạnh LG\\n\",null,null,10],"
                + "[\"Philips 7.2L Air Fryer \u2728\",\"Nồi chiên Philips\",null,null,10]],null,\"vi\"]";
        String parsed = I18nTranslationService.parseGoogleTranslateJson(sample);
        assertEquals("Side-by-Side \"LG\" Refrigerator\nPhilips 7.2L Air Fryer ✨", parsed);
    }
}
