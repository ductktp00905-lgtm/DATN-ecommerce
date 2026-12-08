package com.example.DATN.controller;

import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.SupportChatService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/support/chat")
public class SupportChatController {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired
    private SupportChatService supportChatService;

    @Autowired
    private SupportMessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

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

    private Map<String, Object> toPayload(SupportTicket ticket) {
        List<SupportMessage> messages = messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(ticket.getTicketID());
        List<Map<String, Object>> msgList = messages.stream().map(m -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", m.getMessageID());
            item.put("senderType", m.getSenderType());
            item.put("senderName", m.getSenderName());
            item.put("content", m.getContent());
            item.put("time", m.getCreatedAt() != null ? m.getCreatedAt().format(TIME_FMT) : "");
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
        SupportTicket ticket = supportChatService.sendCustomerMessage(sessionKey, customer, customerName, content);
        return ResponseEntity.ok(toPayload(ticket));
    }
}
