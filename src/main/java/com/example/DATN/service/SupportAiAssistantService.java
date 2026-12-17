package com.example.DATN.service;

import com.example.DATN.entity.Order;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.VoucherRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SupportAiAssistantService {

    private static final Logger log = LoggerFactory.getLogger(SupportAiAssistantService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Pattern ORDER_ID_PATTERN = Pattern.compile("(?:don(?:\\s+hang)?\\s*(?:so|ma)?\\s*#?|#)\\s*(\\d{1,9})");
    private static final Pattern RANGE_MILLION_PATTERN = Pattern.compile("(?:tu|khoang)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)?\\s*(?:den|toi|-)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)");
    private static final Pattern MAX_MILLION_PATTERN = Pattern.compile("(?:duoi|toi da|khong qua|nho hon|<=|<)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)");
    private static final Pattern MIN_MILLION_PATTERN = Pattern.compile("(?:tren|tu|hon|>=|>)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)");
    private static final Pattern AROUND_MILLION_PATTERN = Pattern.compile("(?:tam|khoang|quanh|gia)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)");

    private static final Set<String> BRAND_TOKENS = Set.of(
            "samsung", "sony", "lg", "panasonic", "electrolux", "daikin", "dreame",
            "roborock", "xiaomi", "philips", "kaadas", "ezviz", "bosch", "cuckoo",
            "delonghi", "dyson", "karofi", "sharp", "aqara", "bravia", "qrevo", "l10s",
            "oled", "qled", "jbl", "hitachi", "toshiba", "sanaky", "casper", "mitsubishi",
            "ecovacs", "deebot", "aosmith", "bespoke"
    );

    private static final Set<String> COLOR_TOKENS = Set.of(
            "den", "trang", "bac", "xam", "than", "chi", "kem", "be", "nau", "dong",
            "titan", "inox", "obsidian", "graphite", "guong", "nham", "su"
    );

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private VoucherRepository voucherRepository;

    @Autowired
    private StoreSettingRepository storeSettingRepository;

    @Autowired
    private SupportMessageRepository messageRepository;

    @Value("${app.support.ai.enabled:true}")
    private boolean aiEnabled = true;

    @Value("${app.support.ai.fallback-delay-seconds:0}")
    private int fallbackDelaySeconds = 0;

    @Value("${app.support.ai.gemini.api-key:}")
    private String geminiApiKey = "";

    @Value("${app.support.ai.gemini.model:gemini-2.5-flash}")
    private String geminiModel = "gemini-2.5-flash";

    @Value("${app.support.ai.gemini.timeout-ms:8000}")
    private int geminiTimeoutMs = 8000;

    public record AiReplyResult(String replyText, List<Product> recommendedProducts, String senderName, boolean usedGemini) {}

    public record BudgetFilter(BigDecimal minPrice, BigDecimal maxPrice) {
        public boolean isPresent() {
            return minPrice != null || maxPrice != null;
        }
    }

    private record LocalDecision(String replyText, boolean attachProductCards) {}

    public boolean isAiEnabled() {
        return aiEnabled;
    }

    public int getFallbackDelaySeconds() {
        return Math.max(0, fallbackDelaySeconds);
    }

    public boolean isGeminiConfigured() {
        return geminiApiKey != null && !geminiApiKey.trim().isEmpty();
    }

    public String getActiveModeLabel() {
        if (!aiEnabled) return "OFF";
        return isGeminiConfigured() ? "HYBRID_GEMINI" : "SMART_LOCAL";
    }

    public AiReplyResult generateReply(SupportTicket ticket, User customer, String rawContent) {
        String content = rawContent == null ? "" : rawContent.trim();
        String normalized = normalize(content);
        String padded = padWords(normalized);

        StoreSetting store = loadStoreSetting();
        List<Product> activeProducts = loadActiveProducts();
        List<Voucher> activeVouchers = loadActiveVouchers();
        List<Order> customerOrders = loadCustomerOrders(customer);
        BudgetFilter budget = extractBudget(normalized);
        List<Product> matchedProducts = matchProducts(activeProducts, normalized, padded, budget);

        LocalDecision localDecision = resolveLocalDecision(
                ticket, customer, content, normalized, padded, store,
                activeProducts, matchedProducts, activeVouchers, customerOrders, budget
        );

        List<Product> cardsToAttach = (localDecision.attachProductCards() && !matchedProducts.isEmpty())
                ? matchedProducts
                : List.of();

        // Lớp 1: Nếu đã cấu hình Gemini API Key, gọi Gemini kèm ngữ cảnh dữ liệu thật từ DB
        if (isGeminiConfigured()) {
            try {
                String prompt = buildGeminiPrompt(ticket, customer, content, store, activeProducts, matchedProducts, activeVouchers, customerOrders);
                String geminiReply = callGeminiApi(prompt);
                if (geminiReply != null && !geminiReply.isBlank()) {
                    return new AiReplyResult(
                            truncateForDb(geminiReply.trim()),
                            cardsToAttach,
                            "Trợ lý AI FlareHub",
                            true
                    );
                }
            } catch (Exception ex) {
                log.warn("Gemini API unavailable, falling back to Smart Local AI: {}", ex.getMessage());
            }
        }

        // Lớp 2: Smart Local AI trả lời đúng trọng tâm & đọc dữ liệu thật từ DB
        return new AiReplyResult(
                truncateForDb(localDecision.replyText()),
                cardsToAttach,
                "Trợ lý AI FlareHub",
                false
        );
    }

    private StoreSetting loadStoreSetting() {
        try {
            return storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new);
        } catch (Exception ex) {
            return new StoreSetting();
        }
    }

    private List<Product> loadActiveProducts() {
        try {
            List<Product> all = productRepository.findAll();
            if (all == null) return List.of();
            return all.stream()
                    .filter(p -> p != null && !Boolean.FALSE.equals(p.getIsActive()))
                    .toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<Voucher> loadActiveVouchers() {
        try {
            List<Voucher> all = voucherRepository.findAll();
            if (all == null) return List.of();
            LocalDateTime now = LocalDateTime.now();
            return all.stream()
                    .filter(v -> v != null && Boolean.TRUE.equals(v.getActive()))
                    .filter(v -> v.getQuantity() != null && (v.getUsedCount() == null || v.getUsedCount() < v.getQuantity()))
                    .filter(v -> v.getStartDate() == null || !now.isBefore(v.getStartDate()))
                    .filter(v -> v.getEndDate() == null || !now.isAfter(v.getEndDate()))
                    .toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<Order> loadCustomerOrders(User customer) {
        if (customer == null || customer.getUserID() == null) return List.of();
        try {
            List<Order> orders = orderRepository.findOrdersForCustomerOrBehalf(customer.getUserID());
            return orders != null ? orders : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private LocalDecision resolveLocalDecision(SupportTicket ticket,
                                               User customer,
                                               String rawContent,
                                               String normalized,
                                               String padded,
                                               StoreSetting store,
                                               List<Product> activeProducts,
                                               List<Product> matchedProducts,
                                               List<Voucher> activeVouchers,
                                               List<Order> customerOrders,
                                               BudgetFilter budget) {
        String staffName = (ticket != null && ticket.getAssignedStaff() != null)
                ? displayUserName(ticket.getAssignedStaff())
                : "nhân viên CSKH FlareHub";

        // 1. Hỏi danh tính AI / Bot hay nhân viên thật
        if (isBotIdentityIntent(padded)) {
            return new LocalDecision(
                    "Dạ đúng rồi ạ! Mình là Trợ lý AI của FLAREHUB, trực hỗ trợ bạn 24/7 ngay khi nhân viên chưa kịp phản hồi.\n"
                            + "• Hội thoại này cũng đang được phân công cho nhân viên " + staffName + " theo dõi và có thể vào hỗ trợ trực tiếp bất cứ lúc nào.\n"
                            + "Bạn đang cần mình giúp gì hôm nay ạ (tư vấn sản phẩm/màu sắc, kiểm tra đơn hàng, mã giảm giá hay bảo hành)?",
                    false
            );
        }

        // 2. Hỏi AI làm được gì / chức năng hỗ trợ
        if (hasAnyPhrase(padded, "lam duoc gi", "giup duoc gi", "ho tro duoc gi", "ho tro nhung gi",
                "co chuc nang gi", "ban biet gi", "hoi duoc gi")) {
            return new LocalDecision(
                    "Mình có thể hỗ trợ ngay lập tức cho bạn các việc sau tại FLAREHUB:\n"
                            + "• Tư vấn sản phẩm, lọc theo tầm giá, so sánh mẫu & kiểm tra tồn kho từng màu/phiên bản.\n"
                            + "• Tra cứu tình trạng đơn hàng của bạn & hướng dẫn hủy/đổi đơn.\n"
                            + "• Cung cấp mã giảm giá (voucher) đang hoạt động & hướng dẫn trả góp 0%.\n"
                            + "• Giải đáp bảo hành 12–24 tháng, 1 đổi 1 30 ngày, giao lắp 2H, địa chỉ & hotline cửa hàng.\n"
                            + "Bạn cần hỗ trợ mục nào cứ nhắn trực tiếp cho mình nhé!",
                    false
            );
        }

        // 3. Khách góp ý / phàn nàn AI trả lời chưa đúng ý
        if (hasAnyPhrase(padded, "tra loi linh tinh", "tra loi sai", "hoi mot dang", "hoi 1 dang",
                "tra loi 1 neo", "lac de", "khong dung y", "khong hieu", "noi lung tung")) {
            return new LocalDecision(
                    "Mình thành thật xin lỗi vì câu trả lời trước chưa đúng trọng tâm bạn cần!\n"
                            + "Bạn có thể nhắn ngắn gọn lại đúng vấn đề bạn đang cần (VD: tên sản phẩm cần xem, mã đơn hàng #..., hoặc lỗi đang gặp) để mình xử lý chính xác hơn, hoặc nhắn 'Gặp nhân viên' để " + staffName
                            + " trực tiếp hỗ trợ bạn ngay (Hotline: " + safeText(store.getPhone(), "1800.2097") + ").",
                    false
            );
        }

        // 4. Yêu cầu gặp nhân viên thật
        if (hasAnyPhrase(padded, "gap nhan vien", "noi chuyen voi nguoi", "nhan vien truc tiep",
                "gap admin", "gap tu van vien", "can nguoi ho tro", "chuyen nhan vien", "nguoi that")) {
            return new LocalDecision(
                    "Mình đã ưu tiên chuyển yêu cầu tới " + staffName + " để hỗ trợ bạn trực tiếp sớm nhất!\n"
                            + "• Hotline miễn cước: " + safeText(store.getPhone(), "1800.2097") + "\n"
                            + "• Giờ phục vụ: " + safeText(store.getOpeningHours(), "08:00 - 21:30") + "\n"
                            + "Bạn có thể để lại SĐT hoặc nội dung cần xử lý ngay tại đây để nhân viên phản hồi liền nhé.",
                    false
            );
        }

        // 5. Tra cứu đơn hàng / hủy đơn / vận chuyển đơn cụ thể
        if (isOrderIntent(normalized, padded)) {
            return new LocalDecision(buildOrderSupportReply(normalized, padded, customer, customerOrders, store), false);
        }

        // 6. Giỏ hàng & hướng dẫn đặt mua
        if (hasAnyPhrase(padded, "gio hang", "check gio", "kiem tra gio", "xem gio", "them vao gio", "cach dat hang", "cach mua hang")) {
            return new LocalDecision(
                    "Để kiểm tra giỏ hàng hoặc đặt mua nhanh tại FLAREHUB:\n"
                            + "1. Bấm nút 'Giỏ hàng' ở thanh công cụ ngay bên dưới khung chat để xem danh sách sản phẩm đã chọn.\n"
                            + "2. Bấm 'Thanh toán' để điền địa chỉ nhận hàng, nhập mã giảm giá và chọn thanh toán COD hoặc VNPay.\n"
                            + "Nếu bạn cần mình tìm sản phẩm theo tên hoặc tầm giá để thêm vào giỏ ngay, cứ nhắn nhé!",
                    false
            );
        }

        // 7. Mã giảm giá / Voucher / Khuyến mãi / Thu cũ đổi mới
        if (hasAnyPhrase(padded, "voucher", "ma giam", "ma giam gia", "khuyen mai", "uu dai", "giam gia", "thu cu", "doi moi")) {
            return new LocalDecision(buildVoucherReply(activeVouchers), false);
        }

        // 8. Thanh toán / Lỗi VNPay / Trả góp 0%
        if (hasAnyPhrase(padded, "thanh toan", "vnpay", "tra gop", "chuyen khoan", "momo", "vietqr", "cod", "loi thanh toan", "the tin dung")) {
            return new LocalDecision(buildPaymentReply(padded, store), false);
        }

        // 9. Bảo hành / Đổi trả / Sự cố sản phẩm / Khiếu nại
        if (hasAnyPhrase(padded, "bao hanh", "doi tra", "1 doi 1", "bi loi", "bi hong", "truc trac",
                "khong hoat dong", "khong len nguon", "khieu nai", "hoan tien", "sua chua", "loi san pham")) {
            return new LocalDecision(buildWarrantyReply(store, staffName), false);
        }

        // 10. Giao hàng & Lắp đặt
        if (hasAnyPhrase(padded, "giao hang", "van chuyen", "phi ship", "lap dat", "bao lau nhan", "ship", "giao nhanh")) {
            return new LocalDecision(
                    "Chính sách Giao hàng & Lắp đặt tại FLAREHUB:\n"
                            + "• Giao siêu tốc 2H khu vực nội thành, giao toàn quốc 1–3 ngày.\n"
                            + "• Miễn phí công lắp đặt & khảo sát tận nơi cho Tivi, Tủ lạnh, Máy giặt, Điều hòa.\n"
                            + "• Khách được kiểm tra ngoại quan & chạy thử trước khi thanh toán.\n"
                            + "Cần hẹn khung giờ giao lắp cụ thể, bạn ghi chú khi đặt đơn hoặc gọi " + safeText(store.getPhone(), "1800.2097") + " nhé!",
                    false
            );
        }

        // 11. Địa chỉ cửa hàng / Giờ mở cửa / Hotline / Liên hệ
        if (isStoreInfoIntent(padded)) {
            return new LocalDecision(
                    "Thông tin hệ thống " + safeText(store.getStoreName(), "FlareHub Flagship Store") + ":\n"
                            + "• Địa chỉ: " + safeText(store.getAddress(), "Số 134 Nguyễn Thái Học, Q.1, TP.HCM") + "\n"
                            + "• Giờ mở cửa: " + safeText(store.getOpeningHours(), "08:00 - 21:30") + "\n"
                            + "• Hotline mua hàng: " + safeText(store.getPhone(), "1800.2097") + "\n"
                            + "• Email CSKH: " + safeText(store.getEmail(), "cskh@flarehub.vn"),
                    false
            );
        }

        // 12. Tài khoản / Đăng nhập / Đánh giá / Yêu thích
        if (isAccountOrSiteFeatureIntent(padded)) {
            return new LocalDecision(buildAccountAndFeatureReply(padded, staffName, store), false);
        }

        // 13. Hỏi tổng quan shop bán gì / có những danh mục nào
        if (hasAnyPhrase(padded, "shop ban gi", "cua hang ban gi", "ban nhung gi", "co nhung danh muc nao",
                "danh muc nao", "co bao nhieu san pham", "co nhung mat hang nao")) {
            return new LocalDecision(buildCatalogOverviewReply(activeProducts), false);
        }

        // 14. Chào hỏi / Cảm ơn (chỉ khi không hỏi kèm sản phẩm cụ thể)
        if (hasAnyPhrase(padded, "cam on", "thank", "thanks", "tks", "ok shop", "tot qua", "tuyet voi", "da hieu")
                && matchedProducts.isEmpty() && !budget.isPresent()) {
            return new LocalDecision(
                    "Rất vui được hỗ trợ bạn! Nếu còn thắc mắc về sản phẩm, đơn hàng, mã giảm giá hay bảo hành, bạn cứ nhắn cho FLAREHUB bất cứ lúc nào nhé.",
                    false
            );
        }
        if (isGreetingIntent(padded) && matchedProducts.isEmpty() && !budget.isPresent() && !isExplicitProductQuery(padded)) {
            return new LocalDecision(
                    "Xin chào! Mình là Trợ lý AI của FLAREHUB, trực hỗ trợ 24/7 cùng " + staffName + ".\n"
                            + "Bạn đang cần mình hỗ trợ vấn đề nào ạ?\n"
                            + "• Tư vấn sản phẩm & phiên bản đa màu sắc theo tầm giá\n"
                            + "• Tra cứu đơn hàng, mã giảm giá, trả góp 0%\n"
                            + "• Bảo hành 12–24 tháng, 1 đổi 1 30 ngày & giao lắp tận nơi",
                    false
            );
        }

        // 15. So sánh sản phẩm
        if (hasAnyPhrase(padded, "so sanh", "nen mua", "khac nhau", "chon cai nao") && !matchedProducts.isEmpty()) {
            return new LocalDecision(buildComparisonReply(matchedProducts), true);
        }

        // 16. Tư vấn sản phẩm / Biến thể / Màu sắc / Giá / Tồn kho (CHỈ khi thật sự khớp sản phẩm hoặc có ý định mua/hỏi sản phẩm)
        if (!matchedProducts.isEmpty() || budget.isPresent() || isExplicitProductQuery(padded)) {
            return new LocalDecision(buildProductAdviceReply(normalized, padded, activeProducts, matchedProducts, budget), !matchedProducts.isEmpty());
        }

        // 17. Fallback hỏi lại đúng trọng tâm (KHÔNG bao giờ xả sản phẩm lạc đề!)
        return new LocalDecision(
                "Mình đã ghi nhận câu hỏi của bạn và cũng đã thông báo tới " + staffName + " để theo dõi cùng!\n"
                        + "Hiện câu hỏi hơi ngắn/chưa rõ chủ đề nên để trả lời đúng trọng tâm nhất, bạn cho mình biết bạn đang cần hỗ trợ về mục nào nhé:\n"
                        + "• Sản phẩm & giá/màu sắc (VD: 'Tivi 65 inch dưới 15 triệu', 'Nồi cơm màu đỏ')\n"
                        + "• Đơn hàng (VD: 'Kiểm tra đơn hàng của tôi')\n"
                        + "• Mã giảm giá, thanh toán, trả góp 0% hoặc bảo hành/đổi trả\n"
                        + "• Hoặc gọi trực tiếp Hotline " + safeText(store.getPhone(), "1800.2097") + " để gặp tư vấn viên.",
                false
        );
    }

    private String buildCatalogOverviewReply(List<Product> activeProducts) {
        Set<String> categories = new LinkedHashSet<>();
        for (Product p : activeProducts) {
            if (p.getCategory() != null && p.getCategory().getCategoryName() != null) {
                categories.add(p.getCategory().getCategoryName());
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Hiện tại FLAREHUB đang phân phối ").append(activeProducts.size())
                .append(" sản phẩm chính hãng thuộc ").append(categories.size()).append(" danh mục:\n");
        for (String cat : categories) {
            sb.append("• ").append(cat).append("\n");
        }
        sb.append("Bạn đang quan tâm nhóm sản phẩm nào hoặc tầm ngân sách bao nhiêu để mình gợi ý đúng mẫu kèm màu sắc & giá tốt nhất nhé!");
        return sb.toString();
    }

    private String buildAccountAndFeatureReply(String padded, String staffName, StoreSetting store) {
        if (hasAnyPhrase(padded, "danh gia", "review", "binh luan")) {
            return "Bạn có thể xem toàn bộ đánh giá của khách hàng hoặc viết đánh giá sản phẩm tại trang chi tiết sản phẩm hoặc mục Đánh giá (/reviews). Lưu ý bạn cần đăng nhập tài khoản để gửi đánh giá nhé!";
        }
        if (hasAnyPhrase(padded, "yeu thich", "wishlist", "luu san pham")) {
            return "Để xem các sản phẩm bạn đã thả tim lưu lại, hãy bấm vào mục 'Yêu thích' trên thanh menu (/wishlist). Bạn có thể thêm trực tiếp sản phẩm yêu thích vào giỏ hàng từ đó luôn nhé!";
        }
        return "Hỗ trợ tài khoản FLAREHUB:\n"
                + "• Đăng nhập / Đăng ký tài khoản tại mục 'Đăng nhập' (/auth/login).\n"
                + "• Quản lý thông tin cá nhân & sổ địa chỉ giao hàng tại mục 'Hồ sơ' (/profile).\n"
                + "• Nếu tài khoản bị khóa hoặc quên mật khẩu, bạn nhắn tên đăng nhập / email tại đây để " + staffName
                + " hỗ trợ, hoặc gọi CSKH " + safeText(store.getPhone(), "1800.2097") + ".";
    }

    private String buildOrderSupportReply(String normalized, String padded, User customer, List<Order> orders, StoreSetting store) {
        boolean cancelRequest = hasAnyPhrase(padded, "huy don", "huy hang", "khong mua nua");
        if (customer == null) {
            return "Để kiểm tra chính xác tình trạng đơn hàng của bạn, vui lòng đăng nhập tài khoản tại mục 'Đăng nhập' (/auth/login) rồi nhắn lại 'Kiểm tra đơn hàng' nhé.\n"
                    + (cancelRequest
                    ? "Nếu bạn cần hủy đơn gấp khi chưa đăng nhập, hãy nhắn mã đơn + SĐT đặt hàng hoặc gọi ngay " + safeText(store.getPhone(), "1800.2097") + " để nhân viên xử lý kịp thời."
                    : "Nếu bạn cần tra cứu nhanh qua tổng đài, hãy gửi kèm mã đơn (#...) hoặc gọi " + safeText(store.getPhone(), "1800.2097") + " để nhân viên kiểm tra giúp bạn.");
        }

        if (orders.isEmpty()) {
            return "Mình đã kiểm tra tài khoản " + displayUserName(customer) + " nhưng hiện chưa thấy đơn hàng nào.\n"
                    + "Bạn có thể chọn sản phẩm từ khung chat này hoặc bấm nút 'Giỏ hàng' để hoàn tất đặt mua nhé!";
        }

        Matcher m = ORDER_ID_PATTERN.matcher(normalized);
        if (m.find()) {
            Integer requestedId = Integer.valueOf(m.group(1));
            Order found = orders.stream()
                    .filter(o -> requestedId.equals(o.getOrderID()))
                    .findFirst()
                    .orElse(null);
            if (found != null) {
                StringBuilder sb = new StringBuilder();
                sb.append("Thông tin đơn hàng #").append(found.getOrderID()).append(" của bạn:\n");
                sb.append("• Trạng thái: ").append(translateOrderStatus(found.getStatus())).append("\n");
                sb.append("• Tổng thanh toán: ").append(formatVnd(found.getTotalAmount())).append("\n");
                if (found.getOrderDate() != null) {
                    sb.append("• Ngày đặt: ").append(found.getOrderDate().format(DATE_FMT)).append("\n");
                }
                if (found.getShippingAddress() != null && !found.getShippingAddress().isBlank()) {
                    sb.append("• Giao tới: ").append(found.getShippingAddress()).append("\n");
                }
                if (cancelRequest) {
                    if ("PENDING".equalsIgnoreCase(found.getStatus()) || "PENDING_CONFIRMATION".equalsIgnoreCase(found.getStatus())) {
                        sb.append("→ Đơn đang ở trạng thái chờ xử lý, bạn có thể vào mục 'Đơn hàng của tôi' (/orders/history) để hủy ngay hoặc nhắn 'Xác nhận hủy đơn #")
                                .append(found.getOrderID()).append("' để nhân viên hỗ trợ.");
                    } else {
                        sb.append("→ Đơn hiện ở trạng thái '").append(translateOrderStatus(found.getStatus()))
                                .append("' nên không thể tự hủy online. Vui lòng gọi ").append(safeText(store.getPhone(), "1800.2097")).append(" để CSKH hỗ trợ.");
                    }
                } else {
                    sb.append("Bạn có thể xem chi tiết đầy đủ tại mục 'Đơn hàng' (/orders/history).");
                }
                return sb.toString();
            }
            return "Mình không tìm thấy đơn #" + requestedId + " trong tài khoản " + displayUserName(customer)
                    + ". Hiện bạn có " + orders.size() + " đơn gần nhất (mới nhất là đơn #" + orders.get(0).getOrderID()
                    + " — " + translateOrderStatus(orders.get(0).getStatus()) + "). Bạn kiểm tra lại mã đơn giúp mình nhé!";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Mình đã tra cứu các đơn hàng gần nhất của ").append(displayUserName(customer)).append(":\n");
        int limit = Math.min(3, orders.size());
        for (int i = 0; i < limit; i++) {
            Order o = orders.get(i);
            sb.append("• Đơn #").append(o.getOrderID())
                    .append(" — ").append(translateOrderStatus(o.getStatus()))
                    .append(" · ").append(formatVnd(o.getTotalAmount()));
            if (o.getOrderDate() != null) {
                sb.append(" (").append(o.getOrderDate().format(DATE_FMT)).append(")");
            }
            sb.append("\n");
        }
        if (cancelRequest) {
            sb.append("Bạn có thể tự hủy đơn khi đơn còn ở trạng thái 'Chờ xác nhận / Đang chuẩn bị hàng' trong mục Đơn hàng (/orders/history).");
        } else {
            sb.append("Nhắn kèm mã đơn (VD: 'Kiểm tra đơn #").append(orders.get(0).getOrderID()).append("') nếu bạn muốn xem chi tiết địa chỉ & hỗ trợ cụ thể!");
        }
        return sb.toString();
    }

    private String buildVoucherReply(List<Voucher> activeVouchers) {
        StringBuilder sb = new StringBuilder();
        if (activeVouchers.isEmpty()) {
            sb.append("Hiện tại hệ thống chưa có mã voucher công khai nào đang mở, nhưng FLAREHUB đang có:\n");
        } else {
            sb.append("Các mã giảm giá FLAREHUB đang áp dụng ngay hôm nay:\n");
            int count = Math.min(5, activeVouchers.size());
            for (int i = 0; i < count; i++) {
                Voucher v = activeVouchers.get(i);
                String discountDesc = "PERCENT".equalsIgnoreCase(v.getDiscountType())
                        ? ("Giảm " + stripTrailingZeros(v.getDiscountValue()) + "%"
                        + (v.getMaxDiscount() != null ? " (tối đa " + formatVnd(v.getMaxDiscount()) + ")" : ""))
                        : ("Giảm " + formatVnd(v.getDiscountValue()));
                sb.append("• Mã ").append(v.getCode()).append(": ").append(discountDesc);
                if (v.getMinOrderAmount() != null && v.getMinOrderAmount().compareTo(BigDecimal.ZERO) > 0) {
                    sb.append(" — đơn từ ").append(formatVnd(v.getMinOrderAmount()));
                }
                sb.append("\n");
            }
        }
        sb.append("• Ưu đãi thêm: Thu cũ đổi mới trợ giá đến 2.500.000 ₫ & Trả góp 0% lãi suất.\n");
        sb.append("Bạn chỉ cần nhập mã tại bước Thanh toán để hệ thống tự trừ tiền nhé!");
        return sb.toString();
    }

    private String buildPaymentReply(String padded, StoreSetting store) {
        if (hasAnyPhrase(padded, "tra gop")) {
            return "Chương trình Trả góp 0% lãi suất tại FLAREHUB:\n"
                    + "• Áp dụng cho sản phẩm từ 3.000.000 ₫ (kỳ hạn linh hoạt 6 – 12 tháng).\n"
                    + "• Thủ tục duyệt nhanh 5 phút qua thẻ tín dụng Visa/Master/JCB hoặc công ty tài chính.\n"
                    + "• Mức góp mỗi tháng hiển thị ngay trong trang chi tiết từng biến thể sản phẩm.\n"
                    + "Bạn muốn xem mức trả góp cho mẫu sản phẩm nào, nhắn tên để mình tính giúp ngay nhé!";
        }
        if (hasAnyPhrase(padded, "loi", "khong duoc", "that bai", "tru tien", "khong thanh toan")) {
            return "Nếu bạn gặp sự cố khi thanh toán VNPay / online, hãy thử nhanh 3 bước sau:\n"
                    + "1. Kiểm tra hạn mức giao dịch online, mã OTP ngân hàng và không tải lại trang khi cổng VNPay đang xử lý.\n"
                    + "2. Vào mục 'Đơn hàng' (/orders/history) để kiểm tra xem đơn đã ghi nhận thanh toán chưa.\n"
                    + "3. Bạn có thể chọn thanh toán khi nhận hàng (COD) để giữ hàng ngay lập tức.\n"
                    + "Nếu tài khoản đã bị trừ tiền nhưng đơn chưa cập nhật, nhắn mã đơn tại đây hoặc gọi "
                    + safeText(store.getPhone(), "1800.2097") + " để bộ phận kế toán đối soát và xử lý ngay!";
        }
        return "FLAREHUB hỗ trợ đầy đủ các hình thức thanh toán an toàn:\n"
                + "• Thanh toán khi nhận hàng (COD) — kiểm tra hàng trước khi trả tiền.\n"
                + "• Thanh toán trực tuyến qua cổng VNPay, VietQR, MoMo, thẻ Visa / MasterCard.\n"
                + "• Hỗ trợ trả góp 0% lãi suất duyệt hồ sơ trong 5 phút.\n"
                + "Bạn cần hỗ trợ thanh toán đơn hàng nào cứ nhắn mình nhé!";
    }

    private String buildWarrantyReply(StoreSetting store, String staffName) {
        return "FLAREHUB cam kết đồng hành xử lý nhanh mọi sự cố sản phẩm cho bạn:\n"
                + "• 1 đổi 1 trong 30 ngày nếu sản phẩm phát sinh lỗi từ nhà sản xuất.\n"
                + "• Bảo hành chính hãng 12 – 24 tháng (hỗ trợ kỹ thuật tận nơi cho Tivi, Tủ lạnh, Máy giặt, Điều hòa).\n"
                + "• Để được xử lý nhanh nhất, bạn vui lòng nhắn giúp mình: (1) Mã đơn hàng hoặc SĐT mua hàng, (2) Tên sản phẩm & tình trạng lỗi đang gặp.\n"
                + "Thông tin sẽ được chuyển thẳng tới " + staffName + " và tổng đài Kỹ thuật 1800.2064 (hoặc " + safeText(store.getPhone(), "1800.2097") + ").";
    }

    private String buildComparisonReply(List<Product> matched) {
        StringBuilder sb = new StringBuilder("Mình tóm tắt nhanh để bạn dễ so sánh và chọn mẫu phù hợp nhất:\n");
        for (Product p : matched) {
            int variantCount = p.getVariants() != null ? p.getVariants().size() : 0;
            sb.append("• ").append(p.getName()).append(": từ ").append(formatVnd(p.getMinPrice()));
            if (p.getMaxPrice() != null && p.getMinPrice() != null && p.getMaxPrice().compareTo(p.getMinPrice()) > 0) {
                sb.append(" – ").append(formatVnd(p.getMaxPrice()));
            }
            sb.append(" (").append(variantCount).append(" phiên bản, còn ").append(p.getTotalVariantStock()).append(" sp)\n");
        }
        sb.append("Bạn có thể chọn trực tiếp phiên bản/màu sắc ngay trên thẻ sản phẩm bên dưới để xem giá chính xác và thêm vào giỏ hàng!");
        return sb.toString();
    }

    private String buildProductAdviceReply(String normalized,
                                           String padded,
                                           List<Product> activeProducts,
                                           List<Product> matched,
                                           BudgetFilter budget) {
        if (matched.isEmpty()) {
            if (budget.isPresent()) {
                return "Hiện tại mình chưa tìm thấy mẫu khớp đúng khoảng giá bạn yêu cầu trong danh mục đang bán. "
                        + "Bạn có thể mở rộng ngân sách một chút hoặc cho mình biết loại thiết bị bạn cần (Tivi, Tủ lạnh, Máy giặt, Điều hòa, Bếp từ, Nồi cơm, Robot hút bụi...) để mình lọc mẫu sát nhất nhé!";
            }
            return "FLAREHUB hiện có " + activeProducts.size()
                    + " sản phẩm chính hãng thuộc 8 danh mục (Tivi, Tủ lạnh, Máy giặt/sấy, Điều hòa, Robot hút bụi, Gia dụng nhà bếp, Lọc khí & Chăm sóc sức khỏe, An ninh thông minh). "
                    + "Bạn đang quan tâm dòng thiết bị nào và tầm giá bao nhiêu để mình gợi ý đúng mẫu đang sẵn hàng nhé!";
        }

        StringBuilder sb = new StringBuilder();
        if (budget.isPresent()) {
            sb.append("Dựa theo tầm giá bạn cần, FLAREHUB gợi ý các mẫu phù hợp đang sẵn hàng:\n");
        } else {
            sb.append("Dưới đây là sản phẩm phù hợp tại FLAREHUB kèm giá & tồn kho mới nhất:\n");
        }

        for (Product p : matched) {
            sb.append("• ").append(p.getName());
            ProductVariant bestVariant = findBestMatchingVariant(p, normalized, budget);
            if (bestVariant != null) {
                sb.append(" — phiên bản ").append(bestVariant.getVariantName())
                        .append(": ").append(formatVnd(bestVariant.getPrice()))
                        .append(bestVariant.getStock() != null && bestVariant.getStock() > 0
                                ? " (còn " + bestVariant.getStock() + " sp)"
                                : " (tạm hết hàng)");
            } else {
                sb.append(" — giá từ ").append(formatVnd(p.getMinPrice()))
                        .append(" (còn ").append(p.getTotalVariantStock()).append(" sp)");
            }
            sb.append("\n");
        }
        sb.append("Bạn có thể đổi phiên bản/màu sắc và bấm 'Thêm vào giỏ' trực tiếp ngay ở thẻ sản phẩm bên dưới!");
        return sb.toString();
    }

    List<Product> matchProducts(List<Product> activeProducts, String normalized, String padded, BudgetFilter budget) {
        if (activeProducts == null || activeProducts.isEmpty()) return List.of();

        // Không tự động tìm sản phẩm cho các câu hỏi hội thoại / danh tính / chính sách thuần túy
        if (isBotIdentityIntent(padded)
                || hasAnyPhrase(padded, "lam duoc gi", "giup duoc gi", "ho tro duoc gi", "tra loi linh tinh", "tra loi sai", "hoi mot dang", "hoi 1 dang")) {
            return List.of();
        }

        List<String> queryTokens = extractMeaningfulTokens(normalized);
        List<AbstractMap.SimpleEntry<Product, Integer>> scored = new ArrayList<>();

        for (Product p : activeProducts) {
            if (!matchesBudget(p, budget)) continue;

            String nameNorm = normalize(p.getName());
            String namePadded = padWords(nameNorm);
            Set<String> nameWords = toWordSet(nameNorm);

            String catNorm = (p.getCategory() != null) ? normalize(p.getCategory().getCategoryName()) : "";
            String catPadded = padWords(catNorm);
            Set<String> catWords = toWordSet(catNorm);

            StringBuilder variantBlob = new StringBuilder();
            if (p.getVariants() != null) {
                for (ProductVariant v : p.getVariants()) {
                    variantBlob.append(' ').append(normalize(v.getVariantName()))
                            .append(' ').append(normalize(v.getAttributeColor()))
                            .append(' ').append(normalize(v.getAttributeSize()));
                }
            }
            Set<String> variantWords = toWordSet(variantBlob.toString());

            int score = 0;
            // Alias boosting theo cụm từ nguyên vẹn (whole-phrase boundary — không bao giờ khớp nhầm trong từ khác!)
            if (hasAnyPhrase(padded, "tivi", "tv", "oled", "qled") && hasAnyPhrase(namePadded + catPadded, "tivi", "tv", "oled", "qled")) score += 10;
            if (hasAnyPhrase(padded, "tu lanh", "tu dong", "ngan dong", "side by side") && hasAnyPhrase(namePadded + catPadded, "tu lanh", "tu dong", "side by side")) score += 10;
            if (hasAnyPhrase(padded, "may giat", "may say", "giat say") && hasAnyPhrase(namePadded + catPadded, "may giat", "may say")) score += 10;
            if (hasAnyPhrase(padded, "dieu hoa", "may lanh", "btu", "hp") && hasAnyPhrase(namePadded + catPadded, "dieu hoa")) score += 10;
            if (hasAnyPhrase(padded, "robot", "hut bui", "lau nha") && hasAnyPhrase(namePadded + catPadded, "robot", "hut bui")) score += 10;
            if (hasAnyPhrase(padded, "loa", "soundbar", "loa thanh", "am thanh") && hasAnyPhrase(namePadded, "loa", "soundbar")) score += 10;
            if (hasAnyPhrase(padded, "loc khong khi", "loc khi", "bui min") && hasAnyPhrase(namePadded + catPadded, "loc khong khi", "loc khi")) score += 10;
            if (hasAnyPhrase(padded, "noi chien", "chien khong dau") && hasAnyPhrase(namePadded, "noi chien")) score += 10;
            if (hasAnyPhrase(padded, "bep tu", "bep dien", "bep doi") && hasAnyPhrase(namePadded, "bep tu")) score += 10;
            if (hasAnyPhrase(padded, "noi com", "cao tan") && hasAnyPhrase(namePadded, "noi com")) score += 10;
            if (hasAnyPhrase(padded, "may rua bat", "rua bat", "rua chen") && hasAnyPhrase(namePadded, "rua bat")) score += 10;
            if (hasAnyPhrase(padded, "lo vi song", "vi song") && hasAnyPhrase(namePadded, "lo vi song")) score += 10;
            if (hasAnyPhrase(padded, "lo nuong", "nuong am tu") && hasAnyPhrase(namePadded, "lo nuong")) score += 10;
            if (hasAnyPhrase(padded, "ca phe", "pha ca phe", "espresso", "latte") && hasAnyPhrase(namePadded, "ca phe")) score += 10;
            if (hasAnyPhrase(padded, "quat", "khong canh", "quat dung") && hasAnyPhrase(namePadded, "quat")) score += 10;
            if (hasAnyPhrase(padded, "loc nuoc", "may loc nuoc", "nong lanh") && hasAnyPhrase(namePadded, "loc nuoc")) score += 10;
            if (hasAnyPhrase(padded, "tam nuoc", "rang mieng") && hasAnyPhrase(namePadded, "tam nuoc")) score += 10;
            if (hasAnyPhrase(padded, "hut am", "nom am") && hasAnyPhrase(namePadded, "hut am")) score += 10;
            if (hasAnyPhrase(padded, "chuong cua", "chuong man hinh") && hasAnyPhrase(namePadded, "chuong cua")) score += 10;
            if (hasAnyPhrase(padded, "cong tac", "cam bien", "hub") && hasAnyPhrase(namePadded, "hub", "cam bien")) score += 10;
            if (hasAnyPhrase(padded, "khoa cua", "khoa van tay", "smart lock", "face id") && hasAnyPhrase(namePadded, "khoa")) score += 10;
            if (hasAnyPhrase(padded, "camera", "giam sat", "an ninh") && hasAnyPhrase(namePadded + catPadded, "camera", "an ninh")) score += 10;
            if (hasAnyPhrase(padded, "nha bep", "gia dung bep") && hasAnyPhrase(catPadded, "nha bep")) score += 9;

            // Whole-word token matching (tuyệt đối không dùng substring .contains() để tránh 'ai' khớp 'ngoai'!)
            for (String t : queryTokens) {
                if (BRAND_TOKENS.contains(t) && nameWords.contains(t)) {
                    score += 10;
                } else if (COLOR_TOKENS.contains(t) && variantWords.contains(t)) {
                    score += 4;
                } else if (t.length() >= 3) {
                    if (nameWords.contains(t)) score += 4;
                    else if (catWords.contains(t)) score += 3;
                    else if (variantWords.contains(t)) score += 2;
                } else if (t.matches("\\d{2}")) {
                    // Hỗ trợ kích thước như "43", "55", "65", "75", "16", "20"
                    if (variantWords.contains(t) || nameWords.contains(t)) score += 3;
                }
            }

            // Chỉ chấp nhận kết quả thực sự liên quan (score >= 6, hoặc >= 4 khi có kèm ngân sách/từ khóa hỏi màu)
            int minThreshold = (budget.isPresent() || hasAnyPhrase(padded, "mau", "phien ban", "bien the")) ? 4 : 6;
            if (score >= minThreshold) {
                scored.add(new AbstractMap.SimpleEntry<>(p, score));
            }
        }

        if (!scored.isEmpty()) {
            boolean preferCheapest = hasAnyPhrase(padded, "re nhat", "gia re", "tiet kiem");
            boolean preferPremium = hasAnyPhrase(padded, "cao cap", "xin nhat", "dat nhat", "flagship");
            scored.sort((a, b) -> {
                int cmp = Integer.compare(b.getValue(), a.getValue());
                if (cmp != 0) return cmp;
                if (preferCheapest) return safePrice(a.getKey().getMinPrice()).compareTo(safePrice(b.getKey().getMinPrice()));
                if (preferPremium) return safePrice(b.getKey().getMaxPrice()).compareTo(safePrice(a.getKey().getMaxPrice()));
                return Integer.compare(b.getKey().getTotalVariantStock(), a.getKey().getTotalVariantStock());
            });
            return scored.stream().limit(3).map(AbstractMap.SimpleEntry::getKey).toList();
        }

        // Chỉ trả top gợi ý chung khi khách thực sự yêu cầu gợi ý / lọc theo ngân sách / hỏi sản phẩm nổi bật
        if (budget.isPresent() || hasAnyPhrase(padded, "goi y san pham", "goi y sp", "san pham noi bat",
                "san pham ban chay", "ban chay nhat", "re nhat", "dat nhat", "tu van mua")) {
            List<Product> filtered = activeProducts.stream()
                    .filter(p -> matchesBudget(p, budget))
                    .toList();
            if (hasAnyPhrase(padded, "re nhat", "gia re", "tiet kiem")) {
                return filtered.stream()
                        .sorted(Comparator.comparing(p -> safePrice(p.getMinPrice())))
                        .limit(3)
                        .toList();
            }
            if (hasAnyPhrase(padded, "dat nhat", "cao cap", "xin nhat")) {
                return filtered.stream()
                        .sorted(Comparator.comparing((Product p) -> safePrice(p.getMaxPrice())).reversed())
                        .limit(3)
                        .toList();
            }
            return filtered.stream().limit(3).toList();
        }

        return List.of();
    }

    private ProductVariant findBestMatchingVariant(Product p, String normalized, BudgetFilter budget) {
        if (p.getVariants() == null || p.getVariants().isEmpty()) return null;
        List<String> tokens = extractMeaningfulTokens(normalized);
        ProductVariant best = null;
        int bestScore = 0;

        for (ProductVariant v : p.getVariants()) {
            if (budget.isPresent() && !priceMatchesBudget(v.getPrice(), budget)) continue;
            Set<String> vWords = toWordSet(normalize(v.getVariantName() + " " + v.getAttributeColor() + " " + v.getAttributeSize()));
            int score = 0;
            for (String t : tokens) {
                if (vWords.contains(t)) {
                    score += COLOR_TOKENS.contains(t) ? 5 : 4;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = v;
            }
        }
        if (best != null) return best;
        if (budget.isPresent()) {
            return p.getVariants().stream()
                    .filter(v -> priceMatchesBudget(v.getPrice(), budget))
                    .min(Comparator.comparing(v -> safePrice(v.getPrice())))
                    .orElse(null);
        }
        return p.getVariants().stream()
                .filter(v -> Boolean.TRUE.equals(v.getIsDefault()))
                .findFirst()
                .orElse(p.getVariants().get(0));
    }

    BudgetFilter extractBudget(String normalized) {
        Matcher range = RANGE_MILLION_PATTERN.matcher(normalized);
        if (range.find()) {
            BigDecimal a = parseMillion(range.group(1));
            BigDecimal b = parseMillion(range.group(2));
            return a.compareTo(b) <= 0 ? new BudgetFilter(a, b) : new BudgetFilter(b, a);
        }
        Matcher maxM = MAX_MILLION_PATTERN.matcher(normalized);
        if (maxM.find()) {
            return new BudgetFilter(null, parseMillion(maxM.group(1)));
        }
        Matcher minM = MIN_MILLION_PATTERN.matcher(normalized);
        if (minM.find()) {
            return new BudgetFilter(parseMillion(minM.group(1)), null);
        }
        Matcher around = AROUND_MILLION_PATTERN.matcher(normalized);
        if (around.find()) {
            BigDecimal center = parseMillion(around.group(1));
            BigDecimal margin = center.multiply(new BigDecimal("0.25"));
            return new BudgetFilter(center.subtract(margin).max(BigDecimal.ZERO), center.add(margin));
        }
        return new BudgetFilter(null, null);
    }

    private BigDecimal parseMillion(String raw) {
        String clean = raw.replace(',', '.');
        return new BigDecimal(clean).multiply(new BigDecimal("1000000"));
    }

    private boolean matchesBudget(Product p, BudgetFilter budget) {
        if (!budget.isPresent()) return true;
        if (p.getVariants() != null && !p.getVariants().isEmpty()) {
            return p.getVariants().stream().anyMatch(v -> priceMatchesBudget(v.getPrice(), budget));
        }
        return priceMatchesBudget(p.getMinPrice(), budget);
    }

    private boolean priceMatchesBudget(BigDecimal price, BudgetFilter budget) {
        if (price == null) return false;
        if (budget.minPrice() != null && price.compareTo(budget.minPrice()) < 0) return false;
        if (budget.maxPrice() != null && price.compareTo(budget.maxPrice()) > 0) return false;
        return true;
    }

    private String buildGeminiPrompt(SupportTicket ticket,
                                     User customer,
                                     String userMessage,
                                     StoreSetting store,
                                     List<Product> activeProducts,
                                     List<Product> matchedProducts,
                                     List<Voucher> activeVouchers,
                                     List<Order> customerOrders) {
        StringBuilder sb = new StringBuilder();
        sb.append("Bạn là Trợ lý AI CSKH chính thức của siêu thị điện máy & Smart Home FLAREHUB (Việt Nam).\n");
        sb.append("Nhiệm vụ: Trả lời trực tiếp, đúng trọng tâm câu hỏi của khách hàng bằng tiếng Việt tự nhiên, lịch sự, tối đa 140 từ. ");
        sb.append("Nếu khách chỉ hỏi chuyện bình thường (VD: hỏi bạn là AI à, chào hỏi) thì trả lời đúng câu hỏi đó, KHÔNG tự tiện liệt kê sản phẩm nếu khách không hỏi mua.\n");
        sb.append("Không bịa đặt giá, tồn kho, mã giảm giá hoặc trạng thái đơn hàng. Chỉ dùng gạch đầu dòng • khi cần liệt kê.\n\n");

        sb.append("[THÔNG TIN CỬA HÀNG]\n");
        sb.append("Tên: ").append(safeText(store.getStoreName(), "FlareHub")).append("\n");
        sb.append("Địa chỉ: ").append(safeText(store.getAddress(), "")).append("\n");
        sb.append("Hotline: ").append(safeText(store.getPhone(), "1800.2097")).append(" | Email: ").append(safeText(store.getEmail(), "cskh@flarehub.vn")).append("\n");
        sb.append("Giờ mở cửa: ").append(safeText(store.getOpeningHours(), "08:00 - 21:30")).append("\n");
        sb.append("Chính sách: Chính hãng 100%, bảo hành 12-24 tháng, 1 đổi 1 trong 30 ngày lỗi NSX, giao siêu tốc 2H miễn phí lắp đặt Tivi/Tủ lạnh/Máy giặt/Điều hòa, trả góp 0% duyệt 5 phút, thu cũ đổi mới trợ giá 2.5tr, thanh toán COD/VNPay/VietQR/MoMo.\n\n");

        if (!matchedProducts.isEmpty()) {
            sb.append("[SẢN PHẨM LIÊN QUAN TRONG KHO]\n");
            for (Product p : matchedProducts) {
                sb.append("- ").append(p.getName()).append(" (").append(formatVnd(p.getMinPrice())).append(" - ").append(formatVnd(p.getMaxPrice()))
                        .append(", tổng kho: ").append(p.getTotalVariantStock()).append(")");
                if (p.getVariants() != null && !p.getVariants().isEmpty()) {
                    sb.append(" | Biến thể: ");
                    int vLim = Math.min(5, p.getVariants().size());
                    for (int i = 0; i < vLim; i++) {
                        ProductVariant v = p.getVariants().get(i);
                        if (i > 0) sb.append("; ");
                        sb.append(v.getVariantName()).append(" ").append(formatVnd(v.getPrice())).append(" (kho ").append(v.getStock()).append(")");
                    }
                }
                sb.append("\n");
            }
        }

        if (!activeVouchers.isEmpty()) {
            sb.append("\n[MÃ GIẢM GIÁ ĐANG HOẠT ĐỘNG]\n");
            for (Voucher v : activeVouchers.stream().limit(5).toList()) {
                sb.append("- ").append(v.getCode()).append(": ").append(v.getDiscountType()).append(" ")
                        .append(stripTrailingZeros(v.getDiscountValue())).append(", đơn tối thiểu ").append(formatVnd(v.getMinOrderAmount())).append("\n");
            }
        }

        if (customer != null && !customerOrders.isEmpty()) {
            sb.append("\n[ĐƠN HÀNG CỦA KHÁCH ĐANG ĐĂNG NHẬP: ").append(displayUserName(customer)).append("]\n");
            for (Order o : customerOrders.stream().limit(4).toList()) {
                sb.append("- Đơn #").append(o.getOrderID()).append(": ").append(translateOrderStatus(o.getStatus()))
                        .append(", tổng ").append(formatVnd(o.getTotalAmount())).append("\n");
            }
        } else {
            sb.append("\n[KHÁCH HÀNG]: ").append(customer != null ? displayUserName(customer) + " (chưa có đơn hàng)" : "Khách vãng lai (chưa đăng nhập)").append("\n");
        }

        if (ticket != null && ticket.getTicketID() != null) {
            try {
                List<SupportMessage> history = messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(ticket.getTicketID());
                if (history != null && !history.isEmpty()) {
                    sb.append("\n[HỘI THOẠI GẦN ĐÂY]\n");
                    int start = Math.max(0, history.size() - 6);
                    for (int i = start; i < history.size(); i++) {
                        SupportMessage m = history.get(i);
                        sb.append(m.getSenderType()).append(": ").append(m.getContent()).append("\n");
                    }
                }
            } catch (Exception ignored) {
            }
        }

        sb.append("\n[CÂU HỎI HIỆN TẠI CỦA KHÁCH]\n").append(userMessage);
        return sb.toString();
    }

    protected String callGeminiApi(String prompt) throws Exception {
        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + geminiModel.trim() + ":generateContent";
        String requestBody = "{\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":" + toJsonString(prompt) + "}]}],"
                + "\"generationConfig\":{\"temperature\":0.35,\"maxOutputTokens\":450}}";

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.max(2000, geminiTimeoutMs)))
                .build();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofMillis(Math.max(2000, geminiTimeoutMs)))
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("x-goog-api-key", geminiApiKey.trim())
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Gemini HTTP " + response.statusCode());
        }
        return extractGeminiText(response.body());
    }

    static String extractGeminiText(String json) {
        if (json == null || json.isBlank()) return null;
        int candidatesIdx = json.indexOf("\"candidates\"");
        if (candidatesIdx < 0) return null;
        int textKeyIdx = json.indexOf("\"text\"", candidatesIdx);
        if (textKeyIdx < 0) return null;
        int colonIdx = json.indexOf(':', textKeyIdx + 6);
        if (colonIdx < 0) return null;
        int firstQuote = json.indexOf('"', colonIdx + 1);
        if (firstQuote < 0) return null;

        StringBuilder out = new StringBuilder();
        boolean escape = false;
        for (int i = firstQuote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escape) {
                switch (c) {
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case '"' -> out.append('"');
                    case '\\' -> out.append('\\');
                    case '/' -> out.append('/');
                    case 'u' -> {
                        if (i + 4 < json.length()) {
                            String hex = json.substring(i + 1, i + 5);
                            try {
                                out.append((char) Integer.parseInt(hex, 16));
                                i += 4;
                            } catch (NumberFormatException ignored) {
                                out.append("\\u");
                            }
                        }
                    }
                    default -> out.append(c);
                }
                escape = false;
            } else if (c == '\\') {
                escape = true;
            } else if (c == '"') {
                return out.toString();
            } else {
                out.append(c);
            }
        }
        return null;
    }

    private static String toJsonString(String value) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private boolean isBotIdentityIntent(String padded) {
        return hasAnyPhrase(padded,
                "tro ly ai", "ban la ai", "ban la bot", "ban la robot", "la ai a", "la ai ha",
                "la ai vay", "la bot a", "la bot ha", "la nguoi hay ai", "nhan vien hay ai",
                "ai dang tra loi", "ban ten gi", "may la ai", "day la ai", "day la bot",
                "tu dong tra loi", "chatbot");
    }

    private boolean isOrderIntent(String normalized, String padded) {
        return hasAnyPhrase(padded, "don hang", "kiem tra don", "tra cuu don", "ma don",
                "tinh trang don", "don cua toi", "huy don", "bao gio giao don")
                || ORDER_ID_PATTERN.matcher(normalized).find();
    }

    private boolean isExplicitProductQuery(String padded) {
        return hasAnyPhrase(padded,
                "tu van mua", "goi y san pham", "goi y sp", "mua san pham", "gia bao nhieu",
                "bao nhieu tien", "con hang khong", "co mau nao", "san pham noi bat", "san pham ban chay",
                "tivi", "tv", "oled", "qled", "tu lanh", "tu dong", "may giat", "may say", "dieu hoa", "may lanh",
                "robot hut bui", "hut bui", "loa", "soundbar", "loc khong khi", "loc khi", "noi chien",
                "bep tu", "noi com", "may rua bat", "lo vi song", "lo nuong", "ca phe", "quat", "dyson",
                "loc nuoc", "karofi", "tam nuoc", "hut am", "chuong cua", "khoa cua", "khoa van tay",
                "camera", "hub", "re nhat", "dat nhat");
    }

    private boolean isStoreInfoIntent(String padded) {
        return hasAnyPhrase(padded, "dia chi", "o dau", "cua hang o", "showroom",
                "hotline", "so dien thoai", "gio mo cua", "may gio dong", "lien he", "sdt");
    }

    private boolean isAccountOrSiteFeatureIntent(String padded) {
        return hasAnyPhrase(padded, "dang nhap", "dang ky", "quen mat khau", "tai khoan", "bi khoa",
                "danh gia", "review", "yeu thich", "wishlist");
    }

    private boolean isGreetingIntent(String padded) {
        return hasAnyPhrase(padded, "hi", "hello", "alo", "xin chao", "chao shop", "chao ban",
                "chao ad", "shop oi", "ad oi", "cho minh hoi", "cho toi hoi", "em oi");
    }

    private List<String> extractMeaningfulTokens(String normalized) {
        String clean = normalized.replaceAll("[^a-z0-9\\s]", " ").trim();
        if (clean.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (String t : clean.split("\\s+")) {
            if (t.isEmpty() || isStopWord(t)) continue;
            out.add(t);
        }
        return out;
    }

    private Set<String> toWordSet(String normalized) {
        String clean = normalized.replaceAll("[^a-z0-9\\s]", " ").trim();
        if (clean.isEmpty()) return Set.of();
        return new HashSet<>(Arrays.asList(clean.split("\\s+")));
    }

    private String padWords(String normalized) {
        String clean = normalized.replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
        return " " + clean + " ";
    }

    private boolean hasAnyPhrase(String padded, String... phrases) {
        for (String p : phrases) {
            if (padded.contains(" " + p + " ")) return true;
        }
        return false;
    }

    private boolean isStopWord(String t) {
        return switch (t) {
            case "toi", "minh", "shop", "ban", "cho", "hoi", "can", "muon", "xem", "co", "khong",
                 "nay", "kia", "nao", "duoc", "giup", "voi", "nha", "nhe", "cua", "hay",
                 "thi", "la", "va", "hoac", "nhung", "cac", "mot", "nhieu", "gia", "trieu", "tr",
                 "ai", "ha", "a", "vay", "the", "sao", "gi", "day", "roi", "chua", "phai",
                 "tro", "ly", "bot", "em", "anh", "chi", "ad", "oi", "luon", "nua", "chut" -> true;
            default -> false;
        };
    }

    static String normalize(String input) {
        if (input == null) return "";
        String lower = input.toLowerCase(Locale.ROOT).replace('đ', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "").trim();
    }

    private String translateOrderStatus(String status) {
        if (status == null) return "Đang xử lý";
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "PENDING_CONFIRMATION" -> "Chờ xác nhận";
            case "PENDING" -> "Đang chuẩn bị hàng";
            case "SHIPPING" -> "Đang giao hàng";
            case "COMPLETED" -> "Đã giao thành công";
            case "CANCELLED" -> "Đã hủy";
            default -> status;
        };
    }

    private String displayUserName(User u) {
        if (u == null) return "Khách hàng";
        return (u.getFullName() != null && !u.getFullName().isBlank()) ? u.getFullName() : u.getUsername();
    }

    private String safeText(String value, String fallback) {
        return (value != null && !value.isBlank()) ? value : fallback;
    }

    private BigDecimal safePrice(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0 ₫";
        NumberFormat nf = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
        nf.setMaximumFractionDigits(0);
        return nf.format(amount) + " ₫";
    }

    private String stripTrailingZeros(BigDecimal val) {
        if (val == null) return "0";
        return val.stripTrailingZeros().toPlainString();
    }

    private String truncateForDb(String text) {
        if (text == null) return "";
        if (text.length() <= 1900) return text;
        return text.substring(0, 1897) + "...";
    }
}
