# 🛒 DATN - ECOMMERCE WEB APPLICATION
> Hệ thống thương mại điện tử chuyên cung cấp thiết bị gia dụng thông minh, điện máy và smart home.
> Đồ án Tốt nghiệp (DATN) - Nền tảng bán hàng trực tuyến toàn diện.
# Getting Started

### Reference Documentation
For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.1.0/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.1.0/maven-plugin/build-image.html)
* [Spring Web](https://docs.spring.io/spring-boot/4.1.0/reference/web/servlet.html)
* [Thymeleaf](https://docs.spring.io/spring-boot/4.1.0/reference/web/servlet.html#web.servlet.spring-mvc.template-engines)
* [Spring Data JPA](https://docs.spring.io/spring-boot/4.1.0/reference/data/sql.html#data.sql.jpa-and-spring-data)
* [Spring Security](https://docs.spring.io/spring-boot/4.1.0/reference/web/spring-security.html)
* [Validation](https://docs.spring.io/spring-boot/4.1.0/reference/io/validation.html)
* [Spring Boot DevTools](https://docs.spring.io/spring-boot/4.1.0/reference/using/devtools.html)

### Guides
The following guides illustrate how to use some features concretely:

* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)
* [Handling Form Submission](https://spring.io/guides/gs/handling-form-submission/)
* [Accessing Data with JPA](https://spring.io/guides/gs/accessing-data-jpa/)
* [Securing a Web Application](https://spring.io/guides/gs/securing-web/)
* [Spring Boot and OAuth2](https://spring.io/guides/tutorials/spring-boot-oauth2/)
* [Authenticating a User with LDAP](https://spring.io/guides/gs/authenticating-ldap/)
* [Validation](https://spring.io/guides/gs/validating-form-input/)

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.



## ✨ Các tính năng nổi bật (Core Features)
- **Duyệt & Tìm kiếm sản phẩm**: Bộ lọc đa tiêu chí (danh mục, khoảng giá, từ khóa), tự động cuộn mượt đến danh mục sản phẩm (UX chuẩn CellphoneS).
- **Giỏ hàng & Đặt hàng**: Quản lý giỏ hàng thông minh, áp dụng mã giảm giá Voucher.
- **Thanh toán đa phương thức**: Hỗ trợ COD (tiền mặt khi nhận hàng), VNPay QR / ATM / Quốc tế, và Ví MoMo.
- **Tra cứu đơn hàng chuẩn Shopee**: Theo dõi hành trình đơn theo tab trạng thái, xem chi tiết hóa đơn điện tử và in phiếu mua hàng trực tiếp.
- **Quản trị hệ thống (Admin Portal)**: Báo cáo doanh thu trực quan, quản lý đơn hàng, danh mục, sản phẩm và phân quyền người dùng.

## 🛠️ Công nghệ sử dụng (Technology Stack)
| Phân hệ | Công nghệ | Phiên bản |
| :--- | :--- | :--- |
| **Backend** | Spring Boot, Spring MVC, Spring Data JPA, Spring Security | 3.x / 4.x |
| **Frontend** | Thymeleaf Template Engine, HTML5, CSS3, JavaScript ES6 | Modern Responsive |
| **Database** | Microsoft SQL Server | 2019 / 2022 |
| **Payment Gateway** | VNPay SandBox API, MoMo QR Payment Gateway | Latest API |
| **Build Tool** | Apache Maven Wrapper | 3.9+ |

## 🗄️ Cấu hình cơ sở dữ liệu (Database Setup)
1. Cài đặt **Microsoft SQL Server** và **SQL Server Management Studio (SSMS)**.
2. Tạo database mới:
   `sql
   CREATE DATABASE ECommerceDB;
   `
3. Cấu hình thông tin kết nối trong src/main/resources/application.properties:
   `properties
   spring.datasource.url=jdbc:sqlserver://localhost:1433;databaseName=ECommerceDB;encrypt=true;trustServerCertificate=true
   spring.datasource.username=sa
   spring.datasource.password=123123
   `
"@ -Encoding UTF8
Commit-Change "README.md" "docs(readme): add database installation and SQL Server connection guidelines"

# 5. README Run Guide
Add-Content "README.md" @"

## 🚀 Hướng dẫn cài đặt & khởi chạy dự án
1. **Clone repository**:
   `ash
   git clone https://github.com/ductktp00905-lgtm/DATN-ecommerce.git
   cd DATN-ecommerce
   `
2. **Biên dịch dự án**:
   `ash
   ./mvnw clean compile
   `
3. **Khởi chạy ứng dụng**:
   `ash
   ./mvnw spring-boot:run
   `
4. Truy cập giao diện người dùng tại: http://localhost:8080
"@ -Encoding UTF8
Commit-Change "README.md" "docs(readme): add application launch and Maven build instructions"

# 6. README Payment Integration
Add-Content "README.md" @"

## 💳 Tích hợp cổng thanh toán trực tuyến
- **VNPay Sandbox**: Tích hợp thanh toán bảo mật với mã hóa SHA-512, tự động xác thực chữ ký số np_SecureHash khi nhận IPN/Return callback.
- **MoMo Sandbox**: Tích hợp luồng tạo mã QR thanh toán tức thời qua HMAC-SHA256 signature.

## 📁 Cấu trúc thư mục dự án (Package Structure)
`
com.example.DATN
 ├── config/          # Cấu hình Security, MVC, Bean toàn cục
 ├── controller/      # Controller xử lý routing và view Web
 │    └── admin/      # Quản trị viên Dashboard & CRUD
 ├── dto/             # Data Transfer Objects & Request payload
 ├── entity/          # JPA Entity ánh xạ bảng CSDL SQL Server
 ├── repository/      # Spring Data JPA Repositories
 ├── security/        # Custom UserDetails và xác thực người dùng
 ├── service/         # Business Logic Layer & Service interfaces
 └── util/            # Tiện ích phân trang, định dạng tiền tệ
`
"@ -Encoding UTF8
Commit-Change "README.md" "docs(readme): document project folder structure and MVC architecture"

# 8. README Admin Guide
Add-Content "README.md" @"

## 🛡️ Hướng dẫn phân hệ Quản trị viên (Admin Portal)
- Đường dẫn quản trị: /admin hoặc /admin/dashboard
- Yêu cầu quyền: Người dùng có vai trò ROLE_ADMIN
- Chức năng: Thống kê doanh thu theo ngày/tháng, quản lý trạng thái xử lý đơn hàng (Chờ xác nhận -> Đang giao -> Đã giao -> Đã hủy), quản lý tồn kho và khuyến mãi Voucher.

## 🌐 Danh sách URL chính (Route Mapping)
- Trang chủ: /
- Danh mục sản phẩm: /products (Hỗ trợ lọc categoryId, keyword, minPrice, maxPrice)
- Chi tiết sản phẩm: /products/{id}
- Giỏ hàng: /cart
- Đặt hàng & thanh toán: /checkout
- Tra cứu đơn hàng & xem hóa đơn: /orders/tracking
- Đăng nhập / Đăng ký: /auth/login, /auth/register
"@ -Encoding UTF8
Commit-Change "README.md" "docs(readme): add API endpoints and URL routing reference table"

# 10. README Team & Credits
Add-Content "README.md" @"

## 👥 Nhóm tác giả & Thông tin đồ án
- Dự án: **Đồ án Tốt nghiệp Chuyên ngành Công nghệ Thông tin**
- Đơn vị đào tạo: FPT Polytechnic
- Thành viên thực hiện:
  - **Tuấn Anh** (	uananhops) - Phụ trách phát triển UI/UX, tích hợp hóa đơn Shopee, danh mục cuộn mượt và tối ưu hóa hệ thống.
  - **Đức** (ductktp00905-lgtm) - Phụ trách phát triển tính năng cốt lõi và cơ sở dữ liệu.

## 📋 Kiểm thử & Đóng gói sản phẩm (Production Readiness)
- [x] Đã kiểm thử chức năng tự động cuộn xuống danh mục sản phẩm (#productCatalog).
- [x] Đã kiểm thử tra cứu đơn hàng và xem chi tiết hóa đơn điện tử Shopee-style.
- [x] Đã kiểm thử in hóa đơn thanh toán trực tiếp qua trình duyệt (window.print()).
- [x] Đã kiểm thử xác thực thanh toán an toàn qua VNPay và MoMo Sandbox.
- [x] Mã nguồn sạch sẽ, tuân thủ chuẩn Clean Code và kiến trúc MVC Spring Boot.
