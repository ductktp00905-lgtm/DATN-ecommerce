package com.example.DATN.service;

import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.SupportTicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI Ordering Agent trong khung chat hỗ trợ khách hàng:
 * - Nhận diện khi khách muốn lên đơn sau khi tìm/xem sản phẩm.
 * - Tự động hỏi đầy đủ: Sản phẩm -> Biến thể -> Số lượng -> SĐT & Địa chỉ giao hàng -> Phương thức thanh toán -> Xác nhận.
 * - Hỗ trợ điền nhiều thông tin trong 1 câu (multi-slot extraction) và tự động tạo đơn hàng thật trong DB + trừ kho + chia nhân viên.
 */
@Service
public class SupportAiOrderAgentService {

    private static final Logger log = LoggerFactory.getLogger(SupportAiOrderAgentService.class);

    public static final String STATE_AWAITING_PRODUCT = "AWAITING_PRODUCT";
    public static final String STATE_AWAITING_VARIANT = "AWAITING_VARIANT";
    public static final String STATE_AWAITING_QUANTITY = "AWAITING_QUANTITY";
    public static final String STATE_AWAITING_SHIPPING = "AWAITING_SHIPPING";
    public static final String STATE_AWAITING_PAYMENT = "AWAITING_PAYMENT";
    public static final String STATE_AWAITING_CONFIRM = "AWAITING_CONFIRM";

    private static final Pattern PHONE_PATTERN = Pattern.compile("(0\\d{8,10})");
    private static final Pattern QTY_EXPLICIT_PATTERN = Pattern.compile(
            "(?:so luong|sl|mua|dat|lay)\\s*[:=]?\\s*(\\d{1,3})\\b|\\b(\\d{1,3})\\s*(?:cai|chiec|may|bo|con|sp|san pham)\\b");
    private static final Pattern PURE_NUMBER_PATTERN = Pattern.compile("^\\s*(?:so|chon|ban|mau|muc)?\\s*#?(\\d{1,3})\\s*$");
    private static final Pattern PRODUCT_ID_HASH_PATTERN = Pattern.compile("#(\\d{1,6})\\b");

    @Autowired(required = false)
    private OrderService orderService;

    @Autowired(required = false)
    private ProductRepository productRepository;

    @Autowired(required = false)
    private OrderRepository orderRepository;

    @Autowired(required = false)
    private SupportTicketRepository ticketRepository;

    public boolean isConfirmIntent(String rawContent) {
        if (rawContent == null || rawContent.isBlank()) return false;
        String norm = normalizeText(rawContent);
        return isConfirmOrderIntent(norm, " " + norm + " ");
    }

