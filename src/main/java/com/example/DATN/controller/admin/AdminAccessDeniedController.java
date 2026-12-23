package com.example.DATN.controller.admin;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin")
public class AdminAccessDeniedController {

    @GetMapping("/access-denied")
    public String accessDenied(@RequestParam(required = false) String from, Model model) {
        String featureName = "chức năng quản trị hệ thống này";
        String activeMenu = "overview";

        if (from != null) {
            if (from.contains("/admin/users")) {
                featureName = "Quản lý Người dùng";
                activeMenu = "users";
            } else if (from.contains("/admin/store-settings")) {
                featureName = "Cửa hàng & Map";
                activeMenu = "store";
            } else if (from.contains("/admin/revenue")) {
                featureName = "Báo cáo Doanh thu & Lợi nhuận";
                activeMenu = "revenue";
            } else if (from.contains("/admin/agent-center")) {
                featureName = "Trung tâm Điều hành AI Agent 24/7";
                activeMenu = "agent";
            } else if (from.contains("/admin/flash-sales")) {
                featureName = "Quản lý Flash Sale Giờ Vàng";
                activeMenu = "flashsales";
            } else if (from.contains("/admin/loyalty")) {
                featureName = "Quản lý Tích điểm & Thành viên VIP";
                activeMenu = "loyalty";
            } else if (from.contains("/admin/system")) {
                featureName = "Reset dữ liệu hệ thống";
                activeMenu = "reset";
            } else if (from.contains("/admin/orders/auto-agent-config") || from.contains("/admin/orders/agent-process-now")) {
                featureName = "Cấu hình & Chạy AI Agent tự động xử lý đơn hàng";
                activeMenu = "orders";
            } else if (from.contains("/admin/orders/distribute") || from.contains("/assign")) {
                featureName = "Chia đơn / Phân công nhân viên xử lý đơn hàng";
                activeMenu = "orders";
            } else if (from.contains("/admin/categories/new")) {
                featureName = "Thêm danh mục sản phẩm";
                activeMenu = "products";
            } else if (from.contains("/admin/categories/edit")) {
                featureName = "Sửa danh mục sản phẩm";
                activeMenu = "products";
            } else if (from.contains("/admin/categories/delete")) {
                featureName = "Xóa danh mục sản phẩm";
                activeMenu = "products";
            } else if (from.contains("/admin/products/new")) {
                featureName = "Thêm sản phẩm mới";
                activeMenu = "products";
            } else if (from.contains("/admin/products/edit")) {
                featureName = "Sửa thông tin sản phẩm";
                activeMenu = "products";
            } else if (from.contains("/admin/products/delete")) {
                featureName = "Ẩn / Xóa sản phẩm";
                activeMenu = "products";
            } else if (from.contains("/admin/products/restore")) {
                featureName = "Hiển thị lại sản phẩm";
                activeMenu = "products";
            } else if (from.contains("/admin/products") || from.contains("/admin/categories")) {
                featureName = "Thêm / Sửa / Xóa Sản phẩm & Danh mục";
                activeMenu = "products";
            } else if (from.contains("/admin/vouchers/new")) {
                featureName = "Thêm voucher mới";
                activeMenu = "vouchers";
            } else if (from.contains("/admin/vouchers/edit")) {
                featureName = "Sửa mã khuyến mãi (Voucher)";
                activeMenu = "vouchers";
            } else if (from.contains("/admin/vouchers/toggle")) {
                featureName = "Bật / Tắt mã khuyến mãi (Voucher)";
                activeMenu = "vouchers";
            } else if (from.contains("/admin/vouchers")) {
                featureName = "Quản lý Mã khuyến mãi (Voucher)";
                activeMenu = "vouchers";
            } else if (from.contains("/admin/inventory/restock")) {
                featureName = "Nhập kho hàng hóa";
                activeMenu = "inventory";
            } else if (from.contains("/admin/inventory/export")) {
                featureName = "Xuất / Hủy kho hàng hóa";
                activeMenu = "inventory";
            } else if (from.contains("/admin/inventory")) {
                featureName = "Quản lý Nhập / Xuất Tồn kho";
                activeMenu = "inventory";
            }
        }

        model.addAttribute("featureName", featureName);
        model.addAttribute("activeMenu", activeMenu);
        return "admin/access-denied";
    }
}
