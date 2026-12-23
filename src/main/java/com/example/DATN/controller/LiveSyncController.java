package com.example.DATN.controller;

import com.example.DATN.entity.*;
import com.example.DATN.repository.*;
import com.example.DATN.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Trung tâm Live-Sync nhẹ (trả về chữ ký trạng thái JSON) cho toàn bộ trang Khách hàng và Quản trị,
 * giúp hai phía tự động đồng bộ DOM mượt mà theo thời gian thực mà không cần tải lại trang.
 */
@RestController
public class LiveSyncController {

    @Autowired(required = false) private UserRepository userRepository;
    @Autowired(required = false) private WarrantyRequestRepository warrantyRequestRepository;
    @Autowired(required = false) private InstallationBookingRepository installationBookingRepository;
    @Autowired(required = false) private TradeInRequestRepository tradeInRequestRepository;
    @Autowired(required = false) private PointTransactionRepository pointTransactionRepository;
    @Autowired(required = false) private ProductRepository productRepository;
    @Autowired(required = false) private CategoryRepository categoryRepository;
    @Autowired(required = false) private FlashSaleRepository flashSaleRepository;
    @Autowired(required = false) private ImportReceiptRepository importReceiptRepository;
    @Autowired(required = false) private StockHistoryRepository stockHistoryRepository;
    @Autowired(required = false) private OrderService orderService;
    @Autowired(required = false) private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Autowired(required = false) private VoucherRepository voucherRepository;

