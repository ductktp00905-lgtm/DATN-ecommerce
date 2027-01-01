package com.example.DATN.controller.admin;

import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.StoreSettingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Controller
public class AdminThemeController {

    public static final Set<String> VALID_THEMES = Set.of(
            "default", "tet2027", "valentine", "women83", "april30",
            "midautumn", "national92", "halloween", "teacher2011",
            "blackfriday", "christmas", "vangogh", "custom"
    );

    public static final Set<String> VALID_EFFECTS = Set.of(
            "none", "tet", "hearts", "flowers", "stars", "lanterns", "fireworks", "halloween", "snow", "vangogh"
    );

    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    public record ThemePreset(
            String key,
            String icon,
            String name,
            String seasonBadge,
            String description,
            String swatchA,
            String swatchB,
            String suggestedBanner
    ) {}

    public static final List<ThemePreset> THEME_PRESETS = List.of(
            new ThemePreset("default", "🏠", "Mặc định FlareHub", "Quanh năm",
                    "Phong cách điện máy hiện đại, sắc đỏ FlareHub chuyên nghiệp.", "#FFFFFF", "#D70018", ""),
            new ThemePreset("tet2027", "🧧", "Tết Nguyên Đán 2027 (Đinh Mùi)", "Tháng 1 – 2",
                    "Đỏ Son & Hoàng Kim phú quý kèm hiệu ứng hoa mai, hoa đào rơi nhẹ.", "#B91C1C", "#FBBF24",
                    "🧧 Chúc Mừng Năm Mới Xuân Đinh Mùi 2027 — Lì xì điện máy giảm đến 50% · Giao siêu tốc 2H!"),
            new ThemePreset("valentine", "💝", "Valentine Lễ Tình Nhân", "14/02",
                    "Sắc hồng Ruby & Rose Gold ngọt ngào cùng hiệu ứng tim bay lãng mạn.", "#BE123C", "#F472B6",
                    "💝 Happy Valentine 14/2 — Quà tặng công nghệ & Smart Home ưu đãi cặp đôi siêu hấp dẫn!"),
            new ThemePreset("women83", "🌷", "Quốc tế Phụ nữ 8/3 & 20/10", "08/03 · 20/10",
                    "Sắc tím Hoa Lan & hồng phấn tinh tế tôn vinh phái đẹp.", "#9333EA", "#EC4899",
                    "🌷 Tôn Vinh Phái Đẹp — Ưu đãi đặc biệt đồ gia dụng nhà bếp & chăm sóc sức khỏe!"),
            new ThemePreset("april30", "🇻🇳", "Đại lễ 30/4 & Quốc tế Lao động 1/5", "30/04 – 01/05",
                    "Sắc đỏ cờ sao vàng hào hùng mừng đại lễ nghỉ dài ngày.", "#DC2626", "#FACC15",
                    "🇻🇳 Mừng Đại Lễ 30/4 – 1/5 — Đại tiệc giảm giá Điện lạnh, Điều hòa & Tivi chính hãng!"),
            new ThemePreset("midautumn", "🏮", "Tết Trung Thu (Rằm tháng 8)", "Tháng 8 ÂL",
                    "Ánh trăng rằm vàng ấm & sắc đỏ lồng đèn đoàn viên.", "#B45309", "#FBBF24",
                    "🏮 Đêm Hội Trăng Rằm — Mua sắm Tivi, Loa & Gia dụng sum vầy cùng gia đình!"),
            new ThemePreset("national92", "🎆", "Quốc Khánh Việt Nam 2/9", "02/09",
                    "Sắc đỏ lễ hội & ánh vàng pháo hoa rực rỡ tự hào.", "#991B1B", "#F59E0B",
                    "🎆 Mừng Quốc Khánh 2/9 — Ưu đãi vàng toàn sàn FlareHub · Hỗ trợ trả góp 0%!"),
            new ThemePreset("halloween", "🎃", "Halloween Đêm Hội Hóa Trang", "31/10",
                    "Tím huyền bí & cam bí ngô cá tính — đẹp cả bản Sáng lẫn bản Tối.", "#581C87", "#F97316",
                    "🎃 Trick or Treat! Săn Deal công nghệ giá sốc đêm hội Halloween 31/10!"),
            new ThemePreset("teacher2011", "📚", "Ngày Nhà giáo Việt Nam 20/11", "20/11",
                    "Xanh ngọc tri ân & vàng hoa hướng dương trang nhã.", "#047857", "#F59E0B",
                    "📚 Tri Ân Ngày Nhà Giáo Việt Nam 20/11 — Quà tặng công nghệ & gia dụng ý nghĩa!"),
            new ThemePreset("blackfriday", "⚡", "Black Friday · Siêu Sale 11.11 – 12.12", "Tháng 11 – 12",
                    "Carbon sang trọng, đỏ neon & vàng kim bùng nổ mùa mua sắm.", "#111827", "#EF4444",
                    "⚡ BLACK FRIDAY MEGA SALE — Chớp cơ hội giảm sâu đến 60% toàn bộ điện máy!"),
            new ThemePreset("christmas", "🎄", "Giáng Sinh Noel 24/12", "24/12",
                    "Xanh thông tuyết, đỏ ông già Noel & hiệu ứng bông tuyết rơi êm dịu.", "#166534", "#DC2626",
                    "🎄 Merry Christmas — Quà Giáng Sinh ấm áp · Giao hàng hỏa tốc tận cửa!"),
            new ThemePreset("vangogh", "🎨", "Nghệ thuật Van Gogh — Đêm Đầy Sao", "Nghệ thuật",
                    "Lấy cảm hứng kiệt tác The Starry Night (1889): Xanh Phổ & xoáy ánh trăng vàng.", "#1E3A8A", "#FACC15",
                    "🎨 Không gian mua sắm Nghệ Thuật Van Gogh — Đẳng cấp công nghệ & thẩm mỹ!")
    );

