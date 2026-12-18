/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.example.DATN.controller.admin;

/**
 *
 * @author LENOVO
 */
import com.example.DATN.entity.AdminActionLog;
import com.example.DATN.entity.ProductReview;
import com.example.DATN.repository.AdminActionLogRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.util.PaginationUtil;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/admin/reviews")
public class AdminReviewController {

    private final ProductReviewRepository reviewRepository;
    private final AdminActionLogRepository adminActionLogRepository;

    public AdminReviewController(ProductReviewRepository reviewRepository,
                                 AdminActionLogRepository adminActionLogRepository) {
        this.reviewRepository = reviewRepository;
        this.adminActionLogRepository = adminActionLogRepository;
    }

    @GetMapping("/live-signature")
    @ResponseBody
    public java.util.Map<String, Object> liveSignature() {
        List<ProductReview> allReviews = reviewRepository.findAllByOrderByCreatedDateDesc();
        StringBuilder sb = new StringBuilder();
        int latestId = 0;
        for (ProductReview r : allReviews) {
            int rid = r.getReviewID() != null ? r.getReviewID() : 0;
            if (rid > latestId) latestId = rid;
            sb.append(rid).append(':').append(r.getRating()).append(':')
                    .append(r.getComment() != null ? r.getComment().hashCode() : 0).append(';');
        }
        java.util.Map<String, Object> res = new java.util.LinkedHashMap<>();
        res.put("signature", allReviews.size() + "-" + latestId + "-" + Integer.toHexString(sb.toString().hashCode()));
        res.put("totalCount", allReviews.size());
        res.put("latestReviewId", latestId);
        return res;
    }

    @GetMapping
    public String list(@RequestParam(required = false) Integer maxRating,
                       @RequestParam(required = false) Integer exactRating,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Model model) {
        List<ProductReview> allReviews = reviewRepository.findAllByOrderByCreatedDateDesc();

        long totalAllReviews = allReviews.size();
        long lowRatingCount = allReviews.stream()
                .filter(r -> r.getRating() != null && r.getRating() <= 2)
                .count();
        double avgRating = allReviews.stream()
                .filter(r -> r.getRating() != null)
                .mapToInt(ProductReview::getRating)
                .average()
                .orElse(0.0);
        avgRating = Math.round(avgRating * 10.0) / 10.0;

        String cleanKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        String lowerKw = (cleanKeyword != null) ? cleanKeyword.toLowerCase(Locale.ROOT) : null;

        List<ProductReview> filtered = allReviews.stream()
                .filter(r -> exactRating == null || (r.getRating() != null && r.getRating().equals(exactRating)))
                .filter(r -> maxRating == null || (r.getRating() != null && r.getRating() <= maxRating))
                .filter(r -> {
                    if (lowerKw == null) return true;
                    boolean matchProduct = r.getProduct() != null && r.getProduct().getName() != null
                            && r.getProduct().getName().toLowerCase(Locale.ROOT).contains(lowerKw);
                    boolean matchUser = r.getUser() != null && r.getUser().getUsername() != null
                            && r.getUser().getUsername().toLowerCase(Locale.ROOT).contains(lowerKw);
                    boolean matchComment = r.getComment() != null
                            && r.getComment().toLowerCase(Locale.ROOT).contains(lowerKw);
                    return matchProduct || matchUser || matchComment;
                })
                .toList();

        PaginationUtil.PageResult<ProductReview> pageResult = PaginationUtil.paginate(filtered, page, size);
        model.addAttribute("reviews", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("maxRating", maxRating);
        model.addAttribute("exactRating", exactRating);
        model.addAttribute("keyword", cleanKeyword);
        model.addAttribute("totalAllReviews", totalAllReviews);
        model.addAttribute("lowRatingCount", lowRatingCount);
        model.addAttribute("avgRating", avgRating);
        return "admin/review-manage";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Integer id,
                         @RequestParam(required = false) Integer maxRating,
                         @RequestParam(required = false) Integer exactRating,
                         @RequestParam(required = false) String keyword,
                         Principal principal,
                         RedirectAttributes ra) {
        reviewRepository.findById(id).ifPresent(review -> {
            String targetUser = review.getUser() != null ? review.getUser().getUsername() : "unknown";
            Integer targetUserId = review.getUser() != null ? review.getUser().getUserID() : null;
            String productName = review.getProduct() != null ? review.getProduct().getName() : "N/A";

            reviewRepository.delete(review);

            String adminUser = (principal != null) ? principal.getName() : "admin";
            String detail = "Gỡ đánh giá #" + id + " (" + review.getRating() + " sao) cho sản phẩm: " + productName;
            if (detail.length() > 500) {
                detail = detail.substring(0, 497) + "...";
            }
            adminActionLogRepository.save(new AdminActionLog(
                    adminUser,
                    targetUserId,
                    targetUser,
                    "DELETE_REVIEW",
                    detail
            ));

            ra.addFlashAttribute("successMessage", "Đã gỡ đánh giá #" + id + " và ghi nhật ký kiểm duyệt.");
        });

        UriComponentsBuilder redirect = UriComponentsBuilder.fromPath("/admin/reviews");
        if (maxRating != null) redirect.queryParam("maxRating", maxRating);
        if (exactRating != null) redirect.queryParam("exactRating", exactRating);
        if (keyword != null && !keyword.isBlank()) redirect.queryParam("keyword", keyword.trim());
        return "redirect:" + redirect.build().toUriString();
    }
}
