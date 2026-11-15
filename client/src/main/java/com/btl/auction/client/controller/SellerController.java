package com.btl.auction.client.controller;

import com.btl.auction.client.view.AppController;
import com.btl.auction.client.view.Screen;
import com.btl.auction.client.view.Ui;
import com.btl.auction.common.dto.AuctionDto;
import com.btl.auction.common.dto.ItemDto;
import com.btl.auction.common.model.ItemCategory;
import com.btl.auction.common.protocol.RequestType;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

public final class SellerController implements Screen {
    // Khai báo các thành phần giao diện liên kết từ file FXML
    @FXML private ListView<ItemDto> items;          // Danh sách sản phẩm trong kho cá nhân
    @FXML private ListView<String> ownAuctions;     // Danh sách các phiên đấu giá của mình
    @FXML private ChoiceBox<ItemCategory> category; // Menu thả xuống chọn thể loại hàng
    @FXML private TextField name;                   // Ô nhập tên sản phẩm
    @FXML private TextArea description;             // Ô nhập mô tả sản phẩm
    @FXML private TextField price;                  // Ô nhập giá khởi điểm
    @FXML private TextField detail;                 // Ô nhập chi tiết sản phẩm
    @FXML private TextField start;                  // Ô nhập thời gian bắt đầu đấu giá
    @FXML private TextField end;                    // Ô nhập thời gian kết thúc đấu giá
    @FXML private Label feedback;                   // Dòng chữ báo lỗi / thông báo trạng thái
    private AppController app;                      // Điều phối viên trung tâm

