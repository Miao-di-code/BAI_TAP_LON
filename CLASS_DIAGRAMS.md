# Sơ đồ khối và quan hệ lớp của Online Auction System

Các sơ đồ dưới đây chia theo module để dễ đọc. Sơ đồ đầu tiên chỉ đường đi của dữ liệu; các mũi tên của nó **không phải** ký hiệu quan hệ lớp UML. Những sơ đồ sau dùng ký hiệu UML: kế thừa `--|>`, thực thi interface `..|>`, liên kết `-->`, phụ thuộc `..>`, hợp thành `*--`. Đầu tam giác rỗng luôn hướng về lớp cha hoặc interface.

Chỉ vẽ quan hệ có trong mã nguồn. Ví dụ, `Auction` giữ `itemId` và `BidTransaction` giữ `auctionId`, không giữ đối tượng `Item` hoặc `Auction`; vì vậy không vẽ association giữa các lớp này. Không ép dùng aggregation khi mã không chứng minh rõ quyền sở hữu vòng đời.

Trong mỗi ô lớp, ngăn dưới ghi **các phương thức tiêu biểu** có thật trong mã; `+` là public, `-` là private. Dấu `...` cho biết đã rút gọn danh sách tham số để sơ đồ không quá rộng. Các enum không có phương thức tự viết được để trống.

## 1. Đường đi của một yêu cầu và sự kiện

```mermaid
flowchart LR
    UI[JavaFX controller] --> AC[AppController]
    AC --> SC[SocketClient]
    SC <-->|TCP + JSON từng dòng| SS[SocketServer]
    SS --> CH[ClientHandler]
    CH --> RD[RequestDispatcher]
    RD --> SV[AuthService / ProductService / AuctionService]
    SV --> DAO[DAO]
    DAO --> DB[(SQLite)]
    SV --> PUB[AuctionEventPublisher]
    PUB --> BC[AuctionEventBroadcaster]
    BC --> CS[ClientSession]
    CS --> SC
```

Đường trên là request/response; đường dưới từ `AuctionEventPublisher` là event thời gian thực. `common` cung cấp model, DTO và giao thức JSON cho cả client và server.

## 2. Common: người dùng và phiên đấu giá

```mermaid
classDiagram
    direction LR
    class Entity {
      <<abstract>>
      +long getId()
    }
    class User {
      <<abstract>>
      +String getUsername()
      +String getDisplayName()
      +UserRole getRole()
    }
    class Seller {
      +UserRole getRole()
    }
    class Bidder {
      +UserRole getRole()
    }
    class Admin {
      +UserRole getRole()
    }
    class UserRole {
      <<enumeration>>
    }
    class Auction {
      -long itemId
      -AuctionStatus status
      +boolean acceptsBidsAt(nowEpochMs)
      +Auction transitionTo(AuctionStatus next)
    }
    class AuctionStatus {
      <<enumeration>>
      +boolean canTransitionTo(AuctionStatus next)
    }
    class BidTransaction {
      -long auctionId
      -long bidderUserId
      +long getAuctionId()
      +long getBidderUserId()
      +long getAmountVnd()
    }

    Entity <|-- User
    Entity <|-- Auction
    Entity <|-- BidTransaction
    User <|-- Seller
    User <|-- Bidder
    User <|-- Admin
    User ..> UserRole : returns
    Auction --> AuctionStatus : holds
```

`Auction` và `BidTransaction` liên hệ với các bản ghi khác bằng ID trong dữ liệu, không bằng thuộc tính tham chiếu đối tượng Java.

## 3. Common: sản phẩm và Factory Method

