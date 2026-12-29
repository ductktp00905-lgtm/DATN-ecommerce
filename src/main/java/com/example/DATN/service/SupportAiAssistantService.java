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
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SupportAiAssistantService {

    private static final Logger log = LoggerFactory.getLogger(SupportAiAssistantService.class);
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Path LOCAL_CONFIG_PATH = Paths.get(".flarehub-ai.local.properties");

    private static final Pattern ORDER_ID_PATTERN = Pattern.compile("(?:don(?:\\s+hang)?\\s*(?:so|ma)?\\s*#?|#)\\s*(\\d{1,9})");
    private static final Pattern RANGE_MILLION_PATTERN = Pattern.compile("(?:tu|khoang)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)?\\s*(?:den|toi|-)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)");
    private static final Pattern MAX_MILLION_PATTERN = Pattern.compile("(?:duoi|toi da|khong qua|nho hon|<=|<)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)");
    private static final Pattern MIN_MILLION_PATTERN = Pattern.compile("(?:tren|tu|hon|>=|>)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)");
    private static final Pattern AROUND_MILLION_PATTERN = Pattern.compile("(?:tam|khoang|quanh|gia)\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu)");
    private static final Pattern EXCLUSION_CLAUSE_PATTERN = Pattern.compile(
            "(?:^|\\s)(?:ngoai|tru|khong phai|khong lay|khong mua|khong can|bo qua|khong tinh)\\s+([a-z0-9\\s]{2,45}?)(?=\\s+(?:ra|thi|con|co|ban|tu van|cho|minh|toi|nua|nhe|nha|khong|gi|loai|mau|san pham)|$)"
    );
    private static final Pattern GEMINI_PRODUCTS_TAG_PATTERN = Pattern.compile("(?is)\\[\\[\\s*PRODUCTS?\\s*:\\s*([^\\]]*)\\]\\]");
    private static final Pattern GEMINI_STRAY_TAG_PATTERN = Pattern.compile("(?is)\\[\\[\\s*PRODUCTS?[^\\n]*$");
    private static final Pattern ROOM_AREA_PATTERN = Pattern.compile("\\b(\\d{1,3})\\s*(?:m2|m²|met vuong|met)\\b");
    private static final Pattern PEOPLE_COUNT_PATTERN = Pattern.compile("\\b(\\d{1,2})\\s*(?:nguoi|thanh vien|vo chong)\\b");

    private static final Set<String> BRAND_TOKENS = Set.of(
            "samsung", "sony", "lg", "panasonic", "electrolux", "daikin", "dreame",
            "roborock", "xiaomi", "philips", "kaadas", "ezviz", "bosch", "cuckoo",
            "delonghi", "dyson", "karofi", "sharp", "aqara", "bravia", "qrevo", "l10s",
            "oled", "qled", "jbl", "hitachi", "toshiba", "sanaky", "casper", "mitsubishi",
            "ecovacs", "deebot", "aosmith", "bespoke",
            "apple", "macbook", "iphone", "ipad", "airpods", "homepod", "asus", "zenbook",
            "lenovo", "legion", "anker", "nebula", "playstation", "ps5", "ariston", "toto",
            "yeelight", "oralb", "supersonic"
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

    @Autowired(required = false)
    private SupportAiOrderAgentService orderAgentService;

    @Value("${app.support.ai.enabled:true}")
    private boolean aiEnabled = true;

    @Value("${app.support.ai.fallback-delay-seconds:0}")
    private int fallbackDelaySeconds = 0;

    @Value("${app.support.ai.gemini.api-key:}")
    private String geminiApiKey = "";

    @Value("${app.support.ai.gemini.model:auto}")
    private String geminiModel = "auto";

    @Value("${app.support.ai.gemini.timeout-ms:20000}")
    private int geminiTimeoutMs = 20000;

    private volatile List<String> cachedAvailableModels = List.of();
    private volatile long cachedModelsFetchedAtMs = 0L;

    public record AiReplyResult(String replyText, List<Product> recommendedProducts, String senderName, boolean usedGemini) {}

    public record BudgetFilter(BigDecimal minPrice, BigDecimal maxPrice) {
        public boolean isPresent() {
            return minPrice != null || maxPrice != null;
        }
    }

    private record LocalDecision(String replyText, boolean attachProductCards, List<Product> overrideCards) {
        LocalDecision(String replyText, boolean attachProductCards) {
            this(replyText, attachProductCards, null);
        }
    }

    record ParsedGeminiReply(String cleanText, boolean hasDirective, List<Product> selectedProducts) {}

    @PostConstruct
    void loadLocalAiConfigIfPresent() {
        try {
            if (Files.exists(LOCAL_CONFIG_PATH)) {
                Properties props = new Properties();
                try (InputStream in = Files.newInputStream(LOCAL_CONFIG_PATH)) {
                    props.load(in);
                }
                String savedKey = props.getProperty("gemini.api-key", "").trim();
                String savedModel = props.getProperty("gemini.model", "").trim();
                if (!savedKey.isEmpty()) {
                    this.geminiApiKey = savedKey;
                }
                if (!savedModel.isEmpty()) {
                    this.geminiModel = savedModel;
                }
            }
        } catch (Exception ex) {
            log.warn("Could not load local AI config: {}", ex.getMessage());
        }
    }

    public synchronized void updateGeminiConfig(String newApiKey, String newModel) {
        if (newApiKey != null && !newApiKey.trim().isEmpty()) {
            this.geminiApiKey = newApiKey.trim();
        }
        if (newModel != null && !newModel.trim().isEmpty()) {
            this.geminiModel = newModel.trim();
        }
        this.cachedAvailableModels = List.of();
        this.cachedModelsFetchedAtMs = 0L;
        persistLocalAiConfig();
    }

    public synchronized void clearGeminiApiKey() {
        this.geminiApiKey = "";
        this.cachedAvailableModels = List.of();
        this.cachedModelsFetchedAtMs = 0L;
        persistLocalAiConfig();
    }

    private void persistLocalAiConfig() {
        try {
            Properties props = new Properties();
            props.setProperty("gemini.api-key", this.geminiApiKey != null ? this.geminiApiKey : "");
            props.setProperty("gemini.model", this.geminiModel != null ? this.geminiModel : "auto");
            try (OutputStream out = Files.newOutputStream(LOCAL_CONFIG_PATH)) {
                props.store(out, "FlareHub local Gemini AI configuration (ignored by Git)");
            }
        } catch (Exception ex) {
            log.warn("Could not save local AI config: {}", ex.getMessage());
        }
    }

    public String getMaskedGeminiKey() {
        if (!isGeminiConfigured()) return "";
        String k = geminiApiKey.trim();
        if (k.length() <= 10) return "********";
        return k.substring(0, 6) + "..." + k.substring(k.length() - 4);
    }

    public List<String> getAvailableGeminiModels() {
        if (!isGeminiConfigured()) return List.of();
        long now = System.currentTimeMillis();
        if (!cachedAvailableModels.isEmpty() && (now - cachedModelsFetchedAtMs) < 300_000L) {
            return cachedAvailableModels;
        }
        List<String> fresh = discoverAvailableGeminiModels();
        if (!fresh.isEmpty()) {
            this.cachedAvailableModels = fresh;
            this.cachedModelsFetchedAtMs = now;
        }
        return cachedAvailableModels;
    }

    public String getGeminiModel() {
        return (geminiModel != null && !geminiModel.isBlank()) ? geminiModel.trim() : "auto";
    }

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

    public String testGeminiConnection() {
        if (!isGeminiConfigured()) {
            return "Chưa nhập Gemini API Key.";
        }
        try {
            String resp = callGeminiChat(
                    "Bạn là trợ lý CSKH FlareHub. Trả lời cực ngắn trong 1 câu tiếng Việt.",
                    List.of(),
                    "Chào bạn, hãy xác nhận kết nối thành công."
            );
            if (resp != null && !resp.isBlank()) {
                return "OK: [" + getGeminiModel() + "] " + resp.trim();
            }
            return "Không nhận được nội dung phản hồi từ Gemini (" + getGeminiModel() + ").";
        } catch (Exception ex) {
            return "Lỗi kết nối Gemini (" + getGeminiModel() + "): " + ex.getMessage();
        }
    }

    public AiReplyResult generateReply(SupportTicket ticket, User customer, String rawContent) {
        String content = rawContent == null ? "" : rawContent.trim();
        String normalized = normalize(content);
        String padded = padWords(normalized);

        StoreSetting store = loadStoreSetting();
        List<Product> activeProducts = loadActiveProducts();
        List<Voucher> activeVouchers = loadActiveVouchers();
        List<Order> customerOrders = loadCustomerOrders(customer);
        List<SupportMessage> history = loadTicketHistory(ticket);
        Product lastDiscussedProduct = resolveLastDiscussedProduct(history, activeProducts);

        BudgetFilter budget = extractBudget(normalized);
        Set<String> excludedTypes = detectExcludedProductTypes(padded);
        boolean exploreOtherCatalog = isExploreOtherCatalogIntent(padded, excludedTypes);
        List<Product> matchedProducts = matchProducts(activeProducts, normalized, padded, budget, excludedTypes, exploreOtherCatalog);

        // Lớp 0 (AI Ordering Agent): Xử lý luồng tự động hỏi đầy đủ biến thể, số lượng, địa chỉ & tự lên đơn hàng thật
        if (orderAgentService != null) {
            var agentReply = orderAgentService.tryHandleOrderingFlow(
                    ticket, customer, content, normalized, padded,
                    activeProducts, matchedProducts, lastDiscussedProduct);
            if (agentReply.isPresent()) {
                return agentReply.get();
            }
        }

        LocalDecision localDecision = resolveLocalDecision(
                ticket, customer, content, normalized, padded, store,
                activeProducts, matchedProducts, activeVouchers, customerOrders,
                history, lastDiscussedProduct, budget, excludedTypes, exploreOtherCatalog
        );

        List<Product> cardsToAttach;
        if (localDecision.overrideCards() != null) {
            cardsToAttach = localDecision.overrideCards();
        } else if (localDecision.attachProductCards() && !matchedProducts.isEmpty()) {
            cardsToAttach = matchedProducts;
        } else {
            cardsToAttach = List.of();
        }

        // Lớp 1: Nếu đã cấu hình Gemini API Key, dùng Gemini multi-turn + toàn bộ danh mục thật từ DB
        // cho khả năng đối thoại linh hoạt, tự nhiên như ChatGPT/Gemini và tự chủ quyết định thẻ sản phẩm đính kèm
        if (isGeminiConfigured()) {
            try {
                String systemPrompt = buildGeminiSystemInstruction(
                        ticket, customer, store, activeProducts,
                        !cardsToAttach.isEmpty() ? cardsToAttach : matchedProducts,
                        lastDiscussedProduct, activeVouchers, customerOrders,
                        excludedTypes, exploreOtherCatalog
                );
                String geminiReply = callGeminiChat(systemPrompt, history, content);
                if (geminiReply != null && !geminiReply.isBlank()) {
                    ParsedGeminiReply parsed = parseGeminiProductsTag(geminiReply, activeProducts, excludedTypes);
                    String cleanText = parsed.cleanText();
                    if (!cleanText.isBlank()) {
                        List<Product> finalCards;
                        if (parsed.hasDirective()) {
                            finalCards = parsed.selectedProducts();
                        } else if (exploreOtherCatalog) {
                            finalCards = List.of();
                        } else {
                            finalCards = cardsToAttach;
                        }
                        return new AiReplyResult(
                                truncateForDb(cleanText),
                                finalCards,
                                "Trợ lý AI FlareHub",
                                true
                        );
                    }
                }
            } catch (Exception ex) {
                log.warn("Gemini API unavailable, falling back to Smart Local AI: {}", ex.getMessage());
            }
        }

        // Lớp 2: Smart Local AI tự nhiên, hiểu ngữ cảnh, loại trừ & tư vấn chuyên sâu dựa trên dữ liệu thật từ DB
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

    private List<SupportMessage> loadTicketHistory(SupportTicket ticket) {
        if (ticket == null || ticket.getTicketID() == null) return List.of();
        try {
            List<SupportMessage> list = messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(ticket.getTicketID());
            return list != null ? list : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private Product resolveLastDiscussedProduct(List<SupportMessage> history, List<Product> activeProducts) {
        if (history == null || history.isEmpty() || activeProducts == null || activeProducts.isEmpty()) return null;
        for (int i = history.size() - 1; i >= 0; i--) {
            Integer pid = history.get(i).getProductId();
            if (pid != null) {
                for (Product p : activeProducts) {
                    if (pid.equals(p.getProductID())) return p;
                }
            }
        }
        return null;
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
                                               List<SupportMessage> history,
                                               Product lastDiscussedProduct,
                                               BudgetFilter budget,
                                               Set<String> excludedTypes,
                                               boolean exploreOtherCatalog) {
        String staffName = (ticket != null && ticket.getAssignedStaff() != null)
                ? displayUserName(ticket.getAssignedStaff())
                : "nhân viên CSKH FlareHub";

        // 1. Khách bảo đợi / đang xem sản phẩm / lát nữa hỏi tiếp (tự nhiên, linh hoạt!)
        if (isWaitingOrBrowsingIntent(padded)) {
            return new LocalDecision(
                    "Dạ vâng ạ! Bạn cứ thoải mái xem các mẫu sản phẩm trên FLAREHUB nhé.\n"
                            + "Lúc nào chọn được mẫu ưng ý hoặc cần mình so sánh, báo giá từng phiên bản, kiểm tra màu sắc hay áp mã giảm giá thì cứ nhắn lại ngay tại đây — mình trực 24/7 sẵn sàng hỗ trợ bạn ạ!",
                    false
            );
        }

        // 2. Hỏi danh tính AI / Bot hay nhân viên thật
        if (isBotIdentityIntent(padded)) {
            return new LocalDecision(
                    "Dạ đúng rồi ạ! Mình là Trợ lý AI của FLAREHUB, trực hỗ trợ bạn 24/7 ngay khi nhân viên chưa kịp phản hồi.\n"
                            + "• Hội thoại này cũng đang có nhân viên " + staffName + " theo dõi và có thể vào hỗ trợ trực tiếp bất cứ lúc nào.\n"
                            + "Bạn đang cần mình giúp gì hôm nay ạ?",
                    false
            );
        }

        // 3. Hỏi AI làm được gì / chức năng hỗ trợ
        if (hasAnyPhrase(padded, "lam duoc gi", "giup duoc gi", "ho tro duoc gi", "ho tro nhung gi",
                "co chuc nang gi", "ban biet gi", "hoi duoc gi")) {
            return new LocalDecision(
                    "Mình có thể hỗ trợ ngay lập tức cho bạn các việc sau tại FLAREHUB:\n"
                            + "• Tư vấn sản phẩm, lọc theo tầm giá, so sánh mẫu & kiểm tra tồn kho từng màu/phiên bản.\n"
                            + "• Tra cứu tình trạng đơn hàng của bạn & hướng dẫn hủy/đổi đơn.\n"
                            + "• Cung cấp mã giảm giá (voucher) đang hoạt động & tính trả góp 0%.\n"
                            + "• Giải đáp bảo hành 12–24 tháng, 1 đổi 1 30 ngày, giao lắp 2H, địa chỉ & hotline cửa hàng.\n"
                            + "Bạn cần hỗ trợ mục nào cứ nhắn trực tiếp cho mình nhé!",
                    false
            );
        }

        // 4. Khách góp ý / phàn nàn AI trả lời chưa đúng ý
        if (hasAnyPhrase(padded, "tra loi linh tinh", "tra loi sai", "hoi mot dang", "hoi 1 dang",
                "tra loi 1 neo", "lac de", "khong dung y", "khong hieu", "noi lung tung", "khong linh hoat")) {
            return new LocalDecision(
                    "Mình thành thật xin lỗi bạn vì phản hồi trước chưa thật sự tự nhiên và sát ý bạn!\n"
                            + "Bạn cứ nhắn lại ngắn gọn đúng điều bạn đang cần (tên sản phẩm, thắc mắc về đơn hàng, giá hay bảo hành) để mình trả lời thẳng trọng tâm, hoặc nhắn 'Gặp nhân viên' để " + staffName
                            + " hỗ trợ trực tiếp ngay nhé.",
                    false
            );
        }

        // 5. Yêu cầu gặp nhân viên thật
        if (hasAnyPhrase(padded, "gap nhan vien", "noi chuyen voi nguoi", "nhan vien truc tiep",
                "gap admin", "gap tu van vien", "can nguoi ho tro", "chuyen nhan vien", "nguoi that")) {
            return new LocalDecision(
                    "Dạ mình đã ưu tiên chuyển yêu cầu tới " + staffName + " để hỗ trợ bạn trực tiếp sớm nhất!\n"
                            + "• Hotline miễn cước: " + safeText(store.getPhone(), "1800.2097") + "\n"
                            + "• Giờ phục vụ: " + safeText(store.getOpeningHours(), "08:00 - 21:30") + "\n"
                            + "Bạn có thể để lại SĐT hoặc nội dung cần xử lý ngay tại đây để nhân viên phản hồi liền nhé.",
                    false
            );
        }

        // 6. Hỏi về độ uy tín / hàng chính hãng / nguyên seal / xuất xứ
        if (hasAnyPhrase(padded, "chinh hang khong", "co chinh hang", "hang moi hay cu", "nguyen seal",
                "uy tin khong", "hang gia", "xuat xu", "co dam bao khong")) {
            return new LocalDecision(
                    "Dạ bạn hoàn toàn yên tâm ạ! 100% sản phẩm tại FLAREHUB đều là hàng chính hãng mới nguyên seal, đầy đủ hóa đơn VAT và tem bảo hành điện tử từ hãng:\n"
                            + "• Bảo hành chính hãng 12 – 24 tháng toàn quốc.\n"
                            + "• 1 đổi 1 trong 30 ngày nếu phát sinh lỗi từ nhà sản xuất.\n"
                            + "• Được kiểm tra ngoại quan & chạy thử trước khi thanh toán (COD).",
                    false
            );
        }

        // 7. Tra cứu đơn hàng / hủy đơn / vận chuyển đơn cụ thể
        if (isOrderIntent(normalized, padded)) {
            return new LocalDecision(buildOrderSupportReply(normalized, padded, customer, customerOrders, store), false);
        }

        // 8. Giỏ hàng & hướng dẫn đặt mua
        if (hasAnyPhrase(padded, "gio hang", "check gio", "kiem tra gio", "xem gio", "them vao gio", "cach dat hang", "cach mua hang", "dat mua sao", "mua nhu the nao")) {
            return new LocalDecision(
                    "Đặt hàng tại FLAREHUB rất nhanh chỉ với 3 bước:\n"
                            + "1. Chọn sản phẩm + phiên bản/màu sắc ưng ý rồi bấm 'Thêm vào giỏ hàng'.\n"
                            + "2. Bấm nút 'Giỏ hàng' ngay dưới khung chat (hoặc góc phải màn hình) để kiểm tra lại.\n"
                            + "3. Bấm 'Thanh toán', nhập địa chỉ, áp mã giảm giá và chọn COD hoặc VNPay là xong ạ!",
                    false
            );
        }

        // 9. Mã giảm giá / Voucher / Khuyến mãi / Thu cũ đổi mới
        if (hasAnyPhrase(padded, "voucher", "ma giam", "ma giam gia", "khuyen mai", "uu dai", "giam gia", "thu cu", "doi moi")) {
            return new LocalDecision(buildVoucherReply(activeVouchers), false);
        }

        // 10. Thanh toán / Lỗi VNPay / Trả góp 0%
        if (hasAnyPhrase(padded, "thanh toan", "vnpay", "tra gop", "chuyen khoan", "momo", "vietqr", "cod", "loi thanh toan", "the tin dung")) {
            return new LocalDecision(buildPaymentReply(padded, store, lastDiscussedProduct), false);
        }

        // 11. Bảo hành / Đổi trả / Sự cố sản phẩm / Khiếu nại
        if (hasAnyPhrase(padded, "bao hanh", "doi tra", "1 doi 1", "bi loi", "bi hong", "truc trac",
                "khong hoat dong", "khong len nguon", "khieu nai", "hoan tien", "sua chua", "loi san pham")) {
            return new LocalDecision(buildWarrantyReply(store, staffName), false);
        }

        // 12. Giao hàng & Lắp đặt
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

        // 13. Địa chỉ cửa hàng / Giờ mở cửa / Hotline / Cuối tuần
        if (isStoreInfoIntent(padded)) {
            return new LocalDecision(
                    "Thông tin hệ thống " + safeText(store.getStoreName(), "FlareHub Flagship Store") + ":\n"
                            + "• Địa chỉ: " + safeText(store.getAddress(), "Số 134 Nguyễn Thái Học, Q.1, TP.HCM") + "\n"
                            + "• Giờ mở cửa: " + safeText(store.getOpeningHours(), "08:00 - 21:30 (Cả Thứ 7, CN & Ngày lễ)") + "\n"
                            + "• Hotline mua hàng: " + safeText(store.getPhone(), "1800.2097") + "\n"
                            + "• Email CSKH: " + safeText(store.getEmail(), "cskh@flarehub.vn"),
                    false
            );
        }

        // 14. Tài khoản / Đăng nhập / Đánh giá / Yêu thích
        if (isAccountOrSiteFeatureIntent(padded)) {
            return new LocalDecision(buildAccountAndFeatureReply(padded, staffName, store), false);
        }

        // 15. Hỏi tiếp về sản phẩm vừa xem/vừa trao đổi trong hội thoại ("mẫu đó có màu nào", "còn hàng không", "giá sao", "đắt quá có mẫu rẻ hơn không")
        if (matchedProducts.isEmpty() && lastDiscussedProduct != null && isFollowUpAboutLastProduct(padded)) {
            return handleFollowUpOnProduct(padded, lastDiscussedProduct, activeProducts, activeVouchers);
        }

        // 15b. Khách hỏi loại trừ / khám phá thêm sản phẩm khác (VD: "ngoài tủ lạnh ra còn gì không", "trừ tivi ra còn bán gì nữa")
        if (exploreOtherCatalog && matchedProducts.isEmpty()) {
            Set<String> effectiveExcluded = new LinkedHashSet<>(excludedTypes);
            if (effectiveExcluded.isEmpty() && lastDiscussedProduct != null
                    && hasAnyPhrase(padded, "mau do", "cai do", "loai nay", "ngoai ra")) {
                String lastNamePadded = padWords(normalize(lastDiscussedProduct.getName()));
                effectiveExcluded.addAll(detectRequestedProductTypes(lastNamePadded));
            }
            return new LocalDecision(buildExploreOtherCatalogReply(activeProducts, effectiveExcluded), false, List.of());
        }

        // 15c. Tư vấn chuyên sâu như chuyên gia điện máy / ChatGPT (diện tích phòng -> HP/BTU, số người -> lít/kg, so sánh công nghệ, tân gia/thời tiết)
        LocalDecision expertConsult = tryBuildExpertConsultationReply(normalized, padded, activeProducts, excludedTypes);
        if (expertConsult != null) {
            return expertConsult;
        }

        // 16. Khách chê đắt / muốn tìm mẫu tiết kiệm hơn (khi chưa có ngữ cảnh SP cụ thể)
        if (matchedProducts.isEmpty() && hasAnyPhrase(padded, "dat qua", "gia cao", "hoi dat", "re hon khong", "tiet kiem hon")) {
            List<Product> cheaper = activeProducts.stream()
                    .sorted(Comparator.comparing(p -> safePrice(p.getMinPrice())))
                    .limit(3)
                    .toList();
            return new LocalDecision(
                    "Dạ mình hiểu ạ! Bạn có thể dùng thêm mã giảm giá hoặc trả góp 0% để giảm áp lực chi phí. "
                            + "Ngoài ra, bạn cho mình biết loại thiết bị và mức ngân sách mong muốn (VD: 'Tivi dưới 10 triệu' hoặc 'Điều hòa dưới 8 triệu') để mình lọc đúng mẫu giá tốt nhất cho bạn nhé!",
                    false,
                    cheaper.isEmpty() ? List.of() : List.of()
            );
        }

        // 17. Hỏi tổng quan shop bán gì / có những danh mục nào
        if (hasAnyPhrase(padded, "shop ban gi", "cua hang ban gi", "ban nhung gi", "co nhung danh muc nao",
                "danh muc nao", "co bao nhieu san pham", "co nhung mat hang nao", "co nhung gi", "ban gi the")) {
            return new LocalDecision(buildCatalogOverviewReply(activeProducts), false, List.of());
        }

        // 18. Tạm biệt / Không cần thêm
        if (hasAnyPhrase(padded, "tam biet", "bye", "hen gap lai", "khong can nua", "thoi cam on", "chuc ngu ngon")) {
            return new LocalDecision(
                    "Dạ cảm ơn bạn đã ghé thăm FLAREHUB! Chúc bạn một ngày thật nhiều niềm vui, khi nào cần hỗ trợ cứ nhắn lại cho mình nhé!",
                    false
            );
        }

        // 19. Cảm ơn / Xác nhận ngắn ("ok", "vâng", "ừ", "được rồi", "cảm ơn")
        if (isAcknowledgementOrThanks(padded) && matchedProducts.isEmpty() && !budget.isPresent()) {
            return new LocalDecision(
                    "Dạ vâng ạ! Nếu bạn cần mình kiểm tra thêm mẫu nào, báo giá phiên bản hay hỗ trợ đặt hàng thì cứ nhắn cho mình bất cứ lúc nào nhé.",
                    false
            );
        }

        // 20. Chào hỏi mở đầu
        if (isGreetingIntent(padded) && matchedProducts.isEmpty() && !budget.isPresent() && !isExplicitProductQuery(padded)) {
            return new LocalDecision(
                    "Xin chào bạn! Mình là Trợ lý AI của FLAREHUB, trực hỗ trợ 24/7 cùng " + staffName + ".\n"
                            + "Bạn đang muốn tìm thiết bị gì hay cần kiểm tra đơn hàng/ưu đãi nào để mình hỗ trợ ngay ạ?",
                    false
            );
        }

        // 21. So sánh sản phẩm
        if (hasAnyPhrase(padded, "so sanh", "nen mua", "khac nhau", "chon cai nao") && !matchedProducts.isEmpty()) {
            return new LocalDecision(buildComparisonReply(matchedProducts), true);
        }

        // 22. Tư vấn sản phẩm / Biến thể / Màu sắc / Giá / Tồn kho
        if (!matchedProducts.isEmpty() || budget.isPresent() || isExplicitProductQuery(padded)) {
            return new LocalDecision(buildProductAdviceReply(normalized, padded, activeProducts, matchedProducts, budget), !matchedProducts.isEmpty());
        }

        // 23. Fallback tự nhiên, ngắn gọn, không máy móc và không lặp lại một mẫu cứng nhắc
        boolean justUsedFallback = !history.isEmpty()
                && "BOT".equalsIgnoreCase(history.get(history.size() - 1).getSenderType())
                && history.get(history.size() - 1).getContent() != null
                && history.get(history.size() - 1).getContent().contains("mình chưa nắm rõ");
        if (justUsedFallback) {
            return new LocalDecision(
                    "Dạ để tránh trả lời lệch ý bạn, mình đã gửi thông báo ưu tiên để nhân viên " + staffName
                            + " vào trao đổi trực tiếp cùng bạn ngay nhé! Nếu cần gấp bạn có thể gọi hotline miễn cước "
                            + safeText(store.getPhone(), "1800.2097") + " ạ.",
                    false
            );
        }
        return new LocalDecision(
                "Dạ mình đã nhận được tin nhắn của bạn rồi ạ, nhưng mình chưa nắm rõ bạn đang cần hỗ trợ về sản phẩm, đơn hàng hay chính sách nào để trả lời thật chính xác.\n"
                        + "Bạn nói rõ thêm giúp mình một chút (VD: tên sản phẩm muốn xem, mã đơn hàng, hay vấn đề đang gặp) để mình hỗ trợ ngay — nhân viên " + staffName + " cũng đang theo dõi hội thoại này cùng bạn ạ!",
                false
        );
    }

    private LocalDecision handleFollowUpOnProduct(String padded, Product p, List<Product> activeProducts, List<Voucher> activeVouchers) {
        if (hasAnyPhrase(padded, "dat qua", "gia cao", "hoi dat", "re hon")) {
            List<Product> sameCatCheaper = activeProducts.stream()
                    .filter(other -> other.getCategory() != null && p.getCategory() != null
                            && other.getCategory().getCategoryID().equals(p.getCategory().getCategoryID())
                            && !other.getProductID().equals(p.getProductID())
                            && safePrice(other.getMinPrice()).compareTo(safePrice(p.getMinPrice())) < 0)
                    .sorted(Comparator.comparing(x -> safePrice(x.getMinPrice())))
                    .limit(2)
                    .toList();
            if (!sameCatCheaper.isEmpty()) {
                StringBuilder sb = new StringBuilder("Dạ nếu muốn tối ưu chi phí hơn so với " + p.getName() + ", bạn tham khảo các mẫu cùng dòng giá mềm hơn này nhé:\n");
                for (Product alt : sameCatCheaper) {
                    sb.append("• ").append(alt.getName()).append(" — từ ").append(formatVnd(alt.getMinPrice())).append("\n");
                }
                sb.append("Ngoài ra bạn vẫn áp dụng được mã giảm giá và trả góp 0% ạ!");
                return new LocalDecision(sb.toString(), true, sameCatCheaper);
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Thông tin chi tiết về ").append(p.getName()).append(":\n");
        if (p.getVariants() != null && !p.getVariants().isEmpty()) {
            sb.append("• Hiện có ").append(p.getVariants().size()).append(" phiên bản & màu sắc:\n");
            int lim = Math.min(5, p.getVariants().size());
            for (int i = 0; i < lim; i++) {
                ProductVariant v = p.getVariants().get(i);
                sb.append("  - ").append(v.getVariantName()).append(": ").append(formatVnd(v.getPrice()))
                        .append(v.getStock() != null && v.getStock() > 0 ? " (còn " + v.getStock() + " sp)" : " (tạm hết)")
                        .append("\n");
            }
        } else {
            sb.append("• Giá bán: ").append(formatVnd(p.getMinPrice())).append(" (còn ").append(p.getTotalVariantStock()).append(" sp)\n");
        }
        BigDecimal monthly = safePrice(p.getMinPrice()).divide(BigDecimal.valueOf(12), 0, RoundingMode.HALF_UP);
        sb.append("• Hỗ trợ trả góp 0% chỉ từ ").append(formatVnd(monthly)).append("/tháng.\n");
        sb.append("Bạn muốn đặt phiên bản nào thì chọn trực tiếp ở thẻ sản phẩm phía trên hoặc nhắn mình hỗ trợ nhé!");
        return new LocalDecision(sb.toString(), false);
    }

    private String buildCatalogOverviewReply(List<Product> activeProducts) {
        return buildGroupedCatalogReply(activeProducts, Set.of(), false);
    }

    private String buildExploreOtherCatalogReply(List<Product> activeProducts, Set<String> excludedTypes) {
        return buildGroupedCatalogReply(activeProducts, excludedTypes, true);
    }

    private String buildGroupedCatalogReply(List<Product> activeProducts, Set<String> excludedTypes, boolean isExclusionQuery) {
        Map<String, List<Product>> byCategory = new LinkedHashMap<>();
        int totalIncluded = 0;
        for (Product p : activeProducts) {
            if (p == null) continue;
            if (!excludedTypes.isEmpty() && matchesAnyType(p, excludedTypes)) {
                continue;
            }
            String catName = (p.getCategory() != null && p.getCategory().getCategoryName() != null
                    && !p.getCategory().getCategoryName().isBlank())
                    ? p.getCategory().getCategoryName()
                    : "Thiết bị điện máy khác";
            byCategory.computeIfAbsent(catName, k -> new ArrayList<>()).add(p);
            totalIncluded++;
        }

        StringBuilder sb = new StringBuilder();
        if (isExclusionQuery && !excludedTypes.isEmpty()) {
            String excludedLabel = excludedTypes.stream()
                    .map(SupportAiAssistantService::typeDisplayName)
                    .distinct()
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("nhóm bạn vừa nêu");
            sb.append("Dạ ngoài **").append(excludedLabel).append("** ra, FLAREHUB còn rất nhiều dòng sản phẩm chính hãng khác đang sẵn hàng (")
                    .append(totalIncluded).append(" mẫu thuộc ").append(byCategory.size()).append(" ngành hàng):\n");
        } else if (isExclusionQuery) {
            sb.append("Dạ FLAREHUB còn rất nhiều dòng thiết bị điện máy & Smart Home chính hãng khác để bạn lựa chọn:\n");
        } else {
            sb.append("Hiện tại FLAREHUB đang phân phối **").append(totalIncluded)
                    .append(" sản phẩm chính hãng** thuộc ").append(byCategory.size()).append(" danh mục:\n");
        }

        for (Map.Entry<String, List<Product>> entry : byCategory.entrySet()) {
            List<Product> items = entry.getValue();
            BigDecimal minPrice = items.stream()
                    .map(p -> safePrice(p.getMinPrice()))
                    .filter(pr -> pr.compareTo(BigDecimal.ZERO) > 0)
                    .min(Comparator.naturalOrder())
                    .orElse(BigDecimal.ZERO);
            String sampleName = items.get(0).getName();
            sb.append("• **").append(entry.getKey()).append("** (").append(items.size()).append(" mẫu");
            if (minPrice.compareTo(BigDecimal.ZERO) > 0) {
                sb.append(", từ ").append(formatVnd(minPrice));
            }
            sb.append(") — nổi bật như ").append(sampleName).append("\n");
        }

        if (isExclusionQuery) {
            sb.append("Bạn đang muốn trang bị cho phòng nào (phòng khách, phòng ngủ, nhà bếp...) hay dự kiến tầm giá khoảng bao nhiêu để mình gợi ý mẫu hợp nhất ạ?");
        } else {
            sb.append("Bạn đang quan tâm nhóm sản phẩm nào hoặc tầm ngân sách bao nhiêu để mình gợi ý đúng mẫu phù hợp nhất nhé!");
        }
        return sb.toString();
    }

    private LocalDecision tryBuildExpertConsultationReply(String normalized,
                                                          String padded,
                                                          List<Product> activeProducts,
                                                          Set<String> excludedTypes) {
        // A. So sánh công nghệ: OLED vs QLED / Inverter / Heatpump / Có nên mua máy rửa bát / Robot hút bụi
        if (hasAnyPhrase(padded, "oled", "qled") && hasAnyPhrase(padded, "khac gi", "khac nhau", "nen chon", "tot hon", "so sanh", "la gi")) {
            List<Product> tvs = activeProducts.stream()
                    .filter(p -> !matchesAnyType(p, excludedTypes) && productMatchesType(padWords(normalize(p.getName())), "TIVI") && p.getTotalVariantStock() > 0)
                    .limit(2).toList();
            String reply = "Mình giải thích nhanh điểm khác nhau giữa **OLED** và **QLED** để bạn dễ chọn nhé:\n"
                    + "• **Tivi OLED**: Tự phát sáng từng điểm ảnh nên màu đen tuyệt đối, tương phản cực sâu, xem phim buổi tối & chơi game rất đã mắt — đổi lại giá nhỉnh hơn.\n"
                    + "• **Tivi QLED / Crystal UHD**: Độ sáng cao hơn, màu sắc rực rỡ, xem rất rõ ở phòng khách nhiều ánh sáng ban ngày và giá mềm, bền bỉ hơn.\n"
                    + "👉 Nếu phòng bạn nhiều ánh sáng tự nhiên & muốn tối ưu chi phí thì chọn **QLED/UHD**, còn ưu tiên trải nghiệm điện ảnh chuẩn rạp thì **OLED** quá đỉnh ạ!\n"
                    + "Bạn muốn mình lọc các mẫu Tivi 55 inch hay 65 inch theo ngân sách của bạn không?";
            return new LocalDecision(reply, false, tvs.isEmpty() ? List.of() : List.of());
        }

        if (hasAnyPhrase(padded, "inverter") && hasAnyPhrase(padded, "la gi", "co tiet kiem", "khac gi", "nen mua", "tot khong")) {
            String reply = "Dạ công nghệ **Inverter (biến tần)** rất đáng chọn cho các thiết bị chạy thường xuyên như Điều hòa, Tủ lạnh hay Máy giặt ạ:\n"
                    + "• **Tiết kiệm điện 30% – 50%** nhờ duy trì tốc độ máy nén ổn định thay vì tắt/bật liên tục.\n"
                    + "• **Vận hành êm ái, ít rung ồn** (rất hợp phòng ngủ hoặc chung cư) và **bền máy hơn**.\n"
                    + "Hầu hết Tủ lạnh, Điều hòa và Máy giặt tại FLAREHUB đều là dòng Inverter chính hãng. Bạn đang định chọn thiết bị nào để mình gợi ý mẫu tiết kiệm điện nhất nhé?";
            return new LocalDecision(reply, false, List.of());
        }

        if (hasAnyPhrase(padded, "heatpump", "bom nhiet") && hasAnyPhrase(padded, "la gi", "khac gi", "tot khong", "nen mua")) {
            String reply = "**Máy sấy bơm nhiệt (Heatpump)** là công nghệ sấy cao cấp và tiết kiệm điện nhất hiện nay:\n"
                    + "• Sấy ở nhiệt độ thấp (~50–60°C) nên **bảo vệ sợi vải cực tốt**, không co rút quần áo như sấy thông hơi.\n"
                    + "• **Tiết kiệm điện tới 50%** và không cần đi ống thoát khí nóng, đặt gọn trong căn hộ chung cư rất tiện.\n"
                    + "Bạn muốn mình giới thiệu các mẫu máy sấy hoặc máy giặt sấy sẵn hàng tại FLAREHUB không ạ?";
            return new LocalDecision(reply, false, List.of());
        }

        if (hasAnyPhrase(padded, "co nen mua") && hasAnyPhrase(padded, "may rua bat", "rua bat", "robot", "hut bui")) {
            boolean asksDishwasher = hasAnyPhrase(padded, "may rua bat", "rua bat");
            String reply = asksDishwasher
                    ? "Nếu nhà bạn có từ **3 người trở lên** hoặc bận rộn đi làm, **máy rửa bát** thật sự là món đồ \"chân ái\" luôn ạ:\n"
                    + "• Rửa nước nóng 70°C + sấy khô diệt khuẩn sạch và đỡ hại da tay hơn rửa tay rất nhiều.\n"
                    + "• Tiết kiệm nước hơn bạn nghĩ (chỉ tốn ~9–11 lít/lần rửa cho cả 12–14 bộ bát đĩa).\n"
                    + "Bạn muốn xem thử các mẫu máy rửa bát Bosch chính hãng tại FLAREHUB không ạ?"
                    : "**Robot hút bụi lau nhà** rất đáng đầu tư nếu bạn muốn sàn nhà sạch mỗi ngày mà không tốn công quét lau:\n"
                    + "• Các dòng mới có **trạm tự giặt giẻ & tự đổ rác** nên cả tuần mới cần đụng tay một lần.\n"
                    + "• Rất hợp nhà chung cư, nhà có trẻ nhỏ hoặc nuôi thú cưng.\n"
                    + "Bạn muốn mình gợi ý vài mẫu Dreame / Roborock bán chạy tại FLAREHUB không ạ?";
            return new LocalDecision(reply, false, List.of());
        }

        // B. Tư vấn chọn công suất Điều hòa theo diện tích phòng (VD: "phòng 20m2 chọn điều hòa mấy hp")
        Matcher areaMatcher = ROOM_AREA_PATTERN.matcher(normalized);
        if (areaMatcher.find() && hasAnyPhrase(padded, "dieu hoa", "may lanh", "phong", "chon", "bao nhieu", "may hp", "may ngua", "btu", "loc khong khi", "loc khi", "tivi")) {
            int area = Integer.parseInt(areaMatcher.group(1));
            if (hasAnyPhrase(padded, "dieu hoa", "may lanh", "hp", "ngua", "btu") || (!hasAnyPhrase(padded, "tivi", "loc khong khi", "loc khi") && area >= 8 && area <= 80)) {
                String recHp;
                String recBtu;
                if (area <= 15) {
                    recHp = "1 HP (1 ngựa)";
                    recBtu = "9.000 BTU";
                } else if (area <= 20) {
                    recHp = "1.5 HP (1.5 ngựa)";
                    recBtu = "12.000 BTU";
                } else if (area <= 30) {
                    recHp = "2 HP (2 ngựa)";
                    recBtu = "18.000 BTU";
                } else {
                    recHp = "2.5 HP trở lên";
                    recBtu = "24.000 BTU";
                }
                List<Product> acMatches = activeProducts.stream()
                        .filter(p -> !matchesAnyType(p, excludedTypes) && productMatchesType(padWords(normalize(p.getName())), "DIEU_HOA") && p.getTotalVariantStock() > 0)
                        .limit(2).toList();
                StringBuilder sb = new StringBuilder();
                sb.append("Với phòng diện tích **").append(area).append("m²**, công suất chuẩn và tiết kiệm điện nhất là **")
                        .append(recHp).append(" (~").append(recBtu).append(")** ạ.\n")
                        .append("• Mẹo nhỏ: Nếu phòng hướng Tây nắng gắt, trần cao hoặc thường đông người, bạn nên nhích lên thêm 0.5 HP để máy làm lạnh nhanh và đỡ hao điện.\n");
                if (!acMatches.isEmpty()) {
                    sb.append("FLAREHUB đang sẵn hàng các mẫu điều hòa Inverter rất hợp phòng bạn:\n");
                    for (Product ac : acMatches) {
                        sb.append("• **").append(ac.getName()).append("** — từ ").append(formatVnd(ac.getMinPrice())).append("\n");
                    }
                    sb.append("Bạn tham khảo nhanh ở thẻ sản phẩm bên dưới, hoặc cho mình biết tầm ngân sách để lọc kỹ hơn nhé!");
                } else {
                    sb.append("Bạn đang dự kiến tầm ngân sách khoảng bao nhiêu để mình lọc mẫu phù hợp nhất ạ?");
                }
                return new LocalDecision(sb.toString(), !acMatches.isEmpty(), acMatches);
            }
        }

        // C. Tư vấn dung tích Tủ lạnh / Máy giặt theo số thành viên gia đình
        Matcher peopleMatcher = PEOPLE_COUNT_PATTERN.matcher(normalized);
        if (peopleMatcher.find() && hasAnyPhrase(padded, "tu lanh", "may giat", "bao nhieu lit", "may kg", "chon", "tu van", "gia dinh", "nha")) {
            int people = Integer.parseInt(peopleMatcher.group(1));
            if (hasAnyPhrase(padded, "may giat", "kg")) {
                String recKg = people <= 3 ? "8 – 9 kg" : (people <= 5 ? "9.5 – 11 kg" : "11 – 13 kg trở lên");
                List<Product> washers = activeProducts.stream()
                        .filter(p -> !matchesAnyType(p, excludedTypes) && productMatchesType(padWords(normalize(p.getName())), "MAY_GIAT") && p.getTotalVariantStock() > 0)
                        .limit(2).toList();
                StringBuilder sb = new StringBuilder();
                sb.append("Với gia đình **").append(people).append(" người**, bạn nên chọn máy giặt lồng ngang Inverter khối lượng khoảng **").append(recKg).append("** để giặt thoải mái cả chăn mỏng mà vẫn tiết kiệm điện nước ạ.\n");
                for (Product w : washers) {
                    sb.append("• **").append(w.getName()).append("** — từ ").append(formatVnd(w.getMinPrice())).append("\n");
                }
                sb.append("Bạn muốn ưu tiên máy giặt độc lập hay loại giặt sấy 2 trong 1 ạ?");
                return new LocalDecision(sb.toString(), !washers.isEmpty(), washers);
            }
            if (hasAnyPhrase(padded, "tu lanh", "lit") || !hasAnyPhrase(padded, "may giat")) {
                String recLit = people <= 2 ? "150 – 250 lít" : (people <= 4 ? "300 – 450 lít" : "450 – 600 lít (Side by Side / 4 cánh)");
                List<Product> fridges = activeProducts.stream()
                        .filter(p -> !matchesAnyType(p, excludedTypes) && productMatchesType(padWords(normalize(p.getName())), "TU_LANH") && p.getTotalVariantStock() > 0)
                        .limit(2).toList();
                StringBuilder sb = new StringBuilder();
                sb.append("Với nhà **").append(people).append(" thành viên**, dung tích tủ lạnh lý tưởng nhất là khoảng **").append(recLit).append("** (nếu hay trữ đồ ăn cả tuần thì chọn nhỉnh hơn một chút dùng sẽ rất thoáng).\n");
                for (Product f : fridges) {
                    sb.append("• **").append(f.getName()).append("** — từ ").append(formatVnd(f.getMinPrice())).append("\n");
                }
                sb.append("Bạn thích kiểu 2 cánh gọn gàng hay dòng 4 cánh / Side by Side cao cấp ạ?");
                return new LocalDecision(sb.toString(), !fridges.isEmpty(), fridges);
            }
        }

        // D. Tư vấn theo ngữ cảnh đời sống (nhà mới, tân gia, quà tặng, trời nóng, nồm ẩm, bụi mịn, bận rộn)
        if (hasAnyPhrase(padded, "nha moi", "tan gia", "ve nha moi", "tang qua", "qua tang", "sam do")) {
            String reply = "Chúc mừng bạn nha! Với nhu cầu sắm đồ cho **nhà mới / làm quà tặng**, FLAREHUB có sẵn đủ trọn bộ từ phòng khách đến nhà bếp và còn có **Combo mua kèm giảm thêm 5%** nữa ạ:\n"
                    + "• **Phòng khách**: Smart Tivi 4K, Loa Soundbar, Điều hòa Inverter, Máy lọc không khí.\n"
                    + "• **Nhà bếp**: Tủ lạnh 4 cánh, Bếp từ đôi, Nồi cơm cao tần, Nồi chiên không dầu, Máy rửa bát.\n"
                    + "• **Quà tân gia tinh tế (dưới 5–10 triệu)**: Nồi chiên không dầu, Máy lọc không khí, Nồi cơm điện cao tần hoặc Máy pha cà phê.\n"
                    + "Bạn dự kiến ngân sách khoảng bao nhiêu hoặc muốn ưu tiên khu vực nào để mình lên gợi ý chi tiết nhé!";
            return new LocalDecision(reply, false, List.of());
        }

        if (hasAnyPhrase(padded, "nong qua", "troi nong", "mua he", "oi buc") && detectRequestedProductTypes(padded).isEmpty()) {
            List<Product> cooling = activeProducts.stream()
                    .filter(p -> !matchesAnyType(p, excludedTypes) && p.getTotalVariantStock() > 0
                            && (productMatchesType(padWords(normalize(p.getName())), "DIEU_HOA")
                            || productMatchesType(padWords(normalize(p.getName())), "QUAT")))
                    .limit(2).toList();
            StringBuilder sb = new StringBuilder("Trời oi nóng thế này mà ở trong phòng mát lạnh thì đúng là dễ chịu nhất luôn ạ! ❄️\n"
                    + "Bên mình có sẵn **Điều hòa Inverter** làm lạnh cực nhanh (miễn phí công lắp đặt) và **Quạt không cánh cao cấp** chạy siêu êm.\n");
            if (!cooling.isEmpty()) {
                for (Product c : cooling) {
                    sb.append("• **").append(c.getName()).append("** — từ ").append(formatVnd(c.getMinPrice())).append("\n");
                }
            }
            sb.append("Phòng bạn khoảng bao nhiêu m² để mình tư vấn công suất vừa mát vừa tiết kiệm điện nhé?");
            return new LocalDecision(sb.toString(), !cooling.isEmpty(), cooling);
        }

        if (hasAnyPhrase(padded, "nom am", "am uot", "troi nom", "quan ao lau kho") && detectRequestedProductTypes(padded).isEmpty()) {
            List<Product> dryList = activeProducts.stream()
                    .filter(p -> !matchesAnyType(p, excludedTypes) && p.getTotalVariantStock() > 0
                            && (productMatchesType(padWords(normalize(p.getName())), "HUT_AM")
                            || productMatchesType(padWords(normalize(p.getName())), "MAY_SAY")))
                    .limit(2).toList();
            StringBuilder sb = new StringBuilder("Mùa nồm ẩm vừa trơn sàn vừa khó chịu mùi quần áo ẩm mốc lắm ạ!\n"
                    + "Giải pháp hiệu quả nhất là **Máy hút ẩm** (giữ nhà khô ráo, chống mốc) kết hợp **Máy sấy bơm nhiệt** (quần áo khô thơm ngay trong nhà).\n");
            for (Product d : dryList) {
                sb.append("• **").append(d.getName()).append("** — từ ").append(formatVnd(d.getMinPrice())).append("\n");
            }
            sb.append("Bạn muốn xem kỹ máy hút ẩm hay máy sấy quần áo trước ạ?");
            return new LocalDecision(sb.toString(), !dryList.isEmpty(), dryList);
        }

        return null;
    }

    private static String typeDisplayName(String type) {
        return switch (type) {
            case "TIVI" -> "Tivi";
            case "LOA" -> "Loa & Soundbar";
            case "TU_LANH" -> "Tủ lạnh & Tủ đông";
            case "MAY_GIAT" -> "Máy giặt";
            case "MAY_SAY" -> "Máy sấy";
            case "DIEU_HOA" -> "Điều hòa";
            case "QUAT" -> "Quạt làm mát";
            case "ROBOT_HUT_BUI" -> "Robot hút bụi";
            case "HUT_BUI" -> "Máy hút bụi";
            case "LOC_KHONG_KHI" -> "Máy lọc không khí";
            case "HUT_AM" -> "Máy hút ẩm";
            case "NOI_COM" -> "Nồi cơm điện";
            case "NOI_CHIEN" -> "Nồi chiên không dầu";
            case "BEP_TU" -> "Bếp từ";
            case "MAY_RUA_BAT" -> "Máy rửa bát";
            case "LO_VI_SONG" -> "Lò vi sóng";
            case "LO_NUONG" -> "Lò nướng";
            case "CA_PHE" -> "Máy pha cà phê";
            case "LOC_NUOC" -> "Máy lọc nước";
            case "TAM_NUOC" -> "Máy tăm nước";
            case "KHOA_CUA" -> "Khóa cửa thông minh";
            case "CAMERA" -> "Camera an ninh";
            case "CHUONG_CUA" -> "Chuông cửa thông minh";
            case "CONG_TAC_HUB" -> "Thiết bị Smart Home";
            case "MAY_CHIEU" -> "Máy chiếu";
            case "AM_SIEU_TOC" -> "Ấm siêu tốc";
            case "MAY_XAY" -> "Máy xay / Máy ép";
            case "LAPTOP" -> "Laptop";
            case "MAN_HINH" -> "Màn hình máy tính";
            case "DIEN_THOAI" -> "Điện thoại";
            case "TABLET" -> "Máy tính bảng / iPad";
            case "TAI_NGHE" -> "Tai nghe";
            case "MAY_CHOI_GAME" -> "Máy chơi game";
            case "MAY_NUOC_NONG" -> "Máy nước nóng / Bình nóng lạnh";
            case "NAP_BON_CAU" -> "Nắp bồn cầu thông minh";
            case "DEN_SUOI" -> "Đèn sưởi nhà tắm";
            case "MAY_SAY_TOC" -> "Máy sấy tóc";
            case "BAN_CHAI_DIEN" -> "Bàn chải điện";
            case "MAY_CAO_RAU" -> "Máy cạo râu";
            case "BAN_UI" -> "Bàn ủi hơi nước";
            default -> type;
        };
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
                        sb.append("→ Đơn đang ở trạng thái chờ xử lý, bạn có thể vào mục 'Đơn hàng' (/orders/history) để hủy ngay hoặc nhắn 'Xác nhận hủy đơn #")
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

    private String buildPaymentReply(String padded, StoreSetting store, Product lastProduct) {
        if (hasAnyPhrase(padded, "tra gop")) {
            String extra = "";
            if (lastProduct != null && lastProduct.getMinPrice() != null) {
                BigDecimal monthly = lastProduct.getMinPrice().divide(BigDecimal.valueOf(12), 0, RoundingMode.HALF_UP);
                extra = "\n• Ví dụ với " + lastProduct.getName() + " (từ " + formatVnd(lastProduct.getMinPrice())
                        + "), góp 0% kỳ hạn 12 tháng chỉ khoảng " + formatVnd(monthly) + "/tháng.";
            }
            return "Chương trình Trả góp 0% lãi suất tại FLAREHUB:\n"
                    + "• Áp dụng cho sản phẩm từ 3.000.000 ₫ (kỳ hạn linh hoạt 6 – 12 tháng).\n"
                    + "• Thủ tục duyệt nhanh 5 phút qua thẻ tín dụng Visa/Master/JCB hoặc công ty tài chính."
                    + extra
                    + "\nBạn muốn tính trả góp cho mẫu cụ thể nào cứ nhắn tên mình tính giúp ngay nhé!";
        }
        if (hasAnyPhrase(padded, "loi", "khong duoc", "that bai", "tru tien", "khong thanh toan")) {
            return "Nếu bạn gặp sự cố khi thanh toán VNPay / online, hãy thử nhanh 3 bước sau:\n"
                    + "1. Kiểm tra hạn mức giao dịch online, mã OTP ngân hàng và không tải lại trang khi cổng VNPay đang xử lý.\n"
                    + "2. Vào mục 'Đơn hàng' (/orders/history) để kiểm tra xem đơn đã ghi nhận thanh toán chưa.\n"
                    + "3. Bạn có thể chọn thanh toán khi nhận hàng (COD) để giữ hàng ngay lập tức.\n"
                    + "Nếu tài khoản đã bị trừ tiền nhưng đơn chưa cập nhật, nhắn mã đơn tại đây hoặc gọi "
                    + safeText(store.getPhone(), "1800.2097") + " để kế toán đối soát và xử lý ngay!";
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

    private static final Pattern VARIANT_SPEC_PATTERN = Pattern.compile("\\b(\\d+(?:[.,]\\d+)?)\\s*(inch|hp|btu|lit|kg|bo)\\b");
    private static final Pattern COLOR_REQUEST_PATTERN = Pattern.compile("\\bmau\\s+(do|vang|xanh|hong|tim|cam|den|trang|bac|xam|nau|kem|be|dong|titan|inox|guong)\\b");
    private static final Set<String> EXTRA_COLOR_LABELS = Set.of(
            "do", "vang", "xanh", "hong", "tim", "cam", "den", "trang", "bac", "xam", "nau", "kem", "be", "dong", "titan", "inox", "guong"
    );

    private record VariantRequirement(String requestedSpec, String requestedColor) {
        boolean isPresent() {
            return requestedSpec != null || requestedColor != null;
        }
        String describe() {
            if (requestedSpec != null && requestedColor != null) {
                return requestedSpec + " - màu " + requestedColor;
            }
            if (requestedSpec != null) return requestedSpec;
            if (requestedColor != null) return "màu " + requestedColor;
            return "";
        }
    }

    private VariantRequirement extractVariantRequirement(String normalized) {
        String spec = null;
        Matcher sm = VARIANT_SPEC_PATTERN.matcher(normalized);
        if (sm.find()) {
            String num = sm.group(1).replace(',', '.');
            String unit = sm.group(2);
            spec = num + " " + unit;
        }
        String color = null;
        Matcher cm = COLOR_REQUEST_PATTERN.matcher(normalized);
        if (cm.find()) {
            color = cm.group(1);
        }
        return new VariantRequirement(spec, color);
    }

    private boolean variantMatchesRequirement(ProductVariant v, VariantRequirement req) {
        if (v == null || req == null || !req.isPresent()) return true;
        String vNorm = normalize(
                (v.getVariantName() != null ? v.getVariantName() : "") + " "
                        + (v.getAttributeSize() != null ? v.getAttributeSize() : "") + " "
                        + (v.getAttributeColor() != null ? v.getAttributeColor() : "")
        ).replace(',', '.');
        String vPadded = padWords(vNorm);

        if (req.requestedSpec() != null) {
            String[] parts = req.requestedSpec().split(" ");
            String num = parts[0];
            String unit = parts.length > 1 ? parts[1] : "";
            boolean numMatch = vNorm.contains(num);
            boolean unitMatch = unit.isEmpty() || vNorm.contains(unit)
                    || ("lit".equals(unit) && vNorm.matches(".*\\b" + Pattern.quote(num) + "\\s*l\\b.*"));
            if (!numMatch || !unitMatch) {
                return false;
            }
        }
        if (req.requestedColor() != null) {
            if (!vPadded.contains(" " + req.requestedColor() + " ")) {
                return false;
            }
        }
        return true;
    }

    private String buildProductAdviceReply(String normalized,
                                           String padded,
                                           List<Product> activeProducts,
                                           List<Product> matched,
                                           BudgetFilter budget) {
        Set<String> requestedTypes = detectRequestedProductTypes(padded);
        List<String> queryTokens = extractMeaningfulTokens(normalized);
        boolean mentionsBrand = queryTokens.stream().anyMatch(BRAND_TOKENS::contains);
        boolean asksAvailability = !requestedTypes.isEmpty() || mentionsBrand
                || hasAnyPhrase(padded, "co ban", "ban khong", "co khong", "co san", "con hang", "tim mua", "mua");

        if (matched.isEmpty()) {
            if (budget.isPresent()) {
                return "Dạ hiện tại FLAREHUB chưa có sẵn mẫu khớp đúng khoảng giá bạn yêu cầu trong danh mục đang bán ạ. "
                        + "Bạn có thể mở rộng ngân sách một chút hoặc cho mình biết thêm nhu cầu để mình lọc mẫu gần nhất nhé!";
            }
            if (asksAvailability) {
                return "Dạ rất tiếc, hiện tại FLAREHUB chưa có sẵn / chưa kinh doanh đúng sản phẩm bạn vừa hỏi trong danh mục ạ.\n"
                        + "Hiện shop đang bán chính hãng 8 ngành hàng: Tivi & Thiết bị nghe nhìn, Tủ lạnh & Tủ đông, Máy giặt & Máy sấy, Điều hòa & Làm mát, Robot hút bụi, Gia dụng nhà bếp, Lọc khí & Chăm sóc sức khỏe, An ninh thông minh.\n"
                        + "Bạn cần tham khảo dòng nào trong các nhóm trên cứ nhắn mình tư vấn ngay nhé!";
            }
            return "FLAREHUB hiện có " + activeProducts.size()
                    + " sản phẩm chính hãng thuộc 8 danh mục (Tivi, Tủ lạnh, Máy giặt/sấy, Điều hòa, Robot hút bụi, Gia dụng nhà bếp, Lọc khí & Chăm sóc sức khỏe, An ninh thông minh). "
                    + "Bạn đang quan tâm dòng thiết bị nào và tầm giá bao nhiêu để mình gợi ý đúng mẫu đang sẵn hàng nhé!";
        }

        VariantRequirement req = extractVariantRequirement(normalized);
        boolean allOutOfStock = matched.stream().allMatch(p -> p.getTotalVariantStock() <= 0);
        StringBuilder sb = new StringBuilder();

        if (allOutOfStock) {
            sb.append("Dạ rất tiếc, sản phẩm bạn đang quan tâm hiện đều đang tạm hết hàng trong kho FLAREHUB:\n");
        } else if (budget.isPresent()) {
            sb.append("Dựa theo tầm giá bạn cần, FLAREHUB gửi bạn thông tin mẫu phù hợp:\n");
        } else {
            sb.append("Dưới đây là thông tin sản phẩm phù hợp tại FLAREHUB kèm giá & tình trạng kho mới nhất:\n");
        }

        for (Product p : matched) {
            int totalStock = p.getTotalVariantStock();
            if (totalStock <= 0) {
                sb.append("• ").append(p.getName())
                        .append(" — giá từ ").append(formatVnd(p.getMinPrice()))
                        .append(" (Hiện đang tạm hết hàng — bạn có thể để lại SĐT để nhân viên báo ngay khi hàng về).\n");
                continue;
            }

            List<ProductVariant> variants = p.getVariants() != null ? p.getVariants() : List.of();
            if (req.isPresent() && !variants.isEmpty()) {
                List<ProductVariant> exactVariants = variants.stream()
                        .filter(v -> variantMatchesRequirement(v, req))
                        .toList();

                if (exactVariants.isEmpty()) {
                    sb.append("• ").append(p.getName())
                            .append(": Dạ hiện mẫu này chưa có phiên bản ")
                            .append(req.describe()).append(" bạn đang tìm ạ.");
                    List<ProductVariant> inStockAlts = variants.stream()
                            .filter(v -> v.getStock() != null && v.getStock() > 0)
                            .limit(3)
                            .toList();
                    if (!inStockAlts.isEmpty()) {
                        sb.append(" Hiện shop đang có sẵn các phiên bản: ");
                        for (int i = 0; i < inStockAlts.size(); i++) {
                            ProductVariant alt = inStockAlts.get(i);
                            if (i > 0) sb.append("; ");
                            sb.append(alt.getVariantName()).append(" (").append(formatVnd(alt.getPrice()))
                                    .append(", còn ").append(alt.getStock()).append(" sp)");
                        }
                        sb.append(".");
                    }
                    sb.append("\n");
                    continue;
                }

                ProductVariant chosen = exactVariants.stream()
                        .filter(v -> v.getStock() != null && v.getStock() > 0)
                        .findFirst()
                        .orElse(exactVariants.get(0));
                if (chosen.getStock() == null || chosen.getStock() <= 0) {
                    sb.append("• ").append(p.getName())
                            .append(" — phiên bản ").append(chosen.getVariantName())
                            .append(" (").append(formatVnd(chosen.getPrice())).append("): Dạ rất tiếc phiên bản này hiện đang tạm hết hàng ạ.");
                    List<ProductVariant> otherInStock = variants.stream()
                            .filter(v -> v.getStock() != null && v.getStock() > 0)
                            .limit(2)
                            .toList();
                    if (!otherInStock.isEmpty()) {
                        sb.append(" Mẫu này vẫn còn sẵn phiên bản khác: ");
                        for (int i = 0; i < otherInStock.size(); i++) {
                            ProductVariant alt = otherInStock.get(i);
                            if (i > 0) sb.append("; ");
                            sb.append(alt.getVariantName()).append(" (").append(formatVnd(alt.getPrice()))
                                    .append(", còn ").append(alt.getStock()).append(" sp)");
                        }
                        sb.append(".");
                    }
                    sb.append("\n");
                    continue;
                }

                sb.append("• ").append(p.getName())
                        .append(" — phiên bản ").append(chosen.getVariantName())
                        .append(": ").append(formatVnd(chosen.getPrice()))
                        .append(" (còn ").append(chosen.getStock()).append(" sp)\n");
                continue;
            }

            sb.append("• ").append(p.getName());
            ProductVariant bestVariant = findBestMatchingVariant(p, normalized, budget);
            if (bestVariant != null) {
                sb.append(" — phiên bản ").append(bestVariant.getVariantName())
                        .append(": ").append(formatVnd(bestVariant.getPrice()))
                        .append(bestVariant.getStock() != null && bestVariant.getStock() > 0
                                ? " (còn " + bestVariant.getStock() + " sp)"
                                : " (hiện đang tạm hết hàng)");
            } else {
                sb.append(" — giá từ ").append(formatVnd(p.getMinPrice()))
                        .append(" (còn ").append(totalStock).append(" sp)");
            }
            sb.append("\n");
        }
        if (allOutOfStock) {
            sb.append("Bạn cần mình gợi ý mẫu khác còn hàng cùng dòng hoặc đặt trước khi hàng về cứ nhắn lại nhé!");
        } else {
            sb.append("Bạn có thể đổi phiên bản/màu sắc và bấm 'Thêm vào giỏ' trực tiếp ngay ở thẻ sản phẩm bên dưới!");
        }
        return sb.toString();
    }

    private Set<String> detectRequestedProductTypes(String padded) {
        Set<String> types = new LinkedHashSet<>();
        if (hasAnyPhrase(padded, "tivi", "tv", "oled", "qled", "smart tv")) types.add("TIVI");
        if (hasAnyPhrase(padded, "loa", "soundbar", "loa thanh", "am thanh")) types.add("LOA");
        if (hasAnyPhrase(padded, "tu lanh", "tu dong", "ngan dong", "side by side")) types.add("TU_LANH");
        if (hasAnyPhrase(padded, "may giat", "giat say")) types.add("MAY_GIAT");
        if (hasAnyPhrase(padded, "may say", "say quan ao", "giat say")) types.add("MAY_SAY");
        if (hasAnyPhrase(padded, "dieu hoa", "may lanh", "btu", "hp")) types.add("DIEU_HOA");
        if (hasAnyPhrase(padded, "quat", "khong canh", "quat dung", "quat tran")) types.add("QUAT");
        if (hasAnyPhrase(padded, "robot", "lau nha")) types.add("ROBOT_HUT_BUI");
        else if (hasAnyPhrase(padded, "hut bui")) types.add("HUT_BUI");
        if (hasAnyPhrase(padded, "loc khong khi", "loc khi", "bui min", "purifier")) types.add("LOC_KHONG_KHI");
        if (hasAnyPhrase(padded, "hut am", "nom am")) types.add("HUT_AM");
        if (hasAnyPhrase(padded, "noi com", "cao tan", "com dien")) types.add("NOI_COM");
        if (hasAnyPhrase(padded, "noi chien", "chien khong dau", "air fryer")) types.add("NOI_CHIEN");
        if (hasAnyPhrase(padded, "bep tu", "bep dien", "bep doi", "bep hong ngoai")) types.add("BEP_TU");
        if (hasAnyPhrase(padded, "may rua bat", "rua bat", "rua chen")) types.add("MAY_RUA_BAT");
        if (hasAnyPhrase(padded, "lo vi song", "vi song")) types.add("LO_VI_SONG");
        if (hasAnyPhrase(padded, "lo nuong", "nuong am tu")) types.add("LO_NUONG");
        if (hasAnyPhrase(padded, "ca phe", "pha ca phe", "espresso", "latte")) types.add("CA_PHE");
        if (hasAnyPhrase(padded, "loc nuoc", "may loc nuoc", "ro")) types.add("LOC_NUOC");
        if (hasAnyPhrase(padded, "tam nuoc", "rang mieng")) types.add("TAM_NUOC");
        if (hasAnyPhrase(padded, "khoa cua", "khoa van tay", "smart lock", "face id")) types.add("KHOA_CUA");
        if (hasAnyPhrase(padded, "camera", "giam sat")) types.add("CAMERA");
        if (hasAnyPhrase(padded, "chuong cua", "chuong man hinh")) types.add("CHUONG_CUA");
        if (hasAnyPhrase(padded, "cong tac", "cam bien", "hub")) types.add("CONG_TAC_HUB");
        if (hasAnyPhrase(padded, "may chieu", "projector")) types.add("MAY_CHIEU");
        if (hasAnyPhrase(padded, "am sieu toc", "binh dun")) types.add("AM_SIEU_TOC");
        if (hasAnyPhrase(padded, "may xay", "sinh to", "ep cham", "may ep")) types.add("MAY_XAY");
        if (hasAnyPhrase(padded, "laptop", "macbook", "zenbook", "legion", "may tinh xach tay")) types.add("LAPTOP");
        if (hasAnyPhrase(padded, "man hinh", "monitor", "ultrafine")) types.add("MAN_HINH");
        if (hasAnyPhrase(padded, "dien thoai", "iphone", "smartphone", "galaxy s25", "xiaomi 15")) types.add("DIEN_THOAI");
        if (hasAnyPhrase(padded, "ipad", "may tinh bang", "tablet")) types.add("TABLET");
        if (hasAnyPhrase(padded, "tai nghe", "airpods", "headphone", "chong on")) types.add("TAI_NGHE");
        if (hasAnyPhrase(padded, "playstation", "ps5", "may choi game")) types.add("MAY_CHOI_GAME");
        if (hasAnyPhrase(padded, "may nuoc nong", "binh nong lanh", "ariston")) types.add("MAY_NUOC_NONG");
        if (hasAnyPhrase(padded, "nap bon cau", "washlet", "toto")) types.add("NAP_BON_CAU");
        if (hasAnyPhrase(padded, "den suoi", "suoi nha tam", "yeelight")) types.add("DEN_SUOI");
        if (hasAnyPhrase(padded, "may say toc", "supersonic")) types.add("MAY_SAY_TOC");
        if (hasAnyPhrase(padded, "ban chai dien", "oral b")) types.add("BAN_CHAI_DIEN");
        if (hasAnyPhrase(padded, "may cao rau", "cao rau")) types.add("MAY_CAO_RAU");
        if (hasAnyPhrase(padded, "ban ui", "ui hoi nuoc", "ban la")) types.add("BAN_UI");
        return types;
    }

    private Set<String> detectExcludedProductTypes(String padded) {
        Set<String> excluded = new LinkedHashSet<>();
        if (padded == null || padded.isBlank()) return excluded;
        Matcher m = EXCLUSION_CLAUSE_PATTERN.matcher(padded);
        while (m.find()) {
            String segment = padWords(m.group(1));
            excluded.addAll(detectRequestedProductTypes(segment));
        }
        return excluded;
    }

    private boolean isExploreOtherCatalogIntent(String padded, Set<String> excludedTypes) {
        if (padded == null || padded.isBlank()) return false;
        boolean asksWhatElse = hasAnyPhrase(padded,
                "con gi khong", "con gi nua", "con loai nao", "con san pham nao", "con mat hang nao",
                "con mon gi", "con do gi", "con thu gi", "co gi khac", "co loai nao khac",
                "co san pham nao khac", "co mat hang nao khac", "ban them gi", "ban gi khac",
                "ngoai ra con", "ngoai ra co", "co ban gi nua", "con ban gi");
        if (asksWhatElse) return true;
        return excludedTypes != null && !excludedTypes.isEmpty()
                && hasAnyPhrase(padded, "ngoai", "tru", "ra con", "ra co");
    }

    private boolean matchesAnyType(Product p, Set<String> types) {
        return matchesAnyTypeStatic(p, types);
    }

    private static boolean matchesAnyTypeStatic(Product p, Set<String> types) {
        if (p == null || types == null || types.isEmpty()) return false;
        String namePadded = padWordsStatic(normalize(p.getName()));
        for (String t : types) {
            if (productMatchesTypeStatic(namePadded, t)) {
                return true;
            }
        }
        return false;
    }

    private static boolean productMatchesTypeStatic(String namePadded, String type) {
        return switch (type) {
            case "TIVI" -> hasAnyPhraseStatic(namePadded, "tivi", "tv");
            case "LOA" -> hasAnyPhraseStatic(namePadded, "loa", "soundbar");
            case "TU_LANH" -> hasAnyPhraseStatic(namePadded, "tu lanh", "tu dong");
            case "MAY_GIAT" -> hasAnyPhraseStatic(namePadded, "may giat", "giat say");
            case "MAY_SAY" -> hasAnyPhraseStatic(namePadded, "may say", "giat say");
            case "DIEU_HOA" -> hasAnyPhraseStatic(namePadded, "dieu hoa", "may lanh");
            case "QUAT" -> hasAnyPhraseStatic(namePadded, "quat");
            case "ROBOT_HUT_BUI" -> hasAnyPhraseStatic(namePadded, "robot");
            case "HUT_BUI" -> hasAnyPhraseStatic(namePadded, "hut bui");
            case "LOC_KHONG_KHI" -> hasAnyPhraseStatic(namePadded, "loc khong khi", "loc khi", "purifier");
            case "HUT_AM" -> hasAnyPhraseStatic(namePadded, "hut am");
            case "NOI_COM" -> hasAnyPhraseStatic(namePadded, "noi com");
            case "NOI_CHIEN" -> hasAnyPhraseStatic(namePadded, "noi chien");
            case "BEP_TU" -> hasAnyPhraseStatic(namePadded, "bep tu", "bep dien");
            case "MAY_RUA_BAT" -> hasAnyPhraseStatic(namePadded, "rua bat", "rua chen");
            case "LO_VI_SONG" -> hasAnyPhraseStatic(namePadded, "vi song");
            case "LO_NUONG" -> hasAnyPhraseStatic(namePadded, "lo nuong");
            case "CA_PHE" -> hasAnyPhraseStatic(namePadded, "ca phe");
            case "LOC_NUOC" -> hasAnyPhraseStatic(namePadded, "loc nuoc");
            case "TAM_NUOC" -> hasAnyPhraseStatic(namePadded, "tam nuoc");
            case "KHOA_CUA" -> hasAnyPhraseStatic(namePadded, "khoa");
            case "CAMERA" -> hasAnyPhraseStatic(namePadded, "camera");
            case "CHUONG_CUA" -> hasAnyPhraseStatic(namePadded, "chuong cua");
            case "CONG_TAC_HUB" -> hasAnyPhraseStatic(namePadded, "cong tac", "cam bien", "hub");
            case "MAY_CHIEU" -> hasAnyPhraseStatic(namePadded, "may chieu");
            case "AM_SIEU_TOC" -> hasAnyPhraseStatic(namePadded, "am sieu toc", "binh dun");
            case "MAY_XAY" -> hasAnyPhraseStatic(namePadded, "may xay", "may ep", "ep cham");
            case "LAPTOP" -> hasAnyPhraseStatic(namePadded, "laptop", "macbook", "zenbook", "legion");
            case "MAN_HINH" -> hasAnyPhraseStatic(namePadded, "man hinh", "ultrafine");
            case "DIEN_THOAI" -> hasAnyPhraseStatic(namePadded, "iphone", "galaxy", "xiaomi 15", "dien thoai");
            case "TABLET" -> hasAnyPhraseStatic(namePadded, "ipad", "tablet", "may tinh bang");
            case "TAI_NGHE" -> hasAnyPhraseStatic(namePadded, "tai nghe", "airpods");
            case "MAY_CHOI_GAME" -> hasAnyPhraseStatic(namePadded, "playstation", "ps5", "may choi game");
            case "MAY_NUOC_NONG" -> hasAnyPhraseStatic(namePadded, "nuoc nong", "nong lanh");
            case "NAP_BON_CAU" -> hasAnyPhraseStatic(namePadded, "bon cau", "washlet");
            case "DEN_SUOI" -> hasAnyPhraseStatic(namePadded, "den suoi", "bath heater");
            case "MAY_SAY_TOC" -> hasAnyPhraseStatic(namePadded, "say toc", "supersonic");
            case "BAN_CHAI_DIEN" -> hasAnyPhraseStatic(namePadded, "ban chai dien", "oral b");
            case "MAY_CAO_RAU" -> hasAnyPhraseStatic(namePadded, "cao rau");
            case "BAN_UI" -> hasAnyPhraseStatic(namePadded, "ban ui", "ban la");
            default -> false;
        };
    }

    private boolean productMatchesType(String namePadded, String type) {
        return productMatchesTypeStatic(namePadded, type);
    }

    List<Product> matchProducts(List<Product> activeProducts, String normalized, String padded, BudgetFilter budget) {
        Set<String> excludedTypes = detectExcludedProductTypes(padded);
        return matchProducts(activeProducts, normalized, padded, budget, excludedTypes, isExploreOtherCatalogIntent(padded, excludedTypes));
    }

    List<Product> matchProducts(List<Product> activeProducts,
                                String normalized,
                                String padded,
                                BudgetFilter budget,
                                Set<String> excludedTypes,
                                boolean exploreOtherCatalog) {
        if (activeProducts == null || activeProducts.isEmpty()) return List.of();

        if (isWaitingOrBrowsingIntent(padded)
                || isBotIdentityIntent(padded)
                || hasAnyPhrase(padded, "lam duoc gi", "giup duoc gi", "ho tro duoc gi",
                "tra loi linh tinh", "tra loi sai", "hoi mot dang", "hoi 1 dang", "khong linh hoat")) {
            return List.of();
        }

        List<String> queryTokens = extractMeaningfulTokens(normalized);
        Set<String> requestedTypes = new LinkedHashSet<>(detectRequestedProductTypes(padded));
        if (excludedTypes != null && !excludedTypes.isEmpty()) {
            requestedTypes.removeAll(excludedTypes);
        }
        Set<String> requestedBrands = new LinkedHashSet<>();
        for (String t : queryTokens) {
            if (BRAND_TOKENS.contains(t)) requestedBrands.add(t);
        }

        // Nếu khách hỏi khám phá ngành hàng khác / loại trừ (VD: "ngoài tủ lạnh ra còn gì không")
        // và không chỉ định loại thiết bị/hãng/ngân sách cụ thể khác -> KHÔNG gợi ý nhầm thẻ sản phẩm bị loại trừ!
        if (exploreOtherCatalog && requestedTypes.isEmpty() && requestedBrands.isEmpty() && !budget.isPresent()) {
            return List.of();
        }

        boolean isCompareQuery = hasAnyPhrase(padded, "so sanh", "khac nhau", "chon cai nao");

        List<AbstractMap.SimpleEntry<Product, Integer>> scored = new ArrayList<>();

        for (Product p : activeProducts) {
            if (!matchesBudget(p, budget)) continue;
            if (excludedTypes != null && !excludedTypes.isEmpty() && matchesAnyType(p, excludedTypes)) {
                continue;
            }

            String nameNorm = normalize(p.getName());
            String namePadded = padWords(nameNorm);
            Set<String> nameWords = toWordSet(nameNorm);

            String catNorm = (p.getCategory() != null) ? normalize(p.getCategory().getCategoryName()) : "";
            String catPadded = padWords(catNorm);
            Set<String> catWords = toWordSet(catNorm);

            // LỌC CỨNG THEO LOẠI SẢN PHẨM KHÁCH HỎI:
            // Nếu khách đã nêu rõ loại thiết bị (VD: nồi cơm điện, tivi, bếp từ, máy giặt...)
            // thì TUYỆT ĐỐI chỉ giữ lại đúng sản phẩm thuộc loại đó, không bao giờ gợi ý chéo loại khác!
            if (!requestedTypes.isEmpty()) {
                boolean matchesRequestedType = false;
                for (String type : requestedTypes) {
                    if (productMatchesType(namePadded, type)) {
                        matchesRequestedType = true;
                        break;
                    }
                }
                if (!matchesRequestedType) {
                    continue;
                }
            }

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
            if (!requestedTypes.isEmpty()) {
                score += 14;
            }
            if (requestedTypes.isEmpty() && hasAnyPhrase(padded, "nha bep", "gia dung bep") && hasAnyPhrase(catPadded, "nha bep")) {
                score += 9;
            }

            for (String t : queryTokens) {
                if (BRAND_TOKENS.contains(t) && nameWords.contains(t)) {
                    score += 12;
                } else if (COLOR_TOKENS.contains(t) && variantWords.contains(t)) {
                    score += 4;
                } else if (t.length() >= 3) {
                    if (nameWords.contains(t)) score += 4;
                    else if (requestedTypes.isEmpty() && catWords.contains(t)) score += 3;
                    else if (variantWords.contains(t)) score += 2;
                } else if (t.matches("\\d{2}")) {
                    if (variantWords.contains(t) || nameWords.contains(t)) score += 4;
                }
            }

            int minThreshold = !requestedTypes.isEmpty()
                    ? 10
                    : ((budget.isPresent() || hasAnyPhrase(padded, "mau", "phien ban", "bien the")) ? 4 : 6);
            if (score >= minThreshold) {
                scored.add(new AbstractMap.SimpleEntry<>(p, score));
            }
        }

        // Nếu khách nêu rõ hãng (VD: "tivi Samsung", "điều hòa Daikin") và không phải câu hỏi so sánh nhiều hãng,
        // lọc chặt đúng hãng đó; nếu shop không có mẫu nào của hãng đó thì trả về rỗng để AI báo "chưa có".
        if (!requestedBrands.isEmpty() && !isCompareQuery && !scored.isEmpty()) {
            List<AbstractMap.SimpleEntry<Product, Integer>> brandMatched = scored.stream()
                    .filter(e -> {
                        Set<String> nw = toWordSet(normalize(e.getKey().getName()));
                        for (String b : requestedBrands) {
                            if (nw.contains(b)) return true;
                        }
                        return false;
                    })
                    .toList();
            scored = new ArrayList<>(brandMatched);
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

            // Cắt bỏ các kết quả điểm quá thấp so với sản phẩm khớp nhất (tránh gợi ý lạc đề)
            int maxScore = scored.get(0).getValue();
            int cutoff = (!requestedTypes.isEmpty()) ? Math.max(10, (int) Math.floor(maxScore * 0.65)) : Math.max(6, (int) Math.floor(maxScore * 0.6));
            return scored.stream()
                    .filter(e -> e.getValue() >= cutoff)
                    .limit(3)
                    .map(AbstractMap.SimpleEntry::getKey)
                    .toList();
        }

        // Chỉ gợi ý sản phẩm chung theo ngân sách/nổi bật khi khách KHÔNG chỉ định loại thiết bị cụ thể
        if (requestedTypes.isEmpty() && requestedBrands.isEmpty()
                && (budget.isPresent() || hasAnyPhrase(padded, "goi y san pham", "goi y sp", "san pham noi bat",
                "san pham ban chay", "ban chay nhat", "re nhat", "dat nhat", "tu van mua"))) {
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

    static ParsedGeminiReply parseGeminiProductsTag(String rawReply, List<Product> activeProducts, Set<String> excludedTypes) {
        if (rawReply == null) return new ParsedGeminiReply("", false, List.of());
        Matcher m = GEMINI_PRODUCTS_TAG_PATTERN.matcher(rawReply);
        boolean hasDirective = false;
        List<Product> chosen = new ArrayList<>();
        Map<Integer, Product> byId = new LinkedHashMap<>();
        if (activeProducts != null) {
            for (Product p : activeProducts) {
                if (p != null && p.getProductID() != null) {
                    byId.put(p.getProductID(), p);
                }
            }
        }
        Set<Integer> seenIds = new LinkedHashSet<>();
        while (m.find()) {
            hasDirective = true;
            String body = m.group(1) != null ? m.group(1).trim() : "";
            if (!body.isEmpty() && !body.equalsIgnoreCase("NONE") && !body.equalsIgnoreCase("NULL")) {
                Matcher idMatcher = Pattern.compile("\\d+").matcher(body);
                while (idMatcher.find() && chosen.size() < 3) {
                    try {
                        int pid = Integer.parseInt(idMatcher.group());
                        if (seenIds.add(pid)) {
                            Product found = byId.get(pid);
                            if (found != null && !matchesAnyTypeStatic(found, excludedTypes)) {
                                chosen.add(found);
                            }
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        String clean = GEMINI_PRODUCTS_TAG_PATTERN.matcher(rawReply).replaceAll("");
        clean = GEMINI_STRAY_TAG_PATTERN.matcher(clean).replaceAll("");
        clean = clean.replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").trim();
        return new ParsedGeminiReply(clean, hasDirective, chosen);
    }

    private String buildGeminiSystemInstruction(SupportTicket ticket,
                                                User customer,
                                                StoreSetting store,
                                                List<Product> activeProducts,
                                                List<Product> focusedProducts,
                                                Product lastDiscussedProduct,
                                                List<Voucher> activeVouchers,
                                                List<Order> customerOrders,
                                                Set<String> excludedTypes,
                                                boolean exploreOtherCatalog) {
        String staffName = (ticket != null && ticket.getAssignedStaff() != null)
                ? displayUserName(ticket.getAssignedStaff())
                : "nhân viên CSKH";
        StringBuilder sb = new StringBuilder();
        sb.append("Bạn là Trợ lý AI thông minh chính thức của siêu thị điện máy & Smart Home FLAREHUB (Việt Nam), hỗ trợ 24/7 cùng nhân viên phụ trách ")
                .append(staffName).append(".\n\n");

        sb.append("PHONG CÁCH GIAO TIẾP (QUAN TRỌNG):\n");
        sb.append("- Trò chuyện TỰ NHIÊN, LINH HOẠT, SẮC SẢO và ẤM ÁP như ChatGPT/Gemini bằng tiếng Việt (xưng 'mình' - 'bạn' hoặc 'dạ'), giống một chuyên gia tư vấn điện máy am hiểu thực sự — KHÔNG nói chuyện máy móc, KHÔNG lặp lại câu mẫu cứng nhắc.\n");
        sb.append("- Đọc kỹ toàn bộ lịch sử hội thoại và trả lời TRỰC TIẾP, ĐẦY ĐỦ đúng trọng tâm câu hỏi của khách:\n");
        sb.append("  • Câu hỏi loại trừ / khám phá thêm (VD: 'ngoài tủ lạnh ra còn gì không', 'trừ tivi ra còn bán gì nữa'): liệt kê sinh động các ngành hàng & sản phẩm tiêu biểu KHÁC từ danh mục thật bên dưới, TUYỆT ĐỐI không gợi ý lại nhóm khách muốn loại trừ.\n");
        sb.append("  • Câu hỏi tư vấn thực tế (chọn điều hòa cho phòng X m², chọn tủ lạnh cho nhà Y người, so sánh OLED vs QLED, Inverter, Heatpump, sắm đồ nhà mới, quà tặng...): giải thích dễ hiểu như chuyên gia rồi khéo léo gợi ý mẫu phù hợp đang có tại FLAREHUB.\n");
        sb.append("  • Trò chuyện bình thường (chào hỏi, cảm ơn, bảo đợi xem thêm, hỏi bạn là AI à): đáp lại tự nhiên ngắn gọn, thân thiện — không xả danh sách sản phẩm dài dòng khi khách chưa cần.\n");
        sb.append("- Trình bày đẹp mắt, rõ ý: đoạn ngắn tự nhiên, dùng **in đậm** cho tên sản phẩm/mức giá/ý chính, dùng dấu • khi liệt kê (không dùng tiêu đề ### hay bảng markdown). Trả lời trọn vẹn câu chữ, tuyệt đối không trả lời cụt lủn.\n");
        sb.append("- TRUNG THỰC 100% VỚI DỮ LIỆU THẬT BÊN DƯỚI: Không bao giờ bịa giá, bịa sản phẩm, bịa tồn kho hay bịa trạng thái đơn hàng. Nếu khách hỏi sản phẩm/hãng/biến thể shop chưa có hoặc tồn kho = 0, hãy báo thẳng một cách khéo léo rồi gợi ý lựa chọn thay thế hợp lý nếu có.\n");
        sb.append("- Nếu khách có ý muốn mua/chốt đơn ngay, có thể nhắc nhẹ: chỉ cần nhắn 'lên đơn <tên sản phẩm>' để AI Agent hỗ trợ đặt hàng tự động từng bước.\n\n");

        sb.append("QUY TẮC THẺ SẢN PHẨM ĐÍNH KÈM (BẮT BUỘC TUÂN THỦ):\n");
        sb.append("- Ở dòng cuối cùng của MỖI câu trả lời, luôn ghi đúng 1 thẻ ẩn để hệ thống biết có gắn thẻ mua nhanh hay không:\n");
        sb.append("  • Ghi [[PRODUCTS:NONE]] nếu bạn đang trò chuyện xã giao, giải đáp kiến thức/chính sách/bảo hành/voucher/đơn hàng, liệt kê tổng quan nhiều danh mục (như 'shop bán gì', 'ngoài tủ lạnh ra còn gì'), hoặc báo hết hàng/chưa có sản phẩm.\n");
        sb.append("  • Ghi [[PRODUCTS:id1,id2]] (tối đa 3 mã số ID thật từ [#ID] bên dưới) CHỈ KHI bạn đang gợi ý cụ thể các mẫu đang còn hàng khớp sát nhu cầu mua của khách. Tuyệt đối KHÔNG ghi ID thuộc nhóm khách đang loại trừ.\n\n");

        sb.append("[CỬA HÀNG & CHÍNH SÁCH FLAREHUB]\n");
        sb.append("Tên: ").append(safeText(store.getStoreName(), "FlareHub Flagship Store")).append("\n");
        sb.append("Địa chỉ: ").append(safeText(store.getAddress(), "")).append("\n");
        sb.append("Hotline: ").append(safeText(store.getPhone(), "1800.2097")).append(" | Email: ").append(safeText(store.getEmail(), "cskh@flarehub.vn")).append("\n");
        sb.append("Giờ mở cửa: ").append(safeText(store.getOpeningHours(), "08:00 - 21:30")).append("\n");
        sb.append("Chính sách: Hàng chính hãng 100% nguyên seal, bảo hành điện tử 12–24 tháng, 1 đổi 1 30 ngày lỗi NSX, giao siêu tốc 2H & miễn phí công lắp đặt (Tivi/Tủ lạnh/Máy giặt/Điều hòa), trả góp 0% duyệt 5 phút, thu cũ đổi mới trợ giá tới 2.5tr, combo mua kèm giảm thêm 5%, tích điểm VIP, thanh toán COD/VNPay/VietQR/MoMo.\n");

        // Cung cấp TOÀN BỘ danh mục & danh sách sản phẩm thật gọn nhẹ (nhóm theo danh mục) để Gemini nhìn thấy cả cửa hàng!
        Map<String, List<Product>> byCategory = new LinkedHashMap<>();
        for (Product p : activeProducts) {
            if (p == null) continue;
            String catName = (p.getCategory() != null && p.getCategory().getCategoryName() != null
                    && !p.getCategory().getCategoryName().isBlank())
                    ? p.getCategory().getCategoryName()
                    : "Thiết bị khác";
            byCategory.computeIfAbsent(catName, k -> new ArrayList<>()).add(p);
        }
        sb.append("\n[TOÀN BỘ DANH MỤC & KHO SẢN PHẨM THẬT TẠI FLAREHUB (")
                .append(activeProducts.size()).append(" sản phẩm, ").append(byCategory.size()).append(" ngành hàng)]\n");
        int catalogCount = 0;
        for (Map.Entry<String, List<Product>> entry : byCategory.entrySet()) {
            sb.append("• ").append(entry.getKey()).append(" (").append(entry.getValue().size()).append(" mẫu):\n");
            for (Product p : entry.getValue()) {
                if (catalogCount >= 90) break;
                sb.append("  [#").append(p.getProductID()).append("] ").append(p.getName())
                        .append(" | ").append(formatPriceRange(p))
                        .append(" | kho: ").append(p.getTotalVariantStock()).append("\n");
                catalogCount++;
            }
        }

        if (excludedTypes != null && !excludedTypes.isEmpty()) {
            String exclNames = excludedTypes.stream().map(SupportAiAssistantService::typeDisplayName).distinct()
                    .reduce((a, b) -> a + ", " + b).orElse("");
            sb.append("\n[NGỮ CẢNH LOẠI TRỪ]: Khách đang hỏi các lựa chọn KHÁC ngoài nhóm: ").append(exclNames)
                    .append(". Hãy tập trung giới thiệu các ngành hàng khác và KHÔNG gắn thẻ sản phẩm thuộc nhóm bị loại trừ.\n");
        } else if (exploreOtherCatalog) {
            sb.append("\n[NGỮ CẢNH KHÁM PHÁ]: Khách đang muốn xem tổng quan các nhóm hàng khác đang bán tại FLAREHUB.\n");
        }

        if (lastDiscussedProduct != null) {
            sb.append("\n[SẢN PHẨM KHÁCH VỪA XEM/HỎI TRƯỚC ĐÓ]\n");
            appendProductBrief(sb, lastDiscussedProduct);
        }

        if (focusedProducts != null && !focusedProducts.isEmpty()) {
            sb.append("\n[CHI TIẾT BIẾN THỂ CÁC SẢN PHẨM LIÊN QUAN TRỰC TIẾP]\n");
            for (Product p : focusedProducts) {
                appendProductBrief(sb, p);
            }
        }

        if (!activeVouchers.isEmpty()) {
            sb.append("\n[MÃ GIẢM GIÁ ĐANG HOẠT ĐỘNG]\n");
            for (Voucher v : activeVouchers.stream().limit(6).toList()) {
                sb.append("- ").append(v.getCode()).append(": ").append(v.getDiscountType()).append(" ")
                        .append(stripTrailingZeros(v.getDiscountValue())).append(", đơn tối thiểu ").append(formatVnd(v.getMinOrderAmount())).append("\n");
            }
        }

        if (customer != null) {
            sb.append("\n[KHÁCH HÀNG ĐANG ĐĂNG NHẬP]: ").append(displayUserName(customer)).append("\n");
            if (!customerOrders.isEmpty()) {
                sb.append("[ĐƠN HÀNG CỦA KHÁCH]\n");
                for (Order o : customerOrders.stream().limit(5).toList()) {
                    sb.append("- Đơn #").append(o.getOrderID()).append(": ").append(translateOrderStatus(o.getStatus()))
                            .append(", tổng ").append(formatVnd(o.getTotalAmount())).append("\n");
                }
            }
        } else {
            sb.append("\n[KHÁCH HÀNG]: Khách vãng lai (chưa đăng nhập)\n");
        }
        return sb.toString();
    }

    private String formatPriceRange(Product p) {
        BigDecimal minP = p.getMinPrice();
        BigDecimal maxP = p.getMaxPrice();
        if (minP == null && maxP == null) return formatVnd(p.getPrice());
        if (maxP == null || minP == null || maxP.compareTo(minP) <= 0) {
            return formatVnd(minP != null ? minP : maxP);
        }
        return formatVnd(minP) + " – " + formatVnd(maxP);
    }

    private void appendProductBrief(StringBuilder sb, Product p) {
        sb.append("- [#").append(p.getProductID()).append("] ").append(p.getName()).append(" (")
                .append(formatPriceRange(p)).append(", tổng kho: ").append(p.getTotalVariantStock()).append(")");
        if (p.getVariants() != null && !p.getVariants().isEmpty()) {
            sb.append(" | Biến thể: ");
            int vLim = Math.min(6, p.getVariants().size());
            for (int i = 0; i < vLim; i++) {
                ProductVariant v = p.getVariants().get(i);
                if (i > 0) sb.append("; ");
                sb.append(v.getVariantName()).append(" ").append(formatVnd(v.getPrice())).append(" (kho ").append(v.getStock()).append(")");
            }
        }
        sb.append("\n");
    }

    protected String callGeminiChat(String systemInstruction, List<SupportMessage> history, String latestUserMessage) throws Exception {
        // 1. Tự động lấy danh sách model THỰC TẾ đang hoạt động của chính API Key này từ Google AI Studio
        List<String> discovered = getAvailableGeminiModels();

        List<String> modelsToTry = new ArrayList<>();
        String primary = getGeminiModel();
        if (!"auto".equalsIgnoreCase(primary) && !primary.isBlank()) {
            modelsToTry.add(primary);
        }
        for (String d : discovered) {
            if (modelsToTry.stream().noneMatch(m -> m.equalsIgnoreCase(d))) {
                modelsToTry.add(d);
            }
        }
        for (String fallbackModel : List.of("gemini-2.5-flash-lite", "gemini-flash-lite-latest", "gemini-flash-latest", "gemini-3.0-flash", "gemini-2.5-flash")) {
            if (modelsToTry.stream().noneMatch(m -> m.equalsIgnoreCase(fallbackModel))) {
                modelsToTry.add(fallbackModel);
            }
        }

        // Thử tối đa 6 model tốt nhất để tự tìm đúng model chạy được trên gói Free/Paid của key
        int maxAttempts = Math.min(6, modelsToTry.size());
        List<String> errors = new ArrayList<>();
        Exception lastError = null;
        for (int i = 0; i < maxAttempts; i++) {
            String model = modelsToTry.get(i);
            try {
                String text = callGeminiSingleModel(model, systemInstruction, history, latestUserMessage);
                if (text != null && !text.isBlank()) {
                    if (!model.equalsIgnoreCase(this.geminiModel)) {
                        this.geminiModel = model;
                        persistLocalAiConfig();
                    }
                    return text;
                }
            } catch (Exception ex) {
                lastError = ex;
                String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                errors.add(msg);
                // Chỉ dừng ngay nếu key sai hẳn (HTTP 401); còn 404/403/429 trên 1 model thì thử tiếp model khác của key
                if (msg.contains("HTTP 401")) {
                    throw ex;
                }
            }
        }

        if (!errors.isEmpty()) {
            String summary = errors.size() == 1
                    ? errors.get(0)
                    : String.join(" | ", errors.subList(0, Math.min(2, errors.size())));
            if (!discovered.isEmpty()) {
                summary += " [Key có " + discovered.size() + " model: "
                        + String.join(", ", discovered.subList(0, Math.min(4, discovered.size()))) + "]";
            }
            throw new IllegalStateException(summary);
        }
        if (lastError != null) throw lastError;
        return null;
    }

    private String callGeminiSingleModel(String model, String systemInstruction, List<SupportMessage> history, String latestUserMessage) throws Exception {
        boolean tryDisableThinking = model != null
                && model.toLowerCase(Locale.ROOT).contains("2.5-flash")
                && !model.toLowerCase(Locale.ROOT).contains("lite");
        try {
            return invokeGeminiHttp(model, systemInstruction, history, latestUserMessage, tryDisableThinking);
        } catch (IllegalStateException ex) {
            // Nếu model cụ thể không hỗ trợ thinkingConfig (HTTP 400), thử gọi lại không có thinkingConfig với maxOutputTokens lớn
            if (tryDisableThinking && ex.getMessage() != null && ex.getMessage().contains("HTTP 400")) {
                return invokeGeminiHttp(model, systemInstruction, history, latestUserMessage, false);
            }
            throw ex;
        }
    }

    private String invokeGeminiHttp(String model,
                                    String systemInstruction,
                                    List<SupportMessage> history,
                                    String latestUserMessage,
                                    boolean disableThinkingBudget) throws Exception {
        String key = geminiApiKey != null ? geminiApiKey.trim() : "";
        int effectiveTimeoutMs = Math.max(25000, geminiTimeoutMs);
        String requestBody = buildGeminiJsonPayload(model, systemInstruction, history, latestUserMessage, disableThinkingBudget);
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(effectiveTimeoutMs))
                .build();

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofMillis(effectiveTimeoutMs))
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("x-goog-api-key", key)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            String text = extractGeminiText(response.body());
            if (text != null && !text.isBlank()) {
                return text;
            }
        }
        String errDetail = extractErrorMessage(response.body());
        throw new IllegalStateException("Gemini HTTP " + response.statusCode()
                + " (" + model + ")"
                + (errDetail != null ? ": " + errDetail : ""));
    }

    /**
     * Tự động đọc toàn bộ danh sách model generateContent hiện có của API key từ Google AI Studio (pageSize=1000).
     */
    private List<String> discoverAvailableGeminiModels() {
        String key = geminiApiKey != null ? geminiApiKey.trim() : "";
        if (key.isEmpty()) return List.of();
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofMillis(10000))
                    .build();
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000"))
                    .timeout(Duration.ofMillis(10000))
                    .header("x-goog-api-key", key)
                    .GET()
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                return List.of();
            }
            return parseGenerateContentModels(resp.body());
        } catch (Exception ex) {
            return List.of();
        }
    }

    static List<String> parseGenerateContentModels(String json) {
        if (json == null || json.isBlank()) return List.of();
        List<String> flashLite = new ArrayList<>();
        List<String> flash = new ArrayList<>();
        List<String> others = new ArrayList<>();
        List<String> gemma = new ArrayList<>();

        try {
            JsonNode root = JSON_MAPPER.readTree(json);
            JsonNode modelsNode = root.path("models");
            if (modelsNode.isArray()) {
                for (JsonNode item : modelsNode) {
                    String fullName = item.path("name").asString("");
                    if (!fullName.startsWith("models/")) continue;
                    boolean supportsGenerate = false;
                    JsonNode methods = item.path("supportedGenerationMethods");
                    if (methods.isArray()) {
                        for (JsonNode m : methods) {
                            if ("generateContent".equals(m.asString(""))) {
                                supportsGenerate = true;
                                break;
                            }
                        }
                    }
                    if (!supportsGenerate) continue;

                    String id = fullName.substring("models/".length());
                    String lower = id.toLowerCase(Locale.ROOT);
                    if (lower.contains("embedding") || lower.contains("imagen") || lower.contains("veo")
                            || lower.contains("tts") || lower.contains("audio") || lower.contains("robotics")
                            || lower.contains("computer-use") || lower.contains("image") || lower.contains("deep-research")) {
                        continue;
                    }
                    if (lower.startsWith("gemini-")) {
                        if (lower.contains("flash-lite")) {
                            flashLite.add(id);
                        } else if (lower.contains("flash")) {
                            flash.add(id);
                        } else {
                            others.add(id);
                        }
                    } else if (lower.startsWith("gemma-")) {
                        gemma.add(id);
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Could not parse Gemini models list JSON: {}", ex.getMessage());
            return List.of();
        }

        Comparator<String> newestFirst = Comparator.reverseOrder();
        flashLite.sort(newestFirst);
        flash.sort(newestFirst);
        others.sort(newestFirst);
        gemma.sort(newestFirst);

        List<String> ordered = new ArrayList<>();
        ordered.addAll(flashLite);
        ordered.addAll(flash);
        ordered.addAll(others);
        ordered.addAll(gemma);
        return ordered;
    }

    private static String extractErrorMessage(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            JsonNode root = JSON_MAPPER.readTree(json);
            String msg = root.path("error").path("message").asString("").trim();
            if (msg.isEmpty()) return null;
            return msg.length() > 260 ? msg.substring(0, 260) : msg;
        } catch (Exception ignored) {
            return null;
        }
    }

    private String buildGeminiJsonPayload(String model,
                                          String systemInstruction,
                                          List<SupportMessage> history,
                                          String latestUserMessage,
                                          boolean disableThinkingBudget) {
        boolean isGemma = model != null && model.toLowerCase(Locale.ROOT).startsWith("gemma-");
        ObjectNode root = JSON_MAPPER.createObjectNode();

        if (!isGemma) {
            ObjectNode sysNode = root.putObject("systemInstruction");
            ArrayNode sysParts = sysNode.putArray("parts");
            sysParts.addObject().put("text", systemInstruction);
        }

        // Xây dựng lịch sử đa lượt chuẩn (gộp các tin liên tiếp cùng vai trò, luôn bắt đầu bằng 'user')
        List<String[]> turns = new ArrayList<>();
        if (history != null && !history.isEmpty()) {
            int start = Math.max(0, history.size() - 14);
            for (int i = start; i < history.size(); i++) {
                SupportMessage m = history.get(i);
                if (m.getContent() == null || m.getContent().isBlank()) continue;
                if ("SYSTEM".equalsIgnoreCase(m.getSenderType())) continue;
                String msgText = m.getContent().trim();
                if (i == history.size() - 1 && "CUSTOMER".equalsIgnoreCase(m.getSenderType())
                        && msgText.equals(latestUserMessage.trim())) {
                    continue;
                }
                if (m.getProductId() != null && msgText.startsWith("Gợi ý sản phẩm:")) {
                    msgText = "[Đã hiển thị thẻ sản phẩm #" + m.getProductId() + ": " + msgText.substring("Gợi ý sản phẩm:".length()).trim() + "]";
                }
                String role = "CUSTOMER".equalsIgnoreCase(m.getSenderType()) ? "user" : "model";
                if (turns.isEmpty() && !"user".equals(role)) {
                    // Gemini API yêu cầu lượt đầu tiên trong contents phải có role = "user"
                    continue;
                }
                if (!turns.isEmpty() && turns.get(turns.size() - 1)[0].equals(role)) {
                    turns.get(turns.size() - 1)[1] = turns.get(turns.size() - 1)[1] + "\n" + msgText;
                } else {
                    turns.add(new String[]{role, msgText});
                }
            }
        }

        String finalUserMsg = isGemma
                ? (systemInstruction + "\n\nKhách hàng nhắn: " + latestUserMessage)
                : latestUserMessage;
        if (!turns.isEmpty() && "user".equals(turns.get(turns.size() - 1)[0])) {
            turns.get(turns.size() - 1)[1] = turns.get(turns.size() - 1)[1] + "\n" + finalUserMsg;
        } else {
            turns.add(new String[]{"user", finalUserMsg});
        }

        ArrayNode contents = root.putArray("contents");
        for (String[] turn : turns) {
            ObjectNode turnNode = contents.addObject();
            turnNode.put("role", turn[0]);
            ArrayNode parts = turnNode.putArray("parts");
            parts.addObject().put("text", turn[1]);
        }

        ObjectNode genConfig = root.putObject("generationConfig");
        genConfig.put("temperature", 0.75);
        genConfig.put("topP", 0.92);
        // Dùng hạn mức token rộng rãi (2048–4096) để các model Gemini 2.5/3.0 có thinking tokens
        // KHÔNG BAO GIỜ bị cắt cụt câu trả lời tiếng Việt giữa chừng!
        genConfig.put("maxOutputTokens", disableThinkingBudget ? 2048 : 4096);
        if (disableThinkingBudget) {
            genConfig.putObject("thinkingConfig").put("thinkingBudget", 0);
        }

        return JSON_MAPPER.writeValueAsString(root);
    }

    static String extractGeminiText(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            JsonNode root = JSON_MAPPER.readTree(json);
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                return null;
            }
            JsonNode first = candidates.get(0);
            String finishReason = first.path("finishReason").asString("");
            if ("MAX_TOKENS".equalsIgnoreCase(finishReason)) {
                log.warn("Gemini response hit MAX_TOKENS limit — output may be truncated");
            }
            JsonNode parts = first.path("content").path("parts");
            if (!parts.isArray() || parts.isEmpty()) {
                return null;
            }

            // Ghép NGUYÊN VẸN toàn bộ các part text không phải "thought": true
            // (khắc phục triệt để lỗi chỉ lấy part cuối cùng khiến câu trả lời bị cụt còn vài chữ như "bạn nhé?")
            StringBuilder answer = new StringBuilder();
            for (JsonNode part : parts) {
                if (part.path("thought").asBoolean(false)) {
                    continue;
                }
                JsonNode textNode = part.get("text");
                if (textNode != null && textNode.isString()) {
                    String chunk = textNode.asString("");
                    if (!chunk.isEmpty()) {
                        answer.append(chunk);
                    }
                }
            }
            String result = answer.toString().trim();
            return result.isEmpty() ? null : result;
        } catch (Exception ex) {
            log.warn("Failed to parse Gemini response JSON: {}", ex.getMessage());
            return null;
        }
    }

    private boolean isWaitingOrBrowsingIntent(String padded) {
        // Nếu khách đang hỏi rõ loại sản phẩm cụ thể (VD: "cho mình tham khảo tivi samsung") thì KHÔNG phải câu bảo đợi!
        if (!detectRequestedProductTypes(padded).isEmpty()) {
            return false;
        }
        if (hasAnyPhrase(padded, "cho minh xem", "cho minh tham khao", "cho minh hoi", "cho minh tu van", "cho minh mua", "cho minh kiem tra")) {
            return false;
        }
        return hasAnyPhrase(padded,
                "doi minh", "doi toi", "doi chut", "doi ti", "cho minh", "cho chut", "cho ti",
                "de minh xem", "de toi xem", "xem xong", "xem them da", "dang xem", "luot xem",
                "tu van tiep", "lat nua", "sau nhe", "tu tu", "suy nghi them", "tham khao them");
    }

    private boolean isFollowUpAboutLastProduct(String padded) {
        return hasAnyPhrase(padded,
                "mau do", "cai do", "san pham do", "con hang khong", "con khong", "co mau nao",
                "may mau", "gia bao nhieu", "bao nhieu tien", "dat qua", "gia cao", "re hon",
                "phien ban nao", "chi tiet hon", "thong so");
    }

    private boolean isAcknowledgementOrThanks(String padded) {
        return hasAnyPhrase(padded,
                "cam on", "thank", "thanks", "tks", "ok", "oke", "okay", "okie",
                "vang", "da vang", "duoc roi", "ro roi", "da hieu", "tot qua", "tuyet voi",
                "nhat tri", "u nhe", "uhm", "ok shop", "ok ban");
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
                "co ban", "ban khong", "co san khong",
                "tivi", "tv", "oled", "qled", "tu lanh", "tu dong", "may giat", "may say", "dieu hoa", "may lanh",
                "robot hut bui", "hut bui", "loa", "soundbar", "loc khong khi", "loc khi", "noi chien",
                "bep tu", "noi com", "may rua bat", "lo vi song", "lo nuong", "ca phe", "quat", "dyson",
                "loc nuoc", "karofi", "tam nuoc", "hut am", "chuong cua", "khoa cua", "khoa van tay",
                "camera", "hub", "may chieu", "am sieu toc", "may xay", "may ep",
                "dien thoai", "iphone", "laptop", "ipad", "macbook", "may tinh", "ban ui", "binh nong lanh",
                "re nhat", "dat nhat");
    }

    private boolean isStoreInfoIntent(String padded) {
        return hasAnyPhrase(padded, "dia chi", "o dau", "cua hang o", "showroom",
                "hotline", "so dien thoai", "gio mo cua", "may gio dong", "con mo cua", "cuoi tuan", "lien he", "sdt");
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

    private static String padWordsStatic(String normalized) {
        String clean = normalized.replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
        return " " + clean + " ";
    }

    private String padWords(String normalized) {
        return padWordsStatic(normalized);
    }

    private static boolean hasAnyPhraseStatic(String padded, String... phrases) {
        for (String p : phrases) {
            if (padded.contains(" " + p + " ")) return true;
        }
        return false;
    }

    private boolean hasAnyPhrase(String padded, String... phrases) {
        return hasAnyPhraseStatic(padded, phrases);
    }

    private boolean isStopWord(String t) {
        return switch (t) {
            case "toi", "minh", "shop", "ban", "cho", "hoi", "can", "muon", "xem", "co", "khong",
                 "nay", "kia", "nao", "duoc", "giup", "voi", "nha", "nhe", "cua", "hay",
                 "thi", "la", "va", "hoac", "nhung", "cac", "mot", "nhieu", "gia", "trieu", "tr",
                 "ai", "ha", "a", "vay", "the", "sao", "gi", "day", "roi", "chua", "phai",
                 "tro", "ly", "bot", "em", "anh", "chi", "ad", "oi", "luon", "nua", "chut",
                 "doi", "xong", "nho", "tiep", "se", "san", "pham",
                 "tu", "van", "mua", "tham", "khao", "tim", "dien", "may", "noi", "cao", "cap",
                 "thong", "dung", "tot", "nhat", "dep", "moi", "loai", "hang", "chinh",
                 "phien", "bien", "mau" -> true;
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