    private User currentUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken || userRepository == null) {
            return null;
        }
        return userRepository.findByUsername(auth.getName()).orElse(null);
    }

    private Map<String, Object> sig(String raw) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("signature", Integer.toHexString(raw.hashCode()) + "-" + raw.length());
        return res;
    }

    // ==================== CUSTOMER LIVE-SYNC ====================

    @GetMapping("/api/live-sync/warranty")
    public Map<String, Object> customerWarrantySig(@RequestParam(required = false) String query, Authentication auth) {
        StringBuilder sb = new StringBuilder("wr:");
        User user = currentUser(auth);
        if (warrantyRequestRepository != null) {
            List<WarrantyRequest> list = (query != null && !query.isBlank())
                    ? warrantyRequestRepository.findByCustomerPhoneContainingOrderByCreatedAtDesc(query.replaceAll("[^0-9]", ""))
                    : (user != null ? warrantyRequestRepository.findByUser_UserIDOrderByCreatedAtDesc(user.getUserID()) : List.of());
            for (WarrantyRequest w : list) {
                sb.append(w.getWarrantyID()).append(':').append(w.getStatus()).append(':')
                        .append(w.getAdminNote() != null ? w.getAdminNote().hashCode() : 0).append(';');
            }
        }
        if (user != null && orderService != null) {
            for (Order o : orderService.getOrdersByUser(user.getUserID())) {
                if ("COMPLETED".equalsIgnoreCase(o.getStatus())) {
                    sb.append('O').append(o.getOrderID()).append(';');
                }
            }
        }
        return sig(sb.toString());
    }

    @GetMapping("/api/live-sync/installation")
    public Map<String, Object> customerInstallSig(@RequestParam(required = false) String phone, Authentication auth) {
        StringBuilder sb = new StringBuilder("ins:");
        User user = currentUser(auth);
        if (installationBookingRepository != null) {
            List<InstallationBooking> list = (phone != null && !phone.isBlank())
                    ? installationBookingRepository.findByCustomerPhoneContainingOrderByCreatedAtDesc(phone.trim())
                    : (user != null ? installationBookingRepository.findByUser_UserIDOrderByCreatedAtDesc(user.getUserID()) : List.of());
            for (InstallationBooking b : list) {
                sb.append(b.getBookingID()).append(':').append(b.getStatus()).append(':')
                        .append(b.getTechnicianName()).append(':')
                        .append(b.getAdminNote() != null ? b.getAdminNote().hashCode() : 0).append(';');
            }
        }
        return sig(sb.toString());
    }

    @GetMapping("/api/live-sync/trade-in")
    public Map<String, Object> customerTradeInSig(@RequestParam(required = false) String phone, Authentication auth) {
        StringBuilder sb = new StringBuilder("ti:");
        User user = currentUser(auth);
        if (tradeInRequestRepository != null) {
            List<TradeInRequest> list = (user != null)
                    ? tradeInRequestRepository.findByUser_UserIDOrderByCreatedAtDesc(user.getUserID())
                    : ((phone != null && !phone.isBlank()) ? tradeInRequestRepository.findByCustomerPhoneOrderByCreatedAtDesc(phone.trim()) : List.of());
            for (TradeInRequest r : list) {
                sb.append(r.getTradeInID()).append(':').append(r.getStatus()).append(':')
                        .append(r.getTotalTradeInOffer()).append(':')
                        .append(r.getGeneratedVoucherCode()).append(':')
                        .append(r.getAdminNote() != null ? r.getAdminNote().hashCode() : 0).append(';');
            }
        }
        return sig(sb.toString());
    }

    @GetMapping("/api/live-sync/loyalty")
    public Map<String, Object> customerLoyaltySig(Authentication auth) {
        StringBuilder sb = new StringBuilder("loy:");
        User user = currentUser(auth);
        if (user != null) {
            sb.append(user.getSafeLoyaltyPoints()).append('|')
                    .append(user.getSafeLifetimePoints()).append('|')
                    .append(user.getSafeCheckInStreak()).append('|')
                    .append(user.getLastCheckInDate()).append('|')
                    .append(user.getLastSpinDate()).append('|');
            if (pointTransactionRepository != null) {
                List<PointTransaction> txs = pointTransactionRepository.findByUser_UserIDOrderByCreatedAtDesc(user.getUserID());
                sb.append(txs.size()).append(':').append(txs.isEmpty() ? 0 : txs.get(0).getTransactionID());
            }
        }
        return sig(sb.toString());
    }

    // ==================== ADMIN LIVE-SYNC ====================

    @GetMapping("/admin/live-sync/{module}")
    public Map<String, Object> adminModuleSig(@PathVariable String module) {
        StringBuilder sb = new StringBuilder(module).append(':');
        switch (module.toLowerCase()) {
            case "warranty" -> {
                if (warrantyRequestRepository != null) {
                    for (WarrantyRequest w : warrantyRequestRepository.findAllByOrderByCreatedAtDesc()) {
                        sb.append(w.getWarrantyID()).append(':').append(w.getStatus()).append(':')
                                .append(w.getAdminNote() != null ? w.getAdminNote().hashCode() : 0).append(';');
                    }
                }
            }
            case "installation" -> {
                if (installationBookingRepository != null) {
                    for (InstallationBooking b : installationBookingRepository.findAllByOrderByCreatedAtDesc()) {
                        sb.append(b.getBookingID()).append(':').append(b.getStatus()).append(':')
                                .append(b.getTechnicianName()).append(':')
                                .append(b.getAdminNote() != null ? b.getAdminNote().hashCode() : 0).append(';');
                    }
                }
            }
            case "trade-in" -> {
                if (tradeInRequestRepository != null) {
                    for (TradeInRequest r : tradeInRequestRepository.findAllByOrderByCreatedAtDesc()) {
                        sb.append(r.getTradeInID()).append(':').append(r.getStatus()).append(':')
                                .append(r.getTotalTradeInOffer()).append(':').append(r.getGeneratedVoucherCode()).append(';');
                    }
                }
            }
            case "loyalty" -> {
                if (userRepository != null) {
                    for (User u : userRepository.findAll()) {
                        sb.append(u.getUserID()).append(':').append(u.getSafeLoyaltyPoints())
                                .append(':').append(u.getSafeLifetimePoints()).append(';');
                    }
                }
                if (pointTransactionRepository != null) {
                    sb.append("|tx:").append(pointTransactionRepository.count());
                }
            }
            case "inventory" -> {
                if (productRepository != null) {
                    for (Product p : productRepository.findAll()) {
                        sb.append(p.getProductID()).append(':').append(p.getTotalVariantStock()).append(';');
                    }
                }
                if (importReceiptRepository != null) {
                    sb.append("|rec:").append(importReceiptRepository.count());
                }
                if (stockHistoryRepository != null) {
                    sb.append("|hist:").append(stockHistoryRepository.count());
                }
            }
            case "revenue", "bestsellers" -> {
                if (orderService != null) {
                    for (Order o : orderService.getAllPrioritized()) {
                        if (!o.isVisibleInAdmin()) continue;
                        sb.append(o.getOrderID()).append(':').append(o.getStatus()).append(':').append(o.getTotalAmount()).append(';');
                    }
                }
            }
            case "agent-center" -> {
                if (orderStatusHistoryRepository != null) {
                    sb.append("h:").append(orderStatusHistoryRepository.count());
                }
                if (orderService != null) {
                    sb.append("|o:").append(orderService.getAllPrioritized().size());
                }
            }
            case "flash-sales" -> {
                if (flashSaleRepository != null) {
                    for (FlashSale fs : flashSaleRepository.findAll()) {
                        sb.append(fs.getFlashSaleID()).append(':').append(fs.getActive())
                                .append(':').append(fs.getSoldSlots()).append(':').append(fs.getSalePrice()).append(';');
                    }
                }
            }
            case "products" -> {
                if (categoryRepository != null) {
                    sb.append("c:").append(categoryRepository.count()).append('|');
                }
                if (productRepository != null) {
                    for (Product p : productRepository.findAll()) {
                        sb.append(p.getProductID()).append(':').append(p.getIsActive())
                                .append(':').append(p.getPrice()).append(':').append(p.getTotalVariantStock()).append(';');
                    }
                }
            }
            case "vouchers" -> {
                if (voucherRepository != null) {
                    for (Voucher v : voucherRepository.findAll()) {
                        sb.append(v.getVoucherID()).append(':').append(v.getCode()).append(':')
                                .append(v.getActive()).append(':').append(v.getUsedCount()).append(':')
                                .append(v.getQuantity()).append(';');
                    }
                }
            }
            default -> sb.append("idle");
        }
        return sig(sb.toString());
    }
}
