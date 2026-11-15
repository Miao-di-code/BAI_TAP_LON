package com.btl.auction.client.controller;

import com.btl.auction.client.view.AppController;
import com.btl.auction.client.view.Screen;
import com.btl.auction.client.view.Ui;
import com.btl.auction.common.dto.AuctionDto;
import com.btl.auction.common.dto.ItemDto;
import com.btl.auction.common.protocol.RequestType;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

public final class AdminController implements Screen {
    // Khai báo các thành phần giao diện liên kết từ file admin.fxml
    @FXML private ListView<AuctionDto> auctions; // Danh sách toàn bộ phiên đấu giá trên hệ thống
    @FXML private ListView<ItemDto> items;       // Danh sách toàn bộ sản phẩm của mọi người bán
    @FXML private Label feedback;                // Nhãn hiển thị thông báo kết quả hoặc lỗi
    private AppController app;                   // Điều phối viên trung tâm

    // Hàm khởi tạo chạy ngay khi vừa mở màn hình quản trị
    @Override
    public void setApp(AppController app) {
        this.app = app;

        // Tùy chỉnh cách hiển thị từng dòng trong danh sách phiên đấu giá
        auctions.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(AuctionDto auction, boolean empty) {
                super.updateItem(auction, empty);
                setText(empty || auction == null ? "" : "Phiên #" + auction.id()
                        + " · Sản phẩm #" + auction.itemId() + " · " + auction.status()
                        + " · " + Ui.money(auction.currentPriceVnd())
                        + " · Kết thúc " + Ui.date(auction.endAtEpochMs()));
            }
        });

        // Tùy chỉnh cách hiển thị từng dòng trong danh sách sản phẩm toàn hệ thống
        items.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(ItemDto item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : "#" + item.id() + " " + Ui.itemSummary(item)
                        + " · Seller #" + item.sellerId());
            }
        });

        refresh(); // Tải dữ liệu ngay khi vào màn hình
    }

    // Gửi 2 yêu cầu song song để tải toàn bộ phiên đấu giá và toàn bộ sản phẩm
    @FXML
    private void refresh() {
        Ui.receive(app.request(RequestType.GET_AUCTIONS, new JsonObject()), feedback, payload -> {
            auctions.getItems().clear();
            for (JsonElement value : payload.getAsJsonArray("auctions")) {
                auctions.getItems().add(new Gson().fromJson(value, AuctionDto.class));
            }
        });
        Ui.receive(app.request(RequestType.LIST_ITEMS, new JsonObject()), feedback, payload -> {
            items.getItems().clear();
            for (JsonElement value : payload.getAsJsonArray("items")) {
                items.getItems().add(new Gson().fromJson(value, ItemDto.class));
            }
        });
    }

    // Nút Xem chi tiết: mở phòng đấu giá của phiên đang chọn
    @FXML
    private void detail() {
        AuctionDto chosen = auctions.getSelectionModel().getSelectedItem();
        if (chosen == null) {
            feedback.setText("Chọn phiên để xem chi tiết.");
        } else {
            app.detail(chosen.id());
        }
    }

    // Nút Đã thanh toán: xác nhận người thắng đã trả tiền cho phiên đang chọn
    @FXML
    private void markPaid() {
        manage(RequestType.MARK_PAID);
    }

    // Nút Hủy phiên: cưỡng chế hủy bỏ phiên đấu giá đang chọn
    @FXML
    private void cancel() {
        manage(RequestType.CANCEL_AUCTION);
    }

    // Hàm dùng chung xử lý gửi lệnh quản trị (MARK_PAID / CANCEL_AUCTION) lên Server
    private void manage(RequestType type) {
        AuctionDto chosen = auctions.getSelectionModel().getSelectedItem();
        if (chosen == null) {
            feedback.setText("Chọn phiên đã kết thúc.");
            return;
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("auctionId", chosen.id()); // Gửi kèm ID phiên cần xử lý
        Ui.receive(app.request(type, payload), feedback, ignored -> {
            feedback.setText("Đã cập nhật trạng thái phiên.");
            refresh(); // Tải lại danh sách để hiển thị trạng thái mới (PAID / CANCELED)
        });
    }

    // Nút Quay lại: trở về màn hình danh sách đấu giá chính
    @FXML
    private void back() {
        app.show("auctions");
    }
}