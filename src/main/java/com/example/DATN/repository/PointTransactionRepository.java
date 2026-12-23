package com.example.DATN.repository;

import com.example.DATN.entity.PointTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointTransactionRepository extends JpaRepository<PointTransaction, Integer> {
    List<PointTransaction> findByUser_UserIDOrderByCreatedAtDesc(Integer userId);
    List<PointTransaction> findAllByOrderByCreatedAtDesc();
    boolean existsByUser_UserIDAndTransactionTypeAndReferenceCode(Integer userId, String transactionType, String referenceCode);
}
