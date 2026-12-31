package travelagency.data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import travelagency.model.User;

/** Checks a backup and puts it in place of the current data. */
public final class Backups {

    private static final byte[] SQLITE_HEADER = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT);

    private Backups() {
    }

    /**
     * Copies a backup next to the current data and checks that it works, upgrading it if it is from
     * an older version. Neither the backup nor the current data is changed.
     *
     * @return the checked copy, ready for {@link #replace}
     */
    public static Path prepare(Path backup, Path dataFile) {
        Path copy = dataFile.toAbsolutePath().resolveSibling("restoring.db");
        try {
            if (!isSqlite(backup)) {
                throw new DataException("That file isn't a Travel Agency backup", null);
            }
            Files.copy(backup, copy, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new DataException("Could not read " + backup.getFileName(), e);
        }
        try (Database database = Database.open(copy, created -> {
            throw new DataException("That file isn't a Travel Agency backup", null);
        })) {
            check(database);
        } catch (DataException e) {
            delete(copy);
            throw e;
        } finally {
            // Upgrading an old backup saves a copy first, but the backup itself still exists.
            deleteUpgradeCopies(copy);
        }
        return copy;
    }

    private static void check(Database database) {
        boolean healthy = database.query("PRAGMA integrity_check", row -> row.getString(1))
                .equals(List.of("ok"));
        if (!healthy) {
            throw new DataException("That backup is damaged", null);
        }
        if (new UserStore(database).all().stream().noneMatch(User::isAdmin)) {
            throw new DataException("That backup has no admin, so nobody could manage it", null);
        }
    }

    /**
     * Replaces the current data, which must be closed. The data being replaced is kept beside it.
     *
     * @return where the replaced data was kept
     */
    public static Path replace(Path prepared, Path dataFile) {
        Path current = dataFile.toAbsolutePath();
        Path kept = current.resolveSibling("before-restore-" + TIMESTAMP.format(LocalDateTime.now()) + ".db");
        try {
            Files.copy(current, kept, StandardCopyOption.REPLACE_EXISTING);
            Files.move(prepared, current, StandardCopyOption.REPLACE_EXISTING);
            return kept;
        } catch (IOException e) {
            throw new DataException("Could not replace the current data", e);
        }
    }

    private static boolean isSqlite(Path file) throws IOException {
        try (var input = Files.newInputStream(file)) {
            return Arrays.equals(input.readNBytes(SQLITE_HEADER.length), SQLITE_HEADER);
        }
    }

    private static void deleteUpgradeCopies(Path copy) {
        try (var files = Files.newDirectoryStream(copy.getParent(), copy.getFileName() + ".version-*")) {
            files.forEach(Backups::delete);
        } catch (IOException e) {
            // Only leaves a spare file behind.
        }
    }

    private static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            // Only leaves a spare file behind.
        }
    }
}
