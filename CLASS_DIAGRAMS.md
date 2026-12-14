# Sơ đồ khối và quan hệ lớp của Online Auction System

Các sơ đồ dưới đây chia theo module để dễ đọc. Sơ đồ đầu tiên chỉ đường đi của dữ liệu; các mũi tên của nó **không phải** ký hiệu quan hệ lớp UML. Những sơ đồ sau dùng ký hiệu UML: kế thừa `--|>`, thực thi interface `..|>`, liên kết `-->`, phụ thuộc `..>`, hợp thành `*--`. Đầu tam giác rỗng luôn hướng về lớp cha hoặc interface.

Chỉ vẽ quan hệ có trong mã nguồn. Ví dụ, `Auction` giữ `itemId` và `BidTransaction` giữ `auctionId`, không giữ đối tượng `Item` hoặc `Auction`; vì vậy không vẽ association giữa các lớp này. Không ép dùng aggregation khi mã không chứng minh rõ quyền sở hữu vòng đời.

Trong mỗi ô lớp, ngăn dưới ghi **các phương thức tiêu biểu** có thật trong mã; `+` là public, `-` là private. Dấu `...` cho biết đã rút gọn danh sách tham số để sơ đồ không quá rộng. Các enum không có phương thức tự viết được để trống.

## 1. Đường đi của một yêu cầu và sự kiện

```mermaid
---
config:
  theme: neutral
  look: classic
  layout: elk
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "15px"
  htmlLabels: false
  flowchart:
    curve: stepAfter
    nodeSpacing: 46
    rankSpacing: 58
    wrappingWidth: 330
---
flowchart TB
    UI[JavaFX controller] --> AC[AppController]
    AC --> SC[SocketClient]
    SC <-->|TCP + newline-delimited JSON| SS[SocketServer]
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
---
config:
  theme: neutral
  look: classic
  layout: elk
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "15px"
---
classDiagram
    direction TB
    class Entity {
      <<abstract>>
      +getId() long
    }
    class User {
      <<abstract>>
      +getUsername() String
      +getDisplayName() String
      +getRole() UserRole
    }
    class Seller {
      +getRole() UserRole
    }
    class Bidder {
      +getRole() UserRole
    }
    class Admin {
      +getRole() UserRole
    }
    class UserRole {
      <<enumeration>>
    }
    class Auction {
      -itemId : long
      -status : AuctionStatus
      +acceptsBidsAt(nowEpochMs) boolean
      +transitionTo(AuctionStatus next) Auction
    }
    class AuctionStatus {
      <<enumeration>>
      +canTransitionTo(AuctionStatus next) boolean
    }
    class BidTransaction {
      -auctionId : long
      -bidderUserId : long
      +getAuctionId() long
      +getBidderUserId() long
      +getAmountVnd() long
    }

    Entity <|-- User
    Entity <|-- Auction
    Entity <|-- BidTransaction
    User <|-- Seller
    User <|-- Bidder
    User <|-- Admin
    User ..> UserRole : returns
    Auction --> AuctionStatus
```

`Auction` và `BidTransaction` liên hệ với các bản ghi khác bằng ID trong dữ liệu, không bằng thuộc tính tham chiếu đối tượng Java.

## 3. Common: sản phẩm và Factory Method

```mermaid
---
config:
  theme: neutral
  look: classic
  layout: elk
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "15px"
---
classDiagram
    direction TB
    class Entity {
      <<abstract>>
      +getId() long
    }
    class Item {
      <<abstract>>
      +getName() String
      +getStartingPriceVnd() long
      +getCategory() ItemCategory
      +getDetail() String
    }
    class Electronics {
      +getCategory() ItemCategory
      +getDetail() String
    }
    class Art {
      +getCategory() ItemCategory
      +getDetail() String
    }
    class Vehicle {
      +getCategory() ItemCategory
      +getDetail() String
    }
    class ItemFactory {
      <<abstract>>
      +create(id, sellerId, ...) Item
    }
    class ElectronicsFactory {
      +create(id, sellerId, ...) Item
    }
    class ArtFactory {
      +create(id, sellerId, ...) Item
    }
    class VehicleFactory {
      +create(id, sellerId, ...) Item
    }
    class ItemCategory {
      <<enumeration>>
      +factory() ItemFactory
    }

    Entity <|-- Item
    Item <|-- Electronics
    Item <|-- Art
    Item <|-- Vehicle
    ItemFactory <|-- ElectronicsFactory
    ItemFactory <|-- ArtFactory
    ItemFactory <|-- VehicleFactory
    ItemCategory --> ItemFactory
    ItemFactory ..> Item : returns
    ElectronicsFactory ..> Electronics : creates
    ArtFactory ..> Art : creates
    VehicleFactory ..> Vehicle : creates
```

