package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Hỏi đáp kỹ thuật công khai (Q&A) ngay dưới trang chi tiết sản phẩm.
 */
@Entity
@Table(name = "ProductQuestions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer questionID;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "UserID")
    private User user;

    @Column(name = "asker_name", columnDefinition = "NVARCHAR(120)", nullable = false)
    private String askerName;

    @Column(name = "question_text", columnDefinition = "NVARCHAR(600)", nullable = false)
    private String questionText;

    @Column(name = "answer_text", columnDefinition = "NVARCHAR(1000)")
    private String answerText;

    @Column(name = "answered_by", columnDefinition = "NVARCHAR(120)")
    private String answeredBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "answered_at")
    private LocalDateTime answeredAt;
}
