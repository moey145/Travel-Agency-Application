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
import travelagency.model.Role;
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

    private User admin() throws ValidationException {
        return accounts.createFirst("Sam Lee", "sam", "correct horse", "correct horse");
    }

    @Test
    void theFirstAccountIsAnAdminAndCanSignIn() throws ValidationException {
        assertTrue(accounts.isFirstRun());
        User user = admin();
        assertEquals(Role.ADMIN, user.role());
        assertFalse(accounts.isFirstRun());
        assertEquals(user, accounts.signIn(" SAM ", "correct horse"));
        assertThrows(ValidationException.class, () -> accounts.signIn("sam", "wrong horse"));
        assertThrows(ValidationException.class, () -> accounts.signIn("nobody", "correct horse"));
        assertThrows(ValidationException.class,
                () -> accounts.createFirst("Eve", "eve", "correct horse", "correct horse"));
    }

    @ParameterizedTest
    @CsvSource({"'', sam, longenough, longenough", "Sam, s, longenough, longenough",
        "Sam, 'a b c', longenough, longenough", "Sam, sam, short, short", "Sam, sam, longenough, different1"})
    void rejectsBadAccounts(String name, String username, String password, String repeated) {
        assertThrows(ValidationException.class, () -> accounts.createFirst(name, username, password, repeated));
        assertTrue(accounts.isFirstRun());
    }

    @Test
    void newPeopleMustReplaceTheirTemporaryPassword() throws ValidationException {
        User admin = admin();
        Accounts.TemporaryPassword added = accounts.add(admin, "Kim", "kim", Role.STAFF);
        User kim = accounts.signIn("kim", added.password());
        assertTrue(kim.mustChangePassword());
        assertEquals(Role.STAFF, kim.role());

        assertThrows(ValidationException.class,
                () -> accounts.changePassword(kim, added.password(), added.password(), added.password()));
        assertFalse(accounts.changePassword(kim, added.password(), "my own words", "my own words")
                .mustChangePassword());
        assertFalse(accounts.signIn("kim", "my own words").mustChangePassword());
        assertThrows(ValidationException.class, () -> accounts.signIn("kim", added.password()));
        assertThrows(ValidationException.class, () -> accounts.add(admin, "Kim", "KIM", Role.STAFF));
    }

    @Test
    void anAdminCanResetAForgottenPassword() throws ValidationException {
        User admin = admin();
        User kim = accounts.add(admin, "Kim", "kim", Role.STAFF).user();
        String reset = accounts.resetPassword(admin, kim).password();
        assertTrue(accounts.signIn("kim", reset).mustChangePassword());
        assertNotEquals(reset, accounts.resetPassword(admin, kim).password());
    }

    @Test
    void staffCannotManagePeople() throws ValidationException {
        User admin = admin();
        User kim = accounts.add(admin, "Kim", "kim", Role.STAFF).user();
        assertThrows(ValidationException.class, () -> accounts.add(kim, "Eve", "eve", Role.ADMIN));
        assertThrows(ValidationException.class, () -> accounts.resetPassword(kim, admin));
        assertThrows(ValidationException.class, () -> accounts.setRole(kim, admin, Role.STAFF));
        assertThrows(ValidationException.class, () -> accounts.remove(kim, admin));
    }

    @Test
    void aDemotedAdminLosesTheirRightsStraightAway() throws ValidationException {
        User admin = admin();
        User kim = accounts.add(admin, "Kim", "kim", Role.ADMIN).user();
        accounts.setRole(admin, kim, Role.STAFF);
        assertThrows(ValidationException.class, () -> accounts.remove(kim, admin));
    }

    @Test
    void thereIsAlwaysAnAdmin() throws ValidationException {
        User admin = admin();
        assertThrows(ValidationException.class, () -> accounts.setRole(admin, admin, Role.STAFF));
        assertThrows(ValidationException.class, () -> accounts.remove(admin, admin));
        assertThrows(ValidationException.class, () -> accounts.resetPassword(admin, admin));
    }

    @Test
    void changesPassword() throws ValidationException {
        User user = admin();
        assertThrows(ValidationException.class,
                () -> accounts.changePassword(user, "not it", "new password", "new password"));
        accounts.changePassword(user, "correct horse", "new password", "new password");
        assertThrows(ValidationException.class, () -> accounts.signIn("sam", "correct horse"));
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
