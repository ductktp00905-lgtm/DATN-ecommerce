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
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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

        StoreSetting store = loadStoreSetting();
        List<Product> activeProducts = loadActiveProducts();
        List<Voucher> activeVouchers = loadActiveVouchers();
        List<Order> customerOrders = loadCustomerOrders(customer);
        BudgetFilter budget = extractBudget(normalized);
        List<Product> matchedProducts = matchProducts(activeProducts, normalized, budget);

        boolean attachCards = shouldAttachProductCards(normalized, matchedProducts, budget);
        List<Product> cardsToAttach = attachCards ? matchedProducts : List.of();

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

        // Lớp 2: Smart Local AI đọc dữ liệu thật từ DB (100% ổn định ngay cả khi offline/chưa có key)
        String localReply = buildLocalSmartReply(
                ticket, customer, content, normalized, store,
                activeProducts, matchedProducts, activeVouchers, customerOrders, budget
        );

        return new AiReplyResult(
                truncateForDb(localReply),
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

    private boolean shouldAttachProductCards(String normalized, List<Product> matched, BudgetFilter budget) {
        if (matched.isEmpty()) return false;
        if (isOrderIntent(normalized) && !isProductIntent(normalized)) return false;
        if (isStoreInfoIntent(normalized) && !isProductIntent(normalized)) return false;
        if (isAccountIntent(normalized) && !isProductIntent(normalized)) return false;
        if (isGreetingOnly(normalized)) return false;
        return isProductIntent(normalized) || budget.isPresent() || !matched.isEmpty();
    }

    String buildLocalSmartReply(SupportTicket ticket,
                                User customer,
                                String rawContent,
                                String normalized,
                                StoreSetting store,
                                List<Product> activeProducts,
                                List<Product> matchedProducts,
                                List<Voucher> activeVouchers,
                                List<Order> customerOrders,
                                BudgetFilter budget) {
        String staffName = (ticket != null && ticket.getAssignedStaff() != null)
                ? displayUserName(ticket.getAssignedStaff())
                : "nhân viên CSKH FlareHub";

        // 1. Yêu cầu gặp nhân viên thật
        if (containsAny(normalized, "gap nhan vien", "noi chuyen voi nguoi", "nhan vien truc tiep",
                "gap admin", "gap tu van vien", "can nguoi ho tro", "chuyen nhan vien")) {
            return "Mình đã ưu tiên chuyển yêu cầu tới " + staffName + " để hỗ trợ bạn trực tiếp sớm nhất!\n"
                    + "• Hotline miễn cước: " + safeText(store.getPhone(), "1800.2097") + "\n"
                    + "• Giờ phục vụ: " + safeText(store.getOpeningHours(), "08:00 - 21:30") + "\n"
                    + "Trong lúc chờ nhân viên phản hồi, bạn cứ nhắn câu hỏi về sản phẩm, đơn hàng hoặc bảo hành để mình hỗ trợ ngay nhé.";
        }

        // 2. Tra cứu đơn hàng / hủy đơn / vận chuyển đơn cụ thể
        if (isOrderIntent(normalized)) {
            return buildOrderSupportReply(normalized, customer, customerOrders, store);
        }

        // 3. Giỏ hàng & hướng dẫn đặt mua
        if (containsAny(normalized, "gio hang", "check gio", "kiem tra gio", "xem gio", "them vao gio")) {
            return "Để kiểm tra giỏ hàng hoặc đặt mua nhanh tại FLAREHUB:\n"
                    + "1. Bấm nút 'Xem giỏ hàng' ở thanh công cụ ngay bên dưới khung chat.\n"
                    + "2. Chọn nút 'Tiến hành thanh toán' để điền địa chỉ nhận hàng, áp mã giảm giá và chọn thanh toán COD hoặc VNPay.\n"
                    + "Nếu bạn cần tìm thêm sản phẩm để thêm trực tiếp từ khung chat, cứ nhắn tên thiết bị nhé!";
        }

        // 4. Mã giảm giá / Voucher / Khuyến mãi / Thu cũ đổi mới
        if (containsAny(normalized, "voucher", "ma giam", "khuyen mai", "uu dai", "giam gia", "thu cu", "doi moi")) {
            return buildVoucherReply(activeVouchers, normalized);
        }

        // 5. Thanh toán / Lỗi VNPay / Trả góp 0%
        if (containsAny(normalized, "thanh toan", "vnpay", "tra gop", "chuyen khoan", "momo", "vietqr", "cod", "loi thanh toan")) {
            return buildPaymentReply(normalized, store);
        }

        // 6. Bảo hành / Đổi trả / Sự cố sản phẩm / Khiếu nại
        if (containsAny(normalized, "bao hanh", "doi tra", "1 doi 1", "bi loi", "bi hong", "truc trac",
                "khong hoat dong", "khieu nai", "hoan tien", "sua chua", "loi san pham")) {
            return buildWarrantyReply(store, staffName);
        }

        // 7. Giao hàng & Lắp đặt
        if (containsAny(normalized, "giao hang", "van chuyen", "phi ship", "lap dat", "bao lau nhan", "ship")) {
            return "Chính sách Giao hàng & Lắp đặt tại FLAREHUB:\n"
                    + "• Giao siêu tốc 2H khu vực nội thành, giao toàn quốc 1–3 ngày.\n"
                    + "• Miễn phí công lắp đặt & khảo sát tận nơi cho Tivi, Tủ lạnh, Máy giặt, Điều hòa.\n"
                    + "• Khách được kiểm tra ngoại quan & chạy thử trước khi thanh toán.\n"
                    + "Cần đặt lịch giao lắp theo khung giờ mong muốn, bạn ghi chú lúc đặt đơn hoặc gọi " + safeText(store.getPhone(), "1800.2097") + " nhé!";
        }

        // 8. Địa chỉ cửa hàng / Giờ mở cửa / Hotline
        if (isStoreInfoIntent(normalized)) {
            return "Thông tin hệ thống " + safeText(store.getStoreName(), "FlareHub Flagship Store") + ":\n"
                    + "• Địa chỉ: " + safeText(store.getAddress(), "Số 134 Nguyễn Thái Học, Q.1, TP.HCM") + "\n"
                    + "• Giờ mở cửa: " + safeText(store.getOpeningHours(), "08:00 - 21:30") + "\n"
                    + "• Hotline mua hàng: " + safeText(store.getPhone(), "1800.2097") + "\n"
                    + "• Email CSKH: " + safeText(store.getEmail(), "cskh@flarehub.vn");
        }

        // 9. Tài khoản / Đăng nhập / Đăng ký / Quên mật khẩu
        if (isAccountIntent(normalized)) {
            return "Hỗ trợ tài khoản FLAREHUB:\n"
                    + "• Đăng nhập / Đăng ký tài khoản mới tại mục 'Tài khoản' trên thanh menu (đường dẫn /auth/login).\n"
                    + "• Nếu tài khoản bị khóa hoặc quên mật khẩu, bạn nhắn giúp mình tên đăng nhập / email đăng ký để " + staffName
                    + " kiểm tra và mở hỗ trợ, hoặc gọi CSKH " + safeText(store.getPhone(), "1800.2097") + ".";
        }

        // 10. So sánh sản phẩm
        if (containsAny(normalized, "so sanh", "nen mua", "khac nhau", "chon cai nao") && !matchedProducts.isEmpty()) {
            return buildComparisonReply(matchedProducts, budget);
        }

        // 11. Tư vấn sản phẩm / Biến thể / Giá / Tồn kho
        if (!matchedProducts.isEmpty() || isProductIntent(normalized) || budget.isPresent()) {
            return buildProductAdviceReply(normalized, activeProducts, matchedProducts, budget);
        }

        // 12. Chào hỏi / Cảm ơn
        if (containsAny(normalized, "cam on", "thank", "tks", "ok shop", "tot qua", "tuyet voi")) {
            return "Rất vui được hỗ trợ bạn! Nếu còn thắc mắc về sản phẩm, đơn hàng, mã giảm giá hay bảo hành, bạn cứ nhắn cho FLAREHUB bất cứ lúc nào nhé.";
        }
        if (isGreetingOnly(normalized)) {
            return "Xin chào! Mình là Trợ lý AI của FLAREHUB, trực hỗ trợ 24/7 cùng " + staffName + ".\n"
                    + "Bạn đang cần hỗ trợ vấn đề nào ạ?\n"
                    + "• Tư vấn sản phẩm & phiên bản theo ngân sách (Tivi, Tủ lạnh, Máy giặt, Điều hòa, Robot hút bụi...)\n"
                    + "• Tra cứu đơn hàng, mã giảm giá, trả góp 0%\n"
                    + "• Bảo hành 12–24 tháng, đổi trả 1 đổi 1 trong 30 ngày & giao lắp tận nơi";
        }

        // 13. Fallback thông minh khi khách gặp khó khăn chung
        return "Mình đã ghi nhận nội dung của bạn và thông báo tới " + staffName + " để theo dõi cùng!\n"
                + "Để mình hỗ trợ chính xác ngay lập tức, bạn có thể cho biết thêm:\n"
                + "• Cần mua / so sánh sản phẩm gì, tầm giá bao nhiêu?\n"
                + "• Nếu gặp khó khăn về đơn hàng / thanh toán / bảo hành, bạn gửi kèm mã đơn (#...) hoặc mô tả ngắn lỗi gặp phải.\n"
                + "• Hoặc liên hệ nhanh hotline " + safeText(store.getPhone(), "1800.2097") + " để được kỹ thuật viên xử lý ngay.";
    }

    private String buildOrderSupportReply(String normalized, User customer, List<Order> orders, StoreSetting store) {
        boolean cancelRequest = containsAny(normalized, "huy don", "huy hang", "khong mua nua");
        if (customer == null) {
            return "Để kiểm tra chính xác tình trạng đơn hàng của bạn, vui lòng đăng nhập tài khoản tại mục 'Đăng nhập' (/auth/login) rồi nhắn lại 'Kiểm tra đơn hàng' nhé.\n"
                    + (cancelRequest
                    ? "Nếu bạn cần hủy đơn gấp khi chưa đăng nhập, hãy nhắn mã đơn + SĐT đặt hàng hoặc gọi ngay " + safeText(store.getPhone(), "1800.2097") + " để nhân viên xử lý kịp thời."
                    : "Nếu bạn đặt đơn không qua tài khoản, hãy gửi kèm mã đơn (#...) hoặc gọi " + safeText(store.getPhone(), "1800.2097") + " để nhân viên tra cứu giúp bạn.");
        }

        if (orders.isEmpty()) {
            return "Mình đã kiểm tra tài khoản " + displayUserName(customer) + " nhưng hiện chưa thấy đơn hàng nào.\n"
                    + "Bạn có thể chọn sản phẩm từ khung chat này hoặc bấm 'Xem giỏ hàng' để hoàn tất đặt mua nhé!";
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
                        sb.append("→ Đơn đang ở trạng thái chờ xử lý, bạn có thể vào mục 'Đơn hàng của tôi' (/orders/my-orders) để hủy ngay hoặc nhắn 'Xác nhận hủy đơn #")
                                .append(found.getOrderID()).append("' để nhân viên hỗ trợ.");
                    } else {
                        sb.append("→ Đơn hiện ở trạng thái '").append(translateOrderStatus(found.getStatus()))
                                .append("' nên không thể tự hủy online. Vui lòng gọi ").append(safeText(store.getPhone(), "1800.2097")).append(" để CSKH hỗ trợ đổi/hủy.");
                    }
                } else {
                    sb.append("Bạn có thể xem chi tiết đầy đủ tại mục 'Đơn hàng của tôi' (/orders/my-orders).");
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
            sb.append("Bạn có thể tự hủy đơn khi đơn còn ở trạng thái 'Chờ xác nhận / Đang xử lý' trong mục Đơn hàng của tôi (/orders/my-orders).");
        } else {
            sb.append("Nhắn kèm mã đơn (VD: 'Kiểm tra đơn #").append(orders.get(0).getOrderID()).append("') nếu bạn muốn xem chi tiết địa chỉ & hỗ trợ cụ thể!");
        }
        return sb.toString();
    }

    private String buildVoucherReply(List<Voucher> activeVouchers, String normalized) {
        StringBuilder sb = new StringBuilder();
        if (activeVouchers.isEmpty()) {
            sb.append("Hiện tại hệ thống chưa có mã voucher công khai nào đang mở, nhưng FLAREHUB đang có:\n");
        } else {
            sb.append("Các mã giảm giá FLAREHUB đang áp dụng ngay hôm nay:\n");
            int count = Math.min(4, activeVouchers.size());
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

    private String buildPaymentReply(String normalized, StoreSetting store) {
        if (containsAny(normalized, "tra gop")) {
            return "Chương trình Trả góp 0% lãi suất tại FLAREHUB:\n"
                    + "• Áp dụng cho hầu hết sản phẩm từ 3.000.000 ₫ (kỳ hạn linh hoạt 6 – 12 tháng).\n"
                    + "• Thủ tục duyệt nhanh chỉ 5 phút qua thẻ tín dụng Visa/Master/JCB hoặc công ty tài chính.\n"
                    + "• Giá trả góp ước tính mỗi tháng hiển thị ngay trong trang chi tiết từng biến thể sản phẩm.\n"
                    + "Bạn muốn xem mức trả góp cho mẫu sản phẩm nào, nhắn tên để mình tính giúp ngay nhé!";
        }
        if (containsAny(normalized, "loi", "khong duoc", "that bai", "tru tien", "khong thanh toan")) {
            return "Nếu bạn gặp sự cố khi thanh toán VNPay / online, hãy thử nhanh 3 bước sau:\n"
                    + "1. Kiểm tra hạn mức giao dịch online, mã OTP ngân hàng và không tải lại trang khi cổng VNPay đang xử lý.\n"
                    + "2. Vào mục 'Đơn hàng của tôi' (/orders/my-orders) để kiểm tra xem đơn đã ghi nhận thanh toán chưa.\n"
                    + "3. Bạn có thể chọn thanh toán khi nhận hàng (COD) để giữ hàng ngay lập tức.\n"
                    + "Nếu tài khoản đã bị trừ tiền nhưng đơn chưa cập nhật, nhắn mã đơn tại đây hoặc gọi "
                    + safeText(store.getPhone(), "1800.2097") + " để bộ phận kế toán đối soát và hoàn xử lý ngay!";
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

    private String buildComparisonReply(List<Product> matched, BudgetFilter budget) {
        StringBuilder sb = new StringBuilder("Mình tóm tắt nhanh để bạn dễ chọn mẫu phù hợp nhất:\n");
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
                                           List<Product> activeProducts,
                                           List<Product> matched,
                                           BudgetFilter budget) {
        if (matched.isEmpty()) {
            if (budget.isPresent()) {
                return "Hiện tại mình chưa tìm thấy mẫu khớp đúng khoảng giá bạn yêu cầu trong danh mục đang bán. "
                        + "Bạn có thể mở rộng ngân sách một chút hoặc cho mình biết loại thiết bị bạn cần (Tivi, Tủ lạnh, Máy giặt, Điều hòa, Robot hút bụi, Khóa thông minh...) để mình lọc mẫu sát nhất nhé!";
            }
            return "FLAREHUB hiện có đầy đủ Tivi 4K/OLED, Tủ lạnh Inverter, Máy giặt sấy, Điều hòa Inverter, Robot hút bụi, Máy lọc không khí, Nồi chiên không dầu và Khóa cửa thông minh. "
                    + "Bạn đang quan tâm dòng thiết bị nào và tầm giá bao nhiêu để mình gợi ý đúng mẫu đang có sẵn hàng nhé!";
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

    List<Product> matchProducts(List<Product> activeProducts, String normalized, BudgetFilter budget) {
        if (activeProducts == null || activeProducts.isEmpty()) return List.of();

        String[] tokens = normalized.replaceAll("[^a-z0-9\\s]", " ").trim().split("\\s+");
        List<AbstractMap.SimpleEntry<Product, Integer>> scored = new ArrayList<>();

        for (Product p : activeProducts) {
            if (!matchesBudget(p, budget)) continue;

            String name = normalize(p.getName());
            String cat = (p.getCategory() != null) ? normalize(p.getCategory().getCategoryName()) : "";
            String desc = normalize(p.getDescription());
            StringBuilder variantBlob = new StringBuilder();
            if (p.getVariants() != null) {
                for (ProductVariant v : p.getVariants()) {
                    variantBlob.append(' ').append(normalize(v.getVariantName()))
                            .append(' ').append(normalize(v.getAttributeColor()))
                            .append(' ').append(normalize(v.getAttributeSize()));
                }
            }
            String vText = variantBlob.toString();

            int score = 0;
            // Alias boosting cho từ khóa ngành hàng tiếng Việt phổ biến
            if (containsAny(normalized, "tivi", "tv", "man hinh", "oled") && (name.contains("tivi") || name.contains("tv") || cat.contains("tivi"))) score += 8;
            if (containsAny(normalized, "tu lanh", "ngan dong", "side by side") && (name.contains("tu lanh") || cat.contains("tu lanh"))) score += 8;
            if (containsAny(normalized, "may giat", "giat say") && (name.contains("may giat") || cat.contains("may giat"))) score += 8;
            if (containsAny(normalized, "dieu hoa", "may lanh", "inverter 1", "hp") && (name.contains("dieu hoa") || cat.contains("dieu hoa"))) score += 8;
            if (containsAny(normalized, "robot", "hut bui", "lau nha") && (name.contains("robot") || cat.contains("robot"))) score += 8;
            if (containsAny(normalized, "loa", "soundbar", "am thanh") && (name.contains("loa") || name.contains("soundbar"))) score += 8;
            if (containsAny(normalized, "loc khong khi", "buimin", "bui min", "loc khi") && (name.contains("loc khong khi") || name.contains("loc khi"))) score += 8;
            if (containsAny(normalized, "noi chien", "chien khong dau") && name.contains("noi chien")) score += 8;
            if (containsAny(normalized, "bep tu", "bep dien", "bosch") && name.contains("bep tu")) score += 8;
            if (containsAny(normalized, "noi com", "cuckoo", "cao tan") && name.contains("noi com")) score += 8;
            if (containsAny(normalized, "ca phe", "espresso", "delonghi", "latte") && name.contains("ca phe")) score += 8;
            if (containsAny(normalized, "quat", "dyson", "khong canh") && name.contains("quat")) score += 8;
            if (containsAny(normalized, "loc nuoc", "karofi", "nong lanh", "ro") && name.contains("loc nuoc")) score += 8;
            if (containsAny(normalized, "hut am", "sharp", "nom am") && name.contains("hut am")) score += 8;
            if (containsAny(normalized, "chuong cua", "aqara", "man hinh") && name.contains("chuong cua")) score += 8;
            if (containsAny(normalized, "khoa cua", "khoa van tay", "kaadas", "smart lock") && name.contains("khoa")) score += 8;
            if (containsAny(normalized, "camera", "ezviz", "giam sat") && name.contains("camera")) score += 8;

            for (String t : tokens) {
                if (t.length() < 2 || isStopWord(t)) continue;
                if (name.contains(t)) score += 4;
                if (cat.contains(t)) score += 3;
                if (vText.contains(t)) score += 2;
                if (desc.contains(t)) score += 1;
            }

            if (score > 0) {
                scored.add(new AbstractMap.SimpleEntry<>(p, score));
            }
        }

        if (!scored.isEmpty()) {
            boolean preferCheapest = containsAny(normalized, "re nhat", "gia re", "tiet kiem");
            boolean preferPremium = containsAny(normalized, "cao cap", "xin nhat", "dat nhat", "flagship");
            scored.sort((a, b) -> {
                int cmp = Integer.compare(b.getValue(), a.getValue());
                if (cmp != 0) return cmp;
                if (preferCheapest) return safePrice(a.getKey().getMinPrice()).compareTo(safePrice(b.getKey().getMinPrice()));
                if (preferPremium) return safePrice(b.getKey().getMaxPrice()).compareTo(safePrice(a.getKey().getMaxPrice()));
                return Integer.compare(b.getKey().getTotalVariantStock(), a.getKey().getTotalVariantStock());
            });
            return scored.stream().limit(3).map(AbstractMap.SimpleEntry::getKey).toList();
        }

        // Nếu có ngân sách hoặc yêu cầu gợi ý sản phẩm nổi bật/bán chạy
        if (budget.isPresent() || isProductIntent(normalized)) {
            List<Product> filtered = activeProducts.stream()
                    .filter(p -> matchesBudget(p, budget))
                    .toList();
            if (containsAny(normalized, "re nhat", "gia re", "tiet kiem")) {
                return filtered.stream()
                        .sorted(Comparator.comparing(p -> safePrice(p.getMinPrice())))
                        .limit(3)
                        .toList();
            }
            return filtered.stream().limit(3).toList();
        }

        return List.of();
    }

    private ProductVariant findBestMatchingVariant(Product p, String normalized, BudgetFilter budget) {
        if (p.getVariants() == null || p.getVariants().isEmpty()) return null;
        String[] tokens = normalized.replaceAll("[^a-z0-9\\s]", " ").trim().split("\\s+");
        ProductVariant best = null;
        int bestScore = 0;

        for (ProductVariant v : p.getVariants()) {
            if (budget.isPresent() && !priceMatchesBudget(v.getPrice(), budget)) continue;
            String vText = normalize(v.getVariantName() + " " + v.getAttributeColor() + " " + v.getAttributeSize());
            int score = 0;
            for (String t : tokens) {
                if (t.length() < 2 || isStopWord(t)) continue;
                if (vText.contains(t)) score += 3;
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
        sb.append("Nhiệm vụ: Trả lời ngắn gọn, lịch sự, chính xác 100% theo dữ liệu thực tế bên dưới khi nhân viên chưa kịp phản hồi. ");
        sb.append("Không bịa đặt giá, tồn kho, mã giảm giá hoặc trạng thái đơn hàng. Trả lời bằng tiếng Việt dễ đọc, tối đa 140 từ, không dùng markdown phức tạp (chỉ dùng gạch đầu dòng •).\n\n");

        sb.append("[THÔNG TIN CỬA HÀNG]\n");
        sb.append("Tên: ").append(safeText(store.getStoreName(), "FlareHub")).append("\n");
        sb.append("Địa chỉ: ").append(safeText(store.getAddress(), "")).append("\n");
        sb.append("Hotline: ").append(safeText(store.getPhone(), "1800.2097")).append(" | Email: ").append(safeText(store.getEmail(), "cskh@flarehub.vn")).append("\n");
        sb.append("Giờ mở cửa: ").append(safeText(store.getOpeningHours(), "08:00 - 21:30")).append("\n");
        sb.append("Chính sách: Chính hãng 100%, bảo hành 12-24 tháng, 1 đổi 1 trong 30 ngày lỗi NSX, giao siêu tốc 2H miễn phí lắp đặt Tivi/Tủ lạnh/Máy giặt/Điều hòa, trả góp 0% duyệt 5 phút, thu cũ đổi mới trợ giá 2.5tr, thanh toán COD/VNPay/VietQR/MoMo.\n\n");

        sb.append("[SẢN PHẨM LIÊN QUAN / ĐANG BÁN]\n");
        List<Product> catalogSlice = !matchedProducts.isEmpty() ? matchedProducts : activeProducts.stream().limit(8).toList();
        for (Product p : catalogSlice) {
            sb.append("- ").append(p.getName()).append(" (").append(formatVnd(p.getMinPrice())).append(" - ").append(formatVnd(p.getMaxPrice()))
                    .append(", tổng kho: ").append(p.getTotalVariantStock()).append(")");
            if (p.getVariants() != null && !p.getVariants().isEmpty()) {
                sb.append(" | Biến thể: ");
                int vLim = Math.min(4, p.getVariants().size());
                for (int i = 0; i < vLim; i++) {
                    ProductVariant v = p.getVariants().get(i);
                    if (i > 0) sb.append("; ");
                    sb.append(v.getVariantName()).append(" ").append(formatVnd(v.getPrice())).append(" (kho ").append(v.getStock()).append(")");
                }
            }
            sb.append("\n");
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

    private boolean isOrderIntent(String normalized) {
        return containsAny(normalized, "don hang", "kiem tra don", "tra cuu don", "ma don",
                "tinh trang don", "don cua toi", "huy don", "bao gio giao don", "don #")
                || ORDER_ID_PATTERN.matcher(normalized).find();
    }

    private boolean isProductIntent(String normalized) {
        return containsAny(normalized, "tu van", "goi y", "san pham", "mua", "gia", "tim",
                "tivi", "tv", "oled", "tu lanh", "may giat", "dieu hoa", "may lanh", "robot", "hut bui",
                "loa", "soundbar", "loc khong khi", "loc khi", "noi chien", "bep tu", "noi com", "ca phe",
                "quat", "dyson", "loc nuoc", "karofi", "hut am", "chuong cua", "khoa", "camera",
                "nha bep", "an ninh", "ban chay", "noi bat", "con hang", "phien ban", "bien the", "inch", "hp");
    }

    private boolean isStoreInfoIntent(String normalized) {
        return containsAny(normalized, "dia chi", "o dau", "cua hang", "showroom",
                "hotline", "so dien thoai", "gio mo cua", "may gio dong", "lien he");
    }

    private boolean isAccountIntent(String normalized) {
        return containsAny(normalized, "dang nhap", "dang ky", "quen mat khau", "tai khoan", "bi khoa");
    }

    private boolean isGreetingOnly(String normalized) {
        String trimmed = normalized.replaceAll("[^a-z0-9\\s]", "").trim();
        return trimmed.equals("hi") || trimmed.equals("hello") || trimmed.equals("alo")
                || trimmed.equals("chao") || trimmed.equals("xin chao") || trimmed.equals("chao shop")
                || trimmed.equals("shop oi") || trimmed.equals("ad oi");
    }

    private boolean isStopWord(String t) {
        return switch (t) {
            case "toi", "minh", "shop", "ban", "cho", "hoi", "can", "muon", "xem", "co", "khong",
                 "nay", "kia", "nao", "duoc", "giup", "voi", "nha", "nhe", "cua", "hay",
                 "thi", "la", "va", "hoac", "nhung", "cac", "mot", "nhieu", "gia", "trieu", "tr" -> true;
            default -> false;
        };
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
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
