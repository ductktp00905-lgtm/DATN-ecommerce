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
-- Dữ liệu bảng: products (48 dòng)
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
(16, '2026-12-18 03:20:00.000', N'Mặt kính Schott Ceran cao cấp nhập khẩu Đức chịu lực chịu nhiệt 1000°C, 2 vùng nấu cảm ứng từ PowerBoost gia nhiệt siêu tốc, 9 mức công suất trượt DirectSelect cùng khóa trẻ em và cảnh báo nhiệt dư an toàn tuyệt đối.', N'/uploads/products/cooktop-bosch-black.svg', N'Bếp Từ Đôi Cao Cấp Bosch Series 8 PPI82560MS', 12490000.00, 48, '2026-12-18 03:20:00.000', 6),
(17, '2026-12-18 03:20:00.000', N'Công nghệ áp suất kép Twin Pressure độc quyền Hàn Quốc tùy chọn nấu áp suất cực cao cho gạo dẻo hoặc không áp suất cho cơm tơi, lòng nồi phủ men X-Wall Black Shine siêu bền cùng 16 chế độ nấu thông minh.', N'/uploads/products/ricecooker-cuckoo-black.svg', N'Nồi Cơm Điện Cao Tần IH Cuckoo 1.8 Lít CRP-LHTR1010F', 7890000.00, 55, '2026-12-18 03:20:00.000', 6),
(18, '2026-12-18 03:20:00.000', N'Tích hợp cối xay hạt thép không gỉ 13 cấp độ mịn, áp suất bơm chuẩn Ý 15 Bar chiết xuất lớp crema hoàn hảo, hệ thống đánh bọt sữa LatteCrema tự động pha Espresso, Cappuccino, Latte chỉ với một chạm.', N'/uploads/products/coffee-delonghi-black.svg', N'Máy Pha Cà Phê Tự Động DeLonghi Magnifica Evo', 15990000.00, 38, '2026-12-18 03:20:00.000', 6),
(19, '2026-12-18 03:20:00.000', N'Công nghệ Air Multiplier tạo luồng gió mát êm ái không cánh an toàn cho trẻ nhỏ, màng lọc HEPA H13 kết hợp cảm biến xúc tác khử Formaldehyde liên tục, lọc sạch 99.95% bụi siêu mịn 0.1 micron và điều khiển qua app MyDyson.', N'/uploads/products/fan-dyson-white.svg', N'Quạt Không Cánh Lọc Khí Dyson Purifier Cool TP09', 16490000.00, 42, '2026-12-18 03:20:00.000', 7),
(20, '2026-12-18 03:20:00.000', N'Hệ thống 10 lõi lọc Smax công suất mạnh mẽ tích hợp màng RO Purifim Mỹ loại bỏ 99.99% vi khuẩn & kim loại nặng, 2 vòi 3 chế độ Nóng - Lạnh - Tinh khiết cùng công nghệ AioTec giám sát chất lượng nước qua điện thoại.', N'/uploads/products/water-karofi-black.svg', N'Máy Lọc Nước Nóng Lạnh RO Karofi KAQ-U95 Pro 10 Lõi', 8290000.00, 52, '2026-12-18 03:20:00.000', 7),
(21, '2026-12-18 03:20:00.000', N'Giải pháp 2 trong 1 cho mùa nồm ẩm: Công suất hút ẩm mạnh mẽ 16–20 lít/ngày kết hợp công nghệ Plasmacluster Ion mật độ cao diệt nấm mốc, vi khuẩn và chế độ sấy quần áo nhanh không ám mùi.', N'/uploads/products/dehumidifier-sharp-white.svg', N'Máy Hút Ẩm Kiêm Lọc Khí Sharp DW-E16FA Inverter', 6990000.00, 46, '2026-12-18 03:20:00.000', 7),
(22, '2026-12-18 03:20:00.000', N'Camera góc siêu rộng 162° độ phân giải 2K sắc nét, nhận diện khuôn mặt AI cục bộ phân biệt người thân và khách lạ, hỗ trợ Apple HomeKit Secure Video, Google Home, đàm thoại 2 chiều và dùng pin hoặc nguồn trực tiếp linh hoạt.', N'/uploads/products/doorbell-aqara-grey.svg', N'Chuông Cửa Màn Hình Thông Minh Aqara G4 2K AI', 2890000.00, 60, '2026-12-18 03:20:00.000', 8),
(23, '2026-12-18 03:20:00.000', N'Thiết kế tay cầm Push-Pull hiện đại, tích hợp sẵn mô-đun Wi-Fi cấp mã PIN một lần từ xa, cảm biến vân tay bán dẫn FPC siêu nhạy 0.5 giây, tự động chốt khóa an toàn và cảnh báo cạy phá qua ứng dụng Philips EasyKey.', N'/uploads/products/smartlock-philips-black.svg', N'Khóa Cửa Vân Tay Philips DDL702E-5HWS Wi-Fi', 6890000.00, 44, '2026-12-18 03:20:00.000', 8),
(24, '2026-12-18 03:20:00.000', N'Tấm nền OLED evo tự phát sáng cho màu đen tuyệt đối và độ sáng tăng cường Brightness Booster, bộ xử lý AI α9 Gen7 4K, tần số quét 144Hz hỗ trợ G-Sync/FreeSync chuẩn Gaming cùng Dolby Vision & Dolby Atmos sống động.', N'/uploads/products/tv-lg-oled-black.svg', N'Smart Tivi LG OLED evo C4 4K 144Hz Gaming', 28990000.00, 36, '2026-12-18 03:20:00.000', 1),
(25, '2026-12-18 03:20:00.000', N'Công nghệ đèn nền Direct Full Array kiểm soát tương phản chính xác, bộ xử lý NQ4 AI Gen2 nâng cấp hình ảnh 4K, tần số quét 120Hz mượt mà kết hợp Dolby Atmos sống động.', N'/uploads/products/tv-samsung-qled-black.svg', N'Smart Tivi QLED Samsung 4K Q80D 120Hz', 19490000.00, 32, '2026-12-18 03:20:00.000', 1),
(26, '2026-12-18 03:20:00.000', N'Hệ thống âm thanh vòm không dây 5.1.2 tổng công suất 720W, cặp loa vệ tinh tháo rời chạy pin linh hoạt cùng loa siêu trầm 10 inch tái tạo chất âm rạp phim mạnh mẽ.', N'/uploads/products/soundbar-jbl-black.svg', N'Loa Thanh Soundbar JBL Bar 800 Dolby Atmos 5.1.2', 15990000.00, 28, '2026-12-18 03:20:00.000', 1),
(27, '2026-12-18 03:20:00.000', N'Thiết kế mặt kính Bespoke phẳng tinh tế, ngăn Beverage Center lấy nước tự động bên trong, công nghệ làm lạnh vòm All-around Cooling cùng Digital Inverter bảo hành máy nén 20 năm.', N'/uploads/products/fridge-samsung-bespoke-black.svg', N'Tủ Lạnh Samsung Bespoke Multidoor 4 Cánh 648 Lít', 34990000.00, 24, '2026-12-18 03:20:00.000', 2),
(28, '2026-12-18 03:20:00.000', N'Hệ thống làm lạnh quạt kép Dual Fan Cooling làm lạnh độc lập ngăn đông và ngăn mát, ngăn chuyển đổi đa năng Selectable Zone và bộ lọc khử mùi 3 lớp Triple Power.', N'/uploads/products/fridge-hitachi-black.svg', N'Tủ Lạnh Hitachi Inverter 4 Cánh 569 Lít R-WB640PGV1', 24890000.00, 22, '2026-12-18 03:20:00.000', 2),
(29, '2026-12-18 03:20:00.000', N'Công nghệ Origin Inverter vận hành siêu êm, hệ thống lọc khí PureBio diệt khuẩn khử mùi hiệu quả cùng ngăn điều chỉnh độ ẩm giữ rau củ tươi ngon nhiều ngày.', N'/uploads/products/fridge-toshiba-black.svg', N'Tủ Lạnh Toshiba Inverter 511 Lít Multi Door GR-RF610WE', 16990000.00, 26, '2026-12-18 03:20:00.000', 2),
(30, '2026-12-18 03:20:00.000', N'Dàn lạnh đồng nguyên chất làm lạnh sâu nhanh đến -18°C, công nghệ Smart Inverter tiết kiệm điện đến 50%, 2 ngăn đông và mát tách biệt kèm bánh xe di chuyển thuận tiện.', N'/uploads/products/freezer-sanaky-white.svg', N'Tủ Đông Inverter Sanaky 365 Lít 2 Ngăn Đông Mát', 7490000.00, 30, '2026-12-18 03:20:00.000', 2),
(31, '2026-12-18 03:20:00.000', N'Thiết kế phẳng tối giản Bespoke, cảm biến AI Wash tự cân chỉnh nước giặt xả và thời gian giặt, bong bóng siêu mịn EcoBubble đánh bật vết bẩn ở nước lạnh bảo vệ sợi vải.', N'/uploads/products/washer-samsung-white.svg', N'Máy Giặt Samsung Bespoke AI EcoBubble 12 Kg', 11490000.00, 28, '2026-12-18 03:20:00.000', 3),
(32, '2026-12-18 03:20:00.000', N'Công nghệ sấy bơm nhiệt HeatPump bảo vệ sợi vải không co rút, tiết kiệm điện vượt trội, tích hợp bình ngưng tự động làm sạch và kết nối điều khiển qua ứng dụng LG ThinQ.', N'/uploads/products/dryer-lg-white.svg', N'Máy Sấy Bơm Nhiệt LG Dual Inverter HeatPump 9 Kg', 14990000.00, 24, '2026-12-18 03:20:00.000', 3),
(33, '2026-12-18 03:20:00.000', N'Công nghệ giặt nước nóng StainMaster+ diệt khuẩn 99.99% và đánh bay vết dầu mỡ, hệ thống tạo bọt siêu mịn ActiveFoam kết hợp cảm biến 3Di Inverter tiết kiệm điện nước.', N'/uploads/products/washer-panasonic-silver.svg', N'Máy Giặt Panasonic Inverter 10.5 Kg StainMaster+', 10290000.00, 26, '2026-12-18 03:20:00.000', 3),
(34, '2026-12-18 03:20:00.000', N'Công nghệ sấy đảo chiều Reverse Tumbling giảm nhăn quần áo đến 32%, cảm biến thông minh Smart Sensor tự điều chỉnh chu trình sấy chống khô quá mức.', N'/uploads/products/dryer-electrolux-white.svg', N'Máy Sấy Thông Hơi Electrolux UltimateCare 8.5 Kg', 8490000.00, 30, '2026-12-18 03:20:00.000', 3),
(35, '2026-12-18 03:20:00.000', N'Máy nén Dual Inverter làm lạnh nhanh hơn 40% và tiết kiệm điện năng đến 70%, tích hợp đèn UVnano khử khuẩn quạt gió bên trong dàn lạnh và kiểm soát năng lượng qua LG ThinQ.', N'/uploads/products/ac-lg-white.svg', N'Điều Hòa LG DualCool Inverter 2 Chiều UVnano', 11890000.00, 32, '2026-12-18 03:20:00.000', 4),
(36, '2026-12-18 03:20:00.000', N'Công nghệ i-Saving tự điều chỉnh nhiệt độ thông minh giúp tiết kiệm điện tối đa, dàn tản nhiệt đồng mạ vàng chống ăn mòn bền bỉ cùng cơ chế tự làm sạch iClean.', N'/uploads/products/ac-casper-white.svg', N'Điều Hòa Casper Inverter EcoCity Tiết Kiệm Điện', 6890000.00, 40, '2026-12-18 03:20:00.000', 4),
(37, '2026-12-18 03:20:00.000', N'Động cơ DC PAM Inverter chuẩn Nhật vận hành êm ái chỉ 21 dB, công nghệ luồng gió 3D Auto phân bổ hơi lạnh đồng đều cùng bộ lọc khử mùi Solar Filter tái sử dụng dễ dàng.', N'/uploads/products/ac-mitsubishi-white.svg', N'Điều Hòa Mitsubishi Heavy Inverter 1.5 HP Siêu Êm', 13490000.00, 26, '2026-12-18 03:20:00.000', 4),
(38, '2026-12-18 03:20:00.000', N'Cánh quạt kép 7+5 tạo luồng gió tự nhiên dịu nhẹ, động cơ không chổi than DC siêu êm, tích hợp pin sạc không dây dùng đến 18 giờ và điều khiển giọng nói qua Mi Home.', N'/uploads/products/fan-xiaomi-white.svg', N'Quạt Đứng Thông Minh Xiaomi Smart Standing Fan 2 Pro', 2190000.00, 45, '2026-12-18 03:20:00.000', 4),
(39, '2026-12-18 03:20:00.000', N'Thiết kế dáng vuông bo góc tiếp cận sát chân tường, lực hút siêu mạnh 8000Pa, trạm sạc OMNI tự giặt khăn nước nóng 55°C, sấy khí nóng và tự động gom rác rảnh tay.', N'/uploads/products/robot-ecovacs-black.svg', N'Robot Hút Bụi Lau Nhà Ecovacs Deebot X2 Omni', 18990000.00, 22, '2026-12-18 03:20:00.000', 5),
(40, '2026-12-18 03:20:00.000', N'Đầu hút Fluffy Optic chiếu tia laser phát hiện bụi mịn vô hình trên sàn cứng, cảm biến Piezo đo kích thước hạt bụi theo thời gian thực và lực hút 240AW mạnh mẽ.', N'/uploads/products/vacuum-dyson-silver.svg', N'Máy Hút Bụi Cầm Tay Không Dây Dyson V15 Detect', 17490000.00, 24, '2026-12-18 03:20:00.000', 5),
(41, '2026-12-18 03:20:00.000', N'Công nghệ sấy hạt khoáng Zeolith độc quyền khô hoàn hảo cả đồ nhựa, động cơ EcoSilence Drive siêu êm 42 dB, 3 giàn rửa linh hoạt VarioFlex và kết nối điều khiển Home Connect.', N'/uploads/products/dishwasher-bosch-silver.svg', N'Máy Rửa Bát Độc Lập Bosch Series 6 14 Bộ SMS6ZCI49E', 23990000.00, 20, '2026-12-18 03:20:00.000', 6),
(42, '2026-12-18 03:20:00.000', N'Dung tích rộng 32 lít tích hợp vi sóng và nướng đối lưu 2 trong 1, công nghệ Inverter rã đông và gia nhiệt đều giúp món ăn chín mềm bên trong, vàng giòn bên ngoài.', N'/uploads/products/microwave-sharp-black.svg', N'Lò Vi Sóng Kiêm Nướng Đối Lưu Sharp 32 Lít Inverter', 3890000.00, 34, '2026-12-18 03:20:00.000', 6),
(43, '2026-12-18 03:20:00.000', N'Dung tích lớn 72 lít chuẩn châu Âu, tính năng nướng hơi nước SteamBake giúp bánh nở xốp vỏ giòn, gia nhiệt đối lưu SurroundCook đều nhiệt mọi tầng khay.', N'/uploads/products/oven-electrolux-black.svg', N'Lò Nướng Âm Tủ Electrolux 72 Lít SteamBake', 12990000.00, 22, '2026-12-18 03:20:00.000', 6),
(44, '2026-12-18 03:20:00.000', N'Thiết kế hút gió 360 độ lọc sạch bụi mịn PM1.0, khí độc và mùi hôi trong không gian đến 60m², cảm biến chất lượng không khí thông minh và chế độ ngủ siêu êm.', N'/uploads/products/purifier-lg-white.svg', N'Máy Lọc Không Khí LG PuriCare 360 Hit AS60GHWG0', 5990000.00, 32, '2026-12-18 03:20:00.000', 7),
(45, '2026-12-18 03:20:00.000', N'Màng lọc RO-Side Stream bản quyền Mỹ nâng cao tỷ lệ thu hồi nước tinh khiết, thiết kế để bàn nhỏ gọn sang trọng với 2 chế độ nước Nóng - Thường tiện lợi và đèn UV diệt khuẩn.', N'/uploads/products/water-aosmith-white.svg', N'Máy Lọc Nước RO Để Bàn AO Smith Z7 Nóng Lạnh', 10490000.00, 28, '2026-12-18 03:20:00.000', 7),
(46, '2026-12-18 03:20:00.000', N'Công nghệ tia nước siêu âm Ultrasonic làm sạch mảng bám kẽ răng dịu nhẹ, 5 mức áp suất tùy chỉnh, chuẩn chống nước IPX7 và sạc nhanh USB-C trong 1 giờ.', N'/uploads/products/flosser-panasonic-white.svg', N'Máy Tăm Nước & Chăm Sóc Răng Miệng Panasonic EW-DJ86', 1890000.00, 48, '2026-12-18 03:20:00.000', 7),
(47, '2026-12-18 03:20:00.000', N'Cảm biến 4MP độ phân giải 2.5K sắc nét, xoay ngang 360° quan sát toàn phòng, phát hiện chuyển động con người bằng AI và hỗ trợ đàm thoại 2 chiều rõ nét.', N'/uploads/products/camera-xiaomi-white.svg', N'Camera Trong Nhà Xoay 360 Xiaomi Smart Camera C400 2.5K', 890000.00, 55, '2026-12-18 03:20:00.000', 8),
(48, '2026-12-18 03:20:00.000', N'Trung tâm điều khiển nhà thông minh hỗ trợ Matter, Thread, Zigbee 3.0 và hồng ngoại IR, lưu trữ kịch bản tự động hóa nội bộ không phụ thuộc đám mây và cấp nguồn PoE/USB-C.', N'/uploads/products/hub-aqara-black.svg', N'Bộ Công Tắc & Cảm Biến Nhà Thông Minh Aqara Hub M3', 2690000.00, 40, '2026-12-18 03:20:00.000', 8);
GO
SET IDENTITY_INSERT dbo.[products] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: product_variants (288 dòng - biến thể tông màu điện tử chân thực cho 48 sản phẩm)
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
(10, 4, N'FR-LG-BLK', N'519 Lít - Đen Gương', N'519 Lít', N'Đen Gương', N'#18181b', 14990000.00, 10, N'/uploads/products/fridge-lg-sidebyside-black.jpg', 0),
(11, 5, N'FR-PAN-SLV', N'322 Lít - Ánh Kim Bạc', N'322 Lít', N'Ánh Kim Bạc', N'#cbd5e1', 9790000.00, 12, N'/uploads/products/fridge-panasonic.jpg', 1),
(12, 5, N'FR-PAN-BLK', N'322 Lít - Đen Ánh Kim', N'322 Lít', N'Đen Ánh Kim', N'#0f172a', 10290000.00, 8, N'/uploads/products/fridge-panasonic-black.jpg', 0),
(13, 6, N'WM-LG-9W', N'9.0 Kg - Trắng Sứ', N'9.0 Kg', N'Trắng Sứ', N'#ffffff', 8690000.00, 12, N'/uploads/products/washing-machine-lg.jpg', 1),
(14, 6, N'WM-LG-9G', N'9.0 Kg - Xám Khói', N'9.0 Kg', N'Xám Khói', N'#475569', 8990000.00, 10, N'/uploads/products/washing-machine-lg-grey.jpg', 0),
(15, 6, N'WM-LG-10G', N'10.5 Kg - Xám Khói', N'10.5 Kg', N'Xám Khói', N'#475569', 10990000.00, 8, N'/uploads/products/washing-machine-lg-10kg-grey.jpg', 0),
(16, 7, N'WM-ELX-W', N'Giặt 10kg/Sấy 7kg - Trắng', N'Giặt 10kg/Sấy 7kg', N'Trắng Tinh Khôi', N'#ffffff', 14290000.00, 10, N'/uploads/products/washing-machine-electrolux-white.jpg', 1),
(17, 7, N'WM-ELX-G', N'Giặt 10kg/Sấy 7kg - Xám Titan', N'Giặt 10kg/Sấy 7kg', N'Xám Titan', N'#334155', 15190000.00, 8, N'/uploads/products/washing-machine-electrolux.jpg', 0),
(18, 8, N'AC-DKN-10', N'1.0 HP (9000 BTU) - Trắng Ngọc', N'1.0 HP (9000 BTU)', N'Trắng Ngọc', N'#f8fafc', 9290000.00, 18, N'/uploads/products/ac-daikin-inverter.svg', 1),
(19, 8, N'AC-DKN-15', N'1.5 HP (12000 BTU) - Trắng Ngọc', N'1.5 HP (12000 BTU)', N'Trắng Ngọc', N'#f8fafc', 11490000.00, 14, N'/uploads/products/ac-daikin-inverter-15.svg', 0),
(20, 8, N'AC-DKN-20', N'2.0 HP (18000 BTU) - Trắng Ngọc', N'2.0 HP (18000 BTU)', N'Trắng Ngọc', N'#f8fafc', 17990000.00, 8, N'/uploads/products/ac-daikin-inverter-20.svg', 0),
(21, 9, N'AC-PAN-10', N'1.0 HP (9000 BTU) - Trắng Sứ', N'1.0 HP (9000 BTU)', N'Trắng Sứ', N'#ffffff', 10490000.00, 18, N'/uploads/products/ac-panasonic-nanoe.svg', 1),
(22, 9, N'AC-PAN-15', N'1.5 HP (12000 BTU) - Trắng Sứ', N'1.5 HP (12000 BTU)', N'Trắng Sứ', N'#ffffff', 12890000.00, 12, N'/uploads/products/ac-panasonic-nanoe-15.svg', 0),
(23, 10, N'RB-DRM-WHT', N'Tiêu Chuẩn - Trắng Ceramic', N'Tiêu Chuẩn', N'Trắng Ceramic', N'#ffffff', 12990000.00, 14, N'/uploads/products/robot-dreame-l10s.jpg', 1),
(24, 10, N'RB-DRM-BLK', N'Tiêu Chuẩn - Đen Mờ', N'Tiêu Chuẩn', N'Đen Mờ', N'#1e293b', 13490000.00, 8, N'/uploads/products/robot-dreame-l10s-black.jpg', 0),
(25, 11, N'RB-ROB-WHT', N'Trạm Đa Năng - Trắng Tinh Khôi', N'Trạm Đa Năng', N'Trắng Tinh Khôi', N'#ffffff', 13590000.00, 12, N'/uploads/products/robot-roborock-qrevo.jpg', 1),
(26, 11, N'RB-ROB-BLK', N'Trạm Đa Năng - Đen Carbon', N'Trạm Đa Năng', N'Đen Carbon', N'#111827', 13990000.00, 8, N'/uploads/products/robot-roborock-qrevo-black.jpg', 0),
(27, 12, N'AP-MI-PRO', N'Bản Pro (35-60m²) - Trắng Tinh Khôi', N'Pro (35-60m²)', N'Trắng Tinh Khôi', N'#ffffff', 3990000.00, 20, N'/uploads/products/airpurifier-xiaomi-pro4.svg', 1),
(28, 12, N'AP-MI-CMP', N'Bản Compact (16-27m²) - Trắng', N'Compact (16-27m²)', N'Trắng Tinh Khôi', N'#ffffff', 1890000.00, 15, N'/uploads/products/airpurifier-xiaomi-compact.svg', 0),
(29, 13, N'AF-PHI-72', N'7.2 Lít - Đen Viền Đồng', N'7.2 Lít', N'Đen Viền Đồng', N'#5c4033', 3490000.00, 15, N'/uploads/products/airfryer-philips.svg', 1),
(30, 13, N'AF-PHI-62', N'6.2 Lít - Đen Viền Bạc', N'6.2 Lít', N'Đen Viền Bạc', N'#94a3b8', 2790000.00, 10, N'/uploads/products/airfryer-philips-silver.svg', 0),
(31, 14, N'LK-KAA-BLK', N'Tiêu Chuẩn - Đen Nhám Titan', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Đen Nhám Titan', N'#1e1e1e', 7890000.00, 10, N'/uploads/products/smartlock-kaadas.jpg', 1),
(32, 14, N'LK-KAA-COP', N'Tiêu Chuẩn - Đồng Đỏ Cổ Điển', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Đồng Đỏ Cổ Điển', N'#6b4f3a', 8290000.00, 8, N'/uploads/products/smartlock-kaadas-copper.jpg', 0),
(33, 15, N'CAM-EZV-32', N'Kèm Thẻ 32GB - Trắng Sứ', N'Kèm Thẻ 32GB', N'Trắng Sứ', N'#ffffff', 1390000.00, 15, N'/uploads/products/camera-ezviz-c8w.svg', 1),
(34, 15, N'CAM-EZV-64', N'Kèm Thẻ 64GB - Trắng Sứ', N'Kèm Thẻ 64GB', N'Trắng Sứ', N'#ffffff', 1590000.00, 15, N'/uploads/products/camera-ezviz-c8w-64gb.svg', 0),
(35, 15, N'CAM-EZV-128', N'Kèm Thẻ 128GB - Trắng Sứ', N'Kèm Thẻ 128GB', N'Trắng Sứ', N'#ffffff', 1850000.00, 10, N'/uploads/products/camera-ezviz-c8w-128gb.svg', 0),
(36, 1, N'SAM-TV-43-SLV', N'43 inch - Bạc Titan', N'43 inch', N'Bạc Titan', N'#94a3b8', 8790000.00, 14, N'/uploads/products/tv-samsung-crystal-43-silver.jpg', 0),
(37, 1, N'SAM-TV-43-GLD', N'43 inch - Xám Than Chì', N'43 inch', N'Xám Than Chì', N'#475569', 8890000.00, 11, N'/uploads/products/tv-samsung-crystal-43-graphite.jpg', 0),
(38, 1, N'SAM-TV-55-SLV', N'55 inch - Bạc Titan', N'55 inch', N'Bạc Titan', N'#94a3b8', 12390000.00, 12, N'/uploads/products/tv-samsung-crystal-55-silver.jpg', 0),
(39, 1, N'SAM-TV-55-GLD', N'55 inch - Xám Than Chì', N'55 inch', N'Xám Than Chì', N'#475569', 12590000.00, 10, N'/uploads/products/tv-samsung-crystal-55-graphite.jpg', 0),
(40, 1, N'SAM-TV-65-SLV', N'65 inch - Bạc Titan', N'65 inch', N'Bạc Titan', N'#94a3b8', 15990000.00, 8, N'/uploads/products/tv-samsung-crystal-65-silver.jpg', 0),
(41, 1, N'SAM-TV-65-GLD', N'65 inch - Xám Than Chì', N'65 inch', N'Xám Than Chì', N'#475569', 16190000.00, 7, N'/uploads/products/tv-samsung-crystal-65-graphite.jpg', 0),
(42, 2, N'SNY-TV-50-SLV', N'50 inch - Xám Bạc', N'50 inch', N'Xám Bạc', N'#94a3b8', 11390000.00, 10, N'/uploads/products/tv-sony-bravia-50-silver.jpg', 0),
(43, 2, N'SNY-TV-50-NVY', N'50 inch - Xám Titan', N'50 inch', N'Xám Titan', N'#334155', 11490000.00, 9, N'/uploads/products/tv-sony-bravia-50-graphite.jpg', 0),
(44, 2, N'SNY-TV-65-SLV', N'65 inch - Xám Bạc', N'65 inch', N'Xám Bạc', N'#94a3b8', 17290000.00, 9, N'/uploads/products/tv-sony-bravia-65-silver.jpg', 0),
(45, 2, N'SNY-TV-65-NVY', N'65 inch - Xám Titan', N'65 inch', N'Xám Titan', N'#334155', 17490000.00, 8, N'/uploads/products/tv-sony-bravia-65-graphite.jpg', 0),
(46, 2, N'SNY-TV-75-SLV', N'75 inch - Xám Bạc', N'75 inch', N'Xám Bạc', N'#94a3b8', 25490000.00, 6, N'/uploads/products/tv-sony-bravia-75-silver.jpg', 0),
(47, 2, N'SNY-TV-75-NVY', N'75 inch - Xám Titan', N'75 inch', N'Xám Titan', N'#334155', 25690000.00, 5, N'/uploads/products/tv-sony-bravia-75-graphite.jpg', 0),
(48, 3, N'SND-SAM-GLD', N'Tiêu chuẩn 360W - Nâu Titan', N'Tiêu chuẩn 360W', N'Nâu Titan', N'#5c4033', 5290000.00, 9, N'/uploads/products/soundbar-samsung-bronze.jpg', 0),
(49, 3, N'SND-SAM-NVY', N'Tiêu chuẩn 360W - Xám Than Chì', N'Tiêu chuẩn 360W', N'Xám Than Chì', N'#475569', 5190000.00, 11, N'/uploads/products/soundbar-samsung-graphite.jpg', 0),
(50, 3, N'SND-SAM-WHT', N'Tiêu chuẩn 360W - Trắng Sứ', N'Tiêu chuẩn 360W', N'Trắng Sứ', N'#f8fafc', 5190000.00, 12, N'/uploads/products/soundbar-samsung-white.jpg', 0),
(51, 3, N'SND-SAM-PRO-BLK', N'Kèm Loa Vệ Tinh - Đen Huyền Bí', N'Kèm Loa Vệ Tinh', N'Đen Huyền Bí', N'#0f172a', 6990000.00, 12, N'/uploads/products/soundbar-samsung.jpg', 0),
(52, 3, N'SND-SAM-PRO-SLV', N'Kèm Loa Vệ Tinh - Bạc Titan', N'Kèm Loa Vệ Tinh', N'Bạc Titan', N'#94a3b8', 7290000.00, 8, N'/uploads/products/soundbar-samsung-silver.jpg', 0),
(53, 3, N'SND-SAM-PRO-GLD', N'Kèm Loa Vệ Tinh - Xám Than Chì', N'Kèm Loa Vệ Tinh', N'Xám Than Chì', N'#475569', 7290000.00, 7, N'/uploads/products/soundbar-samsung-graphite.jpg', 0),
(54, 4, N'FR-LG-NVY', N'519 Lít - Xám Than Chì', N'519 Lít', N'Xám Than Chì', N'#475569', 14790000.00, 9, N'/uploads/products/fridge-lg-sidebyside-graphite.jpg', 0),
(55, 4, N'FR-LG-BEI', N'519 Lít - Be Sáng Matte', N'519 Lít', N'Be Sáng Matte', N'#d6cfc4', 15190000.00, 10, N'/uploads/products/fridge-lg-sidebyside-beige.jpg', 0),
(56, 4, N'FR-LG-GLD', N'519 Lít - Nâu Titan', N'519 Lít', N'Nâu Titan', N'#5c4033', 15290000.00, 8, N'/uploads/products/fridge-lg-sidebyside-bronze.jpg', 0),
(57, 4, N'FR-LG-635-SLV', N'635 Lít - Bạc Thép', N'635 Lít', N'Bạc Thép', N'#94a3b8', 17990000.00, 9, N'/uploads/products/fridge-lg-sidebyside.jpg', 0),
(58, 4, N'FR-LG-635-BLK', N'635 Lít - Đen Gương', N'635 Lít', N'Đen Gương', N'#18181b', 18990000.00, 7, N'/uploads/products/fridge-lg-sidebyside-black.jpg', 0),
(59, 4, N'FR-LG-635-NVY', N'635 Lít - Xám Than Chì', N'635 Lít', N'Xám Than Chì', N'#475569', 18790000.00, 6, N'/uploads/products/fridge-lg-sidebyside-graphite.jpg', 0),
(60, 5, N'FR-PAN-EMR', N'322 Lít - Xám Khói', N'322 Lít', N'Xám Khói', N'#475569', 10190000.00, 9, N'/uploads/products/fridge-panasonic-graphite.jpg', 0),
(61, 5, N'FR-PAN-GLD', N'322 Lít - Nâu Ánh Kim', N'322 Lít', N'Nâu Ánh Kim', N'#5c4033', 10490000.00, 8, N'/uploads/products/fridge-panasonic-bronze.jpg', 0),
(62, 5, N'FR-PAN-BEI', N'322 Lít - Kem Sữa Matte', N'322 Lít', N'Kem Sữa Matte', N'#e7e0d6', 10390000.00, 10, N'/uploads/products/fridge-panasonic-beige.jpg', 0),
(63, 5, N'FR-PAN-410-SLV', N'410 Lít - Ánh Kim Bạc', N'410 Lít', N'Ánh Kim Bạc', N'#cbd5e1', 12490000.00, 10, N'/uploads/products/fridge-panasonic.jpg', 0),
(64, 5, N'FR-PAN-410-BLK', N'410 Lít - Đen Ánh Kim', N'410 Lít', N'Đen Ánh Kim', N'#0f172a', 12990000.00, 7, N'/uploads/products/fridge-panasonic-black.jpg', 0),
(65, 5, N'FR-PAN-410-EMR', N'410 Lít - Xám Khói', N'410 Lít', N'Xám Khói', N'#475569', 12890000.00, 6, N'/uploads/products/fridge-panasonic-graphite.jpg', 0),
(66, 6, N'WM-LG-9NVY', N'9.0 Kg - Đen Gương', N'9.0 Kg', N'Đen Gương', N'#18181b', 9290000.00, 9, N'/uploads/products/washing-machine-lg-black.jpg', 0),
(67, 6, N'WM-LG-9BEI', N'9.0 Kg - Be Sáng', N'9.0 Kg', N'Be Sáng', N'#d6cfc4', 9190000.00, 8, N'/uploads/products/washing-machine-lg-beige.jpg', 0),
(68, 6, N'WM-LG-9SLV', N'9.0 Kg - Bạc Inox', N'9.0 Kg', N'Bạc Inox', N'#94a3b8', 9090000.00, 11, N'/uploads/products/washing-machine-lg-silver.jpg', 0),
(69, 6, N'WM-LG-10W', N'10.5 Kg - Trắng Sứ', N'10.5 Kg', N'Trắng Sứ', N'#ffffff', 10490000.00, 11, N'/uploads/products/washing-machine-lg.jpg', 0),
(70, 6, N'WM-LG-12W', N'12.0 Kg - Trắng Sứ', N'12.0 Kg', N'Trắng Sứ', N'#ffffff', 12990000.00, 9, N'/uploads/products/washing-machine-lg.jpg', 0),
(71, 6, N'WM-LG-12G', N'12.0 Kg - Xám Khói', N'12.0 Kg', N'Xám Khói', N'#475569', 13490000.00, 6, N'/uploads/products/washing-machine-lg-10kg-grey.jpg', 0),
(72, 7, N'WM-ELX-NVY', N'Giặt 10kg/Sấy 7kg - Đen Nhám', N'Giặt 10kg/Sấy 7kg', N'Đen Nhám', N'#18181b', 15490000.00, 7, N'/uploads/products/washing-machine-electrolux-black.jpg', 0),
(73, 7, N'WM-ELX-GLD', N'Giặt 10kg/Sấy 7kg - Bạc Inox', N'Giặt 10kg/Sấy 7kg', N'Bạc Inox', N'#94a3b8', 14990000.00, 6, N'/uploads/products/washing-machine-electrolux-silver.jpg', 0),
(74, 7, N'WM-ELX-MNT', N'Giặt 10kg/Sấy 7kg - Be Sáng', N'Giặt 10kg/Sấy 7kg', N'Be Sáng', N'#d6cfc4', 15290000.00, 9, N'/uploads/products/washing-machine-electrolux-beige.jpg', 0),
(75, 7, N'WM-ELX-11W', N'Giặt 11kg/Sấy 7kg - Trắng', N'Giặt 11kg/Sấy 7kg', N'Trắng Tinh Khôi', N'#ffffff', 16490000.00, 8, N'/uploads/products/washing-machine-electrolux-white.jpg', 0),
(76, 7, N'WM-ELX-11G', N'Giặt 11kg/Sấy 7kg - Xám Titan', N'Giặt 11kg/Sấy 7kg', N'Xám Titan', N'#334155', 17290000.00, 6, N'/uploads/products/washing-machine-electrolux.jpg', 0),
(77, 7, N'WM-ELX-11NVY', N'Giặt 11kg/Sấy 7kg - Đen Nhám', N'Giặt 11kg/Sấy 7kg', N'Đen Nhám', N'#18181b', 17590000.00, 5, N'/uploads/products/washing-machine-electrolux-black.jpg', 0),
(78, 8, N'AC-DKN-10-PRO', N'1.0 HP - Kèm Lắp Đặt + Ống Đồng', N'1.0 HP (9000 BTU)', N'Trắng Ngọc (Gói Lắp Đặt)', N'#e2e8f0', 10190000.00, 15, N'/uploads/products/ac-daikin-inverter.svg', 0),
(79, 8, N'AC-DKN-10-SLV', N'1.0 HP - Bạc Titan', N'1.0 HP (9000 BTU)', N'Bạc Titan', N'#94a3b8', 9690000.00, 12, N'/uploads/products/ac-daikin-silver.svg', 0),
(80, 8, N'AC-DKN-10-GLD', N'1.0 HP - Xám Khói', N'1.0 HP (9000 BTU)', N'Xám Khói', N'#475569', 9790000.00, 10, N'/uploads/products/ac-daikin-graphite.svg', 0),
(81, 8, N'AC-DKN-10-MNT', N'1.0 HP - Be Sáng', N'1.0 HP (9000 BTU)', N'Be Sáng', N'#e7e0d6', 9690000.00, 11, N'/uploads/products/ac-daikin-beige.svg', 0),
(82, 8, N'AC-DKN-15-PRO', N'1.5 HP - Kèm Lắp Đặt + Ống Đồng', N'1.5 HP (12000 BTU)', N'Trắng Ngọc (Gói Lắp Đặt)', N'#e2e8f0', 12390000.00, 12, N'/uploads/products/ac-daikin-inverter-15.svg', 0),
(83, 8, N'AC-DKN-20-PRO', N'2.0 HP - Kèm Lắp Đặt + Ống Đồng', N'2.0 HP (18000 BTU)', N'Trắng Ngọc (Gói Lắp Đặt)', N'#e2e8f0', 18990000.00, 7, N'/uploads/products/ac-daikin-inverter-20.svg', 0),
(84, 9, N'AC-PAN-10-PRO', N'1.0 HP - Kèm Gói Vật Tư Lắp Đặt', N'1.0 HP (9000 BTU)', N'Trắng Sứ (Gói Lắp Đặt)', N'#e2e8f0', 11390000.00, 14, N'/uploads/products/ac-panasonic-nanoe.svg', 0),
(85, 9, N'AC-PAN-10-SLV', N'1.0 HP - Bạc Ánh Kim', N'1.0 HP (9000 BTU)', N'Bạc Ánh Kim', N'#94a3b8', 10890000.00, 11, N'/uploads/products/ac-panasonic-silver.svg', 0),
(86, 9, N'AC-PAN-10-GLD', N'1.0 HP - Xám Titan', N'1.0 HP (9000 BTU)', N'Xám Titan', N'#475569', 10990000.00, 9, N'/uploads/products/ac-panasonic-graphite.svg', 0),
(87, 9, N'AC-PAN-10-NVY', N'1.0 HP - Kem Sữa', N'1.0 HP (9000 BTU)', N'Kem Sữa', N'#e7e0d6', 10890000.00, 10, N'/uploads/products/ac-panasonic-beige.svg', 0),
(88, 9, N'AC-PAN-15-PRO', N'1.5 HP - Kèm Gói Vật Tư Lắp Đặt', N'1.5 HP (12000 BTU)', N'Trắng Sứ (Gói Lắp Đặt)', N'#e2e8f0', 13790000.00, 10, N'/uploads/products/ac-panasonic-nanoe-15.svg', 0),
(89, 9, N'AC-PAN-15-SLV', N'1.5 HP - Bạc Ánh Kim', N'1.5 HP (12000 BTU)', N'Bạc Ánh Kim', N'#94a3b8', 13290000.00, 8, N'/uploads/products/ac-panasonic-silver.svg', 0),
(90, 10, N'RB-DRM-GLD', N'Tiêu Chuẩn - Kem Sữa', N'Tiêu Chuẩn', N'Kem Sữa', N'#d6cfc4', 13390000.00, 9, N'/uploads/products/robot-dreame-l10s-beige.jpg', 0),
(91, 10, N'RB-DRM-NVY', N'Tiêu Chuẩn - Xám Titan', N'Tiêu Chuẩn', N'Xám Titan', N'#475569', 13590000.00, 10, N'/uploads/products/robot-dreame-l10s-graphite.jpg', 0),
(92, 10, N'RB-DRM-SLV', N'Tiêu Chuẩn - Bạc Bạch Kim', N'Tiêu Chuẩn', N'Bạc Bạch Kim', N'#94a3b8', 13390000.00, 11, N'/uploads/products/robot-dreame-l10s-silver.jpg', 0),
(93, 10, N'RB-DRM-PRO-WHT', N'Full Phụ Kiện 1 Năm - Trắng Ceramic', N'Full Phụ Kiện 1 Năm', N'Trắng Ceramic', N'#ffffff', 13990000.00, 10, N'/uploads/products/robot-dreame-l10s.jpg', 0),
(94, 10, N'RB-DRM-PRO-BLK', N'Full Phụ Kiện 1 Năm - Đen Mờ', N'Full Phụ Kiện 1 Năm', N'Đen Mờ', N'#1e293b', 14490000.00, 9, N'/uploads/products/robot-dreame-l10s-black.jpg', 0),
(95, 10, N'RB-DRM-PRO-GLD', N'Full Phụ Kiện 1 Năm - Xám Titan', N'Full Phụ Kiện 1 Năm', N'Xám Titan', N'#475569', 14590000.00, 7, N'/uploads/products/robot-dreame-l10s-graphite.jpg', 0),
(96, 11, N'RB-ROB-GLD', N'Trạm Đa Năng - Xám Khói', N'Trạm Đa Năng', N'Xám Khói', N'#475569', 13890000.00, 8, N'/uploads/products/robot-roborock-qrevo-graphite.jpg', 0),
(97, 11, N'RB-ROB-SLV', N'Trạm Đa Năng - Bạc Bạch Kim', N'Trạm Đa Năng', N'Bạc Bạch Kim', N'#94a3b8', 13890000.00, 10, N'/uploads/products/robot-roborock-qrevo-silver.jpg', 0),
(98, 11, N'RB-ROB-ROS', N'Trạm Đa Năng - Kem Sữa', N'Trạm Đa Năng', N'Kem Sữa', N'#d6cfc4', 13990000.00, 9, N'/uploads/products/robot-roborock-qrevo-beige.jpg', 0),
(99, 11, N'RB-ROB-PRO-WHT', N'Kèm Combo Phụ Kiện - Trắng', N'Kèm Combo Phụ Kiện', N'Trắng Tinh Khôi', N'#ffffff', 14490000.00, 10, N'/uploads/products/robot-roborock-qrevo.jpg', 0),
(100, 11, N'RB-ROB-PRO-BLK', N'Kèm Combo Phụ Kiện - Đen Carbon', N'Kèm Combo Phụ Kiện', N'Đen Carbon', N'#111827', 14890000.00, 7, N'/uploads/products/robot-roborock-qrevo-black.jpg', 0),
(101, 11, N'RB-ROB-PRO-ROS', N'Kèm Combo Phụ Kiện - Xám Khói', N'Kèm Combo Phụ Kiện', N'Xám Khói', N'#475569', 14790000.00, 6, N'/uploads/products/robot-roborock-qrevo-graphite.jpg', 0),
(102, 12, N'AP-MI-CMP-SET', N'Compact + Lõi HEPA - Trắng', N'Compact + Lõi HEPA', N'Trắng Tinh Khôi', N'#f1f5f9', 2390000.00, 12, N'/uploads/products/airpurifier-xiaomi-compact.svg', 0),
(103, 12, N'AP-MI-PRO-GRY', N'Bản Pro (35-60m²) - Xám Titan', N'Pro (35-60m²)', N'Xám Titan', N'#475569', 4190000.00, 14, N'/uploads/products/airpurifier-xiaomi-grey.svg', 0),
(104, 12, N'AP-MI-PRO-MNT', N'Bản Pro (35-60m²) - Đen Nhám', N'Pro (35-60m²)', N'Đen Nhám', N'#18181b', 4290000.00, 12, N'/uploads/products/airpurifier-xiaomi-black.svg', 0),
(105, 12, N'AP-MI-PRO-BEI', N'Bản Pro (35-60m²) - Be Sáng', N'Pro (35-60m²)', N'Be Sáng', N'#d6cfc4', 4190000.00, 11, N'/uploads/products/airpurifier-xiaomi-beige.svg', 0),
(106, 12, N'AP-MI-PRO-PNK', N'Bản Pro (35-60m²) - Bạc Inox', N'Pro (35-60m²)', N'Bạc Inox', N'#94a3b8', 4190000.00, 10, N'/uploads/products/airpurifier-xiaomi-silver.svg', 0),
(107, 12, N'AP-MI-PRO-SET', N'Bản Pro + Lõi HEPA - Trắng', N'Pro + Lõi HEPA', N'Trắng Tinh Khôi', N'#f1f5f9', 4690000.00, 14, N'/uploads/products/airpurifier-xiaomi-pro4.svg', 0),
(108, 13, N'AF-PHI-62-COP', N'6.2 Lít - Đen Viền Đồng', N'6.2 Lít', N'Đen Viền Đồng', N'#5c4033', 2990000.00, 12, N'/uploads/products/airfryer-philips.svg', 0),
(109, 13, N'AF-PHI-72-SLV', N'7.2 Lít - Đen Viền Bạc', N'7.2 Lít', N'Đen Viền Bạc', N'#94a3b8', 3390000.00, 11, N'/uploads/products/airfryer-philips-silver.svg', 0),
(110, 13, N'AF-PHI-72-WHT', N'7.2 Lít - Trắng Sứ', N'7.2 Lít', N'Trắng Sứ', N'#f8fafc', 3590000.00, 12, N'/uploads/products/airfryer-philips-white.svg', 0),
(111, 13, N'AF-PHI-72-RED', N'7.2 Lít - Xám Than Chì', N'7.2 Lít', N'Xám Than Chì', N'#3f3f46', 3590000.00, 10, N'/uploads/products/airfryer-philips-graphite.svg', 0),
(112, 13, N'AF-PHI-72-MNT', N'7.2 Lít - Kem Sữa', N'7.2 Lít', N'Kem Sữa', N'#d6cfc4', 3590000.00, 9, N'/uploads/products/airfryer-philips-beige.svg', 0),
(113, 13, N'AF-PHI-72-NVY', N'7.2 Lít - Nâu Titan', N'7.2 Lít', N'Nâu Titan', N'#574336', 3650000.00, 11, N'/uploads/products/airfryer-philips-bronze.svg', 0),
(114, 14, N'LK-KAA-GLD', N'Tiêu Chuẩn - Nâu Đồng Xước', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Nâu Đồng Xước', N'#5c4033', 8390000.00, 9, N'/uploads/products/smartlock-kaadas-bronze.jpg', 0),
(115, 14, N'LK-KAA-SLV', N'Tiêu Chuẩn - Bạc Titan', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Bạc Titan', N'#94a3b8', 8090000.00, 10, N'/uploads/products/smartlock-kaadas-silver.jpg', 0),
(116, 14, N'LK-KAA-NVY', N'Tiêu Chuẩn - Xám Than Chì', N'Tiêu Chuẩn (Cửa Gỗ/Thép)', N'Xám Than Chì', N'#475569', 8190000.00, 7, N'/uploads/products/smartlock-kaadas-graphite.jpg', 0),
(117, 14, N'LK-KAA-WIFI-BLK', N'Kèm Wi-Fi + Lắp Đặt - Đen Nhám', N'Kèm Wi-Fi + Lắp Đặt', N'Đen Nhám Titan', N'#1e1e1e', 8690000.00, 9, N'/uploads/products/smartlock-kaadas.jpg', 0),
(118, 14, N'LK-KAA-WIFI-COP', N'Kèm Wi-Fi + Lắp Đặt - Đồng Cổ Điển', N'Kèm Wi-Fi + Lắp Đặt', N'Đồng Đỏ Cổ Điển', N'#6b4f3a', 9090000.00, 7, N'/uploads/products/smartlock-kaadas-copper.jpg', 0),
(119, 14, N'LK-KAA-WIFI-GLD', N'Kèm Wi-Fi + Lắp Đặt - Xám Than Chì', N'Kèm Wi-Fi + Lắp Đặt', N'Xám Than Chì', N'#475569', 8990000.00, 6, N'/uploads/products/smartlock-kaadas-graphite.jpg', 0),
(120, 15, N'CAM-EZV-0', N'Chỉ Camera - Trắng Sứ', N'Chỉ Camera', N'Trắng Sứ', N'#ffffff', 1190000.00, 18, N'/uploads/products/camera-ezviz-c8w.svg', 0),
(121, 15, N'CAM-EZV-32-BLK', N'Kèm Thẻ 32GB - Đen Obsidian', N'Kèm Thẻ 32GB', N'Đen Obsidian', N'#18181b', 1450000.00, 14, N'/uploads/products/camera-ezviz-black.svg', 0),
(122, 15, N'CAM-EZV-32-GRY', N'Kèm Thẻ 32GB - Xám Titan', N'Kèm Thẻ 32GB', N'Xám Titan', N'#475569', 1450000.00, 12, N'/uploads/products/camera-ezviz-grey.svg', 0),
(123, 15, N'CAM-EZV-32-SLV', N'Kèm Thẻ 32GB - Bạc Bạch Kim', N'Kèm Thẻ 32GB', N'Bạc Bạch Kim', N'#cbd5e1', 1490000.00, 10, N'/uploads/products/camera-ezviz-silver.svg', 0),
(124, 16, N'BSC-CK-BLK', N'Tiêu Chuẩn - Đen Kính Schott', N'Tiêu Chuẩn', N'Đen Kính Schott', N'#0f172a', 12490000.00, 14, N'/uploads/products/cooktop-bosch-black.svg', 1),
(125, 16, N'BSC-CK-GRY', N'Tiêu Chuẩn - Xám Khói Titan', N'Tiêu Chuẩn', N'Xám Khói Titan', N'#475569', 12890000.00, 10, N'/uploads/products/cooktop-bosch-grey.svg', 0),
(126, 16, N'BSC-CK-SLV', N'Tiêu Chuẩn - Viền Inox Bạc', N'Tiêu Chuẩn', N'Viền Inox Bạc', N'#cbd5e1', 12990000.00, 12, N'/uploads/products/cooktop-bosch-silver.svg', 0),
(127, 16, N'BSC-CK-GLD', N'Tiêu Chuẩn - Viền Nâu Titan', N'Tiêu Chuẩn', N'Viền Nâu Titan', N'#5c4033', 13290000.00, 8, N'/uploads/products/cooktop-bosch-bronze.svg', 0),
(128, 16, N'BSC-CK-SET-BLK', N'Kèm Bộ Nồi Inox - Đen Kính Schott', N'Kèm Bộ Nồi Inox', N'Đen Kính Schott', N'#0f172a', 14290000.00, 9, N'/uploads/products/cooktop-bosch-black.svg', 0),
(129, 16, N'BSC-CK-SET-GLD', N'Kèm Bộ Nồi Inox - Viền Inox Bạc', N'Kèm Bộ Nồi Inox', N'Viền Inox Bạc', N'#cbd5e1', 14790000.00, 6, N'/uploads/products/cooktop-bosch-silver.svg', 0),
(130, 17, N'CKO-18-BLK', N'1.8 Lít - Đen Nhám', N'1.8 Lít', N'Đen Nhám', N'#1f2937', 7890000.00, 15, N'/uploads/products/ricecooker-cuckoo-black.svg', 1),
(131, 17, N'CKO-18-WHT', N'1.8 Lít - Trắng Sứ', N'1.8 Lít', N'Trắng Sứ', N'#f8fafc', 7990000.00, 12, N'/uploads/products/ricecooker-cuckoo-white.svg', 0),
(132, 17, N'CKO-18-RED', N'1.8 Lít - Bạc Inox', N'1.8 Lít', N'Bạc Inox', N'#94a3b8', 8190000.00, 10, N'/uploads/products/ricecooker-cuckoo-silver.svg', 0),
(133, 17, N'CKO-18-GLD', N'1.8 Lít - Be Sáng', N'1.8 Lít', N'Be Sáng', N'#d6cfc4', 8290000.00, 9, N'/uploads/products/ricecooker-cuckoo-beige.svg', 0),
(134, 17, N'CKO-18-NVY', N'1.8 Lít - Nâu Titan', N'1.8 Lít', N'Nâu Titan', N'#5c4033', 8290000.00, 10, N'/uploads/products/ricecooker-cuckoo-bronze.svg', 0),
(135, 17, N'CKO-10-WHT', N'1.08 Lít - Trắng Sứ', N'1.08 Lít', N'Trắng Sứ', N'#f8fafc', 6490000.00, 11, N'/uploads/products/ricecooker-cuckoo-white.svg', 0),
(136, 17, N'CKO-10-RED', N'1.08 Lít - Đen Nhám', N'1.08 Lít', N'Đen Nhám', N'#1f2937', 6590000.00, 8, N'/uploads/products/ricecooker-cuckoo-black.svg', 0),
(137, 18, N'DLG-CF-BLK', N'Tiêu Chuẩn - Đen Carbon', N'Tiêu Chuẩn', N'Đen Carbon', N'#18181b', 15990000.00, 10, N'/uploads/products/coffee-delonghi-black.svg', 1),
(138, 18, N'DLG-CF-SLV', N'Tiêu Chuẩn - Bạc Inox', N'Tiêu Chuẩn', N'Bạc Inox', N'#94a3b8', 16490000.00, 9, N'/uploads/products/coffee-delonghi-silver.svg', 0),
(139, 18, N'DLG-CF-RED', N'Tiêu Chuẩn - Xám Than Chì', N'Tiêu Chuẩn', N'Xám Than Chì', N'#475569', 16590000.00, 8, N'/uploads/products/coffee-delonghi-graphite.svg', 0),
(140, 18, N'DLG-CF-TEL', N'Tiêu Chuẩn - Trắng Sứ', N'Tiêu Chuẩn', N'Trắng Sứ', N'#f8fafc', 16490000.00, 7, N'/uploads/products/coffee-delonghi-white.svg', 0),
(141, 18, N'DLG-CF-CRM', N'Tiêu Chuẩn - Nâu Espresso', N'Tiêu Chuẩn', N'Nâu Espresso', N'#523a2e', 16690000.00, 8, N'/uploads/products/coffee-delonghi-bronze.svg', 0),
(142, 18, N'DLG-CF-LAT-BLK', N'Bản LatteCrema - Đen Carbon', N'Có Bình LatteCrema', N'Đen Carbon', N'#18181b', 18990000.00, 7, N'/uploads/products/coffee-delonghi-black.svg', 0),
(143, 18, N'DLG-CF-LAT-SLV', N'Bản LatteCrema - Bạc Inox', N'Có Bình LatteCrema', N'Bạc Inox', N'#94a3b8', 19490000.00, 6, N'/uploads/products/coffee-delonghi-silver.svg', 0),
(144, 19, N'DYS-TP09-WHT', N'Tiêu Chuẩn - Trắng Bạc', N'Tiêu Chuẩn', N'Trắng Bạc', N'#f8fafc', 16490000.00, 12, N'/uploads/products/fan-dyson-white.svg', 1),
(145, 19, N'DYS-TP09-GLD', N'Tiêu Chuẩn - Bạc Niken', N'Tiêu Chuẩn', N'Bạc Niken', N'#94a3b8', 16990000.00, 10, N'/uploads/products/fan-dyson-silver.svg', 0),
(146, 19, N'DYS-TP09-NVY', N'Tiêu Chuẩn - Xám Than Chì', N'Tiêu Chuẩn', N'Xám Than Chì', N'#475569', 17190000.00, 8, N'/uploads/products/fan-dyson-graphite.svg', 0),
(147, 19, N'DYS-TP09-BLK', N'Tiêu Chuẩn - Đen Niken', N'Tiêu Chuẩn', N'Đen Niken', N'#1f2937', 17290000.00, 11, N'/uploads/products/fan-dyson-black.svg', 0),
(148, 19, N'DYS-TP09-ROS', N'Tiêu Chuẩn - Be Sáng', N'Tiêu Chuẩn', N'Be Sáng', N'#d6cfc4', 16890000.00, 9, N'/uploads/products/fan-dyson-beige.svg', 0),
(149, 19, N'DYS-TP09-PRO-WHT', N'Kèm Lõi HEPA - Trắng Bạc', N'Kèm Lõi HEPA', N'Trắng Bạc', N'#f8fafc', 18290000.00, 7, N'/uploads/products/fan-dyson-white.svg', 0),
(150, 19, N'DYS-TP09-PRO-GLD', N'Kèm Lõi HEPA - Đen Niken', N'Kèm Lõi HEPA', N'Đen Niken', N'#1f2937', 18890000.00, 6, N'/uploads/products/fan-dyson-black.svg', 0),
(151, 20, N'KRF-U95-BLK', N'Tiêu Chuẩn - Đen Gương', N'Tiêu Chuẩn', N'Đen Gương', N'#18181b', 8290000.00, 15, N'/uploads/products/water-karofi-black.svg', 1),
(152, 20, N'KRF-U95-EMR', N'Tiêu Chuẩn - Bạc Inox', N'Tiêu Chuẩn', N'Bạc Inox', N'#94a3b8', 8490000.00, 12, N'/uploads/products/water-karofi-silver.svg', 0),
(153, 20, N'KRF-U95-WHT', N'Tiêu Chuẩn - Trắng Ngọc Trai', N'Tiêu Chuẩn', N'Trắng Ngọc Trai', N'#f8fafc', 8390000.00, 14, N'/uploads/products/water-karofi-white.svg', 0),
(154, 20, N'KRF-U95-GRY', N'Tiêu Chuẩn - Xám Titan', N'Tiêu Chuẩn', N'Xám Titan', N'#475569', 8490000.00, 11, N'/uploads/products/water-karofi-grey.svg', 0),
(155, 20, N'KRF-U95-GLD', N'Tiêu Chuẩn - Kem Sữa', N'Tiêu Chuẩn', N'Kem Sữa', N'#d6cfc4', 8590000.00, 9, N'/uploads/products/water-karofi-beige.svg', 0),
(156, 20, N'KRF-U95-PRO-BLK', N'Kèm Bộ Lõi 2 Năm - Đen Gương', N'Kèm Bộ Lõi 2 Năm', N'Đen Gương', N'#18181b', 9490000.00, 10, N'/uploads/products/water-karofi-black.svg', 0),
(157, 20, N'KRF-U95-PRO-EMR', N'Kèm Bộ Lõi 2 Năm - Bạc Inox', N'Kèm Bộ Lõi 2 Năm', N'Bạc Inox', N'#94a3b8', 9690000.00, 8, N'/uploads/products/water-karofi-silver.svg', 0),
(158, 21, N'SHP-16-WHT', N'16 Lít/ngày - Trắng Sứ', N'16 Lít/ngày', N'Trắng Sứ', N'#ffffff', 6990000.00, 14, N'/uploads/products/dehumidifier-sharp-white.svg', 1),
(159, 21, N'SHP-16-GRY', N'16 Lít/ngày - Xám Bạc', N'16 Lít/ngày', N'Xám Bạc', N'#94a3b8', 7190000.00, 11, N'/uploads/products/dehumidifier-sharp-grey.svg', 0),
(160, 21, N'SHP-16-MNT', N'16 Lít/ngày - Xám Than Chì', N'16 Lít/ngày', N'Xám Than Chì', N'#475569', 7290000.00, 10, N'/uploads/products/dehumidifier-sharp-graphite.svg', 0),
(161, 21, N'SHP-16-BEI', N'16 Lít/ngày - Be Sáng', N'16 Lít/ngày', N'Be Sáng', N'#d6cfc4', 7190000.00, 9, N'/uploads/products/dehumidifier-sharp-beige.svg', 0),
(162, 21, N'SHP-16-NVY', N'20 Lít/ngày - Xám Bạc', N'20 Lít/ngày', N'Xám Bạc', N'#94a3b8', 8690000.00, 8, N'/uploads/products/dehumidifier-sharp-grey.svg', 0),
(163, 21, N'SHP-20-WHT', N'20 Lít/ngày - Trắng Sứ', N'20 Lít/ngày', N'Trắng Sứ', N'#ffffff', 8490000.00, 9, N'/uploads/products/dehumidifier-sharp-white.svg', 0),
(164, 21, N'SHP-20-MNT', N'20 Lít/ngày - Xám Than Chì', N'20 Lít/ngày', N'Xám Than Chì', N'#475569', 8790000.00, 7, N'/uploads/products/dehumidifier-sharp-graphite.svg', 0),
(165, 22, N'AQR-G4-GRY', N'Tiêu Chuẩn - Xám Không Gian', N'Tiêu Chuẩn', N'Xám Không Gian', N'#475569', 2890000.00, 18, N'/uploads/products/doorbell-aqara-grey.svg', 1),
(166, 22, N'AQR-G4-BLK', N'Tiêu Chuẩn - Đen Obsidian', N'Tiêu Chuẩn', N'Đen Obsidian', N'#18181b', 2990000.00, 15, N'/uploads/products/doorbell-aqara-black.svg', 0),
(167, 22, N'AQR-G4-WHT', N'Tiêu Chuẩn - Trắng Sứ', N'Tiêu Chuẩn', N'Trắng Sứ', N'#f1f5f9', 2990000.00, 14, N'/uploads/products/doorbell-aqara-white.svg', 0),
(168, 22, N'AQR-G4-GLD', N'Tiêu Chuẩn - Bạc Bạch Kim', N'Tiêu Chuẩn', N'Bạc Bạch Kim', N'#cbd5e1', 3090000.00, 10, N'/uploads/products/doorbell-aqara-silver.svg', 0),
(169, 22, N'AQR-G4-128-GRY', N'Kèm Thẻ 128GB - Xám Không Gian', N'Kèm Thẻ 128GB', N'Xám Không Gian', N'#475569', 3390000.00, 12, N'/uploads/products/doorbell-aqara-grey.svg', 0),
(170, 22, N'AQR-G4-128-BLK', N'Kèm Thẻ 128GB - Đen Obsidian', N'Kèm Thẻ 128GB', N'Đen Obsidian', N'#18181b', 3490000.00, 10, N'/uploads/products/doorbell-aqara-black.svg', 0),
(171, 23, N'PHI-702-BLK', N'Tiêu Chuẩn - Đen Obsidian', N'Tiêu Chuẩn', N'Đen Obsidian', N'#18181b', 6890000.00, 14, N'/uploads/products/smartlock-philips-black.svg', 1),
(172, 23, N'PHI-702-COP', N'Tiêu Chuẩn - Đồng Xước Đậm', N'Tiêu Chuẩn', N'Đồng Xước Đậm', N'#5c4033', 7190000.00, 10, N'/uploads/products/smartlock-philips-bronze.svg', 0),
(173, 23, N'PHI-702-GLD', N'Tiêu Chuẩn - Xám Than Chì', N'Tiêu Chuẩn', N'Xám Than Chì', N'#475569', 7090000.00, 9, N'/uploads/products/smartlock-philips-graphite.svg', 0),
(174, 23, N'PHI-702-SLV', N'Tiêu Chuẩn - Bạc Titan', N'Tiêu Chuẩn', N'Bạc Titan', N'#94a3b8', 7090000.00, 11, N'/uploads/products/smartlock-philips-silver.svg', 0),
(175, 23, N'PHI-702-NVY', N'Kèm Lắp Đặt - Bạc Titan', N'Kèm Lắp Đặt', N'Bạc Titan', N'#94a3b8', 7790000.00, 8, N'/uploads/products/smartlock-philips-silver.svg', 0),
(176, 23, N'PHI-702-INS-BLK', N'Kèm Lắp Đặt - Đen Obsidian', N'Kèm Lắp Đặt', N'Đen Obsidian', N'#18181b', 7590000.00, 10, N'/uploads/products/smartlock-philips-black.svg', 0),
(177, 23, N'PHI-702-INS-GLD', N'Kèm Lắp Đặt - Đồng Xước Đậm', N'Kèm Lắp Đặt', N'Đồng Xước Đậm', N'#5c4033', 7890000.00, 7, N'/uploads/products/smartlock-philips-bronze.svg', 0),
(178, 24, N'LG-C4-55-BLK', N'55 inch - Đen Obsidian', N'55 inch', N'Đen Obsidian', N'#0f172a', 28990000.00, 10, N'/uploads/products/tv-lg-oled-black.svg', 1),
(179, 24, N'LG-C4-55-SLV', N'55 inch - Bạc Bạch Kim', N'55 inch', N'Bạc Bạch Kim', N'#cbd5e1', 29490000.00, 8, N'/uploads/products/tv-lg-oled-silver.svg', 0),
(180, 24, N'LG-C4-55-GLD', N'55 inch - Xám Titan', N'55 inch', N'Xám Titan', N'#475569', 29290000.00, 7, N'/uploads/products/tv-lg-oled-graphite.svg', 0),
(181, 24, N'LG-C4-55-NVY', N'65 inch - Xám Titan', N'65 inch', N'Xám Titan', N'#475569', 39290000.00, 8, N'/uploads/products/tv-lg-oled-graphite.svg', 0),
(182, 24, N'LG-C4-65-BLK', N'65 inch - Đen Obsidian', N'65 inch', N'Đen Obsidian', N'#0f172a', 38990000.00, 8, N'/uploads/products/tv-lg-oled-black.svg', 0),
(183, 24, N'LG-C4-65-SLV', N'65 inch - Bạc Bạch Kim', N'65 inch', N'Bạc Bạch Kim', N'#cbd5e1', 39490000.00, 6, N'/uploads/products/tv-lg-oled-silver.svg', 0),
(184, 24, N'LG-C4-77-BLK', N'77 inch - Đen Obsidian', N'77 inch', N'Đen Obsidian', N'#0f172a', 58990000.00, 5, N'/uploads/products/tv-lg-oled-black.svg', 0),
(185, 25, N'SAM-Q80D-55-BLK', N'55 inch - Đen Obsidian', N'55 inch', N'Đen Obsidian', N'#111827', 19490000.00, 12, N'/uploads/products/tv-samsung-qled-black.svg', 1),
(186, 25, N'SAM-Q80D-55-GRY', N'55 inch - Xám Titan', N'55 inch', N'Xám Titan', N'#475569', 19890000.00, 9, N'/uploads/products/tv-samsung-qled-graphite.svg', 0),
(187, 25, N'SAM-Q80D-65-BLK', N'65 inch - Đen Obsidian', N'65 inch', N'Đen Obsidian', N'#111827', 25990000.00, 10, N'/uploads/products/tv-samsung-qled-black.svg', 0),
(188, 25, N'SAM-Q80D-65-SLV', N'65 inch - Bạc Bạch Kim', N'65 inch', N'Bạc Bạch Kim', N'#cbd5e1', 26490000.00, 7, N'/uploads/products/tv-samsung-qled-silver.svg', 0),
(189, 25, N'SAM-Q80D-75-BLK', N'75 inch - Đen Obsidian', N'75 inch', N'Đen Obsidian', N'#111827', 36990000.00, 5, N'/uploads/products/tv-samsung-qled-black.svg', 0),
(190, 26, N'JBL-800-BLK', N'Tiêu Chuẩn - Đen Nhám', N'Tiêu Chuẩn', N'Đen Nhám', N'#18181b', 15990000.00, 12, N'/uploads/products/soundbar-jbl-black.svg', 1),
(191, 26, N'JBL-800-GRY', N'Tiêu Chuẩn - Xám Than Chì', N'Tiêu Chuẩn', N'Xám Than Chì', N'#475569', 16290000.00, 9, N'/uploads/products/soundbar-jbl-graphite.svg', 0),
(192, 26, N'JBL-800-SLV', N'Tiêu Chuẩn - Bạc Titan', N'Tiêu Chuẩn', N'Bạc Titan', N'#94a3b8', 16390000.00, 8, N'/uploads/products/soundbar-jbl-silver.svg', 0),
(193, 26, N'JBL-800-PRO-BLK', N'Kèm Chân Đế Loa - Đen Nhám', N'Kèm Chân Đế Loa', N'Đen Nhám', N'#18181b', 17490000.00, 7, N'/uploads/products/soundbar-jbl-black.svg', 0),
(194, 27, N'SAM-BSP-648-BLK', N'648 Lít - Đen Gương', N'648 Lít', N'Đen Gương', N'#18181b', 34990000.00, 8, N'/uploads/products/fridge-samsung-bespoke-black.svg', 1),
(195, 27, N'SAM-BSP-648-WHT', N'648 Lít - Trắng Nhám', N'648 Lít', N'Trắng Nhám', N'#f8fafc', 35490000.00, 8, N'/uploads/products/fridge-samsung-bespoke-white.svg', 0),
(196, 27, N'SAM-BSP-648-BEI', N'648 Lít - Be Sáng', N'648 Lít', N'Be Sáng', N'#d6cfc4', 35990000.00, 7, N'/uploads/products/fridge-samsung-bespoke-beige.svg', 0),
(197, 27, N'SAM-BSP-648-GRY', N'648 Lít - Xám Titan', N'648 Lít', N'Xám Titan', N'#475569', 35490000.00, 6, N'/uploads/products/fridge-samsung-bespoke-graphite.svg', 0),
(198, 27, N'SAM-BSP-680-BLK', N'680 Lít - Đen Gương', N'680 Lít', N'Đen Gương', N'#18181b', 38990000.00, 5, N'/uploads/products/fridge-samsung-bespoke-black.svg', 0),
(199, 28, N'HIT-569-BLK', N'569 Lít - Đen Gương', N'569 Lít', N'Đen Gương', N'#111827', 24890000.00, 9, N'/uploads/products/fridge-hitachi-black.svg', 1),
(200, 28, N'HIT-569-GRY', N'569 Lít - Xám Khói', N'569 Lít', N'Xám Khói', N'#475569', 25290000.00, 8, N'/uploads/products/fridge-hitachi-graphite.svg', 0),
(201, 28, N'HIT-569-BRZ', N'569 Lít - Nâu Titan', N'569 Lít', N'Nâu Titan', N'#5c4033', 25490000.00, 7, N'/uploads/products/fridge-hitachi-bronze.svg', 0),
(202, 28, N'HIT-569-SLV', N'569 Lít - Bạc Inox', N'569 Lít', N'Bạc Inox', N'#94a3b8', 24990000.00, 8, N'/uploads/products/fridge-hitachi-silver.svg', 0),
(203, 28, N'HIT-638-BLK', N'638 Lít - Đen Gương', N'638 Lít', N'Đen Gương', N'#111827', 28990000.00, 5, N'/uploads/products/fridge-hitachi-black.svg', 0),
(204, 29, N'TSB-511-BLK', N'511 Lít - Đen Nhám', N'511 Lít', N'Đen Nhám', N'#1f2937', 16990000.00, 10, N'/uploads/products/fridge-toshiba-black.svg', 1),
(205, 29, N'TSB-511-GRY', N'511 Lít - Xám Than Chì', N'511 Lít', N'Xám Than Chì', N'#475569', 17290000.00, 8, N'/uploads/products/fridge-toshiba-graphite.svg', 0),
(206, 29, N'TSB-511-SLV', N'511 Lít - Bạc Thép', N'511 Lít', N'Bạc Thép', N'#94a3b8', 16890000.00, 9, N'/uploads/products/fridge-toshiba-silver.svg', 0),
(207, 29, N'TSB-596-BLK', N'596 Lít - Đen Nhám', N'596 Lít', N'Đen Nhám', N'#1f2937', 20490000.00, 6, N'/uploads/products/fridge-toshiba-black.svg', 0),
(208, 29, N'TSB-596-WHT', N'596 Lít - Trắng Sứ', N'596 Lít', N'Trắng Sứ', N'#f8fafc', 20790000.00, 6, N'/uploads/products/fridge-toshiba-white.svg', 0),
(209, 30, N'SNK-365-WHT', N'365 Lít - Trắng Sứ', N'365 Lít', N'Trắng Sứ', N'#ffffff', 7490000.00, 14, N'/uploads/products/freezer-sanaky-white.svg', 1),
(210, 30, N'SNK-365-SLV', N'365 Lít - Xám Bạc', N'365 Lít', N'Xám Bạc', N'#94a3b8', 7690000.00, 10, N'/uploads/products/freezer-sanaky-silver.svg', 0),
(211, 30, N'SNK-365-BLK', N'365 Lít - Đen Kính Cường Lực', N'365 Lít', N'Đen Kính Cường Lực', N'#18181b', 7990000.00, 8, N'/uploads/products/freezer-sanaky-black.svg', 0),
(212, 30, N'SNK-485-WHT', N'485 Lít - Trắng Sứ', N'485 Lít', N'Trắng Sứ', N'#ffffff', 9490000.00, 9, N'/uploads/products/freezer-sanaky-white.svg', 0),
(213, 31, N'SAM-WM-10-WHT', N'10.0 Kg - Trắng Sứ', N'10.0 Kg', N'Trắng Sứ', N'#f8fafc', 11490000.00, 10, N'/uploads/products/washer-samsung-white.svg', 0),
(214, 31, N'SAM-WM-12-WHT', N'12.0 Kg - Trắng Sứ', N'12.0 Kg', N'Trắng Sứ', N'#f8fafc', 12990000.00, 12, N'/uploads/products/washer-samsung-white.svg', 1),
(215, 31, N'SAM-WM-12-BLK', N'12.0 Kg - Đen Nhám', N'12.0 Kg', N'Đen Nhám', N'#18181b', 13490000.00, 9, N'/uploads/products/washer-samsung-black.svg', 0),
(216, 31, N'SAM-WM-12-GRY', N'12.0 Kg - Xám Than Chì', N'12.0 Kg', N'Xám Than Chì', N'#475569', 13290000.00, 8, N'/uploads/products/washer-samsung-graphite.svg', 0),
(217, 31, N'SAM-WM-12-BEI', N'12.0 Kg - Be Sáng', N'12.0 Kg', N'Be Sáng', N'#d6cfc4', 13590000.00, 7, N'/uploads/products/washer-samsung-beige.svg', 0),
(218, 32, N'LG-DR-9-WHT', N'9.0 Kg - Trắng Sứ', N'9.0 Kg', N'Trắng Sứ', N'#ffffff', 14990000.00, 10, N'/uploads/products/dryer-lg-white.svg', 1),
(219, 32, N'LG-DR-9-BLK', N'9.0 Kg - Đen Gương', N'9.0 Kg', N'Đen Gương', N'#18181b', 15690000.00, 8, N'/uploads/products/dryer-lg-black.svg', 0),
(220, 32, N'LG-DR-9-GRY', N'9.0 Kg - Xám Titan', N'9.0 Kg', N'Xám Titan', N'#475569', 15490000.00, 8, N'/uploads/products/dryer-lg-graphite.svg', 0),
(221, 32, N'LG-DR-105-SLV', N'10.5 Kg - Bạc Inox', N'10.5 Kg', N'Bạc Inox', N'#94a3b8', 17490000.00, 6, N'/uploads/products/dryer-lg-silver.svg', 0),
(222, 33, N'PAN-WM-95-SLV', N'9.5 Kg - Bạc Thép', N'9.5 Kg', N'Bạc Thép', N'#94a3b8', 10290000.00, 11, N'/uploads/products/washer-panasonic-silver.svg', 0),
(223, 33, N'PAN-WM-105-SLV', N'10.5 Kg - Bạc Thép', N'10.5 Kg', N'Bạc Thép', N'#94a3b8', 11490000.00, 10, N'/uploads/products/washer-panasonic-silver.svg', 1),
(224, 33, N'PAN-WM-105-BLK', N'10.5 Kg - Đen Nhám', N'10.5 Kg', N'Đen Nhám', N'#1f2937', 11790000.00, 8, N'/uploads/products/washer-panasonic-black.svg', 0),
(225, 33, N'PAN-WM-105-WHT', N'10.5 Kg - Trắng Sứ', N'10.5 Kg', N'Trắng Sứ', N'#f8fafc', 11390000.00, 9, N'/uploads/products/washer-panasonic-white.svg', 0),
(226, 33, N'PAN-WM-105-GRY', N'10.5 Kg - Xám Khói', N'10.5 Kg', N'Xám Khói', N'#475569', 11590000.00, 7, N'/uploads/products/washer-panasonic-graphite.svg', 0),
(227, 34, N'ELX-DR-85-WHT', N'8.5 Kg - Trắng Sứ', N'8.5 Kg', N'Trắng Sứ', N'#ffffff', 8490000.00, 12, N'/uploads/products/dryer-electrolux-white.svg', 1),
(228, 34, N'ELX-DR-85-GRY', N'8.5 Kg - Xám Titan', N'8.5 Kg', N'Xám Titan', N'#475569', 8890000.00, 10, N'/uploads/products/dryer-electrolux-graphite.svg', 0),
(229, 34, N'ELX-DR-85-SLV', N'8.5 Kg - Bạc Inox', N'8.5 Kg', N'Bạc Inox', N'#94a3b8', 8790000.00, 9, N'/uploads/products/dryer-electrolux-silver.svg', 0),
(230, 34, N'ELX-DR-90-WHT', N'9.0 Kg - Trắng Sứ', N'9.0 Kg', N'Trắng Sứ', N'#ffffff', 9490000.00, 8, N'/uploads/products/dryer-electrolux-white.svg', 0),
(231, 35, N'LG-AC-10-WHT', N'1.0 HP - Trắng Sứ', N'1.0 HP (9000 BTU)', N'Trắng Sứ', N'#ffffff', 11890000.00, 14, N'/uploads/products/ac-lg-white.svg', 1),
(232, 35, N'LG-AC-10-SLV', N'1.0 HP - Xám Bạc', N'1.0 HP (9000 BTU)', N'Xám Bạc', N'#cbd5e1', 12190000.00, 10, N'/uploads/products/ac-lg-silver.svg', 0),
(233, 35, N'LG-AC-15-WHT', N'1.5 HP - Trắng Sứ', N'1.5 HP (12000 BTU)', N'Trắng Sứ', N'#ffffff', 14290000.00, 11, N'/uploads/products/ac-lg-white.svg', 0),
(234, 35, N'LG-AC-15-BEI', N'1.5 HP - Be Nhạt', N'1.5 HP (12000 BTU)', N'Be Nhạt', N'#e7e0d6', 14590000.00, 8, N'/uploads/products/ac-lg-beige.svg', 0),
(235, 36, N'CSP-AC-10-WHT', N'1.0 HP - Trắng Sứ', N'1.0 HP (9000 BTU)', N'Trắng Sứ', N'#ffffff', 6890000.00, 18, N'/uploads/products/ac-casper-white.svg', 1),
(236, 36, N'CSP-AC-10-SLV', N'1.0 HP - Bạc Nhám', N'1.0 HP (9000 BTU)', N'Bạc Nhám', N'#cbd5e1', 7090000.00, 12, N'/uploads/products/ac-casper-silver.svg', 0),
(237, 36, N'CSP-AC-15-WHT', N'1.5 HP - Trắng Sứ', N'1.5 HP (12000 BTU)', N'Trắng Sứ', N'#ffffff', 8290000.00, 14, N'/uploads/products/ac-casper-white.svg', 0),
(238, 36, N'CSP-AC-20-WHT', N'2.0 HP - Trắng Sứ', N'2.0 HP (18000 BTU)', N'Trắng Sứ', N'#ffffff', 12490000.00, 9, N'/uploads/products/ac-casper-white.svg', 0),
(239, 37, N'MIT-AC-10-WHT', N'1.0 HP - Trắng Ngọc', N'1.0 HP (9000 BTU)', N'Trắng Ngọc', N'#f8fafc', 11290000.00, 12, N'/uploads/products/ac-mitsubishi-white.svg', 0),
(240, 37, N'MIT-AC-15-WHT', N'1.5 HP - Trắng Ngọc', N'1.5 HP (12000 BTU)', N'Trắng Ngọc', N'#f8fafc', 13490000.00, 11, N'/uploads/products/ac-mitsubishi-white.svg', 1),
(241, 37, N'MIT-AC-15-SLV', N'1.5 HP - Xám Nhạt', N'1.5 HP (12000 BTU)', N'Xám Nhạt', N'#cbd5e1', 13790000.00, 8, N'/uploads/products/ac-mitsubishi-silver.svg', 0),
(242, 37, N'MIT-AC-15-INS', N'1.5 HP - Kèm Lắp Đặt Trọn Gói', N'1.5 HP (12000 BTU)', N'Trắng Ngọc (Gói Lắp Đặt)', N'#e2e8f0', 14390000.00, 10, N'/uploads/products/ac-mitsubishi-white.svg', 0),
(243, 38, N'MI-FN2-WHT', N'Tiêu Chuẩn - Trắng Sứ', N'Tiêu Chuẩn', N'Trắng Sứ', N'#f8fafc', 2190000.00, 18, N'/uploads/products/fan-xiaomi-white.svg', 1),
(244, 38, N'MI-FN2-GRY', N'Tiêu Chuẩn - Xám Không Gian', N'Tiêu Chuẩn', N'Xám Không Gian', N'#475569', 2290000.00, 14, N'/uploads/products/fan-xiaomi-grey.svg', 0),
(245, 38, N'MI-FN2-BLK', N'Tiêu Chuẩn - Đen Nhám', N'Tiêu Chuẩn', N'Đen Nhám', N'#18181b', 2350000.00, 12, N'/uploads/products/fan-xiaomi-black.svg', 0),
(246, 38, N'MI-FN2-BAT-WHT', N'Bản Pin Sạc Không Dây - Trắng Sứ', N'Pin Sạc Không Dây', N'Trắng Sứ', N'#f8fafc', 2690000.00, 11, N'/uploads/products/fan-xiaomi-white.svg', 0),
(247, 39, N'ECO-X2-BLK', N'Tiêu Chuẩn - Đen Obsidian', N'Tiêu Chuẩn', N'Đen Obsidian', N'#18181b', 18990000.00, 10, N'/uploads/products/robot-ecovacs-black.svg', 1),
(248, 39, N'ECO-X2-WHT', N'Tiêu Chuẩn - Trắng Sứ', N'Tiêu Chuẩn', N'Trắng Sứ', N'#f8fafc', 18990000.00, 9, N'/uploads/products/robot-ecovacs-white.svg', 0),
(249, 39, N'ECO-X2-GRY', N'Tiêu Chuẩn - Xám Titan', N'Tiêu Chuẩn', N'Xám Titan', N'#475569', 19290000.00, 8, N'/uploads/products/robot-ecovacs-graphite.svg', 0),
(250, 39, N'ECO-X2-SLV', N'Tiêu Chuẩn - Bạc Bạch Kim', N'Tiêu Chuẩn', N'Bạc Bạch Kim', N'#cbd5e1', 19390000.00, 7, N'/uploads/products/robot-ecovacs-silver.svg', 0),
(251, 39, N'ECO-X2-PRO-BLK', N'Full Phụ Kiện - Đen Obsidian', N'Full Phụ Kiện', N'Đen Obsidian', N'#18181b', 20490000.00, 6, N'/uploads/products/robot-ecovacs-black.svg', 0),
(252, 40, N'DYS-V15-SLV', N'Tiêu Chuẩn - Xám Niken', N'Tiêu Chuẩn', N'Xám Niken', N'#64748b', 17490000.00, 10, N'/uploads/products/vacuum-dyson-silver.svg', 1),
(253, 40, N'DYS-V15-BLK', N'Tiêu Chuẩn - Đen Than Chì', N'Tiêu Chuẩn', N'Đen Than Chì', N'#18181b', 17990000.00, 8, N'/uploads/products/vacuum-dyson-black.svg', 0),
(254, 40, N'DYS-V15-TIT', N'Tiêu Chuẩn - Bạc Titan', N'Tiêu Chuẩn', N'Bạc Titan', N'#cbd5e1', 17690000.00, 9, N'/uploads/products/vacuum-dyson-titanium.svg', 0),
(255, 40, N'DYS-V15-ABS-SLV', N'Bản Absolute Full Đầu Hút - Xám Niken', N'Bản Absolute', N'Xám Niken', N'#64748b', 19490000.00, 6, N'/uploads/products/vacuum-dyson-silver.svg', 0),
(256, 41, N'BSC-DW-SLV', N'Tiêu Chuẩn - Bạc Inox', N'Tiêu Chuẩn', N'Bạc Inox', N'#94a3b8', 23990000.00, 9, N'/uploads/products/dishwasher-bosch-silver.svg', 1),
(257, 41, N'BSC-DW-BLK', N'Tiêu Chuẩn - Đen Nhám', N'Tiêu Chuẩn', N'Đen Nhám', N'#1f2937', 24990000.00, 7, N'/uploads/products/dishwasher-bosch-black.svg', 0),
(258, 41, N'BSC-DW-WHT', N'Tiêu Chuẩn - Trắng Sứ', N'Tiêu Chuẩn', N'Trắng Sứ', N'#f8fafc', 23790000.00, 8, N'/uploads/products/dishwasher-bosch-white.svg', 0),
(259, 41, N'BSC-DW-GRY', N'Tiêu Chuẩn - Xám Titan', N'Tiêu Chuẩn', N'Xám Titan', N'#475569', 24490000.00, 7, N'/uploads/products/dishwasher-bosch-graphite.svg', 0),
(260, 41, N'BSC-DW-PRO-SLV', N'Kèm Muối + Viên Rửa - Bạc Inox', N'Kèm Combo Viên Rửa', N'Bạc Inox', N'#94a3b8', 24690000.00, 6, N'/uploads/products/dishwasher-bosch-silver.svg', 0),
(261, 42, N'SHP-MW-32-BLK', N'32 Lít - Đen Gương', N'32 Lít', N'Đen Gương', N'#18181b', 3890000.00, 14, N'/uploads/products/microwave-sharp-black.svg', 1),
(262, 42, N'SHP-MW-32-SLV', N'32 Lít - Bạc Inox', N'32 Lít', N'Bạc Inox', N'#94a3b8', 3990000.00, 11, N'/uploads/products/microwave-sharp-silver.svg', 0),
(263, 42, N'SHP-MW-32-GRY', N'32 Lít - Xám Khói', N'32 Lít', N'Xám Khói', N'#475569', 3950000.00, 10, N'/uploads/products/microwave-sharp-graphite.svg', 0),
(264, 42, N'SHP-MW-25-WHT', N'25 Lít - Trắng Sứ', N'25 Lít', N'Trắng Sứ', N'#f8fafc', 3190000.00, 12, N'/uploads/products/microwave-sharp-white.svg', 0),
(265, 43, N'ELX-OV-BLK', N'Tiêu Chuẩn - Đen Gương', N'Tiêu Chuẩn', N'Đen Gương', N'#111827', 12990000.00, 9, N'/uploads/products/oven-electrolux-black.svg', 1),
(266, 43, N'ELX-OV-SLV', N'Tiêu Chuẩn - Bạc Inox', N'Tiêu Chuẩn', N'Bạc Inox', N'#94a3b8', 13290000.00, 8, N'/uploads/products/oven-electrolux-silver.svg', 0),
(267, 43, N'ELX-OV-GRY', N'Tiêu Chuẩn - Xám Than Chì', N'Tiêu Chuẩn', N'Xám Than Chì', N'#334155', 13490000.00, 7, N'/uploads/products/oven-electrolux-graphite.svg', 0),
(268, 43, N'ELX-OV-PRO-BLK', N'Kèm Khay Đá Nướng - Đen Gương', N'Kèm Khay Đá Nướng', N'Đen Gương', N'#111827', 13890000.00, 6, N'/uploads/products/oven-electrolux-black.svg', 0),
(269, 44, N'LG-AP-1T-WHT', N'1 Tầng - Trắng Sứ', N'1 Tầng (60m²)', N'Trắng Sứ', N'#ffffff', 5990000.00, 14, N'/uploads/products/purifier-lg-white.svg', 1),
(270, 44, N'LG-AP-1T-BEI', N'1 Tầng - Be Sáng', N'1 Tầng (60m²)', N'Be Sáng', N'#d6cfc4', 6190000.00, 10, N'/uploads/products/purifier-lg-beige.svg', 0),
(271, 44, N'LG-AP-1T-GRY', N'1 Tầng - Xám Khói', N'1 Tầng (60m²)', N'Xám Khói', N'#475569', 6190000.00, 9, N'/uploads/products/purifier-lg-graphite.svg', 0),
(272, 44, N'LG-AP-2T-BLK', N'2 Tầng Alpha - Đen Nhám', N'2 Tầng (100m²)', N'Đen Nhám', N'#18181b', 12490000.00, 6, N'/uploads/products/purifier-lg-black.svg', 0),
(273, 45, N'AOS-Z7-WHT', N'Tiêu Chuẩn - Trắng Sứ', N'Tiêu Chuẩn', N'Trắng Sứ', N'#f8fafc', 10490000.00, 12, N'/uploads/products/water-aosmith-white.svg', 1),
(274, 45, N'AOS-Z7-BLK', N'Tiêu Chuẩn - Đen Gương', N'Tiêu Chuẩn', N'Đen Gương', N'#18181b', 10790000.00, 10, N'/uploads/products/water-aosmith-black.svg', 0),
(275, 45, N'AOS-Z7-SLV', N'Tiêu Chuẩn - Bạc Inox', N'Tiêu Chuẩn', N'Bạc Inox', N'#94a3b8', 10690000.00, 9, N'/uploads/products/water-aosmith-silver.svg', 0),
(276, 45, N'AOS-Z7-PRO-GRY', N'Kèm Bộ Lõi Dự Phòng - Xám Titan', N'Kèm Bộ Lõi Dự Phòng', N'Xám Titan', N'#475569', 11890000.00, 7, N'/uploads/products/water-aosmith-graphite.svg', 0),
(277, 46, N'PAN-FL-WHT', N'Tiêu Chuẩn - Trắng Sứ', N'Tiêu Chuẩn', N'Trắng Sứ', N'#f8fafc', 1890000.00, 20, N'/uploads/products/flosser-panasonic-white.svg', 1),
(278, 46, N'PAN-FL-BLK', N'Tiêu Chuẩn - Đen Nhám', N'Tiêu Chuẩn', N'Đen Nhám', N'#18181b', 1950000.00, 16, N'/uploads/products/flosser-panasonic-black.svg', 0),
(279, 46, N'PAN-FL-SLV', N'Tiêu Chuẩn - Xám Bạc', N'Tiêu Chuẩn', N'Xám Bạc', N'#94a3b8', 1950000.00, 14, N'/uploads/products/flosser-panasonic-silver.svg', 0),
(280, 46, N'PAN-FL-PRO-WHT', N'Kèm Bộ 4 Đầu Tăm - Trắng Sứ', N'Kèm Bộ 4 Đầu Tăm', N'Trắng Sứ', N'#f8fafc', 2290000.00, 12, N'/uploads/products/flosser-panasonic-white.svg', 0),
(281, 47, N'MI-C400-WHT', N'Chỉ Camera - Trắng Sứ', N'Chỉ Camera', N'Trắng Sứ', N'#f8fafc', 890000.00, 22, N'/uploads/products/camera-xiaomi-white.svg', 1),
(282, 47, N'MI-C400-BLK', N'Chỉ Camera - Đen Nhám', N'Chỉ Camera', N'Đen Nhám', N'#18181b', 940000.00, 16, N'/uploads/products/camera-xiaomi-black.svg', 0),
(283, 47, N'MI-C400-64-WHT', N'Kèm Thẻ 64GB - Trắng Sứ', N'Kèm Thẻ 64GB', N'Trắng Sứ', N'#f8fafc', 1090000.00, 18, N'/uploads/products/camera-xiaomi-white.svg', 0),
(284, 47, N'MI-C400-128-SLV', N'Kèm Thẻ 128GB - Xám Bạc', N'Kèm Thẻ 128GB', N'Xám Bạc', N'#94a3b8', 1290000.00, 14, N'/uploads/products/camera-xiaomi-silver.svg', 0),
(285, 48, N'AQR-M3-BLK', N'Hub M3 Độc Lập - Đen Nhám', N'Hub M3 Độc Lập', N'Đen Nhám', N'#18181b', 2690000.00, 16, N'/uploads/products/hub-aqara-black.svg', 1),
(286, 48, N'AQR-M3-WHT', N'Hub M3 Độc Lập - Trắng Sứ', N'Hub M3 Độc Lập', N'Trắng Sứ', N'#f8fafc', 2690000.00, 14, N'/uploads/products/hub-aqara-white.svg', 0),
(287, 48, N'AQR-M3-GRY', N'Hub M3 Độc Lập - Xám Không Gian', N'Hub M3 Độc Lập', N'Xám Không Gian', N'#475569', 2790000.00, 12, N'/uploads/products/hub-aqara-grey.svg', 0),
(288, 48, N'AQR-M3-KIT-BLK', N'Combo Hub + 3 Cảm Biến - Đen Nhám', N'Combo 3 Cảm Biến', N'Đen Nhám', N'#18181b', 3890000.00, 10, N'/uploads/products/hub-aqara-black.svg', 0);
GO
SET IDENTITY_INSERT dbo.[product_variants] OFF;
GO

-- -------------------------------------------------------------
-- Dữ liệu bảng: product_images (55 dòng)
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
(31, 24, N'/uploads/products/tv-lg-oled-black.svg', 1, 1),
(32, 25, N'/uploads/products/tv-samsung-qled-black.svg', 1, 1),
(33, 26, N'/uploads/products/soundbar-jbl-black.svg', 1, 1),
(34, 27, N'/uploads/products/fridge-samsung-bespoke-black.svg', 1, 1),
(35, 28, N'/uploads/products/fridge-hitachi-black.svg', 1, 1),
(36, 29, N'/uploads/products/fridge-toshiba-black.svg', 1, 1),
(37, 30, N'/uploads/products/freezer-sanaky-white.svg', 1, 1),
(38, 31, N'/uploads/products/washer-samsung-white.svg', 1, 1),
(39, 32, N'/uploads/products/dryer-lg-white.svg', 1, 1),
(40, 33, N'/uploads/products/washer-panasonic-silver.svg', 1, 1),
(41, 34, N'/uploads/products/dryer-electrolux-white.svg', 1, 1),
(42, 35, N'/uploads/products/ac-lg-white.svg', 1, 1),
(43, 36, N'/uploads/products/ac-casper-white.svg', 1, 1),
(44, 37, N'/uploads/products/ac-mitsubishi-white.svg', 1, 1),
(45, 38, N'/uploads/products/fan-xiaomi-white.svg', 1, 1),
(46, 39, N'/uploads/products/robot-ecovacs-black.svg', 1, 1),
(47, 40, N'/uploads/products/vacuum-dyson-silver.svg', 1, 1),
(48, 41, N'/uploads/products/dishwasher-bosch-silver.svg', 1, 1),
(49, 42, N'/uploads/products/microwave-sharp-black.svg', 1, 1),
(50, 43, N'/uploads/products/oven-electrolux-black.svg', 1, 1),
(51, 44, N'/uploads/products/purifier-lg-white.svg', 1, 1),
(52, 45, N'/uploads/products/water-aosmith-white.svg', 1, 1),
(53, 46, N'/uploads/products/flosser-panasonic-white.svg', 1, 1),
(54, 47, N'/uploads/products/camera-xiaomi-white.svg', 1, 1),
(55, 48, N'/uploads/products/hub-aqara-black.svg', 1, 1);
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

