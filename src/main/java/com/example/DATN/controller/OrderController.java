/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package com.example.DATN.controller;

import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderDetail;
import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.PointTransaction;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.TradeInRequest;
import com.example.DATN.entity.User;
import com.example.DATN.entity.UserAddress;
import com.example.DATN.entity.Voucher;
import com.example.DATN.exception.ResourceNotFoundException;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.PointTransactionRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.TradeInRequestRepository;
import com.example.DATN.repository.UserAddressRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.VoucherRepository;
import com.example.DATN.service.OrderService;
import com.example.DATN.service.VnPayService;
import com.example.DATN.service.VoucherService;
import com.example.DATN.util.InvoiceHelper;
import com.example.DATN.util.PaginationUtil;
import com.example.DATN.util.ShippingFeeHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/orders")
public class OrderController {

    public static final String SESSION_PENDING_VNPAY_ORDER_ID = "pendingVnPayOrderId";
    public static final String SESSION_PENDING_CHECKOUT_ORDER_ID = "pendingCheckoutOrderId";
    public static final String SESSION_CHECKOUT_TOKEN = "activeCheckoutToken";
    public static final String SESSION_CHECKOUT_ADDRESS = "activeCheckoutAddress";
    public static final String SESSION_CHECKOUT_METHOD = "activeCheckoutMethod";
    public static final String SESSION_SELECTED_CART_KEYS = "selectedCheckoutCartKeys";
    public static final String SESSION_PENDING_ORDER_SELECTED_KEYS = "pendingOrderSelectedCartKeys";

    @Autowired
    private OrderService orderService;

    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private VoucherService voucherService;
    
    @Autowired
    private VnPayService vnPayService;

    @Autowired
    private UserAddressRepository userAddressRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired(required = false)
    private ProductReviewRepository productReviewRepository;

    @Autowired(required = false)
    private VoucherRepository voucherRepository;

    @Autowired(required = false)
    private TradeInRequestRepository tradeInRequestRepository;

    @Autowired(required = false)
    private PointTransactionRepository pointTransactionRepository;

    @Autowired(required = false)
    private StoreSettingRepository storeSettingRepository;

