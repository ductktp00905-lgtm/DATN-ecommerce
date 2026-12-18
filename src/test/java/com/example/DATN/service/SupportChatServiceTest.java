package com.example.DATN.service;

import com.example.DATN.entity.SupportMessage;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportChatServiceTest {

    @Mock private SupportTicketRepository ticketRepository;
    @Mock private SupportMessageRepository messageRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProductRepository productRepository;
    @Mock private SupportAiAssistantService aiAssistantService;

    @InjectMocks
    private SupportChatService supportChatService;

    @Test
    void sendStaffReply_afterReassign_usesLoggedInAccountNameNotAssignedStaff() {
        User admin = new User();
        admin.setUserID(7);
        admin.setUsername("admin");
        admin.setFullName("Trịnh Khắc Đức");
        admin.setRole("ADMIN");

        User newStaff = new User();
        newStaff.setUserID(12);
        newStaff.setUsername("tung");
        newStaff.setFullName("Hoàng Bách Tùng");
        newStaff.setRole("STAFF");

        SupportTicket ticket = new SupportTicket();
        ticket.setTicketID(5);
        ticket.setStatus("OPEN");
        ticket.setAssignedStaff(admin);

        when(ticketRepository.findById(5)).thenReturn(Optional.of(ticket));
        when(userRepository.findById(12)).thenReturn(Optional.of(newStaff));

        supportChatService.reassignTicket(5, 12, admin);
        // Admin nhắn khi đang đăng nhập tài khoản admin -> vẫn hiện tên Admin
        supportChatService.sendStaffReply(5, admin, "Admin hỗ trợ nhanh giúp bạn", null);
        // Nhân viên Hoàng Bách Tùng đăng nhập đúng tài khoản và nhắn -> hiện tên Hoàng Bách Tùng
        supportChatService.sendStaffReply(5, newStaff, "Dạ em Tùng hỗ trợ tiếp ạ", null);

        ArgumentCaptor<SupportMessage> captor = ArgumentCaptor.forClass(SupportMessage.class);
        verify(messageRepository, times(3)).save(captor.capture());

        SupportMessage systemMsg = captor.getAllValues().get(0);
        assertEquals("SYSTEM", systemMsg.getSenderType());

        SupportMessage adminReply = captor.getAllValues().get(1);
        assertEquals("ADMIN", adminReply.getSenderType());
        assertEquals("Trịnh Khắc Đức (Admin)", adminReply.getSenderName());
        assertEquals("Admin hỗ trợ nhanh giúp bạn", adminReply.getContent());

        SupportMessage staffReply = captor.getAllValues().get(2);
        assertEquals("STAFF", staffReply.getSenderType());
        assertEquals("Hoàng Bách Tùng", staffReply.getSenderName());
        assertEquals("Dạ em Tùng hỗ trợ tiếp ạ", staffReply.getContent());
    }

    @Test
    void reopenTicket_setsStatusOpenAndLogsSystemMessage() {
        User admin = new User();
        admin.setUserID(7);
        admin.setFullName("Trịnh Khắc Đức");
        admin.setRole("ADMIN");

        SupportTicket ticket = new SupportTicket();
        ticket.setTicketID(1005);
        ticket.setStatus("CLOSED");

        when(ticketRepository.findById(1005)).thenReturn(Optional.of(ticket));

        supportChatService.reopenTicket(1005, admin);

        assertEquals("OPEN", ticket.getStatus());
        verify(ticketRepository).save(ticket);
        ArgumentCaptor<SupportMessage> captor = ArgumentCaptor.forClass(SupportMessage.class);
        verify(messageRepository).save(captor.capture());
        assertEquals("SYSTEM", captor.getValue().getSenderType());
    }
}
