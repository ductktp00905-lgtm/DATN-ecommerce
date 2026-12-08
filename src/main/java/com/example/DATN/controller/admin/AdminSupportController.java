package com.example.DATN.controller.admin;

import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.SupportChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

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
    private UserRepository userRepository;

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

        model.addAttribute("tickets", tickets);
        model.addAttribute("selectedTicket", selected);
        model.addAttribute("messages", selected != null
                ? messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(selected.getTicketID())
                : List.of());
        model.addAttribute("staffList", staffList);
        model.addAttribute("filter", filter);
        model.addAttribute("isAdmin", isAdmin);
        return "admin/support-manage";
    }

    @PostMapping("/{id}/reply")
    public String reply(@PathVariable Integer id,
                        @RequestParam String content,
                        Principal principal,
                        RedirectAttributes ra) {
        User actor = principal != null ? userRepository.findByUsername(principal.getName()).orElse(null) : null;
        if (actor == null) {
            ra.addFlashAttribute("errorMessage", "Không xác định được tài khoản phản hồi");
            return "redirect:/admin/support";
        }
        if (content != null && !content.trim().isEmpty()) {
            supportChatService.sendStaffReply(id, actor, content);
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
}