    public Optional<SupportAiAssistantService.AiReplyResult> tryHandleOrderingFlow(
            SupportTicket ticket,
            User customer,
            String rawContent,
            String normalized,
            String padded,
            List<Product> activeProducts,
            List<Product> matchedProducts,
            Product lastDiscussedProduct) {

        if (ticket == null || orderService == null) {
            return Optional.empty();
        }

        boolean inOrderFlow = ticket.hasActiveAiOrderDraft();
        boolean wantsToOrder = isOrderCreationIntent(normalized, padded);

        if (!inOrderFlow && !wantsToOrder) {
            return Optional.empty();
        }

        // 1. Nếu khách muốn hủy quy trình lên đơn hiện tại
        if (inOrderFlow && isCancelOrderFlowIntent(normalized, padded)) {
            ticket.clearAiOrderDraft();
            saveTicketSafe(ticket);
            return Optional.of(reply("Mình đã hủy thao tác lên đơn giúp bạn rồi ạ. Khi nào cần tìm sản phẩm hoặc đặt lại, bạn cứ nhắn mình nhé!", List.of()));
        }

        // 1b. Nếu đang dở luồng lên đơn cho SP cũ nhưng khách hỏi chủ đề khác (bảo hành, mã giảm giá, tra cứu đơn...)
        //     hoặc khách chuyển sang SẢN PHẨM / NGÀNH HÀNG KHÁC (VD: đang hỏi Loa Soundbar mà khách nhắn "tôi đang muốn mua điều hòa cơ mà")
        if (inOrderFlow && isOffTopicSupportQuery(padded)) {
            ticket.clearAiOrderDraft();
            saveTicketSafe(ticket);
            return Optional.empty();
        }

        Product currentDraftProduct = null;
        if (inOrderFlow && ticket.getAiOrderProductId() != null) {
            Integer savedPid = ticket.getAiOrderProductId();
            for (Product p : activeProducts) {
                if (savedPid.equals(p.getProductID())) {
                    currentDraftProduct = p;
                    break;
                }
            }
            if (currentDraftProduct == null && productRepository != null) {
                currentDraftProduct = productRepository.findById(savedPid).orElse(null);
            }
        }

        boolean switchedToDifferentCatalog = false;
        if (currentDraftProduct != null) {
            final Integer draftPid = currentDraftProduct.getProductID();
            boolean matchesContainCurrent = matchedProducts != null && matchedProducts.stream()
                    .anyMatch(p -> draftPid != null && draftPid.equals(p.getProductID()));
            boolean mentionsDifferentCategory = mentionsCategoryNotMatchingProduct(padded, currentDraftProduct);

            if ((matchedProducts != null && !matchedProducts.isEmpty() && !matchesContainCurrent)
                    || mentionsDifferentCategory) {
                // Khách đã đổi sang sản phẩm / ngành hàng khác -> xóa ngay bản nháp SP cũ!
                ticket.clearAiOrderDraft();
                saveTicketSafe(ticket);
                currentDraftProduct = null;
                inOrderFlow = false;
                switchedToDifferentCatalog = true;

                // Nếu shop không có SP nào khớp ngành hàng mới -> nhường lại cho AI chính trả lời rõ ràng
                if (matchedProducts == null || matchedProducts.isEmpty()) {
                    return Optional.empty();
                }
            }
        }

        // 1c. Nếu khách nhắn nhu cầu chung theo ngành hàng (VD: "tôi đang muốn mua điều hòa") và có nhiều mẫu khớp (> 1 sản phẩm),
        //     KHÔNG ép chọn bừa 1 mẫu mà liệt kê các mẫu đúng ngành hàng kèm thẻ sản phẩm để khách chọn!
        if ((!inOrderFlow || STATE_AWAITING_PRODUCT.equals(ticket.getAiOrderState()) || switchedToDifferentCatalog)
                && matchedProducts != null && matchedProducts.size() > 1
                && !PRODUCT_ID_HASH_PATTERN.matcher(rawContent).find()
                && !hasExplicitSingleModelMatch(normalized, matchedProducts)) {
            List<Product> inStockMatches = matchedProducts.stream()
                    .filter(p -> p.getTotalVariantStock() > 0)
                    .limit(4)
                    .toList();
            if (inStockMatches.size() > 1) {
                ticket.clearAiOrderDraft();
                ticket.setAiOrderState(STATE_AWAITING_PRODUCT);
                saveTicketSafe(ticket);
                return Optional.of(reply(buildProductChoicePrompt(inStockMatches), inStockMatches));
            }
        }

        // 2. Xác định sản phẩm khách muốn đặt
        Product targetProduct = resolveTargetProduct(ticket, rawContent, normalized, activeProducts, matchedProducts, lastDiscussedProduct, inOrderFlow);
        if (targetProduct == null) {
            ticket.setAiOrderState(STATE_AWAITING_PRODUCT);
            saveTicketSafe(ticket);
            return Optional.of(reply(
                    "Mình rất sẵn lòng lên đơn tự động cho bạn! Bạn vui lòng nhắn **tên sản phẩm** (hoặc mã `#ID`) bạn muốn đặt mua nhé (VD: *Tủ lạnh Hitachi*, *Smart Tivi Samsung 55 inch*...).",
                    List.of()));
        }

        // Nếu đổi sang sản phẩm khác so với bản nháp cũ -> reset biến thể & số lượng
        if (ticket.getAiOrderProductId() != null && !targetProduct.getProductID().equals(ticket.getAiOrderProductId())) {
            ticket.setAiOrderVariantId(null);
            ticket.setAiOrderQuantity(null);
        }
        ticket.setAiOrderProductId(targetProduct.getProductID());

        // Kiểm tra còn hàng hay không
        if (targetProduct.getTotalVariantStock() <= 0) {
            ticket.clearAiOrderDraft();
            saveTicketSafe(ticket);
            return Optional.of(reply(
                    "Rất tiếc, sản phẩm **" + targetProduct.getName() + "** hiện đang **tạm hết hàng** nên mình chưa thể lên đơn ngay được. Bạn có muốn mình gợi ý mẫu tương tự còn sẵn không ạ?",
                    List.of()));
        }

        // Yêu cầu đăng nhập nếu khách vãng lai chưa đăng nhập
        if (customer == null || customer.getUserID() == null) {
            saveTicketSafe(ticket);
            return Optional.of(reply(
                    "Mình đã ghi nhận bạn muốn đặt **" + targetProduct.getName() + "**.\n"
                            + "Để AI tự động tạo đơn hàng và lưu vào lịch sử đơn của bạn, vui lòng đăng nhập tài khoản FlareHub tại /auth/login rồi quay lại khung chat nhắn **\"lên đơn\"** để mình chốt ngay cho bạn nhé!",
                    List.of(targetProduct)));
        }

        // 3. Xác định Biến thể (nếu sản phẩm có biến thể)
        List<ProductVariant> allVariants = targetProduct.getVariants() != null ? targetProduct.getVariants() : List.of();
        List<ProductVariant> inStockVariants = allVariants.stream()
                .filter(v -> v.getStock() != null && v.getStock() > 0)
                .toList();

        ProductVariant selectedVariant = null;
        if (!inStockVariants.isEmpty()) {
            if (ticket.getAiOrderVariantId() != null) {
                Integer vid = ticket.getAiOrderVariantId();
                selectedVariant = inStockVariants.stream()
                        .filter(v -> vid.equals(v.getVariantID()))
                        .findFirst()
                        .orElse(null);
            }
            if (selectedVariant == null) {
                if (inStockVariants.size() == 1) {
                    selectedVariant = inStockVariants.get(0);
                } else {
                    // Thử nhận diện biến thể từ câu khách vừa nhắn (theo số thứ tự hoặc từ khóa kích thước/màu sắc)
                    selectedVariant = matchVariantFromMessage(
                            rawContent, normalized, inStockVariants,
                            STATE_AWAITING_VARIANT.equals(ticket.getAiOrderState()));

                    // Nếu khách gõ đúng 1 biến thể nhưng biến thể đó hết hàng -> báo rõ
                    if (selectedVariant == null) {
                        ProductVariant oosHit = matchOutOfStockVariant(normalized, allVariants);
                        if (oosHit != null) {
                            ticket.setAiOrderState(STATE_AWAITING_VARIANT);
                            saveTicketSafe(ticket);
                            return Optional.of(reply(
                                    "Phiên bản **" + oosHit.getVariantName() + "** của **" + targetProduct.getName()
                                            + "** hiện đã **hết hàng**.\n"
                                            + buildVariantPrompt(targetProduct, inStockVariants),
                                    List.of()));
                        }
                    }
                }
            }
            if (selectedVariant != null) {
                ticket.setAiOrderVariantId(selectedVariant.getVariantID());
            } else {
                // Nếu khách có nhắc số lượng trước thì vẫn lưu lại luôn để đỡ hỏi lại
                Integer earlyQty = extractQuantity(normalized, false);
                if (earlyQty != null && earlyQty > 0) {
                    ticket.setAiOrderQuantity(earlyQty);
                }
                ticket.setAiOrderState(STATE_AWAITING_VARIANT);
                saveTicketSafe(ticket);
                return Optional.of(reply(buildVariantPrompt(targetProduct, inStockVariants), List.of()));
            }
        }

        int availableStock = selectedVariant != null
                ? (selectedVariant.getStock() != null ? selectedVariant.getStock() : 0)
                : (targetProduct.getStock() != null ? targetProduct.getStock() : 0);

        // 4. Xác định Số lượng
        boolean awaitingQty = STATE_AWAITING_QUANTITY.equals(ticket.getAiOrderState());
        Integer parsedQty = extractQuantity(normalized, awaitingQty);
        if (parsedQty != null) {
            if (parsedQty <= 0) {
                ticket.setAiOrderState(STATE_AWAITING_QUANTITY);
                saveTicketSafe(ticket);
                return Optional.of(reply("Số lượng đặt mua phải từ **1** trở lên. Bạn muốn đặt mấy chiếc ạ?", List.of()));
            }
            if (parsedQty > availableStock) {
                ticket.setAiOrderState(STATE_AWAITING_QUANTITY);
                saveTicketSafe(ticket);
                return Optional.of(reply(
                        "Hiện phiên bản này chỉ còn **" + availableStock + " chiếc** trong kho (bạn đang chọn " + parsedQty
                                + "). Bạn vui lòng nhập số lượng từ **1 đến " + availableStock + "** nhé!",
                        List.of()));
            }
            ticket.setAiOrderQuantity(parsedQty);
        }

        if (ticket.getAiOrderQuantity() == null || ticket.getAiOrderQuantity() <= 0) {
            ticket.setAiOrderState(STATE_AWAITING_QUANTITY);
            saveTicketSafe(ticket);
            String varLabel = selectedVariant != null ? (" — phiên bản **" + selectedVariant.getVariantName() + "** (" + formatVnd(selectedVariant.getPrice()) + ")") : "";
            return Optional.of(reply(
                    "Đã chọn **" + targetProduct.getName() + "**" + varLabel + " (còn **" + availableStock + "** chiếc).\n"
                            + "Bạn muốn đặt **số lượng bao nhiêu** ạ? (Bạn cũng có thể nhắn kèm luôn địa chỉ nhận hàng & COD/VNPay để mình lên đơn nhanh hơn!)",
                    List.of()));
        }

        // 5. Trích xuất SĐT, Địa chỉ nhận hàng & Phương thức thanh toán nếu khách đã cung cấp
        extractPhoneAndAddressAndPayment(ticket, customer, rawContent, normalized, padded);

        // Nếu thiếu SĐT hoặc Địa chỉ -> hỏi gọn 1 lần (kèm gợi ý địa chỉ đơn gần nhất nếu có)
        if (isBlank(ticket.getAiOrderAddress()) || isBlank(ticket.getAiOrderPhone())) {
            ticket.setAiOrderState(STATE_AWAITING_SHIPPING);
            saveTicketSafe(ticket);
            String savedAddr = findRecentShippingAddress(customer);
            String defaultPhone = customer.getPhone() != null ? customer.getPhone().trim() : "";

            StringBuilder ask = new StringBuilder();
            ask.append("Mình đã ghi nhận **").append(ticket.getAiOrderQuantity()).append("x ")
                    .append(targetProduct.getName());
            if (selectedVariant != null) {
                ask.append(" (").append(selectedVariant.getVariantName()).append(")");
            }
            ask.append("**.\n");

            if (!isBlank(savedAddr)) {
                ask.append("Bạn vui lòng cung cấp **Địa chỉ giao hàng** + **SĐT nhận hàng** và hình thức thanh toán (**COD** hay **VNPay**) nhé.\n");
                ask.append("💡 Hoặc nhắn **\"dùng địa chỉ cũ, COD\"** nếu muốn giao về địa chỉ gần nhất: *").append(savedAddr).append("*");
            } else if (!isBlank(defaultPhone)) {
                ticket.setAiOrderPhone(defaultPhone);
                saveTicketSafe(ticket);
                ask.append("SĐT tài khoản của bạn là **").append(defaultPhone)
                        .append("**. Bạn vui lòng nhắn **Địa chỉ giao hàng** (và chọn **COD** hay **VNPay**) để mình lên đơn nhé!");
            } else {
                ask.append("Bạn vui lòng nhắn **Số điện thoại + Địa chỉ giao hàng** và hình thức thanh toán (**COD** hay **VNPay**) nhé!\n");
                ask.append("*(VD: 0987654321, 134 Nguyễn Thái Học, Q.1, TP.HCM - COD)*");
            }
            return Optional.of(reply(ask.toString(), List.of()));
        }

        // 6. Nếu chưa chọn phương thức thanh toán -> hỏi COD hay VNPay
        if (isBlank(ticket.getAiOrderPaymentMethod())) {
            ticket.setAiOrderState(STATE_AWAITING_PAYMENT);
            saveTicketSafe(ticket);
            return Optional.of(reply(
                    "Đã lưu địa chỉ nhận hàng: **" + ticket.getAiOrderAddress() + "** (SĐT: **" + ticket.getAiOrderPhone() + "**).\n"
                            + "Bạn muốn thanh toán bằng **Tiền mặt khi nhận hàng (COD)** hay **Thanh toán online VNPay** ạ?",
                    List.of()));
        }

        // 7. Đã có đủ mọi thông tin!
        BigDecimal unitPrice = selectedVariant != null && selectedVariant.getPrice() != null
                ? selectedVariant.getPrice()
                : (targetProduct.getPrice() != null ? targetProduct.getPrice() : BigDecimal.ZERO);
        BigDecimal totalPrice = unitPrice.multiply(BigDecimal.valueOf(ticket.getAiOrderQuantity()));

        // Nếu đang ở bước chờ xác nhận và khách bấm xác nhận -> TỰ ĐỘNG TẠO ĐƠN THẬT!
        if (STATE_AWAITING_CONFIRM.equals(ticket.getAiOrderState()) && isConfirmOrderIntent(normalized, padded)) {
            return Optional.of(executeOrderPlacement(ticket, customer, targetProduct, selectedVariant, unitPrice, totalPrice));
        }

        // Chuyển sang bước AWAITING_CONFIRM và hiển thị tóm tắt đầy đủ cho khách duyệt
        ticket.setAiOrderState(STATE_AWAITING_CONFIRM);
        saveTicketSafe(ticket);
        String payLabel = "VNPAY".equalsIgnoreCase(ticket.getAiOrderPaymentMethod())
                ? "Chuyển khoản online VNPay"
                : "Tiền mặt khi nhận hàng (COD)";

        StringBuilder summary = new StringBuilder();
        summary.append("📋 **XÁC NHẬN THÔNG TIN LÊN ĐƠN TỰ ĐỘNG**\n");
        summary.append("• Sản phẩm: **").append(targetProduct.getName()).append("**\n");
        if (selectedVariant != null) {
            summary.append("• Biến thể: **").append(selectedVariant.getVariantName()).append("**\n");
        }
        summary.append("• Số lượng: **").append(ticket.getAiOrderQuantity()).append("** × ")
                .append(formatVnd(unitPrice)).append("\n");
        summary.append("• Tổng thanh toán: **").append(formatVnd(totalPrice)).append("**\n");
        summary.append("• Người nhận & SĐT: **").append(displayCustomerName(customer))
                .append(" (").append(ticket.getAiOrderPhone()).append(")**\n");
        summary.append("• Địa chỉ giao: **").append(ticket.getAiOrderAddress()).append("**\n");
        summary.append("• Thanh toán: **").append(payLabel).append("**\n\n");
        summary.append("Bạn kiểm tra lại giúp mình nhé! Nhắn **\"Xác nhận\"** để AI tự động chốt đơn ngay, hoặc nhắn **\"Hủy\"** nếu muốn dừng lại.");

        return Optional.of(reply(summary.toString(), List.of()));
    }