```mermaid
classDiagram
    direction LR
    class Entity {
      <<abstract>>
      +long getId()
    }
    class Item {
      <<abstract>>
      +String getName()
      +long getStartingPriceVnd()
      +ItemCategory getCategory()
      +String getDetail()
    }
    class Electronics {
      +ItemCategory getCategory()
      +String getDetail()
    }
    class Art {
      +ItemCategory getCategory()
      +String getDetail()
    }
    class Vehicle {
      +ItemCategory getCategory()
      +String getDetail()
    }
    class ItemFactory {
      <<abstract>>
      +Item create(id, sellerId, ...)
    }
    class ElectronicsFactory {
      +Item create(id, sellerId, ...)
    }
    class ArtFactory {
      +Item create(id, sellerId, ...)
    }
    class VehicleFactory {
      +Item create(id, sellerId, ...)
    }
    class ItemCategory {
      <<enumeration>>
      +ItemFactory factory()
    }

    Entity <|-- Item
    Item <|-- Electronics
    Item <|-- Art
    Item <|-- Vehicle
    ItemFactory <|-- ElectronicsFactory
    ItemFactory <|-- ArtFactory
    ItemFactory <|-- VehicleFactory
    ItemCategory --> ItemFactory : holds
    ItemFactory ..> Item : returns
    ElectronicsFactory ..> Electronics : creates
    ArtFactory ..> Art : creates
    VehicleFactory ..> Vehicle : creates
```

Các factory tạo đối tượng sản phẩm tương ứng. Mũi tên nét đứt `creates` là dependency vì factory không giữ sản phẩm làm thuộc tính.

## 4. Common: thông điệp mạng

```mermaid
classDiagram
    direction LR
    class RequestMessage {
      <<record>>
      +String requestId()
      +RequestType type()
      +String token()
    }
    class ResponseMessage {
      <<record>>
      +ResponseMessage ok(requestId, payload)
      +ResponseMessage error(requestId, code, message)
    }
    class EventMessage {
      <<record>>
      +EventType type()
      +long auctionId()
    }
    class RequestType {
      <<enumeration>>
    }
    class ErrorCode {
      <<enumeration>>
    }
    class EventType {
      <<enumeration>>
    }
    class JsonCodec {
      +String toJson(message)
      +RequestMessage parseRequest(line)
      +ResponseMessage parseResponse(line)
      +EventMessage parseEvent(line)
    }
    class LineFraming {
      +String readLine(input)
    }

    RequestMessage --> RequestType : holds
    ResponseMessage --> ErrorCode : holds
    EventMessage --> EventType : holds
    JsonCodec ..> RequestMessage : parses / encodes
    JsonCodec ..> ResponseMessage : parses / encodes
    JsonCodec ..> EventMessage : parses / encodes
```

`LineFraming` tách dữ liệu TCP thành từng dòng UTF-8. Các DTO (`UserDto`, `ItemDto`, `AuctionDto`, `BidDto`, `AutoBidDto`) là bản ghi dữ liệu chung được đưa vào nội dung thông điệp khi cần; chúng không kế thừa các lớp message.

## 5. Server: kết nối và phát sự kiện

```mermaid
classDiagram
    direction LR
    class ServerMain {
      +main(args)
    }
    class AntiSnipingPolicy {
      <<record>>
    }
    class SocketServer {
      +start()
      +port()
      +awaitTermination()
      +close()
      -acceptLoop()
    }
    class ClientSession {
      +socket()
      +send(message)
      +sendFinal(message)
      +close()
      -writeLoop()
    }
    class ClientHandler {
      +run()
    }
    class RequestDispatcher {
      +dispatch(request, session)
      -handle(request, session)
    }
    class AuctionEventBroadcaster {
      +subscribe(auctionId, session)
      +unsubscribe(auctionId, session)
      +unsubscribeAll(session)
      +onAuctionEvent(event)
    }
    class AuctionListener {
      <<interface>>
      +void onAuctionEvent(EventMessage event)
    }
    class AuctionEventPublisher {
      +enqueue(event)
      +drain(auctionId)
      +subscribe(auctionId, listener)
      +unsubscribe(auctionId, listener)
      +publish(event)
    }
    class AuctionScheduler {
      +close()
    }
    class AuctionService {
      +placeBid(bidderId, auctionId, amountVnd)
      +closeExpired(now)
    }

    ServerMain ..> SocketServer : creates
    ServerMain ..> AntiSnipingPolicy : configures
    SocketServer *-- "0..*" ClientSession : creates / closes
    SocketServer ..> ClientHandler : creates per connection
    SocketServer --> RequestDispatcher : holds
    SocketServer --> AuctionEventBroadcaster : holds
    SocketServer --> AuctionService : holds
    SocketServer --> AuctionScheduler : holds
    ClientHandler --> ClientSession : holds
    ClientHandler --> RequestDispatcher : holds
    ClientHandler --> AuctionEventBroadcaster : holds
    AuctionEventBroadcaster ..|> AuctionListener
    AuctionEventBroadcaster --> AuctionEventPublisher : holds
    AuctionEventBroadcaster --> ClientSession : subscribers
    AuctionEventPublisher --> AuctionListener : subscribers
    AuctionScheduler --> AuctionService : holds
```

