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

    /* ===== CẤU HÌNH CỔNG GỬI MÃ OTP THẬT (EMAIL SMTP / SMS / WHATSAPP / OAUTH2) ===== */
    @Column(name = "smtp_host", length = 120)
    private String smtpHost = "smtp.gmail.com";

    @Column(name = "smtp_port")
    private Integer smtpPort = 587;

    @Column(name = "smtp_username", length = 150)
    private String smtpUsername = "";

    @Column(name = "smtp_password", length = 255)
    private String smtpPassword = "";

    @Column(name = "smtp_from_name", columnDefinition = "NVARCHAR(120)")
    private String smtpFromName = "FlareHub Security";

    @Column(name = "sms_provider", length = 30)
    private String smsProvider = "NONE";

    @Column(name = "sms_api_key", length = 200)
    private String smsApiKey = "";

    @Column(name = "sms_api_secret", length = 200)
    private String smsApiSecret = "";

    @Column(name = "sms_sender", length = 80)
    private String smsSender = "";

    @Column(name = "sms_webhook_url", length = 500)
    private String smsWebhookUrl = "";

    @Column(name = "google_client_id", length = 255)
    private String googleClientId = "";

    @Column(name = "google_client_secret", length = 255)
    private String googleClientSecret = "";

    @Column(name = "facebook_client_id", length = 255)
    private String facebookClientId = "";

    @Column(name = "facebook_client_secret", length = 255)
    private String facebookClientSecret = "";

    @Column(name = "facebook_page_access_token", length = 600)
    private String facebookPageAccessToken = "";

    @Column(name = "facebook_otp_webhook_url", length = 500)
    private String facebookOtpWebhookUrl = "";

    /* ===== CỔNG OTP TRỰC TIẾP WHATSAPP (META CLOUD API) ===== */
    @Column(name = "whatsapp_phone_number_id", length = 120)
    private String whatsappPhoneNumberId = "";

    @Column(name = "whatsapp_access_token", length = 600)
    private String whatsappAccessToken = "";

    @Column(name = "whatsapp_template_name", length = 120)
    private String whatsappTemplateName = "";

    /* ===== CỔNG ZALO OAUTH2 & ZALO ZNS OA ===== */
    @Column(name = "zalo_app_id", length = 150)
    private String zaloAppId = "";

    @Column(name = "zalo_app_secret", length = 255)
    private String zaloAppSecret = "";

    @Column(name = "zalo_oa_access_token", length = 600)
    private String zaloOaAccessToken = "";

    @Column(name = "zalo_zns_template_id", length = 120)
    private String zaloZnsTemplateId = "";

    @Column(name = "zalo_webhook_url", length = 500)
    private String zaloWebhookUrl = "";

    /* ===== CỔNG TIKTOK LOGIN KIT OAUTH2 & WEBHOOK ===== */
    @Column(name = "tiktok_client_key", length = 200)
    private String tiktokClientKey = "";

    @Column(name = "tiktok_client_secret", length = 255)
    private String tiktokClientSecret = "";

    @Column(name = "tiktok_otp_webhook_url", length = 500)
    private String tiktokOtpWebhookUrl = "";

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

    public String getSmtpHost() { return smtpHost != null ? smtpHost : "smtp.gmail.com"; }
    public void setSmtpHost(String smtpHost) { this.smtpHost = smtpHost; }

    public Integer getSmtpPort() { return smtpPort != null ? smtpPort : 587; }
    public void setSmtpPort(Integer smtpPort) { this.smtpPort = smtpPort; }

    public String getSmtpUsername() { return smtpUsername != null ? smtpUsername : ""; }
    public void setSmtpUsername(String smtpUsername) { this.smtpUsername = smtpUsername; }

    public String getSmtpPassword() { return smtpPassword != null ? smtpPassword : ""; }
    public void setSmtpPassword(String smtpPassword) { this.smtpPassword = smtpPassword; }

    public String getSmtpFromName() { return (smtpFromName == null || smtpFromName.isBlank()) ? "FlareHub Security" : smtpFromName; }
    public void setSmtpFromName(String smtpFromName) { this.smtpFromName = smtpFromName; }

    public String getSmsProvider() { return (smsProvider == null || smsProvider.isBlank()) ? "NONE" : smsProvider; }
    public void setSmsProvider(String smsProvider) { this.smsProvider = smsProvider; }

    public String getSmsApiKey() { return smsApiKey != null ? smsApiKey : ""; }
    public void setSmsApiKey(String smsApiKey) { this.smsApiKey = smsApiKey; }

    public String getSmsApiSecret() { return smsApiSecret != null ? smsApiSecret : ""; }
    public void setSmsApiSecret(String smsApiSecret) { this.smsApiSecret = smsApiSecret; }

    public String getSmsSender() { return smsSender != null ? smsSender : ""; }
    public void setSmsSender(String smsSender) { this.smsSender = smsSender; }

    public String getSmsWebhookUrl() { return smsWebhookUrl != null ? smsWebhookUrl : ""; }
    public void setSmsWebhookUrl(String smsWebhookUrl) { this.smsWebhookUrl = smsWebhookUrl; }

    public String getGoogleClientId() { return googleClientId != null ? googleClientId : ""; }
    public void setGoogleClientId(String googleClientId) { this.googleClientId = googleClientId; }

    public String getGoogleClientSecret() { return googleClientSecret != null ? googleClientSecret : ""; }
    public void setGoogleClientSecret(String googleClientSecret) { this.googleClientSecret = googleClientSecret; }

    public String getFacebookClientId() { return facebookClientId != null ? facebookClientId : ""; }
    public void setFacebookClientId(String facebookClientId) { this.facebookClientId = facebookClientId; }

    public String getFacebookClientSecret() { return facebookClientSecret != null ? facebookClientSecret : ""; }
    public void setFacebookClientSecret(String facebookClientSecret) { this.facebookClientSecret = facebookClientSecret; }

    public String getFacebookPageAccessToken() { return facebookPageAccessToken != null ? facebookPageAccessToken : ""; }
    public void setFacebookPageAccessToken(String facebookPageAccessToken) { this.facebookPageAccessToken = facebookPageAccessToken; }

    public String getFacebookOtpWebhookUrl() { return facebookOtpWebhookUrl != null ? facebookOtpWebhookUrl : ""; }
    public void setFacebookOtpWebhookUrl(String facebookOtpWebhookUrl) { this.facebookOtpWebhookUrl = facebookOtpWebhookUrl; }

    public String getWhatsappPhoneNumberId() { return whatsappPhoneNumberId != null ? whatsappPhoneNumberId : ""; }
    public void setWhatsappPhoneNumberId(String whatsappPhoneNumberId) { this.whatsappPhoneNumberId = whatsappPhoneNumberId; }

    public String getWhatsappAccessToken() { return whatsappAccessToken != null ? whatsappAccessToken : ""; }
    public void setWhatsappAccessToken(String whatsappAccessToken) { this.whatsappAccessToken = whatsappAccessToken; }

    public String getWhatsappTemplateName() { return whatsappTemplateName != null ? whatsappTemplateName : ""; }
    public void setWhatsappTemplateName(String whatsappTemplateName) { this.whatsappTemplateName = whatsappTemplateName; }

    public String getZaloAppId() { return zaloAppId != null ? zaloAppId : ""; }
    public void setZaloAppId(String zaloAppId) { this.zaloAppId = zaloAppId; }

    public String getZaloAppSecret() { return zaloAppSecret != null ? zaloAppSecret : ""; }
    public void setZaloAppSecret(String zaloAppSecret) { this.zaloAppSecret = zaloAppSecret; }

    public String getZaloOaAccessToken() { return zaloOaAccessToken != null ? zaloOaAccessToken : ""; }
    public void setZaloOaAccessToken(String zaloOaAccessToken) { this.zaloOaAccessToken = zaloOaAccessToken; }

    public String getZaloZnsTemplateId() { return zaloZnsTemplateId != null ? zaloZnsTemplateId : ""; }
    public void setZaloZnsTemplateId(String zaloZnsTemplateId) { this.zaloZnsTemplateId = zaloZnsTemplateId; }

    public String getZaloWebhookUrl() { return zaloWebhookUrl != null ? zaloWebhookUrl : ""; }
    public void setZaloWebhookUrl(String zaloWebhookUrl) { this.zaloWebhookUrl = zaloWebhookUrl; }

    public String getTiktokClientKey() { return tiktokClientKey != null ? tiktokClientKey : ""; }
    public void setTiktokClientKey(String tiktokClientKey) { this.tiktokClientKey = tiktokClientKey; }

    public String getTiktokClientSecret() { return tiktokClientSecret != null ? tiktokClientSecret : ""; }
    public void setTiktokClientSecret(String tiktokClientSecret) { this.tiktokClientSecret = tiktokClientSecret; }

    public String getTiktokOtpWebhookUrl() { return tiktokOtpWebhookUrl != null ? tiktokOtpWebhookUrl : ""; }
    public void setTiktokOtpWebhookUrl(String tiktokOtpWebhookUrl) { this.tiktokOtpWebhookUrl = tiktokOtpWebhookUrl; }
}
