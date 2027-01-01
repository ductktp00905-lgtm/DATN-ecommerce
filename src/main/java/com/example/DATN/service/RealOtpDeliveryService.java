package com.example.DATN.service;

import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.StoreSettingRepository;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Dịch vụ gửi mã OTP THẬT ĐÚNG NỀN TẢNG & OAuth2 Chính thức ("Tiếp tục dưới tên..."):
 *  - Google / Email: SMTP thật (Gmail / Outlook / Yahoo / Custom) + Google OAuth2 v2.
 *  - WhatsApp: Meta WhatsApp Cloud API v19.0 hoặc Twilio WhatsApp Business (trực tiếp vào app WhatsApp).
 *  - Zalo: Zalo ZNS Official API (business.openapi.zalo.me) / Zalo Webhook + Zalo Login OAuth2 v4 (PKCE).
 *  - Facebook: Facebook Messenger Send API (Meta Graph v19.0) / Webhook + Facebook Login OAuth2 v19.0.
 *  - TikTok: TikTok Login Kit OAuth2 v2 (PKCE) + TikTok Notification Webhook / SMS tới SĐT đăng ký TikTok.
 *
 * NGUYÊN TẮC BẢO MẬT:
 *  1) Tuyệt đối KHÔNG trả mã OTP ra giao diện web hay JSON trình duyệt!
 *  2) Đăng nhập bằng nền tảng nào -> gửi đúng về nền tảng đó, KHÔNG âm thầm đẩy sang Gmail!
 */
