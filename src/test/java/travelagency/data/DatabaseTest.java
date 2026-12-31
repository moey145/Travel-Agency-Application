package travelagency.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseTest {

    @TempDir
    private Path folder;

    @Test
    void keepsDataAndOnlyFillsANewDatabaseOnce() {
        Path file = folder.resolve("new folder").resolve("test.db");
        try (Database database = Database.open(file, db -> new DestinationStore(db).add("Petra", "Jordan"))) {
            new DestinationStore(database).add("Uluru", "Australia");
        }
        try (Database database = Database.open(file, db -> new DestinationStore(db).add("Again", "Peru"))) {
            assertEquals(2, new DestinationStore(database).all().size());
        }
    }

    @Test
    void aFailedFirstRunCanBeRetried() {
        Path file = folder.resolve("test.db");
        assertThrows(DataException.class, () -> Database.open(file, db -> {
            new DestinationStore(db).add("Petra", "Jordan");
            throw new IllegalStateException("interrupted");
        }));
        try (Database database = Database.open(file, db -> { })) {
            assertEquals(0, new DestinationStore(database).all().size());
        }
    }

    @Test
    void aFailedTransactionChangesNothing() {
        try (Database database = Database.inMemory(db -> { })) {
            DestinationStore destinations = new DestinationStore(database);
            assertThrows(DataException.class, () -> database.transaction(() -> {
                destinations.add("Petra", "Jordan");
                destinations.add("petra", "Jordan");
            }));
            assertEquals(0, destinations.all().size());
        }
    }

    @Test
    void refusesADatabaseFromANewerVersion() {
        Path file = folder.resolve("test.db");
        try (Database database = Database.open(file, db -> { })) {
            database.update("PRAGMA user_version = 99");
        }
        assertThrows(DataException.class, () -> Database.open(file, db -> { }));
    }
}
