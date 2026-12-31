package travelagency.service;

import java.security.SecureRandom;
import java.util.List;
import java.util.Optional;
import travelagency.data.Database;
import travelagency.data.UserStore;
import travelagency.model.Role;
import travelagency.model.User;

/**
 * Sign-in and account management. Hashing is slow on purpose, so call anything that takes or makes
 * a password from a background thread.
 */
public final class Accounts {

    public static final int MIN_PASSWORD_LENGTH = 8;

    /** Leaves out letters and digits that are easily confused, such as l, 1, o and 0. */
    private static final String TEMPORARY_PASSWORD_LETTERS = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final int MAX_NAME_LENGTH = 80;

    /** Someone's new account or password, to be passed on to them. */
    public record TemporaryPassword(User user, String password) {
    }

    private final UserStore users;
    private final PasswordHasher hasher;
    private final SecureRandom random = new SecureRandom();

    public Accounts(Database database) {
        this(database, new PasswordHasher());
    }

    Accounts(Database database, PasswordHasher hasher) {
        this.users = new UserStore(database);
        this.hasher = hasher;
    }

    /** True until the first account has been created. */
    public boolean isFirstRun() {
        return users.all().isEmpty();
    }

    /** Creates the first account, which is an admin. */
    public User createFirst(String name, String username, String password, String repeated)
            throws ValidationException {
        if (!isFirstRun()) {
            throw new ValidationException("There is already an account. Ask an admin to add you.");
        }
        String cleanName = checkName(name);
        String cleanUsername = checkUsername(username);
        checkNewPassword(password, repeated);
        return users.add(cleanName, cleanUsername, hasher.hash(password), Role.ADMIN, false);
    }

    public User signIn(String username, String password) throws ValidationException {
        Optional<User> user = users.find(username.strip());
        String stored = user.flatMap(found -> users.passwordHash(found.id())).orElse(null);
        if (stored == null) {
            // Take as long as a real check, so the delay doesn't reveal which usernames exist.
            hasher.hash(password);
        } else if (hasher.matches(password, stored)) {
            return user.get();
        }
        throw new ValidationException("That username and password don't match. Try again.");
    }

    public User changePassword(User user, String current, String password, String repeated)
            throws ValidationException {
        String stored = users.passwordHash(user.id()).orElseThrow();
        if (!hasher.matches(current, stored)) {
            throw new ValidationException("Your current password isn't right.");
        }
        checkNewPassword(password, repeated);
        if (password.equals(current)) {
            throw new ValidationException("Choose a password you aren't using now.");
        }
        users.setPassword(user.id(), hasher.hash(password), false);
        return users.find(user.id()).orElseThrow();
    }

    // For admins

    public List<User> people() {
        return users.all();
    }

    /** Adds someone, with a temporary password they have to change when they first sign in. */
    public TemporaryPassword add(User admin, String name, String username, Role role) throws ValidationException {
        checkAdmin(admin);
        String cleanName = checkName(name);
        String cleanUsername = checkUsername(username);
        String password = temporaryPassword();
        return new TemporaryPassword(
                users.add(cleanName, cleanUsername, hasher.hash(password), role, true), password);
    }

    /** Replaces a forgotten password with a temporary one. */
    public TemporaryPassword resetPassword(User admin, User person) throws ValidationException {
        checkAdmin(admin);
        checkSomeoneElse(admin, person, "Use \"Change your password\" for your own account.");
        String password = temporaryPassword();
        users.setPassword(person.id(), hasher.hash(password), true);
        return new TemporaryPassword(person, password);
    }

    public void setRole(User admin, User person, Role role) throws ValidationException {
        checkAdmin(admin);
        checkSomeoneElse(admin, person, "You can't change your own role.");
        users.setRole(person.id(), role);
    }

    /** Removes someone. The trips they booked are kept. */
    public void remove(User admin, User person) throws ValidationException {
        checkAdmin(admin);
        checkSomeoneElse(admin, person, "You can't remove your own account.");
        users.remove(person.id());
    }

    private void checkAdmin(User user) throws ValidationException {
        // Asks the database, in case the role has changed since signing in.
        if (!users.find(user.id()).map(User::isAdmin).orElse(false)) {
            throw new ValidationException("Only an admin can do that.");
        }
    }

    /** Since admins can't demote or remove themselves, there is always at least one. */
    private static void checkSomeoneElse(User admin, User person, String message) throws ValidationException {
        if (admin.id() == person.id()) {
            throw new ValidationException(message);
        }
    }

    /** For example "k7mq-w2hd-94tx". */
    private String temporaryPassword() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) {
                password.append('-');
            }
            password.append(TEMPORARY_PASSWORD_LETTERS.charAt(
                    random.nextInt(TEMPORARY_PASSWORD_LETTERS.length())));
        }
        return password.toString();
    }

    private static String checkName(String name) throws ValidationException {
        String cleaned = name.strip();
        if (cleaned.isEmpty() || cleaned.length() > MAX_NAME_LENGTH) {
            throw new ValidationException("Enter a name of up to " + MAX_NAME_LENGTH + " characters.");
        }
        return cleaned;
    }

    private String checkUsername(String username) throws ValidationException {
        String cleaned = username.strip();
        if (!cleaned.matches("[A-Za-z0-9._-]{3,30}")) {
            throw new ValidationException(
                    "Usernames need 3 to 30 letters, numbers, dots, dashes or underscores.");
        }
        if (users.find(cleaned).isPresent()) {
            throw new ValidationException("The username \"" + cleaned + "\" is already taken.");
        }
        return cleaned;
    }

    private static void checkNewPassword(String password, String repeated) throws ValidationException {
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Use a password with at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (!password.equals(repeated)) {
            throw new ValidationException("The two passwords don't match.");
        }
    }
}
