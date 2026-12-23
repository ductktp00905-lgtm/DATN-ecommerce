package com.example.DATN.controller;

import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.dto.RatingStatDTO;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.ProductService;
import com.example.DATN.service.SupportAiAssistantService;
import com.example.DATN.service.SupportAiOrderAgentService;
import com.example.DATN.service.SupportChatService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/support/chat")
public class SupportChatController {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired
    private SupportChatService supportChatService;

    @Autowired
    private SupportAiAssistantService aiAssistantService;

    @Autowired(required = false)
    private SupportAiOrderAgentService orderAgentService;

    @Autowired
    private SupportMessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductVariantRepository variantRepository;

    @Autowired
    private ProductReviewRepository reviewRepository;

    private User resolveCurrentUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return null;
        }
        return userRepository.findByUsername(auth.getName()).orElse(null);
    }

    private String resolveSessionKey(HttpSession session, User customer) {
        if (customer != null) {
            return "USER_" + customer.getUserID();
        }
        return "GUEST_" + session.getId();
    }

    private Map<String, Object> buildProductCard(Product p, Map<Integer, RatingStatDTO> ratingMap) {
        Map<String, Object> card = new HashMap<>();
        card.put("productId", p.getProductID());
        card.put("name", p.getName());
        card.put("price", p.getPrice());
        card.put("minPrice", p.getMinPrice());
        card.put("maxPrice", p.getMaxPrice());
        card.put("imageURL", p.getImageURL());
        card.put("totalStock", p.getTotalVariantStock());
        card.put("categoryName", p.getCategory() != null ? p.getCategory().getCategoryName() : "");

        RatingStatDTO stat = ratingMap.get(p.getProductID());
        card.put("avgRating", stat != null ? Math.round(stat.avg() * 10.0) / 10.0 : null);
        card.put("reviewCount", stat != null ? stat.count() : 0L);

        List<Map<String, Object>> variants = (p.getVariants() != null ? p.getVariants() : List.<ProductVariant>of())
                .stream()
                .map(v -> {
                    Map<String, Object> vm = new HashMap<>();
                    vm.put("variantId", v.getVariantID());
                    vm.put("variantName", v.getVariantName());
                    vm.put("price", v.getPrice());
                    vm.put("stock", v.getStock());
                    vm.put("color", v.getAttributeColor());
                    vm.put("size", v.getAttributeSize());
                    vm.put("imageURL", v.getImageURL());
                    vm.put("isDefault", Boolean.TRUE.equals(v.getIsDefault()));
                    return vm;
                }).toList();
        card.put("variants", variants);
        return card;
    }

    private Map<String, Object> toPayload(SupportTicket ticket) {
        List<SupportMessage> messages = messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(ticket.getTicketID());
        List<Integer> prodIds = messages.stream()
                .map(SupportMessage::getProductId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<Integer, Product> productMap = new HashMap<>();
        Map<Integer, RatingStatDTO> ratingMap = new HashMap<>();
        if (!prodIds.isEmpty()) {
            productRepository.findAllById(prodIds).forEach(p -> productMap.put(p.getProductID(), p));
            reviewRepository.findRatingStats(prodIds).forEach(s -> ratingMap.put(s.productId(), s));
        }

        List<Map<String, Object>> msgList = messages.stream().map(m -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", m.getMessageID());
            item.put("senderType", m.getSenderType());
            item.put("senderName", m.getSenderName());
            item.put("content", m.getContent());
            item.put("time", m.getCreatedAt() != null ? m.getCreatedAt().format(TIME_FMT) : "");
            if (m.getProductId() != null) {
                Product p = productMap.get(m.getProductId());
                if (p != null && !Boolean.FALSE.equals(p.getIsActive())) {
                    item.put("product", buildProductCard(p, ratingMap));
                }
            }
            return item;
        }).toList();

        Map<String, Object> res = new HashMap<>();
        res.put("ticketId", ticket.getTicketID());
        res.put("status", ticket.getStatus());
        res.put("customerName", ticket.getCustomerName());
        res.put("staffName", ticket.getAssignedStaff() != null
                ? supportChatService.displayName(ticket.getAssignedStaff())
                : "Nhân viên trực tuyến");
        res.put("staffRole", ticket.getAssignedStaff() != null ? ticket.getAssignedStaff().getRole() : "STAFF");
        res.put("aiEnabled", aiAssistantService != null && aiAssistantService.isAiEnabled());
        res.put("aiMode", aiAssistantService != null ? aiAssistantService.getActiveModeLabel() : "OFF");
        res.put("messages", msgList);
        return res;
    }

    @GetMapping("/current")
    public ResponseEntity<Map<String, Object>> getCurrent(HttpSession session, Authentication auth) {
        User customer = resolveCurrentUser(auth);
        String sessionKey = resolveSessionKey(session, customer);
        SupportTicket ticket = supportChatService.getOrCreateOpenTicket(sessionKey, customer);
        return ResponseEntity.ok(toPayload(ticket));
    }

    @PostMapping("/send")
    public ResponseEntity<Map<String, Object>> sendMessage(@RequestParam String content,
                                                           @RequestParam(required = false) String customerName,
                                                           HttpSession session,
                                                           Authentication auth) {
        if (content == null || content.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Nội dung tin nhắn không được để trống"));
        }
        User customer = resolveCurrentUser(auth);
        String sessionKey = resolveSessionKey(session, customer);

        // Nếu đang ở bước chờ xác nhận lên đơn từ trình duyệt web -> trả về agentOrderPlan để AI Agent
        // tự thao tác từng bước thật trên UI (Mở SP -> Chọn biến thể -> Thêm giỏ -> Giỏ hàng -> Thanh toán -> Xác nhận)
        if (customer != null && orderAgentService != null && orderAgentService.isConfirmIntent(content)) {
            SupportTicket existing = supportChatService.getOrCreateOpenTicket(sessionKey, customer);
            if (SupportAiOrderAgentService.STATE_AWAITING_CONFIRM.equals(existing.getAiOrderState())
                    && existing.getAiOrderProductId() != null) {
                Map<String, Object> plan = supportChatService.startBrowserAgentOrderFlow(existing, customer, content);
                if (plan != null) {
                    Product p = productRepository.findById((Integer) plan.get("productId")).orElse(null);
                    if (p != null) {
                        plan.put("productName", p.getName());
                        if (plan.get("variantId") != null && p.getVariants() != null) {
                            Integer vid = (Integer) plan.get("variantId");
                            p.getVariants().stream()
                                    .filter(v -> vid.equals(v.getVariantID()))
                                    .findFirst()
                                    .ifPresent(v -> {
                                        plan.put("variantName", v.getVariantName());
                                        plan.put("variantSize", v.getAttributeSize());
                                        plan.put("variantColor", v.getAttributeColor());
                                    });
                        }
                    }
                    Map<String, Object> payload = toPayload(existing);
                    payload.put("agentOrderPlan", plan);
                    return ResponseEntity.ok(payload);
                }
            }
        }

        SupportTicket ticket = supportChatService.sendCustomerMessage(sessionKey, customer, customerName, content);
        return ResponseEntity.ok(toPayload(ticket));
    }

    @PostMapping("/agent-order-done")
    public ResponseEntity<Map<String, Object>> markAgentOrderDone(@RequestParam Integer orderId,
                                                                  HttpSession session,
                                                                  Authentication auth) {
        User customer = resolveCurrentUser(auth);
        String sessionKey = resolveSessionKey(session, customer);
        supportChatService.appendAgentOrderCompletedMessage(sessionKey, customer, orderId);
        return ResponseEntity.ok(Map.of("ok", true, "orderId", orderId));
    }

    @GetMapping("/cart")
    public ResponseEntity<Map<String, Object>> getCartSummary(HttpSession session) {
        Cart cart = (Cart) session.getAttribute("cart");
        if (cart == null) {
            cart = new Cart();
        }
        List<Map<String, Object>> items = cart.getItems().values().stream().map(ci -> {
            Map<String, Object> m = new HashMap<>();
            m.put("key", ci.getItemKey());
            m.put("productId", ci.getProductId());
            m.put("variantId", ci.getVariantId());
            m.put("productName", ci.getProductName());
            m.put("variantInfo", ci.getVariantName());
            m.put("price", ci.getPrice());
            m.put("quantity", ci.getQuantity());
            m.put("subtotal", ci.getSubTotal());
            m.put("imageURL", ci.getImageURL());
            return m;
        }).toList();

        Map<String, Object> res = new HashMap<>();
        res.put("items", items);
        res.put("itemCount", cart.getItems().size());
        res.put("totalQuantity", cart.getTotalItems());
        res.put("totalAmount", cart.getTotalAmount());
        return ResponseEntity.ok(res);
    }

    @PostMapping("/add-to-cart")
    public ResponseEntity<Map<String, Object>> addToCartFromChat(@RequestParam Integer productId,
                                                                 @RequestParam(required = false) Integer variantId,
                                                                 @RequestParam(defaultValue = "1") Integer quantity,
                                                                 HttpSession session) {
        if (quantity == null || quantity < 1) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Số lượng phải lớn hơn 0"));
        }
        Product product = productService.getById(productId);
        if (Boolean.FALSE.equals(product.getIsActive())) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Sản phẩm hiện đã ngừng kinh doanh"));
        }

        Cart cart = (Cart) session.getAttribute("cart");
        if (cart == null) {
            cart = new Cart();
            session.setAttribute("cart", cart);
        }

        ProductVariant variant = null;
        if (variantId != null) {
            variant = variantRepository.findById(variantId).orElse(null);
        } else if (product.getVariants() != null && !product.getVariants().isEmpty()) {
            variant = product.getVariants().stream()
                    .filter(v -> Boolean.TRUE.equals(v.getIsDefault()))
                    .findFirst()
                    .orElse(product.getVariants().get(0));
            variantId = variant.getVariantID();
        }

        String itemKey = productId + (variantId != null ? "_" + variantId : "");
        CartItem inCart = cart.getItems().get(itemKey);
        int currentInCart = (inCart == null ? 0 : inCart.getQuantity());

        int availableStock = (variant != null ? variant.getStock() : product.getStock());
        BigDecimal price = (variant != null ? variant.getPrice() : product.getPrice());
        String variantInfo = (variant != null ? variant.getVariantName() : null);
        String img = (variant != null && variant.getImageURL() != null && !variant.getImageURL().isEmpty())
                ? variant.getImageURL()
                : product.getImageURL();

        if (availableStock <= 0) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Sản phẩm đã hết hàng!"));
        }
        if (currentInCart + quantity > availableStock) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Số lượng vượt quá tồn kho (chỉ còn " + availableStock + ")!"));
        }

        cart.addItem(new CartItem(productId, variantId, product.getName(), variantInfo, price, quantity, img));
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Đã thêm '" + product.getName() + "' vào giỏ hàng!",
                "itemCount", cart.getItems().size(),
                "totalQuantity", cart.getTotalItems()
        ));
    }
}
