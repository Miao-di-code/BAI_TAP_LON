package com.btl.auction.server;

import com.btl.auction.server.db.Database;
import com.btl.auction.server.service.SnapshotService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SnapshotMain {
    private SnapshotMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException("Usage: export <database> <snapshot.json>"
                    + " or restore <snapshot.json> <new database>");
        }
        Path source = Path.of(args[1]);
        Path destination = Path.of(args[2]);
        switch (args[0]) {
            case "export" -> {
                if (!Files.isRegularFile(source)) {
                    throw new IOException("Database does not exist: " + source);
                }
                new SnapshotService(new Database(source)).exportSnapshot(destination);
                System.out.println("Snapshot written to " + destination);
            }
            case "restore" -> {
                SnapshotService.restoreToNewDatabase(source, destination);
                System.out.println("Database restored to " + destination);
            }
            default -> throw new IllegalArgumentException("Unknown snapshot command: " + args[0]);
        }
    }
}
