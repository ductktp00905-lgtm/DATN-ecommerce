package com.example.DATN.repository;

import com.example.DATN.entity.SupportTicket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Integer> {
    Optional<SupportTicket> findFirstBySessionKeyAndStatusOrderByUpdatedAtDesc(String sessionKey, String status);
    Optional<SupportTicket> findFirstByCustomer_UserIDAndStatusOrderByUpdatedAtDesc(Integer userId, String status);
    Optional<SupportTicket> findFirstBySessionKeyOrderByUpdatedAtDesc(String sessionKey);
    Optional<SupportTicket> findFirstByCustomer_UserIDOrderByUpdatedAtDesc(Integer userId);
    List<SupportTicket> findAllByOrderByUpdatedAtDesc();
    List<SupportTicket> findByAssignedStaff_UserIDOrderByUpdatedAtDesc(Integer staffId);
    long countByAssignedStaff_UserIDAndStatus(Integer staffId, String status);
}
