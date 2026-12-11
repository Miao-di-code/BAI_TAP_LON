package com.btl.auction.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.btl.auction.common.model.UserRole;
import com.btl.auction.server.db.Database;
import com.btl.auction.server.dao.AuctionDao;
import com.btl.auction.server.db.Transactions;
import com.btl.auction.server.service.AuthService;
import com.btl.auction.server.service.DemoSeeder;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SnapshotMainTest {
    @TempDir
    Path directory;

    @Test
    void exportsAndRestoresWithoutOverwritingEitherDestination() throws Exception {
        Path original = directory.resolve("original.db");
        Path snapshot = directory.resolve("snapshot.json");
        Path restored = directory.resolve("restored.db");
        Clock clock = Clock.systemUTC();
        DemoSeeder.seed(original, clock, "snapshot-pass");

        String[] export = {"export", original.toString(), snapshot.toString()};
        String[] restore = {"restore", snapshot.toString(), restored.toString()};
        SnapshotMain.main(export);
        SnapshotMain.main(restore);
        AuthService target = new AuthService(new Database(restored), clock);
        assertEquals(UserRole.BIDDER, target.login("demo_bidder_a", "snapshot-pass").user().role());
        assertEquals(3L, countAuctionsWithoutLeader(restored));

        var document = JsonParser.parseString(Files.readString(snapshot)).getAsJsonObject();
        var rows = document.getAsJsonArray("auctions");
        assertEquals(3, rows.size());
        rows.forEach(row -> {
            var auction = row.getAsJsonObject();
            assertTrue(auction.get("leader_user_id").isJsonNull());
            auction.remove("leader_user_id");
        });
        Path legacy = directory.resolve("legacy.json");
        Path restoredLegacy = directory.resolve("restored-legacy.db");
        Files.writeString(legacy, document.toString());
        SnapshotMain.main(new String[] {"restore", legacy.toString(), restoredLegacy.toString()});
        assertEquals(3L, countAuctionsWithoutLeader(restoredLegacy));
        assertThrows(IOException.class, () -> SnapshotMain.main(export));
        assertThrows(IOException.class, () -> SnapshotMain.main(restore));
    }

    private static long countAuctionsWithoutLeader(Path database) {
        return Transactions.read(new Database(database), connection ->
                new AuctionDao().list(connection, null).stream()
                        .filter(auction -> auction.leaderUserId() == null).count());
    }

    @Test
    void rejectsInvalidUsageAndDoesNotCreateAMissingDatabase() {
        Path absent = directory.resolve("missing.db");
        Path snapshot = directory.resolve("snapshot.json");
        assertThrows(IllegalArgumentException.class, () -> SnapshotMain.main(new String[0]));
        assertThrows(IllegalArgumentException.class,
                () -> SnapshotMain.main(new String[] {"unknown", absent.toString(), snapshot.toString()}));
        assertThrows(IOException.class,
                () -> SnapshotMain.main(new String[] {"export", absent.toString(), snapshot.toString()}));
        assertFalse(Files.exists(absent));
        assertFalse(Files.exists(snapshot));
    }
}
