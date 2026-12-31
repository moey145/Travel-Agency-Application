package travelagency.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/**
 * The SQLite database file. Methods are synchronized because sign-in reads it from a background
 * thread.
 */
public final class Database implements AutoCloseable {

    /**
     * The statements that bring a database from each version to the next. The first creates it from
     * nothing. Never change a list that has been released: add another one instead.
     */
    private static final List<List<String>> MIGRATIONS = List.of(List.of(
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
    ), List.of(
        // Everyone could do everything before there were roles, so existing people become admins.
        "ALTER TABLE users ADD COLUMN role TEXT NOT NULL DEFAULT 'ADMIN' CHECK (role IN ('ADMIN', 'STAFF'))",
        "ALTER TABLE users ADD COLUMN must_change_password INTEGER NOT NULL DEFAULT 0",
        """
        CREATE TABLE customers (
            id    INTEGER PRIMARY KEY,
            name  TEXT NOT NULL,
            email TEXT NOT NULL,
            phone TEXT NOT NULL,
            notes TEXT NOT NULL
        )""",
        // Times are minutes after midnight. Days are bits, from 1 for Monday to 64 for Sunday.
        "ALTER TABLE flights ADD COLUMN departs INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE flights ADD COLUMN arrives INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE flights ADD COLUMN days_later INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE flights ADD COLUMN days INTEGER NOT NULL DEFAULT 127",
        // Existing flights get made-up times, since there were none before, and run every day.
        "UPDATE flights SET departs = (6 + id * 7 % 16) * 60 + id * 5 % 12 * 5",
        "UPDATE flights SET arrives = departs + 240 + id * 97 % 180 * 5",
        "UPDATE flights SET days_later = arrives / 1440, arrives = arrives % 1440",
        """
        CREATE TABLE new_bookings (
            id          INTEGER PRIMARY KEY,
            name        TEXT NOT NULL,
            customer_id INTEGER REFERENCES customers (id),
            booked_by   INTEGER REFERENCES users (id) ON DELETE SET NULL,
            booked_at   INTEGER NOT NULL
        )""",
        """
        INSERT INTO new_bookings (id, name, booked_by, booked_at)
        SELECT id, name, user_id, booked_at FROM bookings""",
        "DROP TABLE bookings",
        "ALTER TABLE new_bookings RENAME TO bookings",
        "CREATE INDEX bookings_by_customer ON bookings (customer_id)",
        "ALTER TABLE booking_stops ADD COLUMN nights INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE booking_stops ADD COLUMN arrives_on TEXT",
        "ALTER TABLE booking_stops ADD COLUMN flight_id INTEGER",
        "ALTER TABLE booking_stops ADD COLUMN departs_at TEXT",
        "ALTER TABLE booking_stops ADD COLUMN lands_at TEXT",
        "CREATE TABLE settings (name TEXT PRIMARY KEY, value TEXT NOT NULL)"
    ));

    private static final int VERSION = MIGRATIONS.size();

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
     * Opens the database, creating it if needed. A database from an older version of the app is
     * upgraded, after saving a copy of it next to the original.
     *
     * @param onCreate fills a brand new database; if it fails, nothing is kept
     */
    public static Database open(Path file, Consumer<Database> onCreate) {
        Path path = file.toAbsolutePath();
        try {
            Files.createDirectories(path.getParent());
        } catch (IOException e) {
            throw new DataException("Could not create the folder for " + file, e);
        }
        return open("jdbc:sqlite:" + path, onCreate, version ->
                path.resolveSibling(path.getFileName() + ".version-" + version + ".backup"));
    }

    /** Opens a temporary database that disappears when closed. */
    public static Database inMemory(Consumer<Database> onCreate) {
        return open("jdbc:sqlite::memory:", onCreate, null);
    }

    private static Database open(String url, Consumer<Database> onCreate, IntFunction<Path> backupFor) {
        Connection connection = null;
        try {
            connection = DriverManager.getConnection(url);
            Database database = new Database(connection);
            int version = database.version();
            if (version > VERSION) {
                throw new DataException("This data was saved by a newer version of the app", null);
            }
            if (version > 0 && version < VERSION) {
                database.copyTo(backupFor.apply(version));
            }
            // Rebuilding a table would otherwise delete the rows that refer to it.
            database.update("PRAGMA foreign_keys = OFF");
            if (version < VERSION) {
                database.transaction(() -> database.migrate(version, onCreate));
            }
            database.update("PRAGMA foreign_keys = ON");
            return database;
        } catch (SQLException | RuntimeException e) {
            closeQuietly(connection, e);
            throw e instanceof DataException data ? data : new DataException("Could not open the saved data", e);
        }
    }

    private int version() {
        return query("PRAGMA user_version", row -> row.getInt(1)).getFirst();
    }

    private void migrate(int version, Consumer<Database> onCreate) {
        for (List<String> statements : MIGRATIONS.subList(version, VERSION)) {
            statements.forEach(this::update);
        }
        if (version == 0) {
            onCreate.accept(this);
        }
        if (!query("PRAGMA foreign_key_check", row -> true).isEmpty()) {
            throw new DataException("The saved data could not be upgraded", null);
        }
        update("PRAGMA user_version = " + VERSION);
    }

    /** Saves a complete copy of the database, replacing any file already there. */
    public synchronized void copyTo(Path file) {
        Path target = file.toAbsolutePath();
        Path unfinished = target.resolveSibling(target.getFileName() + ".part");
        try {
            Files.deleteIfExists(unfinished);
            update("VACUUM INTO ?", unfinished.toString());
            Files.move(unfinished, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new DataException("Could not save a copy to " + file, e);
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
