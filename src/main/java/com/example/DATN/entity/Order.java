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

    @Column(name = "vip_discount_amount", precision = 18, scale = 2)
    private BigDecimal vipDiscountAmount = BigDecimal.ZERO;

    @Column(name = "shipping_fee", precision = 18, scale = 2)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(name = "shipping_discount", precision = 18, scale = 2)
    private BigDecimal shippingDiscount = BigDecimal.ZERO;

    @ManyToOne
    @JoinColumn(name = "FreeShipVoucherID")
    private Voucher freeShipVoucher;

    @Column(name = "vat_company_name", columnDefinition = "NVARCHAR(200)")
    private String vatCompanyName;

    @Column(name = "vat_tax_code", length = 40)
    private String vatTaxCode;

    @Column(name = "vat_email", length = 120)
    private String vatEmail;

    @Column(name = "vat_address", columnDefinition = "NVARCHAR(350)")
    private String vatAddress;

    @Column(name = "vat_buyer_name", columnDefinition = "NVARCHAR(120)")
    private String vatBuyerName;

    /**
     * Trạng thái hóa đơn đỏ GTGT (VAT):
     * null / NONE = chưa yêu cầu; REQUESTED = khách đã gửi thông tin chờ phát hành; ISSUED = đã phát hành & ký số HĐĐT.
     */
    @Column(name = "vat_status", length = 20)
    private String vatStatus;

    @Column(name = "vat_invoice_number", length = 30)
    private String vatInvoiceNumber;

    @Column(name = "vat_tax_authority_code", length = 64)
    private String vatTaxAuthorityCode;

    @Column(name = "vat_issued_at")
    private LocalDateTime vatIssuedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderDetail> orderDetails;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC")
    private List<OrderStatusHistory> histories = new java.util.ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "AssignedStaffID")
    private User assignedStaff;

    /**
     * Thời điểm đơn hàng được phân công cho nhân viên hiện tại (dùng để kiểm tra quá hạn SLA tự động điều phối lại).
     */
    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    /**
     * Thời điểm đơn hàng chuyển sang trạng thái hiện tại (dùng cho AI Agent tự xử lý sau 1-2 phút nếu chưa ai thao tác).
     */
    @Column(name = "status_updated_at")
    private LocalDateTime statusUpdatedAt;

    @ManyToOne
    @JoinColumn(name = "OrderedByUserID")
    private User orderedByUser;

    @Column(name = "behalf_recipient_info", columnDefinition = "NVARCHAR(255)")
    private String behalfRecipientInfo;

    /**
     * Trạng thái xác nhận nhận hàng từ khách sau khi đơn chuyển sang COMPLETED:
     * null / PENDING_CONFIRM = chờ khách xác nhận, RECEIVED = khách xác nhận đã nhận hàng, NOT_RECEIVED = khách báo chưa nhận được hàng.
     */
    @Column(name = "delivery_confirmation_status", length = 30)
    private String deliveryConfirmationStatus;

    @Column(name = "delivery_confirmed_at")
    private LocalDateTime deliveryConfirmedAt;

    @Column(name = "delivery_issue_note", columnDefinition = "NVARCHAR(500)")
    private String deliveryIssueNote;

    /**
     * false = đơn đang trong bước xác nhận/thanh toán (COD chưa bấm hoàn tất hoặc VNPay chưa thanh toán);
     * true / null (đơn cũ) = đơn đã hoàn tất đặt hàng.
     */
    @Column(name = "checkout_confirmed")
    private Boolean checkoutConfirmed;

    /**
     * Trả về true nếu đơn mới tạo ở bước xác nhận/thanh toán và khách CHƯA ấn hoàn tất đặt hàng.
     */
    public boolean isAwaitingCustomerCheckoutConfirm() {
        return "PENDING_CONFIRMATION".equalsIgnoreCase(this.status)
                && Boolean.FALSE.equals(this.checkoutConfirmed);
    }

    /**
     * Chỉ hiển thị hóa đơn ở trang quản trị (Admin/STAFF) khi đơn đã được khách xác nhận đặt hàng
     * (checkoutConfirmed == true, hoặc null với dữ liệu đơn cũ).
     * Đơn chưa từng được khách xác nhận hoàn tất (checkoutConfirmed == false) không hiện ở trang quản trị.
     */
    public boolean isVisibleInAdmin() {
        return !Boolean.FALSE.equals(this.checkoutConfirmed);
    }

    public boolean hasVatInvoiceRequest() {
        return this.vatCompanyName != null && !this.vatCompanyName.isBlank()
                && this.vatTaxCode != null && !this.vatTaxCode.isBlank();
    }

    public boolean isVatInvoiceIssued() {
        return "ISSUED".equalsIgnoreCase(this.vatStatus);
    }

    public BigDecimal getFinalShippingFee() {
        BigDecimal fee = this.shippingFee != null ? this.shippingFee : BigDecimal.ZERO;
        BigDecimal disc = this.shippingDiscount != null ? this.shippingDiscount : BigDecimal.ZERO;
        return fee.subtract(disc).max(BigDecimal.ZERO);
    }
}
