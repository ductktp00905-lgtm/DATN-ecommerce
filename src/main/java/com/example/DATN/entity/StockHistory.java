package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "StockHistories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer historyID;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @Column(name = "VariantID")
    private Integer variantId;

    @Column(length = 150, columnDefinition = "NVARCHAR(150)")
    private String variantName;

    /**
     * RESTOCK (Nhập kho) | EXPORT (Xuất / Hủy kho) | ADJUST (Sửa lại tồn) | ORDER_DEDUCT (Khách đặt mua) | ORDER_RESTORE (Hoàn kho hủy đơn)
     */
    @Column(nullable = false, length = 30)
    private String actionType;

    @Column(nullable = false)
    private Integer quantityChange;

    @Column(nullable = false)
    private Integer beforeStock;

    @Column(nullable = false)
    private Integer afterStock;

    @Column(nullable = false)
    private Integer totalProductStockAfter;

    @Column(length = 120, columnDefinition = "NVARCHAR(120)")
    private String performedBy;

    @Column(length = 300, columnDefinition = "NVARCHAR(300)")
    private String note;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public String getActionLabel() {
        if (actionType == null) return "Cập nhật kho";
        return switch (actionType) {
            case "RESTOCK" -> "Nhập kho";
            case "EXPORT" -> "Xuất / Hủy kho";
            case "ADJUST" -> "Sửa lại tồn";
            case "ORDER_DEDUCT" -> "Khách đặt mua";
            case "ORDER_RESTORE" -> "Hoàn kho hủy đơn";
            default -> actionType;
        };
    }
}