`SocketServer` tạo một `ClientSession` cho mỗi kết nối và đóng các session khi server dừng. `ClientHandler` đọc request; `RequestDispatcher` chọn service; `AuctionEventBroadcaster` nhận event qua `AuctionListener` rồi gửi tới session đã theo dõi phiên đấu giá.

## 6. Server: nghiệp vụ và lưu trữ

```mermaid
classDiagram
    direction LR
    class RequestDispatcher {
      +dispatch(request, session)
    }
    class AuthService {
      +register(username, ...)
      +login(username, password)
      +logout(token)
      +requireUser(token)
      +requireRole(token, role)
    }
    class ProductService {
      +createItem(actorId, ...)
      +updateItem(actorId, ...)
      +deleteItem(actorId, itemId)
      +listOwnItems(actorId)
    }
    class AuctionService {
      +createAuction(sellerId, ...)
      +placeBid(bidderId, ...)
      +setAutoBid(bidderId, ...)
      +closeExpired(now)
      +markPaid(actorId, auctionId)
    }
    class AntiSnipingPolicy {
      <<record>>
      +disabled()
      +endAfterAcceptedBid(now, end)
    }
    class AuctionEventPublisher {
      +enqueue(event)
      +drain(auctionId)
      +publish(event)
    }
    class Database {
      +path()
      +openConnection()
    }
    class Auction {
      +acceptsBidsAt(nowEpochMs) boolean
    }
    class BidTransaction {
      +getAmountVnd() long
    }
    class Transactions {
      +read(database, work)
      +write(database, work)
    }
    class UserDao {
      +findByUsername(connection, username)
      +findById(connection, id)
      +insert(connection, ...)
    }
    class ItemDao {
      +find(connection, id)
      +list(connection, sellerId)
      +insert(connection, ...)
      +update(connection, item)
      +delete(connection, id)
    }
    class AuctionDao {
      +find(connection, id)
      +insert(connection, ...)
      +updatePrice(connection, ...)
      +extendEnd(connection, ...)
      +changeStatus(connection, ...)
    }
    class BidDao {
      +insert(connection, ...)
      +list(connection, auctionId)
    }
    class AutoBidDao {
      +find(connection, ...)
      +list(connection, auctionId)
      +save(connection, ...)
      +delete(connection, ...)
    }

    RequestDispatcher --> AuthService : holds
    RequestDispatcher --> ProductService : holds
    RequestDispatcher --> AuctionService : holds
    AuthService --> Database : holds
    ProductService --> Database : holds
    AuctionService --> Database : holds
    AuthService --> UserDao : holds
    ProductService --> UserDao : holds
    ProductService --> ItemDao : holds
    ProductService --> AuctionDao : holds
    AuctionService --> UserDao : holds
    AuctionService --> ItemDao : holds
    AuctionService --> AuctionDao : holds
    AuctionService --> BidDao : holds
    AuctionService --> AutoBidDao : holds
    AuctionService --> AntiSnipingPolicy : holds
    AuctionService --> AuctionEventPublisher : holds
    AuthService ..> Transactions : calls
    ProductService ..> Transactions : calls
    AuctionService ..> Transactions : calls
    Transactions ..> Database : opens connections
    AuctionService ..> Auction : validates bid time
    BidDao ..> BidTransaction : maps stored bid
```

