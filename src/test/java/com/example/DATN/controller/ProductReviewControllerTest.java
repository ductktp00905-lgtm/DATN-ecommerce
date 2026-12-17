package com.example.DATN.controller;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductReview;
import com.example.DATN.entity.User;
import com.example.DATN.repository.OrderDetailRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductReviewControllerTest {

    @Mock
    private ProductReviewRepository reviewRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OrderDetailRepository orderDetailRepository;
    @Mock
    private Authentication auth;

    @InjectMocks
    private ProductReviewController controller;

    @Test
    void list_computesRatingBreakdownAndFiltersByStar() {
        Product p = new Product();
        p.setProductID(1);
        p.setIsActive(true);

        ProductReview r5 = new ProductReview();
        r5.setReviewID(1);
        r5.setRating(5);
        r5.setCreatedDate(LocalDateTime.now());

        ProductReview r3 = new ProductReview();
        r3.setReviewID(2);
        r3.setRating(3);
        r3.setCreatedDate(LocalDateTime.now());

        when(productRepository.findById(1)).thenReturn(Optional.of(p));
        when(reviewRepository.findByProduct_ProductIDOrderByCreatedDateDesc(1)).thenReturn(List.of(r5, r3));

        Model model = new ExtendedModelMap();
        String view = controller.list(1, 5, 1, 10, null, model);

        assertEquals("review/list", view);
        assertEquals(2, model.getAttribute("reviewCount"));
        assertEquals(1, model.getAttribute("filteredReviewCount"));
        assertEquals(4.0, model.getAttribute("averageRating"));
        @SuppressWarnings("unchecked")
        Map<Integer, Long> counts = (Map<Integer, Long>) model.getAttribute("ratingCounts");
        assertEquals(1L, counts.get(5));
        assertEquals(1L, counts.get(3));
        assertEquals(0L, counts.get(1));
    }

    @Test
    void add_blocksUnpurchasedProduct() {
        User u = new User();
        u.setUserID(2);
        u.setUsername("buyer");
        Product p = new Product();
        p.setProductID(1);
        p.setIsActive(true);

        when(auth.isAuthenticated()).thenReturn(true);
        when(auth.getName()).thenReturn("buyer");
        when(userRepository.findByUsername("buyer")).thenReturn(Optional.of(u));
        when(productRepository.findById(1)).thenReturn(Optional.of(p));
        when(orderDetailRepository.countPurchased(2, 1)).thenReturn(0L);

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.add(1, 5, "Tốt", auth, ra);

        assertEquals("redirect:/reviews?productId=1", view);
        assertNotNull(ra.getFlashAttributes().get("errorMessage"));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void edit_blocksAfterEditWindowExpired() {
        User u = new User();
        u.setUserID(2);
        u.setUsername("buyer");
        Product p = new Product();
        p.setProductID(1);

        ProductReview oldReview = new ProductReview();
        oldReview.setReviewID(10);
        oldReview.setUser(u);
        oldReview.setProduct(p);
        oldReview.setRating(4);
        oldReview.setCreatedDate(LocalDateTime.now().minusMinutes(30));

        when(auth.isAuthenticated()).thenReturn(true);
        when(auth.getName()).thenReturn("buyer");
        when(userRepository.findByUsername("buyer")).thenReturn(Optional.of(u));
        when(reviewRepository.findById(10)).thenReturn(Optional.of(oldReview));

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.edit(10, 5, "Sửa lại", auth, ra);

        assertEquals("redirect:/reviews?productId=1", view);
        assertNotNull(ra.getFlashAttributes().get("errorMessage"));
        verify(reviewRepository, never()).save(any());
    }
}