    private SupportAiAssistantService.AiReplyResult executeOrderPlacement(
            SupportTicket ticket,
            User customer,
            Product product,
            ProductVariant variant,
            BigDecimal unitPrice,
            BigDecimal totalPrice) {
        try {
            int qty = ticket.getAiOrderQuantity();
            String paymentMethod = "VNPAY".equalsIgnoreCase(ticket.getAiOrderPaymentMethod()) ? "VNPAY" : "CASH";
            String cName = displayCustomerName(customer);
            String phone = ticket.getAiOrderPhone();
            String addr = ticket.getAiOrderAddress();
            String fullShippingAddress = addr.contains(phone)
                    ? addr
                    : (cName + " (" + phone + ") - " + addr);

            String img = (variant != null && variant.getImageURL() != null && !variant.getImageURL().isBlank())
                    ? variant.getImageURL()
                    : product.getImageURL();

            Cart tempCart = new Cart();
            tempCart.addItem(new CartItem(
                    product.getProductID(),
                    variant != null ? variant.getVariantID() : null,
                    product.getName(),
                    variant != null ? variant.getVariantName() : null,
                    unitPrice,
                    qty,
                    img
            ));

            Order created = orderService.checkout(customer.getUserID(), tempCart, fullShippingAddress, paymentMethod, null);
            Order confirmed = orderService.confirmCheckoutOrder(created.getOrderID(), customer.getUserID());

            ticket.clearAiOrderDraft();
            saveTicketSafe(ticket);

            String assignedStaffText = (confirmed.getAssignedStaff() != null)
                    ? "\n• Nhân viên tiếp nhận: **" + displayCustomerName(confirmed.getAssignedStaff()) + "**"
                    : "";
            String payNote = "VNPAY".equalsIgnoreCase(paymentMethod)
                    ? "Chuyển khoản online VNPay"
                    : "Tiền mặt khi nhận hàng (COD)";

            String msg = "🤖 **AI AGENT ĐÃ TỰ ĐỘNG THAO TÁC ĐẶT HÀNG THÀNH CÔNG THAY CHO BẠN!**\n"
                    + "✓ 1. Chọn đúng thiết bị: **" + qty + "x " + product.getName()
                    + (variant != null ? " (" + variant.getVariantName() + ")" : "") + "**\n"
                    + "✓ 2. Kiểm tra tồn kho & chốt giá: **" + formatVnd(confirmed.getTotalAmount() != null ? confirmed.getTotalAmount() : totalPrice) + "**\n"
                    + "✓ 3. Tự động tạo & xác nhận đơn hàng: **#" + confirmed.getOrderID() + "** (" + payNote + ")\n"
                    + "✓ 4. Giao về: **" + addr + "** (SĐT: " + phone + ")"
                    + assignedStaffText + "\n"
                    + "• Bạn không cần tự thao tác đặt lại nữa — xem hóa đơn chi tiết tại: /orders/" + confirmed.getOrderID();

            return reply(msg, List.of());
        } catch (Exception ex) {
            log.warn("AI Agent failed to place order for ticket #{}: {}", ticket.getTicketID(), ex.getMessage());
            ticket.clearAiOrderDraft();
            saveTicketSafe(ticket);
            return reply(
                    "Rất tiếc, chưa thể hoàn tất lên đơn tự động do: **" + ex.getMessage()
                            + "**. Bạn có thể thử đặt lại hoặc nhắn mình hỗ trợ thêm nhé!",
                    List.of());
        }
    }

