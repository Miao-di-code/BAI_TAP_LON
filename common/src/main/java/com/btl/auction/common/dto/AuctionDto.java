package com.btl.auction.common.dto;

import com.btl.auction.common.model.AuctionStatus;

public record AuctionDto(long id, long itemId, long startAtEpochMs, long endAtEpochMs,
                         long currentPriceVnd, Long leaderUserId, AuctionStatus status) {
}//Mang toàn bộ trạng thái hiện tại của một phiên đấu giá

/*DTO (Data Transfer Object) là đối tượng chỉ dùng để đóng gói và vận chuyển dữ liệu giữa các tầng (DAO -> Service)
và đặc biệt là qua mạng (Server đóng gói thành JSON gửi qua Socket -> Client đọc lại). Vì nằm trong common, cả phía
Server lẫn Client đều dùng chung một bộ khuôn dữ liệu khớp nhau hoàn toàn.*/
