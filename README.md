# Online Auction System

**Ứng dụng đấu giá thời gian thực trên desktop.** Người bán đăng sản phẩm và mở phiên đấu giá. Nhiều người mua có thể đặt giá đồng thời, theo dõi giá mới và xem kết quả trên giao diện JavaFX. Một máy chạy server để xử lý phiên và lưu dữ liệu. Các client có thể chạy trên cùng máy hoặc trên nhiều laptop dùng chung mạng nội bộ.

![Java 17](https://img.shields.io/badge/Java-17-263445?style=flat-square)
![JavaFX 21](https://img.shields.io/badge/JavaFX-21-263445?style=flat-square)
![SQLite](https://img.shields.io/badge/Database-SQLite-263445?style=flat-square)

[Cài đặt](#công-nghệ-và-cài-đặt) · [Chạy ứng dụng](#chạy-ứng-dụng) · [Kết nối nhiều máy](#kết-nối-nhiều-máy) · [Chức năng](#chức-năng-đã-hoàn-thành) · [Video demo](#video-demo)

## Công nghệ và cài đặt

| Thành phần | Công nghệ |
| :-- | :-- |
| Ngôn ngữ và build | Java 17, Apache Maven |
| Giao diện | JavaFX 21.0.2, FXML, CSS |
| Mạng | Java Socket TCP, thông điệp JSON UTF-8 qua Gson |
| Lưu trữ | SQLite qua JDBC, chỉ server truy cập |
| Kiểm thử và CI | JUnit 5, Checkstyle, JaCoCo, GitHub Actions |

Hướng dẫn chạy dưới đây dùng **Windows và PowerShell**. Cài **JDK 17** và **Maven** trên mỗi máy chạy từ mã nguồn. Máy mở client cần môi trường đồ họa. Maven tải JavaFX và các thư viện cần thiết trong lần build đầu tiên. Server tự tạo database SQLite khi khởi động.

Kiểm tra môi trường trong PowerShell bằng hai lệnh sau.

```powershell
java -version
mvn -version
```

## Cấu trúc dự án

| Module | Trách nhiệm |
| :-- | :-- |
| [common](common/) | Model, DTO và định dạng thông điệp dùng chung. |
| [server](server/) | Xác thực, xử lý lượt đặt giá, quản lý phiên, lưu SQLite và gửi sự kiện. |
| [client](client/) | Giao diện JavaFX, kết nối TCP và cập nhật dữ liệu khi server gửi sự kiện. |

```mermaid
flowchart LR
    A["Seller · Bidder · Admin"] --> C["JavaFX Client"]
    C <-->|TCP / JSON| S["Auction Server"]
    S --- D[("SQLite")]
```

## Chạy ứng dụng

Chạy các lệnh tại thư mục chứa `pom.xml`.

### 1. Build dự án

```powershell
mvn -B clean install
```

Nếu chạy trên nhiều máy, thực hiện bước này trên máy chủ và từng máy khách dùng mã nguồn.

### 2. Mở server

Trong PowerShell thứ nhất, chạy hai lệnh sau để thử trên cùng một máy.

```powershell
$env:AUCTION_BIND_HOST = '127.0.0.1'
mvn -pl server exec:java '-Dexec.mainClass=com.btl.auction.server.ServerMain'
```

Giữ terminal mở khi thấy `Auction server listening on 127.0.0.1:5555`. Server lưu dữ liệu mặc định tại `data/auction.db`. Để máy khác kết nối, cấu hình theo mục [Kết nối nhiều máy](#kết-nối-nhiều-máy).

### 3. Mở client

Mở PowerShell thứ hai tại thư mục dự án và chạy lệnh dưới đây.

```powershell
mvn -pl client javafx:run
```

Nhập `127.0.0.1` vào ô **Địa chỉ máy chủ** khi client chạy trên máy server với cấu hình ở bước 2. Sau đó đăng ký hoặc đăng nhập. Mỗi lần chạy lệnh client từ một terminal khác sẽ mở thêm một cửa sổ.

<details>
<summary>Dùng tài khoản và phiên đấu giá mẫu</summary>

Sau khi build, chạy hai lệnh dưới đây trên máy chủ. Nếu đang có server chạy ở cổng `5555`, dừng tiến trình đó trước. Đặt `AUCTION_BIND_HOST` theo chế độ kết nối đã chọn.

```powershell
mvn -pl server exec:java '-Dexec.mainClass=com.btl.auction.server.service.DemoSeeder' '-Dexec.args=data/demo.db'
mvn -pl server exec:java '-Dexec.mainClass=com.btl.auction.server.ServerMain' '-Dexec.args=5555 data/demo.db'
```

| Vai trò | Tài khoản mẫu |
| :-- | :-- |
| Seller | `demo_seller` |
| Bidder | `demo_bidder_a`, `demo_bidder_b` |
| Admin | `demo_admin` |

Mật khẩu mặc định của cả bốn tài khoản mẫu là `DemoPass123!`. Có thể đặt `AUCTION_DEMO_PASSWORD` trước khi tạo database mẫu mới. Phiên mở sẵn kết thúc khoảng 30 phút sau khi tạo dữ liệu.

Mở hai client, đăng nhập bằng hai tài khoản Bidder và chọn cùng một phiên đang chạy. Đặt giá ở cửa sổ thứ nhất rồi kiểm tra giá và biểu đồ ở cửa sổ thứ hai.

</details>

## Kết nối nhiều máy

**1. Kết nối vào Wi-Fi do laptop server phát.** Trên máy chủ, bật **Settings → Network & Internet → Mobile hotspot**. Trên máy khách, chọn mạng và nhập mật khẩu hiển thị trong phần cài đặt đó.

```text
Tên Wi-Fi : <TEN_WIFI_HOTSPOT>
Mật khẩu  : <MAT_KHAU_HOTSPOT>
```

**2. Khởi động server tại IP hotspot.** Dùng hai lệnh dưới đây khi chạy qua hotspot.

```powershell
$env:AUCTION_BIND_HOST = '<IP_HOTSPOT_MAY_CHU>'
mvn -pl server exec:java '-Dexec.mainClass=com.btl.auction.server.ServerMain'
```

> Thay toàn bộ `<IP_HOTSPOT_MAY_CHU>`, gồm cả dấu `<` và `>`, bằng IPv4 của laptop server trên mạng hotspot. Trên một máy khách đã kết nối, chạy `ipconfig` và xem IPv4 ở dòng **Default Gateway** của kết nối Wi-Fi đó. Giữ dấu nháy đơn quanh IP trong lệnh.

**3. Mở client trên từng máy khách.** Chạy lệnh Maven ở bước 3 của mục [Chạy ứng dụng](#chạy-ứng-dụng). Nhập **chính IP ở trên** vào ô **Địa chỉ máy chủ**. Cổng mặc định là `5555`.

Nếu client chưa kết nối được, thay IP trong lệnh dưới đây rồi chạy trên máy khách.

```powershell
Test-NetConnection '<IP_HOTSPOT_MAY_CHU>' -Port 5555
```

Nếu `TcpTestSucceeded` là `False`, kiểm tra máy khách đã vào đúng Wi-Fi, terminal server đang hiện đúng IP và Windows Firewall cho phép TCP `5555` trong mạng hotspot.

## Chức năng đã hoàn thành

✓ **Tài khoản và phân quyền.** Đăng ký Seller hoặc Bidder, đăng nhập, đăng xuất và kiểm tra quyền tại server. Tài khoản Admin được tạo ở phía server.

✓ **Quản lý sản phẩm và phiên.** Seller thêm, sửa, xóa sản phẩm theo quyền và trạng thái, rồi đặt lịch tạo phiên đấu giá.

✓ **Đặt giá thời gian thực.** Server kiểm tra lượt đặt giá, xử lý các lượt gửi đồng thời và gửi giá mới tới client đang xem.

✓ **Kết thúc phiên và quản trị.** Server tự đóng phiên, xác định người thắng và lưu lịch sử. Admin có thể xác nhận thanh toán hoặc hủy phiên theo trạng thái cho phép.

✓ **Auto-bid.** Bidder thiết lập giá tối đa và bước tăng, rồi có thể tắt cấu hình trong màn chi tiết.

✓ **Gia hạn sát giờ.** Một lượt đặt giá hợp lệ trong 30 giây cuối gia hạn thêm 30 giây theo cấu hình mặc định.

✓ **Biểu đồ giá.** Biểu đồ đường và lịch sử tự cập nhật khi có lượt đặt giá mới.

✓ **Sao lưu và khôi phục.** Máy chủ hỗ trợ xuất snapshot JSON và khôi phục sang database mới.

## Kiểm thử

```powershell
mvn -B clean verify
```

Maven chạy JUnit, Checkstyle và JaCoCo. Báo cáo nằm trong `target/surefire-reports/` và `target/site/jacoco/` của từng module. GitHub Actions kiểm tra ngưỡng 60% số dòng tính chung ba module.

## Video demo

Link video: https://youtu.be/AQxXl1J6nA4
