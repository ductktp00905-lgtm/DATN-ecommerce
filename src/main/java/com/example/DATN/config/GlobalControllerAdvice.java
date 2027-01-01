package com.example.DATN.config;

import com.example.DATN.entity.Category;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.CategoryRepository;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WishlistRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ControllerAdvice
public class GlobalControllerAdvice {

    private static final Pattern IFRAME_SRC_PATTERN = Pattern.compile("src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Set<String> ALLOWED_MAP_HOSTS = Set.of(
            "maps.google.com",
            "www.google.com",
            "google.com",
            "www.google.com.vn",
            "google.com.vn"
    );

    @Autowired
    private StoreSettingRepository storeSettingRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WishlistRepository wishlistRepository;

    @Autowired(required = false)
    private OrderRepository orderRepository;

    /**
     * Nạp thông tin cửa hàng & URL Google Maps an toàn chỉ với 1 truy vấn DB mỗi request.
     */
    @ModelAttribute
    public void populateStoreAttributes(Model model) {
        StoreSetting setting = loadStoreSetting();
        model.addAttribute("storeSetting", setting);
        model.addAttribute("storeMapUrl", resolveSafeMapEmbedUrl(setting));
        model.addAttribute("globalSiteTheme", setting.getSiteTheme());
        model.addAttribute("globalSiteThemeMode", setting.getSiteThemeMode());
        model.addAttribute("globalSiteThemeBanner", setting.getSiteThemeBanner());
        model.addAttribute("globalCustomPrimary", setting.getCustomPrimaryColor());
        model.addAttribute("globalCustomAccent", setting.getCustomAccentColor());
        model.addAttribute("globalCustomEffect", setting.getCustomEffect());
        model.addAttribute("globalThemeVersion", setting.getThemeVersion());
    }

    @ModelAttribute("globalCategories")
    public List<Category> populateCategories() {
        try {
            return categoryRepository.findAll();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @ModelAttribute("wishlistCount")
    public long populateWishlistCount(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return 0L;
        }
        try {
            return userRepository.findByUsername(auth.getName())
                    .map(u -> wishlistRepository.countByUser_UserID(u.getUserID()))
                    .orElse(0L);
        } catch (Exception e) {
            return 0L;
        }
    }

    @ModelAttribute
    public void populateDeliveryConfirmationNotifications(Authentication auth, Model model) {
        if (orderRepository == null || auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            model.addAttribute("pendingDeliveryOrders", Collections.emptyList());
            model.addAttribute("pendingDeliveryConfirmCount", 0);
            model.addAttribute("memberLoyaltyPoints", 0);
            model.addAttribute("memberTier", "F-New");
            model.addAttribute("memberDiscountPercent", 0);
            return;
        }
        try {
            var userOpt = userRepository.findByUsername(auth.getName());
            List<Order> pending = userOpt
                    .map(u -> orderRepository.findCompletedAwaitingCustomerConfirmation(u.getUserID()))
                    .orElse(Collections.emptyList());
            model.addAttribute("pendingDeliveryOrders", pending);
            model.addAttribute("pendingDeliveryConfirmCount", pending.size());
            model.addAttribute("memberLoyaltyPoints", userOpt.map(u -> u.getSafeLoyaltyPoints()).orElse(0));
            model.addAttribute("memberTier", userOpt.map(u -> u.getMemberTier()).orElse("F-New"));
            model.addAttribute("memberDiscountPercent", userOpt.map(u -> u.getMemberDiscountPercent()).orElse(0));
        } catch (Exception e) {
            model.addAttribute("pendingDeliveryOrders", Collections.emptyList());
            model.addAttribute("pendingDeliveryConfirmCount", 0);
        }
    }

    private StoreSetting loadStoreSetting() {
        try {
            return storeSettingRepository.findTopByOrderByIdAsc().orElseGet(this::defaultStoreSetting);
        } catch (Exception e) {
            return defaultStoreSetting();
        }
    }

    private StoreSetting defaultStoreSetting() {
        StoreSetting def = new StoreSetting();
        def.setStoreName("FlareHub Flagship Store — TP. Hồ Chí Minh");
        def.setAddress("Số 134 Nguyễn Thái Học, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh");
        def.setPhone("1800.2097 - 098.123.4567");
        def.setEmail("cskh@flarehub.vn");
        def.setOpeningHours("08:00 - 21:30 (Cả Thứ 7, CN & Ngày lễ)");
        return def;
    }

    /** Trích xuất và kiểm tra tính hợp lệ của URL nhúng Google Maps (chống chèn URL độc hại / XSS). */
    public static String extractSafeGoogleMapsUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String candidate = raw.trim();
        if (candidate.toLowerCase(Locale.ROOT).contains("<iframe")) {
            Matcher matcher = IFRAME_SRC_PATTERN.matcher(candidate);
            if (!matcher.find()) {
                return null;
            }
            candidate = matcher.group(1).trim();
        }
        try {
            URI uri = URI.create(candidate);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            String path = uri.getPath();
            if (scheme == null || (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme))) {
                return null;
            }
            if (host == null || !ALLOWED_MAP_HOSTS.contains(host.toLowerCase(Locale.ROOT))) {
                return null;
            }
            if (path == null || !path.toLowerCase(Locale.ROOT).startsWith("/maps")) {
                return null;
            }
            return candidate;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public static String resolveSafeMapEmbedUrl(StoreSetting setting) {
        if (setting != null) {
            String safeCustomUrl = extractSafeGoogleMapsUrl(setting.getMapEmbedUrl());
            if (safeCustomUrl != null) {
                return safeCustomUrl;
            }
        }
        String addr = (setting != null && setting.getAddress() != null && !setting.getAddress().trim().isEmpty())
                ? setting.getAddress().trim()
                : "134 Nguyễn Thái Học, Quận 1, Hồ Chí Minh";
        return "https://maps.google.com/maps?q=" + URLEncoder.encode(addr, StandardCharsets.UTF_8) + "&t=&z=15&ie=UTF8&iwloc=&output=embed";
    }
}
