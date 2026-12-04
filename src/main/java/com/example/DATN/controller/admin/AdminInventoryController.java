/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.example.DATN.controller.admin;

/**
 *
 * @author LENOVO
 */

import com.example.DATN.dto.BestSellerStockDTO;
import com.example.DATN.entity.Product;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.service.CategoryService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/admin/inventory")
public class AdminInventoryController {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryService categoryService;

    @GetMapping
    public String inventory(@RequestParam(required = false) Integer categoryId,
                            @RequestParam(defaultValue = "all") String status,
                            @RequestParam(defaultValue = "5") Integer threshold,
                            @RequestParam(required = false) String keyword,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "10") int size,
                            @RequestParam(defaultValue = "1") int bestPage,
                            @RequestParam(defaultValue = "5") int bestSize,
                            Model model) {

        // Số liệu tổng quan (trên toàn bộ sản phẩm)
        List<Product> all = productRepository.findAll();
        long outCount = all.stream().filter(p -> p.getStock() <= 0).count();
        long lowCount = all.stream().filter(p -> p.getStock() > 0 && p.getStock() <= threshold).count();
        long totalUnits = all.stream().mapToLong(Product::getStock).sum();
        BigDecimal totalValue = all.stream()
                .map(p -> p.getPrice().multiply(BigDecimal.valueOf(p.getStock())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Bảng tồn kho (lọc theo loại + trạng thái + từ khóa)
        String kw = keyword != null ? keyword.trim().toLowerCase() : "";
        List<Product> filtered = productRepository.findForInventory(categoryId).stream()
                .filter(p -> "out".equals(status) ? p.getStock() <= 0
                        : "low".equals(status) ? (p.getStock() > 0 && p.getStock() <= threshold)
                        : true)
                .filter(p -> kw.isEmpty()
                        || String.valueOf(p.getProductID()).equals(kw)
                        || (p.getName() != null && p.getName().toLowerCase().contains(kw)))
                .toList();

        PaginationUtil.PageResult<Product> pageResult = PaginationUtil.paginate(filtered, page, size);
        PaginationUtil.PageResult<BestSellerStockDTO> bestSellerPageResult = PaginationUtil.paginate(
                productRepository.findAllBestSellerStock(), bestPage, bestSize);

        model.addAttribute("productCount", all.size());
        model.addAttribute("outCount", outCount);
        model.addAttribute("lowCount", lowCount);
        model.addAttribute("totalUnits", totalUnits);
        model.addAttribute("totalValue", totalValue);
        model.addAttribute("products", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        model.addAttribute("bestSellers", bestSellerPageResult.content());
        model.addAttribute("bestSellerPageResult", bestSellerPageResult);
        model.addAttribute("categories", categoryService.getAll());
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("status", status);
        model.addAttribute("threshold", threshold);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        return "admin/inventory";
    }
}