Các service giữ DAO làm thuộc tính và dùng `Transactions` để truy cập SQLite. `Transactions.write()` dùng `BEGIN IMMEDIATE` để giành quyền ghi trước các câu lệnh đọc trong giao dịch. `AuctionService` dùng `Auction` để kiểm tra thời gian đặt giá. `BidDao` đưa dữ liệu đã ghi qua `BidTransaction` trước khi trả DTO.

## 7. Client: giao diện và socket

```mermaid
classDiagram
    direction LR
    class ClientMain {
      +main(args)
      +start(stage)
      +stop()
    }
    class AppController {
      +host()
      +selectHost(nextHost)
      +connect()
      +request(type, payload)
      +signedIn(token, user)
      +show(name)
      +logout()
      +close()
    }
    class SocketClient {
      +connect(host, port)
      +connectAsync(host, port)
      +send(request)
      +addEventListener(listener)
      +latestAuction(auctionId)
      +close()
    }
    class Screen {
      <<interface>>
      +void setApp(AppController app)
      +void leave()
    }
    class LoginController {
      +setApp(app)
      -login()
      -register()
    }
    class RegisterController {
      +setApp(app)
      -register()
      -back()
    }
    class AuctionsController {
      +setApp(app)
      -refresh()
      -detail()
      -logout()
    }
    class DetailController {
      +setApp(app)
      +open(id)
      +leave()
      -bid()
      -history()
      -setAutoBid()
    }
    class SellerController {
      +setApp(app)
      -createItem()
      -updateItem()
      -deleteItem()
      -createAuction()
    }
    class AdminController {
      +setApp(app)
      -refresh()
      -markPaid()
      -cancel()
    }
    class ResultController {
      +setApp(app)
      +open(id)
      -refresh()
    }

    ClientMain --> AppController : holds
    AppController *-- SocketClient : creates / closes
    AppController --> Screen : current screen
    LoginController ..|> Screen
    RegisterController ..|> Screen
    AuctionsController ..|> Screen
    DetailController ..|> Screen
    SellerController ..|> Screen
    AdminController ..|> Screen
    ResultController ..|> Screen
    LoginController --> AppController : holds
    RegisterController --> AppController : holds
    AuctionsController --> AppController : holds
    DetailController --> AppController : holds
    SellerController --> AppController : holds
    AdminController --> AppController : holds
    ResultController --> AppController : holds
```

`AppController` quản lý màn hình và kết nối. `LoginController` chuyển địa chỉ máy chủ do người dùng nhập cho `AppController`. Khi địa chỉ đổi, `AppController` đóng kết nối cũ. `SocketClient` nhận phản hồi và sự kiện ở luồng riêng để controller cập nhật JavaFX.

## Cách đọc đường nối

| Ký hiệu | Đọc là | Ví dụ trong dự án |
| --- | --- | --- |
| `A <\|-- B` | B kế thừa A; nét liền, tam giác rỗng ở A | `Item` và `Art` |
| `A <\|.. B` | B thực thi interface A; nét đứt, tam giác rỗng ở A | `Screen` và `DetailController` |
| `A --> B` | A giữ tham chiếu B; nét liền, mũi tên nhọn hở | `ClientHandler` giữ `ClientSession` |
| `A ..> B` | A dùng hoặc tạo B; nét đứt, mũi tên nhọn hở | `ArtFactory` tạo `Art` |
| `A *-- B` | A tạo và quản lý vòng đời B; nét liền, hình thoi đặc ở A | `SocketServer` với `ClientSession` |

Sơ đồ không dùng hình thoi rỗng (aggregation), vì các quan hệ giữ tham chiếu trong phần đã vẽ không cần khẳng định một quan hệ “chứa nhưng không sở hữu” riêng biệt. Hình thoi rỗng và đặc luôn đặt ở phía lớp chứa nếu dùng.
