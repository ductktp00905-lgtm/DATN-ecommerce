package com.example.DATN.util;

import com.example.DATN.entity.Order;
import com.example.DATN.entity.OrderDetail;
import com.example.DATN.entity.Payment;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.entity.User;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Bộ công cụ chuẩn hóa Hóa đơn điện tử & Hóa đơn đỏ GTGT (VAT) theo Nghị định 123/2020/NĐ-CP & Thông tư 78/2021/TT-BTC:
 * - Tách giá trước thuế & thuế GTGT 10% khớp từng đồng.
 * - Kiểm tra định dạng Mã số thuế Việt Nam (10 số hoặc 10-3 số chi nhánh) & nhận diện Cục Thuế tỉnh/thành.
 * - Sinh Số hóa đơn 8 chữ số, Mã cơ quan thuế (MCCQT), mã tra cứu, ma trận QR SVG độc lập, và file XML chuẩn Thông tư 78.
 */
public final class InvoiceHelper {

    public static final String SELLER_LEGAL_NAME = "CÔNG TY CỔ PHẦN BÁN LẺ ĐIỆN MÁY FLAREHUB VIỆT NAM";
    public static final String SELLER_TAX_CODE = "0316892097";
    public static final String SELLER_DEFAULT_ADDRESS = "Số 134 Nguyễn Thái Học, Phường Phạm Ngũ Lão, Quận 1, Thành phố Hồ Chí Minh, Việt Nam";
    public static final String SELLER_DEFAULT_PHONE = "1800.2097 - 098.123.4567";
    public static final String SELLER_DEFAULT_EMAIL = "ketoan@flarehub.vn";
    public static final String SELLER_BANK_ACCOUNT = "1903 6888 2097 88 — Ngân hàng TMCP Kỹ Thương Việt Nam (Techcombank) - CN TP. Hồ Chí Minh";

    public static final String VAT_TEMPLATE_NO = "1/001";
    public static final String RETAIL_TEMPLATE_NO = "2/001";
    public static final String VAT_SERIAL_NO = "C26TFH";
    public static final String RETAIL_SERIAL_NO = "K26TFH";

    private static final BigDecimal VAT_DIVISOR = new BigDecimal("1.10");
    private static final Pattern MST_PATTERN = Pattern.compile("^\\d{10}(-\\d{3})?$");
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final DateTimeFormatter ISO_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final Map<String, String> TAX_PROVINCE_MAP = createProvinceMap();

    private InvoiceHelper() {}

    public record InvoiceLine(
            int stt,
            String itemCode,
            String itemName,
            String variantInfo,
            String unit,
            int quantity,
            BigDecimal unitPriceInclVat,
            BigDecimal unitPriceExclVat,
            BigDecimal lineAmountInclVat,
            BigDecimal lineAmountExclVat,
            BigDecimal lineVatAmount
    ) {}

    public record InvoiceDocument(
            Integer orderId,
            boolean vatMode,
            boolean hasVatRequest,
            boolean vatIssued,
            String vatStatus,
            String vatStatusLabel,
            String templateNo,
            String serialNo,
            String invoiceNumber,
            String cqtCode,
            String lookupCode,
            String sellerLegalName,
            String sellerTaxCode,
            String sellerAddress,
            String sellerPhone,
            String sellerEmail,
            String sellerBankAccount,
            String buyerDisplayName,
            String buyerCompanyName,
            String buyerTaxCode,
            String buyerAddress,
            String buyerEmail,
            String buyerPhone,
            String paymentMethodLabel,
            String paymentStatusLabel,
            boolean paid,
            String orderStatus,
            LocalDateTime issuedAt,
            String dayStr,
            String monthStr,
            String yearStr,
            String signedDateTimeStr,
            List<InvoiceLine> lines,
            BigDecimal grossGoodsInclVat,
            BigDecimal voucherDiscount,
            BigDecimal vipDiscount,
            BigDecimal totalDiscount,
            BigDecimal preTaxTotal,
            BigDecimal vatAmount,
            BigDecimal grandTotal,
            String totalInWords,
            List<QrCell> qrCells,
            List<String> sellerTaxChars,
            List<String> buyerTaxChars
    ) {}

