package com.example.DATN.controller;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.TradeInRequest;
import com.example.DATN.entity.User;
import com.example.DATN.entity.UserAddress;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.TradeInRequestRepository;
import com.example.DATN.repository.UserAddressRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.TradeInService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/trade-in")
public class TradeInController {

    @Autowired
    private TradeInService tradeInService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private TradeInRequestRepository tradeInRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private UserAddressRepository userAddressRepository;

    private User currentUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return userRepository.findByUsername(auth.getName()).orElse(null);
    }

    @GetMapping
    public String tradeInPage(@RequestParam(required = false) Integer productId,
                              @RequestParam(required = false) String phone,
                              Authentication auth,
                              Model model) {
        User user = currentUser(auth);
        List<Product> products = productRepository.findAll().stream()
                .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                .toList();

        Product selectedProduct = null;
        if (productId != null) {
            selectedProduct = products.stream()
                    .filter(p -> productId.equals(p.getProductID()))
                    .findFirst().orElse(null);
        }

        List<TradeInRequest> myRequests = Collections.emptyList();
        if (user != null) {
            myRequests = tradeInRequestRepository.findByUser_UserIDOrderByCreatedAtDesc(user.getUserID());
        } else if (phone != null && !phone.isBlank()) {
            myRequests = tradeInRequestRepository.findByCustomerPhoneOrderByCreatedAtDesc(phone.trim());
        }

        TradeInService.TradeInQuote initialQuote = tradeInService.estimate(
                selectedProduct != null ? selectedProduct.getProductID() : null,
                TradeInService.DEVICE_CATEGORIES.get(0),
                "GRADE_1");

        String prefillPhone = user != null && user.getPhone() != null ? user.getPhone().trim() : "";
        String prefillAddressNote = "";
        if (user != null && userAddressRepository != null) {
            List<UserAddress> addrs = userAddressRepository.findByUser_UserIDOrderByIsDefaultDescCreatedAtDesc(user.getUserID());
            if (addrs != null && !addrs.isEmpty()) {
                UserAddress def = addrs.get(0);
                if (prefillPhone.isEmpty() && def.getPhone() != null) prefillPhone = def.getPhone().trim();
                if (def.getDetailAddress() != null && !def.getDetailAddress().isBlank()) {
                    prefillAddressNote = "Địa chỉ thu máy tận nhà: " + def.getDetailAddress().trim();
                }
            }
        }

        model.addAttribute("currentUser", user);
        model.addAttribute("prefillPhone", prefillPhone);
        model.addAttribute("prefillAddressNote", prefillAddressNote);
        model.addAttribute("products", products);
        model.addAttribute("selectedProduct", selectedProduct);
        model.addAttribute("deviceCategories", TradeInService.DEVICE_CATEGORIES);
        model.addAttribute("initialQuote", initialQuote);
        model.addAttribute("myRequests", myRequests);
        model.addAttribute("lookupPhone", phone);
        return "tradein/trade-in";
    }

    @GetMapping("/estimate")
    @ResponseBody
    public Map<String, Object> estimateAjax(@RequestParam(required = false) Integer targetProductId,
                                            @RequestParam(required = false) String oldDeviceCategory,
                                            @RequestParam(defaultValue = "GRADE_1") String conditionGrade) {
        TradeInService.TradeInQuote q = tradeInService.estimate(targetProductId, oldDeviceCategory, conditionGrade);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("estimatedTradeInValue", q.estimatedTradeInValue());
        res.put("subsidyBonus", q.subsidyBonus());
        res.put("totalTradeInOffer", q.totalTradeInOffer());
        res.put("targetProductPrice", q.targetProductPrice());
        res.put("estimatedTopUp", q.estimatedTopUp());
        return res;
    }

    @PostMapping("/submit")
    public String submit(@RequestParam(required = false) Integer targetProductId,
                         @RequestParam String customerName,
                         @RequestParam String customerPhone,
                         @RequestParam String oldDeviceCategory,
                         @RequestParam String oldDeviceName,
                         @RequestParam(defaultValue = "GRADE_1") String conditionGrade,
                         @RequestParam(required = false) String oldDeviceNote,
                         Authentication auth,
                         RedirectAttributes ra) {
        try {
            User user = currentUser(auth);
            TradeInRequest saved = tradeInService.submitRequest(
                    user, targetProductId, customerName, customerPhone,
                    oldDeviceCategory, oldDeviceName, conditionGrade, oldDeviceNote);
            ra.addFlashAttribute("tradeInSuccess",
                    "Đã gửi hồ sơ Thu cũ đổi mới #" + saved.getTradeInID()
                            + "! Tổng ưu đãi dự kiến " + String.format("%,.0f", saved.getTotalTradeInOffer())
                            + " ₫. Chuyên viên FlareHub sẽ thẩm định và cấp mã trợ giá trong ít phút.");
            if (user == null) {
                return "redirect:/trade-in?phone=" + saved.getCustomerPhone();
            }
        } catch (IllegalStateException ex) {
            ra.addFlashAttribute("tradeInError", ex.getMessage());
        }
        return "redirect:/trade-in";
    }
}
