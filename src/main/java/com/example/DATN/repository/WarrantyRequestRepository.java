package com.example.DATN.repository;

import com.example.DATN.entity.WarrantyRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WarrantyRequestRepository extends JpaRepository<WarrantyRequest, Integer> {

    List<WarrantyRequest> findAllByOrderByCreatedAtDesc();

    List<WarrantyRequest> findByUser_UserIDOrderByCreatedAtDesc(Integer userId);

    List<WarrantyRequest> findByOrder_OrderIDOrderByCreatedAtDesc(Integer orderId);

    List<WarrantyRequest> findByCustomerPhoneContainingOrderByCreatedAtDesc(String phone);

    long countByStatus(String status);
}