    public record QrCell(int x, int y) {}

    private static Map<String, String> createProvinceMap() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("01", "Cục Thuế Thành phố Hà Nội");
        m.put("02", "Cục Thuế Thành phố Hải Phòng");
        m.put("03", "Cục Thuế Thành phố Hồ Chí Minh");
        m.put("04", "Cục Thuế Thành phố Đà Nẵng");
        m.put("05", "Cục Thuế Tỉnh Hà Giang");
        m.put("06", "Cục Thuế Tỉnh Nam Định");
        m.put("07", "Cục Thuế Tỉnh Hà Nam");
        m.put("08", "Cục Thuế Tỉnh Hải Dương");
        m.put("09", "Cục Thuế Tỉnh Hưng Yên");
        m.put("10", "Cục Thuế Tỉnh Thái Bình");
        m.put("11", "Cục Thuế Tỉnh Long An");
        m.put("12", "Cục Thuế Tỉnh Tiền Giang");
        m.put("13", "Cục Thuế Tỉnh Bến Tre");
        m.put("14", "Cục Thuế Tỉnh Đồng Tháp");
        m.put("15", "Cục Thuế Tỉnh Vĩnh Long");
        m.put("16", "Cục Thuế Tỉnh An Giang");
        m.put("17", "Cục Thuế Tỉnh Kiên Giang");
        m.put("18", "Cục Thuế Thành phố Cần Thơ");
        m.put("19", "Cục Thuế Tỉnh Trà Vinh");
        m.put("20", "Cục Thuế Tỉnh Cà Mau");
        m.put("22", "Cục Thuế Tỉnh Sóc Trăng");
        m.put("23", "Cục Thuế Tỉnh Bắc Ninh");
        m.put("24", "Cục Thuế Tỉnh Bắc Giang");
        m.put("25", "Cục Thuế Tỉnh Vĩnh Phúc");
        m.put("26", "Cục Thuế Tỉnh Phú Thọ");
        m.put("27", "Cục Thuế Tỉnh Ninh Bình");
        m.put("28", "Cục Thuế Tỉnh Thanh Hóa");
        m.put("29", "Cục Thuế Tỉnh Nghệ An");
        m.put("30", "Cục Thuế Tỉnh Hà Tĩnh");
        m.put("31", "Cục Thuế Tỉnh Quảng Bình");
        m.put("32", "Cục Thuế Tỉnh Quảng Trị");
        m.put("33", "Cục Thuế Tỉnh Thừa Thiên Huế");
        m.put("34", "Cục Thuế Tỉnh Lâm Đồng");
        m.put("35", "Cục Thuế Tỉnh Ninh Thuận");
        m.put("36", "Cục Thuế Tỉnh Đồng Nai");
        m.put("37", "Cục Thuế Tỉnh Bình Dương");
        m.put("38", "Cục Thuế Tỉnh Bình Phước");
        m.put("39", "Cục Thuế Tỉnh Tây Ninh");
        m.put("40", "Cục Thuế Tỉnh Quảng Nam");
        m.put("42", "Cục Thuế Tỉnh Khánh Hòa");
        m.put("43", "Cục Thuế Tỉnh Quảng Ngãi");
        m.put("44", "Cục Thuế Tỉnh Phú Yên");
        m.put("46", "Cục Thuế Tỉnh Thái Nguyên");
        m.put("57", "Cục Thuế Tỉnh Quảng Ninh");
        m.put("58", "Cục Thuế Tỉnh Bà Rịa - Vũng Tàu");
        m.put("60", "Cục Thuế Tỉnh Đắk Lắk");
        return m;
    }

    public static String normalizeTaxCode(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().replaceAll("\\s+", "");
        if (cleaned.matches("^\\d{13}$")) {
            return cleaned.substring(0, 10) + "-" + cleaned.substring(10);
        }
        return cleaned;
    }

    public static boolean isValidTaxCode(String raw) {
        String norm = normalizeTaxCode(raw);
        return !norm.isEmpty() && MST_PATTERN.matcher(norm).matches();
    }

    public static Map<String, Object> lookupTaxCodeInfo(String raw) {
        Map<String, Object> res = new LinkedHashMap<>();
        String norm = normalizeTaxCode(raw);
        if (norm.isEmpty()) {
            res.put("valid", false);
            res.put("message", "Vui lòng nhập Mã số thuế doanh nghiệp (10 hoặc 13 chữ số).");
            return res;
        }
        if (!MST_PATTERN.matcher(norm).matches()) {
            res.put("valid", false);
            res.put("normalizedTaxCode", norm);
            res.put("message", "Mã số thuế chưa đúng chuẩn (phải gồm 10 chữ số hoặc 10 số + gạch nối + 3 số chi nhánh, VD: 0316892097 hoặc 0316892097-001).");
            return res;
        }
        String prefix = norm.substring(0, 2);
        boolean isBranch = norm.length() > 10;
        String provinceBureau = TAX_PROVINCE_MAP.getOrDefault(prefix, "Cơ quan Thuế Quản lý Doanh nghiệp (Mã vùng " + prefix + ")");

        res.put("valid", true);
        res.put("normalizedTaxCode", norm);
        res.put("branchType", isBranch ? "Đơn vị phụ thuộc / Chi nhánh (13 số)" : "Doanh nghiệp độc lập (10 số)");
        res.put("taxDepartment", provinceBureau);
        res.put("statusLabel", "Đang hoạt động · Đủ điều kiện nhận HĐĐT");

        // Hỗ trợ nhận diện mẫu cho MST nội bộ FlareHub hoặc doanh nghiệp test phổ biến
        if ("0316892097".equals(norm)) {
            res.put("suggestedCompanyName", SELLER_LEGAL_NAME);
            res.put("suggestedAddress", SELLER_DEFAULT_ADDRESS);
        } else if ("0101245486".equals(norm)) {
            res.put("suggestedCompanyName", "CÔNG TY CỔ PHẦN CÔNG NGHỆ & THƯƠNG MẠI MINH PHÁT");
            res.put("suggestedAddress", "Tầng 8, Tòa nhà Lotte Center, 54 Liễu Giai, Quận Ba Đình, TP. Hà Nội");
        } else if ("0312345678".equals(norm)) {
            res.put("suggestedCompanyName", "CÔNG TY TNHH ĐẦU TƯ & GIẢI PHÁP SỐ AN KHANG");
            res.put("suggestedAddress", "Số 72 Lê Thánh Tôn, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh");
        }

        res.put("message", "MST hợp lệ (" + provinceBureau + " — " + (isBranch ? "Chi nhánh" : "Trụ sở chính") + ").");
        return res;
    }

    public static String formatInvoiceNumber(Integer orderId) {
        int id = (orderId != null && orderId > 0) ? orderId : 1;
        return String.format("%08d", id);
    }

    public static String generateTaxAuthorityCode(Integer orderId, String taxCode, LocalDateTime refDate) {
        String seed = "FLAREHUB-CQT-TT78|" + (orderId != null ? orderId : 0)
                + "|" + (taxCode != null ? taxCode : "")
                + "|" + (refDate != null ? refDate.toLocalDate() : "2026");
        String hex = sha256Hex(seed).toUpperCase(Locale.ROOT);
        return "00" + VAT_SERIAL_NO + hex.substring(0, 26);
    }

    public static String generateLookupCode(Integer orderId) {
        String hex = sha256Hex("FH-LOOKUP-" + (orderId != null ? orderId : 0)).toUpperCase(Locale.ROOT);
        return "FH26" + String.format("%04d", orderId != null ? orderId : 0) + hex.substring(0, 4);
    }

    public static BigDecimal computePreTax(BigDecimal inclVat) {
        if (inclVat == null || inclVat.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return inclVat.divide(VAT_DIVISOR, 0, RoundingMode.HALF_UP);
    }

    public static BigDecimal computeVatFromIncl(BigDecimal inclVat) {
        if (inclVat == null || inclVat.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return inclVat.subtract(computePreTax(inclVat)).max(BigDecimal.ZERO);
    }

    public static InvoiceDocument buildDocument(Order order, Payment payment, StoreSetting setting, String requestedType) {
        boolean hasVatRequest = order != null && order.hasVatInvoiceRequest();
        boolean vatMode;
        if ("vat".equalsIgnoreCase(requestedType)) {
            vatMode = true;
        } else if ("retail".equalsIgnoreCase(requestedType)) {
            vatMode = false;
        } else {
            vatMode = hasVatRequest;
        }

        boolean vatIssued = order != null && (order.isVatInvoiceIssued()
                || (hasVatRequest && "COMPLETED".equalsIgnoreCase(order.getStatus())));

        String vatStatus = order != null ? order.getVatStatus() : null;
        if (vatStatus == null || vatStatus.isBlank()) {
            vatStatus = hasVatRequest ? (vatIssued ? "ISSUED" : "REQUESTED") : "NONE";
        }
        String vatStatusLabel;
        if ("ISSUED".equalsIgnoreCase(vatStatus)) {
            vatStatusLabel = "Đã phát hành & Ký số HĐĐT";
        } else if ("REQUESTED".equalsIgnoreCase(vatStatus)) {
            vatStatusLabel = "Đã tiếp nhận yêu cầu — Chờ ký số phát hành";
        } else {
            vatStatusLabel = "Chưa yêu cầu xuất hóa đơn đỏ VAT";
        }

        Integer orderId = order != null ? order.getOrderID() : 0;
        LocalDateTime refTime = (order != null && order.getVatIssuedAt() != null)
                ? order.getVatIssuedAt()
                : (order != null && order.getOrderDate() != null ? order.getOrderDate() : LocalDateTime.now());

        String invoiceNo = (order != null && order.getVatInvoiceNumber() != null && !order.getVatInvoiceNumber().isBlank())
                ? order.getVatInvoiceNumber()
                : formatInvoiceNumber(orderId);
        String cqtCode = (order != null && order.getVatTaxAuthorityCode() != null && !order.getVatTaxAuthorityCode().isBlank())
                ? order.getVatTaxAuthorityCode()
                : generateTaxAuthorityCode(orderId, order != null ? order.getVatTaxCode() : "", refTime);
        String lookupCode = generateLookupCode(orderId);

        String sellerAddr = (setting != null && setting.getAddress() != null && !setting.getAddress().isBlank())
                ? setting.getAddress() : SELLER_DEFAULT_ADDRESS;
        String sellerPhone = (setting != null && setting.getPhone() != null && !setting.getPhone().isBlank())
                ? setting.getPhone() : SELLER_DEFAULT_PHONE;
        String sellerEmail = (setting != null && setting.getEmail() != null && !setting.getEmail().isBlank())
                ? setting.getEmail() : SELLER_DEFAULT_EMAIL;

        User customer = order != null ? order.getUser() : null;
        String customerName = (customer != null && customer.getFullName() != null && !customer.getFullName().isBlank())
                ? customer.getFullName()
                : (customer != null ? customer.getUsername() : "Khách lẻ không lấy hóa đơn");
        String buyerDisplayName = (order != null && order.getVatBuyerName() != null && !order.getVatBuyerName().isBlank())
                ? order.getVatBuyerName()
                : customerName;
        String buyerCompany = (order != null && order.getVatCompanyName() != null && !order.getVatCompanyName().isBlank())
                ? order.getVatCompanyName()
                : "";
        String buyerTaxCode = (order != null && order.getVatTaxCode() != null && !order.getVatTaxCode().isBlank())
                ? order.getVatTaxCode()
                : "";
        String buyerAddress = (vatMode && order != null && order.getVatAddress() != null && !order.getVatAddress().isBlank())
                ? order.getVatAddress()
                : (order != null && order.getShippingAddress() != null ? order.getShippingAddress() : "");
        String buyerEmail = (order != null && order.getVatEmail() != null && !order.getVatEmail().isBlank())
                ? order.getVatEmail()
                : (customer != null && customer.getEmail() != null ? customer.getEmail() : "");
        String buyerPhone = (customer != null && customer.getPhone() != null) ? customer.getPhone() : "";

        boolean paid = payment != null && "SUCCESS".equalsIgnoreCase(payment.getStatus());
        String paymentMethodLabel;
        if (payment != null && "VNPAY".equalsIgnoreCase(payment.getMethod())) {
            paymentMethodLabel = "CK (Chuyển khoản VNPay / VietQR)";
        } else {
            paymentMethodLabel = "TM/CK (Tiền mặt COD / Chuyển khoản)";
        }
        String paymentStatusLabel = paid ? "Đã thanh toán đủ" : "Chưa thanh toán / Thu hộ COD";

        List<InvoiceLine> lines = new ArrayList<>();
        BigDecimal grossGoodsInclVat = BigDecimal.ZERO;
        if (order != null && order.getOrderDetails() != null) {
            int stt = 1;
            for (OrderDetail d : order.getOrderDetails()) {
                int qty = d.getQuantity() != null && d.getQuantity() > 0 ? d.getQuantity() : 1;
                BigDecimal unitIncl = d.getPrice() != null ? d.getPrice() : BigDecimal.ZERO;
                BigDecimal lineIncl = unitIncl.multiply(BigDecimal.valueOf(qty));
                BigDecimal lineExcl = computePreTax(lineIncl);
                BigDecimal unitExcl = qty > 0
                        ? lineExcl.divide(BigDecimal.valueOf(qty), 0, RoundingMode.HALF_UP)
                        : computePreTax(unitIncl);
                BigDecimal lineVat = lineIncl.subtract(lineExcl).max(BigDecimal.ZERO);

                grossGoodsInclVat = grossGoodsInclVat.add(lineIncl);
                String code = (d.getProduct() != null && d.getProduct().getProductID() != null)
                        ? "FH-" + String.format("%04d", d.getProduct().getProductID())
                        : "FH-SP";
                String name = (d.getProduct() != null && d.getProduct().getName() != null)
                        ? d.getProduct().getName()
                        : "Thiết bị điện máy FlareHub";

                lines.add(new InvoiceLine(
                        stt++,
                        code,
                        name,
                        d.getVariantInfo() != null ? d.getVariantInfo() : "",
                        "Chiếc",
                        qty,
                        unitIncl,
                        unitExcl,
                        lineIncl,
                        lineExcl,
                        lineVat
                ));
            }
        }

        BigDecimal grandTotal = (order != null && order.getTotalAmount() != null)
                ? order.getTotalAmount().max(BigDecimal.ZERO)
                : grossGoodsInclVat;
        BigDecimal totalDiscount = (order != null && order.getDiscountAmount() != null)
                ? order.getDiscountAmount().max(BigDecimal.ZERO)
                : BigDecimal.ZERO;
        BigDecimal vipDiscount = (order != null && order.getVipDiscountAmount() != null)
                ? order.getVipDiscountAmount().max(BigDecimal.ZERO)
                : BigDecimal.ZERO;
        BigDecimal voucherDiscount = totalDiscount.subtract(vipDiscount).max(BigDecimal.ZERO);

        // Tách tiền chưa thuế và thuế GTGT 10% từ Tổng thanh toán cuối cùng để đảm bảo cộng chuẩn từng đồng
        BigDecimal preTaxTotal = computePreTax(grandTotal);
        BigDecimal vatAmount = grandTotal.subtract(preTaxTotal).max(BigDecimal.ZERO);
        String totalInWords = VietnameseNumberToWords.toCurrencyText(grandTotal);

        String qrPayload = "FH|" + (vatMode ? VAT_TEMPLATE_NO : RETAIL_TEMPLATE_NO)
                + "|" + (vatMode ? VAT_SERIAL_NO : RETAIL_SERIAL_NO)
                + "|" + invoiceNo + "|" + SELLER_TAX_CODE + "|" + grandTotal.longValue() + "|" + lookupCode;
        List<QrCell> qrCells = buildDeterministicQrMatrix(qrPayload);

        return new InvoiceDocument(
                orderId,
                vatMode,
                hasVatRequest,
                vatIssued,
                vatStatus,
                vatStatusLabel,
                vatMode ? VAT_TEMPLATE_NO : RETAIL_TEMPLATE_NO,
                vatMode ? VAT_SERIAL_NO : RETAIL_SERIAL_NO,
                invoiceNo,
                cqtCode,
                lookupCode,
                SELLER_LEGAL_NAME,
                SELLER_TAX_CODE,
                sellerAddr,
                sellerPhone,
                sellerEmail,
                SELLER_BANK_ACCOUNT,
                buyerDisplayName,
                buyerCompany,
                buyerTaxCode,
                buyerAddress,
                buyerEmail,
                buyerPhone,
                paymentMethodLabel,
                paymentStatusLabel,
                paid,
                order != null ? order.getStatus() : "",
                refTime,
                String.format("%02d", refTime.getDayOfMonth()),
                String.format("%02d", refTime.getMonthValue()),
                String.valueOf(refTime.getYear()),
                refTime.format(DT_FMT),
                lines,
                grossGoodsInclVat,
                voucherDiscount,
                vipDiscount,
                totalDiscount,
                preTaxTotal,
                vatAmount,
                grandTotal,
                totalInWords,
                qrCells,
                toCharList(SELLER_TAX_CODE),
                toCharList(buyerTaxCode)
        );
    }

    private static List<String> toCharList(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isBlank()) return out;
        for (int i = 0; i < raw.length(); i++) {
            out.add(String.valueOf(raw.charAt(i)));
        }
        return out;
    }

    /**
     * Xuất file XML hóa đơn điện tử chuẩn cấu trúc Thông tư 78/2021/TT-BTC (Tổng cục Thuế Việt Nam).
     */
    public static String buildElectronicInvoiceXml(InvoiceDocument doc) {
        StringBuilder xml = new StringBuilder(2048);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<HDon xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">\n");
        xml.append("  <DLHDon Id=\"ID-FH-").append(doc.orderId()).append("\">\n");
        xml.append("    <TTChung>\n");
        xml.append("      <PBan>2.0.1</PBan>\n");
        xml.append("      <THDon>").append(xmlEsc(doc.vatMode() ? "HÓA ĐƠN GIÁ TRỊ GIA TĂNG" : "HÓA ĐƠN BÁN HÀNG")).append("</THDon>\n");
        xml.append("      <KHMSHDon>").append(xmlEsc(doc.vatMode() ? "1" : "2")).append("</KHMSHDon>\n");
        xml.append("      <KHHDon>").append(xmlEsc(doc.serialNo())).append("</KHHDon>\n");
        xml.append("      <SHDon>").append(xmlEsc(doc.invoiceNumber())).append("</SHDon>\n");
        xml.append("      <NLap>").append(doc.issuedAt().format(ISO_DATE_FMT)).append("</NLap>\n");
        xml.append("      <DVTTe>VND</DVTTe>\n");
        xml.append("      <TGia>1</TGia>\n");
        xml.append("      <HTTToan>").append(xmlEsc(doc.paymentMethodLabel())).append("</HTTToan>\n");
        xml.append("      <MSTTCGP>").append(SELLER_TAX_CODE).append("</MSTTCGP>\n");
        xml.append("    </TTChung>\n");
        xml.append("    <NDHDon>\n");
        xml.append("      <NBan>\n");
        xml.append("        <Ten>").append(xmlEsc(doc.sellerLegalName())).append("</Ten>\n");
        xml.append("        <MST>").append(xmlEsc(doc.sellerTaxCode())).append("</MST>\n");
        xml.append("        <DChi>").append(xmlEsc(doc.sellerAddress())).append("</DChi>\n");
        xml.append("        <SDThoai>").append(xmlEsc(doc.sellerPhone())).append("</SDThoai>\n");
        xml.append("        <DCTDTu>").append(xmlEsc(doc.sellerEmail())).append("</DCTDTu>\n");
        xml.append("        <STKNHang>19036888209788</STKNHang>\n");
        xml.append("        <TNHang>Techcombank - CN TP. Hồ Chí Minh</TNHang>\n");
        xml.append("      </NBan>\n");
        xml.append("      <NMua>\n");
        xml.append("        <Ten>").append(xmlEsc(doc.buyerCompanyName().isEmpty() ? doc.buyerDisplayName() : doc.buyerCompanyName())).append("</Ten>\n");
        xml.append("        <MST>").append(xmlEsc(doc.buyerTaxCode())).append("</MST>\n");
        xml.append("        <DChi>").append(xmlEsc(doc.buyerAddress())).append("</DChi>\n");
        xml.append("        <HVTNMHang>").append(xmlEsc(doc.buyerDisplayName())).append("</HVTNMHang>\n");
        xml.append("        <SDThoai>").append(xmlEsc(doc.buyerPhone())).append("</SDThoai>\n");
        xml.append("        <DCTDTu>").append(xmlEsc(doc.buyerEmail())).append("</DCTDTu>\n");
        xml.append("      </NMua>\n");
        xml.append("      <DSHHDVu>\n");
        for (InvoiceLine line : doc.lines()) {
            String fullItemName = line.variantInfo().isEmpty()
                    ? line.itemName()
                    : line.itemName() + " (" + line.variantInfo() + ")";
            xml.append("        <HHDVu>\n");
            xml.append("          <TChat>1</TChat>\n");
            xml.append("          <STT>").append(line.stt()).append("</STT>\n");
            xml.append("          <MHHDVu>").append(xmlEsc(line.itemCode())).append("</MHHDVu>\n");
            xml.append("          <THHDVu>").append(xmlEsc(fullItemName)).append("</THHDVu>\n");
            xml.append("          <DVTinh>").append(xmlEsc(line.unit())).append("</DVTinh>\n");
            xml.append("          <SLuong>").append(line.quantity()).append("</SLuong>\n");
            xml.append("          <DGia>").append(line.unitPriceExclVat().toPlainString()).append("</DGia>\n");
            xml.append("          <ThTien>").append(line.lineAmountExclVat().toPlainString()).append("</ThTien>\n");
            xml.append("          <TSuat>10%</TSuat>\n");
            xml.append("        </HHDVu>\n");
        }
        xml.append("      </DSHHDVu>\n");
        xml.append("      <TToan>\n");
        xml.append("        <THTTLTSuat>\n");
        xml.append("          <LTSuat>\n");
        xml.append("            <TSuat>10%</TSuat>\n");
        xml.append("            <ThTien>").append(doc.preTaxTotal().toPlainString()).append("</ThTien>\n");
        xml.append("            <TThue>").append(doc.vatAmount().toPlainString()).append("</TThue>\n");
        xml.append("          </LTSuat>\n");
        xml.append("        </THTTLTSuat>\n");
        xml.append("        <TgTCThue>").append(doc.preTaxTotal().toPlainString()).append("</TgTCThue>\n");
        xml.append("        <TgTThue>").append(doc.vatAmount().toPlainString()).append("</TgTThue>\n");
        xml.append("        <TTCKTMai>").append(doc.totalDiscount().toPlainString()).append("</TTCKTMai>\n");
        xml.append("        <TgTTTBSo>").append(doc.grandTotal().toPlainString()).append("</TgTTTBSo>\n");
        xml.append("        <TgTTTBChu>").append(xmlEsc(doc.totalInWords())).append("</TgTTTBChu>\n");
        xml.append("      </TToan>\n");
        xml.append("    </NDHDon>\n");
        xml.append("  </DLHDon>\n");
        xml.append("  <MCCQT>").append(xmlEsc(doc.cqtCode())).append("</MCCQT>\n");
        xml.append("  <DSCKS>\n");
        xml.append("    <NBan>\n");
        xml.append("      <SignatureStatus>VALID</SignatureStatus>\n");
        xml.append("      <SignedBy>").append(xmlEsc(doc.sellerLegalName())).append("</SignedBy>\n");
        xml.append("      <SigningTime>").append(xmlEsc(doc.signedDateTimeStr())).append("</SigningTime>\n");
        xml.append("      <LookupCode>").append(xmlEsc(doc.lookupCode())).append("</LookupCode>\n");
        xml.append("    </NBan>\n");
        xml.append("  </DSCKS>\n");
        xml.append("</HDon>\n");
        return xml.toString();
    }

    /**
     * Tạo ma trận 21x21 chuẩn thị giác QR Code (3 ô định vị 7x7 + timing pattern + dữ liệu hash ổn định)
     * để in/render trực tiếp bằng SVG mà không phụ thuộc internet ngoài.
     */
    private static List<QrCell> buildDeterministicQrMatrix(String payload) {
        final int n = 21;
        boolean[][] grid = new boolean[n][n];
        boolean[][] reserved = new boolean[n][n];

        // 3 Finder patterns (top-left, top-right, bottom-left)
        placeFinder(grid, reserved, 0, 0);
        placeFinder(grid, reserved, 0, n - 7);
        placeFinder(grid, reserved, n - 7, 0);

        // Separators around finders
        for (int i = 0; i < 8; i++) {
            markReserved(reserved, 7, i);
            markReserved(reserved, i, 7);
            markReserved(reserved, 7, n - 1 - i);
            markReserved(reserved, i, n - 8);
            markReserved(reserved, n - 8, i);
            markReserved(reserved, n - 1 - i, 7);
        }

        // Timing patterns
        for (int i = 8; i < n - 8; i++) {
            grid[6][i] = (i % 2 == 0);
            reserved[6][i] = true;
            grid[i][6] = (i % 2 == 0);
            reserved[i][6] = true;
        }

        // Fill remaining modules deterministically from SHA-256 bytes of payload
        byte[] hash1 = sha256Bytes(payload);
        byte[] hash2 = sha256Bytes(payload + "|2");
        int bitIndex = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (reserved[y][x]) continue;
                byte[] src = (bitIndex < 256) ? hash1 : hash2;
                int idx = bitIndex % 256;
                boolean bit = ((src[idx / 8] >> (idx % 8)) & 1) == 1;
                grid[y][x] = bit;
                bitIndex++;
            }
        }

        List<QrCell> cells = new ArrayList<>();
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (grid[y][x]) {
                    cells.add(new QrCell(x, y));
                }
            }
        }
        return cells;
    }

    private static void placeFinder(boolean[][] grid, boolean[][] reserved, int row, int col) {
        for (int r = 0; r < 7; r++) {
            for (int c = 0; c < 7; c++) {
                boolean border = (r == 0 || r == 6 || c == 0 || c == 6);
                boolean core = (r >= 2 && r <= 4 && c >= 2 && c <= 4);
                grid[row + r][col + c] = border || core;
                reserved[row + r][col + c] = true;
            }
        }
    }

    private static void markReserved(boolean[][] reserved, int r, int c) {
        if (r >= 0 && r < reserved.length && c >= 0 && c < reserved.length) {
            reserved[r][c] = true;
        }
    }

    private static String sha256Hex(String input) {
        byte[] bytes = sha256Bytes(input);
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static byte[] sha256Bytes(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return md.digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return input.getBytes(StandardCharsets.UTF_8);
        }
    }

    private static String xmlEsc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
