#  Multi-Vendor E-Commerce Platform - Backend Service

Hệ thống Backend chuyên biệt cho Sàn Thương mại Điện tử Đa người bán (Multi-Vendor E-Commerce Platform), được phát triển bằng Java 21 và Spring Boot 3. Hệ thống đảm bảo tính mở rộng, bảo mật cao và tích hợp đầy đủ các nghiệp vụ thương mại điện tử thực tế.

##  Công nghệ & Thư viện sử dụng

- **Core & Framework**: Java 21, Spring Boot 3.4.x
- **Security & Authorization**: Spring Security, JSON Web Token (JWT), BCrypt Password Encoder
- **Database & Persistence**: MySQL 8.0, Spring Data JPA (Hibernate), Flyway DB Migration
- **Third-party Services & Protocols**: Cổng thanh toán VNPay Sandbox, Spring Mail (SMTP), RESTful APIs
- **Background Tasks**: Spring Scheduled Tasks (`@Scheduled`)
- **Integration**: Feign/HTTP Client tích hợp với AI Service (Moderation & Semantic Search)
- **Build Tool**: Maven

##  Chi tiết các Chức năng & Nghiệp vụ kỹ thuật

### 1. Xác thực & Phân quyền Hệ thống (Authentication & Authorization)
- Phân quyền người dùng theo vai trò: `ROLE_ADMIN`, `ROLE_SHOP`, `ROLE_CUSTOMER`.
- Cơ chế đăng nhập không trạng thái (Stateless Authentication) sử dụng **JWT Token**.
- Xác thực tài khoản & Quên mật khẩu qua mã **OTP gửi về Email** (Spring Mail + Custom OTP Service).

### 2. Quản lý Sản phẩm & Danh mục đa cấp (Product & Category Management)
- CRUD Sản phẩm, hỗ trợ biến thể phức tạp (Kích thước, Màu sắc, Giá biến thể).
- Tích hợp kiểm duyệt nội dung sản phẩm tự động (**AI Moderation Service**).
- Đồng bộ dữ liệu vector sản phẩm sang dịch vụ tìm kiếm ngữ nghĩa (**AI Search Client Integration**).

### 3. Nghiệp vụ Gian hàng & Phân chia Hoa hồng (Multi-Vendor & Commission)
- Quy trình Đăng ký & Kiểm duyệt Gian hàng (Shop Registration & Approval Workflow).
- Quản lý tỷ lệ hoa hồng sàn (**Commission Configuration**) tự động tính toán trích phần trăm doanh thu cho từng đơn hàng của gian hàng.

### 4. Giỏ hàng, Đơn hàng & Thanh toán (Cart, Order & Payment)
- Quản lý Giỏ hàng độc lập từng tài khoản.
- Quy trình Xử lý Đơn hàng (Order Processing Lifecycle): Khởi tạo -> Chờ thanh toán -> Đã thanh toán -> Đang giao -> Hoàn thành / Hủy.
- Tích hợp **Cổng thanh toán VNPay API**: Tạo URL thanh toán bảo mật, xử lý checksum checksum SHA-256 / HMAC-SHA512 và xác nhận callback (IPN / Return URL).
- Tự động quét và hủy các đơn hàng quá hạn thanh toán thông qua **Scheduled Tasks**.

### 5. Khuyến mãi & Đánh giá (Vouchers & Reviews)
- Hệ thống Mã giảm giá (Voucher Management): Giảm theo phần trăm hoặc số tiền cố định, giới hạn lượt dùng và thời gian hiệu lực (`VoucherUsageService`).
- Đánh giá sản phẩm (Product Reviews) & Phản hồi từ phía Chủ gian hàng (Shop Reply).

### 6. Quản lý Cơ sở dữ liệu với Flyway
- Sử dụng **Flyway Database Migration** để kiểm soát phiên bản CSDL, tự động chạy script tạo bảng, thêm index và cập nhật cấu trúc schema khi ứng dụng khởi chạy.

---

## 🛠 Hướng dẫn Khởi chạy Hệ thống

### Yêu cầu môi trường
- Java Development Kit (JDK) 21 trở lên
- MySQL Database 8.0+
- Maven 3.8+

### Các bước cài đặt
1. **Clone repository**:
   ```bash
   git clone https://github.com/VanThang-LVT/BE-TMDT
   cd tmdt
   ```
2. **Cấu hình Cơ sở dữ liệu (`src/main/resources/application.properties`)**:
   ```properties
   spring.datasource.url=jdbc:mysql://localhost:3306/tmdt?useUnicode=true&characterEncoding=UTF-8
   spring.datasource.username=YOUR_MYSQL_USER
   spring.datasource.password=YOUR_MYSQL_PASSWORD
   ```
3. **Biên dịch & Khởi chạy**:
   ```bash
   mvn clean package -DskipTests
   mvn spring-boot:run
   ```
   Backend Service sẽ chạy tại: `http://localhost:8080`
