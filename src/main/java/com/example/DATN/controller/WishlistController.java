/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.example.DATN.controller;

import com.example.DATN.entity.Product;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Wishlist;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WishlistRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Optional;

/**
 *
 * @author Admin
 */
@Controller
@RequestMapping("/wishlist")
public class WishlistController {

    private final WishlistRepository wishlistRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public WishlistController(
            WishlistRepository wishlistRepository,
            UserRepository userRepository,
            ProductRepository productRepository) {
        this.wishlistRepository = wishlistRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    private User current(Authentication auth) {
        return userRepository.findByUsername(auth.getName())
                .orElseThrow();
    }

    private String sanitizeReturnTo(String returnTo) {
        if (returnTo == null || returnTo.isBlank() || returnTo.startsWith("//")) {
            return "/wishlist";
        }
        String trimmed = returnTo.trim();
        if (trimmed.equals("/")
                || trimmed.equals("/home")
                || trimmed.equals("/wishlist")
                || trimmed.startsWith("/products")) {
            return trimmed;
        }
        return "/wishlist";
    }

    @GetMapping
    public String list(Authentication auth, Model model) {
        User user = current(auth);

        List<Wishlist> activeItems = wishlistRepository
                .findByUser_UserIDOrderByCreatedDateDesc(user.getUserID())
                .stream()
                .filter(w -> w.getProduct() != null && !Boolean.FALSE.equals(w.getProduct().getIsActive()))
                .toList();

        model.addAttribute("items", activeItems);
        model.addAttribute("itemCount", activeItems.size());

        return "wishlist/list";
    }

    @PostMapping("/toggle/{productId}")
    public String toggle(
            @PathVariable Integer productId,
            @RequestParam(defaultValue = "/wishlist") String returnTo,
            Authentication auth,
            RedirectAttributes ra) {

        User user = current(auth);
        String safeReturn = sanitizeReturnTo(returnTo);

        Product product = productRepository.findById(productId).orElse(null);
        if (product == null || Boolean.FALSE.equals(product.getIsActive())) {
            ra.addFlashAttribute("errorMessage", "Sản phẩm không tồn tại hoặc đã ngừng kinh doanh.");
            return "redirect:" + safeReturn;
        }

        Optional<Wishlist> existing = wishlistRepository
                .findByUser_UserIDAndProduct_ProductID(user.getUserID(), productId);

        if (existing.isPresent()) {
            wishlistRepository.delete(existing.get());
            ra.addFlashAttribute("successMessage", "Đã bỏ sản phẩm khỏi danh sách yêu thích.");
        } else {
            try {
                Wishlist item = new Wishlist();
                item.setUser(user);
                item.setProduct(product);
                wishlistRepository.save(item);
                ra.addFlashAttribute("successMessage", "Đã thêm sản phẩm vào danh sách yêu thích.");
            } catch (DataIntegrityViolationException ex) {
                ra.addFlashAttribute("successMessage", "Sản phẩm đã có trong danh sách yêu thích.");
            }
        }

        return "redirect:" + safeReturn;
    }

    @Transactional
    @PostMapping("/remove/{productId}")
    public String remove(
            @PathVariable Integer productId,
            Authentication auth,
            RedirectAttributes ra) {

        User user = current(auth);

        wishlistRepository.deleteByUser_UserIDAndProduct_ProductID(user.getUserID(), productId);

        ra.addFlashAttribute("successMessage", "Đã xóa sản phẩm khỏi danh sách yêu thích.");
        return "redirect:/wishlist";
    }

    @Transactional
    @PostMapping("/clear")
    public String clear(Authentication auth, RedirectAttributes ra) {
        User user = current(auth);
        wishlistRepository.deleteByUser_UserID(user.getUserID());
        ra.addFlashAttribute("successMessage", "Đã xóa toàn bộ danh sách yêu thích.");
        return "redirect:/wishlist";
    }
}
