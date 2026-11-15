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
}
