package com.example.DATN.config;

import com.example.DATN.entity.Category;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.CategoryRepository;
import com.example.DATN.repository.StoreSettingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ControllerAdvice
/**
 * Cung cấp dữ liệu dùng chung (danh mục toàn cục, giỏ hàng) cho tất cả các view Thymeleaf.
 * @author Tuấn Anh
 */
public class GlobalControllerAdvice {

    @Autowired
    private StoreSettingRepository storeSettingRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @ModelAttribute("storeSetting")
    public StoreSetting populateStoreSetting() {
        return storeSettingRepository.findTopByOrderByIdAsc().orElseGet(() -> {
            StoreSetting def = new StoreSetting();
            def.setStoreName("FlareHub Flagship Store â€” TP. Há»“ ChĂ­ Minh");
            def.setAddress("Sá»‘ 134 Nguyá»…n ThĂ¡i Há»c, PhÆ°á»ng Pháº¡m NgÅ© LĂ£o, Quáº­n 1, TP. Há»“ ChĂ­ Minh");
            def.setPhone("1800.2097 - 098.123.4567");
            def.setEmail("cskh@flarehub.vn");
            def.setOpeningHours("08:00 - 21:30 (Cáº£ Thá»© 7, CN & NgĂ y lá»…)");
            return def;
        });
    }

    @ModelAttribute("storeMapUrl")
    public String populateStoreMapUrl() {
        StoreSetting setting = populateStoreSetting();
        String raw = setting.getMapEmbedUrl();
        if (raw != null && !raw.trim().isEmpty()) {
            raw = raw.trim();
            if (raw.toLowerCase().contains("<iframe")) {
                Pattern pattern = Pattern.compile("src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
                Matcher matcher = pattern.matcher(raw);
                if (matcher.find()) {
                    return matcher.group(1);
                }
            } else if (raw.startsWith("http://") || raw.startsWith("https://")) {
                return raw;
            }
        }

        // Tá»± Ä‘á»™ng sinh link Google Maps embed tá»« Ä‘á»‹a chá»‰ cá»­a hĂ ng
        String addr = setting.getAddress() != null && !setting.getAddress().trim().isEmpty()
                ? setting.getAddress().trim()
                : "134 Nguyá»…n ThĂ¡i Há»c, Quáº­n 1, Há»“ ChĂ­ Minh";
        return "https://maps.google.com/maps?q=" + URLEncoder.encode(addr, StandardCharsets.UTF_8) + "&t=&z=15&ie=UTF8&iwloc=&output=embed";
    }

    @ModelAttribute("globalCategories")
    public List<Category> populateCategories() {
        try {
            return categoryRepository.findAll();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}

