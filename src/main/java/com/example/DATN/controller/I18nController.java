package com.example.DATN.controller;

import com.example.DATN.service.I18nTranslationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/i18n")
public class I18nController {

    @Autowired
    private I18nTranslationService translationService;

    public static class TranslateRequest {
        public String targetLang;
        public List<String> texts;
    }

    @PostMapping("/translate")
    public Map<String, Object> translateBatch(@RequestBody(required = false) TranslateRequest req) {
        Map<String, Object> res = new LinkedHashMap<>();
        if (req == null || !translationService.isSupportedTarget(req.targetLang) || req.texts == null) {
            res.put("ok", false);
            res.put("translations", Map.of());
            return res;
        }
        Map<String, String> translated = translationService.translateBatch(req.targetLang, req.texts);
        res.put("ok", true);
        res.put("lang", req.targetLang.trim().toLowerCase());
        res.put("translations", translated);
        return res;
    }
}
