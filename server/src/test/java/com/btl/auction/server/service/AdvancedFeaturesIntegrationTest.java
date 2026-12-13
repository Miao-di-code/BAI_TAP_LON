package com.btl.auction.server.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.btl.auction.common.dto.AuctionDto;
import com.btl.auction.common.model.AuctionStatus;
import com.btl.auction.common.model.ItemCategory;
import com.btl.auction.common.model.UserRole;
import com.btl.auction.common.protocol.ErrorCode;
import com.btl.auction.common.protocol.EventType;
import com.btl.auction.server.db.Database;
import com.btl.auction.server.db.DatabaseInitializer;
import com.btl.auction.server.db.Transactions;
import com.btl.auction.server.event.AuctionEventPublisher;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AdvancedFeaturesIntegrationTest {
    @TempDir Path directory;
    private Database database;
    private MutableClock clock;
    private AuthService auth;
    private ProductService products;
    private AuctionEventPublisher publisher;

    @BeforeEach
    void setup() throws Exception {
        database = DatabaseInitializer.initialize(directory.resolve("auction.db"));
        clock = new MutableClock(1_000_000);
        auth = new AuthService(database, clock);
        products = new ProductService(database);
        publisher = new AuctionEventPublisher();
    }


    private AuctionDto auction(AuctionService service, long seller, long end) {
        long item = products.createItem(seller, ItemCategory.ART, "Art", "Description", 100,
                "Artist").id();
        return service.createAuction(seller, item, clock.millis(), end);
    }

    private long user(String username, UserRole role) {
        return auth.register(username, username, "password123", role).id();
    }

    private AuctionService service(AntiSnipingPolicy policy) {
        return new AuctionService(database, clock, publisher, policy);
    }

    private ErrorCode code(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getCode();
    }

    private static final class MutableClock extends Clock {
        private final AtomicLong now;

        private MutableClock(long initial) {
            now = new AtomicLong(initial);
        }

        void set(long time) {
            now.set(time);
        }

        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now.get()); }
    }

    @Test// Kiểm tra phân quyền, mức trần, độ ưu tiên và tính nhất quán của lịch sử giá khi kết hợp Auto-bid với trả giá tay.
    void autoBidCapsPriorityAuthorizationAndHistoryRemainConsistent() {
        AuctionService service = service(AntiSnipingPolicy.disabled());
        long seller = user("seller_adv", UserRole.SELLER);
        long first = user("bidder_adv_a", UserRole.BIDDER);
        long second = user("bidder_adv_b", UserRole.BIDDER);
        long manual = user("bidder_adv_c", UserRole.BIDDER);
        AuctionDto auction = auction(service, seller, 1_060_000);
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.setAutoBid(seller,
                auction.id(), 200, 10)));
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> service.setAutoBid(first,
                auction.id(), 100, 10)));
        assertEquals(110, service.setAutoBid(first, auction.id(), 200, 10)
                .auction().currentPriceVnd());
        assertEquals(190, service.setAutoBid(second, auction.id(), 180, 5)
                .auction().currentPriceVnd());
        assertEquals(first, service.getAuction(auction.id()).leaderUserId());
        assertNull(service.getAutoBid(manual, auction.id()));
        assertEquals(200, service.placeBid(manual, auction.id(), 195)
                .auction().currentPriceVnd());
        assertEquals(ErrorCode.BID_TOO_LOW, code(() -> service.placeBid(manual,
                auction.id(), 200)));
        assertEquals(201, service.placeBid(manual, auction.id(), 201)
                .auction().currentPriceVnd());
        assertEquals(manual, service.getAuction(auction.id()).leaderUserId());
        assertEquals(List.of(110L, 190L, 195L, 200L, 201L), service.getBids(auction.id())
                .stream().map(bid -> bid.amountVnd()).toList());
        service.removeAutoBid(second, auction.id());
        assertNull(service.getAutoBid(second, auction.id()));
    }
}
