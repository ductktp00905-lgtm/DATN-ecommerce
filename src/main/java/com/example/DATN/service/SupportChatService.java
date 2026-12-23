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
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class SupportChatService {

    private static final Logger log = LoggerFactory.getLogger(SupportChatService.class);

    @Autowired
    private SupportTicketRepository ticketRepository;

    @Autowired
    private SupportMessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SupportAiAssistantService aiAssistantService;

    private final ScheduledExecutorService fallbackScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "flarehub-ai-support-fallback");
        t.setDaemon(true);
        return t;
    });

    @PreDestroy
    public void shutdownScheduler() {
        fallbackScheduler.shutdownNow();
    }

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
            // Nếu khách đã có hội thoại nhưng đang Đã đóng (CLOSED), vẫn giữ đúng hội thoại đó (giữ nguyên trạng thái CLOSED)
            // để khách nhắn tin bình thường và tin nhắn mới hiện ngay lên khung chat của Admin/Staff.
            var latestByUser = ticketRepository.findFirstByCustomer_UserIDOrderByUpdatedAtDesc(customer.getUserID());
            if (latestByUser.isPresent()) {
                return latestByUser.get();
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
        var latestBySession = ticketRepository.findFirstBySessionKeyOrderByUpdatedAtDesc(sessionKey);
        if (latestBySession.isPresent()) {
            SupportTicket t = latestBySession.get();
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
                    + " đã được phân công hỗ trợ bạn. Trong lúc chờ nhân viên, Trợ lý AI FlareHub 24/7 sẵn sàng giải đáp ngay mọi thắc mắc về sản phẩm, đơn hàng, mã giảm giá & bảo hành!");
        } else {
            welcome.setContent("Xin chào! Trợ lý AI & bộ phận hỗ trợ FlareHub sẵn sàng giải đáp thắc mắc của bạn 24/7.");
        }
        welcome.setCreatedAt(LocalDateTime.now());
        messageRepository.save(welcome);
        saved.getMessages().add(welcome);

        return saved;
    }

    @Transactional
    public java.util.Map<String, Object> startBrowserAgentOrderFlow(SupportTicket ticket, User customer, String rawCustomerContent) {
        java.util.Map<String, Object> plan = new java.util.LinkedHashMap<>();
        if (ticket == null || customer == null || ticket.getAiOrderProductId() == null) {
            return null;
        }

        String cName = displayName(customer);
        String phone = ticket.getAiOrderPhone() != null ? ticket.getAiOrderPhone().trim() : "";
        String addr = ticket.getAiOrderAddress() != null ? ticket.getAiOrderAddress().trim() : "";
        String fullShippingAddress = (!phone.isEmpty() && addr.contains(phone))
                ? addr
                : (cName + (phone.isEmpty() ? "" : (" (" + phone + ")")) + " - " + addr);
        String paymentMethod = "VNPAY".equalsIgnoreCase(ticket.getAiOrderPaymentMethod()) ? "VNPAY" : "CASH";
        int qty = (ticket.getAiOrderQuantity() != null && ticket.getAiOrderQuantity() > 0)
                ? ticket.getAiOrderQuantity() : 1;

        plan.put("productId", ticket.getAiOrderProductId());
        plan.put("variantId", ticket.getAiOrderVariantId());
        plan.put("quantity", qty);
        plan.put("phone", phone);
        plan.put("address", addr);
        plan.put("fullShippingAddress", fullShippingAddress);
        plan.put("paymentMethod", paymentMethod);
        plan.put("customerName", cName);

        // Lưu tin nhắn xác nhận của khách
        SupportMessage custMsg = new SupportMessage();
        custMsg.setTicket(ticket);
        custMsg.setSenderType("CUSTOMER");
        custMsg.setSenderName(cName);
        custMsg.setContent(rawCustomerContent != null ? rawCustomerContent.trim() : "Xác nhận lên đơn");
        custMsg.setCreatedAt(LocalDateTime.now());
        messageRepository.save(custMsg);

        // Lưu phản hồi AI bắt đầu tự thao tác trực quan từng bước trên giao diện
        SupportMessage botMsg = new SupportMessage();
        botMsg.setTicket(ticket);
        botMsg.setSenderType("BOT");
        botMsg.setSenderName("Trợ lý AI FlareHub");
        botMsg.setContent("🤖 **AI Agent đã tiếp nhận lệnh đặt hàng của bạn!**\n"
                + "Mình đang tự động thao tác từng bước trực tiếp trên màn hình giống người thật:\n"
                + "1️⃣ Mở trang sản phẩm & chọn đúng phiên bản/biến thể\n"
                + "2️⃣ Nhập số lượng (**" + qty + "**) & bấm **Thêm vào giỏ hàng**\n"
                + "3️⃣ Mở **Giỏ hàng** → bấm **Tiến hành đặt hàng**\n"
                + "4️⃣ Điền địa chỉ giao & chọn **" + ("VNPAY".equals(paymentMethod) ? "VNPay" : "COD") + "** → **Xác nhận hoàn tất đơn**!\n"
                + "*(Bạn cứ theo dõi con trỏ **🤖 Agent tự động** thao tác nhé — có thể bấm Dừng bất kỳ lúc nào)*");
        botMsg.setCreatedAt(LocalDateTime.now().plusNanos(1_000_000));
        messageRepository.save(botMsg);

        ticket.clearAiOrderDraft();
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);
        return plan;
    }

    @Transactional
    public void appendAgentOrderCompletedMessage(String sessionKey, User customer, Integer orderId) {
        if (orderId == null) return;
        SupportTicket ticket = getOrCreateOpenTicket(sessionKey, customer);
        SupportMessage botMsg = new SupportMessage();
        botMsg.setTicket(ticket);
        botMsg.setSenderType("BOT");
        botMsg.setSenderName("Trợ lý AI FlareHub");
        botMsg.setContent("🎉 **AI Agent đã hoàn tất toàn bộ quy trình đặt hàng thay cho bạn!**\n"
                + "• Đơn hàng thật đã được tạo & xác nhận: **#" + orderId + "**\n"
                + "• Xem chi tiết hóa đơn tại: /orders/" + orderId);
        botMsg.setCreatedAt(LocalDateTime.now());
        messageRepository.save(botMsg);
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);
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
        SupportMessage savedCustomerMsg = messageRepository.save(msg);

        if (aiAssistantService != null && aiAssistantService.isAiEnabled()) {
            int delaySeconds = aiAssistantService.getFallbackDelaySeconds();
            if (delaySeconds <= 0) {
                persistAiReply(ticket, customer, content.trim());
            } else {
                Integer ticketId = ticket.getTicketID();
                Integer customerMsgId = savedCustomerMsg != null ? savedCustomerMsg.getMessageID() : null;
                Integer customerUserId = customer != null ? customer.getUserID() : null;
                String trimmed = content.trim();
                fallbackScheduler.schedule(
                        () -> triggerDelayedAiFallback(ticketId, customerMsgId, customerUserId, trimmed),
                        delaySeconds,
                        TimeUnit.SECONDS
                );
            }
        }

        return ticket;
    }

    @Transactional
    public void triggerDelayedAiFallback(Integer ticketId, Integer customerMsgId, Integer customerUserId, String rawContent) {
        try {
            SupportTicket ticket = ticketRepository.findById(ticketId).orElse(null);
            if (ticket == null) {
                return;
            }
            List<SupportMessage> messages = messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(ticketId);
            boolean staffAlreadyReplied = false;
            boolean passedCustomerMsg = (customerMsgId == null);
            for (SupportMessage m : messages) {
                if (!passedCustomerMsg) {
                    if (customerMsgId.equals(m.getMessageID())) {
                        passedCustomerMsg = true;
                    }
                    continue;
                }
                if ("STAFF".equalsIgnoreCase(m.getSenderType()) || "ADMIN".equalsIgnoreCase(m.getSenderType())) {
                    staffAlreadyReplied = true;
                    break;
                }
            }
            if (staffAlreadyReplied) {
                return;
            }
            User customer = (customerUserId != null) ? userRepository.findById(customerUserId).orElse(null) : null;
            persistAiReply(ticket, customer, rawContent);
        } catch (Exception ex) {
            log.warn("Delayed AI fallback error for ticket #{}: {}", ticketId, ex.getMessage());
        }
    }

    private void persistAiReply(SupportTicket ticket, User customer, String rawContent) {
        SupportAiAssistantService.AiReplyResult result = aiAssistantService.generateReply(ticket, customer, rawContent);
        if (result == null) return;

        long offsetNanos = 1_000_000L;
        if (result.replyText() != null && !result.replyText().isBlank()) {
            SupportMessage botMsg = new SupportMessage();
            botMsg.setTicket(ticket);
            botMsg.setSenderType("BOT");
            botMsg.setSenderName(result.senderName());
            botMsg.setContent(result.replyText());
            botMsg.setCreatedAt(LocalDateTime.now().plusNanos(offsetNanos));
            offsetNanos += 1_000_000L;
            messageRepository.save(botMsg);
        }

        if (result.recommendedProducts() != null && !result.recommendedProducts().isEmpty()) {
            for (Product p : result.recommendedProducts()) {
                SupportMessage card = new SupportMessage();
                card.setTicket(ticket);
                card.setSenderType("BOT");
                card.setSenderName(result.senderName());
                card.setProductId(p.getProductID());
                card.setContent("Gợi ý sản phẩm: " + p.getName());
                card.setCreatedAt(LocalDateTime.now().plusNanos(offsetNanos));
                offsetNanos += 1_000_000L;
                messageRepository.save(card);
            }
        }
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);
    }

    @Transactional
    public void sendStaffReply(Integer ticketId, User actor, String content) {
        sendStaffReply(ticketId, actor, content, null);
    }

    @Transactional
    public void sendStaffReply(Integer ticketId, User actor, String content, Integer productId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội thoại #" + ticketId));
        if (!"OPEN".equalsIgnoreCase(ticket.getStatus())) {
            throw new IllegalStateException("Phiên hỗ trợ #" + ticketId + " đang đóng. Vui lòng bấm \"Mở lại phiên\" trước khi tiếp tục trò chuyện với khách hàng.");
        }
        if (ticket.getAssignedStaff() == null) {
            ticket.setAssignedStaff(actor);
        }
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

        User effectiveSender = (actor != null) ? actor : ticket.getAssignedStaff();
        boolean isAdminSender = effectiveSender != null && "ADMIN".equalsIgnoreCase(effectiveSender.getRole());
        String senderLabel = displayName(effectiveSender);
        if (isAdminSender && !senderLabel.toLowerCase().contains("admin")) {
            senderLabel = senderLabel + " (Admin)";
        }
        SupportMessage msg = new SupportMessage();
        msg.setTicket(ticket);
        msg.setSenderType(isAdminSender ? "ADMIN" : "STAFF");
        msg.setSenderName(senderLabel);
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
        closeTicket(ticketId, null);
    }

    @Transactional
    public void closeTicket(Integer ticketId, User actor) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội thoại #" + ticketId));
        ticket.setStatus("CLOSED");
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);

        SupportMessage sys = new SupportMessage();
        sys.setTicket(ticket);
        sys.setSenderType("SYSTEM");
        sys.setSenderName("Hệ thống FlareHub");
        sys.setContent((actor != null ? displayName(actor) : "Nhân viên hỗ trợ")
                + " đã đóng phiên hỗ trợ. Khách hàng vẫn có thể nhắn tin và hệ thống sẽ báo tin nhắn mới; nhân viên/quản trị viên cần mở lại phiên để tiếp tục trả lời.");
        sys.setCreatedAt(LocalDateTime.now());
        messageRepository.save(sys);
    }

    @Transactional
    public void reopenTicket(Integer ticketId, User actor) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội thoại #" + ticketId));
        ticket.setStatus("OPEN");
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);

        SupportMessage sys = new SupportMessage();
        sys.setTicket(ticket);
        sys.setSenderType("SYSTEM");
        sys.setSenderName("Hệ thống FlareHub");
        sys.setContent((actor != null ? displayName(actor) : "Nhân viên hỗ trợ") + " đã mở lại phiên hỗ trợ này.");
        sys.setCreatedAt(LocalDateTime.now());
        messageRepository.save(sys);
    }
}
