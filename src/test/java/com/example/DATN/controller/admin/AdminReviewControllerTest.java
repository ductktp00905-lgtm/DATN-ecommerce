package com.example.DATN.controller.admin;

import com.example.DATN.entity.AdminActionLog;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductReview;
import com.example.DATN.entity.User;
import com.example.DATN.repository.AdminActionLogRepository;
import com.example.DATN.repository.ProductReviewRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminReviewControllerTest {

    @Mock
    private ProductReviewRepository reviewRepository;

    @Mock
    private AdminActionLogRepository adminActionLogRepository;

    @InjectMocks
    private AdminReviewController controller;

    private ProductReview makeReview(int id, int rating, String username, String productName, String comment) {
        User u = new User();
        u.setUserID(id);
        u.setUsername(username);
        Product p = new Product();
        p.setProductID(id);
        p.setName(productName);
        ProductReview r = new ProductReview();
        r.setReviewID(id);
        r.setUser(u);
        r.setProduct(p);
        r.setRating(rating);
        r.setComment(comment);
        return r;
    }

    @Test
    void list_filtersByKeywordAndExactRating() {
        ProductReview r1 = makeReview(1, 1, "alice", "Tivi Samsung 4K", "Giao chậm");
        ProductReview r2 = makeReview(2, 5, "bob", "Tủ lạnh LG", "Rất tốt");
        when(reviewRepository.findAllByOrderByCreatedDateDesc()).thenReturn(List.of(r1, r2));

        Model model = new ExtendedModelMap();
        String view = controller.list(null, 1, "samsung", 1, 10, model);

        assertEquals("admin/review-manage", view);
        assertEquals(1, ((List<?>) model.getAttribute("reviews")).size());
        assertEquals(2L, model.getAttribute("totalAllReviews"));
        assertEquals(1L, model.getAttribute("lowRatingCount"));
        assertEquals(3.0, model.getAttribute("avgRating"));
    }

    @Test
    void delete_removesReviewAndWritesAdminActionLog() {
        ProductReview r1 = makeReview(9, 1, "spammer", "Robot Dreame", "Spam");
        when(reviewRepository.findById(9)).thenReturn(Optional.of(r1));

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.delete(9, 2, null, "dreame", () -> "admin", ra);

        assertEquals("redirect:/admin/reviews?maxRating=2&keyword=dreame", view);
        verify(reviewRepository).delete(r1);
        verify(adminActionLogRepository).save(any(AdminActionLog.class));
        assertNotNull(ra.getFlashAttributes().get("successMessage"));
    }
}
