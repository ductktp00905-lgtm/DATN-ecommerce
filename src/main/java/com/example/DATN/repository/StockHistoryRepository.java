package com.example.DATN.repository;

import com.example.DATN.entity.StockHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockHistoryRepository extends JpaRepository<StockHistory, Integer> {
    List<StockHistory> findAllByOrderByCreatedAtDesc();
    List<StockHistory> findByProduct_ProductIDOrderByCreatedAtDesc(Integer productId);
}