    private Product resolveTargetProduct(SupportTicket ticket,
                                         String rawContent,
                                         String normalized,
                                         List<Product> activeProducts,
                                         List<Product> matchedProducts,
                                         Product lastDiscussedProduct,
                                         boolean inOrderFlow) {
        // Nếu khách gõ mã #ID tường minh
        Matcher idMatcher = PRODUCT_ID_HASH_PATTERN.matcher(rawContent);
        if (idMatcher.find()) {
            try {
                Integer pid = Integer.valueOf(idMatcher.group(1));
                for (Product p : activeProducts) {
                    if (pid.equals(p.getProductID())) return p;
                }
            } catch (NumberFormatException ignored) {
            }
        }

        // Nếu đang ở giữa luồng lên đơn và đã chọn sẵn sản phẩm -> giữ nguyên sản phẩm đó (trừ khi khách ở bước AWAITING_PRODUCT)
        if (inOrderFlow && ticket.getAiOrderProductId() != null && !STATE_AWAITING_PRODUCT.equals(ticket.getAiOrderState())) {
            Integer savedPid = ticket.getAiOrderProductId();
            for (Product p : activeProducts) {
                if (savedPid.equals(p.getProductID())) return p;
            }
            if (productRepository != null) {
                Product p = productRepository.findById(savedPid).orElse(null);
                if (p != null) return p;
            }
        }

        // Nếu câu hiện tại khớp trực tiếp tên sản phẩm
        if (matchedProducts != null && !matchedProducts.isEmpty()) {
            return matchedProducts.get(0);
        }

        // Chỉ fallback về sản phẩm vừa tư vấn nếu câu hiện tại KHÔNG đề cập sang ngành hàng khác
        if (lastDiscussedProduct != null && !mentionsCategoryNotMatchingProduct(" " + normalized + " ", lastDiscussedProduct)) {
            return lastDiscussedProduct;
        }

        // Thử tìm kiếm mờ trực tiếp trong danh sách sản phẩm nếu khách đang trả lời ở bước AWAITING_PRODUCT
        if (STATE_AWAITING_PRODUCT.equals(ticket.getAiOrderState()) && activeProducts != null) {
            for (Product p : activeProducts) {
                if (p.getName() != null && normalizeText(p.getName()).contains(normalized) && normalized.length() >= 3) {
                    return p;
                }
            }
        }
        return null;
    }

