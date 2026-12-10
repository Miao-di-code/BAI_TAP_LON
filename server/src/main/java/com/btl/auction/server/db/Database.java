package com.btl.auction.server.db;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

public final class Database {
    private final Path path;

    public Database(Path path) {
        this.path = Objects.requireNonNull(path, "path").toAbsolutePath().normalize();
    }

    public Path path() {
        return path;
    }

    public Connection openConnection() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (Statement statement = connection.createStatement()) {
            // Bat kiem tra Khoa ngoai: moi khi INSERT/UPDATE bang con, SQLite se tu dong
            // tra nguoc sang bang cha xem ID tham chieu co ton tai that hay khong (neu khong -> bao loi)
            statement.execute("PRAGMA foreign_keys = ON");
            // Neu file DB dang bi luong khac khoa ghi, SQLite se dung cho va thu lai lien tuc
            // trong toi da 5000ms (5s) thay vi bao loi SQLITE_BUSY ngay lap tuc
            statement.execute("PRAGMA busy_timeout = 5000");
        } catch (SQLException ex) {
            connection.close();
            throw ex;
        }
        return connection;
    }
}
