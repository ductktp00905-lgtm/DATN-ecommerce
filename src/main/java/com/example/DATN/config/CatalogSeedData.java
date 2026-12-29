package com.example.DATN.config;

import java.util.List;

/**
 * Nguồn dữ liệu chuẩn hóa duy nhất cho toàn bộ danh mục (8), sản phẩm mở rộng (16..48)
 * và hệ biến thể màu sắc chân thực chuẩn thiết bị điện máy (Đen, Xám Titan, Bạc Inox, Trắng Sứ, Be Sáng, Nâu Titan).
 */
public final class CatalogSeedData {

    private CatalogSeedData() {}

    public record ProductSeed(
            int sqlId,
            int categoryId,
            String categoryName,
            String name,
            String description,
            long price,
            int stock,
            String imageUrl
    ) {}

    public record VariantSeed(
            Integer legacyProductId,
            String productName,
            String sku,
            String variantName,
            String size,
            String color,
            String colorHex,
            long price,
            int stock,
            String imageUrl,
            boolean isDefault
    ) {
        public static VariantSeed ofId(int productId, String sku, String variantName, String size, String color,
                                       String colorHex, long price, int stock, String imageUrl, boolean isDefault) {
            return new VariantSeed(productId, null, sku, variantName, size, color, colorHex, price, stock, imageUrl, isDefault);
        }

        public static VariantSeed ofName(int sqlProductId, String productName, String sku, String variantName, String size,
                                         String color, String colorHex, long price, int stock, String imageUrl, boolean isDefault) {
            return new VariantSeed(sqlProductId, productName, sku, variantName, size, color, colorHex, price, stock, imageUrl, isDefault);
        }
    }

    public static List<String> categories() {
        return List.of(
                "Tivi & Thiết bị nghe nhìn",
                "Tủ lạnh & Tủ đông",
                "Máy giặt & Máy sấy",
                "Điều hòa & Làm mát",
                "Robot & Thiết bị thông minh",
                "Gia dụng nhà bếp",
                "Lọc khí & Chăm sóc sức khỏe",
                "An ninh & Nhà thông minh",
                "Laptop & Máy tính",
                "Điện thoại & Máy tính bảng",
                "Âm thanh & Tai nghe",
                "Máy chiếu & Giải trí tại gia",
                "Năng lượng & Thiết bị phòng tắm",
                "Thiết bị làm đẹp & Cá nhân"
        );
    }

    public static List<ProductSeed> newProducts() {
        return List.of(
                // SP 16..24 (Đã có từ đợt mở rộng 1, giữ nguyên tên để đồng bộ idempotent)
                new ProductSeed(16, 6, "Gia dụng nhà bếp",
                        "Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS",
                        "Mặt kính Schott Ceran cao cấp nhập khẩu Đức chịu lực chịu nhiệt 1000°C, 2 vùng nấu cảm ứng từ PowerBoost gia nhiệt siêu tốc, 9 mức công suất trượt DirectSelect cùng khóa trẻ em và cảnh báo nhiệt dư an toàn tuyệt đối.",
                        12490000L, 48, "/uploads/products/cooktop-bosch-black.jpg"),
                new ProductSeed(17, 6, "Gia dụng nhà bếp",
                        "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F",
                        "Công nghệ áp suất kép Twin Pressure độc quyền Hàn Quốc tùy chọn nấu áp suất cực cao cho gạo dẻo hoặc không áp suất cho cơm tơi, lòng nồi phủ men X-Wall Black Shine siêu bền cùng 16 chế độ nấu thông minh.",
                        7890000L, 55, "/uploads/products/ricecooker-cuckoo-black.jpg"),
                new ProductSeed(18, 6, "Gia dụng nhà bếp",
                        "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo",
                        "Tích hợp cối xay hạt thép không gỉ 13 cấp độ mịn, áp suất bơm chuẩn Ý 15 Bar chiết xuất lớp crema hoàn hảo, hệ thống đánh bọt sữa LatteCrema tự động pha Espresso, Cappuccino, Latte chỉ với một chạm.",
                        15990000L, 38, "/uploads/products/coffee-delonghi-black.jpg"),
                new ProductSeed(19, 7, "Lọc khí & Chăm sóc sức khỏe",
                        "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09",
                        "Công nghệ Air Multiplier tạo luồng gió mát êm ái không cánh an toàn cho trẻ nhỏ, màng lọc HEPA H13 kết hợp cảm biến xúc tác khử Formaldehyde liên tục, lọc sạch 99.95% bụi siêu mịn 0.1 micron và điều khiển qua app MyDyson.",
                        16490000L, 42, "/uploads/products/fan-dyson-white.jpg"),
                new ProductSeed(20, 7, "Lọc khí & Chăm sóc sức khỏe",
                        "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi",
                        "Hệ thống 10 lõi lọc Smax công suất mạnh mẽ tích hợp màng RO Purifim Mỹ loại bỏ 99.99% vi khuẩn & kim loại nặng, 2 vòi 3 chế độ Nóng - Lạnh - Tinh khiết cùng công nghệ AioTec giám sát chất lượng nước qua điện thoại.",
                        8290000L, 52, "/uploads/products/water-karofi-black.jpg"),
                new ProductSeed(21, 7, "Lọc khí & Chăm sóc sức khỏe",
                        "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter",
                        "Giải pháp 2 trong 1 cho mùa nồm ẩm: Công suất hút ẩm mạnh mẽ 16–20 lít/ngày kết hợp công nghệ Plasmacluster Ion mật độ cao diệt nấm mốc, vi khuẩn và chế độ sấy quần áo nhanh không ám mùi.",
                        6990000L, 46, "/uploads/products/dehumidifier-sharp-white.jpg"),
                new ProductSeed(22, 8, "An ninh & Nhà thông minh",
                        "Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI",
                        "Camera góc siêu rộng 162° độ phân giải 2K sắc nét, nhận diện khuôn mặt AI cục bộ phân biệt người thân và khách lạ, hỗ trợ Apple HomeKit Secure Video, Google Home, đàm thoại 2 chiều và dùng pin hoặc nguồn trực tiếp linh hoạt.",
                        2890000L, 60, "/uploads/products/doorbell-aqara-grey.jpg"),
                new ProductSeed(23, 8, "An ninh & Nhà thông minh",
                        "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi",
                        "Thiết kế tay cầm Push-Pull hiện đại, tích hợp sẵn mô-đun Wi-Fi cấp mã PIN một lần từ xa, cảm biến vân tay bán dẫn FPC siêu nhạy 0.5 giây, tự động chốt khóa an toàn và cảnh báo cạy phá qua ứng dụng Philips EasyKey.",
                        6890000L, 44, "/uploads/products/smartlock-philips-black.jpg"),
                new ProductSeed(24, 1, "Tivi & Thiết bị nghe nhìn",
                        "Smart Tivi LG OLED evo C4 4K 144Hz Gaming",
                        "Tấm nền OLED evo tự phát sáng cho màu đen tuyệt đối và độ sáng tăng cường Brightness Booster, bộ xử lý AI α9 Gen7 4K, tần số quét 144Hz hỗ trợ G-Sync/FreeSync chuẩn Gaming cùng Dolby Vision & Dolby Atmos sống động.",
                        28990000L, 36, "/uploads/products/tv-lg-oled-black.jpg"),

                // SP 25..48 (24 sản phẩm điện máy mới — đủ 4 trang × 12 SP/trang!)
                new ProductSeed(25, 1, "Tivi & Thiết bị nghe nhìn",
                        "Smart Tivi QLED Samsung 4K Q80D 120Hz",
                        "Công nghệ đèn nền Direct Full Array kiểm soát tương phản chính xác, bộ xử lý NQ4 AI Gen2 nâng cấp hình ảnh 4K, tần số quét 120Hz mượt mà kết hợp Dolby Atmos sống động.",
                        19490000L, 32, "/uploads/products/tv-samsung-qled-black.jpg"),
                new ProductSeed(26, 1, "Tivi & Thiết bị nghe nhìn",
                        "Loa Thanh Soundbar JBL Bar 800 Dolby Atmos 5.1.2",
                        "Hệ thống âm thanh vòm không dây 5.1.2 tổng công suất 720W, cặp loa vệ tinh tháo rời chạy pin linh hoạt cùng loa siêu trầm 10 inch tái tạo chất âm rạp phim mạnh mẽ.",
                        15990000L, 28, "/uploads/products/soundbar-jbl-black.jpg"),
                new ProductSeed(27, 2, "Tủ lạnh & Tủ đông",
                        "Tủ Lạnh Samsung Bespoke Multidoor 4 Cánh 648 Lít",
                        "Thiết kế mặt kính Bespoke phẳng tinh tế, ngăn Beverage Center lấy nước tự động bên trong, công nghệ làm lạnh vòm All-around Cooling cùng Digital Inverter bảo hành máy nén 20 năm.",
                        34990000L, 24, "/uploads/products/fridge-samsung-bespoke-black.jpg"),
                new ProductSeed(28, 2, "Tủ lạnh & Tủ đông",
                        "Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1",
                        "Hệ thống làm lạnh quạt kép Dual Fan Cooling làm lạnh độc lập ngăn đông và ngăn mát, ngăn chuyển đổi đa năng Selectable Zone và bộ lọc khử mùi 3 lớp Triple Power.",
                        24890000L, 22, "/uploads/products/fridge-hitachi-black.jpg"),
                new ProductSeed(29, 2, "Tủ lạnh & Tủ đông",
                        "Tủ Lạnh Toshiba Inverter 511 Lít Multi Door GR-RF610WE",
                        "Công nghệ Origin Inverter vận hành siêu êm, hệ thống lọc khí PureBio diệt khuẩn khử mùi hiệu quả cùng ngăn điều chỉnh độ ẩm giữ rau củ tươi ngon nhiều ngày.",
                        16990000L, 26, "/uploads/products/fridge-toshiba-black.jpg"),
                new ProductSeed(30, 2, "Tủ lạnh & Tủ đông",
                        "Tủ Đông Inverter Sanaky 365 Lít 2 Ngăn Đông Mát",
                        "Dàn lạnh đồng nguyên chất làm lạnh sâu nhanh đến -18°C, công nghệ Smart Inverter tiết kiệm điện đến 50%, 2 ngăn đông và mát tách biệt kèm bánh xe di chuyển thuận tiện.",
                        7490000L, 30, "/uploads/products/freezer-sanaky-white.jpg"),
                new ProductSeed(31, 3, "Máy giặt & Máy sấy",
                        "Máy Giặt Samsung Bespoke AI EcoBubble 12 Kg",
                        "Thiết kế phẳng tối giản Bespoke, cảm biến AI Wash tự cân chỉnh nước giặt xả và thời gian giặt, bong bóng siêu mịn EcoBubble đánh bật vết bẩn ở nước lạnh bảo vệ sợi vải.",
                        11490000L, 28, "/uploads/products/washer-samsung-white.jpg"),
                new ProductSeed(32, 3, "Máy giặt & Máy sấy",
                        "Máy Sấy Bơm Nhiệt LG Dual Inverter HeatPump 9 Kg",
                        "Công nghệ sấy bơm nhiệt HeatPump bảo vệ sợi vải không co rút, tiết kiệm điện vượt trội, tích hợp bình ngưng tự động làm sạch và kết nối điều khiển qua ứng dụng LG ThinQ.",
                        14990000L, 24, "/uploads/products/dryer-lg-white.jpg"),
                new ProductSeed(33, 3, "Máy giặt & Máy sấy",
                        "Máy Giặt Panasonic Inverter 10.5 Kg StainMaster+",
                        "Công nghệ giặt nước nóng StainMaster+ diệt khuẩn 99.99% và đánh bay vết dầu mỡ, hệ thống tạo bọt siêu mịn ActiveFoam kết hợp cảm biến 3Di Inverter tiết kiệm điện nước.",
                        10290000L, 26, "/uploads/products/washer-panasonic-silver.jpg"),
                new ProductSeed(34, 3, "Máy giặt & Máy sấy",
                        "Máy Sấy Thông Hơi Electrolux UltimateCare 8.5 Kg",
                        "Công nghệ sấy đảo chiều Reverse Tumbling giảm nhăn quần áo đến 32%, cảm biến thông minh Smart Sensor tự điều chỉnh chu trình sấy chống khô quá mức.",
                        8490000L, 30, "/uploads/products/dryer-electrolux-white.jpg"),
                new ProductSeed(35, 4, "Điều hòa & Làm mát",
                        "Điều Hòa LG DualCool Inverter 2 Chiều UVnano",
                        "Máy nén Dual Inverter làm lạnh nhanh hơn 40% và tiết kiệm điện năng đến 70%, tích hợp đèn UVnano khử khuẩn quạt gió bên trong dàn lạnh và kiểm soát năng lượng qua LG ThinQ.",
                        11890000L, 32, "/uploads/products/ac-lg-white.jpg"),
                new ProductSeed(36, 4, "Điều hòa & Làm mát",
                        "Điều Hòa Casper Inverter EcoCity Tiết Kiệm Điện",
                        "Công nghệ i-Saving tự điều chỉnh nhiệt độ thông minh giúp tiết kiệm điện tối đa, dàn tản nhiệt đồng mạ vàng chống ăn mòn bền bỉ cùng cơ chế tự làm sạch iClean.",
                        6890000L, 40, "/uploads/products/ac-casper-white.jpg"),
                new ProductSeed(37, 4, "Điều hòa & Làm mát",
                        "Điều Hòa Mitsubishi Heavy Inverter 1.5 HP Siêu Êm",
                        "Động cơ DC PAM Inverter chuẩn Nhật vận hành êm ái chỉ 21 dB, công nghệ luồng gió 3D Auto phân bổ hơi lạnh đồng đều cùng bộ lọc khử mùi Solar Filter tái sử dụng dễ dàng.",
                        13490000L, 26, "/uploads/products/ac-mitsubishi-white.jpg"),
                new ProductSeed(38, 4, "Điều hòa & Làm mát",
                        "Quạt Đứng Thông Minh Xiaomi Smart Standing Fan 2 Pro",
                        "Cánh quạt kép 7+5 tạo luồng gió tự nhiên dịu nhẹ, động cơ không chổi than DC siêu êm, tích hợp pin sạc không dây dùng đến 18 giờ và điều khiển giọng nói qua Mi Home.",
                        2190000L, 45, "/uploads/products/fan-xiaomi-white.jpg"),
                new ProductSeed(39, 5, "Robot & Thiết bị thông minh",
                        "Robot Hút Bụi Lau Nhà Ecovacs Deebot X2 Omni",
                        "Thiết kế dáng vuông bo góc tiếp cận sát chân tường, lực hút siêu mạnh 8000Pa, trạm sạc OMNI tự giặt khăn nước nóng 55°C, sấy khí nóng và tự động gom rác rảnh tay.",
                        18990000L, 22, "/uploads/products/robot-ecovacs-black.jpg"),
                new ProductSeed(40, 5, "Robot & Thiết bị thông minh",
                        "Máy Hút Bụi Cầm Tay Không Dây Dyson V15 Detect",
                        "Đầu hút Fluffy Optic chiếu tia laser phát hiện bụi mịn vô hình trên sàn cứng, cảm biến Piezo đo kích thước hạt bụi theo thời gian thực và lực hút 240AW mạnh mẽ.",
                        17490000L, 24, "/uploads/products/vacuum-dyson-silver.jpg"),
                new ProductSeed(41, 6, "Gia dụng nhà bếp",
                        "Máy Rửa Bát Độc Lập Bosch Series 6 14 Bộ SMS6ZCI49E",
                        "Công nghệ sấy hạt khoáng Zeolith độc quyền khô hoàn hảo cả đồ nhựa, động cơ EcoSilence Drive siêu êm 42 dB, 3 giàn rửa linh hoạt VarioFlex và kết nối điều khiển Home Connect.",
                        23990000L, 20, "/uploads/products/dishwasher-bosch-silver.jpg"),
                new ProductSeed(42, 6, "Gia dụng nhà bếp",
                        "Lò Vi Sóng Kiêm Nướng Đối Lưu Sharp 32 Lít Inverter",
                        "Dung tích rộng 32 lít tích hợp vi sóng và nướng đối lưu 2 trong 1, công nghệ Inverter rã đông và gia nhiệt đều giúp món ăn chín mềm bên trong, vàng giòn bên ngoài.",
                        3890000L, 34, "/uploads/products/microwave-sharp-black.jpg"),
                new ProductSeed(43, 6, "Gia dụng nhà bếp",
                        "Lò Nướng Âm Tủ Electrolux 72 Lít SteamBake",
                        "Dung tích lớn 72 lít chuẩn châu Âu, tính năng nướng hơi nước SteamBake giúp bánh nở xốp vỏ giòn, gia nhiệt đối lưu SurroundCook đều nhiệt mọi tầng khay.",
                        12990000L, 22, "/uploads/products/oven-electrolux-black.jpg"),
                new ProductSeed(44, 7, "Lọc khí & Chăm sóc sức khỏe",
                        "Máy Lọc Không Khí LG PuriCare 360 Hit AS60GHWG0",
                        "Thiết kế hút gió 360 độ lọc sạch bụi mịn PM1.0, khí độc và mùi hôi trong không gian đến 60m², cảm biến chất lượng không khí thông minh và chế độ ngủ siêu êm.",
                        5990000L, 32, "/uploads/products/purifier-lg-white.jpg"),
                new ProductSeed(45, 7, "Lọc khí & Chăm sóc sức khỏe",
                        "Máy Lọc Nước RO Để Bàn AO Smith Z7 Nóng Lạnh",
                        "Màng lọc RO-Side Stream bản quyền Mỹ nâng cao tỷ lệ thu hồi nước tinh khiết, thiết kế để bàn nhỏ gọn sang trọng với 2 chế độ nước Nóng - Thường tiện lợi và đèn UV diệt khuẩn.",
                        10490000L, 28, "/uploads/products/water-aosmith-white.jpg"),
                new ProductSeed(46, 7, "Lọc khí & Chăm sóc sức khỏe",
                        "Máy Tăm Nước & Chăm Sóc Răng Miệng Panasonic EW-DJ86",
                        "Công nghệ tia nước siêu âm Ultrasonic làm sạch mảng bám kẽ răng dịu nhẹ, 5 mức áp suất tùy chỉnh, chuẩn chống nước IPX7 và sạc nhanh USB-C trong 1 giờ.",
                        1890000L, 48, "/uploads/products/flosser-panasonic-white.jpg"),
                new ProductSeed(47, 8, "An ninh & Nhà thông minh",
                        "Camera Trong Nhà Xoay 360 Xiaomi Smart Camera C400 2.5K",
                        "Cảm biến 4MP độ phân giải 2.5K sắc nét, xoay ngang 360° quan sát toàn phòng, phát hiện chuyển động con người bằng AI và hỗ trợ đàm thoại 2 chiều rõ nét.",
                        890000L, 55, "/uploads/products/camera-xiaomi-white.jpg"),
                new ProductSeed(48, 8, "An ninh & Nhà thông minh",
                        "Bộ Công Tắc & Cảm Biến Nhà Thông Minh Aqara Hub M3",
                        "Trung tâm điều khiển nhà thông minh hỗ trợ Matter, Thread, Zigbee 3.0 và hồng ngoại IR, lưu trữ kịch bản tự động hóa nội bộ không phụ thuộc đám mây và cấp nguồn PoE/USB-C.",
                        2690000L, 40, "/uploads/products/hub-aqara-black.jpg"),

                // SP 49..72 (24 sản phẩm mới thuộc 6 danh mục mở rộng -> 14 danh mục, 72 sản phẩm, 6 trang chuẩn siêu thị điện máy!)
                // 9. Laptop & Máy tính
                new ProductSeed(49, 9, "Laptop & Máy tính",
                        "MacBook Air M3 13 inch 16GB/256GB Chính Hãng VN/A",
                        "Chip Apple M3 8 nhân CPU & 10 nhân GPU mạnh mẽ, màn hình Liquid Retina 13.6 inch rực rỡ, thiết kế vỏ nhôm nguyên khối siêu mỏng 1.13 cm và thời lượng pin lên đến 18 giờ làm việc liên tục.",
                        26990000L, 35, "/uploads/products/laptop-macbook-m3.jpg"),
                new ProductSeed(50, 9, "Laptop & Máy tính",
                        "Laptop ASUS Zenbook 14 OLED AI Core Ultra 5",
                        "Bộ vi xử lý Intel Core Ultra 5 tích hợp NPU AI tăng tốc tác vụ thông minh, màn hình Lumina OLED 3K 120Hz chuẩn màu điện ảnh 100% DCI-P3, trọng lượng siêu nhẹ chỉ 1.2 kg.",
                        24490000L, 30, "/uploads/products/laptop-asus-zenbook.jpg"),
                new ProductSeed(51, 9, "Laptop & Máy tính",
                        "Laptop Gaming Lenovo Legion Slim 5 RTX 4060 16 inch",
                        "Card đồ họa NVIDIA GeForce RTX 4060 8GB GDDR6 hiệu năng cao, màn hình 16 inch WQXGA 165Hz chuẩn 100% sRGB, hệ thống tản nhiệt Legion ColdFront mát mẻ bền bỉ cho game thủ & đồ họa.",
                        33990000L, 22, "/uploads/products/laptop-lenovo-legion.jpg"),
                new ProductSeed(52, 9, "Laptop & Máy tính",
                        "Màn Hình Đồ Họa 4K UHD 27 inch LG UltraFine Pro USB-C",
                        "Tấm nền IPS 4K UHD (3840x2160) chuẩn 99% sRGB tích hợp cổng USB-C sạc ngược 90W tiện lợi, chân đế công thái học nâng hạ xoay dọc linh hoạt cho lập trình & sáng tạo nội dung.",
                        9490000L, 38, "/uploads/products/monitor-lg-4k.jpg"),

                // 10. Điện thoại & Máy tính bảng
                new ProductSeed(53, 10, "Điện thoại & Máy tính bảng",
                        "iPhone 16 Pro Max Chính Hãng VN/A",
                        "Khung viền Titan cấp hàng không siêu bền, màn hình Super Retina XDR 6.9 inch ProMotion 120Hz, chip A18 Pro đỉnh cao, nút Camera Control chuyên nghiệp và quay phim 4K Dolby Vision 120fps.",
                        31990000L, 45, "/uploads/products/phone-iphone16-promax.jpg"),
                new ProductSeed(54, 10, "Điện thoại & Máy tính bảng",
                        "Samsung Galaxy S25 Ultra 5G AI Chính Hãng",
                        "Trợ lý Galaxy AI thế hệ mới toàn diện, bút S-Pen tích hợp, hệ thống 4 camera mắt thần 200MP zoom quang học ấn tượng, khung viền Titan bền bỉ cùng vi xử lý Snapdragon 8 Elite tối ưu hiệu năng.",
                        29990000L, 40, "/uploads/products/phone-samsung-s25ultra.jpg"),
                new ProductSeed(55, 10, "Điện thoại & Máy tính bảng",
                        "Xiaomi 15 Ultra 5G Camera Leica Chính Hãng",
                        "Cụm ống kính Leica Summilux cảm biến chính 1 inch kết hợp tele tiềm vọng 200MP chuyên nhiếp ảnh di động, màn hình AMOLED LTPO 2K siêu sáng cùng sạc siêu nhanh HyperCharge 90W.",
                        27490000L, 32, "/uploads/products/phone-xiaomi15-ultra.jpg"),
                new ProductSeed(56, 10, "Điện thoại & Máy tính bảng",
                        "iPad Air M2 11 inch Wi-Fi Chính Hãng Apple VN",
                        "Chip Apple M2 mạnh mẽ xử lý mượt đa nhiệm & vẽ đồ họa, màn hình Liquid Retina sắc nét chống chói, hỗ trợ Apple Pencil Pro và Magic Keyboard biến hóa thành chiếc laptop gọn nhẹ.",
                        15990000L, 36, "/uploads/products/tablet-ipad-air.jpg"),

                // 11. Âm thanh & Tai nghe
                new ProductSeed(57, 11, "Âm thanh & Tai nghe",
                        "Tai Nghe Chụp Tai Chống Ồn Cao Cấp AirPods Max USB-C",
                        "Thiết kế vỏ nhôm anodized sang trọng, công nghệ chống ồn chủ động ANC hàng đầu kết hợp chế độ Xuyên Âm tự nhiên, âm thanh không gian Spatial Audio và thời lượng pin 20 giờ liên tục.",
                        12990000L, 28, "/uploads/products/headphone-airpods-max.jpg"),
                new ProductSeed(58, 11, "Âm thanh & Tai nghe",
                        "Tai Nghe AirPods Pro 2 USB-C Chống Ồn Chủ Động",
                        "Chip H2 khử ồn chủ động gấp đôi thế hệ trước, âm thanh thích ứng Adaptive Audio tự điều chỉnh theo môi trường, chuẩn kháng nước IP54 và hộp sạc MagSafe USB-C định vị Precision Finding.",
                        5690000L, 60, "/uploads/products/earbuds-airpods-pro2.jpg"),
                new ProductSeed(59, 11, "Âm thanh & Tai nghe",
                        "Loa Thông Minh Apple HomePod Thế Hệ 2 Âm Thanh Không Gian",
                        "Loa trầm độ lệch cao kết hợp mảng 5 loa tweeter chùm tia tạo âm thanh 360° tràn ngập căn phòng, tự cân chỉnh âm học theo vị trí đặt loa và tích hợp trung tâm điều khiển nhà thông minh Matter.",
                        7490000L, 30, "/uploads/products/speaker-apple-homepod.jpg"),
                new ProductSeed(60, 11, "Âm thanh & Tai nghe",
                        "Loa Bluetooth Di Động Chống Nước JBL Charge 5 Pro",
                        "Chất âm JBL Original Pro Sound bùng nổ với công suất 40W, pin khủng phát nhạc 20 giờ kiêm sạc dự phòng cho điện thoại, chuẩn kháng nước kháng bụi IP67 bền bỉ cho mọi chuyến du lịch.",
                        3490000L, 52, "/uploads/products/speaker-jbl-charge.jpg"),

                // 12. Máy chiếu & Giải trí tại gia
                new ProductSeed(61, 12, "Máy chiếu & Giải trí tại gia",
                        "Máy Chiếu Thông Minh Samsung The Freestyle Gen 2 Full HD",
                        "Thiết kế xoay linh hoạt 180° chiếu lên tường hoặc trần nhà tới 100 inch, tự động căn chỉnh vuông khung hình & lấy nét tức thì, loa 360° sống động cùng hệ điều hành Smart TV Tizen tích hợp.",
                        14990000L, 26, "/uploads/products/projector-samsung-freestyle.jpg"),
                new ProductSeed(62, 12, "Máy chiếu & Giải trí tại gia",
                        "Máy Chiếu Laser 4K Xiaomi Smart Projector Pro 2",
                        "Độ sáng cao 1300 ANSI Lumens rõ nét cả ban ngày, lấy nét tự động ToF siêu nhanh chỉ 2 giây, hỗ trợ HDR10+, âm thanh Dolby Audio & DTS-HD cùng Google TV tích hợp kho phim phong phú.",
                        18990000L, 22, "/uploads/products/projector-xiaomi-4k.jpg"),
                new ProductSeed(63, 12, "Máy chiếu & Giải trí tại gia",
                        "Máy Chơi Game Sony PlayStation 5 Slim Chính Hãng",
                        "Phiên bản Slim gọn nhẹ hơn 30% với ổ cứng SSD siêu tốc 1TB tải game trong tích tắc, hỗ trợ đồ họa Ray Tracing 4K 120Hz cùng tay cầm DualSense phản hồi xúc giác chân thực.",
                        13490000L, 34, "/uploads/products/console-ps5-slim.jpg"),
                new ProductSeed(64, 12, "Máy chiếu & Giải trí tại gia",
                        "Máy Chiếu Mini Di Động Anker Nebula Capsule 3 Laser",
                        "Nhỏ gọn như lon nước ngọt dễ mang đi dã ngoại, nguồn sáng Laser sắc nét Full HD 1080p chiếu tới 120 inch, pin tích hợp xem trọn bộ phim 2.5 giờ và loa Dolby Digital 8W mạnh mẽ.",
                        15490000L, 24, "/uploads/products/projector-anker-capsule.jpg"),

                // 13. Năng lượng & Thiết bị phòng tắm
                new ProductSeed(65, 13, "Năng lượng & Thiết bị phòng tắm",
                        "Máy Nước Nóng Trực Tiếp Panasonic DH-4RP1VW Có Bơm Trợ Lực",
                        "Công suất 4500W làm nóng tức thì chuẩn Nhật, tích hợp bơm trợ lực vận hành siêu êm cho nhà nước yếu, 9 tính năng an toàn ELCB chống giật và vòi sen kháng khuẩn Ag+ 3 chế độ phun.",
                        3890000L, 46, "/uploads/products/waterheater-panasonic.jpg"),
                new ProductSeed(66, 13, "Năng lượng & Thiết bị phòng tắm",
                        "Bình Nóng Lạnh Gián Tiếp Ariston 30 Lít Slim2 Lux Wi-Fi",
                        "Thiết kế ngang siêu mỏng sang trọng chuẩn Ý, thanh đốt đồng nguyên chất bền bỉ, công nghệ ECO EVO ghi nhớ thói quen tiết kiệm 14% điện, điều khiển bật tắt hẹn giờ qua Wi-Fi và hệ thống an toàn TSS.",
                        4290000L, 40, "/uploads/products/waterheater-ariston.jpg"),
                new ProductSeed(67, 13, "Năng lượng & Thiết bị phòng tắm",
                        "Nắp Bồn Cầu Điện Tử Thông Minh Toto Washlet TCF23410AAA",
                        "Vòi rửa nước ấm đa chế độ kèm tính năng tự vệ sinh bằng nước điện phân EWATER+, sưởi ấm bệ ngồi êm ái mùa đông, khử mùi tự động và sấy khô khí ấm chuẩn phòng tắm Nhật Bản.",
                        12990000L, 20, "/uploads/products/bidet-toto-washlet.jpg"),
                new ProductSeed(68, 13, "Năng lượng & Thiết bị phòng tắm",
                        "Đèn Sưởi Nhà Tắm Thông Minh Xiaomi Yeelight Smart Bath Heater Pro",
                        "Tích hợp 8 trong 1: sưởi gốm PTC làm ấm phòng tắm trong 1 phút, quạt hút ẩm khử mùi, đèn LED chiếu sáng 2700K–6500K dịu mắt, điều khiển không dây Bluetooth và kết nối ứng dụng Mi Home.",
                        3690000L, 38, "/uploads/products/bathheater-yeelight.jpg"),

                // 14. Thiết bị làm đẹp & Cá nhân
                new ProductSeed(69, 14, "Thiết bị làm đẹp & Cá nhân",
                        "Máy Sấy Tóc Ion Âm Dyson Supersonic HD15 Chính Hãng",
                        "Động cơ kỹ thuật số Dyson V9 tốc độ 110.000 vòng/phút sấy siêu nhanh không gây hư tổn nhiệt, đầu sấy Flyaway ẩn tóc con mượt mà cùng công nghệ kiểm soát nhiệt thông minh 40 lần/giây.",
                        11990000L, 30, "/uploads/products/hairdryer-dyson-hd15.jpg"),
                new ProductSeed(70, 14, "Thiết bị làm đẹp & Cá nhân",
                        "Bàn Chải Điện Thông Minh Oral-B iO Series 9 AI",
                        "Công nghệ chuyển động từ tính êm ái kết hợp cảm biến lực thông minh bảo vệ nướu, theo dõi làm sạch 3D 16 vùng răng qua ứng dụng AI, màn hình màu tương tác và đế sạc nhanh từ tính 3 giờ.",
                        5490000L, 42, "/uploads/products/toothbrush-oralb-io9.jpg"),
                new ProductSeed(71, 14, "Thiết bị làm đẹp & Cá nhân",
                        "Máy Cạo Râu Điện Philips Series 9000 SkinIQ Chống Nước",
                        "Công nghệ SkinIQ cảm biến mật độ râu 500 lần/giây tự điều chỉnh lực cắt mượt mà, lưỡi dao Dual SteelPrecision 72 cánh tự mài sắc, dùng khô hoặc ướt kèm trạm làm sạch tự động Quick Clean Pod.",
                        6290000L, 36, "/uploads/products/shaver-philips-s9000.jpg"),
                new ProductSeed(72, 14, "Thiết bị làm đẹp & Cá nhân",
                        "Bàn Ủi Hơi Nước Đứng Philips All-in-One 8500 Series",
                        "Thiết kế tích hợp cầu là đa góc nghiêng linh hoạt ủi đứng lẫn ủi phẳng, công suất 2200W ra hơi mạnh 90g/phút diệt 99.9% vi khuẩn và công nghệ OptimalTEMP cam kết không gây cháy mọi loại vải.",
                        4690000L, 34, "/uploads/products/steamer-philips-8500.jpg")
        );
    }