    private ProductVariant matchVariantFromMessage(String rawContent,
                                                   String normalized,
                                                   List<ProductVariant> inStockVariants,
                                                   boolean allowNumericIndex) {
        if (inStockVariants == null || inStockVariants.isEmpty()) return null;

        // 1. Chọn theo số thứ tự (1, 2, 3...) khi đang ở bước hỏi biến thể
        if (allowNumericIndex) {
            Matcher numM = PURE_NUMBER_PATTERN.matcher(normalized);
            if (numM.matches()) {
                int idx = Integer.parseInt(numM.group(1)) - 1;
                if (idx >= 0 && idx < inStockVariants.size()) {
                    return inStockVariants.get(idx);
                }
            }
            Matcher chonM = Pattern.compile("(?:chon|ban|mau|so|loai)\\s*#?(\\d{1,2})\\b").matcher(normalized);
            if (chonM.find()) {
                int idx = Integer.parseInt(chonM.group(1)) - 1;
                if (idx >= 0 && idx < inStockVariants.size()) {
                    return inStockVariants.get(idx);
                }
            }
        }

        // 2. Chấm điểm khớp theo tên biến thể / kích thước / màu sắc
        ProductVariant best = null;
        int bestScore = 0;
        for (ProductVariant v : inStockVariants) {
            int score = scoreVariantMatch(normalized, v);
            if (score > bestScore) {
                bestScore = score;
                best = v;
            }
        }
        return bestScore >= 2 ? best : null;
    }

