package com.btl.auction.server.dao;

import com.btl.auction.common.dto.AutoBidDto;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class AutoBidDao {//CHuyên trách toàn bộ thao tác với bảng autoBids
    //1.Tìm 1 cấu hình cụ thể
    public AutoBidDto find(Connection connection, long auctionId, long bidderId) throws SQLException {//connection: tham số kết nối java sang db sqlite
        try (PreparedStatement sql = connection.prepareStatement( //Đưa lệnh sql trong ngoặc vào cái biến sql để sẵn sàng chạy.
                "SELECT * FROM auto_bids WHERE auction_id = ? AND bidder_user_id = ?")) {
            sql.setLong(1, auctionId);
            sql.setLong(2, bidderId);
            try (ResultSet rows = sql.executeQuery()) { //Query: chỉ đọc -> đọc dữ liệu trả về những dòng tm đk rows(đc bọc trong try để đọc xong tự đóng)
                return rows.next() ? map(rows) : null;
                //Kết quả trả về con trỏ đang trỏ đang ở trước dòng đầu,next để con trỏ trỏ vào dòng đầu, nếu có dữ liệu thì gọi map trả về,ko tìm thấy dòng nào trả null
            }
        }
    }

    //2.Lấy toàn bộ AutoBid của phiên
    public List<AutoBidDto> list(Connection connection, long auctionId) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(
                "SELECT * FROM auto_bids WHERE auction_id = ? "
                        + "ORDER BY max_bid_vnd DESC, created_at_ms, id")) {
            sql.setLong(1, auctionId);
            try (ResultSet rows = sql.executeQuery()) {
                List<AutoBidDto> values = new ArrayList<>();
                while (rows.next()) {
                    values.add(map(rows));
                }
                return values;
            }
        }
    }

    //3.Lưu
    public AutoBidDto save(Connection connection, long auctionId, long bidderId, long maxBidVnd, long incrementVnd, long now) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(
                "INSERT INTO auto_bids(auction_id, bidder_user_id, max_bid_vnd, " //CHèn 1 dòng vào mới vào bảng auto_bids với giá trị 5 cột tương ứng
                        + "increment_vnd, created_at_ms) VALUES (?, ?, ?, ?, ?) "
                        + "ON CONFLICT(auction_id, bidder_user_id) DO UPDATE SET "//ON CONFLICT: nếu trùng 2 cái trong ngoặc(Do đã từng cài auto cho AuctionId này)
                        + "max_bid_vnd = excluded.max_bid_vnd, " //DO UPDATE SET: thì ko báo lỗi mà sửa cái dòng cũ luôn
                        + "increment_vnd = excluded.increment_vnd")) {
            sql.setLong(1, auctionId);
            sql.setLong(2, bidderId);
            sql.setLong(3, maxBidVnd);
            sql.setLong(4, incrementVnd);
            sql.setLong(5, now);
            sql.executeUpdate();
            //Lệnh chạy ghi(Nếu chưa có dòng thì lấy 5 số vừa điền để INSERT.
            //TH dính ON CONFLICT ko INSERT đc, thì các dữ liệu sẽ được đẩy sang bảng tạm(excluded) để chạy lệnh DO UPDATE SET
        }
        return find(connection, auctionId, bidderId);//ghi xong thì gọi hàm find để trả kết quả cho nơi gọi
    }

    //4.Hủy AutoBid
    public void delete(Connection connection, long auctionId, long bidderId) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(
                "DELETE FROM auto_bids WHERE auction_id = ? AND bidder_user_id = ?")) {
            sql.setLong(1, auctionId);
            sql.setLong(2, bidderId);
            sql.executeUpdate();
        }
    }

    //5.Hàm chuyển đổi
    private AutoBidDto map(ResultSet row) throws SQLException {//dùng trong lớp này thôi
        return new AutoBidDto(row.getLong("id"), row.getLong("auction_id"),
                row.getLong("bidder_user_id"), row.getLong("max_bid_vnd"),
                row.getLong("increment_vnd"), row.getLong("created_at_ms"));
        //getLong: đọc ô của cột tương ứng nơi con trỏ(ResultSet) đang trỏ->ép sang kiểu Long->đóng tất cả 6 số vào new AutoBidDto trả về 1 đối tượng java
    }
}
