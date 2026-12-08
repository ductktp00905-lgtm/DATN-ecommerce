package com.example.DATN.service;

import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.exception.ResourceNotFoundException;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class SupportChatService {

    @Autowired
    private SupportTicketRepository ticketRepository;

    @Autowired
    private SupportMessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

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

        return ticket;
    }

    @Transactional
    public void sendStaffReply(Integer ticketId, User actor, String content) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội thoại #" + ticketId));
        if (ticket.getAssignedStaff() == null) {
            ticket.setAssignedStaff(actor);
        }
        ticket.setStatus("OPEN");
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);

        SupportMessage msg = new SupportMessage();
        msg.setTicket(ticket);
        msg.setSenderType("ADMIN".equals(actor.getRole()) ? "ADMIN" : "STAFF");
        msg.setSenderName(displayName(actor));
        msg.setContent(content.trim());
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