    private ProductVariant matchOutOfStockVariant(String normalized, List<ProductVariant> allVariants) {
        if (allVariants == null) return null;
        ProductVariant best = null;
        int bestScore = 0;
        for (ProductVariant v : allVariants) {
            if (v.getStock() != null && v.getStock() > 0) continue;
            int score = scoreVariantMatch(normalized, v);
            if (score > bestScore) {
                bestScore = score;
                best = v;
            }
        }
        return bestScore >= 3 ? best : null;
    }

    private int scoreVariantMatch(String normalizedMsg, ProductVariant v) {
        if (normalizedMsg == null || normalizedMsg.isBlank() || v == null) return 0;
        int score = 0;
        String vName = normalizeText(v.getVariantName());
        String vSize = normalizeText(v.getAttributeSize());
        String vColor = normalizeText(v.getAttributeColor());

        if (!vName.isEmpty() && normalizedMsg.contains(vName)) {
            score += 6;
        }
        if (!vSize.isEmpty() && normalizedMsg.contains(vSize)) {
            score += 3;
        } else if (!vSize.isEmpty()) {
            // Khớp số kích thước chính (VD: "55" trong "55 inch", "569" trong "569 lít")
            Matcher m = Pattern.compile("(\\d+(?:[.,]\\d+)?)").matcher(vSize);
            if (m.find() && normalizedMsg.matches(".*\\b" + Pattern.quote(m.group(1)) + "\\b.*")) {
                score += 2;
            }
        }
        if (!vColor.isEmpty() && normalizedMsg.contains(vColor)) {
            score += 3;
        } else if (!vColor.isEmpty()) {
            for (String tok : vColor.split("\\s+")) {
                if (tok.length() >= 3 && normalizedMsg.matches(".*\\b" + Pattern.quote(tok) + "\\b.*")) {
                    score += 2;
                    break;
                }
            }
        }
        return score;
    }

    private String buildVariantPrompt(Product product, List<ProductVariant> inStockVariants) {
        StringBuilder sb = new StringBuilder();
        sb.append("Sản phẩm **").append(product.getName()).append("** hiện có các phiên bản/biến thể còn hàng sau:\n");
        for (int i = 0; i < inStockVariants.size(); i++) {
            ProductVariant v = inStockVariants.get(i);
            sb.append(i + 1).append(". **").append(v.getVariantName()).append("** — ")
                    .append(formatVnd(v.getPrice()))
                    .append(" (còn ").append(v.getStock()).append(" chiếc)\n");
        }
        sb.append("\nBạn muốn chọn phiên bản số mấy (hoặc gõ tên màu/kích thước) và **số lượng bao nhiêu** ạ?");
        return sb.toString();
    }

