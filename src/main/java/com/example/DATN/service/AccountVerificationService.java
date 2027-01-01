package com.example.DATN.service;

import org.springframework.stereotype.Service;

import javax.naming.Context;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Dịch vụ kiểm tra tính tồn tại thực tế của Email (DNS MX thật), Số điện thoại di động thật
 * và chống dò mật khẩu (Brute-Force Rate Limiter) chuẩn hệ thống bảo mật thương mại điện tử.
 */
@Service
public class AccountVerificationService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]{2,64}@[A-Za-z0-9.-]+\\.[A-Za-z]{2,24}$");

    // Đầu số di động Việt Nam thực tế (Viettel, Vinaphone, MobiFone, Vietnamobile, Gmobile, Itelecom, Wintel...)
    private static final Pattern VN_REAL_MOBILE =
            Pattern.compile("^0(3[2-9]|5[25689]|7[06-9]|8[1-9]|9[0-9])[0-9]{7}$");

    // Chuẩn số quốc tế E.164 (dành cho WhatsApp quốc tế)
    private static final Pattern INTL_E164_MOBILE =
            Pattern.compile("^\\+[1-9][0-9]{7,14}$");

    private static final Set<String> BLOCKED_FAKE_DOMAINS = Set.of(
            "example.com", "example.org", "example.net", "test.com", "test.vn",
            "fake.com", "fake.vn", "invalid.com", "localhost", "mailinator.com",
            "tempmail.com", "10minutemail.com", "yopmail.com", "guerrillamail.com",
            "abc.com", "xyz.com", "none.com", "noemail.com"
    );

    private static final Set<String> FAKE_PHONES = Set.of(
            "0000000000", "0123456789", "0987654321", "0999999999",
            "0900000000", "0911111111", "0988888888", "0888888888"
    );

    private static final int MAX_PASSWORD_FAILS = 5;
    private static final long LOCK_DURATION_SECONDS = 300; // khóa 5 phút nếu nhập sai mật khẩu 5 lần

    private record DomainCacheEntry(boolean exists, Instant cachedAt) {}
    private record FailBucket(int count, Instant lockedUntil, Instant lastAttempt) {}

    private final ConcurrentHashMap<String, DomainCacheEntry> domainCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, FailBucket> failBuckets = new ConcurrentHashMap<>();

    // Có thể thay thế trong unit test để không phụ thuộc DNS mạng ngoài
    private Predicate<String> dnsMxResolver = this::lookupDomainMxOrA;

    public void setDnsMxResolver(Predicate<String> resolver) {
        this.dnsMxResolver = resolver != null ? resolver : this::lookupDomainMxOrA;
    }

    public record ValidationResult(boolean valid, String normalized, String message) {
        public static ValidationResult ok(String normalized) {
            return new ValidationResult(true, normalized, null);
        }
        public static ValidationResult fail(String message) {
            return new ValidationResult(false, null, message);
        }
    }

    /**
     * Kiểm tra định dạng Email + chặn tên miền giả/rác + tra cứu DNS MX thật trên Internet.
     */
    public ValidationResult validateRealEmail(String rawEmail) {
        if (rawEmail == null || rawEmail.trim().isEmpty()) {
            return ValidationResult.fail("Vui lòng nhập địa chỉ Email.");
        }
        String clean = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(clean).matches()) {
            return ValidationResult.fail("Địa chỉ Email không đúng định dạng (VD: nguyenvanan@gmail.com).");
        }
        int at = clean.indexOf('@');
        String domain = clean.substring(at + 1);

        if (domain.endsWith(".local") || domain.endsWith(".invalid") || domain.endsWith(".test")
                || BLOCKED_FAKE_DOMAINS.contains(domain)) {
            return ValidationResult.fail("Tên miền email @" + domain + " là tên miền giả lập/không hợp lệ. Vui lòng dùng Email thật (Gmail, Outlook, Yahoo, Email công ty...).");
        }

        if (!isEmailDomainLive(domain)) {
            return ValidationResult.fail("Tên miền email @" + domain + " không tồn tại máy chủ nhận thư thực tế (không có bản ghi DNS MX). Vui lòng kiểm tra lại chính tả Email!");
        }
        return ValidationResult.ok(clean);
    }

    /**
     * Kiểm tra định dạng số điện thoại thật (đúng đầu số di động Việt Nam hoặc chuẩn E.164).
     */
    public ValidationResult validateRealPhone(String rawPhone) {
        if (rawPhone == null || rawPhone.trim().isEmpty()) {
            return ValidationResult.fail("Vui lòng nhập số điện thoại di động thật.");
        }
        String compact = rawPhone.replaceAll("[\\s().-]", "");
        if (compact.startsWith("+84")) {
            compact = "0" + compact.substring(3);
        } else if (compact.startsWith("84") && compact.length() == 11) {
            compact = "0" + compact.substring(2);
        }

        if (compact.startsWith("+")) {
            if (!INTL_E164_MOBILE.matcher(compact).matches()) {
                return ValidationResult.fail("Số điện thoại quốc tế không hợp lệ (VD: +84988123456).");
            }
            return ValidationResult.ok(compact);
        }

        if (!VN_REAL_MOBILE.matcher(compact).matches()) {
            return ValidationResult.fail("Số điện thoại không đúng đầu số di động Việt Nam thực tế (10 số bắt đầu bằng 03, 05, 07, 08, 09).");
        }
        if (FAKE_PHONES.contains(compact) || hasTooManyRepeatedDigits(compact)) {
            return ValidationResult.fail("Số điện thoại có dấu hiệu số ảo không tồn tại thực tế. Vui lòng nhập số điện thoại thật của bạn!");
        }
        return ValidationResult.ok(compact);
    }

    public boolean isEmailDomainLive(String domain) {
        if (domain == null || domain.isBlank()) return false;
        String d = domain.trim().toLowerCase(Locale.ROOT);
        DomainCacheEntry cached = domainCache.get(d);
        if (cached != null && cached.cachedAt().isAfter(Instant.now().minusSeconds(900))) {
            return cached.exists();
        }
        boolean exists = dnsMxResolver.test(d);
        domainCache.put(d, new DomainCacheEntry(exists, Instant.now()));
        return exists;
    }

    /** Chống brute-force: kiểm tra tài khoản có đang bị tạm khóa do nhập sai mật khẩu quá nhiều lần không. */
    public long remainingPasswordLockSeconds(String accountKey) {
        if (accountKey == null || accountKey.isBlank()) return 0;
        FailBucket bucket = failBuckets.get(accountKey.toLowerCase(Locale.ROOT));
        if (bucket == null || bucket.lockedUntil() == null) return 0;
        long sec = bucket.lockedUntil().getEpochSecond() - Instant.now().getEpochSecond();
        if (sec <= 0) {
            failBuckets.remove(accountKey.toLowerCase(Locale.ROOT));
            return 0;
        }
        return sec;
    }

    public int recordFailedPasswordAttempt(String accountKey) {
        if (accountKey == null || accountKey.isBlank()) return 0;
        String key = accountKey.toLowerCase(Locale.ROOT);
        Instant now = Instant.now();
        FailBucket prev = failBuckets.get(key);
        int nextCount = (prev != null && prev.lastAttempt().isAfter(now.minusSeconds(600)))
                ? prev.count() + 1 : 1;
        Instant lockUntil = nextCount >= MAX_PASSWORD_FAILS ? now.plusSeconds(LOCK_DURATION_SECONDS) : null;
        failBuckets.put(key, new FailBucket(nextCount, lockUntil, now));
        return Math.max(0, MAX_PASSWORD_FAILS - nextCount);
    }

    public void clearFailedPasswordAttempts(String accountKey) {
        if (accountKey != null && !accountKey.isBlank()) {
            failBuckets.remove(accountKey.toLowerCase(Locale.ROOT));
        }
    }

    private boolean hasTooManyRepeatedDigits(String phone) {
        // Từ chối kiểu 0900000000 hoặc 0911111111 (8 chữ số cuối giống nhau hoàn toàn)
        if (phone.length() < 10) return false;
        String tail = phone.substring(2);
        char first = tail.charAt(0);
        for (int i = 1; i < tail.length(); i++) {
            if (tail.charAt(i) != first) return false;
        }
        return true;
    }

    private boolean lookupDomainMxOrA(String domain) {
        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        env.put("com.sun.jndi.dns.timeout.initial", "1500");
        env.put("com.sun.jndi.dns.timeout.retries", "1");
        DirContext ctx = null;
        try {
            ctx = new InitialDirContext(env);
            Attributes attrs = ctx.getAttributes(domain, new String[]{"MX"});
            Attribute mx = attrs != null ? attrs.get("MX") : null;
            if (mx != null && mx.size() > 0) {
                return true;
            }
            Attributes aAttrs = ctx.getAttributes(domain, new String[]{"A"});
            Attribute a = aAttrs != null ? aAttrs.get("A") : null;
            return a != null && a.size() > 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (ctx != null) {
                try { ctx.close(); } catch (Exception ignored) {}
            }
        }
    }
}
