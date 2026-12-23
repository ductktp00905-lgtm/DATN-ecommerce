package com.example.DATN.controller;

import com.example.DATN.controller.admin.AdminFlashSaleController;
import com.example.DATN.controller.admin.AdminInstallationController;
import com.example.DATN.dto.Cart;
import com.example.DATN.dto.CartItem;
import com.example.DATN.entity.FlashSale;
import com.example.DATN.entity.InstallationBooking;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductQuestion;
import com.example.DATN.repository.FlashSaleRepository;
import com.example.DATN.repository.InstallationBookingRepository;
import com.example.DATN.repository.ProductQuestionRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.ProductVariantRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.ProductService;
import org.springframework.mock.web.MockHttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FlashSaleInstallAndQaControllerTest {

    @Mock private FlashSaleRepository flashSaleRepository;
    @Mock private ProductRepository productRepository;
    @Mock private InstallationBookingRepository bookingRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProductService productService;
    @Mock private ProductQuestionRepository questionRepository;

    private AdminFlashSaleController flashSaleController;
    private InstallationController installationController;
    private AdminInstallationController adminInstallationController;
    private ProductController productController;

    @BeforeEach
    void setUp() {
        flashSaleController = new AdminFlashSaleController();
        ReflectionTestUtils.setField(flashSaleController, "flashSaleRepository", flashSaleRepository);
        ReflectionTestUtils.setField(flashSaleController, "productRepository", productRepository);

        installationController = new InstallationController();
        ReflectionTestUtils.setField(installationController, "bookingRepository", bookingRepository);
        ReflectionTestUtils.setField(installationController, "userRepository", userRepository);

        adminInstallationController = new AdminInstallationController();
        ReflectionTestUtils.setField(adminInstallationController, "bookingRepository", bookingRepository);
        ReflectionTestUtils.setField(adminInstallationController, "userRepository", userRepository);

        productController = new ProductController();
        ReflectionTestUtils.setField(productController, "productService", productService);
        ReflectionTestUtils.setField(productController, "productQuestionRepository", questionRepository);
        ReflectionTestUtils.setField(productController, "userRepository", userRepository);
    }

    @Test
    void createFlashSale_calculatesRoundedSalePriceAndSavesRunningDeal() {
        Product ac = new Product();
        ac.setProductID(12);
        ac.setName("Điều Hòa Daikin Inverter 1.5 HP");
        ac.setPrice(new BigDecimal("12000000"));
        ac.setIsActive(true);

        when(productRepository.findById(12)).thenReturn(Optional.of(ac));
        when(flashSaleRepository.findByProduct_ProductIDAndActiveTrue(12)).thenReturn(List.of());

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = flashSaleController.create(12, 20, 15, 12, ra);

        assertEquals("redirect:/admin/flash-sales", view);
        ArgumentCaptor<FlashSale> captor = ArgumentCaptor.forClass(FlashSale.class);
        verify(flashSaleRepository).save(captor.capture());
        FlashSale saved = captor.getValue();
        assertTrue(saved.isCurrentlyRunning());
        assertEquals(new BigDecimal("9600000"), saved.getSalePrice());
    }

    @Test
    void submitInstallationBooking_andAdminAssignTechnician_succeed() {
        when(bookingRepository.save(any(InstallationBooking.class))).thenAnswer(inv -> {
            InstallationBooking b = inv.getArgument(0);
            if (b.getBookingID() == null) b.setBookingID(31);
            return b;
        });

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = installationController.submitBooking(
                "INSTALL_AC", "Điều hòa Daikin 1.5 HP", "Trần Minh", "0912345678",
                "12 Lê Lợi, Q1, TP.HCM", LocalDate.now().plusDays(1), "08:00 - 10:00", 4159, "Tầng 5", null, ra);

        assertEquals("redirect:/installation?phone=0912345678", view);
        assertNotNull(ra.getFlashAttributes().get("successMessage"));

        InstallationBooking existing = new InstallationBooking();
        existing.setBookingID(31);
        existing.setStatus("PENDING");
        when(bookingRepository.findById(31)).thenReturn(Optional.of(existing));

        RedirectAttributesModelMap raAdmin = new RedirectAttributesModelMap();
        String adminView = adminInstallationController.update(
                31, "ASSIGNED", "KTV Nguyễn Hải", "Gọi trước 30 phút", "ALL", () -> "admin", raAdmin);
        assertEquals("redirect:/admin/installations?status=ALL", adminView);
        assertEquals("ASSIGNED", existing.getStatus());
        assertEquals("KTV Nguyễn Hải", existing.getTechnicianName());
    }

    @Test
    void askProductQuestion_savesPublicQaEntry() {
        Product tv = new Product();
        tv.setProductID(1);
        tv.setName("Smart Tivi Samsung 4K");
        when(productService.getById(1)).thenReturn(tv);

        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = productController.askProductQuestion(1, "Anh Nam", "Tivi này có hỗ trợ AirPlay 2 không?", null, ra);

        assertEquals("redirect:/products/1#productQaSection", view);
        ArgumentCaptor<ProductQuestion> captor = ArgumentCaptor.forClass(ProductQuestion.class);
        verify(questionRepository).save(captor.capture());
        assertEquals("Anh Nam", captor.getValue().getAskerName());
        assertTrue(captor.getValue().getQuestionText().contains("AirPlay"));
    }

    @Test
    void cartAddToCart_appliesRunningFlashSaleDiscountAutomatically() {
        CartController cartController = new CartController();
        ReflectionTestUtils.setField(cartController, "productService", productService);
        ReflectionTestUtils.setField(cartController, "variantRepository", mock(ProductVariantRepository.class));
        ReflectionTestUtils.setField(cartController, "flashSaleRepository", flashSaleRepository);

        Product ac = new Product();
        ac.setProductID(12);
        ac.setName("Điều Hòa Daikin Inverter 1.5 HP");
        ac.setPrice(new BigDecimal("12000000"));
        ac.setStock(10);
        ac.setIsActive(true);

        FlashSale fs = new FlashSale();
        fs.setFlashSaleID(5);
        fs.setProduct(ac);
        fs.setDiscountPercent(20);
        fs.setSlotLimit(10);
        fs.setSoldSlots(2);
        fs.setActive(true);

        when(productService.getById(12)).thenReturn(ac);
        when(flashSaleRepository.findByProduct_ProductIDAndActiveTrue(12)).thenReturn(List.of(fs));

        MockHttpSession session = new MockHttpSession();
        var resp = cartController.addToCartAjax(12, null, 1, null, null, session);
        assertEquals(200, resp.getStatusCode().value());

        Cart cart = (Cart) session.getAttribute("cart");
        assertNotNull(cart);
        CartItem item = cart.getItems().get("12");
        assertNotNull(item);
        assertEquals(new BigDecimal("9600000"), item.getPrice());
        assertTrue(item.getVariantName().contains("Flash Sale -20%"));
    }
}
