package com.example.DATN.controller;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.RestockSubscription;
import com.example.DATN.entity.User;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.RestockSubscriptionRepository;
import com.example.DATN.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/restock-alerts")
public class RestockAlertController {

    @Autowired
    private RestockSubscriptionRepository subscriptionRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository variantRepository;

    @Autowired
    private UserRepository userRepository;

    @PostMapping("/subscribe")
    public ResponseEntity<Map<String, Object>> subscribe(@RequestParam Integer productId,
                                                         @RequestParam(required = false) Integer variantId,
                                                         @RequestParam(required = false) String phone,
                                                         @RequestParam(required = false) String email,
                                                         Authentication auth) {
        Map<String, Object> res = new LinkedHashMap<>();
        Product product = productRepository.findById(productId).orElse(null);
        if (product == null) {
            res.put("success", false);
            res.put("message", "Không tìm thấy sản phẩm.");
            return ResponseEntity.badRequest().body(res);
        }

        User user = null;
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            user = userRepository.findByUsername(auth.getName()).orElse(null);
        }

        String cleanPhone = (phone != null && !phone.trim().isEmpty())
                ? phone.trim()
                : (user != null && user.getPhone() != null ? user.getPhone().trim() : "");
        String cleanEmail = (email != null && !email.trim().isEmpty())
                ? email.trim()
                : (user != null && user.getEmail() != null ? user.getEmail().trim() : "");

        if (cleanPhone.isEmpty() && cleanEmail.isEmpty()) {
            res.put("success", false);
            res.put("message", "Vui lòng nhập số điện thoại hoặc email để nhận thông báo khi hàng về.");
            return ResponseEntity.badRequest().body(res);
        }

        String variantName = null;
        if (variantId != null) {
            ProductVariant v = variantRepository.findById(variantId).orElse(null);
            if (v != null) {
                variantName = v.getVariantName();
            }
        }

        if (!cleanPhone.isEmpty() && subscriptionRepository
                .existsByProduct_ProductIDAndVariantIdAndContactPhoneAndNotifiedFalse(productId, variantId, cleanPhone)) {
            res.put("success", true);
            res.put("message", "Bạn đã đăng ký nhận thông báo cho sản phẩm này rồi! Hệ thống sẽ báo ngay khi có hàng về.");
            return ResponseEntity.ok(res);
        }

        RestockSubscription sub = new RestockSubscription();
        sub.setProduct(product);
        sub.setVariantId(variantId);
        sub.setVariantName(variantName);
        sub.setUser(user);
        sub.setContactPhone(cleanPhone);
        sub.setContactEmail(cleanEmail);
        sub.setNotified(false);
        sub.setCreatedAt(LocalDateTime.now());
        subscriptionRepository.save(sub);

        res.put("success", true);
        res.put("message", "🔔 Đã đăng ký thành công! Ngay khi FlareHub nhập kho sản phẩm này, hệ thống sẽ báo live ngay cho bạn.");
        return ResponseEntity.ok(res);
    }
}
