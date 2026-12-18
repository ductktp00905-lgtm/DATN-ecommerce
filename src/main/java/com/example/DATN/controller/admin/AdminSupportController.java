package com.example.DATN.controller.admin;

import com.example.DATN.entity.Product;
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

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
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
            supportChatService.sendStaffReply(id, actor, content, productId);
            ra.addFlashAttribute("successMessage", "Đã gửi phản hồi tới khách hàng");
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
    public String close(@PathVariable Integer id, RedirectAttributes ra) {
        supportChatService.closeTicket(id);
        ra.addFlashAttribute("successMessage", "Đã đóng phiên hỗ trợ #" + id);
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
