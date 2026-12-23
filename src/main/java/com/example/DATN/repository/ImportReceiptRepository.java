package com.example.DATN.repository;

import com.example.DATN.entity.ImportReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ImportReceiptRepository extends JpaRepository<ImportReceipt, Integer> {

    List<ImportReceipt> findAllByOrderByCreatedAtDesc();

    List<ImportReceipt> findByProduct_ProductIDOrderByCreatedAtDesc(Integer productId);
}