    @Autowired
    private StoreSettingRepository storeSettingRepository;

    private StoreSetting loadOrCreateSetting() {
        return storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new);
    }

    private String sanitizeHex(String raw, String fallback) {
        if (raw != null && HEX_COLOR.matcher(raw.trim()).matches()) {
            return raw.trim().toUpperCase();
        }
        return fallback;
    }

    @GetMapping("/admin/themes")
    public String themeSettingsPage(Model model) {
        StoreSetting setting = loadOrCreateSetting();
        model.addAttribute("setting", setting);
        model.addAttribute("presets", THEME_PRESETS);
        return "admin/theme-settings";
    }

    @PostMapping("/admin/themes/save")
    public String saveGlobalTheme(@RequestParam(defaultValue = "default") String siteTheme,
                                  @RequestParam(defaultValue = "light") String siteThemeMode,
                                  @RequestParam(required = false) String siteThemeBanner,
                                  @RequestParam(required = false) String customPrimaryColor,
                                  @RequestParam(required = false) String customAccentColor,
                                  @RequestParam(required = false) String customEffect,
                                  RedirectAttributes ra) {
        StoreSetting setting = loadOrCreateSetting();
        String normTheme = (siteTheme != null && VALID_THEMES.contains(siteTheme.trim().toLowerCase()))
                ? siteTheme.trim().toLowerCase() : "default";
        String normMode = "dark".equalsIgnoreCase(siteThemeMode) ? "dark" : "light";
        String normEffect = (customEffect != null && VALID_EFFECTS.contains(customEffect.trim().toLowerCase()))
                ? customEffect.trim().toLowerCase() : "none";
        String banner = siteThemeBanner != null ? siteThemeBanner.trim() : "";
        if (banner.length() > 280) banner = banner.substring(0, 280);

        setting.setSiteTheme(normTheme);
        setting.setSiteThemeMode(normMode);
        setting.setSiteThemeBanner(banner);
        setting.setCustomPrimaryColor(sanitizeHex(customPrimaryColor, "#D70018"));
        setting.setCustomAccentColor(sanitizeHex(customAccentColor, "#F59E0B"));
        setting.setCustomEffect(normEffect);
        setting.setThemeVersion(System.currentTimeMillis());
        setting.setUpdatedAt(LocalDateTime.now());
        storeSettingRepository.save(setting);

        ra.addFlashAttribute("successMessage",
                "✓ Đã lưu & áp dụng giao diện toàn hệ thống (" + normTheme + " · chế độ "
                        + ("dark".equals(normMode) ? "Tối" : "Sáng")
                        + ") cho cả Trang Quản Trị và Trang Khách Hàng!");
        return "redirect:/admin/themes";
    }

    @PostMapping("/admin/themes/reset")
    public String resetGlobalTheme(RedirectAttributes ra) {
        StoreSetting setting = loadOrCreateSetting();
        setting.setSiteTheme("default");
        setting.setSiteThemeMode("light");
        setting.setSiteThemeBanner("");
        setting.setCustomPrimaryColor("#D70018");
        setting.setCustomAccentColor("#F59E0B");
        setting.setCustomEffect("none");
        setting.setThemeVersion(System.currentTimeMillis());
        setting.setUpdatedAt(LocalDateTime.now());
        storeSettingRepository.save(setting);

        ra.addFlashAttribute("successMessage", "✓ Đã khôi phục giao diện Mặc định FlareHub (Sáng) cho toàn hệ thống.");
        return "redirect:/admin/themes";
    }

    /** API công khai siêu nhẹ để đồng bộ giao diện toàn hệ thống từ Admin sang Khách hàng theo thời gian thực. */
    @GetMapping("/api/theme/global")
    @ResponseBody
    public Map<String, Object> getGlobalTheme() {
        StoreSetting s = loadOrCreateSetting();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("theme", s.getSiteTheme());
        res.put("mode", s.getSiteThemeMode());
        res.put("banner", s.getSiteThemeBanner());
        res.put("customPrimary", s.getCustomPrimaryColor());
        res.put("customAccent", s.getCustomAccentColor());
        res.put("customEffect", s.getCustomEffect());
        res.put("version", s.getThemeVersion());
        return res;
    }
}