@Service
public class RealOtpDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(RealOtpDeliveryService.class);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");
    private static final SecureRandom PKCE_RANDOM = new SecureRandom();

    @Autowired(required = false)
    private StoreSettingRepository storeSettingRepository;

    @Value("${app.otp.mail.host:smtp.gmail.com}")
    private String propSmtpHost = "smtp.gmail.com";

    @Value("${app.otp.mail.port:587}")
    private int propSmtpPort = 587;

    @Value("${app.otp.mail.username:}")
    private String propSmtpUsername = "";

    @Value("${app.otp.mail.password:}")
    private String propSmtpPassword = "";

    @Value("${app.otp.mail.from-name:FlareHub Security}")
    private String propSmtpFromName = "FlareHub Security";

    @Value("${app.otp.sms.provider:NONE}")
    private String propSmsProvider = "NONE";

    @Value("${app.otp.sms.api-key:}")
    private String propSmsApiKey = "";

    @Value("${app.otp.sms.api-secret:}")
    private String propSmsApiSecret = "";

    @Value("${app.otp.sms.sender:}")
    private String propSmsSender = "";

    @Value("${app.otp.sms.webhook-url:}")
    private String propSmsWebhookUrl = "";

    // OAuth2 chính thức (Google / Facebook / TikTok / Zalo)
    @Value("${app.oauth.google.client-id:}")
    private String propGoogleClientId = "";

    @Value("${app.oauth.google.client-secret:}")
    private String propGoogleClientSecret = "";

    @Value("${app.oauth.facebook.client-id:}")
    private String propFacebookClientId = "";

    @Value("${app.oauth.facebook.client-secret:}")
    private String propFacebookClientSecret = "";

    @Value("${app.oauth.tiktok.client-key:}")
    private String propTiktokClientKey = "";

    @Value("${app.oauth.tiktok.client-secret:}")
    private String propTiktokClientSecret = "";

    @Value("${app.oauth.zalo.app-id:}")
    private String propZaloAppId = "";

    @Value("${app.oauth.zalo.app-secret:}")
    private String propZaloAppSecret = "";

    // Cổng OTP trực tiếp từng nền tảng (WhatsApp Cloud API / Zalo ZNS / Facebook Messenger / TikTok Webhook)
    @Value("${app.otp.whatsapp.phone-number-id:}")
    private String propWhatsappPhoneNumberId = "";

    @Value("${app.otp.whatsapp.access-token:}")
    private String propWhatsappAccessToken = "";

    @Value("${app.otp.whatsapp.template-name:}")
    private String propWhatsappTemplateName = "";

    @Value("${app.otp.zalo.oa-access-token:}")
    private String propZaloOaAccessToken = "";

    @Value("${app.otp.zalo.zns-template-id:}")
    private String propZaloZnsTemplateId = "";

    @Value("${app.otp.zalo.webhook-url:}")
    private String propZaloWebhookUrl = "";

    @Value("${app.otp.facebook.page-access-token:}")
    private String propFacebookPageAccessToken = "";

    @Value("${app.otp.facebook.webhook-url:}")
    private String propFacebookOtpWebhookUrl = "";

    @Value("${app.otp.tiktok.webhook-url:}")
    private String propTiktokOtpWebhookUrl = "";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .build();

    @FunctionalInterface
    public interface MailTransport {
        void send(SmtpConfig cfg, String toEmail, String subject, String htmlBody) throws Exception;
    }

    @FunctionalInterface
    public interface SmsTransport {
        void send(SmsConfig cfg, String toPhone, String messageText) throws Exception;
    }

    @FunctionalInterface
    public interface PlatformTransport {
        void send(String platform, String target, String otpCode, String messageText) throws Exception;
    }

    @FunctionalInterface
    public interface OAuthProfileExchanger {
        VerifiedOAuthProfile exchange(String provider, String code, String redirectUri, String codeVerifier);
    }

    public record VerifiedOAuthProfile(String provider, String providerUserId, String email, String fullName) {}

    public record SmtpConfig(String host, int port, String username, String password, String fromName) {
        public boolean isReady() {
            return host != null && !host.isBlank()
                    && username != null && !username.isBlank()
                    && password != null && !password.isBlank();
        }
    }

    public record SmsConfig(String provider, String apiKey, String apiSecret, String sender, String webhookUrl) {
        public boolean isReady() {
            if (provider == null || provider.isBlank() || "NONE".equalsIgnoreCase(provider)) return false;
            if ("WEBHOOK".equalsIgnoreCase(provider)) {
                return webhookUrl != null && !webhookUrl.isBlank();
            }
            return apiKey != null && !apiKey.isBlank();
        }
    }

    public record WhatsAppConfig(String phoneNumberId, String accessToken, String templateName) {
        public boolean isMetaCloudReady() {
            return phoneNumberId != null && !phoneNumberId.isBlank()
                    && accessToken != null && !accessToken.isBlank();
        }
    }

    public record ZaloZnsConfig(String oaAccessToken, String templateId, String webhookUrl) {
        public boolean isOfficialZnsReady() {
            return oaAccessToken != null && !oaAccessToken.isBlank()
                    && templateId != null && !templateId.isBlank();
        }
        public boolean isWebhookReady() {
            return webhookUrl != null && !webhookUrl.isBlank();
        }
        public boolean isReady() {
            return isOfficialZnsReady() || isWebhookReady();
        }
    }

    public record FacebookMessengerConfig(String pageAccessToken, String webhookUrl) {
        public boolean isGraphReady() {
            return pageAccessToken != null && !pageAccessToken.isBlank();
        }
        public boolean isWebhookReady() {
            return webhookUrl != null && !webhookUrl.isBlank();
        }
        public boolean isReady() {
            return isGraphReady() || isWebhookReady();
        }
    }

    public record DeliveryResult(boolean delivered, String channel, String errorMessage) {
        public static DeliveryResult ok(String channel) {
            return new DeliveryResult(true, channel, null);
        }
        public static DeliveryResult fail(String channel, String errorMessage) {
            return new DeliveryResult(false, channel, errorMessage);
        }
    }

    private MailTransport mailTransport = this::sendViaSmtp;
    private SmsTransport smsTransport = this::sendViaSmsGateway;
    private PlatformTransport platformTransport = null;
    private OAuthProfileExchanger oauthExchanger = null;

    public void setMailTransport(MailTransport transport) {
        this.mailTransport = transport != null ? transport : this::sendViaSmtp;
    }

    public void setSmsTransport(SmsTransport transport) {
        this.smsTransport = transport != null ? transport : this::sendViaSmsGateway;
    }

    public void setPlatformTransport(PlatformTransport transport) {
        this.platformTransport = transport;
    }

    public void setOAuthProfileExchanger(OAuthProfileExchanger exchanger) {
        this.oauthExchanger = exchanger;
    }

    /* =========================================================================
       GIẢI MÃ CẤU HÌNH TỪ DB (ADMIN STORE SETTINGS) HOẶC APPLICATION.PROPERTIES
       ========================================================================= */

    public SmtpConfig resolveSmtpConfig() {
        StoreSetting s = loadSetting();
        String host = firstNonBlank(s != null ? s.getSmtpHost() : null, propSmtpHost, "smtp.gmail.com");
        int port = (s != null && s.getSmtpPort() != null && s.getSmtpPort() > 0) ? s.getSmtpPort() : propSmtpPort;
        String user = firstNonBlank(s != null ? s.getSmtpUsername() : null, propSmtpUsername, "");
        String pass = firstNonBlank(s != null ? s.getSmtpPassword() : null, propSmtpPassword, "");
        String fromName = firstNonBlank(s != null ? s.getSmtpFromName() : null, propSmtpFromName, "FlareHub Security");
        return new SmtpConfig(host, port, user, pass, fromName);
    }

    public SmsConfig resolveSmsConfig() {
        StoreSetting s = loadSetting();
        String prov = firstNonBlank(
                (s != null && !"NONE".equalsIgnoreCase(s.getSmsProvider())) ? s.getSmsProvider() : null,
                propSmsProvider,
                "NONE"
        ).toUpperCase(Locale.ROOT);
        String key = firstNonBlank(s != null ? s.getSmsApiKey() : null, propSmsApiKey, "");
        String secret = firstNonBlank(s != null ? s.getSmsApiSecret() : null, propSmsApiSecret, "");
        String sender = firstNonBlank(s != null ? s.getSmsSender() : null, propSmsSender, "");
        String webhook = firstNonBlank(s != null ? s.getSmsWebhookUrl() : null, propSmsWebhookUrl, "");
        return new SmsConfig(prov, key, secret, sender, webhook);
    }

    public WhatsAppConfig resolveWhatsAppConfig() {
        StoreSetting s = loadSetting();
        return new WhatsAppConfig(
                firstNonBlank(s != null ? s.getWhatsappPhoneNumberId() : null, propWhatsappPhoneNumberId, ""),
                firstNonBlank(s != null ? s.getWhatsappAccessToken() : null, propWhatsappAccessToken, ""),
                firstNonBlank(s != null ? s.getWhatsappTemplateName() : null, propWhatsappTemplateName, "")
        );
    }

    public ZaloZnsConfig resolveZaloZnsConfig() {
        StoreSetting s = loadSetting();
        return new ZaloZnsConfig(
                firstNonBlank(s != null ? s.getZaloOaAccessToken() : null, propZaloOaAccessToken, ""),
                firstNonBlank(s != null ? s.getZaloZnsTemplateId() : null, propZaloZnsTemplateId, ""),
                firstNonBlank(s != null ? s.getZaloWebhookUrl() : null, propZaloWebhookUrl, "")
        );
    }

    public FacebookMessengerConfig resolveFacebookMessengerConfig() {
        StoreSetting s = loadSetting();
        return new FacebookMessengerConfig(
                firstNonBlank(s != null ? s.getFacebookPageAccessToken() : null, propFacebookPageAccessToken, ""),
                firstNonBlank(s != null ? s.getFacebookOtpWebhookUrl() : null, propFacebookOtpWebhookUrl, "")
        );
    }

    public String resolveTikTokWebhookUrl() {
        StoreSetting s = loadSetting();
        return firstNonBlank(s != null ? s.getTiktokOtpWebhookUrl() : null, propTiktokOtpWebhookUrl, "");
    }

    public boolean isEmailSmtpConfigured() { return resolveSmtpConfig().isReady(); }
    public boolean isSmsGatewayConfigured() { return resolveSmsConfig().isReady(); }

    public boolean isWhatsAppOtpConfigured() {
        WhatsAppConfig wa = resolveWhatsAppConfig();
        if (wa.isMetaCloudReady()) return true;
        SmsConfig sms = resolveSmsConfig();
        return sms.isReady() && "TWILIO_WHATSAPP".equalsIgnoreCase(sms.provider());
    }

    public boolean isZaloOtpConfigured() {
        return resolveZaloZnsConfig().isReady();
    }

    public boolean isFacebookMessengerConfigured() {
        return resolveFacebookMessengerConfig().isReady();
    }

    public boolean isTikTokOtpConfigured() {
        return !resolveTikTokWebhookUrl().isBlank() || isSmsGatewayConfigured();
    }

    public boolean isGoogleOAuthConfigured() {
        StoreSetting s = loadSetting();
        String cid = firstNonBlank(s != null ? s.getGoogleClientId() : null, propGoogleClientId, "");
        String csec = firstNonBlank(s != null ? s.getGoogleClientSecret() : null, propGoogleClientSecret, "");
        return !cid.isBlank() && !csec.isBlank();
    }

    public boolean isFacebookOAuthConfigured() {
        StoreSetting s = loadSetting();
        String cid = firstNonBlank(s != null ? s.getFacebookClientId() : null, propFacebookClientId, "");
        String csec = firstNonBlank(s != null ? s.getFacebookClientSecret() : null, propFacebookClientSecret, "");
        return !cid.isBlank() && !csec.isBlank();
    }

    public boolean isTikTokOAuthConfigured() {
        StoreSetting s = loadSetting();
        String key = firstNonBlank(s != null ? s.getTiktokClientKey() : null, propTiktokClientKey, "");
        String sec = firstNonBlank(s != null ? s.getTiktokClientSecret() : null, propTiktokClientSecret, "");
        return !key.isBlank() && !sec.isBlank();
    }

    public boolean isZaloOAuthConfigured() {
        StoreSetting s = loadSetting();
        String appId = firstNonBlank(s != null ? s.getZaloAppId() : null, propZaloAppId, "");
        String secret = firstNonBlank(s != null ? s.getZaloAppSecret() : null, propZaloAppSecret, "");
        return !appId.isBlank() && !secret.isBlank();
    }

    /* =========================================================================
       OAUTH2 CHÍNH THỨC ("TIẾP TỤC DƯỚI TÊN..." / "CHỌN TÀI KHOẢN...")
       ========================================================================= */

    public String generatePkceVerifier() {
        byte[] bytes = new byte[32];
        PKCE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String pkceS256Challenge(String verifier) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception e) {
            return verifier;
        }
    }

    public String buildGoogleOAuthAuthorizeUrl(String redirectUri, String state) {
        StoreSetting s = loadSetting();
        String cid = firstNonBlank(s != null ? s.getGoogleClientId() : null, propGoogleClientId, "");
        if (cid.isBlank()) return null;
        return "https://accounts.google.com/o/oauth2/v2/auth"
                + "?client_id=" + enc(cid)
                + "&redirect_uri=" + enc(redirectUri)
                + "&response_type=code"
                + "&scope=" + enc("openid email profile")
                + "&access_type=online"
                + "&prompt=select_account"
                + "&state=" + enc(state);
    }

    public String buildFacebookOAuthAuthorizeUrl(String redirectUri, String state) {
        StoreSetting s = loadSetting();
        String cid = firstNonBlank(s != null ? s.getFacebookClientId() : null, propFacebookClientId, "");
        if (cid.isBlank()) return null;
        return "https://www.facebook.com/v19.0/dialog/oauth"
                + "?client_id=" + enc(cid)
                + "&redirect_uri=" + enc(redirectUri)
                + "&response_type=code"
                + "&scope=" + enc("email,public_profile")
                + "&state=" + enc(state);
    }

    public String buildTikTokOAuthAuthorizeUrl(String redirectUri, String state, String codeChallenge) {
        StoreSetting s = loadSetting();
        String clientKey = firstNonBlank(s != null ? s.getTiktokClientKey() : null, propTiktokClientKey, "");
        if (clientKey.isBlank()) return null;
        return "https://www.tiktok.com/v2/auth/authorize/"
                + "?client_key=" + enc(clientKey)
                + "&scope=" + enc("user.info.basic")
                + "&response_type=code"
                + "&redirect_uri=" + enc(redirectUri)
                + "&state=" + enc(state)
                + (codeChallenge != null && !codeChallenge.isBlank()
                ? "&code_challenge=" + enc(codeChallenge) + "&code_challenge_method=S256" : "");
    }

    public String buildZaloOAuthAuthorizeUrl(String redirectUri, String state, String codeChallenge) {
        StoreSetting s = loadSetting();
        String appId = firstNonBlank(s != null ? s.getZaloAppId() : null, propZaloAppId, "");
        if (appId.isBlank()) return null;
        return "https://oauth.zaloapp.com/v4/permission"
                + "?app_id=" + enc(appId)
                + "&redirect_uri=" + enc(redirectUri)
                + "&state=" + enc(state)
                + (codeChallenge != null && !codeChallenge.isBlank()
                ? "&code_challenge=" + enc(codeChallenge) : "");
    }

    public VerifiedOAuthProfile exchangeOAuthCodeForProfile(String provider, String code, String redirectUri, String codeVerifier) {
        String prov = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "";
        if (oauthExchanger != null) {
            return oauthExchanger.exchange(prov, code, redirectUri, codeVerifier);
        }
        return switch (prov) {
            case "GOOGLE" -> exchangeGoogleCodeForProfile(code, redirectUri);
            case "FACEBOOK" -> exchangeFacebookCodeForProfile(code, redirectUri);
            case "TIKTOK" -> exchangeTikTokCodeForProfile(code, redirectUri, codeVerifier);
            case "ZALO" -> exchangeZaloCodeForProfile(code, codeVerifier);
            default -> null;
        };
    }

    /** Trao đổi OAuth2 Authorization Code thật từ Google lấy hồ sơ thật (sub, email, name). */
    public VerifiedOAuthProfile exchangeGoogleCodeForProfile(String code, String redirectUri) {
        StoreSetting s = loadSetting();
        String cid = firstNonBlank(s != null ? s.getGoogleClientId() : null, propGoogleClientId, "");
        String csec = firstNonBlank(s != null ? s.getGoogleClientSecret() : null, propGoogleClientSecret, "");
        if (cid.isBlank() || csec.isBlank() || code == null || code.isBlank()) return null;
        try {
            String form = "code=" + enc(code)
                    + "&client_id=" + enc(cid)
                    + "&client_secret=" + enc(csec)
                    + "&redirect_uri=" + enc(redirectUri)
                    + "&grant_type=authorization_code";
            HttpRequest tokenReq = HttpRequest.newBuilder()
                    .uri(URI.create("https://oauth2.googleapis.com/token"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> tokenResp = httpClient.send(tokenReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (tokenResp.statusCode() != 200) return null;
            String accessToken = extractJsonStringField(tokenResp.body(), "access_token");
            if (accessToken == null || accessToken.isBlank()) return null;

            HttpRequest userReq = HttpRequest.newBuilder()
                    .uri(URI.create("https://www.googleapis.com/oauth2/v3/userinfo"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + accessToken)
                    .GET()
                    .build();
            HttpResponse<String> userResp = httpClient.send(userReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (userResp.statusCode() != 200) return null;
            String sub = extractJsonStringField(userResp.body(), "sub");
            String email = extractJsonStringField(userResp.body(), "email");
            String name = extractJsonStringField(userResp.body(), "name");
            if ((sub == null || sub.isBlank()) && (email == null || email.isBlank())) return null;
            return new VerifiedOAuthProfile("GOOGLE", sub != null ? sub : email, email, name);
        } catch (Exception e) {
            log.warn("Google OAuth2 code exchange failed: {}", e.getMessage());
            return null;
        }
    }

    public String exchangeGoogleCodeForVerifiedEmail(String code, String redirectUri) {
        VerifiedOAuthProfile p = exchangeGoogleCodeForProfile(code, redirectUri);
        return p != null ? p.email() : null;
    }

    /** Trao đổi OAuth2 Authorization Code thật từ Facebook lấy hồ sơ thật (id, name, email). */
    public VerifiedOAuthProfile exchangeFacebookCodeForProfile(String code, String redirectUri) {
        StoreSetting s = loadSetting();
        String cid = firstNonBlank(s != null ? s.getFacebookClientId() : null, propFacebookClientId, "");
        String csec = firstNonBlank(s != null ? s.getFacebookClientSecret() : null, propFacebookClientSecret, "");
        if (cid.isBlank() || csec.isBlank() || code == null || code.isBlank()) return null;
        try {
            String tokenUrl = "https://graph.facebook.com/v19.0/oauth/access_token"
                    + "?client_id=" + enc(cid)
                    + "&redirect_uri=" + enc(redirectUri)
                    + "&client_secret=" + enc(csec)
                    + "&code=" + enc(code);
            HttpRequest tokenReq = HttpRequest.newBuilder()
                    .uri(URI.create(tokenUrl))
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            HttpResponse<String> tokenResp = httpClient.send(tokenReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (tokenResp.statusCode() != 200) return null;
            String accessToken = extractJsonStringField(tokenResp.body(), "access_token");
            if (accessToken == null || accessToken.isBlank()) return null;

            String meUrl = "https://graph.facebook.com/me?fields=id,name,email&access_token=" + enc(accessToken);
            HttpRequest meReq = HttpRequest.newBuilder()
                    .uri(URI.create(meUrl))
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            HttpResponse<String> meResp = httpClient.send(meReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (meResp.statusCode() != 200) return null;
            String fbId = extractJsonStringField(meResp.body(), "id");
            String name = extractJsonStringField(meResp.body(), "name");
            String email = extractJsonStringField(meResp.body(), "email");
            if (fbId == null || fbId.isBlank()) return null;
            return new VerifiedOAuthProfile("FACEBOOK", fbId, email, name);
        } catch (Exception e) {
            log.warn("Facebook OAuth2 code exchange failed: {}", e.getMessage());
            return null;
        }
    }

    public String exchangeFacebookCodeForVerifiedEmail(String code, String redirectUri) {
        VerifiedOAuthProfile p = exchangeFacebookCodeForProfile(code, redirectUri);
        return p != null ? p.email() : null;
    }

    /** Trao đổi OAuth2 Authorization Code thật từ TikTok Login Kit v2 lấy hồ sơ TikTok thật. */
    public VerifiedOAuthProfile exchangeTikTokCodeForProfile(String code, String redirectUri, String codeVerifier) {
        StoreSetting s = loadSetting();
        String clientKey = firstNonBlank(s != null ? s.getTiktokClientKey() : null, propTiktokClientKey, "");
        String clientSecret = firstNonBlank(s != null ? s.getTiktokClientSecret() : null, propTiktokClientSecret, "");
        if (clientKey.isBlank() || clientSecret.isBlank() || code == null || code.isBlank()) return null;
        try {
            String form = "client_key=" + enc(clientKey)
                    + "&client_secret=" + enc(clientSecret)
                    + "&code=" + enc(code)
                    + "&grant_type=authorization_code"
                    + "&redirect_uri=" + enc(redirectUri)
                    + (codeVerifier != null && !codeVerifier.isBlank() ? "&code_verifier=" + enc(codeVerifier) : "");
            HttpRequest tokenReq = HttpRequest.newBuilder()
                    .uri(URI.create("https://open.tiktokapis.com/v2/oauth/token/"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> tokenResp = httpClient.send(tokenReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (tokenResp.statusCode() != 200) return null;
            String accessToken = extractJsonStringField(tokenResp.body(), "access_token");
            String openId = extractJsonStringField(tokenResp.body(), "open_id");
            if (accessToken == null || accessToken.isBlank()) return null;

            HttpRequest userReq = HttpRequest.newBuilder()
                    .uri(URI.create("https://open.tiktokapis.com/v2/user/info/?fields=open_id,display_name,username"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + accessToken)
                    .GET()
                    .build();
            HttpResponse<String> userResp = httpClient.send(userReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            String displayName = (userResp.statusCode() == 200)
                    ? firstNonBlank(extractJsonStringField(userResp.body(), "display_name"),
                    extractJsonStringField(userResp.body(), "username"), "Người dùng TikTok")
                    : "Người dùng TikTok";
            if (openId == null || openId.isBlank()) {
                openId = extractJsonStringField(userResp.body(), "open_id");
            }
            if (openId == null || openId.isBlank()) return null;
            return new VerifiedOAuthProfile("TIKTOK", openId, null, displayName);
        } catch (Exception e) {
            log.warn("TikTok OAuth2 code exchange failed: {}", e.getMessage());
            return null;
        }
    }

    /** Trao đổi OAuth2 Authorization Code thật từ Zalo Login v4 lấy hồ sơ Zalo thật. */
    public VerifiedOAuthProfile exchangeZaloCodeForProfile(String code, String codeVerifier) {
        StoreSetting s = loadSetting();
        String appId = firstNonBlank(s != null ? s.getZaloAppId() : null, propZaloAppId, "");
        String appSecret = firstNonBlank(s != null ? s.getZaloAppSecret() : null, propZaloAppSecret, "");
        if (appId.isBlank() || appSecret.isBlank() || code == null || code.isBlank()) return null;
        try {
            String form = "code=" + enc(code)
                    + "&app_id=" + enc(appId)
                    + "&grant_type=authorization_code"
                    + (codeVerifier != null && !codeVerifier.isBlank() ? "&code_verifier=" + enc(codeVerifier) : "");
            HttpRequest tokenReq = HttpRequest.newBuilder()
                    .uri(URI.create("https://oauth.zaloapp.com/v4/access_token"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header("secret_key", appSecret)
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> tokenResp = httpClient.send(tokenReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (tokenResp.statusCode() != 200) return null;
            String accessToken = extractJsonStringField(tokenResp.body(), "access_token");
            if (accessToken == null || accessToken.isBlank()) return null;

            HttpRequest meReq = HttpRequest.newBuilder()
                    .uri(URI.create("https://graph.zalo.me/v2.0/me?fields=id,name"))
                    .timeout(Duration.ofSeconds(8))
                    .header("access_token", accessToken)
                    .GET()
                    .build();
            HttpResponse<String> meResp = httpClient.send(meReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (meResp.statusCode() != 200) return null;
            String zaloId = extractJsonStringField(meResp.body(), "id");
            String name = extractJsonStringField(meResp.body(), "name");
            if (zaloId == null || zaloId.isBlank()) return null;
            return new VerifiedOAuthProfile("ZALO", zaloId, null, name != null && !name.isBlank() ? name : "Người dùng Zalo");
        } catch (Exception e) {
            log.warn("Zalo OAuth2 code exchange failed: {}", e.getMessage());
            return null;
        }
    }

    /* =========================================================================
       GỬI MÃ OTP THẬT ĐÚNG TỪNG NỀN TẢNG (KHÔNG BAO GIỜ ÂM THẦM ĐẨY SANG GMAIL!)
       ========================================================================= */

    /**
     * 1) EMAIL / GOOGLE: Gửi mã OTP 6 chữ số THẬT về hộp thư Email (Gmail / Outlook / Yahoo / Custom SMTP).
     */
    public DeliveryResult sendEmailOtp(String toEmail, String displayName, String otpCode, String platformLabel, String clientIp) {
        SmtpConfig cfg = resolveSmtpConfig();
        if (!cfg.isReady()) {
            return DeliveryResult.fail("EMAIL",
                    "Cổng gửi mã xác thực qua Email/Gmail của cửa hàng chưa được kích hoạt. "
                            + "Quản trị viên cần cấu hình Gmail SMTP tại Quản trị → Cửa hàng & Cổng OTP.");
        }
        if (toEmail == null || toEmail.isBlank() || toEmail.endsWith(".local")) {
            return DeliveryResult.fail("EMAIL", "Tài khoản này chưa có địa chỉ Email thật hợp lệ để nhận mã OTP.");
        }

        String subject = "[FlareHub Security] Mã xác thực (" + platformLabel + "): " + otpCode;
        String html = buildSecurityEmailHtml(displayName, otpCode, platformLabel, clientIp);
        try {
            mailTransport.send(cfg, toEmail.trim(), subject, html);
            log.info("[OTP-MAIL] Đã gửi Email OTP thật tới {}", maskEmail(toEmail));
            return DeliveryResult.ok("EMAIL");
        } catch (Exception ex) {
            log.error("[OTP-MAIL] Gửi Email SMTP thất bại tới {}: {}", maskEmail(toEmail), ex.getMessage());
            return DeliveryResult.fail("EMAIL",
                    "Không thể gửi Email OTP qua máy chủ SMTP (" + cfg.host() + "). "
                            + "Vui lòng kiểm tra lại Gmail & Mật khẩu ứng dụng (App Password 16 ký tự). Chi tiết: " + safeMsg(ex));
        }
    }

    /**
     * 2) SMS ĐA DỤNG (dùng cho Đăng ký mới bằng SĐT hoặc SMS xác thực).
     */
    public DeliveryResult sendSmsOtp(String toPhone, String otpCode, String platformLabel) {
        SmsConfig cfg = resolveSmsConfig();
        if (!cfg.isReady()) {
            return DeliveryResult.fail("SMS",
                    "Tổng đài gửi tin nhắn SMS của cửa hàng chưa được kích hoạt. "
                            + "Quản trị viên có thể bật Twilio SMS / eSMS / SpeedSMS tại Quản trị → Cửa hàng & Cổng OTP.");
        }
        if (toPhone == null || toPhone.isBlank()) {
            return DeliveryResult.fail("SMS", "Tài khoản này chưa đăng ký số điện thoại thật để nhận tin nhắn SMS OTP.");
        }

        String text = "[FlareHub] Ma OTP xac thuc (" + platformLabel + ") cua ban la: "
                + otpCode + ". Hieu luc 5 phut. Tuyet doi KHONG chia se ma nay cho bat ky ai.";
        try {
            smsTransport.send(cfg, toPhone.trim(), text);
            log.info("[OTP-SMS] Đã gửi SMS OTP thật qua {} tới {}", cfg.provider(), maskPhone(toPhone));
            return DeliveryResult.ok("SMS");
        } catch (Exception ex) {
            log.error("[OTP-SMS] Gửi SMS thật thất bại qua {}: {}", cfg.provider(), ex.getMessage());
            return DeliveryResult.fail("SMS",
                    "Không thể gửi tin nhắn SMS OTP qua cổng " + cfg.provider() + ". Chi tiết: " + safeMsg(ex));
        }
    }

    /**
     * 3) WHATSAPP: Gửi mã OTP 6 chữ số TRỰC TIẾP vào ứng dụng WhatsApp của khách
     *    (Meta WhatsApp Cloud API v19.0 hoặc Twilio WhatsApp Business — TUYỆT ĐỐI KHÔNG gửi sang Gmail!).
     */
    public DeliveryResult sendWhatsAppOtp(String toPhone, String otpCode) {
        if (toPhone == null || toPhone.isBlank()) {
            return DeliveryResult.fail("WHATSAPP", "Tài khoản này chưa có số điện thoại WhatsApp thật để nhận mã OTP.");
        }
        WhatsAppConfig waCfg = resolveWhatsAppConfig();
        SmsConfig smsCfg = resolveSmsConfig();
        String e164 = toVietnamE164(toPhone.trim());
        String waDigits = e164.startsWith("+") ? e164.substring(1) : e164;
        String text = "[FlareHub WhatsApp] Mã xác thực OTP đăng nhập của bạn là: " + otpCode
                + ". Hiệu lực 5 phút. Tuyệt đối KHÔNG chia sẻ mã này cho bất kỳ ai.";

        if (waCfg.isMetaCloudReady()) {
            try {
                if (platformTransport != null) {
                    platformTransport.send("WHATSAPP", waDigits, otpCode, text);
                } else {
                    sendViaMetaWhatsAppCloud(waCfg, waDigits, otpCode, text);
                }
                log.info("[OTP-WHATSAPP] Đã gửi OTP thật trực tiếp vào WhatsApp tới {}", maskPhone(toPhone));
                return DeliveryResult.ok("WHATSAPP");
            } catch (Exception ex) {
                log.error("[OTP-WHATSAPP] Lỗi gửi Meta WhatsApp Cloud API: {}", ex.getMessage());
                return DeliveryResult.fail("WHATSAPP",
                        "Không thể gửi mã OTP trực tiếp vào ứng dụng WhatsApp qua Meta Cloud API. Chi tiết: " + safeMsg(ex));
            }
        }

        if (smsCfg.isReady() && "TWILIO_WHATSAPP".equalsIgnoreCase(smsCfg.provider())) {
            try {
                if (platformTransport != null) {
                    platformTransport.send("WHATSAPP", e164, otpCode, text);
                } else {
                    smsTransport.send(smsCfg, toPhone.trim(), text);
                }
                log.info("[OTP-WHATSAPP] Đã gửi OTP thật qua Twilio WhatsApp tới {}", maskPhone(toPhone));
                return DeliveryResult.ok("WHATSAPP");
            } catch (Exception ex) {
                log.error("[OTP-WHATSAPP] Lỗi gửi Twilio WhatsApp: {}", ex.getMessage());
                return DeliveryResult.fail("WHATSAPP",
                        "Không thể gửi mã OTP vào WhatsApp qua Twilio WhatsApp Business. Chi tiết: " + safeMsg(ex));
            }
        }

        return DeliveryResult.fail("WHATSAPP",
                "Cổng gửi mã xác thực trực tiếp vào ứng dụng WhatsApp chưa được kích hoạt. "
                        + "Quản trị viên cần cấu hình Meta WhatsApp Cloud API (Phone Number ID + Access Token) hoặc Twilio WhatsApp tại Quản trị → Cửa hàng & Cổng OTP.");
    }

    /**
     * 4) ZALO: Gửi mã OTP 6 chữ số TRỰC TIẾP vào ứng dụng Zalo của khách qua Zalo ZNS OA API / Zalo Webhook
     *    (TUYỆT ĐỐI KHÔNG gửi sang Gmail!).
     */
    public DeliveryResult sendZaloOtp(String toPhone, String otpCode) {
        if (toPhone == null || toPhone.isBlank()) {
            return DeliveryResult.fail("ZALO", "Tài khoản này chưa có số điện thoại Zalo thật để nhận mã OTP.");
        }
        ZaloZnsConfig zCfg = resolveZaloZnsConfig();
        if (!zCfg.isReady()) {
            return DeliveryResult.fail("ZALO",
                    "Cổng gửi mã OTP trực tiếp vào ứng dụng Zalo (Zalo ZNS Official Account) chưa được kích hoạt. "
                            + "Quản trị viên cần cấu hình Zalo OA Access Token + ZNS Template ID (hoặc Zalo Login OAuth2 v4) tại Quản trị → Cửa hàng & Cổng OTP.");
        }
        String e164 = toVietnamE164(toPhone.trim());
        String zaloPhone = e164.startsWith("+") ? e164.substring(1) : e164; // chuẩn Zalo ZNS: 849xxxxxxxx
        String text = "[FlareHub Zalo] Mã xác thực OTP đăng nhập của bạn là: " + otpCode + ". Hiệu lực 5 phút.";
        try {
            if (platformTransport != null) {
                platformTransport.send("ZALO", zaloPhone, otpCode, text);
            } else if (zCfg.isOfficialZnsReady()) {
                sendViaZaloZnsApi(zCfg, zaloPhone, otpCode);
            } else {
                sendViaJsonWebhook(zCfg.webhookUrl(), null,
                        "{\"platform\":\"ZALO\",\"phone\":\"" + escJson(zaloPhone) + "\",\"otp\":\"" + escJson(otpCode)
                                + "\",\"message\":\"" + escJson(text) + "\"}", "Zalo ZNS Webhook");
            }
            log.info("[OTP-ZALO] Đã gửi OTP thật trực tiếp vào ứng dụng Zalo tới {}", maskPhone(toPhone));
            return DeliveryResult.ok("ZALO");
        } catch (Exception ex) {
            log.error("[OTP-ZALO] Gửi Zalo ZNS thật thất bại: {}", ex.getMessage());
            return DeliveryResult.fail("ZALO",
                    "Không thể gửi mã OTP trực tiếp vào ứng dụng Zalo (ZNS). Chi tiết: " + safeMsg(ex));
        }
    }

    /**
     * 5) FACEBOOK: Gửi mã OTP 6 chữ số TRỰC TIẾP vào hộp thư Facebook Messenger của khách
     *    (Meta Messenger Send API v19.0 hoặc Facebook Messenger Webhook — TUYỆT ĐỐI KHÔNG gửi sang Gmail!).
     */
    public DeliveryResult sendFacebookMessengerOtp(String facebookPsid, String fallbackRecipient, String otpCode) {
        FacebookMessengerConfig fbCfg = resolveFacebookMessengerConfig();
        if (!fbCfg.isReady()) {
            return DeliveryResult.fail("FACEBOOK",
                    "Cổng gửi mã xác thực trực tiếp qua Facebook Messenger chưa được kích hoạt. "
                            + "Quản trị viên cần cấu hình Facebook Login OAuth2 (mở thẳng trang Facebook «Tiếp tục dưới tên...») "
                            + "hoặc Facebook Page Access Token (Messenger Send API) tại Quản trị → Cửa hàng & Cổng OTP.");
        }
        String text = "[FlareHub Facebook Security] Mã xác thực OTP đăng nhập của bạn là: " + otpCode
                + ". Hiệu lực 5 phút. Tuyệt đối KHÔNG chia sẻ mã này cho bất kỳ ai.";
        String target = (facebookPsid != null && !facebookPsid.isBlank()) ? facebookPsid.trim() : fallbackRecipient;

        try {
            if (fbCfg.isGraphReady() && facebookPsid != null && !facebookPsid.isBlank()) {
                if (platformTransport != null) {
                    platformTransport.send("FACEBOOK", facebookPsid.trim(), otpCode, text);
                } else {
                    sendViaFacebookMessengerApi(fbCfg.pageAccessToken(), facebookPsid.trim(), text);
                }
                log.info("[OTP-FACEBOOK] Đã gửi OTP thật trực tiếp vào Facebook Messenger (PSID)");
                return DeliveryResult.ok("FACEBOOK");
            }
            if (fbCfg.isWebhookReady()) {
                if (platformTransport != null) {
                    platformTransport.send("FACEBOOK", target != null ? target : "", otpCode, text);
                } else {
                    sendViaJsonWebhook(fbCfg.webhookUrl(), null,
                            "{\"platform\":\"FACEBOOK\",\"psid\":\"" + escJson(facebookPsid) + "\",\"recipient\":\""
                                    + escJson(fallbackRecipient) + "\",\"otp\":\"" + escJson(otpCode)
                                    + "\",\"message\":\"" + escJson(text) + "\"}", "Facebook Messenger Webhook");
                }
                log.info("[OTP-FACEBOOK] Đã gửi OTP thật vào Facebook Messenger qua Webhook");
                return DeliveryResult.ok("FACEBOOK");
            }
            return DeliveryResult.fail("FACEBOOK",
                    "Tài khoản này chưa liên kết Facebook Messenger PSID với Fanpage FlareHub để nhận tin nhắn trực tiếp trên Messenger. "
                            + "Vui lòng dùng nút «Tiếp tục trực tiếp bằng Facebook (OAuth2)» hoặc nhắn tin với Fanpage để liên kết Messenger.");
        } catch (Exception ex) {
            log.error("[OTP-FACEBOOK] Gửi Facebook Messenger OTP thất bại: {}", ex.getMessage());
            return DeliveryResult.fail("FACEBOOK",
                    "Không thể gửi mã OTP trực tiếp vào Facebook Messenger. Chi tiết: " + safeMsg(ex));
        }
    }

    /**
     * 6) TIKTOK: Gửi mã xác thực đúng nền tảng TikTok (TikTok Webhook hoặc SMS về đúng SĐT gắn tài khoản TikTok —
     *    TUYỆT ĐỐI KHÔNG gửi sang Gmail!).
     */
    public DeliveryResult sendTikTokOtp(String toPhone, String tiktokAccount, String otpCode) {
        String webhook = resolveTikTokWebhookUrl();
        String text = "[FlareHub TikTok] Mã xác thực OTP đăng nhập tài khoản TikTok của bạn là: " + otpCode
                + ". Hiệu lực 5 phút. Tuyệt đối KHÔNG chia sẻ mã này.";

        if (!webhook.isBlank()) {
            try {
                if (platformTransport != null) {
                    platformTransport.send("TIKTOK", tiktokAccount != null ? tiktokAccount : "", otpCode, text);
                } else {
                    sendViaJsonWebhook(webhook, null,
                            "{\"platform\":\"TIKTOK\",\"account\":\"" + escJson(tiktokAccount) + "\",\"phone\":\""
                                    + escJson(toPhone) + "\",\"otp\":\"" + escJson(otpCode)
                                    + "\",\"message\":\"" + escJson(text) + "\"}", "TikTok Notification Webhook");
                }
                log.info("[OTP-TIKTOK] Đã gửi OTP thật qua kênh thông báo TikTok");
                return DeliveryResult.ok("TIKTOK");
            } catch (Exception ex) {
                log.error("[OTP-TIKTOK] Gửi TikTok Webhook thất bại: {}", ex.getMessage());
                return DeliveryResult.fail("TIKTOK",
                        "Không thể gửi mã xác thực qua cổng TikTok Webhook. Chi tiết: " + safeMsg(ex));
            }
        }

        // TikTok không cung cấp API công khai bắn DM trực tiếp vào app -> dùng SMS về đúng SĐT đăng ký TikTok nếu có
        SmsConfig smsCfg = resolveSmsConfig();
        if (smsCfg.isReady() && toPhone != null && !toPhone.isBlank()) {
            try {
                if (platformTransport != null) {
                    platformTransport.send("TIKTOK", toPhone.trim(), otpCode, text);
                } else {
                    smsTransport.send(smsCfg, toPhone.trim(), text);
                }
                log.info("[OTP-TIKTOK] Đã gửi SMS OTP xác thực TikTok tới SĐT {}", maskPhone(toPhone));
                return DeliveryResult.ok("TIKTOK_SMS");
            } catch (Exception ex) {
                log.error("[OTP-TIKTOK] Gửi SMS xác thực TikTok thất bại: {}", ex.getMessage());
                return DeliveryResult.fail("TIKTOK",
                        "Không thể gửi tin nhắn SMS xác thực tới SĐT đăng ký TikTok. Chi tiết: " + safeMsg(ex));
            }
        }

        return DeliveryResult.fail("TIKTOK",
                "Cổng xác thực riêng cho TikTok chưa được kích hoạt (TikTok khóa API gửi tin nhắn DM tự do). "
                        + "Quản trị viên cần cấu hình TikTok Login Kit OAuth2 (mở thẳng trang TikTok «Ủy quyền đăng nhập»), "
                        + "TikTok Webhook, hoặc cổng SMS cho SĐT gắn TikTok tại Quản trị → Cửa hàng & Cổng OTP.");
    }

    /* =========================================================================
       HTTP / SMTP TRANSPORTS THẬT
       ========================================================================= */

    private void sendViaSmtp(SmtpConfig cfg, String toEmail, String subject, String htmlBody) throws Exception {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(cfg.host());
        sender.setPort(cfg.port());
        sender.setUsername(cfg.username());
        sender.setPassword(cfg.password());
        sender.setDefaultEncoding("UTF-8");

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        if (cfg.port() == 465) {
            props.put("mail.smtp.ssl.enable", "true");
        } else {
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.starttls.required", "true");
        }
        props.put("mail.smtp.connectiontimeout", "6000");
        props.put("mail.smtp.timeout", "8000");
        props.put("mail.smtp.writetimeout", "8000");

        MimeMessage mime = sender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
        helper.setFrom(new InternetAddress(cfg.username(), cfg.fromName(), "UTF-8"));
        helper.setTo(toEmail);
        helper.setSubject(subject);
        helper.setText(htmlBody, true);
        sender.send(mime);
    }

    private void sendViaMetaWhatsAppCloud(WhatsAppConfig cfg, String waDigits, String otpCode, String text) throws Exception {
        String url = "https://graph.facebook.com/v19.0/" + enc(cfg.phoneNumberId()) + "/messages";
        String body;
        if (cfg.templateName() != null && !cfg.templateName().isBlank()) {
            // Chuẩn Authentication Template của Meta WhatsApp Cloud API
            body = "{\"messaging_product\":\"whatsapp\",\"to\":\"" + escJson(waDigits) + "\",\"type\":\"template\","
                    + "\"template\":{\"name\":\"" + escJson(cfg.templateName()) + "\",\"language\":{\"code\":\"vi\"},"
                    + "\"components\":[{\"type\":\"body\",\"parameters\":[{\"type\":\"text\",\"text\":\"" + escJson(otpCode) + "\"}]}]}}";
        } else {
            body = "{\"messaging_product\":\"whatsapp\",\"recipient_type\":\"individual\",\"to\":\"" + escJson(waDigits)
                    + "\",\"type\":\"text\",\"text\":{\"preview_url\":false,\"body\":\"" + escJson(text) + "\"}}";
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + cfg.accessToken())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("Meta WhatsApp Cloud API HTTP " + resp.statusCode());
        }
    }

    private void sendViaZaloZnsApi(ZaloZnsConfig cfg, String zaloPhone, String otpCode) throws Exception {
        String trackingId = "fh_otp_" + System.currentTimeMillis();
        String body = "{\"phone\":\"" + escJson(zaloPhone) + "\",\"template_id\":\"" + escJson(cfg.templateId())
                + "\",\"template_data\":{\"otp\":\"" + escJson(otpCode) + "\"},\"tracking_id\":\"" + trackingId + "\"}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://business.openapi.zalo.me/message/template"))
                .timeout(Duration.ofSeconds(8))
                .header("access_token", cfg.oaAccessToken())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300 || !resp.body().contains("\"error\":0")) {
            throw new IllegalStateException("Zalo ZNS API HTTP " + resp.statusCode());
        }
    }

    private void sendViaFacebookMessengerApi(String pageAccessToken, String psid, String text) throws Exception {
        String url = "https://graph.facebook.com/v19.0/me/messages?access_token=" + enc(pageAccessToken);
        String body = "{\"recipient\":{\"id\":\"" + escJson(psid) + "\"},\"messaging_type\":\"UPDATE\",\"message\":{\"text\":\""
                + escJson(text) + "\"}}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("Facebook Messenger Send API HTTP " + resp.statusCode());
        }
    }

    private void sendViaJsonWebhook(String webhookUrl, String bearerToken, String jsonBody, String label) throws Exception {
        HttpRequest.Builder rb = HttpRequest.newBuilder()
                .uri(URI.create(webhookUrl.trim()))
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json");
        if (bearerToken != null && !bearerToken.isBlank()) {
            rb.header("Authorization", "Bearer " + bearerToken.trim());
        }
        HttpResponse<String> resp = httpClient.send(rb.POST(HttpRequest.BodyPublishers.ofString(jsonBody)).build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException(label + " HTTP " + resp.statusCode());
        }
    }

    private void sendViaSmsGateway(SmsConfig cfg, String toPhone, String messageText) throws Exception {
        String e164 = toVietnamE164(toPhone);
        String prov = cfg.provider().toUpperCase(Locale.ROOT);

        if ("TWILIO_SMS".equals(prov) || "TWILIO_WHATSAPP".equals(prov)) {
            boolean isWa = "TWILIO_WHATSAPP".equals(prov);
            String from = cfg.sender();
            if (isWa && !from.startsWith("whatsapp:")) from = "whatsapp:" + from;
            String to = isWa ? ("whatsapp:" + e164) : e164;
            String auth = Base64.getEncoder().encodeToString((cfg.apiKey() + ":" + cfg.apiSecret()).getBytes(StandardCharsets.UTF_8));
            String form = "To=" + enc(to) + "&From=" + enc(from) + "&Body=" + enc(messageText);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + enc(cfg.apiKey()) + "/Messages.json"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IllegalStateException("Twilio HTTP " + resp.statusCode());
            }
        } else if ("ESMS".equals(prov)) {
            String json = "{\"ApiKey\":\"" + escJson(cfg.apiKey()) + "\",\"SecretKey\":\"" + escJson(cfg.apiSecret())
                    + "\",\"Phone\":\"" + escJson(toPhone) + "\",\"Content\":\"" + escJson(messageText)
                    + "\",\"SmsType\":\"2\",\"Brandname\":\"" + escJson(cfg.sender()) + "\"}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://rest.esms.vn/MainService.svc/json/SendMultipleMessage_V4_post_json/"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300 || !resp.body().contains("\"CodeResult\":\"100\"")) {
                throw new IllegalStateException("eSMS rejected request (HTTP " + resp.statusCode() + ")");
            }
        } else if ("SPEEDSMS".equals(prov)) {
            String auth = Base64.getEncoder().encodeToString((cfg.apiKey() + ":x").getBytes(StandardCharsets.UTF_8));
            String json = "{\"to\":[\"" + escJson(toPhone) + "\"],\"content\":\"" + escJson(messageText)
                    + "\",\"sms_type\":2,\"sender\":\"" + escJson(cfg.sender()) + "\"}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.speedsms.vn/index.php/sms/send"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300 || !resp.body().contains("\"status\":\"success\"")) {
                throw new IllegalStateException("SpeedSMS HTTP " + resp.statusCode());
            }
        } else if ("WEBHOOK".equals(prov)) {
            String json = "{\"phone\":\"" + escJson(e164) + "\",\"message\":\"" + escJson(messageText) + "\"}";
            sendViaJsonWebhook(cfg.webhookUrl(), cfg.apiKey(), json, "SMS Webhook");
        } else {
            throw new IllegalStateException("Nhà cung cấp SMS không hỗ trợ: " + prov);
        }
    }

    private String buildSecurityEmailHtml(String displayName, String otpCode, String platformLabel, String clientIp) {
        String safeName = (displayName != null && !displayName.isBlank()) ? escHtml(displayName) : "Quý khách";
        String safePlatform = (platformLabel != null && !platformLabel.isBlank()) ? escHtml(platformLabel) : "FlareHub";
        String safeIp = (clientIp != null && !clientIp.isBlank()) ? escHtml(clientIp) : "Không xác định";
        String now = LocalDateTime.now().format(TIME_FMT);
        String spacedOtp = String.join(" ", otpCode.split(""));

        return "<!DOCTYPE html><html><body style=\"margin:0;padding:0;background:#F1F5F9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;\">"
                + "<div style=\"max-width:540px;margin:28px auto;background:#FFFFFF;border-radius:14px;overflow:hidden;border:1px solid #E2E8F0;box-shadow:0 8px 28px rgba(15,23,42,0.08);\">"
                + "  <div style=\"background:linear-gradient(135deg,#0F172A 0%,#991B1B 55%,#D70018 100%);padding:22px 26px;color:#FFFFFF;\">"
                + "    <div style=\"font-size:20px;font-weight:900;letter-spacing:-0.02em;\">FLARE<span style=\"color:#FDE047;\">HUB</span> SECURITY</div>"
                + "    <div style=\"font-size:12px;opacity:0.9;margin-top:4px;\">Hệ thống bảo mật xác thực 2 lớp (2FA)</div>"
                + "  </div>"
                + "  <div style=\"padding:26px;\">"
                + "    <p style=\"margin:0 0 12px;font-size:14.5px;color:#0F172A;\">Xin chào <strong>" + safeName + "</strong>,</p>"
                + "    <p style=\"margin:0 0 18px;font-size:13.5px;line-height:1.6;color:#334155;\">"
                + "      Chúng tôi vừa nhận được yêu cầu xác thực tài khoản FlareHub qua phương thức <strong>" + safePlatform + "</strong>. "
                + "      Vui lòng nhập mã xác thực OTP 6 chữ số bên dưới:"
                + "    </p>"
                + "    <div style=\"background:#F8FAFC;border:2px dashed #D70018;border-radius:12px;padding:18px;text-align:center;margin:18px 0;\">"
                + "      <div style=\"font-size:11px;font-weight:800;color:#64748B;text-transform:uppercase;letter-spacing:0.08em;margin-bottom:6px;\">MÃ XÁC THỰC (OTP)</div>"
                + "      <div style=\"font-size:32px;font-weight:900;color:#D70018;letter-spacing:0.18em;font-family:'Courier New',monospace;\">" + spacedOtp + "</div>"
                + "      <div style=\"font-size:12px;color:#475569;margin-top:8px;\">Mã có hiệu lực trong <strong>05 phút</strong> · Chỉ dùng được 1 lần</div>"
                + "    </div>"
                + "    <div style=\"background:#FFFBEB;border:1px solid #FDE68A;border-radius:8px;padding:12px 14px;font-size:12px;color:#92400E;line-height:1.55;\">"
                + "      <strong>Cảnh báo bảo mật:</strong> Tuyệt đối KHÔNG cung cấp mã OTP này cho bất kỳ ai (kể cả nhân viên). "
                + "      Nếu không phải bạn thực hiện yêu cầu này, hãy đổi mật khẩu ngay lập tức.<br>"
                + "      <span style=\"color:#78350F;\">Thời gian: " + now + " · IP: " + safeIp + "</span>"
                + "    </div>"
                + "  </div>"
                + "  <div style=\"background:#F8FAFC;border-top:1px solid #E2E8F0;padding:14px 26px;font-size:11.5px;color:#64748B;text-align:center;\">"
                + "    Email tự động từ Hệ thống Siêu thị Điện máy FlareHub — Vui lòng không trả lời thư này."
                + "  </div>"
                + "</div></body></html>";
    }

    private StoreSetting loadSetting() {
        if (storeSettingRepository == null) return null;
        try {
            return storeSettingRepository.findTopByOrderByIdAsc().orElse(null);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return "";
    }

    private static String toVietnamE164(String phone) {
        String p = phone.replaceAll("[\\s().-]", "");
        if (p.startsWith("+")) return p;
        if (p.startsWith("0") && p.length() == 10) return "+84" + p.substring(1);
        return "+" + p;
    }

    private static String extractJsonStringField(String json, String fieldName) {
        if (json == null || fieldName == null) return null;
        String needle = "\"" + fieldName + "\"";
        int idx = json.indexOf(needle);
        if (idx < 0) return null;
        int colon = json.indexOf(':', idx + needle.length());
        if (colon < 0) return null;
        int start = json.indexOf('"', colon + 1);
        if (start < 0) return null;
        StringBuilder sb = new StringBuilder();
        for (int i = start + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                sb.append(json.charAt(++i));
            } else if (c == '"') {
                return sb.toString();
            } else {
                sb.append(c);
            }
        }
        return null;
    }

    private static String enc(String v) {
        return URLEncoder.encode(v != null ? v : "", StandardCharsets.UTF_8);
    }

    private static String escJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static String escHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String safeMsg(Exception ex) {
        String m = ex.getMessage();
        return (m != null && m.length() > 140) ? m.substring(0, 140) + "..." : (m != null ? m : ex.getClass().getSimpleName());
    }

    private static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 2) return "***" + (at >= 0 ? email.substring(at) : "");
        return email.substring(0, 2) + "***" + email.substring(at);
    }

    private static String maskPhone(String phone) {
        if (phone.length() < 6) return "***";
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 3);
    }
}
