package com.example.DATN.controller;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Wishlist;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WishlistRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WishlistControllerTest {

    @Mock
    private WishlistRepository wishlistRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private Authentication auth;

    @InjectMocks
    private WishlistController controller;

    private User user;

    @BeforeEach
    void setup() {
        user = new User();
        user.setUserID(1);
        user.setUsername("tung");
        when(auth.getName()).thenReturn("tung");
        when(userRepository.findByUsername("tung")).thenReturn(Optional.of(user));
    }

    @Test
    void list_filtersOutInactiveProducts() {
        Product active = new Product();
        active.setProductID(10);
        active.setIsActive(true);
        Wishlist w1 = new Wishlist();
        w1.setProduct(active);

        Product inactive = new Product();
        inactive.setProductID(11);
        inactive.setIsActive(false);
        Wishlist w2 = new Wishlist();
        w2.setProduct(inactive);

        when(wishlistRepository.findByUser_UserIDOrderByCreatedDateDesc(1)).thenReturn(List.of(w1, w2));

        Model model = new ExtendedModelMap();
        String view = controller.list(auth, model);

        assertEquals("wishlist/list", view);
        assertEquals(1, model.getAttribute("itemCount"));
        assertEquals(1, ((List<?>) model.getAttribute("items")).size());
    }

    @Test
    void toggle_missingProduct_redirectsSafelyWithError() {
        when(productRepository.findById(999)).thenReturn(Optional.empty());
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();

        String view = controller.toggle(999, "//evil.com", auth, ra);

        assertEquals("redirect:/wishlist", view);
        assertNotNull(ra.getFlashAttributes().get("errorMessage"));
    }

    @Test
    void toggle_handlesDuplicateInsertGracefully() {
        Product product = new Product();
        product.setProductID(5);
        product.setIsActive(true);

        when(productRepository.findById(5)).thenReturn(Optional.of(product));
        when(wishlistRepository.findByUser_UserIDAndProduct_ProductID(1, 5)).thenReturn(Optional.empty());
        when(wishlistRepository.save(any(Wishlist.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.toggle(5, "/products/5", auth, ra);

        assertEquals("redirect:/products/5", view);
        assertNotNull(ra.getFlashAttributes().get("successMessage"));
    }

    @Test
    void clear_deletesAllUserWishlistItems() {
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = controller.clear(auth, ra);

        assertEquals("redirect:/wishlist", view);
        verify(wishlistRepository).deleteByUser_UserID(1);
    }
}
