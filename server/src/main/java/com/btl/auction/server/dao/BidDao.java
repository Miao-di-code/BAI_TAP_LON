package com.btl.auction.server.dao;

import com.btl.auction.common.dto.BidDto;
import com.btl.auction.common.model.BidTransaction;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public final class BidDao {
    public BidDto insert(Connection connection, long auctionId, long bidderId,
                         long amount, long now) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(
                "INSERT INTO bids(auction_id, bidder_user_id, amount_vnd, created_at_ms) "
                        + "VALUES (?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            sql.setLong(1, auctionId);
            sql.setLong(2, bidderId);
            sql.setLong(3, amount);
            sql.setLong(4, now);
            sql.executeUpdate();
            try (ResultSet keys = sql.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Bid insert returned no ID");
                }
                return toDto(new BidTransaction(keys.getLong(1), auctionId, bidderId, amount, now));
            }
        }
    }

    public List<BidDto> list(Connection connection, long auctionId) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(
                "SELECT * FROM bids WHERE auction_id = ? ORDER BY created_at_ms, id")) {
            sql.setLong(1, auctionId);
            try (ResultSet rows = sql.executeQuery()) {
                List<BidDto> bids = new ArrayList<>();
                while (rows.next()) {
                    BidTransaction bid = new BidTransaction(rows.getLong("id"),
                            rows.getLong("auction_id"), rows.getLong("bidder_user_id"),
                            rows.getLong("amount_vnd"), rows.getLong("created_at_ms"));
                    bids.add(toDto(bid));
                }
                return bids;
            }
        }
    }

    private static BidDto toDto(BidTransaction bid) {
        return new BidDto(bid.getId(), bid.getAuctionId(), bid.getBidderUserId(),
                bid.getAmountVnd(), bid.getCreatedAtEpochMs());
    }
}
