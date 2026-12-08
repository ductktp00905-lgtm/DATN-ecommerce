package com.example.DATN.repository;

import com.example.DATN.entity.SupportMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportMessageRepository extends JpaRepository<SupportMessage, Integer> {
    List<SupportMessage> findByTicket_TicketIDOrderByCreatedAtAsc(Integer ticketId);
}
