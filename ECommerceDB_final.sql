-- =============================================================================
-- FLAREHUB E-COMMERCE DATABASE EXPORT (SQL SERVER)
-- Hệ thống thương mại điện tử Điện Máy & Smart Home FlareHub
-- Ngày xuất bản: 2026-11-22 20:03:46
-- Bản quyền: © 2026 FlareHub Retail Platform
-- =============================================================================
-- THÔNG TIN TÀI KHOẢN ĐĂNG NHẬP MẪU:
-- 1. Quản trị viên (ADMIN):
--    - Username: admin
--    - Password: admin123
-- 2. Khách hàng (CUSTOMER) - Tất cả mật khẩu đều là: 123456
--    - Username: hien   | Họ tên: Trịnh Khắc Hiền (Hà Nội)
--    - Username: nhi    | Họ tên: Trịnh Thảo Nhi (TP.HCM)
--    - Username: hoang  | Họ tên: Hoàng Văn Nam (TP.HCM)
--    - Username: linh   | Họ tên: Vũ Thùy Linh (Hà Nội)
--    - Username: Minh   | Họ tên: Giang Minh (Đà Nẵng)
-- =============================================================================

USE master;
GO

IF NOT EXISTS (SELECT name FROM sys.databases WHERE name = N'ECommerceDB')
BEGIN
    CREATE DATABASE [ECommerceDB] COLLATE Vietnamese_CI_AS;
END
GO

USE [ECommerceDB];
GO

-- =============================================================================
-- 1. XÓA CÁC BẢNG CŨ (NẾU ĐÃ TỒN TẠI)
-- =============================================================================
IF OBJECT_ID(N'dbo.[admin_action_logs]', N'U') IS NOT NULL DROP TABLE dbo.[admin_action_logs];
IF OBJECT_ID(N'dbo.[wishlists]', N'U') IS NOT NULL DROP TABLE dbo.[wishlists];
IF OBJECT_ID(N'dbo.[product_reviews]', N'U') IS NOT NULL DROP TABLE dbo.[product_reviews];
IF OBJECT_ID(N'dbo.[payments]', N'U') IS NOT NULL DROP TABLE dbo.[payments];
IF OBJECT_ID(N'dbo.[order_status_history]', N'U') IS NOT NULL DROP TABLE dbo.[order_status_history];
IF OBJECT_ID(N'dbo.[order_details]', N'U') IS NOT NULL DROP TABLE dbo.[order_details];
IF OBJECT_ID(N'dbo.[orders]', N'U') IS NOT NULL DROP TABLE dbo.[orders];
IF OBJECT_ID(N'dbo.[product_images]', N'U') IS NOT NULL DROP TABLE dbo.[product_images];
IF OBJECT_ID(N'dbo.[product_variants]', N'U') IS NOT NULL DROP TABLE dbo.[product_variants];
IF OBJECT_ID(N'dbo.[products]', N'U') IS NOT NULL DROP TABLE dbo.[products];
IF OBJECT_ID(N'dbo.[user_addresses]', N'U') IS NOT NULL DROP TABLE dbo.[user_addresses];
IF OBJECT_ID(N'dbo.[store_settings]', N'U') IS NOT NULL DROP TABLE dbo.[store_settings];
IF OBJECT_ID(N'dbo.[vouchers]', N'U') IS NOT NULL DROP TABLE dbo.[vouchers];
IF OBJECT_ID(N'dbo.[users]', N'U') IS NOT NULL DROP TABLE dbo.[users];
IF OBJECT_ID(N'dbo.[categories]', N'U') IS NOT NULL DROP TABLE dbo.[categories];
GO

-- =============================================================================
-- 2. KHỞI TẠO CẤU TRÚC BẢNG (DDL)
-- =============================================================================
-- Bảng Danh mục ngành hàng
CREATE TABLE dbo.categories (
    categoryid INT IDENTITY(1,1) PRIMARY KEY,
    category_name NVARCHAR(100) NOT NULL
);

-- Bảng Người dùng
CREATE TABLE dbo.users (
    userid INT IDENTITY(1,1) PRIMARY KEY,
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    full_name NVARCHAR(100),
    email VARCHAR(100),
    phone VARCHAR(255),
    role VARCHAR(255) NOT NULL DEFAULT 'CUSTOMER',
    is_active BIT NOT NULL DEFAULT 1,
    created_date DATETIME2 DEFAULT GETDATE(),
    deletion_reason NVARCHAR(255),
    deletion_requested BIT DEFAULT 0,
    deletion_requested_date DATETIME2,
    email_verified BIT DEFAULT 1,
    email_verify_code VARCHAR(255),
    email_verify_expiry DATETIME2,
    phone_verified BIT DEFAULT 1,
    phone_verify_code VARCHAR(255),
    phone_verify_expiry DATETIME2,
    lock_reason NVARCHAR(255),
    locked_until DATETIME2
);

-- Bảng Mã giảm giá (Vouchers)
CREATE TABLE dbo.vouchers (
    voucherid INT IDENTITY(1,1) PRIMARY KEY,
    code VARCHAR(255) NOT NULL UNIQUE,
    discount_type VARCHAR(255) NOT NULL,
    discount_value NUMERIC(18,2) NOT NULL,
    min_order_amount NUMERIC(18,2),
    max_discount NUMERIC(18,2),
    quantity INT NOT NULL,
    used_count INT NOT NULL DEFAULT 0,
    start_date DATETIME2,
    end_date DATETIME2,
    active BIT NOT NULL DEFAULT 1
);

-- Bảng Cài đặt Cửa hàng & Bản đồ Google Maps
CREATE TABLE dbo.store_settings (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    store_name NVARCHAR(255) NOT NULL,
    address NVARCHAR(500) NOT NULL,
    phone NVARCHAR(100),
    email VARCHAR(100),
    opening_hours NVARCHAR(200),
    map_embed_url NVARCHAR(MAX),
    updated_at DATETIME2
);

-- Bảng Sổ địa chỉ người dùng
CREATE TABLE dbo.user_addresses (
    address_id INT IDENTITY(1,1) PRIMARY KEY,
    user_id INT NOT NULL,
    recipient_name NVARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    detail_address NVARCHAR(300) NOT NULL,
    address_label NVARCHAR(50),
    is_default BIT DEFAULT 0,
    created_at DATETIME2 DEFAULT GETDATE(),
    CONSTRAINT FK_user_addresses_users FOREIGN KEY (user_id) REFERENCES dbo.users(userid) ON DELETE CASCADE
);

-- Bảng Sản phẩm
CREATE TABLE dbo.products (
    productid INT IDENTITY(1,1) PRIMARY KEY,
    name NVARCHAR(200) NOT NULL,
    price NUMERIC(18,2) NOT NULL,
    stock INT NOT NULL DEFAULT 0,
    description NVARCHAR(MAX),
    imageurl VARCHAR(255),
    categoryid INT,
    created_date DATETIME2 DEFAULT GETDATE(),
    updated_date DATETIME2,
    CONSTRAINT FK_products_categories FOREIGN KEY (categoryid) REFERENCES dbo.categories(categoryid)
);

-- Bảng Biến thể sản phẩm
CREATE TABLE dbo.product_variants (
    variantid INT IDENTITY(1,1) PRIMARY KEY,
    productid INT NOT NULL,
    sku VARCHAR(255) NOT NULL,
    variant_name NVARCHAR(100) NOT NULL,
    attribute_size NVARCHAR(50),
    attribute_color NVARCHAR(50),
    color_hex VARCHAR(20),
    price NUMERIC(18,2) NOT NULL,
    stock INT NOT NULL DEFAULT 0,
    image_url VARCHAR(255),
    is_default BIT DEFAULT 0,
    CONSTRAINT FK_product_variants_products FOREIGN KEY (productid) REFERENCES dbo.products(productid) ON DELETE CASCADE
);

-- Bảng Thư viện ảnh sản phẩm
CREATE TABLE dbo.product_images (
    imageid INT IDENTITY(1,1) PRIMARY KEY,
    productid INT NOT NULL,
    image_url VARCHAR(255) NOT NULL,
    display_order INT DEFAULT 0,
    is_primary BIT DEFAULT 0,
    CONSTRAINT FK_product_images_products FOREIGN KEY (productid) REFERENCES dbo.products(productid) ON DELETE CASCADE
);

-- Bảng Đơn hàng
CREATE TABLE dbo.orders (
    orderid INT IDENTITY(1,1) PRIMARY KEY,
    userid INT,
    total_amount NUMERIC(18,2) NOT NULL,
    status VARCHAR(255) NOT NULL DEFAULT 'PENDING',
    shipping_address NVARCHAR(500),
    order_date DATETIME2 DEFAULT GETDATE(),
    voucherid INT,
    discount_amount NUMERIC(18,2) DEFAULT 0,
    CONSTRAINT FK_orders_users FOREIGN KEY (userid) REFERENCES dbo.users(userid),
    CONSTRAINT FK_orders_vouchers FOREIGN KEY (voucherid) REFERENCES dbo.vouchers(voucherid)
);

-- Bảng Chi tiết đơn hàng
CREATE TABLE dbo.order_details (
    order_detailid INT IDENTITY(1,1) PRIMARY KEY,
    orderid INT NOT NULL,
    productid INT NOT NULL,
    quantity INT NOT NULL,
    price NUMERIC(18,2) NOT NULL,
    variantid INT,
    variant_info NVARCHAR(100),
    CONSTRAINT FK_order_details_orders FOREIGN KEY (orderid) REFERENCES dbo.orders(orderid) ON DELETE CASCADE,
    CONSTRAINT FK_order_details_products FOREIGN KEY (productid) REFERENCES dbo.products(productid)
);

-- Bảng Lịch sử trạng thái đơn hàng
CREATE TABLE dbo.order_status_history (
    history_id INT IDENTITY(1,1) PRIMARY KEY,
    orderid INT NOT NULL,
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    updated_by NVARCHAR(100),
    action_title NVARCHAR(100),
    note NVARCHAR(500),
    created_at DATETIME2 NOT NULL DEFAULT GETDATE(),
    CONSTRAINT FK_order_status_history_orders FOREIGN KEY (orderid) REFERENCES dbo.orders(orderid) ON DELETE CASCADE
);

-- Bảng Giao dịch thanh toán
CREATE TABLE dbo.payments (
    paymentid INT IDENTITY(1,1) PRIMARY KEY,
    orderid INT NOT NULL UNIQUE,
    method VARCHAR(255) NOT NULL,
    status VARCHAR(255) NOT NULL DEFAULT 'PENDING',
    transaction_code VARCHAR(255),
    payment_date DATETIME2,
    CONSTRAINT FK_payments_orders FOREIGN KEY (orderid) REFERENCES dbo.orders(orderid) ON DELETE CASCADE
);

-- Bảng Đánh giá & Bình luận sản phẩm
CREATE TABLE dbo.product_reviews (
    reviewid INT IDENTITY(1,1) PRIMARY KEY,
    userid INT NOT NULL,
    productid INT NOT NULL,
    rating INT NOT NULL,
    comment NVARCHAR(1000),
    created_date DATETIME2 NOT NULL DEFAULT GETDATE(),
    updated_date DATETIME2,
    CONSTRAINT UQ_reviews_user_product UNIQUE (userid, productid),
    CONSTRAINT FK_reviews_users FOREIGN KEY (userid) REFERENCES dbo.users(userid) ON DELETE CASCADE,
    CONSTRAINT FK_reviews_products FOREIGN KEY (productid) REFERENCES dbo.products(productid) ON DELETE CASCADE
);

-- Bảng Danh sách yêu thích (Wishlist)
CREATE TABLE dbo.wishlists (
    wishlistid INT IDENTITY(1,1) PRIMARY KEY,
    userid INT NOT NULL,
    productid INT NOT NULL,
    created_date DATETIME2 NOT NULL DEFAULT GETDATE(),
    CONSTRAINT FK_wishlists_users FOREIGN KEY (userid) REFERENCES dbo.users(userid) ON DELETE CASCADE,
    CONSTRAINT FK_wishlists_products FOREIGN KEY (productid) REFERENCES dbo.products(productid) ON DELETE CASCADE
);

-- Bảng Nhật ký thao tác quản trị viên
CREATE TABLE dbo.admin_action_logs (
    logid INT IDENTITY(1,1) PRIMARY KEY,
    admin_username VARCHAR(255),
    target_userid INT,
    target_username VARCHAR(255),
    action VARCHAR(50) NOT NULL,
    detail NVARCHAR(500),
    created_date DATETIME2 DEFAULT GETDATE()
);
GO

-- =============================================================================
-- 3. DỮ LIỆU MẪU CHUẨN HOÁ (DML)
-- =============================================================================