    public static List<VariantSeed> variants() {
        return List.of(
                // ===== SP 1..15 (Giữ nguyên SKU cũ, chuẩn hóa 100% sang tông màu điện tử chân thực) =====
                // SP 1: Samsung Crystal UHD 4K (9 biến thể — Đen Titan, Bạc Titan, Xám Than Chì)
                VariantSeed.ofId(1, "SAM-TV-43", "43 inch - Đen Titan", "43 inch", "Đen Titan", "#1e293b", 8490000L, 20, "/uploads/products/tv-samsung-crystal-43.jpg", false),
                VariantSeed.ofId(1, "SAM-TV-43-SLV", "43 inch - Bạc Titan", "43 inch", "Bạc Titan", "#94a3b8", 8790000L, 14, "/uploads/products/tv-samsung-crystal-43-silver.jpg", false),
                VariantSeed.ofId(1, "SAM-TV-43-GLD", "43 inch - Xám Than Chì", "43 inch", "Xám Than Chì", "#475569", 8890000L, 11, "/uploads/products/tv-samsung-crystal-43-graphite.jpg", false),
                VariantSeed.ofId(1, "SAM-TV-55", "55 inch - Đen Titan", "55 inch", "Đen Titan", "#1e293b", 11990000L, 15, "/uploads/products/tv-samsung-crystal-55.jpg", true),
                VariantSeed.ofId(1, "SAM-TV-55-SLV", "55 inch - Bạc Titan", "55 inch", "Bạc Titan", "#94a3b8", 12390000L, 12, "/uploads/products/tv-samsung-crystal-55-silver.jpg", false),
                VariantSeed.ofId(1, "SAM-TV-55-GLD", "55 inch - Xám Than Chì", "55 inch", "Xám Than Chì", "#475569", 12590000L, 10, "/uploads/products/tv-samsung-crystal-55-graphite.jpg", false),
                VariantSeed.ofId(1, "SAM-TV-65", "65 inch - Đen Titan", "65 inch", "Đen Titan", "#1e293b", 15490000L, 10, "/uploads/products/tv-samsung-crystal-65.jpg", false),
                VariantSeed.ofId(1, "SAM-TV-65-SLV", "65 inch - Bạc Titan", "65 inch", "Bạc Titan", "#94a3b8", 15990000L, 8, "/uploads/products/tv-samsung-crystal-65-silver.jpg", false),
                VariantSeed.ofId(1, "SAM-TV-65-GLD", "65 inch - Xám Than Chì", "65 inch", "Xám Than Chì", "#475569", 16190000L, 7, "/uploads/products/tv-samsung-crystal-65-graphite.jpg", false),

                // SP 2: Sony Bravia X75K (9 biến thể — Đen Carbon, Xám Bạc, Xám Titan)
                VariantSeed.ofId(2, "SNY-TV-50", "50 inch - Đen Carbon", "50 inch", "Đen Carbon", "#111827", 10990000L, 15, "/uploads/products/tv-sony-bravia-50.jpg", false),
                VariantSeed.ofId(2, "SNY-TV-50-SLV", "50 inch - Xám Bạc", "50 inch", "Xám Bạc", "#94a3b8", 11390000L, 10, "/uploads/products/tv-sony-bravia-50-silver.jpg", false),
                VariantSeed.ofId(2, "SNY-TV-50-NVY", "50 inch - Xám Titan", "50 inch", "Xám Titan", "#334155", 11490000L, 9, "/uploads/products/tv-sony-bravia-50-graphite.jpg", false),
                VariantSeed.ofId(2, "SNY-TV-65", "65 inch - Đen Carbon", "65 inch", "Đen Carbon", "#111827", 16890000L, 12, "/uploads/products/tv-sony-bravia-65.jpg", true),
                VariantSeed.ofId(2, "SNY-TV-65-SLV", "65 inch - Xám Bạc", "65 inch", "Xám Bạc", "#94a3b8", 17290000L, 9, "/uploads/products/tv-sony-bravia-65-silver.jpg", false),
                VariantSeed.ofId(2, "SNY-TV-65-NVY", "65 inch - Xám Titan", "65 inch", "Xám Titan", "#334155", 17490000L, 8, "/uploads/products/tv-sony-bravia-65-graphite.jpg", false),
                VariantSeed.ofId(2, "SNY-TV-75", "75 inch - Đen Carbon", "75 inch", "Đen Carbon", "#111827", 24990000L, 8, "/uploads/products/tv-sony-bravia-75.jpg", false),
                VariantSeed.ofId(2, "SNY-TV-75-SLV", "75 inch - Xám Bạc", "75 inch", "Xám Bạc", "#94a3b8", 25490000L, 6, "/uploads/products/tv-sony-bravia-75-silver.jpg", false),
                VariantSeed.ofId(2, "SNY-TV-75-NVY", "75 inch - Xám Titan", "75 inch", "Xám Titan", "#334155", 25690000L, 5, "/uploads/products/tv-sony-bravia-75-graphite.jpg", false),

                // SP 3: Soundbar Samsung (8 biến thể — Đen Huyền Bí, Bạc Titan, Xám Than Chì, Trắng Sứ, Nâu Titan)
                VariantSeed.ofId(3, "SND-SAM-BLK", "Tiêu chuẩn 360W - Đen Huyền Bí", "Tiêu chuẩn 360W", "Đen Huyền Bí", "#0f172a", 4890000L, 20, "/uploads/products/soundbar-samsung.jpg", true),
                VariantSeed.ofId(3, "SND-SAM-SLV", "Tiêu chuẩn 360W - Bạc Titan", "Tiêu chuẩn 360W", "Bạc Titan", "#94a3b8", 5190000L, 10, "/uploads/products/soundbar-samsung-silver.jpg", false),
                VariantSeed.ofId(3, "SND-SAM-GLD", "Tiêu chuẩn 360W - Nâu Titan", "Tiêu chuẩn 360W", "Nâu Titan", "#5c4033", 5290000L, 9, "/uploads/products/soundbar-samsung-bronze.jpg", false),
                VariantSeed.ofId(3, "SND-SAM-NVY", "Tiêu chuẩn 360W - Xám Than Chì", "Tiêu chuẩn 360W", "Xám Than Chì", "#475569", 5190000L, 11, "/uploads/products/soundbar-samsung-graphite.jpg", false),
                VariantSeed.ofId(3, "SND-SAM-WHT", "Tiêu chuẩn 360W - Trắng Sứ", "Tiêu chuẩn 360W", "Trắng Sứ", "#f8fafc", 5190000L, 12, "/uploads/products/soundbar-samsung-white.jpg", false),
                VariantSeed.ofId(3, "SND-SAM-PRO-BLK", "Kèm Loa Vệ Tinh - Đen Huyền Bí", "Kèm Loa Vệ Tinh", "Đen Huyền Bí", "#0f172a", 6990000L, 12, "/uploads/products/soundbar-samsung.jpg", false),
                VariantSeed.ofId(3, "SND-SAM-PRO-SLV", "Kèm Loa Vệ Tinh - Bạc Titan", "Kèm Loa Vệ Tinh", "Bạc Titan", "#94a3b8", 7290000L, 8, "/uploads/products/soundbar-samsung-silver.jpg", false),
                VariantSeed.ofId(3, "SND-SAM-PRO-GLD", "Kèm Loa Vệ Tinh - Xám Than Chì", "Kèm Loa Vệ Tinh", "Xám Than Chì", "#475569", 7290000L, 7, "/uploads/products/soundbar-samsung-graphite.jpg", false),

                // SP 4: Tủ Lạnh LG Side By Side (8 biến thể — Bạc Thép, Đen Gương, Xám Than Chì, Be Sáng, Nâu Titan)
                VariantSeed.ofId(4, "FR-LG-SLV", "519 Lít - Bạc Thép", "519 Lít", "Bạc Thép", "#94a3b8", 13990000L, 15, "/uploads/products/fridge-lg-sidebyside.jpg", true),
                VariantSeed.ofId(4, "FR-LG-BLK", "519 Lít - Đen Gương", "519 Lít", "Đen Gương", "#18181b", 14990000L, 10, "/uploads/products/fridge-lg-sidebyside-black.jpg", false),
                VariantSeed.ofId(4, "FR-LG-NVY", "519 Lít - Xám Than Chì", "519 Lít", "Xám Than Chì", "#475569", 14790000L, 9, "/uploads/products/fridge-lg-sidebyside-graphite.jpg", false),
                VariantSeed.ofId(4, "FR-LG-BEI", "519 Lít - Be Sáng Matte", "519 Lít", "Be Sáng Matte", "#d6cfc4", 15190000L, 10, "/uploads/products/fridge-lg-sidebyside-beige.jpg", false),
                VariantSeed.ofId(4, "FR-LG-GLD", "519 Lít - Nâu Titan", "519 Lít", "Nâu Titan", "#5c4033", 15290000L, 8, "/uploads/products/fridge-lg-sidebyside-bronze.jpg", false),
                VariantSeed.ofId(4, "FR-LG-635-SLV", "635 Lít - Bạc Thép", "635 Lít", "Bạc Thép", "#94a3b8", 17990000L, 9, "/uploads/products/fridge-lg-sidebyside.jpg", false),
                VariantSeed.ofId(4, "FR-LG-635-BLK", "635 Lít - Đen Gương", "635 Lít", "Đen Gương", "#18181b", 18990000L, 7, "/uploads/products/fridge-lg-sidebyside-black.jpg", false),
                VariantSeed.ofId(4, "FR-LG-635-NVY", "635 Lít - Xám Than Chì", "635 Lít", "Xám Than Chì", "#475569", 18790000L, 6, "/uploads/products/fridge-lg-sidebyside-graphite.jpg", false),

                // SP 5: Tủ Lạnh Panasonic Inverter (8 biến thể — Ánh Kim Bạc, Đen Ánh Kim, Xám Khói, Kem Sữa, Nâu Ánh Kim)
                VariantSeed.ofId(5, "FR-PAN-SLV", "322 Lít - Ánh Kim Bạc", "322 Lít", "Ánh Kim Bạc", "#cbd5e1", 9790000L, 12, "/uploads/products/fridge-panasonic.jpg", true),
                VariantSeed.ofId(5, "FR-PAN-BLK", "322 Lít - Đen Ánh Kim", "322 Lít", "Đen Ánh Kim", "#0f172a", 10290000L, 8, "/uploads/products/fridge-panasonic-black.jpg", false),
                VariantSeed.ofId(5, "FR-PAN-EMR", "322 Lít - Xám Khói", "322 Lít", "Xám Khói", "#475569", 10190000L, 9, "/uploads/products/fridge-panasonic-graphite.jpg", false),
                VariantSeed.ofId(5, "FR-PAN-GLD", "322 Lít - Nâu Ánh Kim", "322 Lít", "Nâu Ánh Kim", "#5c4033", 10490000L, 8, "/uploads/products/fridge-panasonic-bronze.jpg", false),
                VariantSeed.ofId(5, "FR-PAN-BEI", "322 Lít - Kem Sữa Matte", "322 Lít", "Kem Sữa Matte", "#e7e0d6", 10390000L, 10, "/uploads/products/fridge-panasonic-beige.jpg", false),
                VariantSeed.ofId(5, "FR-PAN-410-SLV", "410 Lít - Ánh Kim Bạc", "410 Lít", "Ánh Kim Bạc", "#cbd5e1", 12490000L, 10, "/uploads/products/fridge-panasonic.jpg", false),
                VariantSeed.ofId(5, "FR-PAN-410-BLK", "410 Lít - Đen Ánh Kim", "410 Lít", "Đen Ánh Kim", "#0f172a", 12990000L, 7, "/uploads/products/fridge-panasonic-black.jpg", false),
                VariantSeed.ofId(5, "FR-PAN-410-EMR", "410 Lít - Xám Khói", "410 Lít", "Xám Khói", "#475569", 12890000L, 6, "/uploads/products/fridge-panasonic-graphite.jpg", false),

                // SP 6: Máy Giặt LG AI DD (9 biến thể — Trắng Sứ, Xám Khói, Đen Gương, Be Sáng, Bạc Inox)
                VariantSeed.ofId(6, "WM-LG-9W", "9.0 Kg - Trắng Sứ", "9.0 Kg", "Trắng Sứ", "#ffffff", 8690000L, 12, "/uploads/products/washing-machine-lg.jpg", true),
                VariantSeed.ofId(6, "WM-LG-9G", "9.0 Kg - Xám Khói", "9.0 Kg", "Xám Khói", "#475569", 8990000L, 10, "/uploads/products/washing-machine-lg-grey.jpg", false),
                VariantSeed.ofId(6, "WM-LG-9NVY", "9.0 Kg - Đen Gương", "9.0 Kg", "Đen Gương", "#18181b", 9290000L, 9, "/uploads/products/washing-machine-lg-black.jpg", false),
                VariantSeed.ofId(6, "WM-LG-9BEI", "9.0 Kg - Be Sáng", "9.0 Kg", "Be Sáng", "#d6cfc4", 9190000L, 8, "/uploads/products/washing-machine-lg-beige.jpg", false),
                VariantSeed.ofId(6, "WM-LG-9SLV", "9.0 Kg - Bạc Inox", "9.0 Kg", "Bạc Inox", "#94a3b8", 9090000L, 11, "/uploads/products/washing-machine-lg-silver.jpg", false),
                VariantSeed.ofId(6, "WM-LG-10W", "10.5 Kg - Trắng Sứ", "10.5 Kg", "Trắng Sứ", "#ffffff", 10490000L, 11, "/uploads/products/washing-machine-lg.jpg", false),
                VariantSeed.ofId(6, "WM-LG-10G", "10.5 Kg - Xám Khói", "10.5 Kg", "Xám Khói", "#475569", 10990000L, 8, "/uploads/products/washing-machine-lg-10kg-grey.jpg", false),
                VariantSeed.ofId(6, "WM-LG-12W", "12.0 Kg - Trắng Sứ", "12.0 Kg", "Trắng Sứ", "#ffffff", 12990000L, 9, "/uploads/products/washing-machine-lg.jpg", false),
                VariantSeed.ofId(6, "WM-LG-12G", "12.0 Kg - Xám Khói", "12.0 Kg", "Xám Khói", "#475569", 13490000L, 6, "/uploads/products/washing-machine-lg-10kg-grey.jpg", false),

                // SP 7: Máy Giặt Sấy Electrolux (8 biến thể — Trắng Tinh Khôi, Xám Titan, Đen Nhám, Bạc Inox, Be Sáng)
                VariantSeed.ofId(7, "WM-ELX-W", "Giặt 10kg/Sấy 7kg - Trắng", "Giặt 10kg/Sấy 7kg", "Trắng Tinh Khôi", "#ffffff", 14290000L, 10, "/uploads/products/washing-machine-electrolux-white.jpg", true),
                VariantSeed.ofId(7, "WM-ELX-G", "Giặt 10kg/Sấy 7kg - Xám Titan", "Giặt 10kg/Sấy 7kg", "Xám Titan", "#334155", 15190000L, 8, "/uploads/products/washing-machine-electrolux.jpg", false),
                VariantSeed.ofId(7, "WM-ELX-NVY", "Giặt 10kg/Sấy 7kg - Đen Nhám", "Giặt 10kg/Sấy 7kg", "Đen Nhám", "#18181b", 15490000L, 7, "/uploads/products/washing-machine-electrolux-black.jpg", false),
                VariantSeed.ofId(7, "WM-ELX-GLD", "Giặt 10kg/Sấy 7kg - Bạc Inox", "Giặt 10kg/Sấy 7kg", "Bạc Inox", "#94a3b8", 14990000L, 6, "/uploads/products/washing-machine-electrolux-silver.jpg", false),
                VariantSeed.ofId(7, "WM-ELX-MNT", "Giặt 10kg/Sấy 7kg - Be Sáng", "Giặt 10kg/Sấy 7kg", "Be Sáng", "#d6cfc4", 15290000L, 9, "/uploads/products/washing-machine-electrolux-beige.jpg", false),
                VariantSeed.ofId(7, "WM-ELX-11W", "Giặt 11kg/Sấy 7kg - Trắng", "Giặt 11kg/Sấy 7kg", "Trắng Tinh Khôi", "#ffffff", 16490000L, 8, "/uploads/products/washing-machine-electrolux-white.jpg", false),
                VariantSeed.ofId(7, "WM-ELX-11G", "Giặt 11kg/Sấy 7kg - Xám Titan", "Giặt 11kg/Sấy 7kg", "Xám Titan", "#334155", 17290000L, 6, "/uploads/products/washing-machine-electrolux.jpg", false),
                VariantSeed.ofId(7, "WM-ELX-11NVY", "Giặt 11kg/Sấy 7kg - Đen Nhám", "Giặt 11kg/Sấy 7kg", "Đen Nhám", "#18181b", 17590000L, 5, "/uploads/products/washing-machine-electrolux-black.jpg", false),

                // SP 8: Điều Hòa Daikin Inverter (9 biến thể — Trắng Ngọc, Bạc Titan, Xám Khói, Be Sáng)
                VariantSeed.ofId(8, "AC-DKN-10", "1.0 HP (9000 BTU) - Trắng Ngọc", "1.0 HP (9000 BTU)", "Trắng Ngọc", "#f8fafc", 9290000L, 18, "/uploads/products/ac-daikin-inverter.jpg", true),
                VariantSeed.ofId(8, "AC-DKN-10-PRO", "1.0 HP - Kèm Lắp Đặt + Ống Đồng", "1.0 HP (9000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e2e8f0", 10190000L, 15, "/uploads/products/ac-daikin-inverter.jpg", false),
                VariantSeed.ofId(8, "AC-DKN-10-SLV", "1.0 HP - Bạc Titan", "1.0 HP (9000 BTU)", "Bạc Titan", "#94a3b8", 9690000L, 12, "/uploads/products/ac-daikin-silver.jpg", false),
                VariantSeed.ofId(8, "AC-DKN-10-GLD", "1.0 HP - Xám Khói", "1.0 HP (9000 BTU)", "Xám Khói", "#475569", 9790000L, 10, "/uploads/products/ac-daikin-graphite.jpg", false),
                VariantSeed.ofId(8, "AC-DKN-10-MNT", "1.0 HP - Be Sáng", "1.0 HP (9000 BTU)", "Be Sáng", "#e7e0d6", 9690000L, 11, "/uploads/products/ac-daikin-beige.jpg", false),
                VariantSeed.ofId(8, "AC-DKN-15", "1.5 HP (12000 BTU) - Trắng Ngọc", "1.5 HP (12000 BTU)", "Trắng Ngọc", "#f8fafc", 11490000L, 14, "/uploads/products/ac-daikin-inverter-15.jpg", false),
                VariantSeed.ofId(8, "AC-DKN-15-PRO", "1.5 HP - Kèm Lắp Đặt + Ống Đồng", "1.5 HP (12000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e2e8f0", 12390000L, 12, "/uploads/products/ac-daikin-inverter-15.jpg", false),
                VariantSeed.ofId(8, "AC-DKN-20", "2.0 HP (18000 BTU) - Trắng Ngọc", "2.0 HP (18000 BTU)", "Trắng Ngọc", "#f8fafc", 17990000L, 8, "/uploads/products/ac-daikin-inverter-20.jpg", false),
                VariantSeed.ofId(8, "AC-DKN-20-PRO", "2.0 HP - Kèm Lắp Đặt + Ống Đồng", "2.0 HP (18000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e2e8f0", 18990000L, 7, "/uploads/products/ac-daikin-inverter-20.jpg", false),

                // SP 9: Điều Hòa Panasonic Nanoe-X (8 biến thể — Trắng Sứ, Bạc Ánh Kim, Xám Titan, Kem Sữa)
                VariantSeed.ofId(9, "AC-PAN-10", "1.0 HP (9000 BTU) - Trắng Sứ", "1.0 HP (9000 BTU)", "Trắng Sứ", "#ffffff", 10490000L, 18, "/uploads/products/ac-panasonic-nanoe.jpg", true),
                VariantSeed.ofId(9, "AC-PAN-10-PRO", "1.0 HP - Kèm Gói Vật Tư Lắp Đặt", "1.0 HP (9000 BTU)", "Trắng Sứ (Gói Lắp Đặt)", "#e2e8f0", 11390000L, 14, "/uploads/products/ac-panasonic-nanoe.jpg", false),
                VariantSeed.ofId(9, "AC-PAN-10-SLV", "1.0 HP - Bạc Ánh Kim", "1.0 HP (9000 BTU)", "Bạc Ánh Kim", "#94a3b8", 10890000L, 11, "/uploads/products/ac-panasonic-silver.jpg", false),
                VariantSeed.ofId(9, "AC-PAN-10-GLD", "1.0 HP - Xám Titan", "1.0 HP (9000 BTU)", "Xám Titan", "#475569", 10990000L, 9, "/uploads/products/ac-panasonic-graphite.jpg", false),
                VariantSeed.ofId(9, "AC-PAN-10-NVY", "1.0 HP - Kem Sữa", "1.0 HP (9000 BTU)", "Kem Sữa", "#e7e0d6", 10890000L, 10, "/uploads/products/ac-panasonic-beige.jpg", false),
                VariantSeed.ofId(9, "AC-PAN-15", "1.5 HP (12000 BTU) - Trắng Sứ", "1.5 HP (12000 BTU)", "Trắng Sứ", "#ffffff", 12890000L, 12, "/uploads/products/ac-panasonic-nanoe-15.jpg", false),
                VariantSeed.ofId(9, "AC-PAN-15-PRO", "1.5 HP - Kèm Gói Vật Tư Lắp Đặt", "1.5 HP (12000 BTU)", "Trắng Sứ (Gói Lắp Đặt)", "#e2e8f0", 13790000L, 10, "/uploads/products/ac-panasonic-nanoe-15.jpg", false),
                VariantSeed.ofId(9, "AC-PAN-15-SLV", "1.5 HP - Bạc Ánh Kim", "1.5 HP (12000 BTU)", "Bạc Ánh Kim", "#94a3b8", 13290000L, 8, "/uploads/products/ac-panasonic-silver.jpg", false),

                // SP 10: Robot Dreame L10s Ultra (8 biến thể — Trắng Ceramic, Đen Mờ, Xám Titan, Bạc Bạch Kim, Kem Sữa)
                VariantSeed.ofId(10, "RB-DRM-WHT", "Tiêu Chuẩn - Trắng Ceramic", "Tiêu Chuẩn", "Trắng Ceramic", "#ffffff", 12990000L, 14, "/uploads/products/robot-dreame-l10s.jpg", true),
                VariantSeed.ofId(10, "RB-DRM-BLK", "Tiêu Chuẩn - Đen Mờ", "Tiêu Chuẩn", "Đen Mờ", "#1e293b", 13490000L, 8, "/uploads/products/robot-dreame-l10s-black.jpg", false),
                VariantSeed.ofId(10, "RB-DRM-GLD", "Tiêu Chuẩn - Kem Sữa", "Tiêu Chuẩn", "Kem Sữa", "#d6cfc4", 13390000L, 9, "/uploads/products/robot-dreame-l10s-beige.jpg", false),
                VariantSeed.ofId(10, "RB-DRM-NVY", "Tiêu Chuẩn - Xám Titan", "Tiêu Chuẩn", "Xám Titan", "#475569", 13590000L, 10, "/uploads/products/robot-dreame-l10s-graphite.jpg", false),
                VariantSeed.ofId(10, "RB-DRM-SLV", "Tiêu Chuẩn - Bạc Bạch Kim", "Tiêu Chuẩn", "Bạc Bạch Kim", "#94a3b8", 13390000L, 11, "/uploads/products/robot-dreame-l10s-silver.jpg", false),
                VariantSeed.ofId(10, "RB-DRM-PRO-WHT", "Full Phụ Kiện 1 Năm - Trắng Ceramic", "Full Phụ Kiện 1 Năm", "Trắng Ceramic", "#ffffff", 13990000L, 10, "/uploads/products/robot-dreame-l10s.jpg", false),
                VariantSeed.ofId(10, "RB-DRM-PRO-BLK", "Full Phụ Kiện 1 Năm - Đen Mờ", "Full Phụ Kiện 1 Năm", "Đen Mờ", "#1e293b", 14490000L, 9, "/uploads/products/robot-dreame-l10s-black.jpg", false),
                VariantSeed.ofId(10, "RB-DRM-PRO-GLD", "Full Phụ Kiện 1 Năm - Xám Titan", "Full Phụ Kiện 1 Năm", "Xám Titan", "#475569", 14590000L, 7, "/uploads/products/robot-dreame-l10s-graphite.jpg", false),

                // SP 11: Robot Roborock Q Revo (8 biến thể — Trắng Tinh Khôi, Đen Carbon, Xám Khói, Bạc Bạch Kim, Kem Sữa)
                VariantSeed.ofId(11, "RB-ROB-WHT", "Trạm Đa Năng - Trắng Tinh Khôi", "Trạm Đa Năng", "Trắng Tinh Khôi", "#ffffff", 13590000L, 12, "/uploads/products/robot-roborock-qrevo.jpg", true),
                VariantSeed.ofId(11, "RB-ROB-BLK", "Trạm Đa Năng - Đen Carbon", "Trạm Đa Năng", "Đen Carbon", "#111827", 13990000L, 8, "/uploads/products/robot-roborock-qrevo-black.jpg", false),
                VariantSeed.ofId(11, "RB-ROB-GLD", "Trạm Đa Năng - Xám Khói", "Trạm Đa Năng", "Xám Khói", "#475569", 13890000L, 8, "/uploads/products/robot-roborock-qrevo-graphite.jpg", false),
                VariantSeed.ofId(11, "RB-ROB-SLV", "Trạm Đa Năng - Bạc Bạch Kim", "Trạm Đa Năng", "Bạc Bạch Kim", "#94a3b8", 13890000L, 10, "/uploads/products/robot-roborock-qrevo-silver.jpg", false),
                VariantSeed.ofId(11, "RB-ROB-ROS", "Trạm Đa Năng - Kem Sữa", "Trạm Đa Năng", "Kem Sữa", "#d6cfc4", 13990000L, 9, "/uploads/products/robot-roborock-qrevo-beige.jpg", false),
                VariantSeed.ofId(11, "RB-ROB-PRO-WHT", "Kèm Combo Phụ Kiện - Trắng", "Kèm Combo Phụ Kiện", "Trắng Tinh Khôi", "#ffffff", 14490000L, 10, "/uploads/products/robot-roborock-qrevo.jpg", false),
                VariantSeed.ofId(11, "RB-ROB-PRO-BLK", "Kèm Combo Phụ Kiện - Đen Carbon", "Kèm Combo Phụ Kiện", "Đen Carbon", "#111827", 14890000L, 7, "/uploads/products/robot-roborock-qrevo-black.jpg", false),
                VariantSeed.ofId(11, "RB-ROB-PRO-ROS", "Kèm Combo Phụ Kiện - Xám Khói", "Kèm Combo Phụ Kiện", "Xám Khói", "#475569", 14790000L, 6, "/uploads/products/robot-roborock-qrevo-graphite.jpg", false),

                // SP 12: Máy Lọc Khí Xiaomi 4 (8 biến thể — Trắng Tinh Khôi, Xám Titan, Đen Nhám, Bạc Inox, Be Sáng)
                VariantSeed.ofId(12, "AP-MI-CMP", "Bản Compact (16-27m²) - Trắng", "Compact (16-27m²)", "Trắng Tinh Khôi", "#ffffff", 1890000L, 15, "/uploads/products/airpurifier-xiaomi-compact.jpg", false),
                VariantSeed.ofId(12, "AP-MI-CMP-SET", "Compact + Lõi HEPA - Trắng", "Compact + Lõi HEPA", "Trắng Tinh Khôi", "#f1f5f9", 2390000L, 12, "/uploads/products/airpurifier-xiaomi-compact.jpg", false),
                VariantSeed.ofId(12, "AP-MI-PRO", "Bản Pro (35-60m²) - Trắng Tinh Khôi", "Pro (35-60m²)", "Trắng Tinh Khôi", "#ffffff", 3990000L, 20, "/uploads/products/airpurifier-xiaomi-pro4.jpg", true),
                VariantSeed.ofId(12, "AP-MI-PRO-GRY", "Bản Pro (35-60m²) - Xám Titan", "Pro (35-60m²)", "Xám Titan", "#475569", 4190000L, 14, "/uploads/products/airpurifier-xiaomi-grey.jpg", false),
                VariantSeed.ofId(12, "AP-MI-PRO-MNT", "Bản Pro (35-60m²) - Đen Nhám", "Pro (35-60m²)", "Đen Nhám", "#18181b", 4290000L, 12, "/uploads/products/airpurifier-xiaomi-black.jpg", false),
                VariantSeed.ofId(12, "AP-MI-PRO-BEI", "Bản Pro (35-60m²) - Be Sáng", "Pro (35-60m²)", "Be Sáng", "#d6cfc4", 4190000L, 11, "/uploads/products/airpurifier-xiaomi-beige.jpg", false),
                VariantSeed.ofId(12, "AP-MI-PRO-PNK", "Bản Pro (35-60m²) - Bạc Inox", "Pro (35-60m²)", "Bạc Inox", "#94a3b8", 4190000L, 10, "/uploads/products/airpurifier-xiaomi-silver.jpg", false),
                VariantSeed.ofId(12, "AP-MI-PRO-SET", "Bản Pro + Lõi HEPA - Trắng", "Pro + Lõi HEPA", "Trắng Tinh Khôi", "#f1f5f9", 4690000L, 14, "/uploads/products/airpurifier-xiaomi-pro4.jpg", false),

                // SP 13: Nồi Chiên Không Dầu Philips (8 biến thể — Đen Viền Đồng, Đen Viền Bạc, Trắng Sứ, Xám Than Chì, Kem Sữa, Nâu Titan)
                VariantSeed.ofId(13, "AF-PHI-62", "6.2 Lít - Đen Viền Bạc", "6.2 Lít", "Đen Viền Bạc", "#94a3b8", 2790000L, 10, "/uploads/products/airfryer-philips-silver.jpg", false),
                VariantSeed.ofId(13, "AF-PHI-62-COP", "6.2 Lít - Đen Viền Đồng", "6.2 Lít", "Đen Viền Đồng", "#5c4033", 2990000L, 12, "/uploads/products/airfryer-philips.jpg", false),
                VariantSeed.ofId(13, "AF-PHI-72", "7.2 Lít - Đen Viền Đồng", "7.2 Lít", "Đen Viền Đồng", "#5c4033", 3490000L, 15, "/uploads/products/airfryer-philips.jpg", true),
                VariantSeed.ofId(13, "AF-PHI-72-SLV", "7.2 Lít - Đen Viền Bạc", "7.2 Lít", "Đen Viền Bạc", "#94a3b8", 3390000L, 11, "/uploads/products/airfryer-philips-silver.jpg", false),
                VariantSeed.ofId(13, "AF-PHI-72-WHT", "7.2 Lít - Trắng Sứ", "7.2 Lít", "Trắng Sứ", "#f8fafc", 3590000L, 12, "/uploads/products/airfryer-philips-white.jpg", false),
                VariantSeed.ofId(13, "AF-PHI-72-RED", "7.2 Lít - Xám Than Chì", "7.2 Lít", "Xám Than Chì", "#3f3f46", 3590000L, 10, "/uploads/products/airfryer-philips-graphite.jpg", false),
                VariantSeed.ofId(13, "AF-PHI-72-MNT", "7.2 Lít - Kem Sữa", "7.2 Lít", "Kem Sữa", "#d6cfc4", 3590000L, 9, "/uploads/products/airfryer-philips-beige.jpg", false),
                VariantSeed.ofId(13, "AF-PHI-72-NVY", "7.2 Lít - Nâu Titan", "7.2 Lít", "Nâu Titan", "#574336", 3650000L, 11, "/uploads/products/airfryer-philips-bronze.jpg", false),

                // SP 14: Khóa Cửa Kaadas K20-F (8 biến thể — Đen Nhám Titan, Đồng Đỏ Cổ Điển, Nâu Đồng Xước, Bạc Titan, Xám Than Chì)
                VariantSeed.ofId(14, "LK-KAA-BLK", "Tiêu Chuẩn - Đen Nhám Titan", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Đen Nhám Titan", "#1e1e1e", 7890000L, 10, "/uploads/products/smartlock-kaadas.jpg", true),
                VariantSeed.ofId(14, "LK-KAA-COP", "Tiêu Chuẩn - Đồng Đỏ Cổ Điển", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Đồng Đỏ Cổ Điển", "#6b4f3a", 8290000L, 8, "/uploads/products/smartlock-kaadas-copper.jpg", false),
                VariantSeed.ofId(14, "LK-KAA-GLD", "Tiêu Chuẩn - Nâu Đồng Xước", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Nâu Đồng Xước", "#5c4033", 8390000L, 9, "/uploads/products/smartlock-kaadas-bronze.jpg", false),
                VariantSeed.ofId(14, "LK-KAA-SLV", "Tiêu Chuẩn - Bạc Titan", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Bạc Titan", "#94a3b8", 8090000L, 10, "/uploads/products/smartlock-kaadas-silver.jpg", false),
                VariantSeed.ofId(14, "LK-KAA-NVY", "Tiêu Chuẩn - Xám Than Chì", "Tiêu Chuẩn (Cửa Gỗ/Thép)", "Xám Than Chì", "#475569", 8190000L, 7, "/uploads/products/smartlock-kaadas-graphite.jpg", false),
                VariantSeed.ofId(14, "LK-KAA-WIFI-BLK", "Kèm Wi-Fi + Lắp Đặt - Đen Nhám", "Kèm Wi-Fi + Lắp Đặt", "Đen Nhám Titan", "#1e1e1e", 8690000L, 9, "/uploads/products/smartlock-kaadas.jpg", false),
                VariantSeed.ofId(14, "LK-KAA-WIFI-COP", "Kèm Wi-Fi + Lắp Đặt - Đồng Cổ Điển", "Kèm Wi-Fi + Lắp Đặt", "Đồng Đỏ Cổ Điển", "#6b4f3a", 9090000L, 7, "/uploads/products/smartlock-kaadas-copper.jpg", false),
                VariantSeed.ofId(14, "LK-KAA-WIFI-GLD", "Kèm Wi-Fi + Lắp Đặt - Xám Than Chì", "Kèm Wi-Fi + Lắp Đặt", "Xám Than Chì", "#475569", 8990000L, 6, "/uploads/products/smartlock-kaadas-graphite.jpg", false),

                // SP 15: Camera Ezviz C8W (7 biến thể — Trắng Sứ, Đen Obsidian, Xám Titan, Bạc Bạch Kim)
                VariantSeed.ofId(15, "CAM-EZV-0", "Chỉ Camera - Trắng Sứ", "Chỉ Camera", "Trắng Sứ", "#ffffff", 1190000L, 18, "/uploads/products/camera-ezviz-c8w.jpg", false),
                VariantSeed.ofId(15, "CAM-EZV-32", "Kèm Thẻ 32GB - Trắng Sứ", "Kèm Thẻ 32GB", "Trắng Sứ", "#ffffff", 1390000L, 15, "/uploads/products/camera-ezviz-c8w.jpg", true),
                VariantSeed.ofId(15, "CAM-EZV-32-BLK", "Kèm Thẻ 32GB - Đen Obsidian", "Kèm Thẻ 32GB", "Đen Obsidian", "#18181b", 1450000L, 14, "/uploads/products/camera-ezviz-black.jpg", false),
                VariantSeed.ofId(15, "CAM-EZV-32-GRY", "Kèm Thẻ 32GB - Xám Titan", "Kèm Thẻ 32GB", "Xám Titan", "#475569", 1450000L, 12, "/uploads/products/camera-ezviz-grey.jpg", false),
                VariantSeed.ofId(15, "CAM-EZV-32-SLV", "Kèm Thẻ 32GB - Bạc Bạch Kim", "Kèm Thẻ 32GB", "Bạc Bạch Kim", "#cbd5e1", 1490000L, 10, "/uploads/products/camera-ezviz-silver.jpg", false),
                VariantSeed.ofId(15, "CAM-EZV-64", "Kèm Thẻ 64GB - Trắng Sứ", "Kèm Thẻ 64GB", "Trắng Sứ", "#ffffff", 1590000L, 15, "/uploads/products/camera-ezviz-c8w-64gb.jpg", false),
                VariantSeed.ofId(15, "CAM-EZV-128", "Kèm Thẻ 128GB - Trắng Sứ", "Kèm Thẻ 128GB", "Trắng Sứ", "#ffffff", 1850000L, 10, "/uploads/products/camera-ezviz-c8w-128gb.jpg", false),

                // ===== SP 16..24 (Chuẩn hóa sang màu điện máy chân thực) =====
                VariantSeed.ofName(16, "Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-BLK", "Tiêu Chuẩn - Đen Kính Schott", "Tiêu Chuẩn", "Đen Kính Schott", "#0f172a", 12490000L, 14, "/uploads/products/cooktop-bosch-black.jpg", true),
                VariantSeed.ofName(16, "Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-GRY", "Tiêu Chuẩn - Xám Khói Titan", "Tiêu Chuẩn", "Xám Khói Titan", "#475569", 12890000L, 10, "/uploads/products/cooktop-bosch-grey.jpg", false),
                VariantSeed.ofName(16, "Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-SLV", "Tiêu Chuẩn - Viền Inox Bạc", "Tiêu Chuẩn", "Viền Inox Bạc", "#cbd5e1", 12990000L, 12, "/uploads/products/cooktop-bosch-silver.jpg", false),
                VariantSeed.ofName(16, "Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-GLD", "Tiêu Chuẩn - Viền Nâu Titan", "Tiêu Chuẩn", "Viền Nâu Titan", "#5c4033", 13290000L, 8, "/uploads/products/cooktop-bosch-bronze.jpg", false),
                VariantSeed.ofName(16, "Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-SET-BLK", "Kèm Bộ Nồi Inox - Đen Kính Schott", "Kèm Bộ Nồi Inox", "Đen Kính Schott", "#0f172a", 14290000L, 9, "/uploads/products/cooktop-bosch-black.jpg", false),
                VariantSeed.ofName(16, "Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS", "BSC-CK-SET-GLD", "Kèm Bộ Nồi Inox - Viền Inox Bạc", "Kèm Bộ Nồi Inox", "Viền Inox Bạc", "#cbd5e1", 14790000L, 6, "/uploads/products/cooktop-bosch-silver.jpg", false),

                VariantSeed.ofName(17, "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-BLK", "1.8 Lít - Đen Nhám", "1.8 Lít", "Đen Nhám", "#1f2937", 7890000L, 15, "/uploads/products/ricecooker-cuckoo-black.jpg", true),
                VariantSeed.ofName(17, "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-WHT", "1.8 Lít - Trắng Sứ", "1.8 Lít", "Trắng Sứ", "#f8fafc", 7990000L, 12, "/uploads/products/ricecooker-cuckoo-white.jpg", false),
                VariantSeed.ofName(17, "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-RED", "1.8 Lít - Bạc Inox", "1.8 Lít", "Bạc Inox", "#94a3b8", 8190000L, 10, "/uploads/products/ricecooker-cuckoo-silver.jpg", false),
                VariantSeed.ofName(17, "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-GLD", "1.8 Lít - Be Sáng", "1.8 Lít", "Be Sáng", "#d6cfc4", 8290000L, 9, "/uploads/products/ricecooker-cuckoo-beige.jpg", false),
                VariantSeed.ofName(17, "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-18-NVY", "1.8 Lít - Nâu Titan", "1.8 Lít", "Nâu Titan", "#5c4033", 8290000L, 10, "/uploads/products/ricecooker-cuckoo-bronze.jpg", false),
                VariantSeed.ofName(17, "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-10-WHT", "1.08 Lít - Trắng Sứ", "1.08 Lít", "Trắng Sứ", "#f8fafc", 6490000L, 11, "/uploads/products/ricecooker-cuckoo-white.jpg", false),
                VariantSeed.ofName(17, "Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F", "CKO-10-RED", "1.08 Lít - Đen Nhám", "1.08 Lít", "Đen Nhám", "#1f2937", 6590000L, 8, "/uploads/products/ricecooker-cuckoo-black.jpg", false),

                VariantSeed.ofName(18, "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-BLK", "Tiêu Chuẩn - Đen Carbon", "Tiêu Chuẩn", "Đen Carbon", "#18181b", 15990000L, 10, "/uploads/products/coffee-delonghi-black.jpg", true),
                VariantSeed.ofName(18, "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-SLV", "Tiêu Chuẩn - Bạc Inox", "Tiêu Chuẩn", "Bạc Inox", "#94a3b8", 16490000L, 9, "/uploads/products/coffee-delonghi-silver.jpg", false),
                VariantSeed.ofName(18, "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-RED", "Tiêu Chuẩn - Xám Than Chì", "Tiêu Chuẩn", "Xám Than Chì", "#475569", 16590000L, 8, "/uploads/products/coffee-delonghi-graphite.jpg", false),
                VariantSeed.ofName(18, "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-TEL", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 16490000L, 7, "/uploads/products/coffee-delonghi-white.jpg", false),
                VariantSeed.ofName(18, "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-CRM", "Tiêu Chuẩn - Nâu Espresso", "Tiêu Chuẩn", "Nâu Espresso", "#523a2e", 16690000L, 8, "/uploads/products/coffee-delonghi-bronze.jpg", false),
                VariantSeed.ofName(18, "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-LAT-BLK", "Bản LatteCrema - Đen Carbon", "Có Bình LatteCrema", "Đen Carbon", "#18181b", 18990000L, 7, "/uploads/products/coffee-delonghi-black.jpg", false),
                VariantSeed.ofName(18, "Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo", "DLG-CF-LAT-SLV", "Bản LatteCrema - Bạc Inox", "Có Bình LatteCrema", "Bạc Inox", "#94a3b8", 19490000L, 6, "/uploads/products/coffee-delonghi-silver.jpg", false),

                VariantSeed.ofName(19, "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-WHT", "Tiêu Chuẩn - Trắng Bạc", "Tiêu Chuẩn", "Trắng Bạc", "#f8fafc", 16490000L, 12, "/uploads/products/fan-dyson-white.jpg", true),
                VariantSeed.ofName(19, "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-GLD", "Tiêu Chuẩn - Bạc Niken", "Tiêu Chuẩn", "Bạc Niken", "#94a3b8", 16990000L, 10, "/uploads/products/fan-dyson-silver.jpg", false),
                VariantSeed.ofName(19, "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-NVY", "Tiêu Chuẩn - Xám Than Chì", "Tiêu Chuẩn", "Xám Than Chì", "#475569", 17190000L, 8, "/uploads/products/fan-dyson-graphite.jpg", false),
                VariantSeed.ofName(19, "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-BLK", "Tiêu Chuẩn - Đen Niken", "Tiêu Chuẩn", "Đen Niken", "#1f2937", 17290000L, 11, "/uploads/products/fan-dyson-black.jpg", false),
                VariantSeed.ofName(19, "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-ROS", "Tiêu Chuẩn - Be Sáng", "Tiêu Chuẩn", "Be Sáng", "#d6cfc4", 16890000L, 9, "/uploads/products/fan-dyson-beige.jpg", false),
                VariantSeed.ofName(19, "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-PRO-WHT", "Kèm Lõi HEPA - Trắng Bạc", "Kèm Lõi HEPA", "Trắng Bạc", "#f8fafc", 18290000L, 7, "/uploads/products/fan-dyson-white.jpg", false),
                VariantSeed.ofName(19, "Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09", "DYS-TP09-PRO-GLD", "Kèm Lõi HEPA - Đen Niken", "Kèm Lõi HEPA", "Đen Niken", "#1f2937", 18890000L, 6, "/uploads/products/fan-dyson-black.jpg", false),

                VariantSeed.ofName(20, "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-BLK", "Tiêu Chuẩn - Đen Gương", "Tiêu Chuẩn", "Đen Gương", "#18181b", 8290000L, 15, "/uploads/products/water-karofi-black.jpg", true),
                VariantSeed.ofName(20, "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-EMR", "Tiêu Chuẩn - Bạc Inox", "Tiêu Chuẩn", "Bạc Inox", "#94a3b8", 8490000L, 12, "/uploads/products/water-karofi-silver.jpg", false),
                VariantSeed.ofName(20, "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-WHT", "Tiêu Chuẩn - Trắng Ngọc Trai", "Tiêu Chuẩn", "Trắng Ngọc Trai", "#f8fafc", 8390000L, 14, "/uploads/products/water-karofi-white.jpg", false),
                VariantSeed.ofName(20, "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-GRY", "Tiêu Chuẩn - Xám Titan", "Tiêu Chuẩn", "Xám Titan", "#475569", 8490000L, 11, "/uploads/products/water-karofi-grey.jpg", false),
                VariantSeed.ofName(20, "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-GLD", "Tiêu Chuẩn - Kem Sữa", "Tiêu Chuẩn", "Kem Sữa", "#d6cfc4", 8590000L, 9, "/uploads/products/water-karofi-beige.jpg", false),
                VariantSeed.ofName(20, "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-PRO-BLK", "Kèm Bộ Lõi 2 Năm - Đen Gương", "Kèm Bộ Lõi 2 Năm", "Đen Gương", "#18181b", 9490000L, 10, "/uploads/products/water-karofi-black.jpg", false),
                VariantSeed.ofName(20, "Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi", "KRF-U95-PRO-EMR", "Kèm Bộ Lõi 2 Năm - Bạc Inox", "Kèm Bộ Lõi 2 Năm", "Bạc Inox", "#94a3b8", 9690000L, 8, "/uploads/products/water-karofi-silver.jpg", false),

                VariantSeed.ofName(21, "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-WHT", "16 Lít/ngày - Trắng Sứ", "16 Lít/ngày", "Trắng Sứ", "#ffffff", 6990000L, 14, "/uploads/products/dehumidifier-sharp-white.jpg", true),
                VariantSeed.ofName(21, "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-GRY", "16 Lít/ngày - Xám Bạc", "16 Lít/ngày", "Xám Bạc", "#94a3b8", 7190000L, 11, "/uploads/products/dehumidifier-sharp-grey.jpg", false),
                VariantSeed.ofName(21, "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-MNT", "16 Lít/ngày - Xám Than Chì", "16 Lít/ngày", "Xám Than Chì", "#475569", 7290000L, 10, "/uploads/products/dehumidifier-sharp-graphite.jpg", false),
                VariantSeed.ofName(21, "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-BEI", "16 Lít/ngày - Be Sáng", "16 Lít/ngày", "Be Sáng", "#d6cfc4", 7190000L, 9, "/uploads/products/dehumidifier-sharp-beige.jpg", false),
                VariantSeed.ofName(21, "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-16-NVY", "20 Lít/ngày - Xám Bạc", "20 Lít/ngày", "Xám Bạc", "#94a3b8", 8690000L, 8, "/uploads/products/dehumidifier-sharp-grey.jpg", false),
                VariantSeed.ofName(21, "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-20-WHT", "20 Lít/ngày - Trắng Sứ", "20 Lít/ngày", "Trắng Sứ", "#ffffff", 8490000L, 9, "/uploads/products/dehumidifier-sharp-white.jpg", false),
                VariantSeed.ofName(21, "Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter", "SHP-20-MNT", "20 Lít/ngày - Xám Than Chì", "20 Lít/ngày", "Xám Than Chì", "#475569", 8790000L, 7, "/uploads/products/dehumidifier-sharp-graphite.jpg", false),

                VariantSeed.ofName(22, "Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-GRY", "Tiêu Chuẩn - Xám Không Gian", "Tiêu Chuẩn", "Xám Không Gian", "#475569", 2890000L, 18, "/uploads/products/doorbell-aqara-grey.jpg", true),
                VariantSeed.ofName(22, "Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-BLK", "Tiêu Chuẩn - Đen Obsidian", "Tiêu Chuẩn", "Đen Obsidian", "#18181b", 2990000L, 15, "/uploads/products/doorbell-aqara-black.jpg", false),
                VariantSeed.ofName(22, "Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f1f5f9", 2990000L, 14, "/uploads/products/doorbell-aqara-white.jpg", false),
                VariantSeed.ofName(22, "Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-GLD", "Tiêu Chuẩn - Bạc Bạch Kim", "Tiêu Chuẩn", "Bạc Bạch Kim", "#cbd5e1", 3090000L, 10, "/uploads/products/doorbell-aqara-silver.jpg", false),
                VariantSeed.ofName(22, "Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-128-GRY", "Kèm Thẻ 128GB - Xám Không Gian", "Kèm Thẻ 128GB", "Xám Không Gian", "#475569", 3390000L, 12, "/uploads/products/doorbell-aqara-grey.jpg", false),
                VariantSeed.ofName(22, "Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI", "AQR-G4-128-BLK", "Kèm Thẻ 128GB - Đen Obsidian", "Kèm Thẻ 128GB", "Đen Obsidian", "#18181b", 3490000L, 10, "/uploads/products/doorbell-aqara-black.jpg", false),

                VariantSeed.ofName(23, "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-BLK", "Tiêu Chuẩn - Đen Obsidian", "Tiêu Chuẩn", "Đen Obsidian", "#18181b", 6890000L, 14, "/uploads/products/smartlock-philips-black.jpg", true),
                VariantSeed.ofName(23, "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-COP", "Tiêu Chuẩn - Đồng Xước Đậm", "Tiêu Chuẩn", "Đồng Xước Đậm", "#5c4033", 7190000L, 10, "/uploads/products/smartlock-philips-bronze.jpg", false),
                VariantSeed.ofName(23, "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-GLD", "Tiêu Chuẩn - Xám Than Chì", "Tiêu Chuẩn", "Xám Than Chì", "#475569", 7090000L, 9, "/uploads/products/smartlock-philips-graphite.jpg", false),
                VariantSeed.ofName(23, "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-SLV", "Tiêu Chuẩn - Bạc Titan", "Tiêu Chuẩn", "Bạc Titan", "#94a3b8", 7090000L, 11, "/uploads/products/smartlock-philips-silver.jpg", false),
                VariantSeed.ofName(23, "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-NVY", "Kèm Lắp Đặt - Bạc Titan", "Kèm Lắp Đặt", "Bạc Titan", "#94a3b8", 7790000L, 8, "/uploads/products/smartlock-philips-silver.jpg", false),
                VariantSeed.ofName(23, "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-INS-BLK", "Kèm Lắp Đặt - Đen Obsidian", "Kèm Lắp Đặt", "Đen Obsidian", "#18181b", 7590000L, 10, "/uploads/products/smartlock-philips-black.jpg", false),
                VariantSeed.ofName(23, "Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi", "PHI-702-INS-GLD", "Kèm Lắp Đặt - Đồng Xước Đậm", "Kèm Lắp Đặt", "Đồng Xước Đậm", "#5c4033", 7890000L, 7, "/uploads/products/smartlock-philips-bronze.jpg", false),

                VariantSeed.ofName(24, "Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-55-BLK", "55 inch - Đen Obsidian", "55 inch", "Đen Obsidian", "#0f172a", 28990000L, 10, "/uploads/products/tv-lg-oled-black.jpg", true),
                VariantSeed.ofName(24, "Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-55-SLV", "55 inch - Bạc Bạch Kim", "55 inch", "Bạc Bạch Kim", "#cbd5e1", 29490000L, 8, "/uploads/products/tv-lg-oled-silver.jpg", false),
                VariantSeed.ofName(24, "Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-55-GLD", "55 inch - Xám Titan", "55 inch", "Xám Titan", "#475569", 29290000L, 7, "/uploads/products/tv-lg-oled-graphite.jpg", false),
                VariantSeed.ofName(24, "Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-55-NVY", "65 inch - Xám Titan", "65 inch", "Xám Titan", "#475569", 39290000L, 8, "/uploads/products/tv-lg-oled-graphite.jpg", false),
                VariantSeed.ofName(24, "Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-65-BLK", "65 inch - Đen Obsidian", "65 inch", "Đen Obsidian", "#0f172a", 38990000L, 8, "/uploads/products/tv-lg-oled-black.jpg", false),
                VariantSeed.ofName(24, "Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-65-SLV", "65 inch - Bạc Bạch Kim", "65 inch", "Bạc Bạch Kim", "#cbd5e1", 39490000L, 6, "/uploads/products/tv-lg-oled-silver.jpg", false),
                VariantSeed.ofName(24, "Smart Tivi LG OLED evo C4 4K 144Hz Gaming", "LG-C4-77-BLK", "77 inch - Đen Obsidian", "77 inch", "Đen Obsidian", "#0f172a", 58990000L, 5, "/uploads/products/tv-lg-oled-black.jpg", false),

                // ===== SP 25..48 (Biến thể màu sắc điện tử chân thực cho 24 sản phẩm mới) =====
                // SP 25: Samsung QLED 4K Q80D
                VariantSeed.ofName(25, "Smart Tivi QLED Samsung 4K Q80D 120Hz", "SAM-Q80D-55-BLK", "55 inch - Đen Obsidian", "55 inch", "Đen Obsidian", "#111827", 19490000L, 12, "/uploads/products/tv-samsung-qled-black.jpg", true),
                VariantSeed.ofName(25, "Smart Tivi QLED Samsung 4K Q80D 120Hz", "SAM-Q80D-55-GRY", "55 inch - Xám Titan", "55 inch", "Xám Titan", "#475569", 19890000L, 9, "/uploads/products/tv-samsung-qled-graphite.jpg", false),
                VariantSeed.ofName(25, "Smart Tivi QLED Samsung 4K Q80D 120Hz", "SAM-Q80D-65-BLK", "65 inch - Đen Obsidian", "65 inch", "Đen Obsidian", "#111827", 25990000L, 10, "/uploads/products/tv-samsung-qled-black.jpg", false),
                VariantSeed.ofName(25, "Smart Tivi QLED Samsung 4K Q80D 120Hz", "SAM-Q80D-65-SLV", "65 inch - Bạc Bạch Kim", "65 inch", "Bạc Bạch Kim", "#cbd5e1", 26490000L, 7, "/uploads/products/tv-samsung-qled-silver.jpg", false),
                VariantSeed.ofName(25, "Smart Tivi QLED Samsung 4K Q80D 120Hz", "SAM-Q80D-75-BLK", "75 inch - Đen Obsidian", "75 inch", "Đen Obsidian", "#111827", 36990000L, 5, "/uploads/products/tv-samsung-qled-black.jpg", false),

                // SP 26: Soundbar JBL Bar 800
                VariantSeed.ofName(26, "Loa Thanh Soundbar JBL Bar 800 Dolby Atmos 5.1.2", "JBL-800-BLK", "Tiêu Chuẩn - Đen Nhám", "Tiêu Chuẩn", "Đen Nhám", "#18181b", 15990000L, 12, "/uploads/products/soundbar-jbl-black.jpg", true),
                VariantSeed.ofName(26, "Loa Thanh Soundbar JBL Bar 800 Dolby Atmos 5.1.2", "JBL-800-GRY", "Tiêu Chuẩn - Xám Than Chì", "Tiêu Chuẩn", "Xám Than Chì", "#475569", 16290000L, 9, "/uploads/products/soundbar-jbl-graphite.jpg", false),
                VariantSeed.ofName(26, "Loa Thanh Soundbar JBL Bar 800 Dolby Atmos 5.1.2", "JBL-800-SLV", "Tiêu Chuẩn - Bạc Titan", "Tiêu Chuẩn", "Bạc Titan", "#94a3b8", 16390000L, 8, "/uploads/products/soundbar-jbl-silver.jpg", false),
                VariantSeed.ofName(26, "Loa Thanh Soundbar JBL Bar 800 Dolby Atmos 5.1.2", "JBL-800-PRO-BLK", "Kèm Chân Đế Loa - Đen Nhám", "Kèm Chân Đế Loa", "Đen Nhám", "#18181b", 17490000L, 7, "/uploads/products/soundbar-jbl-black.jpg", false),

                // SP 27: Tủ Lạnh Samsung Bespoke Multidoor
                VariantSeed.ofName(27, "Tủ Lạnh Samsung Bespoke Multidoor 4 Cánh 648 Lít", "SAM-BSP-648-BLK", "648 Lít - Đen Gương", "648 Lít", "Đen Gương", "#18181b", 34990000L, 8, "/uploads/products/fridge-samsung-bespoke-black.jpg", true),
                VariantSeed.ofName(27, "Tủ Lạnh Samsung Bespoke Multidoor 4 Cánh 648 Lít", "SAM-BSP-648-WHT", "648 Lít - Trắng Nhám", "648 Lít", "Trắng Nhám", "#f8fafc", 35490000L, 8, "/uploads/products/fridge-samsung-bespoke-white.jpg", false),
                VariantSeed.ofName(27, "Tủ Lạnh Samsung Bespoke Multidoor 4 Cánh 648 Lít", "SAM-BSP-648-BEI", "648 Lít - Be Sáng", "648 Lít", "Be Sáng", "#d6cfc4", 35990000L, 7, "/uploads/products/fridge-samsung-bespoke-beige.jpg", false),
                VariantSeed.ofName(27, "Tủ Lạnh Samsung Bespoke Multidoor 4 Cánh 648 Lít", "SAM-BSP-648-GRY", "648 Lít - Xám Titan", "648 Lít", "Xám Titan", "#475569", 35490000L, 6, "/uploads/products/fridge-samsung-bespoke-graphite.jpg", false),
                VariantSeed.ofName(27, "Tủ Lạnh Samsung Bespoke Multidoor 4 Cánh 648 Lít", "SAM-BSP-680-BLK", "680 Lít - Đen Gương", "680 Lít", "Đen Gương", "#18181b", 38990000L, 5, "/uploads/products/fridge-samsung-bespoke-black.jpg", false),

                // SP 28: Tủ Lạnh Hitachi 4 Cánh
                VariantSeed.ofName(28, "Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1", "HIT-569-BLK", "569 Lít - Đen Gương", "569 Lít", "Đen Gương", "#111827", 24890000L, 9, "/uploads/products/fridge-hitachi-black.jpg", true),
                VariantSeed.ofName(28, "Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1", "HIT-569-GRY", "569 Lít - Xám Khói", "569 Lít", "Xám Khói", "#475569", 25290000L, 8, "/uploads/products/fridge-hitachi-graphite.jpg", false),
                VariantSeed.ofName(28, "Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1", "HIT-569-BRZ", "569 Lít - Nâu Titan", "569 Lít", "Nâu Titan", "#5c4033", 25490000L, 7, "/uploads/products/fridge-hitachi-bronze.jpg", false),
                VariantSeed.ofName(28, "Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1", "HIT-569-SLV", "569 Lít - Bạc Inox", "569 Lít", "Bạc Inox", "#94a3b8", 24990000L, 8, "/uploads/products/fridge-hitachi-silver.jpg", false),
                VariantSeed.ofName(28, "Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1", "HIT-638-BLK", "638 Lít - Đen Gương", "638 Lít", "Đen Gương", "#111827", 28990000L, 5, "/uploads/products/fridge-hitachi-black.jpg", false),

                // SP 29: Tủ Lạnh Toshiba Multi Door
                VariantSeed.ofName(29, "Tủ Lạnh Toshiba Inverter 511 Lít Multi Door GR-RF610WE", "TSB-511-BLK", "511 Lít - Đen Nhám", "511 Lít", "Đen Nhám", "#1f2937", 16990000L, 10, "/uploads/products/fridge-toshiba-black.jpg", true),
                VariantSeed.ofName(29, "Tủ Lạnh Toshiba Inverter 511 Lít Multi Door GR-RF610WE", "TSB-511-GRY", "511 Lít - Xám Than Chì", "511 Lít", "Xám Than Chì", "#475569", 17290000L, 8, "/uploads/products/fridge-toshiba-graphite.jpg", false),
                VariantSeed.ofName(29, "Tủ Lạnh Toshiba Inverter 511 Lít Multi Door GR-RF610WE", "TSB-511-SLV", "511 Lít - Bạc Thép", "511 Lít", "Bạc Thép", "#94a3b8", 16890000L, 9, "/uploads/products/fridge-toshiba-silver.jpg", false),
                VariantSeed.ofName(29, "Tủ Lạnh Toshiba Inverter 511 Lít Multi Door GR-RF610WE", "TSB-596-BLK", "596 Lít - Đen Nhám", "596 Lít", "Đen Nhám", "#1f2937", 20490000L, 6, "/uploads/products/fridge-toshiba-black.jpg", false),
                VariantSeed.ofName(29, "Tủ Lạnh Toshiba Inverter 511 Lít Multi Door GR-RF610WE", "TSB-596-WHT", "596 Lít - Trắng Sứ", "596 Lít", "Trắng Sứ", "#f8fafc", 20790000L, 6, "/uploads/products/fridge-toshiba-white.jpg", false),

                // SP 30: Tủ Đông Sanaky
                VariantSeed.ofName(30, "Tủ Đông Inverter Sanaky 365 Lít 2 Ngăn Đông Mát", "SNK-365-WHT", "365 Lít - Trắng Sứ", "365 Lít", "Trắng Sứ", "#ffffff", 7490000L, 14, "/uploads/products/freezer-sanaky-white.jpg", true),
                VariantSeed.ofName(30, "Tủ Đông Inverter Sanaky 365 Lít 2 Ngăn Đông Mát", "SNK-365-SLV", "365 Lít - Xám Bạc", "365 Lít", "Xám Bạc", "#94a3b8", 7690000L, 10, "/uploads/products/freezer-sanaky-silver.jpg", false),
                VariantSeed.ofName(30, "Tủ Đông Inverter Sanaky 365 Lít 2 Ngăn Đông Mát", "SNK-365-BLK", "365 Lít - Đen Kính Cường Lực", "365 Lít", "Đen Kính Cường Lực", "#18181b", 7990000L, 8, "/uploads/products/freezer-sanaky-black.jpg", false),
                VariantSeed.ofName(30, "Tủ Đông Inverter Sanaky 365 Lít 2 Ngăn Đông Mát", "SNK-485-WHT", "485 Lít - Trắng Sứ", "485 Lít", "Trắng Sứ", "#ffffff", 9490000L, 9, "/uploads/products/freezer-sanaky-white.jpg", false),

                // SP 31: Máy Giặt Samsung Bespoke AI
                VariantSeed.ofName(31, "Máy Giặt Samsung Bespoke AI EcoBubble 12 Kg", "SAM-WM-10-WHT", "10.0 Kg - Trắng Sứ", "10.0 Kg", "Trắng Sứ", "#f8fafc", 11490000L, 10, "/uploads/products/washer-samsung-white.jpg", false),
                VariantSeed.ofName(31, "Máy Giặt Samsung Bespoke AI EcoBubble 12 Kg", "SAM-WM-12-WHT", "12.0 Kg - Trắng Sứ", "12.0 Kg", "Trắng Sứ", "#f8fafc", 12990000L, 12, "/uploads/products/washer-samsung-white.jpg", true),
                VariantSeed.ofName(31, "Máy Giặt Samsung Bespoke AI EcoBubble 12 Kg", "SAM-WM-12-BLK", "12.0 Kg - Đen Nhám", "12.0 Kg", "Đen Nhám", "#18181b", 13490000L, 9, "/uploads/products/washer-samsung-black.jpg", false),
                VariantSeed.ofName(31, "Máy Giặt Samsung Bespoke AI EcoBubble 12 Kg", "SAM-WM-12-GRY", "12.0 Kg - Xám Than Chì", "12.0 Kg", "Xám Than Chì", "#475569", 13290000L, 8, "/uploads/products/washer-samsung-graphite.jpg", false),
                VariantSeed.ofName(31, "Máy Giặt Samsung Bespoke AI EcoBubble 12 Kg", "SAM-WM-12-BEI", "12.0 Kg - Be Sáng", "12.0 Kg", "Be Sáng", "#d6cfc4", 13590000L, 7, "/uploads/products/washer-samsung-beige.jpg", false),

                // SP 32: Máy Sấy Bơm Nhiệt LG HeatPump
                VariantSeed.ofName(32, "Máy Sấy Bơm Nhiệt LG Dual Inverter HeatPump 9 Kg", "LG-DR-9-WHT", "9.0 Kg - Trắng Sứ", "9.0 Kg", "Trắng Sứ", "#ffffff", 14990000L, 10, "/uploads/products/dryer-lg-white.jpg", true),
                VariantSeed.ofName(32, "Máy Sấy Bơm Nhiệt LG Dual Inverter HeatPump 9 Kg", "LG-DR-9-BLK", "9.0 Kg - Đen Gương", "9.0 Kg", "Đen Gương", "#18181b", 15690000L, 8, "/uploads/products/dryer-lg-black.jpg", false),
                VariantSeed.ofName(32, "Máy Sấy Bơm Nhiệt LG Dual Inverter HeatPump 9 Kg", "LG-DR-9-GRY", "9.0 Kg - Xám Titan", "9.0 Kg", "Xám Titan", "#475569", 15490000L, 8, "/uploads/products/dryer-lg-graphite.jpg", false),
                VariantSeed.ofName(32, "Máy Sấy Bơm Nhiệt LG Dual Inverter HeatPump 9 Kg", "LG-DR-105-SLV", "10.5 Kg - Bạc Inox", "10.5 Kg", "Bạc Inox", "#94a3b8", 17490000L, 6, "/uploads/products/dryer-lg-silver.jpg", false),

                // SP 33: Máy Giặt Panasonic StainMaster+
                VariantSeed.ofName(33, "Máy Giặt Panasonic Inverter 10.5 Kg StainMaster+", "PAN-WM-95-SLV", "9.5 Kg - Bạc Thép", "9.5 Kg", "Bạc Thép", "#94a3b8", 10290000L, 11, "/uploads/products/washer-panasonic-silver.jpg", false),
                VariantSeed.ofName(33, "Máy Giặt Panasonic Inverter 10.5 Kg StainMaster+", "PAN-WM-105-SLV", "10.5 Kg - Bạc Thép", "10.5 Kg", "Bạc Thép", "#94a3b8", 11490000L, 10, "/uploads/products/washer-panasonic-silver.jpg", true),
                VariantSeed.ofName(33, "Máy Giặt Panasonic Inverter 10.5 Kg StainMaster+", "PAN-WM-105-BLK", "10.5 Kg - Đen Nhám", "10.5 Kg", "Đen Nhám", "#1f2937", 11790000L, 8, "/uploads/products/washer-panasonic-black.jpg", false),
                VariantSeed.ofName(33, "Máy Giặt Panasonic Inverter 10.5 Kg StainMaster+", "PAN-WM-105-WHT", "10.5 Kg - Trắng Sứ", "10.5 Kg", "Trắng Sứ", "#f8fafc", 11390000L, 9, "/uploads/products/washer-panasonic-white.jpg", false),
                VariantSeed.ofName(33, "Máy Giặt Panasonic Inverter 10.5 Kg StainMaster+", "PAN-WM-105-GRY", "10.5 Kg - Xám Khói", "10.5 Kg", "Xám Khói", "#475569", 11590000L, 7, "/uploads/products/washer-panasonic-graphite.jpg", false),

                // SP 34: Máy Sấy Thông Hơi Electrolux
                VariantSeed.ofName(34, "Máy Sấy Thông Hơi Electrolux UltimateCare 8.5 Kg", "ELX-DR-85-WHT", "8.5 Kg - Trắng Sứ", "8.5 Kg", "Trắng Sứ", "#ffffff", 8490000L, 12, "/uploads/products/dryer-electrolux-white.jpg", true),
                VariantSeed.ofName(34, "Máy Sấy Thông Hơi Electrolux UltimateCare 8.5 Kg", "ELX-DR-85-GRY", "8.5 Kg - Xám Titan", "8.5 Kg", "Xám Titan", "#475569", 8890000L, 10, "/uploads/products/dryer-electrolux-graphite.jpg", false),
                VariantSeed.ofName(34, "Máy Sấy Thông Hơi Electrolux UltimateCare 8.5 Kg", "ELX-DR-85-SLV", "8.5 Kg - Bạc Inox", "8.5 Kg", "Bạc Inox", "#94a3b8", 8790000L, 9, "/uploads/products/dryer-electrolux-silver.jpg", false),
                VariantSeed.ofName(34, "Máy Sấy Thông Hơi Electrolux UltimateCare 8.5 Kg", "ELX-DR-90-WHT", "9.0 Kg - Trắng Sứ", "9.0 Kg", "Trắng Sứ", "#ffffff", 9490000L, 8, "/uploads/products/dryer-electrolux-white.jpg", false),

                // SP 35: Điều Hòa LG DualCool
                VariantSeed.ofName(35, "Điều Hòa LG DualCool Inverter 2 Chiều UVnano", "LG-AC-10-WHT", "1.0 HP - Trắng Sứ", "1.0 HP (9000 BTU)", "Trắng Sứ", "#ffffff", 11890000L, 14, "/uploads/products/ac-lg-white.jpg", true),
                VariantSeed.ofName(35, "Điều Hòa LG DualCool Inverter 2 Chiều UVnano", "LG-AC-10-SLV", "1.0 HP - Xám Bạc", "1.0 HP (9000 BTU)", "Xám Bạc", "#cbd5e1", 12190000L, 10, "/uploads/products/ac-lg-silver.jpg", false),
                VariantSeed.ofName(35, "Điều Hòa LG DualCool Inverter 2 Chiều UVnano", "LG-AC-15-WHT", "1.5 HP - Trắng Sứ", "1.5 HP (12000 BTU)", "Trắng Sứ", "#ffffff", 14290000L, 11, "/uploads/products/ac-lg-white.jpg", false),
                VariantSeed.ofName(35, "Điều Hòa LG DualCool Inverter 2 Chiều UVnano", "LG-AC-15-BEI", "1.5 HP - Be Nhạt", "1.5 HP (12000 BTU)", "Be Nhạt", "#e7e0d6", 14590000L, 8, "/uploads/products/ac-lg-beige.jpg", false),

                // SP 36: Điều Hòa Casper EcoCity
                VariantSeed.ofName(36, "Điều Hòa Casper Inverter EcoCity Tiết Kiệm Điện", "CSP-AC-10-WHT", "1.0 HP - Trắng Sứ", "1.0 HP (9000 BTU)", "Trắng Sứ", "#ffffff", 6890000L, 18, "/uploads/products/ac-casper-white.jpg", true),
                VariantSeed.ofName(36, "Điều Hòa Casper Inverter EcoCity Tiết Kiệm Điện", "CSP-AC-10-SLV", "1.0 HP - Bạc Nhám", "1.0 HP (9000 BTU)", "Bạc Nhám", "#cbd5e1", 7090000L, 12, "/uploads/products/ac-casper-silver.jpg", false),
                VariantSeed.ofName(36, "Điều Hòa Casper Inverter EcoCity Tiết Kiệm Điện", "CSP-AC-15-WHT", "1.5 HP - Trắng Sứ", "1.5 HP (12000 BTU)", "Trắng Sứ", "#ffffff", 8290000L, 14, "/uploads/products/ac-casper-white.jpg", false),
                VariantSeed.ofName(36, "Điều Hòa Casper Inverter EcoCity Tiết Kiệm Điện", "CSP-AC-20-WHT", "2.0 HP - Trắng Sứ", "2.0 HP (18000 BTU)", "Trắng Sứ", "#ffffff", 12490000L, 9, "/uploads/products/ac-casper-white.jpg", false),

                // SP 37: Điều Hòa Mitsubishi Heavy
                VariantSeed.ofName(37, "Điều Hòa Mitsubishi Heavy Inverter 1.5 HP Siêu Êm", "MIT-AC-10-WHT", "1.0 HP - Trắng Ngọc", "1.0 HP (9000 BTU)", "Trắng Ngọc", "#f8fafc", 11290000L, 12, "/uploads/products/ac-mitsubishi-white.jpg", false),
                VariantSeed.ofName(37, "Điều Hòa Mitsubishi Heavy Inverter 1.5 HP Siêu Êm", "MIT-AC-15-WHT", "1.5 HP - Trắng Ngọc", "1.5 HP (12000 BTU)", "Trắng Ngọc", "#f8fafc", 13490000L, 11, "/uploads/products/ac-mitsubishi-white.jpg", true),
                VariantSeed.ofName(37, "Điều Hòa Mitsubishi Heavy Inverter 1.5 HP Siêu Êm", "MIT-AC-15-SLV", "1.5 HP - Xám Nhạt", "1.5 HP (12000 BTU)", "Xám Nhạt", "#cbd5e1", 13790000L, 8, "/uploads/products/ac-mitsubishi-silver.jpg", false),
                VariantSeed.ofName(37, "Điều Hòa Mitsubishi Heavy Inverter 1.5 HP Siêu Êm", "MIT-AC-15-INS", "1.5 HP - Kèm Lắp Đặt Trọn Gói", "1.5 HP (12000 BTU)", "Trắng Ngọc (Gói Lắp Đặt)", "#e2e8f0", 14390000L, 10, "/uploads/products/ac-mitsubishi-white.jpg", false),

                // SP 38: Quạt Đứng Xiaomi Fan 2 Pro
                VariantSeed.ofName(38, "Quạt Đứng Thông Minh Xiaomi Smart Standing Fan 2 Pro", "MI-FN2-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 2190000L, 18, "/uploads/products/fan-xiaomi-white.jpg", true),
                VariantSeed.ofName(38, "Quạt Đứng Thông Minh Xiaomi Smart Standing Fan 2 Pro", "MI-FN2-GRY", "Tiêu Chuẩn - Xám Không Gian", "Tiêu Chuẩn", "Xám Không Gian", "#475569", 2290000L, 14, "/uploads/products/fan-xiaomi-grey.jpg", false),
                VariantSeed.ofName(38, "Quạt Đứng Thông Minh Xiaomi Smart Standing Fan 2 Pro", "MI-FN2-BLK", "Tiêu Chuẩn - Đen Nhám", "Tiêu Chuẩn", "Đen Nhám", "#18181b", 2350000L, 12, "/uploads/products/fan-xiaomi-black.jpg", false),
                VariantSeed.ofName(38, "Quạt Đứng Thông Minh Xiaomi Smart Standing Fan 2 Pro", "MI-FN2-BAT-WHT", "Bản Pin Sạc Không Dây - Trắng Sứ", "Pin Sạc Không Dây", "Trắng Sứ", "#f8fafc", 2690000L, 11, "/uploads/products/fan-xiaomi-white.jpg", false),

                // SP 39: Robot Ecovacs Deebot X2 Omni
                VariantSeed.ofName(39, "Robot Hút Bụi Lau Nhà Ecovacs Deebot X2 Omni", "ECO-X2-BLK", "Tiêu Chuẩn - Đen Obsidian", "Tiêu Chuẩn", "Đen Obsidian", "#18181b", 18990000L, 10, "/uploads/products/robot-ecovacs-black.jpg", true),
                VariantSeed.ofName(39, "Robot Hút Bụi Lau Nhà Ecovacs Deebot X2 Omni", "ECO-X2-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 18990000L, 9, "/uploads/products/robot-ecovacs-white.jpg", false),
                VariantSeed.ofName(39, "Robot Hút Bụi Lau Nhà Ecovacs Deebot X2 Omni", "ECO-X2-GRY", "Tiêu Chuẩn - Xám Titan", "Tiêu Chuẩn", "Xám Titan", "#475569", 19290000L, 8, "/uploads/products/robot-ecovacs-graphite.jpg", false),
                VariantSeed.ofName(39, "Robot Hút Bụi Lau Nhà Ecovacs Deebot X2 Omni", "ECO-X2-SLV", "Tiêu Chuẩn - Bạc Bạch Kim", "Tiêu Chuẩn", "Bạc Bạch Kim", "#cbd5e1", 19390000L, 7, "/uploads/products/robot-ecovacs-silver.jpg", false),
                VariantSeed.ofName(39, "Robot Hút Bụi Lau Nhà Ecovacs Deebot X2 Omni", "ECO-X2-PRO-BLK", "Full Phụ Kiện - Đen Obsidian", "Full Phụ Kiện", "Đen Obsidian", "#18181b", 20490000L, 6, "/uploads/products/robot-ecovacs-black.jpg", false),

                // SP 40: Máy Hút Bụi Dyson V15 Detect
                VariantSeed.ofName(40, "Máy Hút Bụi Cầm Tay Không Dây Dyson V15 Detect", "DYS-V15-SLV", "Tiêu Chuẩn - Xám Niken", "Tiêu Chuẩn", "Xám Niken", "#64748b", 17490000L, 10, "/uploads/products/vacuum-dyson-silver.jpg", true),
                VariantSeed.ofName(40, "Máy Hút Bụi Cầm Tay Không Dây Dyson V15 Detect", "DYS-V15-BLK", "Tiêu Chuẩn - Đen Than Chì", "Tiêu Chuẩn", "Đen Than Chì", "#18181b", 17990000L, 8, "/uploads/products/vacuum-dyson-black.jpg", false),
                VariantSeed.ofName(40, "Máy Hút Bụi Cầm Tay Không Dây Dyson V15 Detect", "DYS-V15-TIT", "Tiêu Chuẩn - Bạc Titan", "Tiêu Chuẩn", "Bạc Titan", "#cbd5e1", 17690000L, 9, "/uploads/products/vacuum-dyson-titanium.jpg", false),
                VariantSeed.ofName(40, "Máy Hút Bụi Cầm Tay Không Dây Dyson V15 Detect", "DYS-V15-ABS-SLV", "Bản Absolute Full Đầu Hút - Xám Niken", "Bản Absolute", "Xám Niken", "#64748b", 19490000L, 6, "/uploads/products/vacuum-dyson-silver.jpg", false),

                // SP 41: Máy Rửa Bát Bosch Series 6
                VariantSeed.ofName(41, "Máy Rửa Bát Độc Lập Bosch Series 6 14 Bộ SMS6ZCI49E", "BSC-DW-SLV", "Tiêu Chuẩn - Bạc Inox", "Tiêu Chuẩn", "Bạc Inox", "#94a3b8", 23990000L, 9, "/uploads/products/dishwasher-bosch-silver.jpg", true),
                VariantSeed.ofName(41, "Máy Rửa Bát Độc Lập Bosch Series 6 14 Bộ SMS6ZCI49E", "BSC-DW-BLK", "Tiêu Chuẩn - Đen Nhám", "Tiêu Chuẩn", "Đen Nhám", "#1f2937", 24990000L, 7, "/uploads/products/dishwasher-bosch-black.jpg", false),
                VariantSeed.ofName(41, "Máy Rửa Bát Độc Lập Bosch Series 6 14 Bộ SMS6ZCI49E", "BSC-DW-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 23790000L, 8, "/uploads/products/dishwasher-bosch-white.jpg", false),
                VariantSeed.ofName(41, "Máy Rửa Bát Độc Lập Bosch Series 6 14 Bộ SMS6ZCI49E", "BSC-DW-GRY", "Tiêu Chuẩn - Xám Titan", "Tiêu Chuẩn", "Xám Titan", "#475569", 24490000L, 7, "/uploads/products/dishwasher-bosch-graphite.jpg", false),
                VariantSeed.ofName(41, "Máy Rửa Bát Độc Lập Bosch Series 6 14 Bộ SMS6ZCI49E", "BSC-DW-PRO-SLV", "Kèm Muối + Viên Rửa - Bạc Inox", "Kèm Combo Viên Rửa", "Bạc Inox", "#94a3b8", 24690000L, 6, "/uploads/products/dishwasher-bosch-silver.jpg", false),

                // SP 42: Lò Vi Sóng Sharp 32L
                VariantSeed.ofName(42, "Lò Vi Sóng Kiêm Nướng Đối Lưu Sharp 32 Lít Inverter", "SHP-MW-32-BLK", "32 Lít - Đen Gương", "32 Lít", "Đen Gương", "#18181b", 3890000L, 14, "/uploads/products/microwave-sharp-black.jpg", true),
                VariantSeed.ofName(42, "Lò Vi Sóng Kiêm Nướng Đối Lưu Sharp 32 Lít Inverter", "SHP-MW-32-SLV", "32 Lít - Bạc Inox", "32 Lít", "Bạc Inox", "#94a3b8", 3990000L, 11, "/uploads/products/microwave-sharp-silver.jpg", false),
                VariantSeed.ofName(42, "Lò Vi Sóng Kiêm Nướng Đối Lưu Sharp 32 Lít Inverter", "SHP-MW-32-GRY", "32 Lít - Xám Khói", "32 Lít", "Xám Khói", "#475569", 3950000L, 10, "/uploads/products/microwave-sharp-graphite.jpg", false),
                VariantSeed.ofName(42, "Lò Vi Sóng Kiêm Nướng Đối Lưu Sharp 32 Lít Inverter", "SHP-MW-25-WHT", "25 Lít - Trắng Sứ", "25 Lít", "Trắng Sứ", "#f8fafc", 3190000L, 12, "/uploads/products/microwave-sharp-white.jpg", false),

                // SP 43: Lò Nướng Âm Tủ Electrolux 72L
                VariantSeed.ofName(43, "Lò Nướng Âm Tủ Electrolux 72 Lít SteamBake", "ELX-OV-BLK", "Tiêu Chuẩn - Đen Gương", "Tiêu Chuẩn", "Đen Gương", "#111827", 12990000L, 9, "/uploads/products/oven-electrolux-black.jpg", true),
                VariantSeed.ofName(43, "Lò Nướng Âm Tủ Electrolux 72 Lít SteamBake", "ELX-OV-SLV", "Tiêu Chuẩn - Bạc Inox", "Tiêu Chuẩn", "Bạc Inox", "#94a3b8", 13290000L, 8, "/uploads/products/oven-electrolux-silver.jpg", false),
                VariantSeed.ofName(43, "Lò Nướng Âm Tủ Electrolux 72 Lít SteamBake", "ELX-OV-GRY", "Tiêu Chuẩn - Xám Than Chì", "Tiêu Chuẩn", "Xám Than Chì", "#334155", 13490000L, 7, "/uploads/products/oven-electrolux-graphite.jpg", false),
                VariantSeed.ofName(43, "Lò Nướng Âm Tủ Electrolux 72 Lít SteamBake", "ELX-OV-PRO-BLK", "Kèm Khay Đá Nướng - Đen Gương", "Kèm Khay Đá Nướng", "Đen Gương", "#111827", 13890000L, 6, "/uploads/products/oven-electrolux-black.jpg", false),

                // SP 44: Máy Lọc Không Khí LG PuriCare 360
                VariantSeed.ofName(44, "Máy Lọc Không Khí LG PuriCare 360 Hit AS60GHWG0", "LG-AP-1T-WHT", "1 Tầng - Trắng Sứ", "1 Tầng (60m²)", "Trắng Sứ", "#ffffff", 5990000L, 14, "/uploads/products/purifier-lg-white.jpg", true),
                VariantSeed.ofName(44, "Máy Lọc Không Khí LG PuriCare 360 Hit AS60GHWG0", "LG-AP-1T-BEI", "1 Tầng - Be Sáng", "1 Tầng (60m²)", "Be Sáng", "#d6cfc4", 6190000L, 10, "/uploads/products/purifier-lg-beige.jpg", false),
                VariantSeed.ofName(44, "Máy Lọc Không Khí LG PuriCare 360 Hit AS60GHWG0", "LG-AP-1T-GRY", "1 Tầng - Xám Khói", "1 Tầng (60m²)", "Xám Khói", "#475569", 6190000L, 9, "/uploads/products/purifier-lg-graphite.jpg", false),
                VariantSeed.ofName(44, "Máy Lọc Không Khí LG PuriCare 360 Hit AS60GHWG0", "LG-AP-2T-BLK", "2 Tầng Alpha - Đen Nhám", "2 Tầng (100m²)", "Đen Nhám", "#18181b", 12490000L, 6, "/uploads/products/purifier-lg-black.jpg", false),

                // SP 45: Máy Lọc Nước AO Smith Z7
                VariantSeed.ofName(45, "Máy Lọc Nước RO Để Bàn AO Smith Z7 Nóng Lạnh", "AOS-Z7-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 10490000L, 12, "/uploads/products/water-aosmith-white.jpg", true),
                VariantSeed.ofName(45, "Máy Lọc Nước RO Để Bàn AO Smith Z7 Nóng Lạnh", "AOS-Z7-BLK", "Tiêu Chuẩn - Đen Gương", "Tiêu Chuẩn", "Đen Gương", "#18181b", 10790000L, 10, "/uploads/products/water-aosmith-black.jpg", false),
                VariantSeed.ofName(45, "Máy Lọc Nước RO Để Bàn AO Smith Z7 Nóng Lạnh", "AOS-Z7-SLV", "Tiêu Chuẩn - Bạc Inox", "Tiêu Chuẩn", "Bạc Inox", "#94a3b8", 10690000L, 9, "/uploads/products/water-aosmith-silver.jpg", false),
                VariantSeed.ofName(45, "Máy Lọc Nước RO Để Bàn AO Smith Z7 Nóng Lạnh", "AOS-Z7-PRO-GRY", "Kèm Bộ Lõi Dự Phòng - Xám Titan", "Kèm Bộ Lõi Dự Phòng", "Xám Titan", "#475569", 11890000L, 7, "/uploads/products/water-aosmith-graphite.jpg", false),

                // SP 46: Máy Tăm Nước Panasonic EW-DJ86
                VariantSeed.ofName(46, "Máy Tăm Nước & Chăm Sóc Răng Miệng Panasonic EW-DJ86", "PAN-FL-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 1890000L, 20, "/uploads/products/flosser-panasonic-white.jpg", true),
                VariantSeed.ofName(46, "Máy Tăm Nước & Chăm Sóc Răng Miệng Panasonic EW-DJ86", "PAN-FL-BLK", "Tiêu Chuẩn - Đen Nhám", "Tiêu Chuẩn", "Đen Nhám", "#18181b", 1950000L, 16, "/uploads/products/flosser-panasonic-black.jpg", false),
                VariantSeed.ofName(46, "Máy Tăm Nước & Chăm Sóc Răng Miệng Panasonic EW-DJ86", "PAN-FL-SLV", "Tiêu Chuẩn - Xám Bạc", "Tiêu Chuẩn", "Xám Bạc", "#94a3b8", 1950000L, 14, "/uploads/products/flosser-panasonic-silver.jpg", false),
                VariantSeed.ofName(46, "Máy Tăm Nước & Chăm Sóc Răng Miệng Panasonic EW-DJ86", "PAN-FL-PRO-WHT", "Kèm Bộ 4 Đầu Tăm - Trắng Sứ", "Kèm Bộ 4 Đầu Tăm", "Trắng Sứ", "#f8fafc", 2290000L, 12, "/uploads/products/flosser-panasonic-white.jpg", false),

                // SP 47: Camera Xiaomi C400 2.5K
                VariantSeed.ofName(47, "Camera Trong Nhà Xoay 360 Xiaomi Smart Camera C400 2.5K", "MI-C400-WHT", "Chỉ Camera - Trắng Sứ", "Chỉ Camera", "Trắng Sứ", "#f8fafc", 890000L, 22, "/uploads/products/camera-xiaomi-white.jpg", true),
                VariantSeed.ofName(47, "Camera Trong Nhà Xoay 360 Xiaomi Smart Camera C400 2.5K", "MI-C400-BLK", "Chỉ Camera - Đen Nhám", "Chỉ Camera", "Đen Nhám", "#18181b", 940000L, 16, "/uploads/products/camera-xiaomi-black.jpg", false),
                VariantSeed.ofName(47, "Camera Trong Nhà Xoay 360 Xiaomi Smart Camera C400 2.5K", "MI-C400-64-WHT", "Kèm Thẻ 64GB - Trắng Sứ", "Kèm Thẻ 64GB", "Trắng Sứ", "#f8fafc", 1090000L, 18, "/uploads/products/camera-xiaomi-white.jpg", false),
                VariantSeed.ofName(47, "Camera Trong Nhà Xoay 360 Xiaomi Smart Camera C400 2.5K", "MI-C400-128-SLV", "Kèm Thẻ 128GB - Xám Bạc", "Kèm Thẻ 128GB", "Xám Bạc", "#94a3b8", 1290000L, 14, "/uploads/products/camera-xiaomi-silver.jpg", false),

                // SP 48: Bộ Hub Nhà Thông Minh Aqara M3
                VariantSeed.ofName(48, "Bộ Công Tắc & Cảm Biến Nhà Thông Minh Aqara Hub M3", "AQR-M3-BLK", "Hub M3 Độc Lập - Đen Nhám", "Hub M3 Độc Lập", "Đen Nhám", "#18181b", 2690000L, 16, "/uploads/products/hub-aqara-black.jpg", true),
                VariantSeed.ofName(48, "Bộ Công Tắc & Cảm Biến Nhà Thông Minh Aqara Hub M3", "AQR-M3-WHT", "Hub M3 Độc Lập - Trắng Sứ", "Hub M3 Độc Lập", "Trắng Sứ", "#f8fafc", 2690000L, 14, "/uploads/products/hub-aqara-white.jpg", false),
                VariantSeed.ofName(48, "Bộ Công Tắc & Cảm Biến Nhà Thông Minh Aqara Hub M3", "AQR-M3-GRY", "Hub M3 Độc Lập - Xám Không Gian", "Hub M3 Độc Lập", "Xám Không Gian", "#475569", 2790000L, 12, "/uploads/products/hub-aqara-grey.jpg", false),
                VariantSeed.ofName(48, "Bộ Công Tắc & Cảm Biến Nhà Thông Minh Aqara Hub M3", "AQR-M3-KIT-BLK", "Combo Hub + 3 Cảm Biến - Đen Nhám", "Combo 3 Cảm Biến", "Đen Nhám", "#18181b", 3890000L, 10, "/uploads/products/hub-aqara-black.jpg", false),

                // ===== SP 49..72 (96 biến thể cho 24 sản phẩm mới thuộc 6 danh mục mở rộng) =====
                // SP 49: MacBook Air M3
                VariantSeed.ofName(49, "MacBook Air M3 13 inch 16GB/256GB Chính Hãng VN/A", "MBA-M3-256-SLV", "16GB/256GB - Bạc Titan", "16GB / 256GB", "Bạc Titan", "#cbd5e1", 26990000L, 14, "/uploads/products/laptop-macbook-m3.jpg", true),
                VariantSeed.ofName(49, "MacBook Air M3 13 inch 16GB/256GB Chính Hãng VN/A", "MBA-M3-256-MID", "16GB/256GB - Đêm Xanh Thẳm", "16GB / 256GB", "Đêm Xanh Thẳm", "#1e293b", 27290000L, 12, "/uploads/products/laptop-macbook-m3.jpg", false),
                VariantSeed.ofName(49, "MacBook Air M3 13 inch 16GB/256GB Chính Hãng VN/A", "MBA-M3-512-SLV", "16GB/512GB - Bạc Titan", "16GB / 512GB", "Bạc Titan", "#cbd5e1", 31990000L, 10, "/uploads/products/laptop-macbook-m3.jpg", false),
                VariantSeed.ofName(49, "MacBook Air M3 13 inch 16GB/256GB Chính Hãng VN/A", "MBA-M3-512-GRY", "16GB/512GB - Xám Không Gian", "16GB / 512GB", "Xám Không Gian", "#475569", 31990000L, 9, "/uploads/products/laptop-macbook-m3.jpg", false),

                // SP 50: ASUS Zenbook 14 OLED AI
                VariantSeed.ofName(50, "Laptop ASUS Zenbook 14 OLED AI Core Ultra 5", "ASU-ZB14-512-SLV", "16GB/512GB - Bạc Sương", "16GB / 512GB", "Bạc Sương", "#94a3b8", 24490000L, 12, "/uploads/products/laptop-asus-zenbook.jpg", true),
                VariantSeed.ofName(50, "Laptop ASUS Zenbook 14 OLED AI Core Ultra 5", "ASU-ZB14-512-BLU", "16GB/512GB - Xanh Đen", "16GB / 512GB", "Xanh Đen", "#1e293b", 24890000L, 10, "/uploads/products/laptop-asus-zenbook.jpg", false),
                VariantSeed.ofName(50, "Laptop ASUS Zenbook 14 OLED AI Core Ultra 5", "ASU-ZB14-1TB-SLV", "32GB/1TB - Bạc Sương", "32GB / 1TB", "Bạc Sương", "#94a3b8", 28990000L, 8, "/uploads/products/laptop-asus-zenbook.jpg", false),
                VariantSeed.ofName(50, "Laptop ASUS Zenbook 14 OLED AI Core Ultra 5", "ASU-ZB14-1TB-BLU", "32GB/1TB - Xanh Đen", "32GB / 1TB", "Xanh Đen", "#1e293b", 29290000L, 7, "/uploads/products/laptop-asus-zenbook.jpg", false),

                // SP 51: Lenovo Legion Slim 5 RTX 4060
                VariantSeed.ofName(51, "Laptop Gaming Lenovo Legion Slim 5 RTX 4060 16 inch", "LNV-LG5-512-GRY", "16GB/512GB - Xám Bão", "16GB / 512GB", "Xám Bão", "#475569", 33990000L, 10, "/uploads/products/laptop-lenovo-legion.jpg", true),
                VariantSeed.ofName(51, "Laptop Gaming Lenovo Legion Slim 5 RTX 4060 16 inch", "LNV-LG5-512-BLK", "16GB/512GB - Đen Carbon", "16GB / 512GB", "Đen Carbon", "#18181b", 34290000L, 8, "/uploads/products/laptop-lenovo-legion.jpg", false),
                VariantSeed.ofName(51, "Laptop Gaming Lenovo Legion Slim 5 RTX 4060 16 inch", "LNV-LG5-1TB-GRY", "32GB/1TB - Xám Bão", "32GB / 1TB", "Xám Bão", "#475569", 37990000L, 7, "/uploads/products/laptop-lenovo-legion.jpg", false),
                VariantSeed.ofName(51, "Laptop Gaming Lenovo Legion Slim 5 RTX 4060 16 inch", "LNV-LG5-1TB-BLK", "32GB/1TB - Đen Carbon", "32GB / 1TB", "Đen Carbon", "#18181b", 38490000L, 6, "/uploads/products/laptop-lenovo-legion.jpg", false),

                // SP 52: Màn Hình 4K LG UltraFine Pro
                VariantSeed.ofName(52, "Màn Hình Đồ Họa 4K UHD 27 inch LG UltraFine Pro USB-C", "LG-MN27-SLV", "27 inch 4K - Bạc Titan", "27 inch 4K", "Bạc Titan", "#cbd5e1", 9490000L, 14, "/uploads/products/monitor-lg-4k.jpg", true),
                VariantSeed.ofName(52, "Màn Hình Đồ Họa 4K UHD 27 inch LG UltraFine Pro USB-C", "LG-MN27-BLK", "27 inch 4K - Đen Nhám", "27 inch 4K", "Đen Nhám", "#18181b", 9690000L, 12, "/uploads/products/monitor-lg-4k.jpg", false),
                VariantSeed.ofName(52, "Màn Hình Đồ Họa 4K UHD 27 inch LG UltraFine Pro USB-C", "LG-MN32-SLV", "32 inch 4K - Bạc Titan", "32 inch 4K", "Bạc Titan", "#cbd5e1", 13490000L, 8, "/uploads/products/monitor-lg-4k.jpg", false),
                VariantSeed.ofName(52, "Màn Hình Đồ Họa 4K UHD 27 inch LG UltraFine Pro USB-C", "LG-MN32-BLK", "32 inch 4K - Đen Nhám", "32 inch 4K", "Đen Nhám", "#18181b", 13790000L, 7, "/uploads/products/monitor-lg-4k.jpg", false),

                // SP 53: iPhone 16 Pro Max VN/A
                VariantSeed.ofName(53, "iPhone 16 Pro Max Chính Hãng VN/A", "IP16PM-256-DES", "256GB - Titan Sa Mạc", "256GB", "Titan Sa Mạc", "#c2a88d", 31990000L, 18, "/uploads/products/phone-iphone16-promax.jpg", true),
                VariantSeed.ofName(53, "iPhone 16 Pro Max Chính Hãng VN/A", "IP16PM-256-BLK", "256GB - Titan Đen", "256GB", "Titan Đen", "#18181b", 31990000L, 15, "/uploads/products/phone-iphone16-promax.jpg", false),
                VariantSeed.ofName(53, "iPhone 16 Pro Max Chính Hãng VN/A", "IP16PM-512-DES", "512GB - Titan Sa Mạc", "512GB", "Titan Sa Mạc", "#c2a88d", 37990000L, 10, "/uploads/products/phone-iphone16-promax.jpg", false),
                VariantSeed.ofName(53, "iPhone 16 Pro Max Chính Hãng VN/A", "IP16PM-1TB-NAT", "1TB - Titan Tự Nhiên", "1TB", "Titan Tự Nhiên", "#94a3b8", 43990000L, 6, "/uploads/products/phone-iphone16-promax.jpg", false),

                // SP 54: Samsung Galaxy S25 Ultra 5G AI
                VariantSeed.ofName(54, "Samsung Galaxy S25 Ultra 5G AI Chính Hãng", "S25U-256-SLV", "256GB - Titan Bạc Xanh", "256GB", "Titan Bạc Xanh", "#94a3b8", 29990000L, 16, "/uploads/products/phone-samsung-s25ultra.jpg", true),
                VariantSeed.ofName(54, "Samsung Galaxy S25 Ultra 5G AI Chính Hãng", "S25U-256-BLK", "256GB - Titan Đen", "256GB", "Titan Đen", "#18181b", 29990000L, 14, "/uploads/products/phone-samsung-s25ultra.jpg", false),
                VariantSeed.ofName(54, "Samsung Galaxy S25 Ultra 5G AI Chính Hãng", "S25U-512-SLV", "512GB - Titan Bạc Xanh", "512GB", "Titan Bạc Xanh", "#94a3b8", 33990000L, 10, "/uploads/products/phone-samsung-s25ultra.jpg", false),
                VariantSeed.ofName(54, "Samsung Galaxy S25 Ultra 5G AI Chính Hãng", "S25U-512-GRY", "512GB - Titan Xám", "512GB", "Titan Xám", "#475569", 33990000L, 9, "/uploads/products/phone-samsung-s25ultra.jpg", false),

                // SP 55: Xiaomi 15 Ultra 5G Leica
                VariantSeed.ofName(55, "Xiaomi 15 Ultra 5G Camera Leica Chính Hãng", "MI15U-512-BLK", "16GB/512GB - Đen Nhám", "16GB / 512GB", "Đen Nhám", "#18181b", 27490000L, 14, "/uploads/products/phone-xiaomi15-ultra.jpg", true),
                VariantSeed.ofName(55, "Xiaomi 15 Ultra 5G Camera Leica Chính Hãng", "MI15U-512-WHT", "16GB/512GB - Trắng Sứ", "16GB / 512GB", "Trắng Sứ", "#f8fafc", 27490000L, 12, "/uploads/products/phone-xiaomi15-ultra.jpg", false),
                VariantSeed.ofName(55, "Xiaomi 15 Ultra 5G Camera Leica Chính Hãng", "MI15U-1TB-BLK", "16GB/1TB - Đen Nhám", "16GB / 1TB", "Đen Nhám", "#18181b", 30990000L, 8, "/uploads/products/phone-xiaomi15-ultra.jpg", false),
                VariantSeed.ofName(55, "Xiaomi 15 Ultra 5G Camera Leica Chính Hãng", "MI15U-1TB-SLV", "16GB/1TB - Bạc Chrome", "16GB / 1TB", "Bạc Chrome", "#cbd5e1", 31490000L, 7, "/uploads/products/phone-xiaomi15-ultra.jpg", false),

                // SP 56: iPad Air M2 11 inch
                VariantSeed.ofName(56, "iPad Air M2 11 inch Wi-Fi Chính Hãng Apple VN", "IPA-M2-128-GRY", "128GB Wi-Fi - Xám Không Gian", "128GB Wi-Fi", "Xám Không Gian", "#475569", 15990000L, 14, "/uploads/products/tablet-ipad-air.jpg", true),
                VariantSeed.ofName(56, "iPad Air M2 11 inch Wi-Fi Chính Hãng Apple VN", "IPA-M2-128-SLV", "128GB Wi-Fi - Bạc Ánh Sao", "128GB Wi-Fi", "Bạc Ánh Sao", "#cbd5e1", 15990000L, 12, "/uploads/products/tablet-ipad-air.jpg", false),
                VariantSeed.ofName(56, "iPad Air M2 11 inch Wi-Fi Chính Hãng Apple VN", "IPA-M2-256-GRY", "256GB Wi-Fi - Xám Không Gian", "256GB Wi-Fi", "Xám Không Gian", "#475569", 18490000L, 10, "/uploads/products/tablet-ipad-air.jpg", false),
                VariantSeed.ofName(56, "iPad Air M2 11 inch Wi-Fi Chính Hãng Apple VN", "IPA-M2-256-5G", "256GB 5G - Xám Không Gian", "256GB 5G", "Xám Không Gian", "#475569", 21990000L, 7, "/uploads/products/tablet-ipad-air.jpg", false),

                // SP 57: AirPods Max USB-C
                VariantSeed.ofName(57, "Tai Nghe Chụp Tai Chống Ồn Cao Cấp AirPods Max USB-C", "APM-USBC-MID", "Bản USB-C - Đêm Xanh Thẳm", "Bản USB-C", "Đêm Xanh Thẳm", "#1e293b", 12990000L, 12, "/uploads/products/headphone-airpods-max.jpg", true),
                VariantSeed.ofName(57, "Tai Nghe Chụp Tai Chống Ồn Cao Cấp AirPods Max USB-C", "APM-USBC-SLV", "Bản USB-C - Bạc Ánh Sao", "Bản USB-C", "Bạc Ánh Sao", "#cbd5e1", 12990000L, 10, "/uploads/products/headphone-airpods-max.jpg", false),
                VariantSeed.ofName(57, "Tai Nghe Chụp Tai Chống Ồn Cao Cấp AirPods Max USB-C", "APM-USBC-GRY", "Bản USB-C - Xám Không Gian", "Bản USB-C", "Xám Không Gian", "#475569", 13190000L, 9, "/uploads/products/headphone-airpods-max.jpg", false),
                VariantSeed.ofName(57, "Tai Nghe Chụp Tai Chống Ồn Cao Cấp AirPods Max USB-C", "APM-PRO-MID", "Kèm Hộp Bảo Vệ - Đêm Xanh Thẳm", "Kèm Hộp Bảo Vệ", "Đêm Xanh Thẳm", "#1e293b", 13590000L, 8, "/uploads/products/headphone-airpods-max.jpg", false),

                // SP 58: AirPods Pro 2 USB-C
                VariantSeed.ofName(58, "Tai Nghe AirPods Pro 2 USB-C Chống Ồn Chủ Động", "APP2-USBC-WHT", "Bản MagSafe USB-C - Trắng Sứ", "Bản MagSafe USB-C", "Trắng Sứ", "#f8fafc", 5690000L, 25, "/uploads/products/earbuds-airpods-pro2.jpg", true),
                VariantSeed.ofName(58, "Tai Nghe AirPods Pro 2 USB-C Chống Ồn Chủ Động", "APP2-CASE-WHT", "Kèm Ốp Silicone - Trắng Sứ", "Kèm Ốp Silicone", "Trắng Sứ", "#f8fafc", 5990000L, 18, "/uploads/products/earbuds-airpods-pro2.jpg", false),
                VariantSeed.ofName(58, "Tai Nghe AirPods Pro 2 USB-C Chống Ồn Chủ Động", "APP2-CARE-WHT", "Kèm AppleCare+ - Trắng Sứ", "Kèm AppleCare+", "Trắng Sứ", "#f8fafc", 6490000L, 14, "/uploads/products/earbuds-airpods-pro2.jpg", false),

                // SP 59: Apple HomePod Gen 2
                VariantSeed.ofName(59, "Loa Thông Minh Apple HomePod Thế Hệ 2 Âm Thanh Không Gian", "HPD2-MID", "Tiêu Chuẩn - Đêm Xanh Thẳm", "Tiêu Chuẩn", "Đêm Xanh Thẳm", "#18181b", 7490000L, 14, "/uploads/products/speaker-apple-homepod.jpg", true),
                VariantSeed.ofName(59, "Loa Thông Minh Apple HomePod Thế Hệ 2 Âm Thanh Không Gian", "HPD2-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 7490000L, 12, "/uploads/products/speaker-apple-homepod.jpg", false),
                VariantSeed.ofName(59, "Loa Thông Minh Apple HomePod Thế Hệ 2 Âm Thanh Không Gian", "HPD2-DUO-MID", "Bộ Đôi Stereo 2 Loa - Đêm Xanh Thẳm", "Bộ Đôi Stereo", "Đêm Xanh Thẳm", "#18181b", 14490000L, 6, "/uploads/products/speaker-apple-homepod.jpg", false),

                // SP 60: JBL Charge 5 Pro
                VariantSeed.ofName(60, "Loa Bluetooth Di Động Chống Nước JBL Charge 5 Pro", "JBL-CH5-BLK", "Tiêu Chuẩn - Đen Carbon", "Tiêu Chuẩn", "Đen Carbon", "#18181b", 3490000L, 20, "/uploads/products/speaker-jbl-charge.jpg", true),
                VariantSeed.ofName(60, "Loa Bluetooth Di Động Chống Nước JBL Charge 5 Pro", "JBL-CH5-GRY", "Tiêu Chuẩn - Xám Titan", "Tiêu Chuẩn", "Xám Titan", "#475569", 3590000L, 16, "/uploads/products/speaker-jbl-charge.jpg", false),
                VariantSeed.ofName(60, "Loa Bluetooth Di Động Chống Nước JBL Charge 5 Pro", "JBL-CH5-BAG-BLK", "Kèm Túi Chống Sốc - Đen Carbon", "Kèm Túi Chống Sốc", "Đen Carbon", "#18181b", 3790000L, 14, "/uploads/products/speaker-jbl-charge.jpg", false),

                // SP 61: Samsung The Freestyle Gen 2
                VariantSeed.ofName(61, "Máy Chiếu Thông Minh Samsung The Freestyle Gen 2 Full HD", "SAM-FS2-WHT", "Chỉ Máy - Trắng Sứ", "Chỉ Máy", "Trắng Sứ", "#f8fafc", 14990000L, 12, "/uploads/products/projector-samsung-freestyle.jpg", true),
                VariantSeed.ofName(61, "Máy Chiếu Thông Minh Samsung The Freestyle Gen 2 Full HD", "SAM-FS2-BAT-WHT", "Kèm Pin Di Động - Trắng Sứ", "Kèm Pin Di Động", "Trắng Sứ", "#f8fafc", 17490000L, 8, "/uploads/products/projector-samsung-freestyle.jpg", false),
                VariantSeed.ofName(61, "Máy Chiếu Thông Minh Samsung The Freestyle Gen 2 Full HD", "SAM-FS2-SCR-GRY", "Kèm Màn Chiếu 100\" - Xám Titan", "Kèm Màn Chiếu 100\"", "Xám Titan", "#64748b", 16290000L, 8, "/uploads/products/projector-samsung-freestyle.jpg", false),

                // SP 62: Xiaomi Smart Projector Pro 2
                VariantSeed.ofName(62, "Máy Chiếu Laser 4K Xiaomi Smart Projector Pro 2", "MI-PRJ2-WHT", "Tiêu Chuẩn - Trắng Sứ", "Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 18990000L, 10, "/uploads/products/projector-xiaomi-4k.jpg", true),
                VariantSeed.ofName(62, "Máy Chiếu Laser 4K Xiaomi Smart Projector Pro 2", "MI-PRJ2-GRY", "Tiêu Chuẩn - Xám Bạc", "Tiêu Chuẩn", "Xám Bạc", "#94a3b8", 19290000L, 8, "/uploads/products/projector-xiaomi-4k.jpg", false),
                VariantSeed.ofName(62, "Máy Chiếu Laser 4K Xiaomi Smart Projector Pro 2", "MI-PRJ2-PRO-WHT", "Kèm Màn Chiếu Quang Học - Trắng Sứ", "Kèm Màn Quang Học", "Trắng Sứ", "#f8fafc", 22490000L, 6, "/uploads/products/projector-xiaomi-4k.jpg", false),

                // SP 63: PlayStation 5 Slim
                VariantSeed.ofName(63, "Máy Chơi Game Sony PlayStation 5 Slim Chính Hãng", "SNY-PS5-DIG-WHT", "Bản Digital 1TB - Trắng Sứ", "Bản Digital 1TB", "Trắng Sứ", "#f8fafc", 11990000L, 14, "/uploads/products/console-ps5-slim.jpg", false),
                VariantSeed.ofName(63, "Máy Chơi Game Sony PlayStation 5 Slim Chính Hãng", "SNY-PS5-STD-WHT", "Bản Ổ Đĩa 1TB - Trắng Sứ", "Bản Ổ Đĩa 1TB", "Trắng Sứ", "#f8fafc", 13490000L, 15, "/uploads/products/console-ps5-slim.jpg", true),
                VariantSeed.ofName(63, "Máy Chơi Game Sony PlayStation 5 Slim Chính Hãng", "SNY-PS5-DUO-WHT", "Bản Ổ Đĩa + 2 Tay Cầm - Trắng Sứ", "Bản Đĩa + 2 Tay Cầm", "Trắng Sứ", "#f8fafc", 15290000L, 10, "/uploads/products/console-ps5-slim.jpg", false),

                // SP 64: Anker Nebula Capsule 3 Laser
                VariantSeed.ofName(64, "Máy Chiếu Mini Di Động Anker Nebula Capsule 3 Laser", "ANK-CAP3-BLK", "Tiêu Chuẩn - Đen Carbon", "Tiêu Chuẩn", "Đen Carbon", "#18181b", 15490000L, 12, "/uploads/products/projector-anker-capsule.jpg", true),
                VariantSeed.ofName(64, "Máy Chiếu Mini Di Động Anker Nebula Capsule 3 Laser", "ANK-CAP3-TRI-BLK", "Kèm Chân Tripod - Đen Carbon", "Kèm Chân Tripod", "Đen Carbon", "#18181b", 16490000L, 9, "/uploads/products/projector-anker-capsule.jpg", false),
                VariantSeed.ofName(64, "Máy Chiếu Mini Di Động Anker Nebula Capsule 3 Laser", "ANK-CAP3-BAG-GRY", "Kèm Hộp Du Lịch - Xám Titan", "Kèm Hộp Du Lịch", "Xám Titan", "#475569", 16190000L, 8, "/uploads/products/projector-anker-capsule.jpg", false),

                // SP 65: Máy Nước Nóng Panasonic DH-4RP1VW
                VariantSeed.ofName(65, "Máy Nước Nóng Trực Tiếp Panasonic DH-4RP1VW Có Bơm Trợ Lực", "PAN-WH-PUMP-WHT", "Có Bơm Trợ Lực 4500W - Trắng Sứ", "Có Bơm Trợ Lực", "Trắng Sứ", "#f8fafc", 3890000L, 18, "/uploads/products/waterheater-panasonic.jpg", true),
                VariantSeed.ofName(65, "Máy Nước Nóng Trực Tiếp Panasonic DH-4RP1VW Có Bơm Trợ Lực", "PAN-WH-STD-WHT", "Không Bơm 4500W - Trắng Sứ", "Không Bơm", "Trắng Sứ", "#f8fafc", 2890000L, 16, "/uploads/products/waterheater-panasonic.jpg", false),
                VariantSeed.ofName(65, "Máy Nước Nóng Trực Tiếp Panasonic DH-4RP1VW Có Bơm Trợ Lực", "PAN-WH-PUMP-BLK", "Có Bơm Trợ Lực 4500W - Đen Nhám", "Có Bơm Trợ Lực", "Đen Nhám", "#18181b", 4090000L, 12, "/uploads/products/waterheater-panasonic.jpg", false),

                // SP 66: Bình Nóng Lạnh Ariston Slim2 Lux Wi-Fi
                VariantSeed.ofName(66, "Bình Nóng Lạnh Gián Tiếp Ariston 30 Lít Slim2 Lux Wi-Fi", "ARS-SL2-20-WHT", "20 Lít Wi-Fi - Trắng Bạc", "20 Lít", "Trắng Bạc", "#e2e8f0", 3790000L, 14, "/uploads/products/waterheater-ariston.jpg", false),
                VariantSeed.ofName(66, "Bình Nóng Lạnh Gián Tiếp Ariston 30 Lít Slim2 Lux Wi-Fi", "ARS-SL2-30-WHT", "30 Lít Wi-Fi - Trắng Bạc", "30 Lít", "Trắng Bạc", "#e2e8f0", 4290000L, 16, "/uploads/products/waterheater-ariston.jpg", true),
                VariantSeed.ofName(66, "Bình Nóng Lạnh Gián Tiếp Ariston 30 Lít Slim2 Lux Wi-Fi", "ARS-SL2-30-BLK", "30 Lít Wi-Fi - Đen Gương", "30 Lít", "Đen Gương", "#18181b", 4590000L, 10, "/uploads/products/waterheater-ariston.jpg", false),

                // SP 67: Nắp Bồn Cầu Điện Tử Toto Washlet
                VariantSeed.ofName(67, "Nắp Bồn Cầu Điện Tử Thông Minh Toto Washlet TCF23410AAA", "TOT-WL-STD-WHT", "Bản Tiêu Chuẩn - Trắng Sứ", "Bản Tiêu Chuẩn", "Trắng Sứ", "#ffffff", 12990000L, 10, "/uploads/products/bidet-toto-washlet.jpg", true),
                VariantSeed.ofName(67, "Nắp Bồn Cầu Điện Tử Thông Minh Toto Washlet TCF23410AAA", "TOT-WL-PRO-WHT", "Bản Remote Rời Khử Mùi - Trắng Sứ", "Bản Remote Rời", "Trắng Sứ", "#ffffff", 15990000L, 8, "/uploads/products/bidet-toto-washlet.jpg", false),
                VariantSeed.ofName(67, "Nắp Bồn Cầu Điện Tử Thông Minh Toto Washlet TCF23410AAA", "TOT-WL-INS-WHT", "Kèm Gói Lắp Đặt Tận Nhà - Trắng Sứ", "Kèm Gói Lắp Đặt", "Trắng Sứ", "#ffffff", 13490000L, 8, "/uploads/products/bidet-toto-washlet.jpg", false),

                // SP 68: Đèn Sưởi Nhà Tắm Yeelight Pro
                VariantSeed.ofName(68, "Đèn Sưởi Nhà Tắm Thông Minh Xiaomi Yeelight Smart Bath Heater Pro", "YEL-BH-PRO-WHT", "8 Chế Độ Sưởi Hút Ẩm - Trắng Sứ", "8 Chế Độ Pro", "Trắng Sứ", "#f8fafc", 3690000L, 16, "/uploads/products/bathheater-yeelight.jpg", true),
                VariantSeed.ofName(68, "Đèn Sưởi Nhà Tắm Thông Minh Xiaomi Yeelight Smart Bath Heater Pro", "YEL-BH-STD-WHT", "Bản Tiêu Chuẩn - Trắng Sứ", "Bản Tiêu Chuẩn", "Trắng Sứ", "#f8fafc", 2990000L, 14, "/uploads/products/bathheater-yeelight.jpg", false),
                VariantSeed.ofName(68, "Đèn Sưởi Nhà Tắm Thông Minh Xiaomi Yeelight Smart Bath Heater Pro", "YEL-BH-INS-WHT", "Kèm Công Tắc Bluetooth - Trắng Sứ", "Kèm Công Tắc Rời", "Trắng Sứ", "#f8fafc", 3990000L, 10, "/uploads/products/bathheater-yeelight.jpg", false),

                // SP 69: Máy Sấy Tóc Dyson Supersonic HD15
                VariantSeed.ofName(69, "Máy Sấy Tóc Ion Âm Dyson Supersonic HD15 Chính Hãng", "DYS-HD15-GRY", "Bản 4 Đầu Sấy - Xám Niken", "Bản 4 Đầu Sấy", "Xám Niken", "#64748b", 11990000L, 12, "/uploads/products/hairdryer-dyson-hd15.jpg", true),
                VariantSeed.ofName(69, "Máy Sấy Tóc Ion Âm Dyson Supersonic HD15 Chính Hãng", "DYS-HD15-BLK", "Bản 4 Đầu Sấy - Đen Than Chì", "Bản 4 Đầu Sấy", "Đen Than Chì", "#18181b", 12290000L, 10, "/uploads/products/hairdryer-dyson-hd15.jpg", false),
                VariantSeed.ofName(69, "Máy Sấy Tóc Ion Âm Dyson Supersonic HD15 Chính Hãng", "DYS-HD15-STD-SLV", "Kèm Giá Đỡ Từ Tính - Bạc Titan", "Kèm Giá Đỡ", "Bạc Titan", "#cbd5e1", 13290000L, 8, "/uploads/products/hairdryer-dyson-hd15.jpg", false),

                // SP 70: Bàn Chải Điện Oral-B iO Series 9
                VariantSeed.ofName(70, "Bàn Chải Điện Thông Minh Oral-B iO Series 9 AI", "ORB-IO9-BLK", "Tiêu Chuẩn - Đen Onyx", "Tiêu Chuẩn", "Đen Onyx", "#18181b", 5490000L, 16, "/uploads/products/toothbrush-oralb-io9.jpg", true),
                VariantSeed.ofName(70, "Bàn Chải Điện Thông Minh Oral-B iO Series 9 AI", "ORB-IO9-WHT", "Tiêu Chuẩn - Trắng Alabaster", "Tiêu Chuẩn", "Trắng Alabaster", "#f8fafc", 5490000L, 14, "/uploads/products/toothbrush-oralb-io9.jpg", false),
                VariantSeed.ofName(70, "Bàn Chải Điện Thông Minh Oral-B iO Series 9 AI", "ORB-IO9-PRO-BLK", "Kèm 4 Đầu Thay Thế - Đen Onyx", "Kèm 4 Đầu Thay", "Đen Onyx", "#18181b", 6290000L, 12, "/uploads/products/toothbrush-oralb-io9.jpg", false),

                // SP 71: Máy Cạo Râu Philips Series 9000
                VariantSeed.ofName(71, "Máy Cạo Râu Điện Philips Series 9000 SkinIQ Chống Nước", "PHL-S9K-POD-BLK", "Kèm Trạm Rửa Pod - Đen Carbon", "Kèm Trạm Rửa Pod", "Đen Carbon", "#18181b", 6290000L, 14, "/uploads/products/shaver-philips-s9000.jpg", true),
                VariantSeed.ofName(71, "Máy Cạo Râu Điện Philips Series 9000 SkinIQ Chống Nước", "PHL-S9K-STD-SLV", "Chỉ Máy - Bạc Chrome", "Chỉ Máy", "Bạc Chrome", "#94a3b8", 5290000L, 12, "/uploads/products/shaver-philips-s9000.jpg", false),
                VariantSeed.ofName(71, "Máy Cạo Râu Điện Philips Series 9000 SkinIQ Chống Nước", "PHL-S9K-PRO-GRY", "Bản Prestige - Xám Titan", "Bản Prestige", "Xám Titan", "#475569", 7490000L, 10, "/uploads/products/shaver-philips-s9000.jpg", false),

                // SP 72: Bàn Ủi Hơi Nước Đứng Philips All-in-One 8500
                VariantSeed.ofName(72, "Bàn Ủi Hơi Nước Đứng Philips All-in-One 8500 Series", "PHL-ST85-BEI", "2200W Cầu Là Đa Góc - Kem Sữa", "2200W Cầu Là Đa Góc", "Kem Sữa", "#d6cfc4", 4690000L, 14, "/uploads/products/steamer-philips-8500.jpg", true),
                VariantSeed.ofName(72, "Bàn Ủi Hơi Nước Đứng Philips All-in-One 8500 Series", "PHL-ST85-BLK", "2200W Cầu Là Đa Góc - Đen Nhám", "2200W Cầu Là Đa Góc", "Đen Nhám", "#18181b", 4890000L, 12, "/uploads/products/steamer-philips-8500.jpg", false),
                VariantSeed.ofName(72, "Bàn Ủi Hơi Nước Đứng Philips All-in-One 8500 Series", "PHL-ST85-STD-BEI", "2000W Tiêu Chuẩn - Kem Sữa", "2000W Tiêu Chuẩn", "Kem Sữa", "#d6cfc4", 3990000L, 10, "/uploads/products/steamer-philips-8500.jpg", false)
        );
    }
}
