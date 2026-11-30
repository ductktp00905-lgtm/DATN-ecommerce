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