-- -------------------------------------------------------------
-- Dữ liệu bảng: categories (8 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[categories] ON;
GO
INSERT INTO dbo.[categories] ([categoryid], [category_name]) VALUES
(1, N'Tivi & Thiết bị nghe nhìn'),
(2, N'Tủ lạnh & Tủ đông'),
(3, N'Máy giặt & Máy sấy'),
(4, N'Điều hòa & Làm mát'),
(5, N'Robot & Thiết bị thông minh'),
(6, N'Gia dụng nhà bếp'),
(7, N'Lọc khí & Chăm sóc sức khỏe'),
(8, N'An ninh & Nhà thông minh');
GO
SET IDENTITY_INSERT dbo.[categories] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: users (6 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[users] ON;
GO
INSERT INTO dbo.[users] ([userid], [created_date], [email], [full_name], [is_active], [password], [phone], [role], [username], [deletion_reason], [deletion_requested], [deletion_requested_date], [email_verified], [email_verify_code], [email_verify_expiry], [phone_verified], [phone_verify_code], [phone_verify_expiry], [lock_reason], [locked_until]) VALUES
(7, '2026-08-22 19:35:18.160', N'ductktp00905@gmail.com', N'Trịnh Khắc Đức', 1, N'$2a$10$jRkg9RpdTIgjUQNReGAXOOl.k/U8XLSqcXL0JHohgmV50Qk65gLve', N'0927353086', N'ADMIN', N'admin', NULL, 0, NULL, 0, N'129603', '2026-11-09 11:23:48.192', 1, NULL, NULL, NULL, NULL),
(8, '2026-08-30 20:08:41.284', N'hien@gmail.com', N'Trịnh Khắc Hiền', 1, N'$2a$10$gpwJL8dTTZNog4oGVKRBuOobzBuu4CYhJz4wM8E1h/YmVnV58wVYC', N'0989061245', N'CUSTOMER', N'hien', NULL, 0, NULL, 0, N'443518', '2026-10-24 22:02:18.906', 1, NULL, NULL, NULL, NULL),
(9, '2026-09-26 20:16:39.917', N'minh@gmail.com', N'Giang Minh', 0, N'$2a$10$aQbiGa2Dv6T2JtAAHs90C.HvgJ8J7IjpK8XpASbP43p0Wi0XpmFoe', N'0989061234', N'CUSTOMER', N'Minh', NULL, 0, NULL, 0, NULL, NULL, 0, NULL, NULL, NULL, NULL),
(11, '2026-10-29 19:59:49.546', N'ttnhi1904@gmail.com', N'Trịnh Thảo Nhi', 1, N'$2a$10$95CYI89DNKUr7xEyuDJ2QeXPcNz48QZrpydkotUy.NcnLtL7w89S.', N'0358708903', N'CUSTOMER', N'nhi', NULL, 0, NULL, 0, NULL, NULL, 0, NULL, NULL, NULL, NULL),
(12, '2026-11-02 19:57:57.803', N'hoangnam@gmail.com', N'Hoàng Văn Nam', 1, N'/YmVnV58wVYC', N'0912345678', N'CUSTOMER', N'hoang', NULL, NULL, NULL, 1, NULL, NULL, 1, NULL, NULL, NULL, NULL),
(13, '2026-11-07 19:57:57.803', N'thuylinh.vu@gmail.com', N'Vũ Thùy Linh', 1, N'/YmVnV58wVYC', N'0987654321', N'CUSTOMER', N'linh', NULL, NULL, NULL, 1, NULL, NULL, 1, NULL, NULL, NULL, NULL);
GO
SET IDENTITY_INSERT dbo.[users] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: vouchers (5 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[vouchers] ON;
GO
INSERT INTO dbo.[vouchers] ([voucherid], [active], [code], [discount_type], [discount_value], [end_date], [max_discount], [min_order_amount], [quantity], [start_date], [used_count]) VALUES
(1, 1, N'GIAM10', N'PERCENT', 10.00, '2027-04-29 19:57:02.643', 2000000.00, 500000.00, 100, '2026-10-29 19:57:02.643', 2),
(2, 1, N'SALE200K', N'AMOUNT', 200000.00, '2027-04-29 19:57:02.717', NULL, 2000000.00, 50, '2026-10-29 19:57:02.717', 0),
(3, 1, N'DIENMAY500K', N'AMOUNT', 500000.00, '2027-05-22 19:57:57.803', 500000.00, 5000000.00, 100, '2026-10-22 19:57:57.803', 3),
(4, 1, N'FREESHIP', N'AMOUNT', 50000.00, '2027-05-22 19:57:57.803', 50000.00, 500000.00, 200, '2026-10-22 19:57:57.803', 15),
(5, 1, N'FLAREVIP', N'PERCENT', 15.00, '2027-05-22 19:57:57.803', 3000000.00, 10000000.00, 50, '2026-10-22 19:57:57.803', 1);
GO
SET IDENTITY_INSERT dbo.[vouchers] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: store_settings (1 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[store_settings] ON;
GO
INSERT INTO dbo.[store_settings] ([id], [address], [email], [map_embed_url], [opening_hours], [phone], [store_name], [updated_at]) VALUES
(1, N'Số 134 Nguyễn Thái Học, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', N'cskh@flarehub.vn', N'', N'08:00 - 21:30 (Cả Thứ 7, CN & Ngày lễ)', N'1800.2097 - 098.123.4567', N'FlareHub Flagship Store — TP. Hồ Chí Minh', '2026-11-22 16:18:35.249');
GO
SET IDENTITY_INSERT dbo.[store_settings] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: user_addresses (8 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[user_addresses] ON;
GO
INSERT INTO dbo.[user_addresses] ([address_id], [user_id], [recipient_name], [phone], [detail_address], [address_label], [is_default], [created_at]) VALUES
(1, 8, N'Trịnh Khắc Hiền', N'0989061245', N'Số 125 Cầu Giấy, Phường Quan Hoa, Quận Cầu Giấy, Hà Nội', N'Nhà riêng', 1, '2026-11-22 15:48:21.353'),
(2, 8, N'Trịnh Khắc Hiền', N'0989061245', N'Tầng 8, Tòa nhà FPT Tower, Số 10 Phạm Văn Bạch, Cầu Giấy, Hà Nội', N'Văn phòng', 0, '2026-11-22 15:48:21.353'),
(3, 11, N'Trịnh Thảo Nhi', N'0358708903', N'284 Nguyễn Trãi, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', N'Nhà riêng', 1, '2026-11-22 15:48:21.356'),
(4, 11, N'Trịnh Thảo Nhi', N'0358708903', N'Tòa nhà Bitexco Financial Tower, Số 2 Hải Triều, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh', N'Văn phòng', 0, '2026-11-22 15:48:21.356'),
(5, 9, N'Giang Minh', N'0989061234', N'56 Quang Trung, Phường Thạch Thang, Quận Hải Châu, Đà Nẵng', N'Nhà riêng', 1, '2026-11-22 15:48:21.356'),
(6, 12, N'Hoàng Văn Nam', N'0912345678', N'Số 45 Lê Duẩn, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh', N'Văn phòng', 1, '2026-11-22 19:57:57.803'),
(7, 12, N'Hoàng Văn Nam', N'0912345678', N'Chung cư Vinhomes Central Park, 208 Nguyễn Hữu Cảnh, Bình Thạnh, TP.HCM', N'Nhà riêng', 0, '2026-11-22 19:57:57.803'),
(8, 13, N'Vũ Thùy Linh', N'0987654321', N'Số 88 Phố Huế, Phường Ngô Thì Nhậm, Quận Hai Bà Trưng, Hà Nội', N'Nhà riêng', 1, '2026-11-22 19:57:57.803');
GO
SET IDENTITY_INSERT dbo.[user_addresses] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: products (24 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[products] ON;
GO
INSERT INTO dbo.[products] ([productid], [created_date], [description], [imageurl], [name], [price], [stock], [updated_date], [categoryid]) VALUES
(1, '2026-11-22 14:56:12.990', N'Độ phân giải 4K sắc nét gấp 4 lần Full HD, công nghệ Dynamic Crystal Color tái tạo 1 tỷ sắc màu thuần khiết, bộ xử lý Crystal 4K nâng cấp hình ảnh thông minh. Hệ điều hành Tizen OS giao diện mượt mà, hỗ trợ trợ lý ảo giọng nói tiếng Việt Bixby.', N'/uploads/products/tv-samsung-crystal.jpg', N'Smart Tivi Samsung Crystal UHD 4K 2024', 8490000.00, 45, '2026-11-22 14:56:12.990', 1),
(2, '2026-11-22 14:56:12.990', N'Bộ xử lý 4K X-Reality PRO nâng chuẩn mọi nội dung, chuyển động mượt mà Motionflow XR 200, âm thanh Dolby Audio sống động. Tích hợp Google TV với kho ứng dụng phong phú YouTube, Netflix, VieON cùng remote tìm kiếm giọng nói rảnh tay.', N'/uploads/products/tv-sony-bravia.jpg', N'Google Tivi Sony 4K Bravia X75K', 10990000.00, 35, '2026-11-22 14:56:12.990', 1),
(3, '2026-11-22 14:56:12.990', N'Công nghệ Dolby Atmos không dây đầu tiên trên thế giới, âm thanh vòm đỉnh cao Q-Symphony đồng bộ hoàn hảo với loa TV Samsung, công suất 360W bùng nổ cùng loa trầm Subwoofer mạnh mẽ cho trải nghiệm rạp chiếu phim tại gia.', N'/uploads/products/soundbar-samsung.jpg', N'Loa Thanh Soundbar Samsung Chuẩn 3.1.2 Kênh', 4890000.00, 30, '2026-11-22 14:56:12.990', 1),
(4, '2026-11-22 14:56:12.990', N'Dung tích cực lớn 519L cho gia đình từ 5-7 thành viên, công nghệ Smart Inverter siêu tiết kiệm điện năng vận hành êm ái, hệ thống làm lạnh đa chiều Multi Air Flow bảo quản thực phẩm luôn tươi ngon đồng đều.', N'/uploads/products/fridge-lg-sidebyside.jpg', N'Tủ Lạnh Side By Side Inverter LG 519 Lít', 13990000.00, 25, '2026-11-22 14:56:12.990', 2),
(5, '2026-11-22 14:56:12.990', N'Ngăn đông mềm thế hệ mới Prime Fresh+ chuẩn -3°C nấu ngay không cần rã đông, công nghệ Inverter kết hợp cảm biến Econavi tiết kiệm 40% điện năng, công nghệ kháng khuẩn Ag Clean tiêu diệt 99.9% vi khuẩn và mùi hôi.', N'/uploads/products/fridge-panasonic.jpg', N'Tủ Lạnh Inverter Panasonic 322 Lít Kháng Khuẩn Ag Clean', 9790000.00, 20, '2026-11-22 14:56:12.990', 2),
(6, '2026-11-22 14:56:12.990', N'Công nghệ trí tuệ nhân tạo AI DD tự động nhận diện độ mềm sợi vải để chọn chu trình giặt tối ưu nhất, công nghệ giặt hơi nước Steam diệt khuẩn 99.9% và bảo vệ tối đa cấu trúc sợi vải.', N'/uploads/products/washing-machine-lg.jpg', N'Máy Giặt Cửa Ngang LG AI DD Inverter', 8690000.00, 30, '2026-11-22 14:56:12.990', 3),
(7, '2026-11-22 14:56:12.990', N'Giải pháp 2 trong 1 hoàn hảo: Giặt 10kg, sấy khô 7kg tiện lợi cho mùa mưa nồm ẩm. Công nghệ UltraMix hòa tan hoàn toàn bột giặt, công nghệ cảm biến SensorWash tự động điều chỉnh thời gian và lượng nước.', N'/uploads/products/washing-machine-electrolux.jpg', N'Máy Giặt Sấy Electrolux UltimateCare Inverter', 14290000.00, 18, '2026-11-22 14:56:12.990', 3),
(8, '2026-11-22 14:56:12.990', N'Máy lạnh Daikin thế hệ mới sử dụng môi chất lạnh R-32 thân thiện môi trường, luồng gió Coanda tỏa đều khắp phòng không phả trực tiếp vào người, phin lọc Enzyme Blue diệt khuẩn và khử mùi hiệu quả.', N'/uploads/products/ac-daikin-inverter.svg', N'Điều Hòa Daikin Inverter 1 Chiều Tiết Kiệm Điện', 9290000.00, 40, '2026-11-22 14:56:12.990', 4),
(9, '2026-11-22 14:56:12.990', N'Công nghệ lọc khí Nanoe-X thế hệ 2 ức chế hiệu quả vi khuẩn, virus và các chất gây dị ứng suốt 24 giờ. Chế độ ECO tích hợp trí tuệ nhân tạo AI giúp cân bằng nhiệt độ tối ưu và tiết kiệm điện.', N'/uploads/products/ac-panasonic-nanoe.svg', N'Điều Hòa Panasonic Inverter Nanoe-X Lọc Bụi Mịn', 10490000.00, 30, '2026-11-22 14:56:12.990', 4),
(10, '2026-11-22 14:56:12.990', N'Robot cao cấp tự động gom rác 60 ngày, tự giặt giẻ và sấy khô bằng khí nóng chống nấm mốc. Lực hút siêu mạnh 5300Pa, camera AI RGB tránh vật cản chính xác và định vị Laser LDS vẽ bản đồ 3D ngôi nhà.', N'/uploads/products/robot-dreame-l10s.jpg', N'Robot Hút Bụi Lau Nhà Dreame L10s Ultra Tự Giặt Giẻ', 12990000.00, 22, '2026-11-22 14:56:12.990', 5),
(11, '2026-11-22 14:56:12.990', N'Hệ thống lau xoay kép 200 vòng/phút đánh bay mọi vết bẩn cứng đầu, tự nâng khăn lau 7mm khi lên thảm, lực hút 5500Pa Extreme, trạm sạc đa năng tự động nạp nước sạch và giặt giẻ.', N'/uploads/products/robot-roborock-qrevo.jpg', N'Robot Hút Bụi Lau Nhà Roborock Q Revo Trạm Đa Năng', 13590000.00, 20, '2026-11-22 14:56:12.990', 5),
(12, '2026-11-22 14:56:12.990', N'CADR lên tới 500m³/h phù hợp cho phòng khách và căn hộ diện tích từ 35-60m², màng lọc HEPA hiệu suất cao lọc 99.97% hạt bụi mịn PM2.5, phấn hoa và mùi khó chịu. Màn hình OLED cảm ứng hiện đại.', N'/uploads/products/airpurifier-xiaomi-pro4.svg', N'Máy Lọc Không Khí Xiaomi Smart Air Purifier 4 Pro', 1890000.00, 35, '2026-11-22 14:56:12.990', 5),
(13, '2026-11-22 14:56:12.990', N'Công nghệ Rapid Air độc quyền giảm 90% lượng chất béo trong thực phẩm, dung tích lớn 7.2L chứa vừa gà nguyên con, điều khiển cảm ứng điện tử một chạm với 16 chế độ nấu cài sẵn.', N'/uploads/products/airfryer-philips.svg', N'Nồi Chiên Không Dầu Điện Tử Philips 7.2 Lít', 2790000.00, 25, '2026-11-22 14:56:12.990', 5),
(14, '2026-11-22 14:56:12.990', N'Công nghệ nhận diện gương mặt 3D Face ID tiên tiến chống giả mạo bằng ảnh/video, cảm biến vân tay FPC Thụy Điển nhận diện trong 0.5s, kết nối Wi-Fi quản lý lịch sử mở cửa qua điện thoại thông minh.', N'/uploads/products/smartlock-kaadas.jpg', N'Khóa Cửa Thông Minh Nhận Diện Khuôn Mặt Kaadas K20-F', 7890000.00, 18, '2026-11-22 14:56:12.990', 5),
(15, '2026-11-22 14:56:12.990', N'Độ phân giải 2K+ siêu nét, khả năng xoay 360 độ bao quát toàn cảnh không điểm mù, ghi hình có màu ban đêm với đèn spotlight trợ sáng, cảnh báo còi hú và đèn chớp khi phát hiện người lạ.', N'/uploads/products/camera-ezviz-c8w.svg', N'Camera An Ninh Xoay 360 Ngoài Trời Ezviz C8W 4MP 2K+', 1390000.00, 40, '2026-11-22 14:56:12.990', 5),
(16, '2026-12-18 02:50:00.000', N'Mặt kính Schott Ceran cao cấp nhập khẩu Đức chịu lực chịu nhiệt 1000°C, 2 vùng nấu cảm ứng từ PowerBoost gia nhiệt siêu tốc, 9 mức công suất trượt DirectSelect cùng khóa trẻ em và cảnh báo nhiệt dư an toàn tuyệt đối.', N'/uploads/products/cooktop-bosch-black.svg', N'Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS', 12490000.00, 48, '2026-12-18 02:50:00.000', 6),
(17, '2026-12-18 02:50:00.000', N'Công nghệ áp suất kép Twin Pressure độc quyền Hàn Quốc tùy chọn nấu áp suất cực cao cho gạo dẻo hoặc không áp suất cho cơm tơi, lòng nồi phủ men X-Wall Black Shine siêu bền cùng 16 chế độ nấu thông minh.', N'/uploads/products/ricecooker-cuckoo-black.svg', N'Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F', 7890000.00, 55, '2026-12-18 02:50:00.000', 6),
(18, '2026-12-18 02:50:00.000', N'Tích hợp cối xay hạt thép không gỉ 13 cấp độ mịn, áp suất bơm chuẩn Ý 15 Bar chiết xuất lớp crema hoàn hảo, hệ thống đánh bọt sữa LatteCrema tự động pha Espresso, Cappuccino, Latte chỉ với một chạm.', N'/uploads/products/coffee-delonghi-black.svg', N'Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo', 15990000.00, 38, '2026-12-18 02:50:00.000', 6),
(19, '2026-12-18 02:50:00.000', N'Công nghệ Air Multiplier tạo luồng gió mát êm ái không cánh an toàn cho trẻ nhỏ, màng lọc HEPA H13 kết hợp cảm biến xúc tác khử Formaldehyde liên tục, lọc sạch 99.95% bụi siêu mịn 0.1 micron và điều khiển qua app MyDyson.', N'/uploads/products/fan-dyson-white.svg', N'Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09', 16490000.00, 42, '2026-12-18 02:50:00.000', 7),
(20, '2026-12-18 02:50:00.000', N'Hệ thống 10 lõi lọc Smax công suất mạnh mẽ tích hợp màng RO Purifim Mỹ loại bỏ 99.99% vi khuẩn & kim loại nặng, 2 vòi 3 chế độ Nóng - Lạnh - Tinh khiết cùng công nghệ AioTec giám sát chất lượng nước qua điện thoại.', N'/uploads/products/water-karofi-black.svg', N'Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi', 8290000.00, 52, '2026-12-18 02:50:00.000', 7),
(21, '2026-12-18 02:50:00.000', N'Giải pháp 2 trong 1 cho mùa nồm ẩm: Công suất hút ẩm mạnh mẽ 16–20 lít/ngày kết hợp công nghệ Plasmacluster Ion mật độ cao diệt nấm mốc, vi khuẩn và chế độ sấy quần áo nhanh không ám mùi.', N'/uploads/products/dehumidifier-sharp-white.svg', N'Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter', 6990000.00, 46, '2026-12-18 02:50:00.000', 7),
(22, '2026-12-18 02:50:00.000', N'Camera góc siêu rộng 162° độ phân giải 2K sắc nét, nhận diện khuôn mặt AI cục bộ phân biệt người thân và khách lạ, hỗ trợ Apple HomeKit Secure Video, Google Home, đàm thoại 2 chiều và dùng pin hoặc nguồn trực tiếp linh hoạt.', N'/uploads/products/doorbell-aqara-grey.svg', N'Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI', 2890000.00, 60, '2026-12-18 02:50:00.000', 8),
(23, '2026-12-18 02:50:00.000', N'Thiết kế tay cầm Push-Pull hiện đại, tích hợp sẵn mô-đun Wi-Fi cấp mã PIN một lần từ xa, cảm biến vân tay bán dẫn FPC siêu nhạy 0.5 giây, tự động chốt khóa an toàn và cảnh báo cạy phá qua ứng dụng Philips EasyKey.', N'/uploads/products/smartlock-philips-black.svg', N'Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi', 6890000.00, 44, '2026-12-18 02:50:00.000', 8),
(24, '2026-12-18 02:50:00.000', N'Tấm nền OLED evo tự phát sáng cho màu đen tuyệt đối và độ sáng tăng cường Brightness Booster, bộ xử lý AI α9 Gen7 4K, tần số quét 144Hz hỗ trợ G-Sync/FreeSync chuẩn Gaming cùng Dolby Vision & Dolby Atmos sống động.', N'/uploads/products/tv-lg-oled-black.svg', N'Smart Tivi LG OLED evo C4 4K 144Hz Gaming', 28990000.00, 36, '2026-12-18 02:50:00.000', 1);
GO
SET IDENTITY_INSERT dbo.[products] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: product_variants (184 dòng - 6 đến 9 biến thể đa màu sắc/sản phẩm)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[product_variants] ON;
GO
INSERT INTO dbo.[product_variants] ([variantid], [productid], [sku], [variant_name], [attribute_size], [attribute_color], [color_hex], [price], [stock], [image_url], [is_default]) VALUES
(1, 1, N'SAM-TV-43', N'43 inch - Đen Titan', N'43 inch', N'Đen Titan', N'#1e293b', 8490000.00, 20, N'/uploads/products/tv-samsung-crystal-43.jpg', 0),
(2, 1, N'SAM-TV-55', N'55 inch - Đen Titan', N'55 inch', N'Đen Titan', N'#1e293b', 11990000.00, 15, N'/uploads/products/tv-samsung-crystal-55.jpg', 1),
(3, 1, N'SAM-TV-65', N'65 inch - Đen Titan', N'65 inch', N'Đen Titan', N'#1e293b', 15490000.00, 10, N'/uploads/products/tv-samsung-crystal-65.jpg', 0),
(4, 2, N'SNY-TV-50', N'50 inch - Đen Carbon', N'50 inch', N'Đen Carbon', N'#111827', 10990000.00, 15, N'/uploads/products/tv-sony-bravia-50.jpg', 0),
(5, 2, N'SNY-TV-65', N'65 inch - Đen Carbon', N'65 inch', N'Đen Carbon', N'#111827', 16890000.00, 12, N'/uploads/products/tv-sony-bravia-65.jpg', 1),
(6, 2, N'SNY-TV-75', N'75 inch - Đen Carbon', N'75 inch', N'Đen Carbon', N'#111827', 24990000.00, 8, N'/uploads/products/tv-sony-bravia-75.jpg', 0),
(7, 3, N'SND-SAM-BLK', N'Tiêu chuẩn 360W - Đen Huyền Bí', N'Tiêu chuẩn 360W', N'Đen Huyền Bí', N'#0f172a', 4890000.00, 20, N'/uploads/products/soundbar-samsung.jpg', 1),
(8, 3, N'SND-SAM-SLV', N'Tiêu chuẩn 360W - Bạc Titan', N'Tiêu chuẩn 360W', N'Bạc Titan', N'#94a3b8', 5190000.00, 10, N'/uploads/products/soundbar-samsung-silver.jpg', 0),
(9, 4, N'FR-LG-SLV', N'519 Lít - Bạc Thép', N'519 Lít', N'Bạc Thép', N'#94a3b8', 13990000.00, 15, N'/uploads/products/fridge-lg-sidebyside.jpg', 1),
(10, 4, N'FR-LG-BLK', N'519 Lít - Đen Gương', N'519 Lít', N'Đen Gương', N'#1e293b', 14990000.00, 10, N'/uploads/products/fridge-lg-sidebyside-black.jpg', 0),
(11, 5, N'FR-PAN-SLV', N'322 Lít - Ánh Kim Bạc', N'322 Lít', N'Ánh Kim Bạc', N'#cbd5e1', 9790000.00, 12, N'/uploads/products/fridge-panasonic.jpg', 1),
(12, 5, N'FR-PAN-BLK', N'322 Lít - Đen Ánh Kim', N'322 Lít', N'Đen Ánh Kim', N'#0f172a', 10290000.00, 8, N'/uploads/products/fridge-panasonic-black.jpg', 0),
(13, 6, N'WM-LG-9W', N'9.0 Kg - Trắng Sứ', N'9.0 Kg', N'Trắng Sứ', N'#ffffff', 8690000.00, 12, N'/uploads/products/washing-machine-lg.jpg', 1),
(14, 6, N'WM-LG-9G', N'9.0 Kg - Xám Khói', N'9.0 Kg', N'Xám Khói', N'#475569', 8990000.00, 10, N'/uploads/products/washing-machine-lg-grey.jpg', 0),
(15, 6, N'WM-LG-10G', N'10.5 Kg - Xám Khói', N'10.5 Kg', N'Xám Khói', N'#475569', 10990000.00, 8, N'/uploads/products/washing-machine-lg-10kg-grey.jpg', 0),
(16, 7, N'WM-ELX-W', N'Giặt 10kg/Sấy 7kg - Trắng', N'Giặt 10kg/Sấy 7kg', N'Trắng Tinh Khôi', N'#ffffff', 14290000.00, 10, N'/uploads/products/washing-machine-electrolux-white.jpg', 1),
(17, 7, N'WM-ELX-G', N'Giặt 10kg/Sấy 7kg - Xám', N'Giặt 10kg/Sấy 7kg', N'Xám Titan', N'#334155', 15190000.00, 8, N'/uploads/products/washing-machine-electrolux.jpg', 0),
(18, 8, N'AC-DKN-10', N'1.0 HP (9000 BTU) - Tiêu Chuẩn', N'1.0 HP (9000 BTU)', N'Trắng Ngọc', N'#f8fafc', 9290000.00, 18, N'/uploads/products/ac-daikin-inverter.svg', 1),
(19, 8, N'AC-DKN-15', N'1.5 HP (12000 BTU) - Tiêu Chuẩn', N'1.5 HP (12000 BTU)', N'Trắng Ngọc', N'#f8fafc', 11490000.00, 14, N'/uploads/products/ac-daikin-inverter-15.svg', 0),
(20, 8, N'AC-DKN-20', N'2.0 HP (18000 BTU) - Tiêu Chuẩn', N'2.0 HP (18000 BTU)', N'Trắng Ngọc', N'#f8fafc', 17990000.00, 8, N'/uploads/products/ac-daikin-inverter-20.svg', 0),
(21, 9, N'AC-PAN-10', N'1.0 HP (9000 BTU) - Trắng Sứ', N'1.0 HP (9000 BTU)', N'Trắng Sứ', N'#ffffff', 10490000.00, 18, N'/uploads/products/ac-panasonic-nanoe.svg', 1),
(22, 9, N'AC-PAN-15', N'1.5 HP (12000 BTU) - Trắng Sứ', N'1.5 HP (12000 BTU)', N'Trắng Sứ', N'#ffffff', 12890000.00, 12, N'/uploads/products/ac-panasonic-nanoe-15.svg', 0),
(23, 10, N'RB-DRM-WHT', N'Tiêu Chuẩn - Trắng Ceramic', N'Tiêu Chuẩn', N'Trắng Ceramic', N'#ffffff', 12990000.00, 14, N'/uploads/products/robot-dreame-l10s.jpg', 1),
(24, 10, N'RB-DRM-BLK', N'Tiêu Chuẩn - Đen Mờ', N'Tiêu Chuẩn', N'Đen Mờ', N'#1e293b', 13490000.00, 8, N'/uploads/products/robot-dreame-l10s-black.jpg', 0),
(25, 11, N'RB-ROB-WHT', N'Trạm Đa Năng - Trắng Tinh Khôi', N'Trạm Đa Năng', N'Trắng Tinh Khôi', N'#ffffff', 13590000.00, 12, N'/uploads/products/robot-roborock-qrevo.jpg', 1),
(26, 11, N'RB-ROB-BLK', N'Trạm Đa Năng - Đen Carbon', N'Trạm Đa Năng', N'Đen Carbon', N'#111827', 13990000.00, 8, N'/uploads/products/robot-roborock-qrevo-black.jpg', 0),
(27, 12, N'AP-MI-PRO', N'Bản Pro (35-60m²) - Trắng', N'Pro (35-60m²)', N'Trắng Tinh Khôi', N'#ffffff', 3990000.00, 20, N'/uploads/products/airpurifier-xiaomi-pro4.svg', 1),
(28, 12, N'AP-MI-CMP', N'Bản Compact (16-27m²) - Trắng', N'Compact (16-27m²)', N'Trắng Tinh Khôi', N'#ffffff', 1890000.00, 15, N'/uploads/products/airpurifier-xiaomi-compact.svg', 0),
(29, 13, N'AF-PHI-72', N'7.2 Lít - Đen Viền Đồng', N'7.2 Lít', N'Đen Viền Đồng', N'#b45309', 3490000.00, 15, N'/uploads/products/airfryer-philips.svg', 1),
(30, 13, N'AF-PHI-62', N'6.2 Lít - Đen Viền Bạc', N'6.2 Lít', N'Đen Viền Bạc', N'#94a3b8', 2790000.00, 10, N'/uploads/products/airfryer-philips-silver.svg', 0),
(31, 14, N'LK-KAA-BLK', N'3D Face ID - Đen Nhám Titan', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Đen Nhám Titan', N'#1e1e1e', 7890000.00, 10, N'/uploads/products/smartlock-kaadas.jpg', 1),
(32, 14, N'LK-KAA-COP', N'3D Face ID - Đồng Đỏ Cổ Điển', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Đồng Đỏ Cổ Điển', N'#9a3412', 8290000.00, 8, N'/uploads/products/smartlock-kaadas-copper.jpg', 0),
(33, 15, N'CAM-EZV-32', N'Kèm Thẻ 32GB - Trắng Sứ', N'Kèm Thẻ 32GB', N'Trắng Sứ', N'#ffffff', 1390000.00, 15, N'/uploads/products/camera-ezviz-c8w.svg', 1),
(34, 15, N'CAM-EZV-64', N'Kèm Thẻ 64GB - Trắng Sứ', N'Kèm Thẻ 64GB', N'Trắng Sứ', N'#ffffff', 1590000.00, 15, N'/uploads/products/camera-ezviz-c8w-64gb.svg', 0),
(35, 15, N'CAM-EZV-128', N'Kèm Thẻ 128GB - Trắng Sứ', N'Kèm Thẻ 128GB', N'Trắng Sứ', N'#ffffff', 1850000.00, 10, N'/uploads/products/camera-ezviz-c8w-128gb.svg', 0),
(36, 1, N'SAM-TV-43-SLV', N'43 inch - Bạc Titan', N'43 inch', N'Bạc Titan', N'#94a3b8', 8790000.00, 14, N'/uploads/products/tv-samsung-crystal-43-silver.jpg', 0),
(37, 1, N'SAM-TV-55-SLV', N'55 inch - Bạc Titan', N'55 inch', N'Bạc Titan', N'#94a3b8', 12390000.00, 12, N'/uploads/products/tv-samsung-crystal-55-silver.jpg', 0),
(38, 1, N'SAM-TV-65-SLV', N'65 inch - Bạc Titan', N'65 inch', N'Bạc Titan', N'#94a3b8', 15990000.00, 8, N'/uploads/products/tv-samsung-crystal-65-silver.jpg', 0),
(39, 2, N'SNY-TV-50-SLV', N'50 inch - Xám Bạc', N'50 inch', N'Xám Bạc', N'#94a3b8', 11390000.00, 10, N'/uploads/products/tv-sony-bravia-50-silver.jpg', 0),
(40, 2, N'SNY-TV-65-SLV', N'65 inch - Xám Bạc', N'65 inch', N'Xám Bạc', N'#94a3b8', 17290000.00, 9, N'/uploads/products/tv-sony-bravia-65-silver.jpg', 0),
(41, 2, N'SNY-TV-75-SLV', N'75 inch - Xám Bạc', N'75 inch', N'Xám Bạc', N'#94a3b8', 25490000.00, 6, N'/uploads/products/tv-sony-bravia-75-silver.jpg', 0),
(42, 3, N'SND-SAM-PRO-BLK', N'Kèm Loa Vệ Tinh - Đen Huyền Bí', N'Kèm Loa Vệ Tinh', N'Đen Huyền Bí', N'#0f172a', 6990000.00, 12, N'/uploads/products/soundbar-samsung.jpg', 0),
(43, 3, N'SND-SAM-PRO-SLV', N'Kèm Loa Vệ Tinh - Bạc Titan', N'Kèm Loa Vệ Tinh', N'Bạc Titan', N'#94a3b8', 7290000.00, 8, N'/uploads/products/soundbar-samsung-silver.jpg', 0),
(44, 4, N'FR-LG-635-SLV', N'635 Lít - Bạc Thép', N'635 Lít', N'Bạc Thép', N'#94a3b8', 17990000.00, 9, N'/uploads/products/fridge-lg-sidebyside.jpg', 0),
(45, 4, N'FR-LG-635-BLK', N'635 Lít - Đen Gương', N'635 Lít', N'Đen Gương', N'#1e293b', 18990000.00, 7, N'/uploads/products/fridge-lg-sidebyside-black.jpg', 0),
(46, 5, N'FR-PAN-410-SLV', N'410 Lít - Ánh Kim Bạc', N'410 Lít', N'Ánh Kim Bạc', N'#cbd5e1', 12490000.00, 10, N'/uploads/products/fridge-panasonic.jpg', 0),
(47, 5, N'FR-PAN-410-BLK', N'410 Lít - Đen Ánh Kim', N'410 Lít', N'Đen Ánh Kim', N'#0f172a', 12990000.00, 7, N'/uploads/products/fridge-panasonic-black.jpg', 0),
(48, 6, N'WM-LG-10W', N'10.5 Kg - Trắng Sứ', N'10.5 Kg', N'Trắng Sứ', N'#ffffff', 10490000.00, 11, N'/uploads/products/washing-machine-lg.jpg', 0),
(49, 6, N'WM-LG-12W', N'12.0 Kg - Trắng Sứ', N'12.0 Kg', N'Trắng Sứ', N'#ffffff', 12990000.00, 9, N'/uploads/products/washing-machine-lg.jpg', 0),
(50, 6, N'WM-LG-12G', N'12.0 Kg - Xám Khói', N'12.0 Kg', N'Xám Khói', N'#475569', 13490000.00, 6, N'/uploads/products/washing-machine-lg-10kg-grey.jpg', 0),
(51, 7, N'WM-ELX-11W', N'Giặt 11kg/Sấy 7kg - Trắng', N'Giặt 11kg/Sấy 7kg', N'Trắng Tinh Khôi', N'#ffffff', 16490000.00, 8, N'/uploads/products/washing-machine-electrolux-white.jpg', 0),
(52, 7, N'WM-ELX-11G', N'Giặt 11kg/Sấy 7kg - Xám', N'Giặt 11kg/Sấy 7kg', N'Xám Titan', N'#334155', 17290000.00, 6, N'/uploads/products/washing-machine-electrolux.jpg', 0),
(53, 8, N'AC-DKN-10-PRO', N'1.0 HP - Kèm Lắp Đặt + Ống Đồng', N'1.0 HP (9000 BTU)', N'Trắng Ngọc (Gói Lắp Đặt)', N'#e0f2fe', 10190000.00, 15, N'/uploads/products/ac-daikin-inverter.svg', 0),
(54, 8, N'AC-DKN-15-PRO', N'1.5 HP - Kèm Lắp Đặt + Ống Đồng', N'1.5 HP (12000 BTU)', N'Trắng Ngọc (Gói Lắp Đặt)', N'#e0f2fe', 12390000.00, 12, N'/uploads/products/ac-daikin-inverter-15.svg', 0),
(55, 8, N'AC-DKN-20-PRO', N'2.0 HP - Kèm Lắp Đặt + Ống Đồng', N'2.0 HP (18000 BTU)', N'Trắng Ngọc (Gói Lắp Đặt)', N'#e0f2fe', 18990000.00, 7, N'/uploads/products/ac-daikin-inverter-20.svg', 0),
(56, 9, N'AC-PAN-10-PRO', N'1.0 HP - Kèm Gói Vật Tư Lắp Đặt', N'1.0 HP (9000 BTU)', N'Trắng Sứ (Gói Lắp Đặt)', N'#e0f2fe', 11390000.00, 14, N'/uploads/products/ac-panasonic-nanoe.svg', 0),
(57, 9, N'AC-PAN-15-PRO', N'1.5 HP - Kèm Gói Vật Tư Lắp Đặt', N'1.5 HP (12000 BTU)', N'Trắng Sứ (Gói Lắp Đặt)', N'#e0f2fe', 13790000.00, 10, N'/uploads/products/ac-panasonic-nanoe-15.svg', 0),
(58, 10, N'RB-DRM-PRO-WHT', N'Full Phụ Kiện 1 Năm - Trắng Ceramic', N'Full Phụ Kiện 1 Năm', N'Trắng Ceramic', N'#ffffff', 13990000.00, 10, N'/uploads/products/robot-dreame-l10s.jpg', 0),
(59, 10, N'RB-DRM-PRO-BLK', N'Full Phụ Kiện 1 Năm - Đen Mờ', N'Full Phụ Kiện 1 Năm', N'Đen Mờ', N'#1e293b', 14490000.00, 9, N'/uploads/products/robot-dreame-l10s-black.jpg', 0),
(60, 11, N'RB-ROB-PRO-WHT', N'Kèm Combo Khăn + Nước Lau - Trắng', N'Kèm Combo Phụ Kiện', N'Trắng Tinh Khôi', N'#ffffff', 14490000.00, 10, N'/uploads/products/robot-roborock-qrevo.jpg', 0),
(61, 11, N'RB-ROB-PRO-BLK', N'Kèm Combo Khăn + Nước Lau - Đen', N'Kèm Combo Phụ Kiện', N'Đen Carbon', N'#111827', 14890000.00, 7, N'/uploads/products/robot-roborock-qrevo-black.jpg', 0),
(62, 12, N'AP-MI-CMP-SET', N'Compact + 1 Lõi Lọc HEPA - Trắng', N'Compact + Lõi HEPA', N'Trắng Tinh Khôi', N'#f1f5f9', 2390000.00, 12, N'/uploads/products/airpurifier-xiaomi-compact.svg', 0),
(63, 12, N'AP-MI-PRO-SET', N'Bản Pro + 1 Lõi Lọc HEPA - Trắng', N'Pro + Lõi HEPA', N'Trắng Tinh Khôi', N'#f1f5f9', 4690000.00, 14, N'/uploads/products/airpurifier-xiaomi-pro4.svg', 0),
(64, 13, N'AF-PHI-62-COP', N'6.2 Lít - Đen Viền Đồng', N'6.2 Lít', N'Đen Viền Đồng', N'#b45309', 2990000.00, 12, N'/uploads/products/airfryer-philips.svg', 0),
(65, 13, N'AF-PHI-72-SLV', N'7.2 Lít - Đen Viền Bạc', N'7.2 Lít', N'Đen Viền Bạc', N'#94a3b8', 3390000.00, 11, N'/uploads/products/airfryer-philips-silver.svg', 0),
(66, 14, N'LK-KAA-WIFI-BLK', N'Bản Wi-Fi App - Đen Nhám Titan', N'Kèm Wi-Fi + Lắp Đặt', N'Đen Nhám Titan', N'#1e1e1e', 8690000.00, 9, N'/uploads/products/smartlock-kaadas.jpg', 0),
(67, 14, N'LK-KAA-WIFI-COP', N'Bản Wi-Fi App - Đồng Đỏ Cổ Điển', N'Kèm Wi-Fi + Lắp Đặt', N'Đồng Đỏ Cổ Điển', N'#9a3412', 9090000.00, 7, N'/uploads/products/smartlock-kaadas-copper.jpg', 0),
(68, 15, N'CAM-EZV-0', N'Chỉ Camera (Không Thẻ) - Trắng Sứ', N'Chỉ Camera', N'Trắng Sứ', N'#ffffff', 1190000.00, 18, N'/uploads/products/camera-ezviz-c8w.svg', 0),
-- Biến thể đa màu sắc mở rộng cho 15 sản phẩm hiện có & 9 sản phẩm mới (ID 69..184)
(69, 1, N'SAM-TV-43-GLD', N'43 inch - Vàng Champagne', N'43 inch', N'Vàng Champagne', N'#ca8a04', 8990000.00, 11, N'/uploads/products/tv-samsung-crystal-43-gold.jpg', 0),
(70, 1, N'SAM-TV-55-GLD', N'55 inch - Vàng Champagne', N'55 inch', N'Vàng Champagne', N'#ca8a04', 12690000.00, 10, N'/uploads/products/tv-samsung-crystal-55-gold.jpg', 0),
(71, 1, N'SAM-TV-65-GLD', N'65 inch - Vàng Champagne', N'65 inch', N'Vàng Champagne', N'#ca8a04', 16290000.00, 7, N'/uploads/products/tv-samsung-crystal-65-gold.jpg', 0),
(72, 2, N'SNY-TV-50-NVY', N'50 inch - Xanh Navy', N'50 inch', N'Xanh Navy', N'#1e3a8a', 11590000.00, 9, N'/uploads/products/tv-sony-bravia-50-navy.jpg', 0),
(73, 2, N'SNY-TV-65-NVY', N'65 inch - Xanh Navy', N'65 inch', N'Xanh Navy', N'#1e3a8a', 17590000.00, 8, N'/uploads/products/tv-sony-bravia-65-navy.jpg', 0),
(74, 2, N'SNY-TV-75-NVY', N'75 inch - Xanh Navy', N'75 inch', N'Xanh Navy', N'#1e3a8a', 25890000.00, 5, N'/uploads/products/tv-sony-bravia-75-navy.jpg', 0),
(75, 3, N'SND-SAM-GLD', N'Tiêu chuẩn 360W - Vàng Đồng Gold', N'Tiêu chuẩn 360W', N'Vàng Đồng Gold', N'#ca8a04', 5390000.00, 9, N'/uploads/products/soundbar-samsung-gold.jpg', 0),
(76, 3, N'SND-SAM-NVY', N'Tiêu chuẩn 360W - Xanh Navy', N'Tiêu chuẩn 360W', N'Xanh Navy', N'#1e3a8a', 5290000.00, 11, N'/uploads/products/soundbar-samsung-navy.jpg', 0),
(77, 3, N'SND-SAM-WHT', N'Tiêu chuẩn 360W - Trắng Sứ', N'Tiêu chuẩn 360W', N'Trắng Sứ', N'#f8fafc', 5190000.00, 12, N'/uploads/products/soundbar-samsung-white.jpg', 0),
(78, 3, N'SND-SAM-PRO-GLD', N'Kèm Loa Vệ Tinh - Vàng Đồng Gold', N'Kèm Loa Vệ Tinh', N'Vàng Đồng Gold', N'#ca8a04', 7490000.00, 7, N'/uploads/products/soundbar-samsung-gold.jpg', 0),
(79, 4, N'FR-LG-NVY', N'519 Lít - Xanh Navy Bespoke', N'519 Lít', N'Xanh Navy Bespoke', N'#1e3a8a', 15490000.00, 9, N'/uploads/products/fridge-lg-sidebyside-navy.jpg', 0),
(80, 4, N'FR-LG-BEI', N'519 Lít - Kem Beige', N'519 Lít', N'Kem Beige', N'#d6c2a5', 15290000.00, 10, N'/uploads/products/fridge-lg-sidebyside-beige.jpg', 0),
(81, 4, N'FR-LG-GLD', N'519 Lít - Vàng Champagne', N'519 Lít', N'Vàng Champagne', N'#ca8a04', 15790000.00, 8, N'/uploads/products/fridge-lg-sidebyside-gold.jpg', 0),
(82, 4, N'FR-LG-635-NVY', N'635 Lít - Xanh Navy Bespoke', N'635 Lít', N'Xanh Navy Bespoke', N'#1e3a8a', 19490000.00, 6, N'/uploads/products/fridge-lg-sidebyside-navy.jpg', 0),
(83, 5, N'FR-PAN-EMR', N'322 Lít - Xanh Ngọc Bích', N'322 Lít', N'Xanh Ngọc Bích', N'#0f766e', 10590000.00, 9, N'/uploads/products/fridge-panasonic-emerald.jpg', 0),
(84, 5, N'FR-PAN-GLD', N'322 Lít - Vàng Champagne', N'322 Lít', N'Vàng Champagne', N'#ca8a04', 10690000.00, 8, N'/uploads/products/fridge-panasonic-gold.jpg', 0),
(85, 5, N'FR-PAN-BEI', N'322 Lít - Kem Sữa Pastel', N'322 Lít', N'Kem Sữa Pastel', N'#e5d5bc', 10490000.00, 10, N'/uploads/products/fridge-panasonic-beige.jpg', 0),
(86, 5, N'FR-PAN-410-EMR', N'410 Lít - Xanh Ngọc Bích', N'410 Lít', N'Xanh Ngọc Bích', N'#0f766e', 13290000.00, 6, N'/uploads/products/fridge-panasonic-emerald.jpg', 0),
(87, 6, N'WM-LG-9NVY', N'9.0 Kg - Xanh Navy', N'9.0 Kg', N'Xanh Navy', N'#1e3a8a', 9290000.00, 9, N'/uploads/products/washing-machine-lg-navy.jpg', 0),
(88, 6, N'WM-LG-9BEI', N'9.0 Kg - Kem Beige', N'9.0 Kg', N'Kem Beige', N'#d6c2a5', 9190000.00, 8, N'/uploads/products/washing-machine-lg-beige.jpg', 0),
(89, 6, N'WM-LG-9SLV', N'9.0 Kg - Bạc Titan', N'9.0 Kg', N'Bạc Titan', N'#94a3b8', 9090000.00, 11, N'/uploads/products/washing-machine-lg-silver.jpg', 0),
(90, 7, N'WM-ELX-NVY', N'Giặt 10kg/Sấy 7kg - Xanh Navy', N'Giặt 10kg/Sấy 7kg', N'Xanh Navy', N'#1e3a8a', 15490000.00, 7, N'/uploads/products/washing-machine-electrolux-navy.jpg', 0),
(91, 7, N'WM-ELX-GLD', N'Giặt 10kg/Sấy 7kg - Vàng Champagne', N'Giặt 10kg/Sấy 7kg', N'Vàng Champagne', N'#ca8a04', 15690000.00, 6, N'/uploads/products/washing-machine-electrolux-gold.jpg', 0),
(92, 7, N'WM-ELX-MNT', N'Giặt 10kg/Sấy 7kg - Xanh Bạc Hà', N'Giặt 10kg/Sấy 7kg', N'Xanh Bạc Hà', N'#14b8a6', 15390000.00, 9, N'/uploads/products/washing-machine-electrolux-mint.jpg', 0),
(93, 7, N'WM-ELX-11NVY', N'Giặt 11kg/Sấy 7kg - Xanh Navy', N'Giặt 11kg/Sấy 7kg', N'Xanh Navy', N'#1e3a8a', 17590000.00, 5, N'/uploads/products/washing-machine-electrolux-navy.jpg', 0),
(94, 8, N'AC-DKN-10-SLV', N'1.0 HP - Bạc Titan', N'1.0 HP (9000 BTU)', N'Bạc Titan', N'#94a3b8', 9690000.00, 12, N'/uploads/products/ac-daikin-silver.svg', 0),
(95, 8, N'AC-DKN-10-GLD', N'1.0 HP - Vàng Champagne', N'1.0 HP (9000 BTU)', N'Vàng Champagne', N'#d4af37', 9890000.00, 10, N'/uploads/products/ac-daikin-gold.svg', 0),
(96, 8, N'AC-DKN-10-MNT', N'1.0 HP - Xanh Bạc Hà', N'1.0 HP (9000 BTU)', N'Xanh Bạc Hà', N'#14b8a6', 9790000.00, 11, N'/uploads/products/ac-daikin-mint.svg', 0),
(97, 9, N'AC-PAN-10-SLV', N'1.0 HP - Bạc Ánh Kim', N'1.0 HP (9000 BTU)', N'Bạc Ánh Kim', N'#94a3b8', 10890000.00, 11, N'/uploads/products/ac-panasonic-silver.svg', 0),
(98, 9, N'AC-PAN-10-GLD', N'1.0 HP - Vàng Gold', N'1.0 HP (9000 BTU)', N'Vàng Gold', N'#ca8a04', 11090000.00, 9, N'/uploads/products/ac-panasonic-gold.svg', 0),
(99, 9, N'AC-PAN-10-NVY', N'1.0 HP - Xanh Navy', N'1.0 HP (9000 BTU)', N'Xanh Navy', N'#1e3a8a', 10990000.00, 10, N'/uploads/products/ac-panasonic-navy.svg', 0),
(100, 9, N'AC-PAN-15-SLV', N'1.5 HP - Bạc Ánh Kim', N'1.5 HP (12000 BTU)', N'Bạc Ánh Kim', N'#94a3b8', 13290000.00, 8, N'/uploads/products/ac-panasonic-silver.svg', 0),
(101, 10, N'RB-DRM-GLD', N'Tiêu Chuẩn - Vàng Champagne', N'Tiêu Chuẩn', N'Vàng Champagne', N'#ca8a04', 13790000.00, 9, N'/uploads/products/robot-dreame-l10s-gold.jpg', 0),
(102, 10, N'RB-DRM-NVY', N'Tiêu Chuẩn - Xanh Navy', N'Tiêu Chuẩn', N'Xanh Navy', N'#1e3a8a', 13690000.00, 10, N'/uploads/products/robot-dreame-l10s-navy.jpg', 0),
(103, 10, N'RB-DRM-SLV', N'Tiêu Chuẩn - Bạc Titan', N'Tiêu Chuẩn', N'Bạc Titan', N'#94a3b8', 13390000.00, 11, N'/uploads/products/robot-dreame-l10s-silver.jpg', 0),
(104, 10, N'RB-DRM-PRO-GLD', N'Full Phụ Kiện 1 Năm - Vàng Champagne', N'Full Phụ Kiện 1 Năm', N'Vàng Champagne', N'#ca8a04', 14790000.00, 7, N'/uploads/products/robot-dreame-l10s-gold.jpg', 0),
(105, 11, N'RB-ROB-GLD', N'Trạm Đa Năng - Vàng Gold', N'Trạm Đa Năng', N'Vàng Gold', N'#ca8a04', 14290000.00, 8, N'/uploads/products/robot-roborock-qrevo-gold.jpg', 0),
(106, 11, N'RB-ROB-SLV', N'Trạm Đa Năng - Bạc Bạch Kim', N'Trạm Đa Năng', N'Bạc Bạch Kim', N'#94a3b8', 13890000.00, 10, N'/uploads/products/robot-roborock-qrevo-silver.jpg', 0),
(107, 11, N'RB-ROB-ROS', N'Trạm Đa Năng - Hồng Rose Gold', N'Trạm Đa Năng', N'Hồng Rose Gold', N'#db7093', 14390000.00, 9, N'/uploads/products/robot-roborock-qrevo-rose.jpg', 0),
(108, 11, N'RB-ROB-PRO-ROS', N'Kèm Combo Phụ Kiện - Hồng Rose Gold', N'Kèm Combo Phụ Kiện', N'Hồng Rose Gold', N'#db7093', 15190000.00, 6, N'/uploads/products/robot-roborock-qrevo-rose.jpg', 0),
(109, 12, N'AP-MI-PRO-GRY', N'Bản Pro (35-60m²) - Xám Titan', N'Pro (35-60m²)', N'Xám Titan', N'#475569', 4190000.00, 14, N'/uploads/products/airpurifier-xiaomi-grey.svg', 0),
(110, 12, N'AP-MI-PRO-MNT', N'Bản Pro (35-60m²) - Xanh Bạc Hà', N'Pro (35-60m²)', N'Xanh Bạc Hà', N'#10b981', 4190000.00, 12, N'/uploads/products/airpurifier-xiaomi-mint.svg', 0),
(111, 12, N'AP-MI-PRO-BEI', N'Bản Pro (35-60m²) - Kem Beige', N'Pro (35-60m²)', N'Kem Beige', N'#d6c0a1', 4190000.00, 11, N'/uploads/products/airpurifier-xiaomi-beige.svg', 0),
(112, 12, N'AP-MI-PRO-PNK', N'Bản Pro (35-60m²) - Hồng Phấn Pastel', N'Pro (35-60m²)', N'Hồng Phấn Pastel', N'#f472b6', 4290000.00, 10, N'/uploads/products/airpurifier-xiaomi-pink.svg', 0),
(113, 13, N'AF-PHI-72-WHT', N'7.2 Lít - Trắng Kem', N'7.2 Lít', N'Trắng Kem', N'#f8fafc', 3590000.00, 12, N'/uploads/products/airfryer-philips-white.svg', 0),
(114, 13, N'AF-PHI-72-RED', N'7.2 Lít - Đỏ Đô Ruby', N'7.2 Lít', N'Đỏ Đô Ruby', N'#991b1b', 3690000.00, 10, N'/uploads/products/airfryer-philips-red.svg', 0),
(115, 13, N'AF-PHI-72-MNT', N'7.2 Lít - Xanh Bạc Hà', N'7.2 Lít', N'Xanh Bạc Hà', N'#14b8a6', 3590000.00, 9, N'/uploads/products/airfryer-philips-mint.svg', 0),
(116, 13, N'AF-PHI-72-NVY', N'7.2 Lít - Xanh Navy', N'7.2 Lít', N'Xanh Navy', N'#1e3a8a', 3650000.00, 11, N'/uploads/products/airfryer-philips-navy.svg', 0),
(117, 14, N'LK-KAA-GLD', N'Tiêu Chuẩn - Vàng Champagne', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Vàng Champagne', N'#ca8a04', 8490000.00, 9, N'/uploads/products/smartlock-kaadas-gold.jpg', 0),
(118, 14, N'LK-KAA-SLV', N'Tiêu Chuẩn - Bạc Titan', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Bạc Titan', N'#94a3b8', 8090000.00, 10, N'/uploads/products/smartlock-kaadas-silver.jpg', 0),
(119, 14, N'LK-KAA-NVY', N'Tiêu Chuẩn - Xanh Slate Navy', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Xanh Slate Navy', N'#1e3a8a', 8390000.00, 7, N'/uploads/products/smartlock-kaadas-navy.jpg', 0),
(120, 14, N'LK-KAA-WIFI-GLD', N'Kèm Wi-Fi + Lắp Đặt - Vàng Champagne', N'Kèm Wi-Fi + Lắp Đặt', N'Vàng Champagne', N'#ca8a04', 9290000.00, 6, N'/uploads/products/smartlock-kaadas-gold.jpg', 0),
(121, 15, N'CAM-EZV-32-BLK', N'Kèm Thẻ 32GB - Đen Obsidian', N'Kèm Thẻ 32GB', N'Đen Obsidian', N'#0f172a', 1450000.00, 14, N'/uploads/products/camera-ezviz-black.svg', 0),
(122, 15, N'CAM-EZV-32-GRY', N'Kèm Thẻ 32GB - Xám Titan', N'Kèm Thẻ 32GB', N'Xám Titan', N'#475569', 1450000.00, 12, N'/uploads/products/camera-ezviz-grey.svg', 0),
(123, 15, N'CAM-EZV-32-SLV', N'Kèm Thẻ 32GB - Bạc Bạch Kim', N'Kèm Thẻ 32GB', N'Bạc Bạch Kim', N'#cbd5e1', 1490000.00, 10, N'/uploads/products/camera-ezviz-silver.svg', 0),
(124, 16, N'BSC-CK-BLK', N'Tiêu Chuẩn - Đen Kính Schott', N'Tiêu Chuẩn', N'Đen Kính Schott', N'#0f172a', 12490000.00, 14, N'/uploads/products/cooktop-bosch-black.svg', 1),
(125, 16, N'BSC-CK-GRY', N'Tiêu Chuẩn - Xám Khói Titan', N'Tiêu Chuẩn', N'Xám Khói Titan', N'#475569', 12890000.00, 10, N'/uploads/products/cooktop-bosch-grey.svg', 0),
(126, 16, N'BSC-CK-SLV', N'Tiêu Chuẩn - Viền Inox Bạc', N'Tiêu Chuẩn', N'Viền Inox Bạc', N'#cbd5e1', 12990000.00, 12, N'/uploads/products/cooktop-bosch-silver.svg', 0),
(127, 16, N'BSC-CK-GLD', N'Tiêu Chuẩn - Viền Vàng Gold', N'Tiêu Chuẩn', N'Viền Vàng Gold', N'#d4af37', 13490000.00, 8, N'/uploads/products/cooktop-bosch-gold.svg', 0),
(128, 16, N'BSC-CK-SET-BLK', N'Kèm Bộ Nồi Inox - Đen Kính Schott', N'Kèm Bộ Nồi Inox', N'Đen Kính Schott', N'#0f172a', 14290000.00, 9, N'/uploads/products/cooktop-bosch-black.svg', 0),
(129, 16, N'BSC-CK-SET-GLD', N'Kèm Bộ Nồi Inox - Viền Vàng Gold', N'Kèm Bộ Nồi Inox', N'Viền Vàng Gold', N'#d4af37', 15290000.00, 6, N'/uploads/products/cooktop-bosch-gold.svg', 0),
(130, 17, N'CKO-18-BLK', N'1.8 Lít - Đen Nhám', N'1.8 Lít', N'Đen Nhám', N'#1f2937', 7890000.00, 15, N'/uploads/products/ricecooker-cuckoo-black.svg', 1),
(131, 17, N'CKO-18-WHT', N'1.8 Lít - Trắng Sứ', N'1.8 Lít', N'Trắng Sứ', N'#f8fafc', 7990000.00, 12, N'/uploads/products/ricecooker-cuckoo-white.svg', 0),
(132, 17, N'CKO-18-RED', N'1.8 Lít - Đỏ Đô Ruby', N'1.8 Lít', N'Đỏ Đô Ruby', N'#991b1b', 8290000.00, 10, N'/uploads/products/ricecooker-cuckoo-red.svg', 0),
(133, 17, N'CKO-18-GLD', N'1.8 Lít - Vàng Champagne', N'1.8 Lít', N'Vàng Champagne', N'#ca8a04', 8490000.00, 9, N'/uploads/products/ricecooker-cuckoo-gold.svg', 0),
(134, 17, N'CKO-18-NVY', N'1.8 Lít - Xanh Navy', N'1.8 Lít', N'Xanh Navy', N'#1e3a8a', 8190000.00, 10, N'/uploads/products/ricecooker-cuckoo-navy.svg', 0),
(135, 17, N'CKO-10-WHT', N'1.08 Lít - Trắng Sứ', N'1.08 Lít', N'Trắng Sứ', N'#f8fafc', 6490000.00, 11, N'/uploads/products/ricecooker-cuckoo-white.svg', 0),
(136, 17, N'CKO-10-RED', N'1.08 Lít - Đỏ Đô Ruby', N'1.08 Lít', N'Đỏ Đô Ruby', N'#991b1b', 6690000.00, 8, N'/uploads/products/ricecooker-cuckoo-red.svg', 0),
(137, 18, N'DLG-CF-BLK', N'Tiêu Chuẩn - Đen Carbon', N'Tiêu Chuẩn', N'Đen Carbon', N'#18181b', 15990000.00, 10, N'/uploads/products/coffee-delonghi-black.svg', 1),
(138, 18, N'DLG-CF-SLV', N'Tiêu Chuẩn - Bạc Titan', N'Tiêu Chuẩn', N'Bạc Titan', N'#94a3b8', 16490000.00, 9, N'/uploads/products/coffee-delonghi-silver.svg', 0),
(139, 18, N'DLG-CF-RED', N'Tiêu Chuẩn - Đỏ Espresso', N'Tiêu Chuẩn', N'Đỏ Espresso', N'#b91c1c', 16790000.00, 8, N'/uploads/products/coffee-delonghi-red.svg', 0),
(140, 18, N'DLG-CF-TEL', N'Tiêu Chuẩn - Xanh Cổ Vịt', N'Tiêu Chuẩn', N'Xanh Cổ Vịt', N'#0f766e', 16690000.00, 7, N'/uploads/products/coffee-delonghi-teal.svg', 0),
(141, 18, N'DLG-CF-CRM', N'Tiêu Chuẩn - Kem Vintage', N'Tiêu Chuẩn', N'Kem Vintage', N'#d6c0a1', 16590000.00, 8, N'/uploads/products/coffee-delonghi-cream.svg', 0),
(142, 18, N'DLG-CF-LAT-BLK', N'Bản LatteCrema - Đen Carbon', N'Có Bình LatteCrema', N'Đen Carbon', N'#18181b', 18990000.00, 7, N'/uploads/products/coffee-delonghi-black.svg', 0),
(143, 18, N'DLG-CF-LAT-SLV', N'Bản LatteCrema - Bạc Titan', N'Có Bình LatteCrema', N'Bạc Titan', N'#94a3b8', 19490000.00, 6, N'/uploads/products/coffee-delonghi-silver.svg', 0),
(144, 19, N'DYS-TP09-WHT', N'Tiêu Chuẩn - Trắng Bạc', N'Tiêu Chuẩn', N'Trắng Bạc', N'#f8fafc', 16490000.00, 12, N'/uploads/products/fan-dyson-white.svg', 1),
(145, 19, N'DYS-TP09-GLD', N'Tiêu Chuẩn - Vàng Đồng Gold', N'Tiêu Chuẩn', N'Vàng Đồng Gold', N'#d4af37', 17490000.00, 10, N'/uploads/products/fan-dyson-gold.svg', 0),
(146, 19, N'DYS-TP09-NVY', N'Tiêu Chuẩn - Xanh Phổ Prussian', N'Tiêu Chuẩn', N'Xanh Phổ Prussian', N'#1e3a8a', 17890000.00, 8, N'/uploads/products/fan-dyson-navy.svg', 0),
(147, 19, N'DYS-TP09-BLK', N'Tiêu Chuẩn - Đen Niken', N'Tiêu Chuẩn', N'Đen Niken', N'#1f2937', 16990000.00, 11, N'/uploads/products/fan-dyson-black.svg', 0),
(148, 19, N'DYS-TP09-ROS', N'Tiêu Chuẩn - Hồng Rose Gold', N'Tiêu Chuẩn', N'Hồng Rose Gold', N'#db2777', 17590000.00, 9, N'/uploads/products/fan-dyson-rose.svg', 0),
(149, 19, N'DYS-TP09-PRO-WHT', N'Kèm Lõi HEPA - Trắng Bạc', N'Kèm Lõi HEPA', N'Trắng Bạc', N'#f8fafc', 18290000.00, 7, N'/uploads/products/fan-dyson-white.svg', 0),
(150, 19, N'DYS-TP09-PRO-GLD', N'Kèm Lõi HEPA - Vàng Đồng Gold', N'Kèm Lõi HEPA', N'Vàng Đồng Gold', N'#d4af37', 19290000.00, 6, N'/uploads/products/fan-dyson-gold.svg', 0),
(151, 20, N'KRF-U95-BLK', N'Tiêu Chuẩn - Đen Gương', N'Tiêu Chuẩn', N'Đen Gương', N'#0f172a', 8290000.00, 15, N'/uploads/products/water-karofi-black.svg', 1),
(152, 20, N'KRF-U95-EMR', N'Tiêu Chuẩn - Xanh Ngọc Bích', N'Tiêu Chuẩn', N'Xanh Ngọc Bích', N'#047857', 8590000.00, 12, N'/uploads/products/water-karofi-emerald.svg', 0),
(153, 20, N'KRF-U95-WHT', N'Tiêu Chuẩn - Trắng Ngọc Trai', N'Tiêu Chuẩn', N'Trắng Ngọc Trai', N'#f8fafc', 8390000.00, 14, N'/uploads/products/water-karofi-white.svg', 0),
(154, 20, N'KRF-U95-GRY', N'Tiêu Chuẩn - Xám Titan', N'Tiêu Chuẩn', N'Xám Titan', N'#475569', 8490000.00, 11, N'/uploads/products/water-karofi-grey.svg', 0),
(155, 20, N'KRF-U95-GLD', N'Tiêu Chuẩn - Vàng Champagne', N'Tiêu Chuẩn', N'Vàng Champagne', N'#ca8a04', 8790000.00, 9, N'/uploads/products/water-karofi-gold.svg', 0),
(156, 20, N'KRF-U95-PRO-BLK', N'Kèm Bộ Lõi 2 Năm - Đen Gương', N'Kèm Bộ Lõi 2 Năm', N'Đen Gương', N'#0f172a', 9490000.00, 10, N'/uploads/products/water-karofi-black.svg', 0),
(157, 20, N'KRF-U95-PRO-EMR', N'Kèm Bộ Lõi 2 Năm - Xanh Ngọc Bích', N'Kèm Bộ Lõi 2 Năm', N'Xanh Ngọc Bích', N'#047857', 9790000.00, 8, N'/uploads/products/water-karofi-emerald.svg', 0),
(158, 21, N'SHP-16-WHT', N'16 Lít/ngày - Trắng Sứ', N'16 Lít/ngày', N'Trắng Sứ', N'#ffffff', 6990000.00, 14, N'/uploads/products/dehumidifier-sharp-white.svg', 1),
(159, 21, N'SHP-16-GRY', N'16 Lít/ngày - Xám Bạc', N'16 Lít/ngày', N'Xám Bạc', N'#94a3b8', 7190000.00, 11, N'/uploads/products/dehumidifier-sharp-grey.svg', 0),
(160, 21, N'SHP-16-MNT', N'16 Lít/ngày - Xanh Bạc Hà', N'16 Lít/ngày', N'Xanh Bạc Hà', N'#2dd4bf', 7290000.00, 10, N'/uploads/products/dehumidifier-sharp-mint.svg', 0),
(161, 21, N'SHP-16-BEI', N'16 Lít/ngày - Vàng Kem Pastel', N'16 Lít/ngày', N'Vàng Kem Pastel', N'#e5c687', 7290000.00, 9, N'/uploads/products/dehumidifier-sharp-beige.svg', 0),
(162, 21, N'SHP-16-NVY', N'16 Lít/ngày - Xanh Navy', N'16 Lít/ngày', N'Xanh Navy', N'#1e3a8a', 7390000.00, 8, N'/uploads/products/dehumidifier-sharp-navy.svg', 0),
(163, 21, N'SHP-20-WHT', N'20 Lít/ngày - Trắng Sứ', N'20 Lít/ngày', N'Trắng Sứ', N'#ffffff', 8490000.00, 9, N'/uploads/products/dehumidifier-sharp-white.svg', 0),
(164, 21, N'SHP-20-MNT', N'20 Lít/ngày - Xanh Bạc Hà', N'20 Lít/ngày', N'Xanh Bạc Hà', N'#2dd4bf', 8790000.00, 7, N'/uploads/products/dehumidifier-sharp-mint.svg', 0),
(165, 22, N'AQR-G4-GRY', N'Tiêu Chuẩn - Xám Không Gian', N'Tiêu Chuẩn', N'Xám Không Gian', N'#475569', 2890000.00, 18, N'/uploads/products/doorbell-aqara-grey.svg', 1),
(166, 22, N'AQR-G4-BLK', N'Tiêu Chuẩn - Đen Obsidian', N'Tiêu Chuẩn', N'Đen Obsidian', N'#18181b', 2990000.00, 15, N'/uploads/products/doorbell-aqara-black.svg', 0),
(167, 22, N'AQR-G4-WHT', N'Tiêu Chuẩn - Trắng Sứ', N'Tiêu Chuẩn', N'Trắng Sứ', N'#f1f5f9', 2990000.00, 14, N'/uploads/products/doorbell-aqara-white.svg', 0),
(168, 22, N'AQR-G4-GLD', N'Tiêu Chuẩn - Vàng Đồng', N'Tiêu Chuẩn', N'Vàng Đồng', N'#ca8a04', 3190000.00, 10, N'/uploads/products/doorbell-aqara-gold.svg', 0),
(169, 22, N'AQR-G4-128-GRY', N'Kèm Thẻ 128GB - Xám Không Gian', N'Kèm Thẻ 128GB', N'Xám Không Gian', N'#475569', 3390000.00, 12, N'/uploads/products/doorbell-aqara-grey.svg', 0),
(170, 22, N'AQR-G4-128-BLK', N'Kèm Thẻ 128GB - Đen Obsidian', N'Kèm Thẻ 128GB', N'Đen Obsidian', N'#18181b', 3490000.00, 10, N'/uploads/products/doorbell-aqara-black.svg', 0),
(171, 23, N'PHI-702-BLK', N'Tiêu Chuẩn - Đen Huyền Bí', N'Tiêu Chuẩn', N'Đen Huyền Bí', N'#18181b', 6890000.00, 14, N'/uploads/products/smartlock-philips-black.svg', 1),
(172, 23, N'PHI-702-COP', N'Tiêu Chuẩn - Đồng Đỏ Cổ Điển', N'Tiêu Chuẩn', N'Đồng Đỏ Cổ Điển', N'#9a3412', 7190000.00, 10, N'/uploads/products/smartlock-philips-copper.svg', 0),
(173, 23, N'PHI-702-GLD', N'Tiêu Chuẩn - Vàng Champagne', N'Tiêu Chuẩn', N'Vàng Champagne', N'#d4af37', 7390000.00, 9, N'/uploads/products/smartlock-philips-gold.svg', 0),
(174, 23, N'PHI-702-SLV', N'Tiêu Chuẩn - Bạc Titan', N'Tiêu Chuẩn', N'Bạc Titan', N'#94a3b8', 7090000.00, 11, N'/uploads/products/smartlock-philips-silver.svg', 0),
(175, 23, N'PHI-702-NVY', N'Tiêu Chuẩn - Xanh Navy', N'Tiêu Chuẩn', N'Xanh Navy', N'#1e3a8a', 7290000.00, 8, N'/uploads/products/smartlock-philips-navy.svg', 0),
(176, 23, N'PHI-702-INS-BLK', N'Kèm Lắp Đặt - Đen Huyền Bí', N'Kèm Lắp Đặt', N'Đen Huyền Bí', N'#18181b', 7590000.00, 10, N'/uploads/products/smartlock-philips-black.svg', 0),
(177, 23, N'PHI-702-INS-GLD', N'Kèm Lắp Đặt - Vàng Champagne', N'Kèm Lắp Đặt', N'Vàng Champagne', N'#d4af37', 8090000.00, 7, N'/uploads/products/smartlock-philips-gold.svg', 0),
(178, 24, N'LG-C4-55-BLK', N'55 inch - Đen Obsidian', N'55 inch', N'Đen Obsidian', N'#0f172a', 28990000.00, 10, N'/uploads/products/tv-lg-oled-black.svg', 1),
(179, 24, N'LG-C4-55-SLV', N'55 inch - Bạc Bạch Kim', N'55 inch', N'Bạc Bạch Kim', N'#cbd5e1', 29490000.00, 8, N'/uploads/products/tv-lg-oled-silver.svg', 0),
(180, 24, N'LG-C4-55-GLD', N'55 inch - Vàng Champagne', N'55 inch', N'Vàng Champagne', N'#d4af37', 29990000.00, 7, N'/uploads/products/tv-lg-oled-gold.svg', 0),
(181, 24, N'LG-C4-55-NVY', N'55 inch - Xanh Navy Titan', N'55 inch', N'Xanh Navy Titan', N'#1e3a8a', 29690000.00, 8, N'/uploads/products/tv-lg-oled-navy.svg', 0),
(182, 24, N'LG-C4-65-BLK', N'65 inch - Đen Obsidian', N'65 inch', N'Đen Obsidian', N'#0f172a', 38990000.00, 8, N'/uploads/products/tv-lg-oled-black.svg', 0),
(183, 24, N'LG-C4-65-SLV', N'65 inch - Bạc Bạch Kim', N'65 inch', N'Bạc Bạch Kim', N'#cbd5e1', 39490000.00, 6, N'/uploads/products/tv-lg-oled-silver.svg', 0),
(184, 24, N'LG-C4-77-BLK', N'77 inch - Đen Obsidian', N'77 inch', N'Đen Obsidian', N'#0f172a', 58990000.00, 5, N'/uploads/products/tv-lg-oled-black.svg', 0);
GO
SET IDENTITY_INSERT dbo.[product_variants] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: product_images (31 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[product_images] ON;
GO
INSERT INTO dbo.[product_images] ([imageid], [productid], [image_url], [display_order], [is_primary]) VALUES
(1, 1, N'/uploads/products/tv-samsung-crystal.jpg', 1, 1),
(2, 1, N'/uploads/products/tv-samsung-crystal-side.svg', 2, 0),
(3, 1, N'/uploads/products/tv-samsung-crystal-room.svg', 3, 0),
(4, 2, N'/uploads/products/tv-sony-bravia.jpg', 1, 1),
(5, 2, N'/uploads/products/tv-sony-bravia-angle.svg', 2, 0),
(6, 3, N'/uploads/products/soundbar-samsung.jpg', 1, 1),
(7, 4, N'/uploads/products/fridge-lg-sidebyside.jpg', 1, 1),
(8, 4, N'/uploads/products/fridge-lg-open.svg', 2, 0),
(9, 5, N'/uploads/products/fridge-panasonic.jpg', 1, 1),
(10, 6, N'/uploads/products/washing-machine-lg.jpg', 1, 1),
(11, 6, N'/uploads/products/washing-machine-lg-open.svg', 2, 0),
(12, 7, N'/uploads/products/washing-machine-electrolux.jpg', 1, 1),
(13, 8, N'/uploads/products/ac-daikin-inverter.svg', 1, 1),
(14, 8, N'/uploads/products/ac-daikin-remote.svg', 2, 0),
(15, 9, N'/uploads/products/ac-panasonic-nanoe.svg', 1, 1),
(16, 10, N'/uploads/products/robot-dreame-l10s.jpg', 1, 1),
(17, 10, N'/uploads/products/robot-dreame-station.svg', 2, 0),
(18, 11, N'/uploads/products/robot-roborock-qrevo.jpg', 1, 1),
(19, 12, N'/uploads/products/airpurifier-xiaomi-pro4.svg', 1, 1),
(20, 13, N'/uploads/products/airfryer-philips.svg', 1, 1),
(21, 14, N'/uploads/products/smartlock-kaadas.jpg', 1, 1),
(22, 15, N'/uploads/products/camera-ezviz-c8w.svg', 1, 1),
(23, 16, N'/uploads/products/cooktop-bosch-black.svg', 1, 1),
(24, 17, N'/uploads/products/ricecooker-cuckoo-black.svg', 1, 1),
(25, 18, N'/uploads/products/coffee-delonghi-black.svg', 1, 1),
(26, 19, N'/uploads/products/fan-dyson-white.svg', 1, 1),
(27, 20, N'/uploads/products/water-karofi-black.svg', 1, 1),
(28, 21, N'/uploads/products/dehumidifier-sharp-white.svg', 1, 1),
(29, 22, N'/uploads/products/doorbell-aqara-grey.svg', 1, 1),
(30, 23, N'/uploads/products/smartlock-philips-black.svg', 1, 1),
(31, 24, N'/uploads/products/tv-lg-oled-black.svg', 1, 1);
GO
SET IDENTITY_INSERT dbo.[product_images] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: orders (12 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[orders] ON;
GO
INSERT INTO dbo.[orders] ([orderid], [order_date], [shipping_address], [status], [total_amount], [userid], [discount_amount], [voucherid]) VALUES
(101, '2026-11-22 14:44:59.676', N'Số 125 Cầu Giấy, Phường Quan Hoa, Quận Cầu Giấy, Hà Nội', N'PENDING', 15490000.00, 8, 0.00, NULL),
(102, '2026-11-22 14:59:59.676', N'284 Nguyễn Trãi, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', N'SHIPPING', 12990000.00, 11, 0.00, NULL),
(103, '2026-11-22 10:09:59.676', N'56 Quang Trung, Phường Thạch Thang, Quận Hải Châu, Đà Nẵng', N'SHIPPING', 8690000.00, 9, 0.00, NULL),
(104, '2026-11-21 15:09:59.676', N'Số 125 Cầu Giấy, Phường Quan Hoa, Quận Cầu Giấy, Hà Nội', N'COMPLETED', 3490000.00, 8, 0.00, NULL),
(105, '2026-11-20 15:09:59.676', N'284 Nguyễn Trãi, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', N'COMPLETED', 9290000.00, 11, 0.00, NULL),
(106, '2026-11-22 19:58:30.820', N'Số 45 Lê Duẩn, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh', N'PENDING', 10990000.00, 12, 0.00, NULL),
(107, '2026-11-20 19:58:30.820', N'Số 88 Phố Huế, Phường Ngô Thì Nhậm, Quận Hai Bà Trưng, Hà Nội', N'COMPLETED', 13990000.00, 13, 0.00, NULL),
(108, '2026-11-19 19:58:30.820', N'Số 125 Cầu Giấy, Phường Quan Hoa, Quận Cầu Giấy, Hà Nội', N'COMPLETED', 12990000.00, 8, 0.00, NULL),
(109, '2026-11-18 19:58:30.820', N'284 Nguyễn Trãi, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', N'COMPLETED', 8690000.00, 11, 0.00, NULL),
(110, '2026-11-17 19:58:30.820', N'Chung cư Vinhomes Central Park, 208 Nguyễn Hữu Cảnh, Bình Thạnh, TP.HCM', N'COMPLETED', 9290000.00, 12, 0.00, NULL),
(111, '2026-11-20 19:58:30.820', N'Số 88 Phố Huế, Phường Ngô Thì Nhậm, Quận Hai Bà Trưng, Hà Nội', N'CANCELLED', 4680000.00, 13, 0.00, NULL),
(112, '2026-11-18 19:58:30.820', N'56 Quang Trung, Phường Thạch Thang, Quận Hải Châu, Đà Nẵng', N'CANCELLED', 7890000.00, 9, 0.00, NULL);
GO
SET IDENTITY_INSERT dbo.[orders] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: order_details (13 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[order_details] ON;
GO
INSERT INTO dbo.[order_details] ([order_detailid], [price], [quantity], [orderid], [productid], [variantid], [variant_info]) VALUES
(38, 15490000.00, 1, 101, 1, 3, N'65 inch - Đen Titan'),
(39, 12990000.00, 1, 102, 10, 23, N'Tiêu Chuẩn - Trắng Ceramic'),
(40, 8690000.00, 1, 103, 6, 13, N'9.0 Kg - Trắng Sứ'),
(41, 3490000.00, 1, 104, 13, 29, N'7.2 Lít - Đen Viền Đồng'),
(42, 9290000.00, 1, 105, 8, 18, N'1.0 HP (9000 BTU) - Trắng Ngọc'),
(43, 10990000.00, 1, 106, 2, 4, N'50 inch - Đen Carbon'),
(44, 13990000.00, 1, 107, 4, 9, N'519 Lít - Bạc Thép'),
(45, 12990000.00, 1, 108, 10, 23, N'Bản Quốc Tế - Trắng Tinh Khôi'),
(46, 8690000.00, 1, 109, 6, 14, N'9 Kg - Trắng Tinh Khiết'),
(47, 9290000.00, 1, 110, 8, 19, N'1.0 HP (9000 BTU) - Trắng Sứ'),
(48, 1890000.00, 1, 111, 12, 27, N'Bản Quốc Tế - Trắng Tinh Khôi'),
(49, 2790000.00, 1, 111, 13, 29, N'7.2 Lít - Đen Bóng'),
(50, 7890000.00, 1, 112, 14, 31, N'Nhận diện khuôn mặt Face 3D - Đồng Cổ');
GO
SET IDENTITY_INSERT dbo.[order_details] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: order_status_history (19 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[order_status_history] ON;
GO
INSERT INTO dbo.[order_status_history] ([history_id], [orderid], [from_status], [to_status], [updated_by], [action_title], [note], [created_at]) VALUES
(1, 101, NULL, N'PENDING', N'Trịnh Khắc Hiền', N'Khách đặt hàng thành công', N'Đơn hàng mới được tạo trực tuyến. Hình thức thanh toán: Tiền mặt khi nhận hàng (COD)', '2026-11-22 15:03:40.153'),
(2, 102, NULL, N'PENDING', N'Trịnh Thảo Nhi', N'Khách đặt hàng thành công', N'Đơn hàng mới được tạo trực tuyến. Hình thức thanh toán: Chuyển khoản online VNPay', '2026-11-22 15:18:40.153'),
(3, 103, NULL, N'PENDING', N'Giang Minh', N'Khách đặt hàng thành công', N'Đơn hàng được khởi tạo qua website.', '2026-11-22 10:28:40.153'),
(4, 103, N'PENDING', N'SHIPPING', N'admin', N'Bàn giao vận chuyển & Bắt đầu giao hàng', N'Kỹ thuật viên đã nhận thiết bị tại kho Đà Nẵng và đang liên hệ giao hàng.', '2026-11-22 11:28:40.153'),
(5, 104, NULL, N'PENDING', N'Trịnh Khắc Hiền', N'Khách đặt hàng thành công', N'Đơn hàng thanh toán VNPay', '2026-11-21 15:28:40.153'),
(6, 104, N'PENDING', N'SHIPPING', N'admin', N'Bàn giao vận chuyển', N'Hàng đã xuất kho và bàn giao cho nhân viên giao vận.', '2026-11-21 19:28:40.153'),
(7, 104, N'SHIPPING', N'COMPLETED', N'admin', N'Giao hàng thành công & Hoàn tất đơn', N'Khách hàng đã nhận nồi chiên không dầu Philips, kiểm tra máy hoạt động tốt.', '2026-11-21 21:28:40.153'),
(8, 105, NULL, N'PENDING', N'Trịnh Thảo Nhi', N'Khách đặt hàng thành công', N'Đơn hàng mới tạo', '2026-11-20 15:28:40.153'),
(9, 105, N'PENDING', N'SHIPPING', N'admin', N'Bàn giao vận chuyển & Khảo sát lắp đặt', N'Kỹ thuật viên mang theo ống đồng và vật tư lắp đặt điều hòa.', '2026-11-21 15:28:40.153'),
(10, 105, N'SHIPPING', N'COMPLETED', N'admin', N'Lắp đặt hoàn tất & Thu tiền COD', N'Đã hoàn tất hút chân không, kiểm tra độ lạnh máy Daikin và thu đủ tiền mặt.', '2026-11-22 03:28:40.153'),
(11, 102, N'PENDING', N'PENDING', N'admin', N'Ghi chú tiến độ', N'Đã gọi điện xác nhận, khách nhận hàng trước 17h', '2026-11-22 15:31:28.004'),
(12, 102, N'PENDING', N'SHIPPING', N'admin', N'Bàn giao vận chuyển & Bắt đầu giao hàng', N'Admin đã xác nhận đơn hàng, hoàn tất đóng gói và bàn giao kỹ thuật viên đi giao tận nơi.', '2026-11-22 15:31:38.085'),
(13, 106, NULL, N'PENDING', N'Khách hàng', N'Đặt hàng thành công', N'Khách hàng đặt hàng trực tuyến phương thức thanh toán COD khi nhận hàng.', '2026-11-22 19:58:30.823'),
(14, 107, NULL, N'PENDING', N'Khách hàng', N'Đặt hàng thành công', N'Thanh toán qua cổng VNPay thành công.', '2026-11-20 19:58:30.826'),
(15, 107, N'PENDING', N'SHIPPING', N'admin', N'Xác nhận và giao vận chuyển', N'Đã xuất kho FlareHub Hà Nội, bàn giao đơn vị vận chuyển Viettel Post.', '2026-11-20 21:58:30.826'),
(16, 107, N'SHIPPING', N'COMPLETED', N'admin', N'Giao hàng thành công', N'Khách hàng đã nhận tủ lạnh và kỹ thuật viên hoàn tất lắp đặt bàn giao.', '2026-11-20 23:58:30.826'),
(17, 108, N'SHIPPING', N'COMPLETED', N'admin', N'Giao hàng thành công', N'Giao robot Dreame thành công, khách đã kích hoạt bảo hành điện tử.', '2026-11-19 19:58:30.826'),
(18, 111, N'PENDING', N'CANCELLED', N'Khách hàng', N'Hủy đơn hàng', N'Khách đổi ý muốn đặt combo khác cao cấp hơn.', '2026-11-20 19:58:30.826'),
(19, 112, N'PENDING', N'CANCELLED', N'Khách hàng', N'Hủy đơn hàng', N'Khách hàng chọn nhầm địa chỉ nhận hàng.', '2026-11-18 19:58:30.826');
GO
SET IDENTITY_INSERT dbo.[order_status_history] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: payments (12 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[payments] ON;
GO
INSERT INTO dbo.[payments] ([paymentid], [method], [payment_date], [status], [transaction_code], [orderid]) VALUES
(23, N'CASH', NULL, N'PENDING', NULL, 101),
(24, N'VNPAY', NULL, N'PENDING', NULL, 102),
(25, N'CASH', NULL, N'PENDING', NULL, 103),
(26, N'VNPAY', '2026-11-21 15:13:04.713', N'SUCCESS', N'VNPAY20261121104', 104),
(27, N'CASH', '2026-11-20 15:13:04.713', N'SUCCESS', N'CASH_RECEIPT_105', 105),
(28, N'COD', NULL, N'PENDING', NULL, 106),
(29, N'VNPAY', '2026-11-20 19:58:30.823', N'COMPLETED', N'VNP14829371', 107),
(30, N'VNPAY', '2026-11-19 19:58:30.823', N'COMPLETED', N'VNP14829382', 108),
(31, N'COD', '2026-11-18 19:58:30.823', N'COMPLETED', N'COD_PAID_009', 109),
(32, N'VNPAY', '2026-11-17 19:58:30.823', N'COMPLETED', N'VNP14829405', 110),
(33, N'COD', NULL, N'CANCELLED', NULL, 111),
(34, N'COD', NULL, N'CANCELLED', NULL, 112);
GO
SET IDENTITY_INSERT dbo.[payments] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: product_reviews (14 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[product_reviews] ON;
GO
INSERT INTO dbo.[product_reviews] ([reviewid], [comment], [created_date], [rating], [productid], [userid], [updated_date]) VALUES
(5, N'Tivi Samsung 4K màn hình cực nét, xem bóng đá với phim chiếu rạp rất đã mắt. Kỹ thuật viên FlareHub hỗ trợ treo tường nhiệt tình và cẩn thận!', '2026-11-17 19:57:57.803', 5, 1, 8, NULL),
(6, N'Thiết kế viền siêu mỏng sang trọng, màu sắc rực rỡ, giao diện Tizen OS mượt mà dễ dùng cho cả người lớn tuổi trong nhà.', '2026-11-19 19:57:57.803', 5, 1, 11, NULL),
(7, N'Google Tivi Sony chất âm đỉnh cao, hình ảnh chiều sâu tốt đặc trưng của dòng Bravia. Mua đợt trợ giá thu cũ đổi mới tiết kiệm được 2 triệu.', '2026-11-18 19:57:57.803', 5, 2, 12, NULL),
(8, N'Loa Soundbar Samsung âm bass uy lực, kết nối bluetooth với tivi nhanh chóng chỉ 1 chạm, nghe nhạc rất êm.', '2026-11-20 19:57:57.803', 4, 3, 13, NULL),
(9, N'Tủ lạnh LG Side by Side dung tích lớn để đồ cả tuần thoải mái, chạy cực kỳ êm không hề có tiếng ồn. Công nghệ làm lạnh LinearCooling rau củ để 5 ngày vẫn tươi xanh.', '2026-11-16 19:57:57.803', 5, 4, 8, NULL),
(10, N'Giao hàng đúng hẹn trong 2 tiếng, nhân viên khiêng lên tận tầng 2 lắp đặt hướng dẫn chu đáo. Đáng tiền!', '2026-11-21 19:57:57.803', 5, 4, 9, NULL),
(11, N'Máy giặt LG AI DD thông minh tự cân lượng đồ để chỉnh chu trình giặt, quần áo giặt xong thơm tho và không bị nhăn rách sợi vải.', '2026-11-18 19:57:57.803', 5, 6, 11, NULL),
(12, N'Chế độ giặt hơi nước diệt khuẩn rất tốt cho đồ em bé. Máy êm ru lúc vắt tốc độ cao 1400 vòng.', '2026-11-19 19:57:57.803', 4, 6, 12, NULL),
(13, N'Điều hòa Daikin làm lạnh sâu và dễ chịu, bật cả đêm không bị khô họng, hóa đơn tiền điện tháng vừa rồi giảm rõ rệt.', '2026-11-17 19:57:57.803', 5, 8, 13, NULL),
(14, N'Robot Dreame L10s Ultra đúng là chân ái giải phóng sức lao động! Tự động giặt giẻ sấy khô nước nóng, lau nhà sạch bóng không tì vết.', '2026-11-20 19:57:57.803', 5, 10, 8, NULL),
(15, N'Bản đồ laser quét cực chuẩn, né dây điện và đồ chơi rất thông minh. Khuyên mọi người nên đầu tư.', '2026-11-21 19:57:57.803', 5, 10, 11, NULL),
(16, N'Roborock Q Revo lau xoay kép đánh bay vết bẩn cà phê khô, trạm sạc đa năng rất tiện lợi.', '2026-11-19 19:57:57.803', 4, 11, 9, NULL),
(17, N'Máy lọc không khí Xiaomi chạy êm, cảm biến bụi mịn PM2.5 nhạy, không khí phòng ngủ thoáng đãng hẳn.', '2026-11-20 19:57:57.803', 5, 12, 12, NULL),
(18, N'Nồi chiên Philips 7.2L nướng được cả con gà lớn, giòn ngoài mềm trong không cần dầu mỡ, cả nhà ai cũng thích.', '2026-11-21 19:57:57.803', 5, 13, 13, NULL);
GO
SET IDENTITY_INSERT dbo.[product_reviews] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: wishlists (7 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[wishlists] ON;
GO
INSERT INTO dbo.[wishlists] ([wishlistid], [created_date], [productid], [userid]) VALUES
(18, '2026-11-22 19:57:57.803', 2, 8),
(19, '2026-11-22 19:57:57.803', 10, 8),
(20, '2026-11-22 19:57:57.803', 4, 11),
(21, '2026-11-22 19:57:57.803', 8, 11),
(22, '2026-11-22 19:57:57.803', 1, 9),
(23, '2026-11-22 19:57:57.803', 14, 12),
(24, '2026-11-22 19:57:57.803', 6, 13);
GO
SET IDENTITY_INSERT dbo.[wishlists] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: admin_action_logs (3 dòng)
-- -------------------------------------------------------------
SET IDENTITY_INSERT dbo.[admin_action_logs] ON;
GO
INSERT INTO dbo.[admin_action_logs] ([logid], [action], [admin_username], [created_date], [detail], [target_userid], [target_username]) VALUES
(1, N'Khóa tài kho?n', N'admin', '2026-10-25 12:24:27.480', N'v?nh vi?n', 9, N'Minh'),
(2, N'M? khóa', N'admin', '2026-10-25 19:51:30.091', N'M? khóa th? công', 9, N'Minh'),
(3, N'Khóa tài kho?n', N'admin', '2026-10-25 19:52:32.164', N'v?nh vi?n', 9, N'Minh');
GO
SET IDENTITY_INSERT dbo.[admin_action_logs] OFF;
GO