Các factory tạo đối tượng sản phẩm tương ứng. Mũi tên nét đứt `creates` là dependency vì factory không giữ sản phẩm làm thuộc tính.

## 4. Common: thông điệp mạng

```mermaid
---
config:
  theme: neutral
  look: classic
  layout: elk
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "15px"
---
classDiagram
    direction TB
    class RequestMessage {
      <<record>>
      -requestId : String
      -type : RequestType
      -token : String
      -payload : JsonObject
      +requestId() String
      +type() RequestType
      +token() String
      +payload() JsonObject
    }
    class ResponseMessage {
      <<record>>
      -requestId : String
      -success : boolean
      -payload : JsonObject
      -errorCode : ErrorCode
      -message : String
      +ok(requestId, payload) ResponseMessage$
      +error(requestId, code, message) ResponseMessage$
    }
    class EventMessage {
      <<record>>
      -type : EventType
      -auctionId : long
      -payload : JsonObject
      +type() EventType
      +auctionId() long
      +payload() JsonObject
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
      +toJson(message) String$
      +parseRequest(line) RequestMessage$
      +parseResponse(line) ResponseMessage$
      +parseEvent(line) EventMessage$
    }
    class LineFraming {
      +MAX_LINE_BYTES : int$
      +readLine(input) String$
    }

    class InvalidProtocolException {
      +InvalidProtocolException(message, cause)
    }

    RequestMessage --> RequestType
    ResponseMessage --> ErrorCode
    EventMessage --> EventType
    JsonCodec ..> RequestMessage : parses and encodes JSON
    JsonCodec ..> ResponseMessage : parses and encodes JSON
    JsonCodec ..> EventMessage : parses and encodes JSON
    JsonCodec ..> InvalidProtocolException : throws on invalid messages
```

`LineFraming` tách dữ liệu TCP thành từng dòng UTF-8. Các DTO (`UserDto`, `ItemDto`, `AuctionDto`, `BidDto`, `AutoBidDto`) là bản ghi dữ liệu chung được đưa vào nội dung thông điệp khi cần; chúng không kế thừa các lớp message.

## 5. Server: kết nối và phát sự kiện

```mermaid
---
config:
  theme: neutral
  look: classic
  layout: elk
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "15px"
---
classDiagram
    direction TB
    class ServerMain {
      -DEFAULT_PORT : int$
      +main(args) void$
    }
    class AntiSnipingPolicy {
      <<record>>
    }
    class SocketServer {
      -listener : ServerSocket
      -sessions : Set~ClientSession~
      -handlers : ExecutorService
      +start() void
      +port() int
      +awaitTermination() void
      +close() void
      -acceptLoop() void
    }
    class ClientSession {
      -socket : Socket
      -outbound : ArrayBlockingQueue~Outbound~
      -open : AtomicBoolean
      -writer : Thread
      +socket() Socket
      +send(message) boolean
      +sendFinal(message) void
      +close() void
      -writeLoop() void
    }
    class ClientHandler {
      -session : ClientSession
      -dispatcher : RequestDispatcher
      -broadcaster : AuctionEventBroadcaster
      +run() void
    }
    class RequestDispatcher {
      -auth : AuthService
      -products : ProductService
      -auctions : AuctionService
      +dispatch(request, session) ResponseMessage
      -handle(request, session) JsonObject
    }
    class AuctionEventBroadcaster {
      -publisher : AuctionEventPublisher
      -subscribers : ConcurrentHashMap
      +subscribe(auctionId, session) void
      +unsubscribe(auctionId, session) void
      +unsubscribeAll(session) void
      +onAuctionEvent(event) void
    }
    class AuctionListener {
      <<interface>>
      +onAuctionEvent(event) void
    }
    class AuctionEventPublisher {
      -listeners : ConcurrentHashMap
      -pending : ConcurrentHashMap
      +enqueue(event) void
      +drain(auctionId) void
      +subscribe(auctionId, listener) void
      +unsubscribe(auctionId, listener) void
      +publish(event) void
    }
    class AuctionScheduler {
      +close() void
    }
    class AuctionService {
      +placeBid(bidderId, auctionId, amountVnd) BidResult
      +closeExpired(now) int
    }

    ServerMain ..> SocketServer : creates
    ServerMain ..> AntiSnipingPolicy : configures
    SocketServer *-- "0..*" ClientSession : creates and closes
    SocketServer ..> ClientHandler : creates per connection
    SocketServer --> RequestDispatcher
    SocketServer --> AuctionEventBroadcaster
    SocketServer --> AuctionService
    SocketServer --> AuctionScheduler
    ClientHandler --> ClientSession
    ClientHandler --> RequestDispatcher : dispatches requests
    ClientHandler --> AuctionEventBroadcaster
    AuctionEventBroadcaster ..|> AuctionListener
    AuctionEventBroadcaster --> AuctionEventPublisher
    AuctionEventBroadcaster --> ClientSession : tracks subscribers by auction
    AuctionEventPublisher --> AuctionListener : tracks listeners by auction
    AuctionScheduler --> AuctionService
    RequestDispatcher --> AuctionService : calls auction service
```

