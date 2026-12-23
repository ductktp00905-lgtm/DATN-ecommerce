package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Hóa đơn / Phiếu nhập kho chi tiết mỗi khi Admin nhập hàng bổ sung vào kho.
 */
@Entity
@Table(name = "ImportReceipts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ImportReceipt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer receiptID;

    @Column(name = "receipt_code", nullable = false, length = 40, unique = true)
    private String receiptCode;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @Column(name = "variant_id")
    private Integer variantId;

    @Column(name = "variant_name", columnDefinition = "NVARCHAR(150)")
    private String variantName;

    @Column(name = "sku", length = 80)
    private String sku;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_import_price", nullable = false, precision = 18, scale = 2)
    private BigDecimal unitImportPrice;

    @Column(name = "total_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "supplier_name", columnDefinition = "NVARCHAR(200)", nullable = false)
    private String supplierName;

    @Column(name = "stock_before", nullable = false)
    private Integer stockBefore;

    @Column(name = "stock_after", nullable = false)
    private Integer stockAfter;

    @Column(name = "product_total_after", nullable = false)
    private Integer productTotalAfter;

    @Column(name = "created_by", columnDefinition = "NVARCHAR(120)", nullable = false)
    private String createdBy;

    @Column(name = "note", columnDefinition = "NVARCHAR(400)")
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