    // Hàm khởi tạo chạy ngay khi vừa mở màn hình người bán
    @Override
    public void setApp(AppController app) {
        this.app = app;
        // Nạp tất cả thể loại vào menu thả xuống và chọn mặc định là ELECTRONICS
        category.getItems().setAll(ItemCategory.values());
        category.setValue(ItemCategory.ELECTRONICS);
        quickTimes(); // Điền sẵn mốc thời gian mẫu

        // Tùy chỉnh cách hiển thị từng dòng sản phẩm trong danh sách kho
        items.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(ItemDto item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : "#" + item.id() + " " + Ui.itemSummary(item)
                        + " · " + Ui.money(item.startingPriceVnd()));
            }
        });

        // Lắng nghe sự kiện khi người dùng click chọn 1 sản phẩm trong danh sách
        items.getSelectionModel().selectedItemProperty().addListener((ignored, old, selected) -> {
            if (selected != null) {
                // Đổ toàn bộ thông tin của sản phẩm được chọn lên các ô nhập liệu
                quickTimes();
                category.setValue(selected.category());
                category.setDisable(true); // Khóa menu thể loại (không cho sửa thể loại hàng đã tạo)
                name.setText(selected.name());
                description.setText(selected.description());
                price.setText(Long.toString(selected.startingPriceVnd()));
                detail.setText(selected.detail());
            } else {
                category.setDisable(false); // Mở khóa lại menu thể loại khi bỏ chọn
            }
        });
        refresh(); // Tải dữ liệu từ Server
    }

    // Tải danh sách sản phẩm thuộc sở hữu của người bán hiện tại
    @FXML
    private void refresh() {
        Ui.receive(app.request(RequestType.GET_MY_ITEMS, new JsonObject()), feedback, payload -> {
            items.getItems().clear();
            for (JsonElement element : payload.getAsJsonArray("items")) {
                items.getItems().add(new Gson().fromJson(element, ItemDto.class));
            }
            loadAuctions(); // Tải xong kho hàng thì tải tiếp danh sách phiên đấu giá
        });
    }

    // Tải tất cả phiên đấu giá trên sàn và lọc ra những phiên của riêng mình
    private void loadAuctions() {
        Ui.receive(app.request(RequestType.GET_AUCTIONS, new JsonObject()), feedback, payload -> {
            // Lưu tạm danh sách sản phẩm của mình vào Map để tra cứu nhanh theo ID
            Map<Long, ItemDto> own = new HashMap<>();
            items.getItems().forEach(item -> own.put(item.id(), item));
            ownAuctions.getItems().clear();

            for (JsonElement element : payload.getAsJsonArray("auctions")) {
                AuctionDto auction = new Gson().fromJson(element, AuctionDto.class);
                ItemDto item = own.get(auction.itemId());
                // Nếu phiên đấu giá này gắn với sản phẩm của mình thì hiển thị lên danh sách
                if (item != null) {
                    ownAuctions.getItems().add("#" + auction.id() + " "
                            + Ui.auctionSummary(auction, item) + " · " + Ui.date(auction.endAtEpochMs()));
                }
            }
        });
    }

    // Kiểm tra tính hợp lệ của dữ liệu nhập trên form và đóng gói thành JSON
    private JsonObject itemPayload() {
        if (name.getText().isBlank() || description.getText().isBlank()
                || detail.getText().isBlank()) {
            throw new IllegalArgumentException("Điền tên, mô tả và chi tiết sản phẩm.");
        }
        long value;
        try {
            value = Long.parseLong(price.getText().trim());
            if (value < 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Giá khởi điểm phải là số nguyên không âm.");
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("category", category.getValue().name());
        payload.addProperty("name", name.getText().trim());
        payload.addProperty("description", description.getText().trim());
        payload.addProperty("startingPriceVnd", value);
        payload.addProperty("detail", detail.getText().trim());
        return payload;
    }

    // Nút Thêm sản phẩm: gửi thông tin sản phẩm mới lên Server lưu vào kho
    @FXML
    private void createItem() {
        try {
            Ui.receive(app.request(RequestType.CREATE_ITEM, itemPayload()), feedback, ignored -> {
                feedback.setText("Đã thêm sản phẩm.");
                refresh();
            });
        } catch (IllegalArgumentException ex) {
            feedback.setText(ex.getMessage());
        }
    }

    // Nút Sửa sản phẩm: cập nhật thông tin mới cho sản phẩm đang chọn
    @FXML
    private void updateItem() {
        ItemDto item = items.getSelectionModel().getSelectedItem();
        if (item == null) {
            feedback.setText("Chọn sản phẩm cần sửa.");
            return;
        }
        try {
            JsonObject payload = itemPayload();
            payload.addProperty("itemId", item.id()); // Kèm theo ID sản phẩm cần sửa
            Ui.receive(app.request(RequestType.UPDATE_ITEM, payload), feedback, ignored -> {
                feedback.setText("Đã sửa sản phẩm.");
                refresh();
            });
        } catch (IllegalArgumentException ex) {
            feedback.setText(ex.getMessage());
        }
    }

    // Nút Xóa sản phẩm: xóa sản phẩm đang chọn khỏi kho
    @FXML
    private void deleteItem() {
        ItemDto item = items.getSelectionModel().getSelectedItem();
        if (item == null) {
            feedback.setText("Chọn sản phẩm cần xóa.");
            return;
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("itemId", item.id());
        Ui.receive(app.request(RequestType.DELETE_ITEM, payload), feedback, ignored -> {
            feedback.setText("Đã xóa sản phẩm.");
            refresh();
        });
    }

    // Nút Tạo phiên: mang sản phẩm đang chọn trong kho đưa lên sàn đấu giá
    @FXML
    private void createAuction() {
        ItemDto item = items.getSelectionModel().getSelectedItem();
        if (item == null) {
            feedback.setText("Chọn sản phẩm để tạo phiên.");
            return;
        }
        try {
            // Đổi chuỗi ngày giờ thành số mili-giây và kiểm tra tính hợp lệ
            long from = Ui.epoch(start.getText());
            long to = Ui.epoch(end.getText());
            if (from < System.currentTimeMillis() || to <= from) {
                feedback.setText("Bắt đầu phải trong tương lai; kết thúc phải sau bắt đầu.");
                return;
            }
            JsonObject payload = new JsonObject();
            payload.addProperty("itemId", item.id());
            payload.addProperty("startAtEpochMs", from);
            payload.addProperty("endAtEpochMs", to);
            Ui.receive(app.request(RequestType.CREATE_AUCTION, payload), feedback, response -> {
                feedback.setText("Đã tạo phiên đấu giá.");
                loadAuctions(); // Cập nhật lại danh sách phiên đấu giá của mình
            });
        } catch (RuntimeException ex) {
            feedback.setText("Nhập thời gian dạng dd/MM/yyyy HH:mm:ss.");
        }
    }

    // Nút Điền nhanh thời gian: tự gợi ý bắt đầu sau 30 giây, kết thúc sau 2.5 phút
    @FXML
    private void quickTimes() {
        long now = System.currentTimeMillis();
        start.setText(Ui.date(now + 30_000));
        end.setText(Ui.date(now + 150_000));
    }

    // Nút Xóa trắng: bỏ chọn sản phẩm và dọn sạch các ô nhập liệu
    @FXML
    private void clear() {
        items.getSelectionModel().clearSelection();
        category.setDisable(false);
        category.setValue(ItemCategory.ELECTRONICS);
        name.clear();
        description.clear();
        price.clear();
        detail.clear();
    }

    // Nút Quay lại: trở về màn hình danh sách đấu giá chung
    @FXML
    private void back() {
        app.show("auctions");
    }
}