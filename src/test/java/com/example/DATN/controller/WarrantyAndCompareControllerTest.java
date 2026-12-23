package com.example.DATN.controller;

import com.example.DATN.controller.admin.AdminWarrantyController;
import com.example.DATN.entity.Category;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderDetail;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.User;
import com.example.DATN.entity.WarrantyRequest;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductReviewRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.repository.WarrantyRequestRepository;
import com.example.DATN.service.CategoryService;
import com.example.DATN.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WarrantyAndCompareControllerTest {

    @Mock private OrderRepository orderRepository;
    @Mock private ProductRepository productRepository;
    @Mock private UserRepository userRepository;
    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private ProductService productService;
    @Mock private CategoryService categoryService;
    @Mock private ProductReviewRepository reviewRepository;

    private WarrantyController warrantyController;
    private AdminWarrantyController adminWarrantyController;
    private ProductController productController;

    @BeforeEach
    void setUp() {
        warrantyController = new WarrantyController();
        ReflectionTestUtils.setField(warrantyController, "orderRepository", orderRepository);
        ReflectionTestUtils.setField(warrantyController, "productRepository", productRepository);
        ReflectionTestUtils.setField(warrantyController, "userRepository", userRepository);
        ReflectionTestUtils.setField(warrantyController, "warrantyRequestRepository", warrantyRequestRepository);

        adminWarrantyController = new AdminWarrantyController();
        ReflectionTestUtils.setField(adminWarrantyController, "warrantyRequestRepository", warrantyRequestRepository);
        ReflectionTestUtils.setField(adminWarrantyController, "userRepository", userRepository);

        productController = new ProductController();
        ReflectionTestUtils.setField(productController, "productService", productService);
        ReflectionTestUtils.setField(productController, "categoryService", categoryService);
        ReflectionTestUtils.setField(productController, "reviewRepository", reviewRepository);
    }

    private Order sampleCompletedOrder(int orderId, Product p, LocalDateTime orderDate) {
        User u = new User();
        u.setUserID(10);
        u.setUsername("khach1");
        u.setFullName("Nguyễn Văn A");
        u.setPhone("0987654321");

        Order o = new Order();
        o.setOrderID(orderId);
        o.setUser(u);
        o.setStatus("COMPLETED");
        o.setCheckoutConfirmed(true);
        o.setOrderDate(orderDate);
        o.setShippingAddress("Nguyễn Văn A (0987654321) - Q1, TP.HCM");

        OrderDetail od = new OrderDetail();
        od.setOrder(o);
        od.setProduct(p);
        od.setQuantity(1);
        od.setPrice(p.getPrice());
        od.setVariantInfo("55 inch - Đen Titan");
        o.setOrderDetails(List.of(od));
        return o;
    }

    private Product sampleProduct(int id, String name, String priceStr, String catName) {
        Category c = new Category();
        c.setCategoryID(1);
        c.setCategoryName(catName);
        Product p = new Product();
        p.setProductID(id);
        p.setName(name);
        p.setPrice(new BigDecimal(priceStr));
        p.setStock(10);
        p.setIsActive(true);
        p.setCategory(c);
        p.setDescription("Công nghệ Inverter tiết kiệm điện, điều khiển Smart Wi-Fi.");
        return p;
    }

    @Test
    void warrantyLookupByOrderId_returnsActive24MonthAnd30DayExchangeEligibility() {
        Product tv = sampleProduct(1, "Smart Tivi Samsung 4K 55 inch", "12990000", "Tivi & Nghe nhìn");
        Order completed = sampleCompletedOrder(4159, tv, LocalDateTime.now().minusDays(10));

        when(orderRepository.findById(4159)).thenReturn(Optional.of(completed));
        when(warrantyRequestRepository.findByOrder_OrderIDOrderByCreatedAtDesc(4159)).thenReturn(List.of());

        Model model = new ExtendedModelMap();
        String view = warrantyController.warrantyPage("4159", null, model);

        assertEquals("warranty/warranty", view);
        @SuppressWarnings("unchecked")
        List<WarrantyController.WarrantyDeviceItem> devices =
                (List<WarrantyController.WarrantyDeviceItem>) model.getAttribute("devices");
        assertNotNull(devices);
        assertEquals(1, devices.size());
        assertTrue(devices.get(0).underWarranty());
        assertTrue(devices.get(0).exchange30Eligible());
        assertEquals("0987654321", devices.get(0).customerPhone());
    }

    @Test
    void submitWarranty_succeedsForCompletedOrder_andRejectsExpired30DayExchange() {
        Product fridge = sampleProduct(28, "Tủ Lạnh Hitachi Inverter 569 Lít", "24890000", "Tủ lạnh & Tủ đông");
        Order recentCompleted = sampleCompletedOrder(4160, fridge, LocalDateTime.now().minusDays(5));

        when(orderRepository.findById(4160)).thenReturn(Optional.of(recentCompleted));
        when(productRepository.findById(28)).thenReturn(Optional.of(fridge));
        when(warrantyRequestRepository.save(any(WarrantyRequest.class))).thenAnswer(inv -> {
            WarrantyRequest w = inv.getArgument(0);
            w.setWarrantyID(99);
            return w;
        });

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String redirect = warrantyController.submitWarranty(
                4160, 28, "569 Lít - Đen Gương", "EXCHANGE_30D",
                "Nguyễn Văn A", "0987654321", "Ngăn đá không đông sâu", null, ra);

        assertEquals("redirect:/warranty?query=4160", redirect);
        assertNotNull(ra.getFlashAttributes().get("successMessage"));

        ArgumentCaptor<WarrantyRequest> captor = ArgumentCaptor.forClass(WarrantyRequest.class);
        verify(warrantyRequestRepository).save(captor.capture());
        assertEquals("EXCHANGE_30D", captor.getValue().getRequestType());
        assertEquals("PENDING", captor.getValue().getStatus());

        // Đơn quá 30 ngày thì không cho chọn EXCHANGE_30D
        Order oldOrder = sampleCompletedOrder(4161, fridge, LocalDateTime.now().minusDays(45));
        when(orderRepository.findById(4161)).thenReturn(Optional.of(oldOrder));
        RedirectAttributesModelMap raOld = new RedirectAttributesModelMap();
        warrantyController.submitWarranty(
                4161, 28, null, "EXCHANGE_30D",
                "Nguyễn Văn A", "0987654321", "Lỗi cảm biến", null, raOld);
        assertNotNull(raOld.getFlashAttributes().get("errorMessage"));
    }

    @Test
    void adminWarrantyUpdate_updatesStatusAndHandler() {
        WarrantyRequest existing = new WarrantyRequest();
        existing.setWarrantyID(7);
        existing.setStatus("PENDING");
        when(warrantyRequestRepository.findById(7)).thenReturn(Optional.of(existing));

        User staff = new User();
        staff.setUsername("staff1");
        staff.setFullName("Hoàng Bách Tùng");
        when(userRepository.findByUsername("staff1")).thenReturn(Optional.of(staff));

        Principal principal = () -> "staff1";
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = adminWarrantyController.updateStatus(
                7, "APPROVED", "Đã duyệt đổi mới 1-1, kỹ thuật giao máy sáng mai", "ALL", principal, ra);

        assertEquals("redirect:/admin/warranties?status=ALL", view);
        assertEquals("APPROVED", existing.getStatus());
        assertEquals("Hoàng Bách Tùng", existing.getHandledBy());
        assertTrue(existing.getAdminNote().contains("đổi mới 1-1"));
        verify(warrantyRequestRepository).save(existing);
    }

    @Test
    void compareProducts_highlightsLowestPriceAndExtractsElectronicsSpecs() {
        Product p1 = sampleProduct(1, "Smart Tivi Samsung 4K 55 inch", "10500000", "Tivi & Nghe nhìn");
        Product p2 = sampleProduct(2, "Smart Tivi LG OLED 4K 55 inch", "22900000", "Tivi & Nghe nhìn");

        when(productService.getById(1)).thenReturn(p1);
        when(productService.getById(2)).thenReturn(p2);
        when(productService.getAll()).thenReturn(List.of(p1, p2));
        when(reviewRepository.findRatingStats(anyList())).thenReturn(List.of());

        Model model = new ExtendedModelMap();
        String view = productController.compare("1,2", model);

        assertEquals("product/compare", view);
        assertEquals(1, model.getAttribute("lowestPriceId"));

        @SuppressWarnings("unchecked")
        Map<Integer, Map<String, String>> specs = (Map<Integer, Map<String, String>>) model.getAttribute("compareSpecs");
        assertNotNull(specs);
        assertEquals("Samsung", specs.get(1).get("Thương hiệu"));
        assertEquals("LG", specs.get(2).get("Thương hiệu"));
        assertTrue(specs.get(2).get("Công nghệ nổi bật").contains("OLED"));
    }

    @Test
    void productList_filtersByBrandAndSortsByPriceDesc() {
        Product p1 = sampleProduct(1, "Smart Tivi Samsung 4K 55 inch", "10500000", "Tivi");
        Product p2 = sampleProduct(2, "Tủ Lạnh Samsung Inverter 635 Lít", "21900000", "Tủ lạnh");
        Product p3 = sampleProduct(3, "Điều Hòa Daikin Inverter 1.5 HP", "11500000", "Điều hòa");

        when(productService.filter(null, null, null, null)).thenReturn(List.of(p1, p2, p3));
        when(productService.getAll()).thenReturn(List.of(p1, p2, p3));
        when(productService.getBestSellingProducts()).thenReturn(List.of());
        when(categoryService.getAll()).thenReturn(List.of());
        when(reviewRepository.findHighRatedProducts(anyDouble(), anyLong(), any())).thenReturn(List.of());
        when(reviewRepository.findRatingStats(anyList())).thenReturn(List.of());

        Model model = new ExtendedModelMap();
        String view = productController.list(null, null, null, null, "Samsung", "price_desc", 1, 12, model);

        assertEquals("product/list", view);
        @SuppressWarnings("unchecked")
        List<Product> result = (List<Product>) model.getAttribute("products");
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals(2, result.get(0).getProductID()); // 21.9tr trước 10.5tr
        assertEquals(1, result.get(1).getProductID());
    }

    @Test
    void quickSearchProducts_matchesByIdAndAccentInsensitiveKeywordsAndExcludesIds() {
        Product p1 = sampleProduct(1, "Smart Tivi Samsung 4K 55 inch", "10500000", "Tivi");
        Product p2 = sampleProduct(24, "Tủ Lạnh LG Inverter 635 Lít", "21900000", "Tủ lạnh");
        Product p3 = sampleProduct(35, "Điều Hòa Daikin Inverter 1.5 HP", "11500000", "Điều hòa");

        when(productService.getAll()).thenReturn(List.of(p1, p2, p3));

        // 1. Tìm trực tiếp theo mã #ID
        Map<String, Object> byId = productController.quickSearchProducts("#24", 12, null);
        assertEquals(1, byId.get("total"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> byIdItems = (List<Map<String, Object>>) byId.get("items");
        assertEquals(24, byIdItems.get(0).get("id"));

        // 2. Tìm không dấu nhiều từ khóa
        Map<String, Object> byKw = productController.quickSearchProducts("dieu hoa daikin", 12, null);
        assertEquals(1, byKw.get("total"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> byKwItems = (List<Map<String, Object>>) byKw.get("items");
        assertEquals(35, byKwItems.get(0).get("id"));

        // 3. Loại trừ sản phẩm đang so sánh + giới hạn limit
        Map<String, Object> limited = productController.quickSearchProducts("", 1, "1");
        assertEquals(2, limited.get("total"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> limItems = (List<Map<String, Object>>) limited.get("items");
        assertEquals(1, limItems.size());
        assertEquals(24, limItems.get(0).get("id"));
    }
}
