package com.example.DATN.repository;

import com.example.DATN.entity.SupportMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupportMessageRepository extends JpaRepository<SupportMessage, Integer> {
    List<SupportMessage> findByTicket_TicketIDOrderByCreatedAtAsc(Integer ticketId);
    Optional<SupportMessage> findFirstBySenderTypeOrderByMessageIDDesc(String senderType);
    Optional<SupportMessage> findFirstBySenderTypeAndTicket_AssignedStaff_UserIDOrderByMessageIDDesc(String senderType, Integer staffId);
    Optional<SupportMessage> findFirstByTicket_TicketIDAndSenderTypeInOrderByMessageIDDesc(Integer ticketId, List<String> senderTypes);
}
