package com.example.DATN.service;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.exception.ResourceNotFoundException;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class SupportChatService {

    @Autowired
    private SupportTicketRepository ticketRepository;

    @Autowired
    private SupportMessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    public String displayName(User u) {
        if (u == null) return "Nhân viên hỗ trợ";
        return (u.getFullName() != null && !u.getFullName().isBlank()) ? u.getFullName() : u.getUsername();
    }

    public User pickLeastBusyStaff() {
        List<User> staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("STAFF"));
        if (staffList.isEmpty()) {
            staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("ADMIN", "STAFF"));
        }
        if (staffList.isEmpty()) return null;

        return staffList.stream()
                .min(Comparator.comparingLong((User u) ->
                        ticketRepository.countByAssignedStaff_UserIDAndStatus(u.getUserID(), "OPEN"))
                        .thenComparingInt(User::getUserID))
                .orElse(staffList.get(0));
    }

    @Transactional
    public SupportTicket getOrCreateOpenTicket(String sessionKey, User customer) {
        if (customer != null) {
            var existingByUser = ticketRepository.findFirstByCustomer_UserIDAndStatusOrderByUpdatedAtDesc(
                    customer.getUserID(), "OPEN");
            if (existingByUser.isPresent()) {
                return existingByUser.get();
            }
        }
        var existingBySession = ticketRepository.findFirstBySessionKeyAndStatusOrderByUpdatedAtDesc(
                sessionKey, "OPEN");
        if (existingBySession.isPresent()) {
            SupportTicket t = existingBySession.get();
            if (customer != null && t.getCustomer() == null) {
                t.setCustomer(customer);
                t.setCustomerName(displayName(customer));
                ticketRepository.save(t);
            }
            return t;
        }

        SupportTicket ticket = new SupportTicket();
        ticket.setSessionKey(sessionKey);
        ticket.setCustomer(customer);
        ticket.setCustomerName(customer != null ? displayName(customer) : "Khách vãng lai");
        ticket.setStatus("OPEN");
        ticket.setCreatedAt(LocalDateTime.now());
        ticket.setUpdatedAt(LocalDateTime.now());

        User assigned = pickLeastBusyStaff();
        ticket.setAssignedStaff(assigned);
        SupportTicket saved = ticketRepository.save(ticket);

        SupportMessage welcome = new SupportMessage();
        welcome.setTicket(saved);
        welcome.setSenderType("SYSTEM");
        welcome.setSenderName("Hệ thống FlareHub");
        if (assigned != null) {
            welcome.setContent("Xin chào! Nhân viên " + displayName(assigned)
                    + " đã được phân công tự động để hỗ trợ bạn. Bạn cần tư vấn sản phẩm hoặc đơn hàng nào ạ?");
        } else {
            welcome.setContent("Xin chào! Bộ phận hỗ trợ FlareHub sẵn sàng giải đáp thắc mắc của bạn.");
        }
        welcome.setCreatedAt(LocalDateTime.now());
        messageRepository.save(welcome);
        saved.getMessages().add(welcome);

        return saved;
    }

    @Transactional
    public SupportTicket sendCustomerMessage(String sessionKey, User customer, String customerName, String content) {
        SupportTicket ticket = getOrCreateOpenTicket(sessionKey, customer);
        if (customer == null && customerName != null && !customerName.isBlank()) {
            ticket.setCustomerName(customerName.trim());
        }
        if (ticket.getAssignedStaff() == null) {
            ticket.setAssignedStaff(pickLeastBusyStaff());
        }
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);

        SupportMessage msg = new SupportMessage();
        msg.setTicket(ticket);
        msg.setSenderType("CUSTOMER");
        msg.setSenderName(customer != null ? displayName(customer) : ticket.getCustomerName());
        msg.setContent(content.trim());
        msg.setCreatedAt(LocalDateTime.now());
        messageRepository.save(msg);

        handleChatbotAutoReply(ticket, content.trim());

        return ticket;
    }

    private void handleChatbotAutoReply(SupportTicket ticket, String rawContent) {
        String lower = rawContent.toLowerCase(Locale.ROOT);
        if (lower.contains("giỏ hàng") || lower.contains("check giỏ") || lower.contains("kiểm tra giỏ") || lower.contains("thanh toán")) {
            SupportMessage botMsg = new SupportMessage();
            botMsg.setTicket(ticket);
            botMsg.setSenderType("BOT");
            botMsg.setSenderName("Trợ lý FlareHub");
            botMsg.setContent("Bạn có thể bấm nút 'Xem giỏ hàng' ở thanh công cụ bên dưới để kiểm tra các sản phẩm trong giỏ hiện tại và nhấn 'Tiến hành thanh toán' để hoàn tất đơn hàng.");
            botMsg.setCreatedAt(LocalDateTime.now().plusNanos(1_000_000));
            messageRepository.save(botMsg);
            return;
        }

        boolean productIntent = lower.contains("tư vấn") || lower.contains("gợi ý") || lower.contains("sản phẩm")
                || lower.contains("mua") || lower.contains("giá") || lower.contains("tìm")
                || lower.contains("tivi") || lower.contains("tv") || lower.contains("tủ lạnh")
                || lower.contains("máy giặt") || lower.contains("điều hòa") || lower.contains("robot")
                || lower.contains("loa") || lower.contains("lọc không khí") || lower.contains("bán chạy");

        List<Product> activeProducts = productRepository.findAll().stream()
                .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                .toList();

        String[] tokens = lower.replaceAll("[^\\p{L}\\p{Nd}\\s]", " ").trim().split("\\s+");
        List<Product> matched = activeProducts.stream()
                .map(p -> {
                    String name = p.getName() != null ? p.getName().toLowerCase(Locale.ROOT) : "";
                    String cat = (p.getCategory() != null && p.getCategory().getCategoryName() != null)
                            ? p.getCategory().getCategoryName().toLowerCase(Locale.ROOT) : "";
                    int score = 0;
                    for (String t : tokens) {
                        if (t.length() < 2) continue;
                        if (name.contains(t)) score += 3;
                        if (cat.contains(t)) score += 2;
                    }
                    return new java.util.AbstractMap.SimpleEntry<>(p, score);
                })
                .filter(e -> e.getValue() > 0)
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(3)
                .map(java.util.AbstractMap.SimpleEntry::getKey)
                .toList();

        if (matched.isEmpty() && productIntent) {
            matched = activeProducts.stream().limit(3).toList();
        }

        if (!matched.isEmpty()) {
            SupportMessage intro = new SupportMessage();
            intro.setTicket(ticket);
            intro.setSenderType("BOT");
            intro.setSenderName("Trợ lý FlareHub");
            intro.setContent("Dưới đây là sản phẩm phù hợp tại FLAREHUB. Bạn có thể chọn phiên bản và thêm trực tiếp vào giỏ hàng:");
            intro.setCreatedAt(LocalDateTime.now().plusNanos(1_000_000));
            messageRepository.save(intro);

            long offset = 2_000_000L;
            for (Product p : matched) {
                SupportMessage card = new SupportMessage();
                card.setTicket(ticket);
                card.setSenderType("BOT");
                card.setSenderName("Trợ lý FlareHub");
                card.setProductId(p.getProductID());
                card.setContent("Thông tin sản phẩm: " + p.getName());
                card.setCreatedAt(LocalDateTime.now().plusNanos(offset));
                offset += 1_000_000L;
                messageRepository.save(card);
            }
        }
    }

    @Transactional
    public void sendStaffReply(Integer ticketId, User actor, String content) {
        sendStaffReply(ticketId, actor, content, null);
    }

    @Transactional
    public void sendStaffReply(Integer ticketId, User actor, String content, Integer productId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội thoại #" + ticketId));
        if (ticket.getAssignedStaff() == null) {
            ticket.setAssignedStaff(actor);
        }
        ticket.setStatus("OPEN");
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);

        String text = (content != null) ? content.trim() : "";
        if (text.isEmpty() && productId != null) {
            Product p = productRepository.findById(productId).orElse(null);
            text = (p != null) ? ("Nhân viên gửi thông tin sản phẩm: " + p.getName()) : "Thông tin sản phẩm tư vấn:";
        }
        if (text.isEmpty() && productId == null) {
            return;
        }

        SupportMessage msg = new SupportMessage();
        msg.setTicket(ticket);
        msg.setSenderType("ADMIN".equals(actor.getRole()) ? "ADMIN" : "STAFF");
        msg.setSenderName(displayName(actor));
        msg.setContent(text);
        msg.setProductId(productId);
        msg.setCreatedAt(LocalDateTime.now());
        messageRepository.save(msg);
    }

    @Transactional
    public void reassignTicket(Integer ticketId, Integer staffId, User admin) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội thoại #" + ticketId));
        User newStaff = userRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên"));
        ticket.setAssignedStaff(newStaff);
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);

        SupportMessage sys = new SupportMessage();
        sys.setTicket(ticket);
        sys.setSenderType("SYSTEM");
        sys.setSenderName("Quản trị viên");
        sys.setContent("Quản trị viên " + displayName(admin) + " đã chuyển tiếp hội thoại cho nhân viên " + displayName(newStaff) + ".");
        sys.setCreatedAt(LocalDateTime.now());
        messageRepository.save(sys);
    }

    @Transactional
    public void closeTicket(Integer ticketId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội thoại #" + ticketId));
        ticket.setStatus("CLOSED");
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);
    }
}
