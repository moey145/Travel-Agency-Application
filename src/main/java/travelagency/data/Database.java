package travelagency.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The SQLite database file. Methods are synchronized because sign-in reads it from a background
 * thread.
 */
public final class Database implements AutoCloseable {

    private static final int VERSION = 1;

    private static final String[] SCHEMA = {
        """
        CREATE TABLE users (
            id            INTEGER PRIMARY KEY,
            name          TEXT NOT NULL,
            username      TEXT NOT NULL COLLATE NOCASE UNIQUE,
            password_hash TEXT NOT NULL
        )""",
        """
        CREATE TABLE destinations (
            id      INTEGER PRIMARY KEY,
            name    TEXT NOT NULL COLLATE NOCASE,
            country TEXT NOT NULL,
            UNIQUE (name, country)
        )""",
        """
        CREATE TABLE flights (
            id          INTEGER PRIMARY KEY,
            airline     TEXT NOT NULL COLLATE NOCASE,
            number      INTEGER NOT NULL CHECK (number > 0),
            origin      TEXT NOT NULL,
            destination TEXT NOT NULL,
            price_cents INTEGER NOT NULL CHECK (price_cents > 0),
            UNIQUE (airline, number, origin, destination),
            CHECK (origin <> destination)
        )""",
        """
        CREATE TABLE bookings (
            id        INTEGER PRIMARY KEY,
            user_id   INTEGER NOT NULL REFERENCES users (id) ON DELETE CASCADE,
            name      TEXT NOT NULL,
            booked_at INTEGER NOT NULL
        )""",
        """
        CREATE TABLE booking_stops (
            booking_id  INTEGER NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
            position    INTEGER NOT NULL,
            name        TEXT NOT NULL,
            country     TEXT NOT NULL,
            flight      TEXT,
            price_cents INTEGER,
            PRIMARY KEY (booking_id, position)
        )""",
        "CREATE INDEX bookings_by_user ON bookings (user_id)"
    };

    /** Turns the current row of a result into an object. */
    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    private final Connection connection;

    private Database(Connection connection) {
        this.connection = connection;
    }

    /**
     * Opens the database, creating it if needed.
     *
     * @param onCreate fills a brand new database; if it fails, nothing is kept
     */
    public static Database open(Path file, Consumer<Database> onCreate) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            return open("jdbc:sqlite:" + file.toAbsolutePath(), onCreate);
        } catch (IOException e) {
            throw new DataException("Could not create the folder for " + file, e);
        }
    }

    /** Opens a temporary database that disappears when closed. */
    public static Database inMemory(Consumer<Database> onCreate) {
        return open("jdbc:sqlite::memory:", onCreate);
    }

    private static Database open(String url, Consumer<Database> onCreate) {
        Connection connection = null;
        try {
            connection = DriverManager.getConnection(url);
            Database database = new Database(connection);
            database.update("PRAGMA foreign_keys = ON");
            int version = database.query("PRAGMA user_version", row -> row.getInt(1)).getFirst();
            if (version > VERSION) {
                throw new SQLException("The database was made by a newer version of this app");
            }
            if (version == 0) {
                database.transaction(() -> {
                    for (String statement : SCHEMA) {
                        database.update(statement);
                    }
                    onCreate.accept(database);
                    database.update("PRAGMA user_version = " + VERSION);
                });
            }
            return database;
        } catch (SQLException | RuntimeException e) {
            closeQuietly(connection, e);
            throw e instanceof DataException data ? data : new DataException("Could not open the database", e);
        }
    }

    private static void closeQuietly(Connection connection, Exception cause) {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                cause.addSuppressed(e);
            }
        }
    }

    public synchronized <T> List<T> query(String sql, RowMapper<T> mapper, Object... values) {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            try (ResultSet rows = statement.executeQuery()) {
                List<T> results = new ArrayList<>();
                while (rows.next()) {
                    results.add(mapper.map(rows));
                }
                return results;
            }
        } catch (SQLException e) {
            throw new DataException("Could not read from the database", e);
        }
    }

    /** Runs a statement and returns the number of rows changed. */
    public synchronized int update(String sql, Object... values) {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataException("Could not save to the database", e);
        }
    }

    /** Inserts a row and returns its new id. */
    public synchronized long insert(String sql, Object... values) {
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, values);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new DataException("Could not save to the database", e);
        }
    }

    /** Runs all of the work or, if any of it fails, none of it. */
    public synchronized void transaction(Runnable work) {
        try {
            if (!connection.getAutoCommit()) {
                work.run();
                return;
            }
            connection.setAutoCommit(false);
            try {
                work.run();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataException("Could not save to the database", e);
        }
    }

    private static void bind(PreparedStatement statement, Object... values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new DataException("Could not close the database", e);
        }
    }
}
