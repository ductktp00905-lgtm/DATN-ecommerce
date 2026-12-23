package com.example.DATN.repository;

import com.example.DATN.entity.FlashSale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FlashSaleRepository extends JpaRepository<FlashSale, Integer> {
    List<FlashSale> findAllByOrderByCreatedAtDesc();
    List<FlashSale> findByActiveTrueOrderByEndTimeAsc();
    List<FlashSale> findByProduct_ProductIDAndActiveTrue(Integer productId);
}
