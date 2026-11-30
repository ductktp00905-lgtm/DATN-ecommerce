/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "Orders")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
/**
 * Thực thể lưu trữ thông tin đơn đặt hàng, địa chỉ giao hàng và mã hóa đơn.
 * @author Tuấn Anh
 */
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer orderID;

    @ManyToOne
    @JoinColumn(name = "UserID")
    private User user;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false)
    private String status = "PENDING";

    @Column(name = "shipping_address", columnDefinition = "NVARCHAR(500)")
    private String shippingAddress;

    private LocalDateTime orderDate = LocalDateTime.now();
    
    @ManyToOne
    @JoinColumn(name = "VoucherID")
    private Voucher voucher;

    @Column(precision = 18, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderDetail> orderDetails;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC")
    private List<OrderStatusHistory> histories = new java.util.ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "AssignedStaffID")
    private User assignedStaff;

    @ManyToOne
    @JoinColumn(name = "OrderedByUserID")
    private User orderedByUser;

    @Column(name = "behalf_recipient_info", columnDefinition = "NVARCHAR(255)")
    private String behalfRecipientInfo;
}

