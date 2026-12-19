package com.example.DATN.controller.admin;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.SupportAiAssistantService;
import com.example.DATN.service.SupportChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Controller
@RequestMapping("/admin/support")
public class AdminSupportController {

    @Autowired
    private SupportTicketRepository ticketRepository;

    @Autowired
    private SupportMessageRepository messageRepository;

    @Autowired
    private SupportChatService supportChatService;

    @Autowired
    private SupportAiAssistantService aiAssistantService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    private static final DateTimeFormatter MSG_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM");

    private String formatStaffName(User u) {
        if (u == null) return "Chưa gán";
        return (u.getFullName() != null && !u.getFullName().isBlank()) ? u.getFullName() : u.getUsername();
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0 ₫";
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.forLanguageTag("vi-VN"));
        sym.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,###", sym);
        return df.format(amount) + " ₫";
    }

    private String normalizeSearch(String raw) {
        if (raw == null) return "";
        String lower = raw.trim().toLowerCase(Locale.ROOT)
                .replace('đ', 'd')
                .replace('Đ', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("\\s+", " ");
    }

    @GetMapping("/products/search")
    @ResponseBody
    public List<Map<String, Object>> searchProductsForSupport(@RequestParam(required = false, defaultValue = "") String q) {
        String normQ = normalizeSearch(q);
        String cleanId = normQ.startsWith("#") ? normQ.substring(1).trim() : normQ;
        String[] tokens = normQ.isEmpty() ? new String[0] : normQ.split(" ");

        List<Product> activeProducts = productRepository.findAll().stream()
                .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                .toList();

        List<Map<String, Object>> results = new ArrayList<>();
        for (Product p : activeProducts) {
            String catName = p.getCategory() != null && p.getCategory().getCategoryName() != null
                    ? p.getCategory().getCategoryName() : "";
            StringBuilder fullText = new StringBuilder();
            fullText.append('#').append(p.getProductID()).append(' ')
                    .append(p.getProductID()).append(' ')
                    .append(normalizeSearch(p.getName())).append(' ')
                    .append(normalizeSearch(catName));

            List<ProductVariant> variants = p.getVariants() != null ? p.getVariants() : List.of();
            for (ProductVariant v : variants) {
                fullText.append(' ')
                        .append(normalizeSearch(v.getVariantName())).append(' ')
                        .append(normalizeSearch(v.getAttributeSize())).append(' ')
                        .append(normalizeSearch(v.getAttributeColor())).append(' ')
                        .append(normalizeSearch(v.getSku()));
            }
            String haystack = fullText.toString();

            boolean matchesAll = true;
            if (tokens.length > 0) {
                if (!cleanId.isEmpty() && cleanId.equals(String.valueOf(p.getProductID()))) {
                    matchesAll = true;
                } else {
                    for (String tok : tokens) {
                        if (!tok.isEmpty() && !haystack.contains(tok)) {
                            matchesAll = false;
                            break;
                        }
                    }
                }
            }
            if (!matchesAll) continue;

            List<Map<String, Object>> variantDtos = new ArrayList<>();
            for (ProductVariant v : variants) {
                String vText = normalizeSearch(v.getVariantName()) + " "
                        + normalizeSearch(v.getAttributeSize()) + " "
                        + normalizeSearch(v.getAttributeColor()) + " "
                        + normalizeSearch(v.getSku());
                boolean vMatched = false;
                if (tokens.length > 0) {
                    for (String tok : tokens) {
                        if (tok.length() >= 2 && vText.contains(tok)) {
                            vMatched = true;
                            break;
                        }
                    }
                }
                Map<String, Object> vd = new LinkedHashMap<>();
                vd.put("variantId", v.getVariantID());
                vd.put("variantName", v.getVariantName() != null ? v.getVariantName() : "");
                vd.put("size", v.getAttributeSize() != null ? v.getAttributeSize() : "");
                vd.put("color", v.getAttributeColor() != null ? v.getAttributeColor() : "");
                vd.put("priceFormatted", formatVnd(v.getPrice() != null ? v.getPrice() : p.getMinPrice()));
                vd.put("stock", v.getStock() != null ? v.getStock() : 0);
                vd.put("sku", v.getSku() != null ? v.getSku() : "");
                vd.put("matched", vMatched);
                variantDtos.add(vd);
            }
            variantDtos.sort(Comparator.comparing((Map<String, Object> m) -> !Boolean.TRUE.equals(m.get("matched"))));

            Map<String, Object> pd = new LinkedHashMap<>();
            pd.put("productId", p.getProductID());
            pd.put("name", p.getName() != null ? p.getName() : "");
            pd.put("categoryName", catName);
            pd.put("imageUrl", (p.getImageURL() != null && !p.getImageURL().isEmpty())
                    ? p.getImageURL() : "/uploads/products/tv-samsung-crystal.jpg");
            pd.put("minPriceFormatted", formatVnd(p.getMinPrice()));
            pd.put("totalStock", p.getTotalVariantStock());
            pd.put("variants", variantDtos);
            results.add(pd);

            if (results.size() >= 20) break;
        }
        return results;
    }

    private List<SupportTicket> loadTicketsForUser(User me, boolean isAdmin, String filter) {
        if (!isAdmin && me != null) {
            return ticketRepository.findByAssignedStaff_UserIDOrderByUpdatedAtDesc(me.getUserID());
        } else if ("MINE".equalsIgnoreCase(filter) && me != null) {
            return ticketRepository.findByAssignedStaff_UserIDOrderByUpdatedAtDesc(me.getUserID());
        } else {
            return ticketRepository.findAllByOrderByUpdatedAtDesc();
        }
    }

    @GetMapping("/poll")
    @ResponseBody
    public Map<String, Object> poll(@RequestParam(required = false) Integer ticketId,
                                    @RequestParam(required = false, defaultValue = "ALL") String filter,
                                    Principal principal) {
        User me = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        boolean isAdmin = me != null && "ADMIN".equals(me.getRole());

        List<SupportTicket> tickets = loadTicketsForUser(me, isAdmin, filter);
        SupportTicket selected = null;
        if (ticketId != null) {
            selected = ticketRepository.findById(ticketId).orElse(null);
        } else if (!tickets.isEmpty()) {
            selected = tickets.get(0);
        }

        List<Map<String, Object>> ticketDtos = new ArrayList<>();
        for (SupportTicket t : tickets) {
            Map<String, Object> td = new LinkedHashMap<>();
            td.put("ticketId", t.getTicketID());
            td.put("customerName", t.getCustomerName() != null ? t.getCustomerName() : "Khách vãng lai");
            td.put("status", t.getStatus() != null ? t.getStatus() : "OPEN");
            td.put("assignedStaffName", formatStaffName(t.getAssignedStaff()));
            td.put("updatedAt", t.getUpdatedAt() != null ? t.getUpdatedAt().toString() : "");
            ticketDtos.add(td);
        }

        List<Map<String, Object>> msgDtos = new ArrayList<>();
        Map<String, Object> selectedDto = null;
        if (selected != null) {
            selectedDto = new LinkedHashMap<>();
            selectedDto.put("ticketId", selected.getTicketID());
            selectedDto.put("customerName", selected.getCustomerName() != null ? selected.getCustomerName() : "Khách vãng lai");
            selectedDto.put("status", selected.getStatus() != null ? selected.getStatus() : "OPEN");
            selectedDto.put("assignedStaffName", selected.getAssignedStaff() != null
                    ? formatStaffName(selected.getAssignedStaff()) : "Chưa phân công");

            List<SupportMessage> messages = messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(selected.getTicketID());
            Map<Integer, Product> productMap = new HashMap<>();
            List<Integer> msgProdIds = messages.stream()
                    .map(SupportMessage::getProductId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            if (!msgProdIds.isEmpty()) {
                productRepository.findAllById(msgProdIds).forEach(p -> productMap.put(p.getProductID(), p));
            }

            for (SupportMessage m : messages) {
                Map<String, Object> md = new LinkedHashMap<>();
                md.put("messageId", m.getMessageID());
                md.put("senderType", m.getSenderType() != null ? m.getSenderType() : "SYSTEM");
                md.put("senderName", m.getSenderName() != null ? m.getSenderName() : "");
                md.put("content", m.getContent() != null ? m.getContent() : "");
                md.put("time", m.getCreatedAt() != null ? m.getCreatedAt().format(MSG_TIME_FMT) : "");
                if (m.getProductId() != null && productMap.containsKey(m.getProductId())) {
                    Product p = productMap.get(m.getProductId());
                    Map<String, Object> pd = new LinkedHashMap<>();
                    pd.put("productId", p.getProductID());
                    pd.put("name", p.getName() != null ? p.getName() : "");
                    pd.put("imageUrl", (p.getImageURL() != null && !p.getImageURL().isEmpty())
                            ? p.getImageURL() : "/uploads/products/tv-samsung-crystal.jpg");
                    pd.put("priceFormatted", formatVnd(p.getMinPrice()));
                    md.put("product", pd);
                }
                msgDtos.add(md);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ticketCount", ticketDtos.size());
        result.put("tickets", ticketDtos);
        result.put("selectedTicket", selectedDto);
        result.put("messages", msgDtos);
        return result;
    }

    @PostMapping("/{id}/reply-ajax")
    @ResponseBody
    public Map<String, Object> replyAjax(@PathVariable Integer id,
                                         @RequestParam(required = false) String content,
                                         @RequestParam(required = false) Integer productId,
                                         @RequestParam(required = false, defaultValue = "ALL") String filter,
                                         Principal principal) {
        Map<String, Object> res = new LinkedHashMap<>();
        User actor = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        if (actor == null) {
            res.put("ok", false);
            res.put("message", "Không xác định được tài khoản phản hồi");
            return res;
        }
        if ((content == null || content.trim().isEmpty()) && productId == null) {
            res.put("ok", false);
            res.put("message", "Vui lòng nhập nội dung phản hồi hoặc chọn sản phẩm");
            return res;
        }
        try {
            supportChatService.sendStaffReply(id, actor, content, productId);
            Map<String, Object> state = poll(id, filter, principal);
            state.put("ok", true);
            return state;
        } catch (IllegalStateException e) {
            res.put("ok", false);
            res.put("message", e.getMessage());
            return res;
        }
    }

    @GetMapping
    public String list(@RequestParam(required = false) Integer ticketId,
                       @RequestParam(required = false, defaultValue = "ALL") String filter,
                       Principal principal,
                       Model model) {
        User me = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        boolean isAdmin = me != null && "ADMIN".equals(me.getRole());

        List<SupportTicket> tickets;
        if (!isAdmin && me != null) {
            tickets = ticketRepository.findByAssignedStaff_UserIDOrderByUpdatedAtDesc(me.getUserID());
        } else if ("MINE".equalsIgnoreCase(filter) && me != null) {
            tickets = ticketRepository.findByAssignedStaff_UserIDOrderByUpdatedAtDesc(me.getUserID());
        } else {
            tickets = ticketRepository.findAllByOrderByUpdatedAtDesc();
        }

        SupportTicket selected = null;
        if (ticketId != null) {
            selected = ticketRepository.findById(ticketId).orElse(null);
        } else if (!tickets.isEmpty()) {
            selected = tickets.get(0);
        }

        List<User> staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("ADMIN", "STAFF"));
        List<SupportMessage> messages = selected != null
                ? messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(selected.getTicketID())
                : List.of();
        List<Product> activeProducts = productRepository.findAll().stream()
                .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                .toList();
        Map<Integer, Product> productMap = new HashMap<>();
        List<Integer> msgProdIds = messages.stream().map(SupportMessage::getProductId).filter(Objects::nonNull).distinct().toList();
        if (!msgProdIds.isEmpty()) {
            productRepository.findAllById(msgProdIds).forEach(p -> productMap.put(p.getProductID(), p));
        }

        model.addAttribute("tickets", tickets);
        model.addAttribute("selectedTicket", selected);
        model.addAttribute("messages", messages);
        model.addAttribute("products", activeProducts);
        model.addAttribute("productMap", productMap);
        model.addAttribute("staffList", staffList);
        model.addAttribute("filter", filter);
        model.addAttribute("isAdmin", isAdmin);
        String currentActorDisplay = me != null
                ? formatStaffName(me) + (isAdmin ? " (Admin)" : "")
                : "Quản trị viên";
        model.addAttribute("currentActorDisplay", currentActorDisplay);
        model.addAttribute("aiEnabled", aiAssistantService != null && aiAssistantService.isAiEnabled());
        model.addAttribute("aiMode", aiAssistantService != null ? aiAssistantService.getActiveModeLabel() : "OFF");
        model.addAttribute("geminiConfigured", aiAssistantService != null && aiAssistantService.isGeminiConfigured());
        model.addAttribute("maskedGeminiKey", aiAssistantService != null ? aiAssistantService.getMaskedGeminiKey() : "");
        model.addAttribute("geminiModel", aiAssistantService != null ? aiAssistantService.getGeminiModel() : "auto");
        model.addAttribute("availableGeminiModels", aiAssistantService != null ? aiAssistantService.getAvailableGeminiModels() : List.of());
        return "admin/support-manage";
    }

    @PostMapping("/{id}/reply")
    public String reply(@PathVariable Integer id,
                        @RequestParam(required = false) String content,
                        @RequestParam(required = false) Integer productId,
                        Principal principal,
                        RedirectAttributes ra) {
        User actor = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        if (actor == null) {
            ra.addFlashAttribute("errorMessage", "Không xác định được tài khoản phản hồi");
            return "redirect:/admin/support";
        }
        if ((content != null && !content.trim().isEmpty()) || productId != null) {
            try {
                supportChatService.sendStaffReply(id, actor, content, productId);
                ra.addFlashAttribute("successMessage", "Đã gửi phản hồi tới khách hàng");
            } catch (IllegalStateException e) {
                ra.addFlashAttribute("errorMessage", e.getMessage());
            }
        }
        return "redirect:/admin/support?ticketId=" + id;
    }

    @PostMapping("/{id}/assign")
    public String assign(@PathVariable Integer id,
                         @RequestParam Integer staffId,
                         Principal principal,
                         RedirectAttributes ra) {
        User admin = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        if (admin == null || !"ADMIN".equals(admin.getRole())) {
            ra.addFlashAttribute("errorMessage", "Chỉ quản trị viên mới có quyền điều phối lại hội thoại");
            return "redirect:/admin/support?ticketId=" + id;
        }
        supportChatService.reassignTicket(id, staffId, admin);
        ra.addFlashAttribute("successMessage", "Đã chuyển tiếp hội thoại #" + id + " cho nhân viên mới");
        return "redirect:/admin/support?ticketId=" + id;
    }

    @PostMapping("/{id}/close")
    public String close(@PathVariable Integer id, Principal principal, RedirectAttributes ra) {
        User actor = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        supportChatService.closeTicket(id, actor);
        ra.addFlashAttribute("successMessage", "Đã đóng phiên hỗ trợ #" + id + " — khung chat nhân viên đã được khóa cho tới khi mở lại phiên.");
        return "redirect:/admin/support?ticketId=" + id;
    }

    @PostMapping("/{id}/reopen")
    public String reopen(@PathVariable Integer id, Principal principal, RedirectAttributes ra) {
        User actor = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        supportChatService.reopenTicket(id, actor);
        ra.addFlashAttribute("successMessage", "Đã mở lại phiên hỗ trợ #" + id);
        return "redirect:/admin/support?ticketId=" + id;
    }

    @PostMapping("/ai-config")
    public String updateAiConfig(@RequestParam(required = false) String apiKey,
                                 @RequestParam(required = false, defaultValue = "auto") String model,
                                 @RequestParam(required = false, defaultValue = "save") String action,
                                 Principal principal,
                                 RedirectAttributes ra) {
        User actor = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        if (actor == null || (!"ADMIN".equals(actor.getRole()) && !"STAFF".equals(actor.getRole()))) {
            ra.addFlashAttribute("errorMessage", "Chỉ quản trị viên hoặc nhân viên hỗ trợ mới có quyền cấu hình Gemini AI");
            return "redirect:/admin/support";
        }
        if ("clear".equalsIgnoreCase(action)) {
            aiAssistantService.clearGeminiApiKey();
            ra.addFlashAttribute("successMessage", "Đã gỡ Gemini API Key — Trợ lý đang chạy ở chế độ Smart Local DB.");
            return "redirect:/admin/support";
        }
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            aiAssistantService.updateGeminiConfig(apiKey, model);
        } else if (aiAssistantService.isGeminiConfigured()) {
            aiAssistantService.updateGeminiConfig(null, model);
        } else {
            ra.addFlashAttribute("errorMessage", "Vui lòng dán Gemini API Key (lấy miễn phí tại aistudio.google.com/apikey)");
            return "redirect:/admin/support";
        }
        String testResult = aiAssistantService.testGeminiConnection();
        if (testResult.startsWith("OK:")) {
            ra.addFlashAttribute("successMessage", "Đã kích hoạt Gemini AI thành công! Phản hồi thử: " + testResult.substring(3).trim());
        } else {
            ra.addFlashAttribute("errorMessage", "Đã lưu cấu hình nhưng kiểm tra kết nối chưa thành công (" + testResult + "). Hệ thống vẫn tự dùng Smart Local DB dự phòng.");
        }
        return "redirect:/admin/support";
    }
}
