package com.example.DATN.service;

import com.example.DATN.entity.Category;
import com.example.DATN.entity.Order;
import com.example.DATN.entity.Product;
import com.example.DATN.entity.ProductVariant;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.SupportTicket;
import com.example.DATN.entity.User;
import com.example.DATN.entity.Voucher;
import com.example.DATN.repository.OrderRepository;
import com.example.DATN.repository.ProductRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.SupportMessageRepository;
import com.example.DATN.repository.VoucherRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportAiAssistantServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private VoucherRepository voucherRepository;

    @Mock
    private StoreSettingRepository storeSettingRepository;

    @Mock
    private SupportMessageRepository messageRepository;

    @InjectMocks
    private SupportAiAssistantService service;

    private SupportTicket ticket;
    private Product tvProduct;
    private Product robotProduct;

    @BeforeEach
    void setUp() {
        User staff = new User();
        staff.setUserID(2);
        staff.setUsername("staff01");
        staff.setFullName("Nguyễn Minh Quân");
        staff.setRole("STAFF");

        ticket = new SupportTicket();
        ticket.setTicketID(10);
        ticket.setAssignedStaff(staff);

        StoreSetting setting = new StoreSetting();
        setting.setStoreName("FlareHub Flagship Store");
        setting.setAddress("134 Nguyễn Thái Học, Q.1, TP.HCM");
        setting.setPhone("1800.2097");
        setting.setEmail("cskh@flarehub.vn");
        setting.setOpeningHours("08:00 - 21:30");
        lenient().when(storeSettingRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(setting));

        Category tvCat = new Category();
        tvCat.setCategoryName("Tivi & Thiết bị nghe nhìn");
        tvProduct = new Product();
        tvProduct.setProductID(1);
        tvProduct.setName("Smart Tivi Samsung Crystal UHD 4K");
        tvProduct.setIsActive(true);
        tvProduct.setCategory(tvCat);
        tvProduct.setPrice(new BigDecimal("11990000"));
        ProductVariant tv55 = new ProductVariant();
        tv55.setVariantID(101);
        tv55.setVariantName("55 inch - Đen Titan");
        tv55.setAttributeSize("55 inch");
        tv55.setAttributeColor("Đen Titan");
        tv55.setPrice(new BigDecimal("11990000"));
        tv55.setStock(8);
        tv55.setIsDefault(true);
        ProductVariant tv65 = new ProductVariant();
        tv65.setVariantID(102);
        tv65.setVariantName("65 inch - Đen Titan");
        tv65.setAttributeSize("65 inch");
        tv65.setAttributeColor("Đen Titan");
        tv65.setPrice(new BigDecimal("14490000"));
        tv65.setStock(5);
        tv65.setIsDefault(false);
        tvProduct.setVariants(List.of(tv55, tv65));

        Category robotCat = new Category();
        robotCat.setCategoryName("Robot hút bụi & Smart Home");
        robotProduct = new Product();
        robotProduct.setProductID(2);
        robotProduct.setName("Robot Hút Bụi Lau Nhà Dreame L10s Ultra");
        robotProduct.setIsActive(true);
        robotProduct.setCategory(robotCat);
        robotProduct.setPrice(new BigDecimal("12990000"));
        ProductVariant robotBlack = new ProductVariant();
        robotBlack.setVariantID(201);
        robotBlack.setVariantName("Bản Đặc Biệt - Đen Mờ");
        robotBlack.setAttributeColor("Đen Mờ");
        robotBlack.setPrice(new BigDecimal("13490000"));
        robotBlack.setStock(7);
        robotBlack.setIsDefault(true);
        robotProduct.setVariants(List.of(robotBlack));

        lenient().when(productRepository.findAll()).thenReturn(List.of(tvProduct, robotProduct));
        lenient().when(voucherRepository.findAll()).thenReturn(List.of());
    }

    @Test
    void generateReply_matchesProductBudgetAndSpecificVariant() {
        var res = service.generateReply(ticket, null, "tư vấn tivi 65 inch dưới 15 triệu");

        assertFalse(res.usedGemini());
        assertEquals("Trợ lý AI FlareHub", res.senderName());
        assertTrue(res.replyText().contains("65 inch"));
        assertTrue(res.replyText().contains("14.490.000"));
        assertEquals(1, res.recommendedProducts().size());
        assertEquals(1, res.recommendedProducts().get(0).getProductID());
    }

    @Test
    void generateReply_looksUpSpecificOrderForLoggedInCustomer() {
        User customer = new User();
        customer.setUserID(99);
        customer.setFullName("Trần Tùng");

        Order order = new Order();
        order.setOrderID(42);
        order.setStatus("SHIPPING");
        order.setTotalAmount(new BigDecimal("13490000"));
        order.setOrderDate(LocalDateTime.of(2026, 12, 17, 10, 30));
        order.setShippingAddress("Quận 1, TP.HCM");

        when(orderRepository.findOrdersForCustomerOrBehalf(99)).thenReturn(List.of(order));

        var res = service.generateReply(ticket, customer, "Kiểm tra đơn #42 giúp mình");

        assertTrue(res.replyText().contains("#42"));
        assertTrue(res.replyText().contains("Đang giao hàng"));
        assertTrue(res.replyText().contains("13.490.000"));
        assertTrue(res.recommendedProducts().isEmpty());
    }

    @Test
    void generateReply_promptsGuestToLoginWhenCheckingOrders() {
        var res = service.generateReply(ticket, null, "Kiểm tra đơn hàng của tôi");

        assertTrue(res.replyText().contains("/auth/login"));
        assertTrue(res.replyText().contains("1800.2097"));
        verifyNoInteractions(orderRepository);
    }

    @Test
    void generateReply_listsActiveVouchersFromDatabase() {
        Voucher v = new Voucher();
        v.setCode("FLARE500");
        v.setDiscountType("AMOUNT");
        v.setDiscountValue(new BigDecimal("500000"));
        v.setMinOrderAmount(new BigDecimal("5000000"));
        v.setQuantity(100);
        v.setUsedCount(10);
        v.setActive(true);
        v.setStartDate(LocalDateTime.now().minusDays(1));
        v.setEndDate(LocalDateTime.now().plusDays(10));
        when(voucherRepository.findAll()).thenReturn(List.of(v));

        var res = service.generateReply(ticket, null, "Hiện có mã giảm giá nào không?");

        assertTrue(res.replyText().contains("FLARE500"));
        assertTrue(res.replyText().contains("500.000"));
    }

    @Test
    void generateReply_handlesWarrantyAndGeneralDifficultiesNeverSilent() {
        var warranty = service.generateReply(ticket, null, "Máy bị lỗi không lên nguồn, bảo hành thế nào?");
        assertTrue(warranty.replyText().contains("1 đổi 1 trong 30 ngày"));
        assertTrue(warranty.replyText().contains("Nguyễn Minh Quân"));

        var general = service.generateReply(ticket, null, "Mình đang gặp khó khăn cần giúp đỡ");
        assertNotNull(general.replyText());
        assertFalse(general.replyText().isBlank());
        assertTrue(general.replyText().contains("Nguyễn Minh Quân"));
    }

    @Test
    void extractGeminiText_parsesStandardResponseAndFallsBackWhenApiFails() {
        String sample = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Xin chào!\\nFlareHub hỗ trợ ngay.\"}]}}]}";
        assertEquals("Xin chào!\nFlareHub hỗ trợ ngay.", SupportAiAssistantService.extractGeminiText(sample));

        String withThought = "{\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true,\"text\":\"Suy luận ẩn...\"},{\"text\":\"Chào bạn, kết nối thành công!\"}]}}]}";
        assertEquals("Chào bạn, kết nối thành công!", SupportAiAssistantService.extractGeminiText(withThought));

        String modelsJson = "{\"models\":["
                + "{\"name\":\"models/text-embedding-004\",\"supportedGenerationMethods\":[\"embedContent\"]},"
                + "{\"name\":\"models/gemini-2.5-flash-lite\",\"supportedGenerationMethods\":[\"generateContent\"]},"
                + "{\"name\":\"models/gemini-3.5-flash-lite\",\"supportedGenerationMethods\":[\"generateContent\"]},"
                + "{\"name\":\"models/gemini-3.5-flash\",\"supportedGenerationMethods\":[\"generateContent\"]}"
                + "]}";
        var discovered = SupportAiAssistantService.parseGenerateContentModels(modelsJson);
        assertEquals(List.of("gemini-3.5-flash-lite", "gemini-2.5-flash-lite", "gemini-3.5-flash"), discovered);

        SupportAiAssistantService failingGeminiService = spy(service);
        ReflectionTestUtils.setField(failingGeminiService, "geminiApiKey", "dummy-key");
        try {
            doThrow(new RuntimeException("Simulated network timeout"))
                    .when(failingGeminiService).callGeminiChat(anyString(), anyList(), anyString());
        } catch (Exception ignored) {
        }

        var fallback = failingGeminiService.generateReply(ticket, null, "Địa chỉ cửa hàng ở đâu?");
        assertFalse(fallback.usedGemini());
        assertTrue(fallback.replyText().contains("134 Nguyễn Thái Học"));
    }

    @Test
    void generateReply_handlesNaturalBrowsingWaitingFollowUpAndAuthenticityFlexibly() {
        var waiting = service.generateReply(ticket, null, "đợi mình xem sản phẩm xong rồi sẽ nhờ bạn tư vấn tiếp nhé");
        assertTrue(waiting.replyText().contains("thoải mái xem"));
        assertFalse(waiting.replyText().contains("chưa rõ chủ đề"));
        assertTrue(waiting.recommendedProducts().isEmpty());

        var trust = service.generateReply(ticket, null, "hàng bên shop có chính hãng không?");
        assertTrue(trust.replyText().contains("chính hãng"));
        assertTrue(trust.recommendedProducts().isEmpty());

        var ack = service.generateReply(ticket, null, "ok bạn");
        assertTrue(ack.replyText().contains("Dạ vâng"));
        assertTrue(ack.recommendedProducts().isEmpty());

        // Follow-up context referencing the last product card sent in this ticket
        com.example.DATN.entity.SupportMessage prevCard = new com.example.DATN.entity.SupportMessage();
        prevCard.setSenderType("BOT");
        prevCard.setProductId(1);
        prevCard.setContent("Gợi ý sản phẩm: Smart Tivi Samsung Crystal UHD 4K");
        when(messageRepository.findByTicket_TicketIDOrderByCreatedAtAsc(10)).thenReturn(List.of(prevCard));

        var followUp = service.generateReply(ticket, null, "mẫu đó có những màu nào?");
        assertTrue(followUp.replyText().contains("Smart Tivi Samsung Crystal UHD 4K"));
        assertTrue(followUp.replyText().contains("55 inch"));
        assertTrue(followUp.recommendedProducts().isEmpty());
    }

    @Test
    void generateReply_answersBotIdentityDirectlyWithoutDumpingUnrelatedProducts() {
        Category secCat = new Category();
        secCat.setCategoryName("An ninh & Nhà thông minh");
        Product camera = new Product();
        camera.setProductID(15);
        camera.setName("Camera An Ninh Xoay 360 Ngoài Trời Ezviz C8W 4MP 2K+");
        camera.setIsActive(true);
        camera.setCategory(secCat);
        camera.setPrice(new BigDecimal("1390000"));
        when(productRepository.findAll()).thenReturn(List.of(tvProduct, robotProduct, camera));

        var identity = service.generateReply(ticket, null, "bạn là trợ lý AI hả");
        assertTrue(identity.replyText().contains("Trợ lý AI"));
        assertTrue(identity.replyText().contains("Nguyễn Minh Quân"));
        assertFalse(identity.replyText().contains("Camera"));
        assertTrue(identity.recommendedProducts().isEmpty());

        var capabilities = service.generateReply(ticket, null, "bạn làm được gì");
        assertTrue(capabilities.replyText().contains("Tư vấn sản phẩm"));
        assertTrue(capabilities.recommendedProducts().isEmpty());

        var overview = service.generateReply(ticket, null, "shop bán những gì");
        assertTrue(overview.replyText().contains("Tivi & Thiết bị nghe nhìn"));
        assertTrue(overview.recommendedProducts().isEmpty());

        var complaint = service.generateReply(ticket, null, "hỏi 1 đằng trả lời 1 nẻo");
        assertTrue(complaint.replyText().contains("xin lỗi"));
        assertTrue(complaint.recommendedProducts().isEmpty());
    }

    @Test
    void generateReply_strictlyRecommendsOnlyRequestedProductTypeAndBrand() {
        Category kitchenCat = new Category();
        kitchenCat.setCategoryName("Gia dụng nhà bếp");

        Product riceCooker = new Product();
        riceCooker.setProductID(17);
        riceCooker.setName("Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F");
        riceCooker.setIsActive(true);
        riceCooker.setCategory(kitchenCat);
        riceCooker.setPrice(new BigDecimal("6490000"));
        riceCooker.setStock(10);

        Product airFryer = new Product();
        airFryer.setProductID(13);
        airFryer.setName("Nồi Chiên Không Dầu Điện Tử Philips 7.2 Lít");
        airFryer.setIsActive(true);
        airFryer.setCategory(kitchenCat);
        airFryer.setPrice(new BigDecimal("2790000"));
        airFryer.setStock(12);

        Product cooktop = new Product();
        cooktop.setProductID(16);
        cooktop.setName("Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS");
        cooktop.setIsActive(true);
        cooktop.setCategory(kitchenCat);
        cooktop.setPrice(new BigDecimal("12490000"));
        cooktop.setStock(8);

        Category tvCat = tvProduct.getCategory();
        Product soundbar = new Product();
        soundbar.setProductID(3);
        soundbar.setName("Loa Thanh Soundbar Samsung Chuẩn 3.1.2 Kênh");
        soundbar.setIsActive(true);
        soundbar.setCategory(tvCat);
        soundbar.setPrice(new BigDecimal("4890000"));
        soundbar.setStock(15);

        Product sonyTv = new Product();
        sonyTv.setProductID(20);
        sonyTv.setName("Google Tivi Sony 4K Bravia X75K");
        sonyTv.setIsActive(true);
        sonyTv.setCategory(tvCat);
        sonyTv.setPrice(new BigDecimal("10990000"));
        sonyTv.setStock(10);

        when(productRepository.findAll()).thenReturn(List.of(tvProduct, sonyTv, soundbar, riceCooker, airFryer, cooktop));

        // 1. Asking for rice cooker must NEVER recommend air fryer or induction cooktop
        var riceRes = service.generateReply(ticket, null, "tư vấn mua nồi cơm điện cao tần");
        assertEquals(1, riceRes.recommendedProducts().size());
        assertEquals(17, riceRes.recommendedProducts().get(0).getProductID());

        // 2. Asking for TV must NEVER recommend Soundbar even though same category
        var tvRes = service.generateReply(ticket, null, "tư vấn tivi giúp mình");
        assertTrue(tvRes.recommendedProducts().stream().allMatch(p -> p.getName().toLowerCase().contains("tivi")));
        assertTrue(tvRes.recommendedProducts().stream().noneMatch(p -> p.getProductID().equals(3)));

        // 3. Asking specifically for Samsung TV returns ONLY Samsung TV (not Sony TV or Samsung Soundbar)
        var samsungTvRes = service.generateReply(ticket, null, "cho mình tham khảo tivi samsung");
        assertEquals(1, samsungTvRes.recommendedProducts().size());
        assertEquals(1, samsungTvRes.recommendedProducts().get(0).getProductID());
    }

    @Test
    void generateReply_explicitlyStatesWhenProductVariantIsMissingOrOutOfStock() {
        // 1. Product not carried by shop (e.g. projector / laptop / brand not in catalog)
        var noProjector = service.generateReply(ticket, null, "shop có bán máy chiếu không?");
        assertTrue(noProjector.replyText().toLowerCase().contains("chưa có"), "Should explicitly state product is unavailable");
        assertTrue(noProjector.recommendedProducts().isEmpty());

        var noToshibaTv = service.generateReply(ticket, null, "shop có tivi toshiba không?");
        assertTrue(noToshibaTv.replyText().toLowerCase().contains("chưa có"), "Should explicitly state unavailable brand");
        assertTrue(noToshibaTv.recommendedProducts().isEmpty());

        // 2. Product exists (Samsung TV), but requested variant (85 inch màu đỏ) does NOT exist
        var missingVariant = service.generateReply(ticket, null, "tivi samsung 85 inch màu đỏ còn không?");
        assertTrue(missingVariant.replyText().toLowerCase().contains("chưa có phiên bản"), "Should explicitly report missing variant");
        assertTrue(missingVariant.replyText().contains("55 inch"), "Should list available in-stock variants");

        // 3. Requested variant exists (65 inch) but stock == 0 -> explicitly state out of stock
        tvProduct.getVariants().get(1).setStock(0);
        var oosVariant = service.generateReply(ticket, null, "tivi samsung 65 inch còn hàng không?");
        assertTrue(oosVariant.replyText().toLowerCase().contains("tạm hết hàng"), "Should state the 65 inch variant is out of stock");
        assertTrue(oosVariant.replyText().contains("55 inch"), "Should mention alternative in-stock variant");

        // 4. All variants out of stock -> explicitly state product is out of stock
        tvProduct.getVariants().get(0).setStock(0);
        tvProduct.setStock(0);
        var oosProduct = service.generateReply(ticket, null, "cho mình hỏi tivi samsung");
        assertTrue(oosProduct.replyText().toLowerCase().contains("tạm hết hàng"), "Should state entire product is out of stock");
    }

    @Test
    void extractGeminiText_concatenatesAllNonThoughtPartsNeverTruncatingToLastChunk() {
        String multiPart = "{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{\"parts\":["
                + "{\"thought\":true,\"text\":\"Suy luận nội bộ không hiển thị...\"},"
                + "{\"text\":\"Dạ ngoài tủ lạnh ra, FLAREHUB còn rất nhiều sản phẩm như **Tivi 4K**, **Máy giặt Inverter** và **Điều hòa**.\"},"
                + "{\"text\":\" Bạn đang cần tìm thiết bị cho phòng nào (phòng khách, phòng ngủ hay nhà bếp) \"},"
                + "{\"text\":\"bạn nhé?\"}"
                + "]}}]}";

        String extracted = SupportAiAssistantService.extractGeminiText(multiPart);
        assertNotNull(extracted);
        assertTrue(extracted.contains("Dạ ngoài tủ lạnh ra"), "Must keep earlier parts, never overwrite with last chunk");
        assertTrue(extracted.contains("Tivi 4K"));
        assertTrue(extracted.endsWith("bạn nhé?"));
        assertFalse(extracted.contains("Suy luận nội bộ"), "Must skip thought=true parts");
    }

    @Test
    void generateReply_handlesExclusionQueryWithoutRecommendingExcludedCategory() {
        Category fridgeCat = new Category();
        fridgeCat.setCategoryName("Tủ lạnh & Tủ đông");
        Product fridge = new Product();
        fridge.setProductID(28);
        fridge.setName("Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1");
        fridge.setIsActive(true);
        fridge.setCategory(fridgeCat);
        fridge.setPrice(new BigDecimal("24890000"));
        fridge.setStock(6);

        when(productRepository.findAll()).thenReturn(List.of(tvProduct, robotProduct, fridge));

        var res = service.generateReply(ticket, null, "ngoài tủ lạnh ra còn gì không");

        assertFalse(res.usedGemini());
        assertTrue(res.replyText().contains("Tivi & Thiết bị nghe nhìn"), "Should list other available categories");
        assertTrue(res.replyText().contains("Robot hút bụi & Smart Home"), "Should list other available categories");
        assertFalse(res.replyText().contains("Hitachi"), "Must NOT suggest the excluded refrigerator");
        assertTrue(res.recommendedProducts().isEmpty(), "Must NOT attach a refrigerator card for an exclusion query");
    }

    @Test
    void generateReply_geminiControlsProductCardsAndStripsDirectiveTag() throws Exception {
        Category fridgeCat = new Category();
        fridgeCat.setCategoryName("Tủ lạnh & Tủ đông");
        Product fridge = new Product();
        fridge.setProductID(28);
        fridge.setName("Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1");
        fridge.setIsActive(true);
        fridge.setCategory(fridgeCat);
        fridge.setPrice(new BigDecimal("24890000"));
        fridge.setStock(6);

        when(productRepository.findAll()).thenReturn(List.of(tvProduct, robotProduct, fridge));

        SupportAiAssistantService geminiSpy = spy(service);
        ReflectionTestUtils.setField(geminiSpy, "geminiApiKey", "dummy-key-for-test");

        // Case A: Exclusion query -> Gemini returns full conversational reply + [[PRODUCTS:NONE]]
        doReturn("Dạ ngoài tủ lạnh ra, FLAREHUB còn rất nhiều dòng **Tivi 4K** và **Robot hút bụi thông minh** đang sẵn hàng ạ!\nBạn đang quan tâm nhóm nào để mình tư vấn kỹ hơn nhé?\n[[PRODUCTS:NONE]]")
                .when(geminiSpy).callGeminiChat(anyString(), anyList(), eq("ngoài tủ lạnh ra còn gì không"));

        var resOverview = geminiSpy.generateReply(ticket, null, "ngoài tủ lạnh ra còn gì không");
        assertTrue(resOverview.usedGemini());
        assertFalse(resOverview.replyText().contains("[[PRODUCTS"), "Hidden directive tag must be stripped");
        assertTrue(resOverview.replyText().contains("Robot hút bụi thông minh"));
        assertTrue(resOverview.recommendedProducts().isEmpty(), "NONE directive must attach zero cards");

        // Case B: Specific product recommendation -> Gemini picks exact ID [[PRODUCTS:2]]
        doReturn("Nếu bạn muốn sàn nhà sạch bong mà không cần tự lau, mẫu **Robot Hút Bụi Lau Nhà Dreame L10s Ultra** hiện đang cực kỳ đáng mua ạ!\n[[PRODUCTS:2]]")
                .when(geminiSpy).callGeminiChat(anyString(), anyList(), eq("tư vấn robot hút bụi lau nhà"));

        var resSpecific = geminiSpy.generateReply(ticket, null, "tư vấn robot hút bụi lau nhà");
        assertTrue(resSpecific.usedGemini());
        assertFalse(resSpecific.replyText().contains("[[PRODUCTS"));
        assertEquals(1, resSpecific.recommendedProducts().size());
        assertEquals(2, resSpecific.recommendedProducts().get(0).getProductID());

        // Case C: Double safety net — even if Gemini mistakenly includes an excluded product ID, strip it out
        var parsed = SupportAiAssistantService.parseGeminiProductsTag(
                "Bạn xem thử mẫu này nhé!\n[[PRODUCTS:28,1]]",
                List.of(tvProduct, robotProduct, fridge),
                java.util.Set.of("TU_LANH")
        );
        assertEquals("Bạn xem thử mẫu này nhé!", parsed.cleanText());
        assertEquals(1, parsed.selectedProducts().size());
        assertEquals(1, parsed.selectedProducts().get(0).getProductID());
    }

    @Test
    void generateReply_providesExpertConsultationForRoomAreaFamilySizeAndTechComparison() {
        var acRoom = service.generateReply(ticket, null, "phòng 20m2 nên chọn điều hòa mấy HP?");
        assertTrue(acRoom.replyText().contains("1.5 HP"));
        assertTrue(acRoom.replyText().contains("12.000 BTU"));

        var oledVsQled = service.generateReply(ticket, null, "OLED với QLED khác nhau thế nào?");
        assertTrue(oledVsQled.replyText().contains("OLED"));
        assertTrue(oledVsQled.replyText().contains("QLED"));
        assertTrue(oledVsQled.recommendedProducts().isEmpty());

        var familyFridge = service.generateReply(ticket, null, "nhà 4 người nên mua tủ lạnh bao nhiêu lít?");
        assertTrue(familyFridge.replyText().contains("300 – 450 lít"));
    }
}