`SocketServer` tạo một `ClientSession` cho mỗi kết nối và đóng các session khi server dừng. `ClientHandler` đọc request; `RequestDispatcher` chọn service; `AuctionEventBroadcaster` nhận event qua `AuctionListener` rồi gửi tới session đã theo dõi phiên đấu giá.

## 6. Server: nghiệp vụ và lưu trữ

```mermaid
---
config:
  theme: neutral
  look: classic
  layout: elk
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "15px"
---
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

    RequestDispatcher --> AuthService
    RequestDispatcher --> ProductService
    RequestDispatcher --> AuctionService
    AuthService --> Database
    ProductService --> Database
    AuctionService --> Database
    AuthService --> UserDao
    ProductService --> UserDao
    ProductService --> ItemDao
    ProductService --> AuctionDao
    AuctionService --> UserDao
    AuctionService --> ItemDao
    AuctionService --> AuctionDao
    AuctionService --> BidDao
    AuctionService --> AutoBidDao
    AuctionService --> AntiSnipingPolicy
    AuctionService --> AuctionEventPublisher
    AuthService ..> Transactions : calls
    ProductService ..> Transactions : calls
    AuctionService ..> Transactions : calls
    Transactions ..> Database : opens connections
    AuctionService ..> Auction : checks bidding time
    BidDao ..> BidTransaction : maps stored bids
```

Các service giữ DAO làm thuộc tính và dùng `Transactions` để truy cập SQLite. `Transactions.write()` dùng `BEGIN IMMEDIATE` để giành quyền ghi trước các câu lệnh đọc trong giao dịch. `AuctionService` dùng `Auction` để kiểm tra thời gian đặt giá. `BidDao` đưa dữ liệu đã ghi qua `BidTransaction` trước khi trả DTO.

## 7. Client: giao diện và socket

```mermaid
---
config:
  theme: neutral
  look: classic
  layout: elk
  themeVariables:
    fontFamily: "Arial, sans-serif"
    fontSize: "15px"
---
classDiagram
    direction LR
    class ClientMain {
      -app : AppController
      +main(args) void$
      +start(stage) void
      +stop() void
    }
    class AppController {
      -host : String
      -port : int
      -socket : SocketClient
      -screen : Screen
      +host() String
      +selectHost(nextHost) void
      +connect() CompletableFuture~Void~
      +request(type, payload) CompletableFuture~ResponseMessage~
      +signedIn(token, user) void
      +show(name) void
      +logout() void
      +close() void
    }
    class SocketClient {
      -socket : Socket
      -pending : ConcurrentHashMap
      -outgoing : ArrayBlockingQueue~String~
      -reader : Thread
      -writer : Thread
      +connect(host, port) void
      +connectAsync(host, port) CompletableFuture~Void~
      +request(type, token, payload) CompletableFuture~ResponseMessage~
      +send(request) CompletableFuture~ResponseMessage~
      +addEventListener(listener) void
      +latestAuction(auctionId) AuctionDto
      +close() void
      -readLoop() void
      -writeLoop() void
    }
    class Screen {
      <<interface>>
      +setApp(app) void
      +leave() void
    }
    class LoginController {
      -app : AppController
      +setApp(app) void
      -login() void
      -register() void
    }
    class RegisterController {
      -app : AppController
      +setApp(app) void
      -register() void
      -back() void
    }
    class AuctionsController {
      -app : AppController
      +setApp(app) void
      -refresh() void
      -detail() void
      -logout() void
    }
    class DetailController {
      -app : AppController
      -auctionId : long
      +setApp(app) void
      +open(id) void
      +leave() void
      -bid() void
      -history() void
      -setAutoBid() void
    }
    class SellerController {
      -app : AppController
      +setApp(app) void
      -createItem() void
      -updateItem() void
      -deleteItem() void
      -createAuction() void
    }
    class AdminController {
      -app : AppController
      +setApp(app) void
      -refresh() void
      -markPaid() void
      -cancel() void
    }
    class ResultController {
      -app : AppController
      +setApp(app) void
      +open(id) void
      -refresh() void
    }

    ClientMain --> AppController
    AppController *-- SocketClient : creates and closes
    AppController --> Screen : current screen
    LoginController ..|> Screen
    RegisterController ..|> Screen
    AuctionsController ..|> Screen
    DetailController ..|> Screen
    SellerController ..|> Screen
    AdminController ..|> Screen
    ResultController ..|> Screen
    AppController <-- LoginController
    AppController <-- RegisterController
    AppController <-- AuctionsController
    AppController <-- DetailController
    AppController <-- SellerController
    AppController <-- AdminController
    AppController <-- ResultController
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
