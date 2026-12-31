package travelagency.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import travelagency.model.Booking;
import travelagency.model.Flight;
import travelagency.model.Role;
import travelagency.model.User;
import travelagency.service.Accounts;
import travelagency.service.ValidationException;

/** Uses version-1.sqlite, a database made by version 2.0 of the app. */
class UpgradeTest {

    @TempDir
    private Path folder;
    private Path oldFile;

    @BeforeEach
    void copyOldDatabase() throws IOException {
        oldFile = folder.resolve("travel-agency.db");
        try (InputStream input = UpgradeTest.class.getResourceAsStream("/version-1.sqlite")) {
            Files.copy(input, oldFile);
        }
    }

    private static Database open(Path file) {
        return Database.open(file, created -> {
            throw new AssertionError("Should not be treated as new");
        });
    }

    @Test
    void keepsEverythingFromAnOlderVersion() throws ValidationException {
        try (Database database = open(oldFile)) {
            User sam = new Accounts(database).signIn("sam", "correct horse");
            assertEquals(Role.ADMIN, sam.role());
            assertFalse(sam.mustChangePassword());

            assertEquals(8, new DestinationStore(database).all().size());
            List<Flight> flights = new FlightStore(database).all();
            assertEquals(42, flights.size());
            assertTrue(flights.stream().allMatch(flight -> flight.days().size() == 7
                    && flight.daysLater() >= 0 && flight.daysLater() <= 1));

            Booking booking = new BookingStore(database).all(List.of()).getFirst();
            assertEquals("Old trip", booking.name());
            assertEquals("Sam Lee", booking.bookedBy());
            assertEquals("Eiffel Tower → Machu Picchu → Uluru → Sydney Opera House", booking.route());
            assertEquals(new BigDecimal("1369.06"), booking.total());
            assertNull(booking.customer());
            assertNull(booking.starts());
            assertNull(booking.ends());
        }
    }

    @Test
    void savesACopyBeforeUpgradingAndUpgradesOnce() throws IOException {
        byte[] original = Files.readAllBytes(oldFile);
        open(oldFile).close();
        Path copy = folder.resolve("travel-agency.db.version-1.backup");
        assertTrue(Files.exists(copy));
        assertFalse(Arrays.equals(original, Files.readAllBytes(oldFile)));

        Files.delete(copy);
        open(oldFile).close();
        assertFalse(Files.exists(copy));
    }

    @Test
    void anOldBackupCanBeRestored() throws IOException {
        Path current = folder.resolve("current").resolve("travel-agency.db");
        Database.open(current, db -> new UserStore(db).add("Now", "now", "x", Role.ADMIN, false)).close();
        byte[] backup = Files.readAllBytes(oldFile);

        Path kept = Backups.replace(Backups.prepare(oldFile, current), current);

        try (Database restored = open(current); Database before = open(kept)) {
            assertTrue(new UserStore(restored).find("sam").isPresent());
            assertTrue(new UserStore(before).find("now").isPresent());
        }
        assertTrue(Arrays.equals(backup, Files.readAllBytes(oldFile)), "the backup must not change");
        try (var files = Files.list(current.getParent())) {
            assertEquals(2, files.count(), "no temporary files should be left");
        }
    }

    @Test
    void aBackupIsACompleteCopy() {
        Path backup = folder.resolve("backup.db");
        try (Database database = open(oldFile)) {
            database.copyTo(backup);
            // Saving over an earlier backup is fine.
            database.copyTo(backup);
        }
        try (Database copy = open(backup)) {
            assertEquals(42, new FlightStore(copy).all().size());
            assertEquals(1, new BookingStore(copy).all(List.of()).size());
        }
    }

    @Test
    void refusesFilesThatAreNotUsableBackups() throws IOException {
        Path current = folder.resolve("current.db");
        Path text = Files.writeString(folder.resolve("notes.db"), "not a database");
        Path empty = Files.createFile(folder.resolve("empty.db"));
        Path noAdmin = folder.resolve("no-admin.db");
        Database.open(noAdmin, db -> { }).close();
        byte[] damagedBytes = Files.readAllBytes(oldFile);
        Arrays.fill(damagedBytes, 5000, 20000, (byte) 7);
        Path damaged = Files.write(folder.resolve("damaged.db"), damagedBytes);

        for (Path file : List.of(text, empty, noAdmin, damaged, folder.resolve("missing.db"))) {
            assertThrows(DataException.class, () -> Backups.prepare(file, current), file.toString());
            assertFalse(Files.exists(folder.resolve("restoring.db")), file.toString());
        }
    }
}
