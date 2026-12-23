package com.example.DATN.repository;

import com.example.DATN.entity.ProductQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductQuestionRepository extends JpaRepository<ProductQuestion, Integer> {
    List<ProductQuestion> findByProduct_ProductIDOrderByCreatedAtDesc(Integer productId);
    List<ProductQuestion> findAllByOrderByCreatedAtDesc();
}
