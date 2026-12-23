package com.example.DATN.repository;

import com.example.DATN.entity.TradeInRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TradeInRequestRepository extends JpaRepository<TradeInRequest, Integer> {
    List<TradeInRequest> findAllByOrderByCreatedAtDesc();
    List<TradeInRequest> findByUser_UserIDOrderByCreatedAtDesc(Integer userId);
    List<TradeInRequest> findByCustomerPhoneOrderByCreatedAtDesc(String phone);
    long countByStatusIgnoreCase(String status);
}
