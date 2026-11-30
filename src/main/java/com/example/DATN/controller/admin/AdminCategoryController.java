package com.example.DATN.controller.admin;

import com.example.DATN.entity.Category;
import com.example.DATN.repository.CategoryRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.service.CategoryService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/categories")
/**
 * Controller quản lý danh mục ngành hàng thiết bị điện máy và gia dụng thông minh.
 * @author Tuấn Anh
 */
public class AdminCategoryController {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @GetMapping
    public String list(@RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "10") int size,
                       Model model) {
        PaginationUtil.PageResult<Category> pageResult = PaginationUtil.paginate(categoryService.getAll(), page, size);
        model.addAttribute("categories", pageResult.content());
        model.addAttribute("pageResult", pageResult);
        return "admin/category-manage";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("category", new Category());
        return "admin/category-form";
    }

    @PostMapping("/new")
    public String create(@RequestParam String categoryName, RedirectAttributes ra) {
        String name = categoryName.trim();
        if (name.isEmpty()) {
            ra.addFlashAttribute("error", "TĂªn danh má»¥c khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng");
            return "redirect:/admin/categories/new";
        }
        if (categoryRepository.existsByCategoryNameIgnoreCase(name)) {
            ra.addFlashAttribute("error", "Danh má»¥c \"" + name + "\" Ä‘Ă£ tá»“n táº¡i");
            return "redirect:/admin/categories/new";
        }
        Category c = new Category();
        c.setCategoryName(name);
        categoryService.create(c);
        ra.addFlashAttribute("success", "ÄĂ£ thĂªm danh má»¥c: " + name);
        return "redirect:/admin/categories";
    }

    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Integer id, Model model) {
        model.addAttribute("category", categoryService.getById(id));
        return "admin/category-form";
    }

    @PostMapping("/edit/{id}")
    public String update(@PathVariable Integer id,
                         @RequestParam String categoryName,
                         RedirectAttributes ra) {
        String name = categoryName.trim();
        if (name.isEmpty()) {
            ra.addFlashAttribute("error", "TĂªn danh má»¥c khĂ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng");
            return "redirect:/admin/categories/edit/" + id;
        }
        if (categoryRepository.existsByCategoryNameIgnoreCaseAndCategoryIDNot(name, id)) {
            ra.addFlashAttribute("error", "Danh má»¥c \"" + name + "\" Ä‘Ă£ tá»“n táº¡i");
            return "redirect:/admin/categories/edit/" + id;
        }
        Category c = new Category();
        c.setCategoryName(name);
        categoryService.update(id, c);
        ra.addFlashAttribute("success", "ÄĂ£ cáº­p nháº­t danh má»¥c");
        return "redirect:/admin/categories";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Integer id, RedirectAttributes ra) {
        long used = productRepository.countByCategory_CategoryID(id);
        if (used > 0) {
            ra.addFlashAttribute("error",
                    "KhĂ´ng thá»ƒ xĂ³a: danh má»¥c Ä‘ang cĂ³ " + used + " sáº£n pháº©m. HĂ£y chuyá»ƒn hoáº·c xĂ³a sáº£n pháº©m trÆ°á»›c.");
            return "redirect:/admin/categories";
        }
        categoryService.delete(id);
        ra.addFlashAttribute("success", "ÄĂ£ xĂ³a danh má»¥c");
        return "redirect:/admin/categories";
    }
}

