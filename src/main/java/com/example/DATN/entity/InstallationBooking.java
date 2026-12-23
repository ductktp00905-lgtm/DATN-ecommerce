package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Phiếu đặt lịch Lắp đặt, Bảo trì & Vệ sinh thiết bị điện máy tại nhà (chuẩn dịch vụ Tận Tâm siêu thị điện máy).
 */
@Entity
@Table(name = "InstallationBookings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InstallationBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer bookingID;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "UserID")
    private User user;

    @Column(name = "order_id")
    private Integer orderId;

    @Column(name = "service_type", nullable = false, length = 40)
    private String serviceType = "INSTALL_DEVICE";

    @Column(name = "device_info", columnDefinition = "NVARCHAR(200)", nullable = false)
    private String deviceInfo;

    @Column(name = "customer_name", columnDefinition = "NVARCHAR(120)", nullable = false)
    private String customerName;

    @Column(name = "customer_phone", length = 30, nullable = false)
    private String customerPhone;

    @Column(name = "address", columnDefinition = "NVARCHAR(400)", nullable = false)
    private String address;

    @Column(name = "preferred_date", nullable = false)
    private LocalDate preferredDate;

    @Column(name = "time_slot", length = 40, nullable = false)
    private String timeSlot = "08:00 - 10:00";

    @Column(name = "note", columnDefinition = "NVARCHAR(400)")
    private String note;

    /**
     * PENDING = Chờ xác nhận lịch
     * ASSIGNED = Đã xếp kỹ thuật viên
     * IN_PROGRESS = Kỹ thuật viên đang thực hiện
     * COMPLETED = Hoàn tất lắp đặt / bảo trì
     * CANCELLED = Đã hủy lịch
     */
    @Column(name = "status", length = 30, nullable = false)
    private String status = "PENDING";

    @Column(name = "technician_name", columnDefinition = "NVARCHAR(120)")
    private String technicianName;

    @Column(name = "admin_note", columnDefinition = "NVARCHAR(400)")
    private String adminNote;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public String getServiceTypeLabel() {
        if (serviceType == null) return "Lắp đặt thiết bị tại nhà";
        return switch (serviceType.toUpperCase()) {
            case "INSTALL_TV_FRIDGE_WASHER" -> "Lắp đặt Tivi / Tủ lạnh / Máy giặt";
            case "INSTALL_AC" -> "Lắp đặt Điều hòa / Máy lạnh";
            case "CLEAN_AC_WASHER" -> "Vệ sinh & Bảo dưỡng Điều hòa / Máy giặt";
            case "WATER_FILTER" -> "Thay lõi lọc nước RO định kỳ";
            default -> "Lắp đặt & Khảo sát thiết bị tận nhà";
        };
    }

    public String getStatusLabel() {
        if (status == null) return "Chờ xác nhận lịch";
        return switch (status.toUpperCase()) {
            case "PENDING" -> "Chờ xác nhận lịch";
            case "ASSIGNED" -> "Đã xếp kỹ thuật viên";
            case "IN_PROGRESS" -> "Đang lắp đặt / bảo trì";
            case "COMPLETED" -> "Hoàn tất dịch vụ";
            case "CANCELLED" -> "Đã hủy lịch";
            default -> status;
        };
    }
}
