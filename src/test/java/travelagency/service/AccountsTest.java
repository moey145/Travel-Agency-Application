package travelagency.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import travelagency.data.Database;
import travelagency.model.User;

class AccountsTest {

    private final PasswordHasher hasher = new PasswordHasher(1000);
    private Database database;
    private Accounts accounts;

    @BeforeEach
    void open() {
        database = Database.inMemory(db -> { });
        accounts = new Accounts(database, hasher);
    }

    @AfterEach
    void close() {
        database.close();
    }

    @Test
    void createsAnAccountAndSignsIn() throws ValidationException {
        assertTrue(accounts.isFirstRun());
        User user = accounts.create("Sam Lee", "sam", "correct horse", "correct horse");
        assertFalse(accounts.isFirstRun());
        assertEquals(user, accounts.signIn(" SAM ", "correct horse"));
        assertThrows(ValidationException.class, () -> accounts.signIn("sam", "wrong horse"));
        assertThrows(ValidationException.class, () -> accounts.signIn("nobody", "correct horse"));
    }

    @ParameterizedTest
    @CsvSource({"'', sam, longenough, longenough", "Sam, s, longenough, longenough",
        "Sam, 'a b c', longenough, longenough", "Sam, sam, short, short", "Sam, sam, longenough, different1"})
    void rejectsBadAccounts(String name, String username, String password, String repeated) {
        assertThrows(ValidationException.class, () -> accounts.create(name, username, password, repeated));
        assertTrue(accounts.isFirstRun());
    }

    @Test
    void usernamesAreUniqueWhateverTheirCapitals() throws ValidationException {
        accounts.create("Sam", "sam", "longenough", "longenough");
        assertThrows(ValidationException.class, () -> accounts.create("Sam", "SAM", "longenough", "longenough"));
    }

    @Test
    void changesPassword() throws ValidationException {
        User user = accounts.create("Sam", "sam", "old password", "old password");
        assertThrows(ValidationException.class,
                () -> accounts.changePassword(user, "not it", "new password", "new password"));
        accounts.changePassword(user, "old password", "new password", "new password");
        assertThrows(ValidationException.class, () -> accounts.signIn("sam", "old password"));
        assertEquals(user, accounts.signIn("sam", "new password"));
    }

    @Test
    void hashesAreSaltedAndNeverContainThePassword() {
        String hash = hasher.hash("secret password");
        assertNotEquals(hash, hasher.hash("secret password"));
        assertFalse(hash.contains("secret"));
        assertTrue(new PasswordHasher(5000).matches("secret password", hash));
        assertFalse(hasher.matches("secret password", "secret password"));
    }
}