    private StoreSetting resolveStoreSetting() {
        return (storeSettingRepository != null)
                ? storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new)
                : new StoreSetting();
    }

    private void populateDefaultVatProfile(User user, String fallbackAddress, Model model) {
        StoreSetting setting = resolveStoreSetting();
        model.addAttribute("vatSellerLegalName", InvoiceHelper.SELLER_LEGAL_NAME);
        model.addAttribute("vatSellerTaxCode", InvoiceHelper.SELLER_TAX_CODE);
        model.addAttribute("vatSellerAddress",
                (setting.getAddress() != null && !setting.getAddress().isBlank())
                        ? setting.getAddress() : InvoiceHelper.SELLER_DEFAULT_ADDRESS);

        String displayName = (user != null && user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName().trim()
                : (user != null && user.getUsername() != null ? user.getUsername() : "Khách hàng");
        String defaultEmail = (user != null && user.getEmail() != null && !user.getEmail().isBlank())
                ? user.getEmail().trim()
                : "ketoan@flarehub.vn";
        String defaultAddr = (fallbackAddress != null && !fallbackAddress.isBlank())
                ? fallbackAddress.trim()
                : "Quận 1, TP. Hồ Chí Minh";

        Order prevVatOrder = null;
        if (user != null && user.getUserID() != null && orderService != null) {
            try {
                List<Order> userOrders = orderService.getOrdersByUser(user.getUserID());
                if (userOrders != null) {
                    prevVatOrder = userOrders.stream()
                            .filter(o -> o != null && o.hasVatInvoiceRequest())
                            .findFirst()
                            .orElse(null);
                }
            } catch (Exception ignored) {
            }
        }

        if (prevVatOrder != null) {
            model.addAttribute("defaultVatTaxCode", prevVatOrder.getVatTaxCode());
            model.addAttribute("defaultVatCompanyName", prevVatOrder.getVatCompanyName());
            model.addAttribute("defaultVatAddress",
                    (prevVatOrder.getVatAddress() != null && !prevVatOrder.getVatAddress().isBlank())
                            ? prevVatOrder.getVatAddress() : defaultAddr);
            model.addAttribute("defaultVatEmail",
                    (prevVatOrder.getVatEmail() != null && !prevVatOrder.getVatEmail().isBlank())
                            ? prevVatOrder.getVatEmail() : defaultEmail);
            model.addAttribute("defaultVatBuyerName",
                    (prevVatOrder.getVatBuyerName() != null && !prevVatOrder.getVatBuyerName().isBlank())
                            ? prevVatOrder.getVatBuyerName() : displayName);
        } else {
            int uid = (user != null && user.getUserID() != null) ? Math.abs(user.getUserID()) % 99999 : 1;
            String autoMst = String.format("0316%06d", 890000 + uid);
            model.addAttribute("defaultVatTaxCode", autoMst);
            model.addAttribute("defaultVatCompanyName", "CÔNG TY TNHH THƯƠNG MẠI & DỊCH VỤ " + displayName.toUpperCase(java.util.Locale.ROOT));
            model.addAttribute("defaultVatAddress", defaultAddr);
            model.addAttribute("defaultVatEmail", defaultEmail);
            model.addAttribute("defaultVatBuyerName", displayName);
        }
    }

    private User getCurrentUser(Authentication authentication) {
        String username = authentication.getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy user đang đăng nhập"));
    }

    private void populateCheckoutPreview(User user, Cart checkoutCart, Model model) {
        int vipPct = user != null ? user.getMemberDiscountPercent() : 0;
        BigDecimal cartTotal = (checkoutCart != null && checkoutCart.getTotalAmount() != null)
                ? checkoutCart.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal vipPreview = BigDecimal.ZERO;
        if (vipPct > 0 && cartTotal.compareTo(BigDecimal.ZERO) > 0) {
            vipPreview = cartTotal.multiply(BigDecimal.valueOf(vipPct))
                    .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                    .divide(new BigDecimal("1000"), 0, java.math.RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("1000"));
        }
        BigDecimal shippingFee = ShippingFeeHelper.calculateShippingFee(cartTotal);
        model.addAttribute("vipDiscountPreview", vipPreview);
        model.addAttribute("shippingFeePreview", shippingFee);
        model.addAttribute("shippingTierLabel", ShippingFeeHelper.describeTier(cartTotal));
        model.addAttribute("checkoutFinalPreview",
                cartTotal.subtract(vipPreview).max(BigDecimal.ZERO).add(shippingFee));
    }

    private void populateAddresses(User user, Model model) {
        List<UserAddress> addresses = userAddressRepository.findByUser_UserIDOrderByIsDefaultDescCreatedAtDesc(user.getUserID());
        UserAddress selectedAddress = addresses.stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsDefault()))
                .findFirst()
                .orElse(addresses.isEmpty() ? null : addresses.get(0));

        model.addAttribute("currentUser", user);
        model.addAttribute("addresses", addresses);
        model.addAttribute("selectedAddress", selectedAddress);
    }

    @SuppressWarnings("unchecked")
    private Cart resolveCheckoutCart(HttpSession session) {
        Cart fullCart = (Cart) session.getAttribute("cart");
        if (fullCart == null || fullCart.getItems().isEmpty()) {
            return new Cart();
        }
        Object rawKeys = session.getAttribute(SESSION_SELECTED_CART_KEYS);
        if (rawKeys instanceof List<?> list && !list.isEmpty()) {
            List<String> keys = list.stream().map(Object::toString).toList();
            return fullCart.createSubCart(keys);
        }
        return fullCart.createSubCart(null);
    }

    @SuppressWarnings("unchecked")
    public static void removePurchasedItemsFromCart(HttpSession session) {
        Cart cart = (Cart) session.getAttribute("cart");
        if (cart != null) {
            Object rawPurchased = session.getAttribute(SESSION_PENDING_ORDER_SELECTED_KEYS);
            if (rawPurchased instanceof List<?> list && !list.isEmpty()) {
                List<String> keys = list.stream().map(Object::toString).toList();
                cart.removeItemsByKeys(keys);
            } else {
                cart.clear();
            }
        }
        session.removeAttribute(SESSION_SELECTED_CART_KEYS);
        session.removeAttribute(SESSION_PENDING_ORDER_SELECTED_KEYS);
    }

    @GetMapping("/checkout")
    public String checkoutPage(@RequestParam(required = false) String from,
                               @RequestParam(required = false) List<String> selectedKeys,
                               HttpSession session,
                               Authentication authentication,
                               Model model,
                               RedirectAttributes ra) {
        Cart fullCart = (Cart) session.getAttribute("cart");
        if (fullCart == null || fullCart.getItems().isEmpty()) {
            return "redirect:/cart";
        }
        if (selectedKeys != null && !selectedKeys.isEmpty()) {
            session.setAttribute(SESSION_SELECTED_CART_KEYS, new java.util.ArrayList<>(selectedKeys));
        } else if ("chat".equalsIgnoreCase(from)) {
            session.removeAttribute(SESSION_SELECTED_CART_KEYS);
        }
        Cart checkoutCart = resolveCheckoutCart(session);
        if (checkoutCart.getItems().isEmpty()) {
            ra.addFlashAttribute("cartError", "Vui lòng tích chọn ít nhất 1 sản phẩm trong giỏ hàng để đặt hàng.");
            return "redirect:/cart";
        }
        if ("chat".equalsIgnoreCase(from)) {
            session.setAttribute("fromChat", true);
        }
        User user = getCurrentUser(authentication);
        populateAddresses(user, model);
        String checkoutToken = java.util.UUID.randomUUID().toString();
        session.setAttribute(SESSION_CHECKOUT_TOKEN, checkoutToken);
        UserAddress defaultAddr = (UserAddress) model.getAttribute("selectedAddress");
        session.setAttribute(SESSION_CHECKOUT_ADDRESS, defaultAddr != null ? defaultAddr.getFullDisplay() : "");
        session.setAttribute(SESSION_CHECKOUT_METHOD, "CASH");
        model.addAttribute("checkoutToken", checkoutToken);
        model.addAttribute("cart", checkoutCart);
        model.addAttribute("fromChat", Boolean.TRUE.equals(session.getAttribute("fromChat")));
        populateCheckoutPreview(user, checkoutCart, model);
        populateDefaultVatProfile(user, defaultAddr != null ? defaultAddr.getDetailAddress() : "", model);
        return "order/checkout";
    }

    @PostMapping("/checkout/abandon")
    @ResponseBody
    public Map<String, Object> abandonCheckout(@RequestParam(required = false) String token,
                                               @RequestParam(required = false) String shippingAddress,
                                               @RequestParam(required = false, defaultValue = "CASH") String paymentMethod,
                                               HttpSession session,
                                               Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        Object activeToken = session.getAttribute(SESSION_CHECKOUT_TOKEN);
        if (activeToken == null || (token != null && !token.equals(activeToken.toString()))) {
            res.put("cancelled", false);
            return res;
        }
        session.removeAttribute(SESSION_CHECKOUT_TOKEN);
        session.removeAttribute(SESSION_CHECKOUT_ADDRESS);
        session.removeAttribute(SESSION_CHECKOUT_METHOD);

        Cart checkoutCart = resolveCheckoutCart(session);
        if (checkoutCart.getItems().isEmpty() || authentication == null) {
            res.put("cancelled", false);
            return res;
        }
        User user = getCurrentUser(authentication);
        Order cancelled = orderService.recordAbandonedDraftOrder(
                user.getUserID(), checkoutCart, shippingAddress, paymentMethod,
                "Tự động hủy đơn do khách thoát trang hoặc tắt trình duyệt khi đang thao tác đặt hàng.");
        res.put("cancelled", cancelled != null);
        if (cancelled != null) {
            res.put("orderId", cancelled.getOrderID());
        }
        return res;
    }

    @PostMapping("/address/quick-add")
    @Transactional
    public String quickAddAddress(@RequestParam String recipientName,
                                  @RequestParam String phone,
                                  @RequestParam String detailAddress,
                                  @RequestParam(defaultValue = "Nhà riêng") String addressLabel,
                                  @RequestParam(defaultValue = "false") boolean isDefault,
                                  Authentication authentication,
                                  RedirectAttributes ra) {
        User user = getCurrentUser(authentication);
        recipientName = recipientName.trim();
        phone = phone.trim();
        detailAddress = detailAddress.trim();

        if (recipientName.isEmpty() || phone.isEmpty() || detailAddress.isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Vui lòng nhập đầy đủ họ tên, SĐT và địa chỉ chi tiết");
            return "redirect:/orders/checkout";
        }

        if (isDefault || userAddressRepository.countByUser_UserID(user.getUserID()) == 0) {
            userAddressRepository.clearDefaultForUser(user.getUserID());
            isDefault = true;
        }

        UserAddress addr = new UserAddress();
        addr.setUser(user);
        addr.setRecipientName(recipientName);
        addr.setPhone(phone);
        addr.setDetailAddress(detailAddress);
        addr.setAddressLabel(addressLabel != null && !addressLabel.isBlank() ? addressLabel.trim() : "Nhà riêng");
        addr.setIsDefault(isDefault);
        addr.setCreatedAt(LocalDateTime.now());
        userAddressRepository.save(addr);

        ra.addFlashAttribute("successMessage", "Đã thêm địa chỉ giao hàng mới");
        return "redirect:/orders/checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(@RequestParam String shippingAddress,
                             @RequestParam String paymentMethod,
                             @RequestParam(required = false) String voucherCode,
                             @RequestParam(required = false) String freeShipVoucherCode,
                             @RequestParam(required = false) String orderNote,
                             @RequestParam(defaultValue = "false") boolean orderBehalf,
                             @RequestParam(required = false) String behalfCustomerIdentifier,
                             @RequestParam(required = false) String behalfRecipientName,
                             @RequestParam(required = false) String behalfRecipientPhone,
                             @RequestParam(defaultValue = "false") boolean requestVat,
                             @RequestParam(required = false) String vatCompanyName,
                             @RequestParam(required = false) String vatTaxCode,
                             @RequestParam(required = false) String vatAddress,
                             @RequestParam(required = false) String vatEmail,
                             @RequestParam(required = false) String vatBuyerName,
                             HttpServletRequest request,
                             HttpSession session, Authentication authentication, Model model) {
        Cart cart = resolveCheckoutCart(session);
        if (cart.getItems().isEmpty()) {
            return "redirect:/cart";
        }
        User user = getCurrentUser(authentication);
        if (shippingAddress == null || shippingAddress.trim().isEmpty()) {
            model.addAttribute("errorMessage", "Vui lòng thêm và chọn ít nhất 1 địa chỉ giao hàng trước khi đặt đơn");
            model.addAttribute("cart", cart);
            model.addAttribute("voucherCode", voucherCode);
            model.addAttribute("freeShipVoucherCode", freeShipVoucherCode);
            populateAddresses(user, model);
            populateCheckoutPreview(user, cart, model);
            return "order/checkout";
        }
        if (!"CASH".equals(paymentMethod) && !"VNPAY".equals(paymentMethod)) {
            model.addAttribute("errorMessage", "Phương thức thanh toán không hợp lệ");
            model.addAttribute("cart", cart);
            model.addAttribute("voucherCode", voucherCode);
            model.addAttribute("freeShipVoucherCode", freeShipVoucherCode);
            populateAddresses(user, model);
            populateCheckoutPreview(user, cart, model);
            return "order/checkout";
        }
        if (requestVat) {
            if (vatCompanyName == null || vatCompanyName.trim().isEmpty()
                    || !InvoiceHelper.isValidTaxCode(vatTaxCode)) {
                model.addAttribute("errorMessage", "Vui lòng nhập đầy đủ Tên Công ty và Mã số thuế hợp lệ (10 hoặc 13 chữ số) để xuất hóa đơn đỏ VAT.");
                model.addAttribute("cart", cart);
                model.addAttribute("voucherCode", voucherCode);
                model.addAttribute("freeShipVoucherCode", freeShipVoucherCode);
                populateAddresses(user, model);
                populateCheckoutPreview(user, cart, model);
                populateDefaultVatProfile(user, shippingAddress, model);
                return "order/checkout";
            }
        }
        try {
            session.removeAttribute(SESSION_CHECKOUT_TOKEN);
            session.removeAttribute(SESSION_CHECKOUT_ADDRESS);
            session.removeAttribute(SESSION_CHECKOUT_METHOD);

            String fullAddress = shippingAddress != null ? shippingAddress.trim() : "";
            if (orderNote != null && !orderNote.trim().isEmpty()) {
                fullAddress += " (Ghi chú: " + orderNote.trim() + ")";
            }

            Order order = orderService.checkout(
                    user.getUserID(), cart, fullAddress, paymentMethod, voucherCode, freeShipVoucherCode,
                    orderBehalf, behalfCustomerIdentifier, behalfRecipientName, behalfRecipientPhone);
            if (requestVat && vatCompanyName != null && !vatCompanyName.trim().isEmpty()
                    && vatTaxCode != null && !vatTaxCode.trim().isEmpty()) {
                String actorName = (user.getFullName() != null && !user.getFullName().isBlank())
                        ? user.getFullName() : user.getUsername();
                orderService.updateVatInvoice(order.getOrderID(), vatCompanyName, vatTaxCode,
                        vatAddress, vatEmail, vatBuyerName, actorName);
            }
            session.setAttribute(SESSION_PENDING_CHECKOUT_ORDER_ID, order.getOrderID());
            session.setAttribute(SESSION_PENDING_ORDER_SELECTED_KEYS, new java.util.ArrayList<>(cart.getItems().keySet()));
            if ("VNPAY".equals(paymentMethod)) {
                session.setAttribute(SESSION_PENDING_VNPAY_ORDER_ID, order.getOrderID());
                return "redirect:" + vnPayService.createPaymentUrl(order, request.getRemoteAddr());
            }
            return "redirect:/orders/confirm/" + order.getOrderID();
        } catch (IllegalStateException | ResourceNotFoundException e) {
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("cart", cart);
            model.addAttribute("voucherCode", voucherCode);
            model.addAttribute("freeShipVoucherCode", freeShipVoucherCode);
            populateAddresses(user, model);
            populateCheckoutPreview(user, cart, model);
            return "order/checkout";
        }
    }

    @GetMapping("/lookup-customer")
    @ResponseBody
    public Map<String, Object> lookupCustomer(@RequestParam String q, Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        String kw = q != null ? q.trim() : "";
        if (kw.isEmpty()) {
            res.put("found", false);
            res.put("message", "Vui lòng nhập username, email hoặc SĐT");
            return res;
        }
        var opt = userRepository.findByUsername(kw)
                .or(() -> userRepository.findByEmail(kw))
                .or(() -> userRepository.findByPhone(kw));
        if (opt.isEmpty()) {
            res.put("found", false);
            res.put("message", "Không tìm thấy tài khoản khớp thông tin này");
            return res;
        }
        User target = opt.get();
        if (authentication != null && target.getUsername().equals(authentication.getName())) {
            res.put("found", false);
            res.put("message", "Đây là tài khoản của chính bạn, hãy nhập tài khoản khách hàng khác");
            return res;
        }
        res.put("found", true);
        res.put("displayName", target.getFullName() != null && !target.getFullName().isBlank() ? target.getFullName() : target.getUsername());
        res.put("phone", target.getPhone() != null ? target.getPhone() : "");
        return res;
    }

    @GetMapping("/voucher/check")
    @ResponseBody
    public Map<String, Object> checkVoucher(@RequestParam(required = false) String code,
                                            @RequestParam(required = false) String orderCode,
                                            @RequestParam(required = false) String freeShipCode,
                                            @RequestParam(required = false, defaultValue = "ORDER") String scope,
                                            HttpSession session, Authentication authentication) {
        Map<String, Object> result = new HashMap<>();
        Cart cart = resolveCheckoutCart(session);
        if (cart.getItems().isEmpty()) {
            result.put("valid", false);
            result.put("message", "Giỏ hàng đang trống");
            return result;
        }
        try {
            BigDecimal total = cart.getTotalAmount();
            BigDecimal shippingFee = ShippingFeeHelper.calculateShippingFee(total);
            boolean autoDetect = "AUTO".equalsIgnoreCase(scope);
            boolean checkBoth = "BOTH".equalsIgnoreCase(scope);
            boolean checkingFreeShip = Voucher.SCOPE_FREESHIP.equalsIgnoreCase(scope);

            String primaryOrderCode = (orderCode != null && !orderCode.isBlank()) ? orderCode.trim() : "";
            String primaryFreeShipCode = (freeShipCode != null && !freeShipCode.isBlank()) ? freeShipCode.trim() : "";
            String detectedScope = checkingFreeShip ? Voucher.SCOPE_FREESHIP : Voucher.SCOPE_ORDER;

            if (autoDetect) {
                String typed = code != null ? code.trim() : "";
                if (typed.isEmpty()) {
                    throw new IllegalStateException("Vui lòng nhập mã Voucher hoặc mã Free Ship");
                }
                Voucher found = voucherRepository != null
                        ? voucherRepository.findByCodeIgnoreCase(typed).orElse(null)
                        : null;
                if (found != null && found.isFreeShip()) {
                    checkingFreeShip = true;
                    detectedScope = Voucher.SCOPE_FREESHIP;
                    primaryFreeShipCode = typed;
                } else {
                    checkingFreeShip = false;
                    detectedScope = Voucher.SCOPE_ORDER;
                    primaryOrderCode = typed;
                }
            } else if (!checkBoth) {
                if (primaryOrderCode.isEmpty() && !checkingFreeShip && code != null && !code.isBlank()) {
                    primaryOrderCode = code.trim();
                }
                if (primaryFreeShipCode.isEmpty() && checkingFreeShip && code != null && !code.isBlank()) {
                    primaryFreeShipCode = code.trim();
                }
            }

            BigDecimal orderDiscount = BigDecimal.ZERO;
            Voucher appliedOrderVoucher = null;
            BigDecimal shippingDiscount = BigDecimal.ZERO;
            Voucher appliedFreeShipVoucher = null;

            if (checkBoth) {
                if (!primaryFreeShipCode.isEmpty()) {
                    appliedFreeShipVoucher = voucherService.validateForScope(primaryFreeShipCode, total, Voucher.SCOPE_FREESHIP);
                    shippingDiscount = voucherService.calculateShippingDiscount(appliedFreeShipVoucher, shippingFee);
                }
                if (!primaryOrderCode.isEmpty()) {
                    appliedOrderVoucher = voucherService.validateForScope(primaryOrderCode, total, Voucher.SCOPE_ORDER);
                    orderDiscount = voucherService.calculateDiscount(appliedOrderVoucher, total);
                }
                detectedScope = "BOTH";
            } else if (checkingFreeShip) {
                if (primaryFreeShipCode.isEmpty()) {
                    throw new IllegalStateException("Vui lòng nhập mã miễn phí vận chuyển");
                }
                appliedFreeShipVoucher = voucherService.validateForScope(primaryFreeShipCode, total, Voucher.SCOPE_FREESHIP);
                shippingDiscount = voucherService.calculateShippingDiscount(appliedFreeShipVoucher, shippingFee);

                if (!primaryOrderCode.isEmpty()) {
                    try {
                        appliedOrderVoucher = voucherService.validateForScope(primaryOrderCode, total, Voucher.SCOPE_ORDER);
                        orderDiscount = voucherService.calculateDiscount(appliedOrderVoucher, total);
                    } catch (IllegalStateException ignored) {}
                }
            } else {
                if (!primaryOrderCode.isEmpty()) {
                    appliedOrderVoucher = voucherService.validateForScope(primaryOrderCode, total, Voucher.SCOPE_ORDER);
                    orderDiscount = voucherService.calculateDiscount(appliedOrderVoucher, total);
                } else if (primaryFreeShipCode.isEmpty()) {
                    throw new IllegalStateException("Vui lòng nhập mã khuyến mãi");
                }

                if (!primaryFreeShipCode.isEmpty()) {
                    try {
                        appliedFreeShipVoucher = voucherService.validateForScope(primaryFreeShipCode, total, Voucher.SCOPE_FREESHIP);
                        shippingDiscount = voucherService.calculateShippingDiscount(appliedFreeShipVoucher, shippingFee);
                    } catch (IllegalStateException ignored) {}
                }
            }

            BigDecimal afterVoucher = total.subtract(orderDiscount).max(BigDecimal.ZERO);
            BigDecimal vipDiscount = BigDecimal.ZERO;
            if (authentication != null) {
                User u = userRepository.findByUsername(authentication.getName()).orElse(null);
                int vipPct = u != null ? u.getMemberDiscountPercent() : 0;
                if (vipPct > 0 && afterVoucher.compareTo(BigDecimal.ZERO) > 0) {
                    vipDiscount = afterVoucher.multiply(BigDecimal.valueOf(vipPct))
                            .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                            .divide(new BigDecimal("1000"), 0, java.math.RoundingMode.HALF_UP)
                            .multiply(new BigDecimal("1000"));
                }
            }

            BigDecimal finalShippingFee = shippingFee.subtract(shippingDiscount).max(BigDecimal.ZERO);
            BigDecimal finalTotal = afterVoucher.subtract(vipDiscount).max(BigDecimal.ZERO).add(finalShippingFee);

            String okMsg;
            if (checkBoth) {
                if (appliedFreeShipVoucher != null && appliedOrderVoucher != null) {
                    okMsg = "Áp dụng đồng thời Free Ship " + appliedFreeShipVoucher.getCode() + " & Voucher " + appliedOrderVoucher.getCode() + " thành công";
                } else if (appliedFreeShipVoucher != null) {
                    okMsg = "Áp dụng mã Free Ship " + appliedFreeShipVoucher.getCode() + " thành công";
                } else if (appliedOrderVoucher != null) {
                    okMsg = "Áp dụng mã " + appliedOrderVoucher.getCode() + " thành công";
                } else {
                    okMsg = "Đã bỏ chọn ưu đãi";
                }
            } else if (checkingFreeShip) {
                okMsg = "Áp dụng mã Free Ship " + appliedFreeShipVoucher.getCode() + " thành công";
            } else {
                okMsg = appliedOrderVoucher != null
                        ? ("Áp dụng mã " + appliedOrderVoucher.getCode() + " thành công")
                        : "Đã cập nhật ưu đãi";
            }

            result.put("valid", true);
            result.put("scope", detectedScope);
            result.put("orderCode", appliedOrderVoucher != null ? appliedOrderVoucher.getCode() : "");
            result.put("freeShipCode", appliedFreeShipVoucher != null ? appliedFreeShipVoucher.getCode() : "");
            result.put("message", okMsg);
            result.put("discount", orderDiscount);
            result.put("vipDiscount", vipDiscount);
            result.put("shippingFee", shippingFee);
            result.put("shippingDiscount", shippingDiscount);
            result.put("finalShippingFee", finalShippingFee);
            result.put("finalTotal", finalTotal);
        } catch (IllegalStateException e) {
            result.put("valid", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    private java.util.Set<String> collectPersonalVoucherCodes(User user) {
        java.util.Set<String> personalCodes = new java.util.HashSet<>();
        if (user == null || user.getUserID() == null) {
            return personalCodes;
        }
        if (tradeInRequestRepository != null) {
            for (TradeInRequest ti : tradeInRequestRepository.findByUser_UserIDOrderByCreatedAtDesc(user.getUserID())) {
                if (ti.getGeneratedVoucherCode() != null && !ti.getGeneratedVoucherCode().isBlank()) {
                    personalCodes.add(ti.getGeneratedVoucherCode().trim().toUpperCase(java.util.Locale.ROOT));
                }
            }
        }
        if (pointTransactionRepository != null) {
            for (PointTransaction tx : pointTransactionRepository.findByUser_UserIDOrderByCreatedAtDesc(user.getUserID())) {
                String desc = tx.getDescription() != null ? tx.getDescription().toUpperCase(java.util.Locale.ROOT) : "";
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b(FMEM|WHEEL|TRADEIN)-[A-Z0-9]+\\b").matcher(desc);
                while (m.find()) {
                    personalCodes.add(m.group());
                }
            }
        }
        return personalCodes;
    }

    private boolean isPrivateVoucherCode(String upperCode) {
        return upperCode.startsWith("TRADEIN-")
                || upperCode.startsWith("FMEM-")
                || upperCode.startsWith("WHEEL-");
    }

    /**
     * Lấy danh sách toàn bộ Voucher đang hoạt động trên trang quản trị (còn hạn, còn lượt)
     * kèm mức giảm dự kiến & điều kiện đơn tối thiểu cho giỏ hàng hiện tại (giao diện chọn Voucher kiểu Shopee).
     */
    @GetMapping("/voucher/available")
    @ResponseBody
    public Map<String, Object> listAvailableVouchers(HttpSession session, Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        Cart cart = resolveCheckoutCart(session);
        BigDecimal total = (cart.getTotalAmount() != null) ? cart.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal shippingFee = ShippingFeeHelper.calculateShippingFee(total);
        res.put("orderTotal", total);
        res.put("shippingFee", shippingFee);

        if (voucherRepository == null) {
            res.put("vouchers", List.of());
            res.put("eligibleCount", 0);
            res.put("totalCount", 0);
            res.put("freeShipVouchers", List.of());
            res.put("freeShipEligibleCount", 0);
            res.put("freeShipTotalCount", 0);
            return res;
        }

        User user = (authentication != null)
                ? userRepository.findByUsername(authentication.getName()).orElse(null)
                : null;
        java.util.Set<String> personalCodes = collectPersonalVoucherCodes(user);
        LocalDateTime now = LocalDateTime.now();
        java.time.format.DateTimeFormatter dateFmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        java.text.NumberFormat vnFmt = java.text.NumberFormat.getInstance(java.util.Locale.forLanguageTag("vi-VN"));
        vnFmt.setMaximumFractionDigits(0);

        List<Map<String, Object>> orderItems = new java.util.ArrayList<>();
        List<Map<String, Object>> freeShipItems = new java.util.ArrayList<>();
        for (Voucher v : voucherRepository.findAll()) {
            if (v == null || !Boolean.TRUE.equals(v.getActive()) || v.getCode() == null || v.getCode().isBlank()) {
                continue;
            }
            if (v.getStartDate() != null && now.isBefore(v.getStartDate())) continue;
            if (v.getEndDate() != null && now.isAfter(v.getEndDate())) continue;
            int used = v.getUsedCount() != null ? v.getUsedCount() : 0;
            int qty = v.getQuantity() != null ? v.getQuantity() : 0;
            if (used >= qty) continue;

            String upperCode = v.getCode().trim().toUpperCase(java.util.Locale.ROOT);
            boolean isPrivate = isPrivateVoucherCode(upperCode);
            if (isPrivate && !personalCodes.contains(upperCode)) {
                continue;
            }

            boolean isFreeShip = v.isFreeShip();
            BigDecimal minOrder = v.getMinOrderAmount() != null ? v.getMinOrderAmount() : BigDecimal.ZERO;
            boolean eligible = total.compareTo(BigDecimal.ZERO) > 0 && total.compareTo(minOrder) >= 0;
            BigDecimal estimatedDiscount = BigDecimal.ZERO;
            if (eligible) {
                BigDecimal calc = isFreeShip
                        ? voucherService.calculateShippingDiscount(v, shippingFee)
                        : voucherService.calculateDiscount(v, total);
                estimatedDiscount = calc != null ? calc : BigDecimal.ZERO;
            }
            BigDecimal missingAmount = eligible ? BigDecimal.ZERO : minOrder.subtract(total).max(BigDecimal.ZERO);

            String title;
            String subtitle;
            if (isFreeShip) {
                if ("PERCENT".equalsIgnoreCase(v.getDiscountType())) {
                    String pct = v.getDiscountValue() != null ? v.getDiscountValue().stripTrailingZeros().toPlainString() : "0";
                    title = "100".equals(pct) ? "Miễn phí vận chuyển 100%" : ("Giảm " + pct + "% phí vận chuyển");
                    subtitle = (v.getMaxDiscount() != null && v.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0)
                            ? ("Hỗ trợ tối đa " + vnFmt.format(v.getMaxDiscount()) + " ₫ phí ship")
                            : "Miễn phí toàn bộ phí vận chuyển";
                } else {
                    title = "Miễn phí vận chuyển đến " + vnFmt.format(v.getDiscountValue() != null ? v.getDiscountValue() : BigDecimal.ZERO) + " ₫";
                    subtitle = "Áp dụng riêng cho phí giao hàng (dùng chung được với Voucher đơn hàng)";
                }
            } else if ("PERCENT".equalsIgnoreCase(v.getDiscountType())) {
                String pct = v.getDiscountValue() != null ? v.getDiscountValue().stripTrailingZeros().toPlainString() : "0";
                title = "Giảm " + pct + "%";
                subtitle = (v.getMaxDiscount() != null && v.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0)
                        ? ("Giảm tối đa " + vnFmt.format(v.getMaxDiscount()) + " ₫")
                        : "Không giới hạn mức giảm tối đa";
            } else {
                title = "Giảm " + vnFmt.format(v.getDiscountValue() != null ? v.getDiscountValue() : BigDecimal.ZERO) + " ₫";
                subtitle = isPrivate ? "Ưu đãi độc quyền dành riêng cho tài khoản của bạn" : "Áp dụng cho toàn sàn FlareHub";
            }

            Map<String, Object> item = new java.util.LinkedHashMap<>();
            item.put("voucherId", v.getVoucherID());
            item.put("code", upperCode);
            item.put("voucherScope", v.getNormalizedScope());
            item.put("freeShip", isFreeShip);
            item.put("discountType", v.getDiscountType());
            item.put("discountValue", v.getDiscountValue());
            item.put("maxDiscount", v.getMaxDiscount());
            item.put("minOrderAmount", minOrder);
            item.put("quantity", qty);
            item.put("usedCount", used);
            item.put("remaining", Math.max(0, qty - used));
            item.put("endDateFormatted", v.getEndDate() != null ? v.getEndDate().format(dateFmt) : "Không giới hạn");
            item.put("personal", isPrivate);
            item.put("title", title);
            item.put("subtitle", subtitle);
            item.put("eligible", eligible);
            item.put("estimatedDiscount", estimatedDiscount);
            item.put("missingAmount", missingAmount);
            item.put("bestChoice", false);
            if (isFreeShip) {
                freeShipItems.add(item);
            } else {
                orderItems.add(item);
            }
        }

        java.util.Comparator<Map<String, Object>> voucherSorter = (a, b) -> {
            boolean ea = Boolean.TRUE.equals(a.get("eligible"));
            boolean eb = Boolean.TRUE.equals(b.get("eligible"));
            if (ea != eb) return ea ? -1 : 1;
            if (ea) {
                BigDecimal da = (BigDecimal) a.get("estimatedDiscount");
                BigDecimal db = (BigDecimal) b.get("estimatedDiscount");
                int cmp = db.compareTo(da);
                if (cmp != 0) return cmp;
            } else {
                BigDecimal ma = (BigDecimal) a.get("missingAmount");
                BigDecimal mb = (BigDecimal) b.get("missingAmount");
                int cmp = ma.compareTo(mb);
                if (cmp != 0) return cmp;
            }
            return String.valueOf(a.get("code")).compareTo(String.valueOf(b.get("code")));
        };
        orderItems.sort(voucherSorter);
        freeShipItems.sort(voucherSorter);

        int eligibleCount = 0;
        for (Map<String, Object> item : orderItems) {
            if (Boolean.TRUE.equals(item.get("eligible"))) {
                eligibleCount++;
                BigDecimal disc = (BigDecimal) item.get("estimatedDiscount");
                if (eligibleCount == 1 && disc.compareTo(BigDecimal.ZERO) > 0) {
                    item.put("bestChoice", true);
                }
            }
        }
        int fsEligibleCount = 0;
        for (Map<String, Object> item : freeShipItems) {
            if (Boolean.TRUE.equals(item.get("eligible"))) {
                fsEligibleCount++;
                BigDecimal disc = (BigDecimal) item.get("estimatedDiscount");
                if (fsEligibleCount == 1 && disc.compareTo(BigDecimal.ZERO) > 0) {
                    item.put("bestChoice", true);
                }
            }
        }

        res.put("vouchers", orderItems);
        res.put("eligibleCount", eligibleCount);
        res.put("totalCount", orderItems.size());
        res.put("freeShipVouchers", freeShipItems);
        res.put("freeShipEligibleCount", fsEligibleCount);
        res.put("freeShipTotalCount", freeShipItems.size());
        return res;
    }

    /**
     * Tự động tìm mã Voucher hợp lệ mang lại mức giảm giá cao nhất cho giỏ hàng hiện tại
     * (dùng cho AI Agent tự động điền mã ưu đãi trên trang Thanh toán).
     * Chỉ lấy các mã công khai của shop hoặc mã cá nhân (TRADEIN- / FMEM- / WHEEL-) thuộc chính khách hàng đang đăng nhập.
     */
    @GetMapping("/voucher/best")
    @ResponseBody
    public Map<String, Object> findBestVoucher(HttpSession session, Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        Cart cart = resolveCheckoutCart(session);
        if (cart.getItems().isEmpty() || voucherRepository == null) {
            res.put("found", false);
            return res;
        }

        BigDecimal total = cart.getTotalAmount() != null ? cart.getTotalAmount() : BigDecimal.ZERO;
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            res.put("found", false);
            return res;
        }

        User user = (authentication != null)
                ? userRepository.findByUsername(authentication.getName()).orElse(null)
                : null;
        java.util.Set<String> personalCodes = collectPersonalVoucherCodes(user);

        LocalDateTime now = LocalDateTime.now();
        Voucher bestVoucher = null;
        BigDecimal bestDiscount = BigDecimal.ZERO;

        for (Voucher v : voucherRepository.findAll()) {
            if (v == null || !Boolean.TRUE.equals(v.getActive()) || v.getCode() == null) continue;
            if (v.isFreeShip()) continue; // Mã Free Ship áp dụng ở ô riêng, không đưa vào mã giảm giá đơn hàng
            if (v.getStartDate() != null && now.isBefore(v.getStartDate())) continue;
            if (v.getEndDate() != null && now.isAfter(v.getEndDate())) continue;
            int used = v.getUsedCount() != null ? v.getUsedCount() : 0;
            int qty = v.getQuantity() != null ? v.getQuantity() : 0;
            if (used >= qty) continue;
            if (v.getMinOrderAmount() != null && total.compareTo(v.getMinOrderAmount()) < 0) continue;

            String upperCode = v.getCode().trim().toUpperCase(java.util.Locale.ROOT);
            if (isPrivateVoucherCode(upperCode) && !personalCodes.contains(upperCode)) {
                continue;
            }

            BigDecimal disc = voucherService.calculateDiscount(v, total);
            if (disc != null && disc.compareTo(bestDiscount) > 0) {
                bestDiscount = disc;
                bestVoucher = v;
            }
        }

        if (bestVoucher == null || bestDiscount.compareTo(BigDecimal.ZERO) <= 0) {
            res.put("found", false);
            return res;
        }

        res.put("found", true);
        res.put("code", bestVoucher.getCode().trim().toUpperCase(java.util.Locale.ROOT));
        res.put("discount", bestDiscount);
        res.put("message", "Tìm thấy mã ưu đãi tốt nhất " + bestVoucher.getCode()
                + " (giảm " + String.format("%,.0f", bestDiscount) + " ₫)");
        return res;
    }

    @GetMapping("/confirm/{id}")
    public String confirmCheckoutPage(@PathVariable Integer id,
                                      Authentication authentication,
                                      Model model,
                                      RedirectAttributes ra) {
        User user = getCurrentUser(authentication);
        Order order;
        try {
            order = orderService.getById(id);
        } catch (ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy đơn hàng #" + id);
            return "redirect:/orders/history";
        }
        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(user.getUserID());
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(user.getUserID());
        if (!isOwner && !isOrderer) {
            ra.addFlashAttribute("errorMessage", "Bạn không có quyền truy cập đơn hàng #" + id);
            return "redirect:/orders/history";
        }
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            ra.addFlashAttribute("errorMessage", "Đơn hàng #" + id + " đã bị hủy do bạn rời hoặc đóng trang đặt hàng.");
            return "redirect:/orders/history";
        }
        if (Boolean.TRUE.equals(order.getCheckoutConfirmed())) {
            return "redirect:/orders/" + id;
        }
        Payment payment = paymentRepository.findByOrder_OrderID(id);
        model.addAttribute("order", order);
        model.addAttribute("payment", payment);
        return "order/confirm-cod";
    }

    @PostMapping("/confirm/{id}/complete")
    public String completeCheckoutOrder(@PathVariable Integer id,
                                        HttpSession session,
                                        Authentication authentication,
                                        RedirectAttributes ra) {
        session.removeAttribute(SESSION_PENDING_CHECKOUT_ORDER_ID);
        session.removeAttribute(SESSION_PENDING_VNPAY_ORDER_ID);
        User user = getCurrentUser(authentication);
        try {
            orderService.confirmCheckoutOrder(id, user.getUserID());
            removePurchasedItemsFromCart(session);
            ra.addFlashAttribute("successMessage",
                    "Đặt hàng thành công đơn #" + id + "! Đơn hàng đã chuyển sang trạng thái Chờ xác nhận.");
        } catch (IllegalStateException | ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/orders/history";
    }

    @PostMapping("/confirm/{id}/cancel")
    public String cancelPendingCheckoutOrder(@PathVariable Integer id,
                                             HttpSession session,
                                             Authentication authentication,
                                             RedirectAttributes ra) {
        session.removeAttribute(SESSION_PENDING_CHECKOUT_ORDER_ID);
        session.removeAttribute(SESSION_PENDING_VNPAY_ORDER_ID);
        session.removeAttribute(SESSION_PENDING_ORDER_SELECTED_KEYS);
        User user = getCurrentUser(authentication);
        boolean discarded = orderService.discardUnconfirmedOrder(id, user.getUserID());
        if (discarded) {
            ra.addFlashAttribute("cartError", "Bạn đã hủy thao tác đặt hàng — các sản phẩm vẫn được giữ nguyên trong giỏ hàng.");
        }
        return "redirect:/cart";
    }

    @PostMapping("/confirm/{id}/abandon")
    @ResponseBody
    public Map<String, Object> abandonPendingCheckoutOrder(@PathVariable Integer id,
                                                           HttpSession session,
                                                           Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        session.removeAttribute(SESSION_PENDING_CHECKOUT_ORDER_ID);
        session.removeAttribute(SESSION_PENDING_VNPAY_ORDER_ID);
        if (authentication == null) {
            res.put("cancelled", false);
            return res;
        }
        User user = getCurrentUser(authentication);
        try {
            Order order = orderService.getById(id);
            boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(user.getUserID());
            boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(user.getUserID());
            if (isOwner || isOrderer) {
                boolean cancelled = orderService.cancelAbandonedCheckoutOrder(id,
                        "Tự động hủy đơn do khách thoát trang hoặc tắt tab web khi chưa hoàn tất xác nhận đặt hàng.");
                res.put("cancelled", cancelled);
                return res;
            }
        } catch (ResourceNotFoundException ignored) {
        }
        res.put("cancelled", false);
        return res;
    }

    /**
     * Endpoint nhẹ để trang Lịch sử đơn hàng, Chi tiết hóa đơn & Header của khách hàng
     * tự động cập nhật trạng thái ngay khi Admin/STAFF xác nhận, giao hàng, hoàn tất hoặc hủy đơn (không cần F5).
     */
    @GetMapping("/live-signature")
    @ResponseBody
    public Map<String, Object> customerOrdersLiveSignature(@RequestParam(required = false) Integer orderId,
                                                           @RequestParam(required = false, defaultValue = "MY") String scope,
                                                           Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        if (authentication == null || !authentication.isAuthenticated()) {
            res.put("signature", "anon");
            res.put("pendingDeliveryConfirmCount", 0);
            return res;
        }
        User user = getCurrentUser(authentication);
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_STAFF"));

        List<Order> orders = (isAdmin && "SYSTEM".equalsIgnoreCase(scope))
                ? orderService.getAllPrioritized()
                : orderService.getOrdersByUser(user.getUserID());

        StringBuilder sig = new StringBuilder();
        int pendingDeliveryConfirmCount = 0;
        for (Order o : orders) {
            if ("COMPLETED".equalsIgnoreCase(o.getStatus())
                    && (o.getDeliveryConfirmationStatus() == null
                    || "PENDING_CONFIRM".equalsIgnoreCase(o.getDeliveryConfirmationStatus()))) {
                pendingDeliveryConfirmCount++;
            }
            sig.append(o.getOrderID())
                    .append(':')
                    .append(o.getStatus())
                    .append(':')
                    .append(o.getDeliveryConfirmationStatus() != null ? o.getDeliveryConfirmationStatus() : "")
                    .append(':')
                    .append(o.getVatStatus() != null ? o.getVatStatus() : "")
                    .append(':')
                    .append(o.getDeliveryIssueNote() != null ? o.getDeliveryIssueNote().hashCode() : 0)
                    .append(';');
        }

        if (orderId != null) {
            Payment pay = paymentRepository.findByOrder_OrderID(orderId);
            List<OrderStatusHistory> hist = orderService.getOrderHistories(orderId);
            sig.append("|detail:")
                    .append(pay != null ? pay.getStatus() : "")
                    .append(':')
                    .append(hist != null ? hist.size() : 0);
        }

        res.put("signature", orders.size() + "-" + pendingDeliveryConfirmCount + "-" + Integer.toHexString(sig.toString().hashCode()));
        res.put("orderCount", orders.size());
        res.put("pendingDeliveryConfirmCount", pendingDeliveryConfirmCount);
        return res;
    }

    @GetMapping("/history")
    public String history(@RequestParam(required = false, defaultValue = "ALL") String status,
                          @RequestParam(required = false) String keyword,
                          @RequestParam(required = false, defaultValue = "MY") String scope,
                          @RequestParam(defaultValue = "1") int page,
                          @RequestParam(defaultValue = "10") int size,
                          Authentication authentication, Model model) {
        User user = getCurrentUser(authentication);
        orderService.cancelAbandonedCheckoutOrdersForUser(user.getUserID(),
                "Tự động hủy do khách thoát hoặc đóng trình duyệt trước khi hoàn tất đặt hàng.");
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_STAFF"));

        List<Order> baseOrders;
        if (isAdmin && "SYSTEM".equalsIgnoreCase(scope)) {
            baseOrders = orderService.getAllPrioritized();
        } else {
            baseOrders = orderService.getOrdersByUser(user.getUserID());
        }

        List<Order> orders = baseOrders;

        // Lọc theo trạng thái
        if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status.trim())) {
            String s = status.trim().toUpperCase();
            orders = orders.stream().filter(o -> s.equalsIgnoreCase(o.getStatus())).toList();
        }

        // Lọc theo từ khóa (Mã đơn hoặc Tên sản phẩm)
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim().toLowerCase();
            if (kw.startsWith("#")) {
                kw = kw.substring(1).trim();
            }
            final String fKw = kw;
            orders = orders.stream().filter(o -> {
                if (String.valueOf(o.getOrderID()).contains(fKw)) {
                    return true;
                }
                if (o.getOrderDetails() != null) {
                    for (OrderDetail d : o.getOrderDetails()) {
                        if (d.getProduct() != null && d.getProduct().getName() != null &&
                                d.getProduct().getName().toLowerCase().contains(fKw)) {
                            return true;
                        }
                    }
                }
                return false;
            }).toList();
        }

        // Đếm số lượng theo trạng thái cho các tab
        long allCount = baseOrders.size();
        long pendingConfirmationCount = baseOrders.stream().filter(o -> "PENDING_CONFIRMATION".equalsIgnoreCase(o.getStatus())).count();
        long pendingCount = baseOrders.stream().filter(o -> "PENDING".equalsIgnoreCase(o.getStatus())).count();
        long shippingCount = baseOrders.stream().filter(o -> "SHIPPING".equalsIgnoreCase(o.getStatus())).count();
        long completedCount = baseOrders.stream().filter(o -> "COMPLETED".equalsIgnoreCase(o.getStatus())).count();
        long cancelledCount = baseOrders.stream().filter(o -> "CANCELLED".equalsIgnoreCase(o.getStatus())).count();

        PaginationUtil.PageResult<Order> pageResult = PaginationUtil.paginate(orders, page, size);

        model.addAttribute("orders", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("currentStatus", status != null ? status.toUpperCase() : "ALL");
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("scope", scope != null ? scope.toUpperCase() : "MY");
        model.addAttribute("isAdmin", isAdmin);

        model.addAttribute("allCount", allCount);
        model.addAttribute("pendingConfirmationCount", pendingConfirmationCount);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("shippingCount", shippingCount);
        model.addAttribute("completedCount", completedCount);
        model.addAttribute("cancelledCount", cancelledCount);
        model.addAttribute("reviewedProductIds", loadReviewedProductIds(user.getUserID(), pageResult.content()));

        return "order/history";
    }

    @PostMapping("/{id}/confirm-delivery")
    public String confirmDelivery(@PathVariable Integer id,
                                  @RequestParam boolean received,
                                  @RequestParam(required = false) String issueNote,
                                  @RequestParam(required = false, defaultValue = "history") String redirectTo,
                                  Authentication authentication,
                                  RedirectAttributes ra) {
        User user = getCurrentUser(authentication);
        try {
            orderService.confirmDeliveryByCustomer(id, user.getUserID(), received, issueNote);
            if (received) {
                ra.addFlashAttribute("successMessage",
                        "Cảm ơn bạn đã xác nhận ĐÃ NHẬN ĐƯỢC HÀNG cho đơn #" + id + "! Bạn có thể bấm nút \"Đánh giá sản phẩm\" ngay bên cạnh hóa đơn để chia sẻ cảm nhận.");
            } else {
                ra.addFlashAttribute("errorMessage",
                        "Đã ghi nhận thông báo CHƯA NHẬN ĐƯỢC HÀNG cho đơn #" + id + ". Quản trị viên & bộ phận CSKH FlareHub sẽ kiểm tra và liên hệ hỗ trợ bạn ngay!");
            }
        } catch (IllegalStateException | ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        if ("detail".equalsIgnoreCase(redirectTo)) {
            return "redirect:/orders/" + id;
        }
        return "redirect:/orders/history?status=COMPLETED";
    }

    private java.util.Set<Integer> loadReviewedProductIds(Integer userId, List<Order> orders) {
        java.util.Set<Integer> reviewed = new java.util.HashSet<>();
        if (productReviewRepository == null || userId == null || orders == null) return reviewed;
        for (Order o : orders) {
            if (o.getOrderDetails() == null) continue;
            for (OrderDetail d : o.getOrderDetails()) {
                if (d.getProduct() != null && d.getProduct().getProductID() != null) {
                    Integer pid = d.getProduct().getProductID();
                    if (!reviewed.contains(pid)
                            && productReviewRepository.existsByUser_UserIDAndProduct_ProductID(userId, pid)) {
                        reviewed.add(pid);
                    }
                }
            }
        }
        return reviewed;
    }

    @PostMapping("/{id}/cancel")
    public String cancelOrder(@PathVariable Integer id,
                              @RequestParam(required = false) String reason,
                              @RequestParam(required = false, defaultValue = "history") String redirectTo,
                              Authentication authentication,
                              RedirectAttributes ra) {
        User user = getCurrentUser(authentication);
        try {
            orderService.cancelByCustomer(id, user.getUserID(), reason);
            ra.addFlashAttribute("successMessage", "Đã hủy đơn hàng #" + id + " thành công!");
        } catch (IllegalStateException | ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        if ("detail".equalsIgnoreCase(redirectTo)) {
            return "redirect:/orders/" + id;
        }
        return "redirect:/orders/history";
    }

    @GetMapping("/{id}")
    public String orderDetail(@PathVariable Integer id,
                              Authentication authentication,
                              Model model,
                              RedirectAttributes ra) {
        User user = getCurrentUser(authentication);
        orderService.cancelAbandonedCheckoutOrdersForUser(user.getUserID(),
                "Tự động hủy do khách thoát hoặc đóng trình duyệt trước khi hoàn tất đặt hàng.");
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_STAFF"));

        Order order;
        try {
            order = orderService.getById(id);
        } catch (ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy đơn hàng #" + id);
            return "redirect:/orders/history";
        }

        // Kiểm tra quyền hạn: khách hàng sở hữu hoặc khách đặt hộ chỉ xem đơn liên quan; admin/nhân viên xem được tất cả
        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(user.getUserID());
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(user.getUserID());
        if (!isAdmin && !isOwner && !isOrderer) {
            ra.addFlashAttribute("errorMessage", "Bạn không có quyền xem hóa đơn của đơn hàng #" + id);
            return "redirect:/orders/history";
        }

        Payment payment = paymentRepository.findByOrder_OrderID(id);
        List<OrderStatusHistory> histories = orderService.getOrderHistories(id);

        BigDecimal subtotal = BigDecimal.ZERO;
        if (order.getOrderDetails() != null) {
            for (OrderDetail d : order.getOrderDetails()) {
                if (d.getPrice() != null && d.getQuantity() != null) {
                    subtotal = subtotal.add(d.getPrice().multiply(BigDecimal.valueOf(d.getQuantity())));
                }
            }
        }

        InvoiceHelper.InvoiceDocument invoiceDoc = InvoiceHelper.buildDocument(
                order, payment, resolveStoreSetting(), order.hasVatInvoiceRequest() ? "vat" : "retail");

        model.addAttribute("order", order);
        model.addAttribute("payment", payment);
        model.addAttribute("histories", histories);
        model.addAttribute("subtotal", subtotal);
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("invoiceDoc", invoiceDoc);
        model.addAttribute("reviewedProductIds", loadReviewedProductIds(user.getUserID(), List.of(order)));
        populateDefaultVatProfile(order.getUser() != null ? order.getUser() : user, order.getShippingAddress(), model);

        return "order/detail";
    }

    @GetMapping("/vat/lookup-tax")
    @ResponseBody
    public Map<String, Object> lookupTaxCode(@RequestParam String taxCode) {
        return InvoiceHelper.lookupTaxCodeInfo(taxCode);
    }

    @PostMapping("/{id}/vat-request")
    public String requestVatInvoice(@PathVariable Integer id,
                                    @RequestParam String vatCompanyName,
                                    @RequestParam String vatTaxCode,
                                    @RequestParam(required = false) String vatAddress,
                                    @RequestParam(required = false) String vatEmail,
                                    @RequestParam(required = false) String vatBuyerName,
                                    @RequestParam(required = false, defaultValue = "detail") String redirectTo,
                                    Authentication authentication,
                                    RedirectAttributes ra) {
        User user = getCurrentUser(authentication);
        boolean isAdminOrStaff = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_STAFF"));

        Order order;
        try {
            order = orderService.getById(id);
        } catch (ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy đơn hàng #" + id);
            return "redirect:/orders/history";
        }

        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(user.getUserID());
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(user.getUserID());
        if (!isAdminOrStaff && !isOwner && !isOrderer) {
            ra.addFlashAttribute("errorMessage", "Bạn không có quyền yêu cầu xuất hóa đơn đỏ cho đơn hàng #" + id);
            return "redirect:/orders/history";
        }

        try {
            String actorName = (user.getFullName() != null && !user.getFullName().isBlank())
                    ? user.getFullName() : user.getUsername();
            Order updated = orderService.updateVatInvoice(id, vatCompanyName, vatTaxCode, vatAddress, vatEmail, vatBuyerName, actorName);
            if (updated.isVatInvoiceIssued()) {
                ra.addFlashAttribute("successMessage",
                        "Đã phát hành & ký số Hóa đơn đỏ VAT (Số HĐ: " + updated.getVatInvoiceNumber()
                                + ") cho " + updated.getVatCompanyName() + ". Bạn có thể xem, in PDF hoặc tải file XML chuẩn Thuế ngay!");
            } else {
                ra.addFlashAttribute("successMessage",
                        "Đã tiếp nhận yêu cầu xuất Hóa đơn đỏ VAT cho " + updated.getVatCompanyName()
                                + " (MST: " + updated.getVatTaxCode() + "). Hóa đơn sẽ tự động phát hành ngay khi đơn giao thành công hoặc bộ phận kế toán ký duyệt.");
            }
        } catch (IllegalStateException | ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        if ("invoice".equalsIgnoreCase(redirectTo)) {
            return "redirect:/orders/" + id + "/invoice?type=vat";
        }
        return "redirect:/orders/" + id;
    }

    @GetMapping("/{id}/invoice")
    public String viewOfficialInvoice(@PathVariable Integer id,
                                      @RequestParam(required = false) String type,
                                      Authentication authentication,
                                      Model model,
                                      RedirectAttributes ra) {
        User user = getCurrentUser(authentication);
        boolean isAdminOrStaff = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_STAFF"));

        Order order;
        try {
            order = orderService.getById(id);
        } catch (ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy đơn hàng #" + id);
            return "redirect:/orders/history";
        }

        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(user.getUserID());
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(user.getUserID());
        if (!isAdminOrStaff && !isOwner && !isOrderer) {
            ra.addFlashAttribute("errorMessage", "Bạn không có quyền xem hóa đơn của đơn hàng #" + id);
            return "redirect:/orders/history";
        }

        Payment payment = paymentRepository.findByOrder_OrderID(id);
        InvoiceHelper.InvoiceDocument doc = InvoiceHelper.buildDocument(order, payment, resolveStoreSetting(), type);

        model.addAttribute("order", order);
        model.addAttribute("payment", payment);
        model.addAttribute("doc", doc);
        model.addAttribute("isAdminView", false);
        model.addAttribute("backUrl", "/orders/" + id);
        model.addAttribute("xmlUrl", "/orders/" + id + "/invoice/xml" + (doc.vatMode() ? "?type=vat" : "?type=retail"));
        model.addAttribute("switchBaseUrl", "/orders/" + id + "/invoice");
        return "order/invoice";
    }

    @GetMapping("/{id}/invoice/xml")
    public ResponseEntity<byte[]> downloadInvoiceXml(@PathVariable Integer id,
                                                     @RequestParam(required = false) String type,
                                                     Authentication authentication) {
        User user = getCurrentUser(authentication);
        boolean isAdminOrStaff = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_STAFF"));

        Order order = orderService.getById(id);
        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(user.getUserID());
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(user.getUserID());
        if (!isAdminOrStaff && !isOwner && !isOrderer) {
            return ResponseEntity.status(403).build();
        }

        Payment payment = paymentRepository.findByOrder_OrderID(id);
        InvoiceHelper.InvoiceDocument doc = InvoiceHelper.buildDocument(order, payment, resolveStoreSetting(), type);
        String xml = InvoiceHelper.buildElectronicInvoiceXml(doc);
        byte[] payload = xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String fileName = "HoaDonDienTu_" + doc.serialNo() + "_" + doc.invoiceNumber() + ".xml";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType("application/xml; charset=UTF-8"))
                .body(payload);
    }

    @PostMapping("/{id}/reorder")
    public String reorder(@PathVariable Integer id,
                          Authentication authentication,
                          HttpSession session,
                          RedirectAttributes ra) {
        User user = getCurrentUser(authentication);
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_STAFF"));

        Order order;
        try {
            order = orderService.getById(id);
        } catch (ResourceNotFoundException e) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy đơn hàng #" + id);
            return "redirect:/orders/history";
        }

        boolean isOwner = order.getUser() != null && order.getUser().getUserID().equals(user.getUserID());
        boolean isOrderer = order.getOrderedByUser() != null && order.getOrderedByUser().getUserID().equals(user.getUserID());
        if (!isAdmin && !isOwner && !isOrderer) {
            ra.addFlashAttribute("errorMessage", "Bạn không có quyền thao tác với đơn hàng này");
            return "redirect:/orders/history";
        }

        if (!"COMPLETED".equals(order.getStatus()) && !"CANCELLED".equals(order.getStatus())) {
            ra.addFlashAttribute("errorMessage", "Chỉ có thể mua lại đơn hàng đã hoàn thành hoặc đã hủy");
            return "redirect:/orders/" + id;
        }

        Cart cart = (Cart) session.getAttribute("cart");
        if (cart == null) {
            cart = new Cart();
            session.setAttribute("cart", cart);
        }

        int addedCount = 0;
        if (order.getOrderDetails() != null) {
            for (OrderDetail d : order.getOrderDetails()) {
                Product p = d.getProduct();
                if (p != null && !Boolean.FALSE.equals(p.getIsActive())) {
                    int qty = d.getQuantity() != null && d.getQuantity() > 0 ? d.getQuantity() : 1;
                    if (p.getStock() != null && p.getStock() > 0) {
                        qty = Math.min(qty, p.getStock());
                    }
                    BigDecimal price = d.getPrice() != null ? d.getPrice() : p.getPrice();
                    CartItem item = new CartItem(
                            p.getProductID(),
                            d.getVariantID(),
                            p.getName(),
                            d.getVariantInfo(),
                            price,
                            qty,
                            p.getImageURL()
                    );
                    cart.addItem(item);
                    addedCount++;
                }
            }
        }

        if (addedCount > 0) {
            ra.addFlashAttribute("successMessage", "Đã thêm " + addedCount + " sản phẩm vào giỏ hàng");
            return "redirect:/cart";
        } else {
            ra.addFlashAttribute("errorMessage", "Không thể thêm sản phẩm vào giỏ hàng do sản phẩm đã hết hàng hoặc không tồn tại");
            return "redirect:/orders/history";
        }
    }
}
