package com.btl.auction.common.dto;

public record AutoBidDto(long id, long auctionId, long bidderUserId,
                         long maxBidVnd, long incrementVnd, long createdAtEpochMs) {
}//Mang cấu hình đấu giá tự động mà một người mua đã cài đặt cho một phiên.
