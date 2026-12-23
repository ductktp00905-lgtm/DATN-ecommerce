package com.example.DATN.controller.admin;

import com.example.DATN.entity.FlashSale;
import com.example.DATN.entity.Product;
import com.example.DATN.repository.FlashSaleRepository;
import com.example.DATN.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Quản lý chương trình Flash Sale Giờ Vàng (chỉ ADMIN mới có quyền thêm/tắt/xóa).
 */
@Controller
@RequestMapping("/admin/flash-sales")
public class AdminFlashSaleController {

    @Autowired
    private FlashSaleRepository flashSaleRepository;

    @Autowired
    private ProductRepository productRepository;

    @GetMapping
    public String list(Model model) {
        List<FlashSale> sales = flashSaleRepository.findAllByOrderByCreatedAtDesc();
        List<Product> activeProducts = productRepository.findAll().stream()
                .filter(p -> !Boolean.FALSE.equals(p.getIsActive()))
                .sorted(Comparator.comparing(Product::getProductID, Comparator.nullsLast(Integer::compareTo)))
                .toList();

        long runningCount = sales.stream().filter(FlashSale::isCurrentlyRunning).count();

        model.addAttribute("flashSales", sales);
        model.addAttribute("activeProducts", activeProducts);
        model.addAttribute("runningCount", runningCount);
        model.addAttribute("totalCount", sales.size());
        return "admin/flash-sale-manage";
    }

    @PostMapping("/create")
    public String create(@RequestParam Integer productId,
                         @RequestParam(defaultValue = "15") Integer discountPercent,
                         @RequestParam(defaultValue = "20") Integer slotLimit,
                         @RequestParam(defaultValue = "12") Integer durationHours,
                         RedirectAttributes ra) {
        Product product = productRepository.findById(productId).orElse(null);
        if (product == null || Boolean.FALSE.equals(product.getIsActive())) {
            ra.addFlashAttribute("errorMessage", "Sản phẩm không tồn tại hoặc đang bị ẩn.");
            return "redirect:/admin/flash-sales";
        }
        int safePct = Math.max(5, Math.min(60, discountPercent != null ? discountPercent : 15));
        int safeSlots = Math.max(1, Math.min(500, slotLimit != null ? slotLimit : 20));
        int safeHours = Math.max(1, Math.min(168, durationHours != null ? durationHours : 12));

        // Tắt các deal Flash Sale cũ của cùng sản phẩm để tránh trùng lặp trên trang chủ
        for (FlashSale old : flashSaleRepository.findByProduct_ProductIDAndActiveTrue(productId)) {
            old.setActive(false);
            flashSaleRepository.save(old);
        }

        FlashSale fs = new FlashSale();
        fs.setProduct(product);
        fs.setDiscountPercent(safePct);
        fs.setSlotLimit(safeSlots);
        fs.setSoldSlots(0);
        fs.setStartTime(LocalDateTime.now());
        fs.setEndTime(LocalDateTime.now().plusHours(safeHours));
        fs.setActive(true);
        fs.setCreatedAt(LocalDateTime.now());
        flashSaleRepository.save(fs);

        ra.addFlashAttribute("successMessage",
                "Đã tạo chương trình Flash Sale -" + safePct + "% cho \"" + product.getName()
                        + "\" (" + safeSlots + " suất trong " + safeHours + " giờ)!");
        return "redirect:/admin/flash-sales";
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable Integer id, RedirectAttributes ra) {
        FlashSale fs = flashSaleRepository.findById(id).orElse(null);
        if (fs == null) {
            ra.addFlashAttribute("errorMessage", "Không tìm thấy chương trình Flash Sale #" + id);
            return "redirect:/admin/flash-sales";
        }
        boolean next = !Boolean.TRUE.equals(fs.getActive());
        fs.setActive(next);
        if (next && fs.getEndTime() != null && fs.getEndTime().isBefore(LocalDateTime.now())) {
            fs.setEndTime(LocalDateTime.now().plusHours(12));
        }
        flashSaleRepository.save(fs);
        ra.addFlashAttribute("successMessage",
                (next ? "Đã BẬT lại Flash Sale #" : "Đã TẮT Flash Sale #") + id + ".");
        return "redirect:/admin/flash-sales";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Integer id, RedirectAttributes ra) {
        if (flashSaleRepository.existsById(id)) {
            flashSaleRepository.deleteById(id);
            ra.addFlashAttribute("successMessage", "Đã xóa chương trình Flash Sale #" + id + ".");
        }
        return "redirect:/admin/flash-sales";
    }
}