    private Integer extractQuantity(String normalized, boolean allowPureNumber) {
        if (normalized == null || normalized.isBlank()) return null;
        Matcher explicit = QTY_EXPLICIT_PATTERN.matcher(normalized);
        if (explicit.find()) {
            String num = explicit.group(1) != null ? explicit.group(1) : explicit.group(2);
            try {
                return Integer.valueOf(num);
            } catch (NumberFormatException ignored) {
            }
        }
        if (allowPureNumber) {
            Matcher pure = PURE_NUMBER_PATTERN.matcher(normalized);
            if (pure.matches()) {
                try {
                    return Integer.valueOf(pure.group(1));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }

    private void extractPhoneAndAddressAndPayment(SupportTicket ticket,
                                                  User customer,
                                                  String rawContent,
                                                  String normalized,
                                                  String padded) {
        // 1. Phương thức thanh toán
        if (padded.contains(" vnpay ") || padded.contains(" chuyen khoan ") || padded.contains(" online ") || padded.contains(" thanh toan the ")) {
            ticket.setAiOrderPaymentMethod("VNPAY");
        } else if (padded.contains(" cod ") || padded.contains(" tien mat ") || padded.contains(" khi nhan hang ") || padded.contains(" thanh toan khi nhan ")) {
            ticket.setAiOrderPaymentMethod("CASH");
        }

        // 2. Số điện thoại
        Matcher pm = PHONE_PATTERN.matcher(rawContent);
        if (pm.find()) {
            ticket.setAiOrderPhone(pm.group(1));
        } else if (isBlank(ticket.getAiOrderPhone()) && customer != null && !isBlank(customer.getPhone())) {
            ticket.setAiOrderPhone(customer.getPhone().trim());
        }

        // 3. Địa chỉ giao hàng
        boolean wantsSavedAddress = padded.contains(" dia chi cu ") || padded.contains(" nhu cu ")
                || padded.contains(" mac dinh ") || padded.contains(" giong don truoc ") || padded.contains(" dia chi truoc ");
        if (wantsSavedAddress) {
            String recent = findRecentShippingAddress(customer);
            if (!isBlank(recent)) {
                ticket.setAiOrderAddress(recent);
                if (isBlank(ticket.getAiOrderPhone())) {
                    Matcher rp = PHONE_PATTERN.matcher(recent);
                    if (rp.find()) ticket.setAiOrderPhone(rp.group(1));
                }
                return;
            }
        }

        boolean awaitingShipping = STATE_AWAITING_SHIPPING.equals(ticket.getAiOrderState());
        boolean hasAddressKeywords = padded.contains(" duong ") || padded.contains(" phuong ") || padded.contains(" quan ")
                || padded.contains(" huyen ") || padded.contains(" thanh pho ") || padded.contains(" tphcm ")
                || padded.contains(" tp hcm ") || padded.contains(" ha noi ") || padded.contains(" da nang ")
                || padded.contains(" giao ve ") || padded.contains(" ship ve ") || padded.contains(" dia chi ")
                || padded.contains(" chung cu ") || padded.contains(" ngo ") || padded.contains(" hem ")
                || padded.contains(" tinh ") || padded.contains(" xa ");

        if ((awaitingShipping || hasAddressKeywords) && rawContent.length() >= 8) {
            // Loại bỏ các từ khóa phương thức thanh toán & SĐT đứng rời để giữ lại địa chỉ sạch
            String cleaned = rawContent
                    .replaceAll("(?i)\\b(thanh toan|hinh thuc|tra bang|bang|qua)?\\s*(cod|vnpay|tien mat|chuyen khoan|online)\\b", "")
                    .replaceAll("(?i)\\b(sdt|so dien thoai|dien thoai|phone)\\s*[:\\-]?\\s*", "")
                    .replaceAll("(?i)^(dia chi|giao ve|ship ve|gui ve)\\s*[:\\-]?\\s*", "")
                    .replaceAll("(0\\d{8,10})", "")
                    .replaceAll("^[\\s,;:\\-]+|[\\s,;:\\-]+$", "")
                    .replaceAll("\\s{2,}", " ")
                    .trim();
            if (cleaned.length() >= 6) {
                ticket.setAiOrderAddress(cleaned.length() > 380 ? cleaned.substring(0, 380) : cleaned);
            }
        }
    }

    private String findRecentShippingAddress(User customer) {
        if (customer == null || customer.getUserID() == null || orderRepository == null) return null;
        try {
            List<Order> orders = orderRepository.findOrdersForCustomerOrBehalf(customer.getUserID());
            if (orders != null) {
                for (Order o : orders) {
                    if (o.getShippingAddress() != null && !o.getShippingAddress().isBlank()
                            && !o.getShippingAddress().toLowerCase(Locale.ROOT).contains("chưa hoàn tất")) {
                        return o.getShippingAddress().trim();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private boolean isOffTopicSupportQuery(String padded) {
        return padded.contains(" bao hanh ") || padded.contains(" ma giam gia ") || padded.contains(" voucher ")
                || padded.contains(" tra cuu don ") || padded.contains(" kiem tra don ") || padded.contains(" don hang cua toi ")
                || padded.contains(" dia chi cua hang ") || padded.contains(" showroom ") || padded.contains(" gio mo cua ")
                || padded.contains(" goi y san pham ") || padded.contains(" tu van ")
                || padded.contains(" ngoai ") || padded.contains(" con gi khong ") || padded.contains(" con loai nao ")
                || padded.contains(" ban gi ") || padded.contains(" ban nhung gi ") || padded.contains(" so sanh ")
                || padded.contains(" khac gi ") || padded.contains(" co nen mua ");
    }

    private boolean mentionsCategoryNotMatchingProduct(String padded, Product currentProduct) {
        if (padded == null || currentProduct == null) return false;
        String prodText = " " + normalizeText(
                (currentProduct.getName() != null ? currentProduct.getName() : "") + " "
                        + (currentProduct.getCategory() != null && currentProduct.getCategory().getCategoryName() != null
                        ? currentProduct.getCategory().getCategoryName() : "")) + " ";

        String[][] categoryAliases = {
                {"dieu hoa", "may lanh"},
                {"tu lanh", "tu dong"},
                {"may giat", "may say"},
                {"tivi", "smart tv", "oled", "qled"},
                {"loa", "soundbar"},
                {"robot hut bui", "hut bui"},
                {"loc khong khi", "may loc khong khi", "hut am"},
                {"loc nuoc", "may loc nuoc"},
                {"bep tu", "noi com", "noi chien", "may pha ca phe", "lo vi song", "may rua bat"},
                {"camera", "khoa thong minh", "chuong cua"},
                {"laptop", "macbook", "pc gaming", "man hinh"},
                {"quat", "quat khong canh"}
        };

        for (String[] group : categoryAliases) {
            boolean msgMentionsGroup = false;
            for (String kw : group) {
                if (padded.contains(" " + kw + " ")) {
                    msgMentionsGroup = true;
                    break;
                }
            }
            if (msgMentionsGroup) {
                boolean prodBelongsToGroup = false;
                for (String kw : group) {
                    if (prodText.contains(" " + kw + " ")) {
                        prodBelongsToGroup = true;
                        break;
                    }
                }
                if (!prodBelongsToGroup) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasExplicitSingleModelMatch(String normalized, List<Product> matchedProducts) {
        if (normalized == null || normalized.isBlank() || matchedProducts == null || matchedProducts.isEmpty()) {
            return false;
        }
        String[] tokens = normalized.split("\\s+");
        int hitsOnFirst = 0;
        int hitsOnSecond = 0;
        String first = " " + normalizeText(matchedProducts.get(0).getName()) + " ";
        String second = matchedProducts.size() > 1 ? (" " + normalizeText(matchedProducts.get(1).getName()) + " ") : "";
        for (String t : tokens) {
            if (t.length() < 3) continue;
            if (first.contains(" " + t + " ")) hitsOnFirst++;
            if (!second.isEmpty() && second.contains(" " + t + " ")) hitsOnSecond++;
        }
        return hitsOnFirst >= 3 && hitsOnFirst >= hitsOnSecond + 2;
    }

    private String buildProductChoicePrompt(List<Product> products) {
        StringBuilder sb = new StringBuilder();
        sb.append("Dạ mình hiểu rồi ạ! FlareHub hiện đang có sẵn các mẫu phù hợp yêu cầu của bạn:\n");
        for (int i = 0; i < products.size(); i++) {
            Product p = products.get(i);
            BigDecimal price = p.getMinPrice() != null ? p.getMinPrice() : p.getPrice();
            sb.append(i + 1).append(". **").append(p.getName()).append("** (`#").append(p.getProductID()).append("`) — từ ")
                    .append(formatVnd(price)).append(" (còn ").append(p.getTotalVariantStock()).append(" chiếc)\n");
        }
        sb.append("Bạn muốn mình lên đơn mẫu nào ạ? Hãy nhắn **tên mẫu** hoặc mã **`#ID`** (VD: `#")
                .append(products.get(0).getProductID()).append("`) để mình chọn đúng biến thể & đặt giúp bạn nhé!");
        return sb.toString();
    }

    boolean isOrderCreationIntent(String normalized, String padded) {
        if (normalized == null || normalized.isBlank()) return false;
        // Loại trừ các câu hỏi tra cứu/hủy đơn/hướng dẫn
        if (padded.contains(" tra cuu ") || padded.contains(" kiem tra don ") || padded.contains(" lich su don ")
                || padded.contains(" tinh trang don ") || padded.contains(" huy don ") || padded.contains(" cach dat ")
                || padded.contains(" huong dan ") || padded.contains(" bao hanh ")) {
            return false;
        }
        return padded.contains(" len don ") || padded.contains(" tao don ") || padded.contains(" chot don ")
                || padded.contains(" dat don ") || padded.contains(" dat hang ") || padded.contains(" dat mua ")
                || padded.contains(" dat giup ") || padded.contains(" mua luon ") || padded.contains(" mua ngay ")
                || padded.contains(" mua con nay ") || padded.contains(" mua cai nay ") || padded.contains(" mua san pham nay ")
                || padded.contains(" lay con nay ") || padded.contains(" lay cai nay ") || padded.contains(" chot con nay ")
                || padded.contains(" dat con nay ") || padded.contains(" dat cai nay ")
                || padded.contains(" muon dat ") || padded.contains(" dat cho ");
    }

    private boolean isCancelOrderFlowIntent(String normalized, String padded) {
        return normalized.equals("huy") || padded.contains(" huy dat ") || padded.contains(" huy len don ")
                || padded.contains(" thoi khong mua ") || padded.contains(" khong mua nua ")
                || padded.contains(" dung lai ") || padded.contains(" cancel ") || normalized.equals("thoi");
    }

    private boolean isConfirmOrderIntent(String normalized, String padded) {
        return padded.contains(" xac nhan ") || padded.contains(" dong y ") || padded.contains(" chot ")
                || padded.contains(" len don ") || padded.contains(" dat ngay ") || padded.contains(" dat luon ")
                || normalized.equals("ok") || normalized.equals("oke") || normalized.equals("okay")
                || normalized.equals("yes") || normalized.equals("duoc") || normalized.equals("chuan")
                || padded.contains(" ok ") || padded.contains(" oke ");
    }

    private void saveTicketSafe(SupportTicket ticket) {
        if (ticketRepository != null && ticket != null && ticket.getTicketID() != null) {
            try {
                ticketRepository.save(ticket);
            } catch (Exception ignored) {
            }
        }
    }

    private SupportAiAssistantService.AiReplyResult reply(String text, List<Product> products) {
        return new SupportAiAssistantService.AiReplyResult(text, products, "Trợ lý AI FlareHub", false);
    }

    private String displayCustomerName(User u) {
        if (u == null) return "Khách hàng";
        return (u.getFullName() != null && !u.getFullName().isBlank()) ? u.getFullName() : u.getUsername();
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0 ₫";
        NumberFormat fmt = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
        return fmt.format(amount) + " ₫";
    }

    private String normalizeText(String input) {
        if (input == null) return "";
        String n = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return n;
    }
}
