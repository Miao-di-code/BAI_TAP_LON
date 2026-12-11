package com.btl.auction.server.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.btl.auction.common.dto.ItemDto;
import com.btl.auction.common.dto.UserDto;
import com.btl.auction.common.model.AuctionStatus;
import com.btl.auction.common.model.ItemCategory;
import com.btl.auction.common.model.UserRole;
import com.btl.auction.common.protocol.ErrorCode;
import com.btl.auction.server.dao.AuctionDao;
import com.btl.auction.server.dao.AutoBidDao;
import com.btl.auction.server.dao.BidDao;
import com.btl.auction.server.dao.ItemDao;
import com.btl.auction.server.dao.UserDao;
import com.btl.auction.server.service.ServiceException;
import com.btl.auction.server.service.SnapshotService;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseInitializerTest {
    @TempDir
    Path tempDir;

    @Test
    void createsSchemaIdempotentlyWithForeignKeysEnabled() throws Exception {
        Path path = tempDir.resolve("auction.db");
        Database database = DatabaseInitializer.initialize(path);
        UserDao userDao = new UserDao();
        UserDto seller = Transactions.write(database, connection ->
                userDao.insert(connection, "seller_init", "Seller", "hash", UserRole.SELLER, 1L));

        Database reopened = DatabaseInitializer.initialize(path);
        try (Connection connection = reopened.openConnection();
             Statement statement = connection.createStatement()) {
            try (ResultSet result = statement.executeQuery("SELECT count(*) FROM sqlite_master "
                    + "WHERE type='table' AND name IN ('users','items','auctions','bids')")) {
                result.next();
                assertEquals(4, result.getInt(1));
            }
            assertNotNull(userDao.findById(connection, seller.id()));
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "INSERT INTO items(seller_id,category,name,description,starting_price_vnd,"
                            + "detail_json) VALUES (999,'ART','A','B',100,'{}')"));
        }
    }

    @Test
    void enforcesUniqueAndCheckConstraints() throws Exception {
        Database database = DatabaseInitializer.initialize(tempDir.resolve("constraints.db"));
        UserDao userDao = new UserDao();
        ItemDao itemDao = new ItemDao();
        AuctionDao auctionDao = new AuctionDao();
        BidDao bidDao = new BidDao();

        long[] ids = Transactions.write(database, connection -> {
            UserDto seller = userDao.insert(connection, "seller_1", "Seller 1", "h1",
                    UserRole.SELLER, 10L);
            UserDto bidder = userDao.insert(connection, "bidder_1", "Bidder 1", "h2",
                    UserRole.BIDDER, 11L);
            ItemDto item = itemDao.insert(connection, seller.id(), ItemCategory.ART, "Vase",
                    "Ceramic", 1_000L, "Artist");
            long auctionId = auctionDao.insert(connection, item.id(), 100L, 200L, 1_000L,
                    AuctionStatus.RUNNING).id();
            return new long[] {seller.id(), bidder.id(), item.id(), auctionId};
        });

        try (Connection connection = database.openConnection();
             Statement statement = connection.createStatement()) {
            assertThrows(SQLException.class, () -> userDao.insert(connection, "seller_1",
                    "Duplicate", "h", UserRole.SELLER, 12L));
            assertThrows(SQLException.class, () -> auctionDao.insert(connection, ids[2],
                    300L, 400L, 1_000L, AuctionStatus.OPEN));
            assertThrows(SQLException.class, () -> itemDao.insert(connection, ids[0],
                    ItemCategory.ART, "Negative", "Desc", -1L, "Artist"));
            assertThrows(SQLException.class, () -> auctionDao.insert(connection, 999L,
                    100L, 200L, 1_000L, AuctionStatus.OPEN));
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "INSERT INTO auctions(item_id,start_at_ms,end_at_ms,current_price_vnd,status)"
                            + " VALUES (" + ids[2] + ", 500, 500, 100, 'OPEN')"));
            assertThrows(SQLException.class, () -> bidDao.insert(connection, ids[3], ids[1],
                    0L, 150L));
            assertThrows(SQLException.class, () -> bidDao.insert(connection, 999L, ids[1],
                    1_500L, 150L));
        }

        Transactions.read(database, connection -> {
            assertEquals(1, itemDao.list(connection, null).size());
            assertTrue(auctionDao.existsForItem(connection, ids[2]));
            assertFalse(auctionDao.existsForItem(connection, 999L));
            return null;
        });
    }

    @Test
    void transactionsWriteRollsBackOnFailureAndLeavesNoPartialData() throws Exception {
        Database database = DatabaseInitializer.initialize(tempDir.resolve("rollback.db"));
        UserDao userDao = new UserDao();
        ItemDao itemDao = new ItemDao();

        ServiceException sqlFailure = assertThrows(ServiceException.class, () ->
                Transactions.write(database, connection -> {
                    UserDto inserted = userDao.insert(connection, "temp_seller", "Temp", "h",
                            UserRole.SELLER, 10L);
                    itemDao.insert(connection, inserted.id() + 999L, ItemCategory.VEHICLE,
                            "Bike", "Road", 500L, "Brand");
                    return null;
                }));
        assertEquals(ErrorCode.INTERNAL_ERROR, sqlFailure.getCode());

        assertThrows(IllegalStateException.class, () ->
                Transactions.write(database, connection -> {
                    userDao.insert(connection, "temp_bidder", "Temp Bidder", "h",
                            UserRole.BIDDER, 20L);
                    throw new IllegalStateException("forced runtime failure");
                }));

        Transactions.read(database, connection -> {
            assertNull(userDao.findByUsername(connection, "temp_seller"));
            assertNull(userDao.findByUsername(connection, "temp_bidder"));
            assertEquals(0, itemDao.list(connection, null).size());
            return null;
        });
    }

    @Test
    void upgradesExistingV1DatabaseWithoutLosingRows() throws Exception {
        Path path = tempDir.resolve("old.db");
        Database old = new Database(path);
        String schema;
        try (InputStream input = getClass().getResourceAsStream("/db/schema.sql")) {
            schema = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Connection connection = old.openConnection();
             Statement statement = connection.createStatement()) {
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) {
                    statement.execute(sql);
                }
            }
            statement.executeUpdate("INSERT INTO users(username,display_name,password_hash,role,"
                    + "created_at_ms) VALUES ('old','Old','hash','BIDDER',1)");
            statement.execute("PRAGMA user_version=1");
        }
        Database upgraded = DatabaseInitializer.initialize(path);
        try (Connection connection = upgraded.openConnection();
             Statement statement = connection.createStatement()) {
            try (ResultSet users = statement.executeQuery("SELECT COUNT(*) FROM users")) {
                users.next();
                assertEquals(1, users.getInt(1));
            }
            try (ResultSet autoBids = statement.executeQuery("SELECT COUNT(*) FROM auto_bids")) {
                autoBids.next();
                assertEquals(0, autoBids.getInt(1));
            }
            try (ResultSet version = statement.executeQuery("PRAGMA user_version")) {
                version.next();
                assertEquals(2, version.getInt(1));
            }
        }
    }

    @Test
    void snapshotV2RoundTripPreservesAutoBids() throws Exception {
        Database database = DatabaseInitializer.initialize(tempDir.resolve("v2-source.db"));
        UserDao userDao = new UserDao();
        ItemDao itemDao = new ItemDao();
        AuctionDao auctionDao = new AuctionDao();
        BidDao bidDao = new BidDao();
        AutoBidDao autoBidDao = new AutoBidDao();

        long auctionId = Transactions.write(database, connection -> {
            UserDto seller = userDao.insert(connection, "seller_v2", "Seller", "h1",
                    UserRole.SELLER, 10L);
            UserDto bidder = userDao.insert(connection, "bidder_v2", "Bidder", "h2",
                    UserRole.BIDDER, 11L);
            ItemDto item = itemDao.insert(connection, seller.id(), ItemCategory.ELECTRONICS,
                    "Phone", "New", 500L, "Brand");
            long createdAuctionId = auctionDao.insert(connection, item.id(), 100L, 200L, 500L,
                    AuctionStatus.RUNNING).id();
            bidDao.insert(connection, createdAuctionId, bidder.id(), 600L, 110L);
            auctionDao.updatePrice(connection, createdAuctionId, 500L, 600L, bidder.id());
            autoBidDao.save(connection, createdAuctionId, bidder.id(), 1_000L, 50L, 120L);
            return createdAuctionId;
        });

        Path snapshotPath = tempDir.resolve("snapshot-v2.json");
        new SnapshotService(database).exportSnapshot(snapshotPath);
        Database restored = SnapshotService.restoreToNewDatabase(snapshotPath,
                tempDir.resolve("v2-restored.db"));
        Transactions.read(restored, connection -> {
            assertEquals(1, bidDao.list(connection, auctionId).size());
            assertEquals(1, autoBidDao.list(connection, auctionId).size());
            assertEquals(1_000L, autoBidDao.list(connection, auctionId).get(0).maxBidVnd());
            return null;
        });
    }
}
