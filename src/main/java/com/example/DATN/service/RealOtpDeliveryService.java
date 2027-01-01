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
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Dịch vụ gửi mã OTP THẬT qua Email SMTP (Gmail / Outlook / Custom) & SMS / WhatsApp thật
 * (Twilio / eSMS.vn / SpeedSMS / Webhook), kèm hỗ trợ OAuth2 chính thức cho Google & Facebook.
 *
 * NGUYÊN TẮC BẢO MẬT: Tuyệt đối KHÔNG trả mã OTP ra giao diện web hay JSON phản hồi trình duyệt!
 */
@Service
public class RealOtpDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(RealOtpDeliveryService.class);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");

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

    @Value("${app.oauth.google.client-id:}")
    private String propGoogleClientId = "";

    @Value("${app.oauth.google.client-secret:}")
    private String propGoogleClientSecret = "";

    @Value("${app.oauth.facebook.client-id:}")
    private String propFacebookClientId = "";

    @Value("${app.oauth.facebook.client-secret:}")
    private String propFacebookClientSecret = "";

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

    public void setMailTransport(MailTransport transport) {
        this.mailTransport = transport != null ? transport : this::sendViaSmtp;
    }

    public void setSmsTransport(SmsTransport transport) {
        this.smsTransport = transport != null ? transport : this::sendViaSmsGateway;
    }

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

    public boolean isEmailSmtpConfigured() {
        return resolveSmtpConfig().isReady();
    }

    public boolean isSmsGatewayConfigured() {
        return resolveSmsConfig().isReady();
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

    /** Trao đổi OAuth2 Authorization Code thật từ Google lấy Email đã được Google xác thực. */
    public String exchangeGoogleCodeForVerifiedEmail(String code, String redirectUri) {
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
            return extractJsonStringField(userResp.body(), "email");
        } catch (Exception e) {
            log.warn("Google OAuth2 code exchange failed: {}", e.getMessage());
            return null;
        }
    }

    /** Trao đổi OAuth2 Authorization Code thật từ Facebook lấy Email đã được Facebook xác thực. */
    public String exchangeFacebookCodeForVerifiedEmail(String code, String redirectUri) {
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
            return extractJsonStringField(meResp.body(), "email");
        } catch (Exception e) {
            log.warn("Facebook OAuth2 code exchange failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Gửi mã OTP 6 chữ số THẬT về hộp thư Email của người dùng (Gmail / Outlook / Custom SMTP).
     */
    public DeliveryResult sendEmailOtp(String toEmail, String displayName, String otpCode, String platformLabel, String clientIp) {
        SmtpConfig cfg = resolveSmtpConfig();
        if (!cfg.isReady()) {
            return DeliveryResult.fail("EMAIL",
                    "Máy chủ chưa được cấu hình Gmail SMTP thật (chưa có SMTP Username & App Password). "
                            + "Quản trị viên vui lòng cấu hình tại Quản trị → Cửa hàng & Cổng OTP (hoặc application.properties) để gửi mã OTP thật về hộp thư Gmail.");
        }
        if (toEmail == null || toEmail.isBlank() || toEmail.endsWith(".local")) {
            return DeliveryResult.fail("EMAIL", "Tài khoản này chưa có địa chỉ Email thật hợp lệ để nhận mã OTP.");
        }

        String subject = "[FlareHub Security] Mã xác thực đăng nhập (OTP): " + otpCode;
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
     * Gửi mã OTP 6 chữ số THẬT về tin nhắn SMS / WhatsApp trên điện thoại của người dùng.
     */
    public DeliveryResult sendSmsOtp(String toPhone, String otpCode, String platformLabel) {
        SmsConfig cfg = resolveSmsConfig();
        if (!cfg.isReady()) {
            return DeliveryResult.fail("SMS",
                    "Cổng gửi tin nhắn SMS / WhatsApp thật chưa được cấu hình (Twilio / eSMS / SpeedSMS). "
                            + "Bạn có thể chọn nhận mã OTP qua Email thật (Gmail) hoặc cấu hình cổng SMS trong Quản trị → Cửa hàng & Cổng OTP.");
        }
        if (toPhone == null || toPhone.isBlank()) {
            return DeliveryResult.fail("SMS", "Tài khoản này chưa đăng ký số điện thoại thật để nhận tin nhắn SMS OTP.");
        }

        String text = "[FlareHub] Ma OTP xac thuc dang nhap (" + platformLabel + ") cua ban la: "
                + otpCode + ". Hieu luc 5 phut. Tuyet doi KHONG chia se ma nay cho bat ky ai.";
        try {
            smsTransport.send(cfg, toPhone.trim(), text);
            log.info("[OTP-SMS] Đã gửi SMS/WhatsApp OTP thật qua {} tới {}", cfg.provider(), maskPhone(toPhone));
            return DeliveryResult.ok("SMS");
        } catch (Exception ex) {
            log.error("[OTP-SMS] Gửi SMS thật thất bại qua {}: {}", cfg.provider(), ex.getMessage());
            return DeliveryResult.fail("SMS",
                    "Không thể gửi tin nhắn SMS/WhatsApp OTP qua cổng " + cfg.provider() + ". Chi tiết: " + safeMsg(ex));
        }
    }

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
            HttpRequest.Builder rb = HttpRequest.newBuilder()
                    .uri(URI.create(cfg.webhookUrl().trim()))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json");
            if (!cfg.apiKey().isBlank()) {
                rb.header("Authorization", "Bearer " + cfg.apiKey());
            }
            HttpResponse<String> resp = httpClient.send(rb.POST(HttpRequest.BodyPublishers.ofString(json)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IllegalStateException("SMS Webhook HTTP " + resp.statusCode());
            }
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
                + "      Chúng tôi vừa nhận được yêu cầu đăng nhập tài khoản FlareHub qua phương thức <strong>" + safePlatform + "</strong>. "
                + "      Vui lòng nhập mã xác thực OTP 6 chữ số bên dưới để hoàn tất đăng nhập:"
                + "    </p>"
                + "    <div style=\"background:#F8FAFC;border:2px dashed #D70018;border-radius:12px;padding:18px;text-align:center;margin:18px 0;\">"
                + "      <div style=\"font-size:11px;font-weight:800;color:#64748B;text-transform:uppercase;letter-spacing:0.08em;margin-bottom:6px;\">MÃ XÁC THỰC ĐĂNG NHẬP (OTP)</div>"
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
