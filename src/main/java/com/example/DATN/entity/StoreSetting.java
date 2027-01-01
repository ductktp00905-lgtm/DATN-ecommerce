package com.example.DATN.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "store_settings")
public class StoreSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "store_name", nullable = false, columnDefinition = "NVARCHAR(255)")
    private String storeName = "FlareHub Flagship Store — TP. Hồ Chí Minh";

    @Column(name = "address", nullable = false, columnDefinition = "NVARCHAR(500)")
    private String address = "Số 134 Nguyễn Thái Học, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh";

    @Column(name = "phone", columnDefinition = "NVARCHAR(100)")
    private String phone = "1800.2097 - 098.123.4567";

    @Column(name = "email", length = 100)
    private String email = "cskh@flarehub.vn";

    @Column(name = "opening_hours", columnDefinition = "NVARCHAR(200)")
    private String openingHours = "08:00 - 21:30 (Cả Thứ 7, CN & Ngày lễ)";

    @Column(name = "map_embed_url", columnDefinition = "NVARCHAR(MAX)")
    private String mapEmbedUrl = "";

    @Column(name = "auto_assign_orders")
    private Boolean autoAssignOrders = true;

    @Column(name = "auto_reassign_minutes")
    private Integer autoReassignMinutes = 5;

    @Column(name = "auto_process_orders")
    private Boolean autoProcessOrders = true;

    @Column(name = "auto_process_delay_minutes")
    private Integer autoProcessDelayMinutes = 15;

    @Column(name = "site_theme", length = 40)
    private String siteTheme = "default";

    @Column(name = "site_theme_mode", length = 12)
    private String siteThemeMode = "light";

    @Column(name = "site_theme_banner", columnDefinition = "NVARCHAR(300)")
    private String siteThemeBanner = "";

    @Column(name = "custom_primary_color", length = 20)
    private String customPrimaryColor = "#D70018";

    @Column(name = "custom_accent_color", length = 20)
    private String customAccentColor = "#F59E0B";

    @Column(name = "custom_effect", length = 24)
    private String customEffect = "none";

    @Column(name = "theme_version")
    private Long themeVersion = 1L;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    public StoreSetting() {}

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getStoreName() {
        return storeName;
    }

    public void setStoreName(String storeName) {
        this.storeName = storeName;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getOpeningHours() {
        return openingHours;
    }

    public void setOpeningHours(String openingHours) {
        this.openingHours = openingHours;
    }

    public String getMapEmbedUrl() {
        return mapEmbedUrl;
    }

    public void setMapEmbedUrl(String mapEmbedUrl) {
        this.mapEmbedUrl = mapEmbedUrl;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Boolean getAutoAssignOrders() {
        return autoAssignOrders;
    }

    public void setAutoAssignOrders(Boolean autoAssignOrders) {
        this.autoAssignOrders = autoAssignOrders;
    }

    public Integer getAutoReassignMinutes() {
        return autoReassignMinutes;
    }

    public void setAutoReassignMinutes(Integer autoReassignMinutes) {
        this.autoReassignMinutes = autoReassignMinutes;
    }

    public Boolean getAutoProcessOrders() {
        return autoProcessOrders;
    }

    public void setAutoProcessOrders(Boolean autoProcessOrders) {
        this.autoProcessOrders = autoProcessOrders;
    }

    public Integer getAutoProcessDelayMinutes() {
        return autoProcessDelayMinutes;
    }

    public void setAutoProcessDelayMinutes(Integer autoProcessDelayMinutes) {
        this.autoProcessDelayMinutes = autoProcessDelayMinutes;
    }

    public String getSiteTheme() {
        return (siteTheme == null || siteTheme.isBlank()) ? "default" : siteTheme;
    }

    public void setSiteTheme(String siteTheme) {
        this.siteTheme = (siteTheme == null || siteTheme.isBlank()) ? "default" : siteTheme.trim();
    }

    public String getSiteThemeMode() {
        return "dark".equalsIgnoreCase(siteThemeMode) ? "dark" : "light";
    }

    public void setSiteThemeMode(String siteThemeMode) {
        this.siteThemeMode = "dark".equalsIgnoreCase(siteThemeMode) ? "dark" : "light";
    }

    public String getSiteThemeBanner() {
        return siteThemeBanner != null ? siteThemeBanner : "";
    }

    public void setSiteThemeBanner(String siteThemeBanner) {
        this.siteThemeBanner = siteThemeBanner != null ? siteThemeBanner : "";
    }

    public String getCustomPrimaryColor() {
        return (customPrimaryColor == null || customPrimaryColor.isBlank()) ? "#D70018" : customPrimaryColor;
    }

    public void setCustomPrimaryColor(String customPrimaryColor) {
        this.customPrimaryColor = customPrimaryColor;
    }

    public String getCustomAccentColor() {
        return (customAccentColor == null || customAccentColor.isBlank()) ? "#F59E0B" : customAccentColor;
    }

    public void setCustomAccentColor(String customAccentColor) {
        this.customAccentColor = customAccentColor;
    }

    public String getCustomEffect() {
        return (customEffect == null || customEffect.isBlank()) ? "none" : customEffect;
    }

    public void setCustomEffect(String customEffect) {
        this.customEffect = customEffect;
    }

    public Long getThemeVersion() {
        return themeVersion != null ? themeVersion : 1L;
    }

    public void setThemeVersion(Long themeVersion) {
        this.themeVersion = themeVersion;
    }
}
