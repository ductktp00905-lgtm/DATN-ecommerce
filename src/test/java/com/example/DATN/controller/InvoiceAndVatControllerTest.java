package com.example.DATN.controller;

import com.example.DATN.controller.admin.AdminOrderController;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderDetail;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.PaymentRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.OrderService;
import com.example.DATN.service.impl.OrderServiceImpl;
import com.example.DATN.util.InvoiceHelper;
import com.example.DATN.util.VietnameseNumberToWords;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.FileTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceAndVatControllerTest {

    @Test
    void vietnameseNumberToWordsFormatsAccountingCurrencyAccurately() {
        assertEquals("Không đồng.", VietnameseNumberToWords.toCurrencyText(BigDecimal.ZERO));
        assertEquals("Mười lăm nghìn đồng chẵn.", VietnameseNumberToWords.toCurrencyText(15_000L));
        assertEquals("Một triệu không trăm linh năm nghìn đồng chẵn.", VietnameseNumberToWords.toCurrencyText(1_005_000L));
        assertEquals("Hai mươi tám triệu một trăm mười một nghìn đồng chẵn.", VietnameseNumberToWords.toCurrencyText(new BigDecimal("28111000")));
        assertEquals("Một tỷ hai trăm năm mươi triệu đồng chẵn.", VietnameseNumberToWords.toCurrencyText(1_250_000_000L));
    }

    @Test
    void taxCodeValidationAndProvinceLookupWorkLikeRealVietnamTaxSystem() {
        assertTrue(InvoiceHelper.isValidTaxCode("0316892097"));
        assertTrue(InvoiceHelper.isValidTaxCode("0316892097-001"));
        assertTrue(InvoiceHelper.isValidTaxCode("0316892097001"));
        assertEquals("0316892097-001", InvoiceHelper.normalizeTaxCode("0316892097001"));

        assertFalse(InvoiceHelper.isValidTaxCode("12345"));
        assertFalse(InvoiceHelper.isValidTaxCode("031689209A"));

        Map<String, Object> hcm = InvoiceHelper.lookupTaxCodeInfo("0316892097");
        assertEquals(Boolean.TRUE, hcm.get("valid"));
        assertTrue(String.valueOf(hcm.get("taxDepartment")).contains("Hồ Chí Minh"));
        assertNotNull(hcm.get("suggestedCompanyName"));

        Map<String, Object> hnBranch = InvoiceHelper.lookupTaxCodeInfo("0101245486002");
        assertEquals(Boolean.TRUE, hnBranch.get("valid"));
        assertEquals("0101245486-002", hnBranch.get("normalizedTaxCode"));
        assertTrue(String.valueOf(hnBranch.get("taxDepartment")).contains("Hà Nội"));
    }

    @Test
    void invoiceDocumentReconcilesVat10PercentAndGeneratesWellFormedCircular78Xml() {
        Order order = sampleOrder(4165, "COMPLETED");
        order.setVatCompanyName("CÔNG TY TNHH CÔNG NGHỆ AN KHANG");
        order.setVatTaxCode("0312345678");
        order.setVatAddress("Số 72 Lê Thánh Tôn, Quận 1, TP. Hồ Chí Minh");
        order.setVatEmail("ketoan@ankhang.vn");
        order.setVatStatus("ISSUED");
        order.setVatInvoiceNumber("00004165");
        order.setVatIssuedAt(LocalDateTime.of(2026, 12, 29, 14, 30, 0));

        Payment payment = new Payment();
        payment.setMethod("VNPAY");
        payment.setStatus("SUCCESS");

        InvoiceHelper.InvoiceDocument doc = InvoiceHelper.buildDocument(order, payment, new StoreSetting(), "vat");

        assertTrue(doc.vatMode());
        assertTrue(doc.vatIssued());
        assertEquals("1/001", doc.templateNo());
        assertEquals("C26TFH", doc.serialNo());
        assertEquals("00004165", doc.invoiceNumber());
        assertEquals(doc.grandTotal(), doc.preTaxTotal().add(doc.vatAmount()));
        assertEquals(10, doc.sellerTaxChars().size());
        assertEquals(10, doc.buyerTaxChars().size());
        assertFalse(doc.qrCells().isEmpty());
        assertTrue(doc.totalInWords().endsWith("đồng chẵn."));

        String xml = InvoiceHelper.buildElectronicInvoiceXml(doc);
        assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"));
        assertTrue(xml.contains("<HDon "));
        assertTrue(xml.contains("<THDon>HÓA ĐƠN GIÁ TRỊ GIA TĂNG</THDon>"));
        assertTrue(xml.contains("<MST>0312345678</MST>"));
        assertTrue(xml.contains("<MCCQT>"));
        assertTrue(xml.contains("<SignatureStatus>VALID</SignatureStatus>"));
    }

    @Test
    void orderServiceValidatesMstSavesRequestAndIssuesVatInvoice() {
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderStatusHistoryRepository historyRepo = mock(OrderStatusHistoryRepository.class);

        OrderServiceImpl service = new OrderServiceImpl();
        ReflectionTestUtils.setField(service, "orderRepository", orderRepo);
        ReflectionTestUtils.setField(service, "orderStatusHistoryRepository", historyRepo);

        Order pendingOrder = sampleOrder(501, "PENDING");
        when(orderRepo.findById(501)).thenReturn(Optional.of(pendingOrder));
        when(orderRepo.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        // Reject invalid MST
        assertThrows(IllegalStateException.class, () ->
                service.updateVatInvoice(501, "Công ty ABC", "1234", "HN", "a@b.vn", "Anh A", "customer"));

        // Accept valid MST on active order -> REQUESTED
        Order saved = service.updateVatInvoice(501, "CÔNG TY TNHH MINH PHÁT", "0101245486001",
                "54 Liễu Giai, Ba Đình, Hà Nội", "ketoan@minhphat.vn", "Nguyễn Văn A", "customer");
        assertEquals("0101245486-001", saved.getVatTaxCode());
        assertEquals("REQUESTED", saved.getVatStatus());
        assertEquals("00000501", saved.getVatInvoiceNumber());
        assertNotNull(saved.getVatTaxAuthorityCode());

        // Admin explicitly issues VAT invoice -> ISSUED
        Order issued = service.issueVatInvoice(501, "admin");
        assertEquals("ISSUED", issued.getVatStatus());
        assertNotNull(issued.getVatIssuedAt());

        // Completed order auto-issues immediately when customer submits VAT request
        Order completedOrder = sampleOrder(502, "COMPLETED");
        when(orderRepo.findById(502)).thenReturn(Optional.of(completedOrder));
        Order autoIssued = service.updateVatInvoice(502, "CÔNG TY CP AN PHÚ", "0316892097",
                "Quận 1, TP.HCM", "vat@anphu.vn", "Chị B", "customer");
        assertEquals("ISSUED", autoIssued.getVatStatus());
        assertNotNull(autoIssued.getVatIssuedAt());
    }

    @Test
    void customerAndAdminControllersServeOfficialInvoiceSheetAndXmlExport() {
        OrderService orderService = mock(OrderService.class);
        UserRepository userRepo = mock(UserRepository.class);
        PaymentRepository paymentRepo = mock(PaymentRepository.class);

        Order order = sampleOrder(777, "COMPLETED");
        User owner = order.getUser();
        Payment payment = new Payment();
        payment.setMethod("CASH");
        payment.setStatus("SUCCESS");

        when(userRepo.findByUsername("customer1")).thenReturn(Optional.of(owner));
        when(orderService.getById(777)).thenReturn(order);
        when(paymentRepo.findByOrder_OrderID(777)).thenReturn(payment);

        OrderController customerCtrl = new OrderController();
        ReflectionTestUtils.setField(customerCtrl, "orderService", orderService);
        ReflectionTestUtils.setField(customerCtrl, "userRepository", userRepo);
        ReflectionTestUtils.setField(customerCtrl, "paymentRepository", paymentRepo);

        Authentication auth = new UsernamePasswordAuthenticationToken(
                "customer1", "pw", List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));

        Model customerModel = new ExtendedModelMap();
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        String view = customerCtrl.viewOfficialInvoice(777, "retail", auth, customerModel, ra);
        assertEquals("order/invoice", view);
        assertNotNull(customerModel.getAttribute("doc"));
        assertEquals("/orders/777", customerModel.getAttribute("backUrl"));

        ResponseEntity<byte[]> xmlResp = customerCtrl.downloadInvoiceXml(777, "retail", auth);
        assertEquals(200, xmlResp.getStatusCode().value());
        String xmlBody = new String(xmlResp.getBody(), StandardCharsets.UTF_8);
        assertTrue(xmlBody.contains("<HDon"));
        assertTrue(xmlBody.contains("00000777"));

        // Admin invoice & VAT issuance
        AdminOrderController adminCtrl = new AdminOrderController();
        ReflectionTestUtils.setField(adminCtrl, "orderService", orderService);
        ReflectionTestUtils.setField(adminCtrl, "paymentRepository", paymentRepo);

        Model adminModel = new ExtendedModelMap();
        String adminView = adminCtrl.viewOfficialInvoice(777, "vat", adminModel, new RedirectAttributesModelMap());
        assertEquals("order/invoice", adminView);
        assertEquals("/admin/orders/777", adminModel.getAttribute("backUrl"));
        assertEquals(Boolean.TRUE, adminModel.getAttribute("isAdminView"));

        Order issuedOrder = sampleOrder(777, "COMPLETED");
        issuedOrder.setVatStatus("ISSUED");
        issuedOrder.setVatInvoiceNumber("00000777");
        when(orderService.issueVatInvoice(777, "admin")).thenReturn(issuedOrder);
        RedirectAttributesModelMap adminRa = new RedirectAttributesModelMap();
        String redirect = adminCtrl.issueVatInvoice(777, null, null, null, null, null, () -> "admin", adminRa);
        assertEquals("redirect:/admin/orders/777", redirect);
        assertNotNull(adminRa.getFlashAttributes().get("successMessage"));
    }

    @Test
    void rendersOfficialInvoiceHtmlTemplateWithoutSpelOrSyntaxErrors() {
        FileTemplateResolver resolver = new FileTemplateResolver();
        resolver.setPrefix("src/main/resources/templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        resolver.setTemplateMode("HTML");

        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        Order order = sampleOrder(4165, "COMPLETED");
        order.setVatCompanyName("CÔNG TY TNHH CÔNG NGHỆ AN KHANG");
        order.setVatTaxCode("0312345678");
        order.setVatAddress("72 Lê Thánh Tôn, Quận 1, TP.HCM");
        order.setVatEmail("ketoan@ankhang.vn");
        order.setVatStatus("ISSUED");
        order.setVatInvoiceNumber("00004165");
        order.setVatIssuedAt(LocalDateTime.of(2026, 12, 29, 15, 0, 0));

        Payment payment = new Payment();
        payment.setMethod("VNPAY");
        payment.setStatus("SUCCESS");

        InvoiceHelper.InvoiceDocument vatDoc = InvoiceHelper.buildDocument(order, payment, new StoreSetting(), "vat");

        var webApp = JakartaServletWebApplication.buildApplication(new MockServletContext());
        var exchange = webApp.buildExchange(new MockHttpServletRequest(), new MockHttpServletResponse());
        WebContext ctx = new WebContext(exchange);
        ctx.setVariable("order", order);
        ctx.setVariable("payment", payment);
        ctx.setVariable("doc", vatDoc);
        ctx.setVariable("isAdminView", false);
        ctx.setVariable("backUrl", "/orders/4165");
        ctx.setVariable("xmlUrl", "/orders/4165/invoice/xml?type=vat");
        ctx.setVariable("switchBaseUrl", "/orders/4165/invoice");

        String html = engine.process("order/invoice", ctx);
        assertTrue(html.contains("HÓA ĐƠN GIÁ TRỊ GIA TĂNG"));
        assertTrue(html.contains("00004165"));
        assertTrue(html.contains("CÔNG TY TNHH CÔNG NGHỆ AN KHANG"));
        assertTrue(html.contains("Signature Valid"));
        assertTrue(html.contains("Hai mươi tư triệu tám trăm chín mươi nghìn đồng chẵn."));
        assertTrue(html.contains("inv-mst-char"));

        // Also test Retail mode rendering cleanly
        InvoiceHelper.InvoiceDocument retailDoc = InvoiceHelper.buildDocument(order, payment, new StoreSetting(), "retail");
        ctx.setVariable("doc", retailDoc);
        String retailHtml = engine.process("order/invoice", ctx);
        assertTrue(retailHtml.contains("HÓA ĐƠN BÁN HÀNG"));
        assertTrue(retailHtml.contains("2/001"));
        assertTrue(retailHtml.contains("K26TFH"));
    }

    private Order sampleOrder(int id, String status) {
        User u = new User();
        u.setUserID(10);
        u.setUsername("customer1");
        u.setFullName("Nguyễn Minh Quân");
        u.setEmail("quan@example.com");
        u.setPhone("0987654321");

        Product p = new Product();
        p.setProductID(28);
        p.setName("Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1");
        p.setPrice(new BigDecimal("24890000"));

        OrderDetail d = new OrderDetail();
        d.setProduct(p);
        d.setVariantInfo("569 Lít - Đen Gương");
        d.setQuantity(1);
        d.setPrice(new BigDecimal("24890000"));

        Order o = new Order();
        o.setOrderID(id);
        o.setUser(u);
        o.setStatus(status);
        o.setCheckoutConfirmed(true);
        o.setOrderDate(LocalDateTime.of(2026, 12, 29, 10, 15, 0));
        o.setShippingAddress("Số 125 Cầu Giấy, Hà Nội");
        o.setTotalAmount(new BigDecimal("24890000"));
        o.setDiscountAmount(BigDecimal.ZERO);
        o.setOrderDetails(List.of(d));
        d.setOrder(o);
        return o;
    }
}
