package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "StaffAttendances",
       uniqueConstraints = @UniqueConstraint(columnNames = {"UserID", "WorkDate"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
public class StaffAttendance {

    public static final String SHIFT_FULL = "HANH_CHINH";
    public static final String SHIFT_MORNING = "CA_SANG";
    public static final String SHIFT_AFTERNOON = "CA_CHIEU";
    public static final String SHIFT_EVENING = "CA_TOI";

    public static final String STATUS_ON_TIME = "ON_TIME";
    public static final String STATUS_LATE = "LATE";
    public static final String STATUS_EARLY_LEAVE = "EARLY_LEAVE";
    public static final String STATUS_OVERTIME = "OVERTIME";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer attendanceID;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "UserID", nullable = false)
    private User user;

    @Column(name = "WorkDate", nullable = false)
    private LocalDate workDate;

    @Column(name = "ShiftName", nullable = false, length = 30)
    private String shiftName = SHIFT_FULL;

    @Column(name = "CheckInTime")
    private LocalDateTime checkInTime;

    @Column(name = "CheckOutTime")
    private LocalDateTime checkOutTime;

    @Column(name = "WorkedMinutes")
    private Integer workedMinutes = 0;

    @Column(name = "Status", nullable = false, length = 30)
    private String status = STATUS_ON_TIME;

    @Column(name = "Note", columnDefinition = "NVARCHAR(500)")
    private String note;

    @Column(name = "CheckInIp", length = 64)
    private String checkInIp;

    @Column(name = "UpdatedBy", columnDefinition = "NVARCHAR(100)")
    private String updatedBy;

    public boolean isCheckedOut() {
        return this.checkOutTime != null;
    }

    public String getShiftLabel() {
        if (SHIFT_MORNING.equalsIgnoreCase(shiftName)) return "Ca sáng (08:00 - 12:00)";
        if (SHIFT_AFTERNOON.equalsIgnoreCase(shiftName)) return "Ca chiều (13:00 - 17:30)";
        if (SHIFT_EVENING.equalsIgnoreCase(shiftName)) return "Ca tối (17:30 - 21:30)";
        return "Hành chính (08:00 - 17:30)";
    }

    public String getStatusLabel() {
        if (STATUS_LATE.equalsIgnoreCase(status)) return "Đi muộn";
        if (STATUS_EARLY_LEAVE.equalsIgnoreCase(status)) return "Về sớm";
        if (STATUS_OVERTIME.equalsIgnoreCase(status)) return "Tăng ca";
        return "Đúng giờ";
    }

    public String getFormattedWorkedDuration() {
        int mins = this.workedMinutes != null ? Math.max(0, this.workedMinutes) : 0;
        if (mins == 0) return this.checkOutTime == null ? "Đang trong ca" : "0p";
        int h = mins / 60;
        int m = mins % 60;
        if (h == 0) return m + "p";
        return h + "g " + (m < 10 ? "0" + m : m) + "p";
    }
}
