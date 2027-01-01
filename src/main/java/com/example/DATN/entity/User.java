/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package com.example.DATN.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "Users")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer userID;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "full_name", columnDefinition = "NVARCHAR(100)")
    private String fullName;
    private String phone;

    @Column(nullable = false)
    private String role = "CUSTOMER";

    private Boolean isActive = true;

    private LocalDateTime createdDate = LocalDateTime.now();
    
    private Boolean emailVerified = false;
    private Boolean phoneVerified = false;

    /** Chỉ bắt buộc xác thực OTP lần đầu đối với tài khoản MỚI TẠO (tài khoản có sẵn / đã xác thực đăng nhập thẳng). */
    @Column(name = "require_first_login_otp")
    private Boolean requireFirstLoginOtp = false;

    /** ID liên kết OAuth2 / nền tảng chính thức (Google / Facebook / Messenger PSID / TikTok / Zalo). */
    @Column(name = "google_id", length = 120)
    private String googleId;

    @Column(name = "facebook_id", length = 120)
    private String facebookId;

    @Column(name = "facebook_psid", length = 120)
    private String facebookPsid;

    @Column(name = "tiktok_id", length = 120)
    private String tiktokId;

    @Column(name = "zalo_id", length = 120)
    private String zaloId;

    private String emailVerifyCode;
    private LocalDateTime emailVerifyExpiry;
    private String phoneVerifyCode;
    private LocalDateTime phoneVerifyExpiry;

    private Boolean deletionRequested = false;
    private LocalDateTime deletionRequestedDate;

    @Column(length = 500)
    private String deletionReason;
    
        // Khóa có thời hạn: isActive=false + lockedUntil; khóa vĩnh viễn: isActive=false + lockedUntil=null
    private LocalDateTime lockedUntil;

    @Column(length = 300)
    private String lockReason;

    @Column(name = "loyalty_points")
    private Integer loyaltyPoints = 0;

    @Column(name = "lifetime_points")
    private Integer lifetimePoints = 0;

    @Column(name = "last_checkin_date")
    private LocalDate lastCheckInDate;

    @Column(name = "checkin_streak")
    private Integer checkInStreak = 0;

    @Column(name = "last_spin_date")
    private LocalDate lastSpinDate;

    @Transient
    public boolean needsFirstLoginOtp() {
        return Boolean.TRUE.equals(requireFirstLoginOtp);
    }

    @Transient
    public int getSafeLoyaltyPoints() {
        return loyaltyPoints != null ? Math.max(0, loyaltyPoints) : 0;
    }

    @Transient
    public int getSafeLifetimePoints() {
        return lifetimePoints != null ? Math.max(0, lifetimePoints) : 0;
    }

    @Transient
    public int getSafeCheckInStreak() {
        return checkInStreak != null ? Math.max(0, checkInStreak) : 0;
    }

    @Transient
    public boolean isCheckedInToday() {
        return lastCheckInDate != null && lastCheckInDate.equals(LocalDate.now());
    }

    @Transient
    public boolean isFreeSpinAvailableToday() {
        return lastSpinDate == null || !lastSpinDate.equals(LocalDate.now());
    }

    /**
     * Ưu đãi giảm giá trực tiếp theo hạng thẻ VIP F-Member (chuẩn Smember):
     * F-New: 0% | F-Silver: 1% | F-Gold: 2% | F-Diamond: 3%
     */
    @Transient
    public int getMemberDiscountPercent() {
        return switch (getMemberTier()) {
            case "F-Diamond" -> 3;
            case "F-Gold" -> 2;
            case "F-Silver" -> 1;
            default -> 0;
        };
    }

    @Transient
    public String getMemberTier() {
        int lt = getSafeLifetimePoints();
        if (lt >= 5000) return "F-Diamond";
        if (lt >= 1000) return "F-Gold";
        if (lt >= 200) return "F-Silver";
        return "F-New";
    }

    @Transient
    public String getMemberTierLabel() {
        return switch (getMemberTier()) {
            case "F-Diamond" -> "Thành viên Kim Cương (VIP)";
            case "F-Gold" -> "Thành viên Vàng";
            case "F-Silver" -> "Thành viên Bạc";
            default -> "Thành viên Mới";
        };
    }

    @Transient
    public String getNextTierName() {
        return switch (getMemberTier()) {
            case "F-New" -> "F-Silver";
            case "F-Silver" -> "F-Gold";
            case "F-Gold" -> "F-Diamond";
            default -> "Hạng tối đa";
        };
    }

    @Transient
    public int getNextTierTarget() {
        return switch (getMemberTier()) {
            case "F-New" -> 200;
            case "F-Silver" -> 1000;
            case "F-Gold" -> 5000;
            default -> 5000;
        };
    }

    @Transient
    public int getTierProgressPercent() {
        int lt = getSafeLifetimePoints();
        if (lt >= 5000) return 100;
        int target = getNextTierTarget();
        return Math.min(100, Math.round((lt * 100f) / target));
    }

        @Transient
    public boolean isCurrentlyLocked() {
        if (isActive == null || isActive) return false;
        return lockedUntil == null || lockedUntil.isAfter(LocalDateTime.now());
    }

    @PostLoad
    private void fillDefaults() {
        if (isActive == null) isActive = true;
        if (emailVerified == null) emailVerified = false;
        if (phoneVerified == null) phoneVerified = false;
        if (deletionRequested == null) deletionRequested = false;
        if (loyaltyPoints == null) loyaltyPoints = 0;
        if (lifetimePoints == null) lifetimePoints = 0;
        if (checkInStreak == null) checkInStreak = 0;
    }
}
