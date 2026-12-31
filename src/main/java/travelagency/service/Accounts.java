package travelagency.service;

import java.util.Optional;
import travelagency.data.Database;
import travelagency.data.UserStore;
import travelagency.model.User;

/**
 * Sign-in and account management. Hashing is slow on purpose, so call {@link #signIn},
 * {@link #create} and {@link #changePassword} from a background thread.
 */
public final class Accounts {

    public static final int MIN_PASSWORD_LENGTH = 8;

    private final UserStore users;
    private final PasswordHasher hasher;

    public Accounts(Database database) {
        this(database, new PasswordHasher());
    }

    Accounts(Database database, PasswordHasher hasher) {
        this.users = new UserStore(database);
        this.hasher = hasher;
    }

    /** True until the first account has been created. */
    public boolean isFirstRun() {
        return users.isEmpty();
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

    public User create(String name, String username, String password, String repeated) throws ValidationException {
        String cleanName = name.strip();
        String cleanUsername = username.strip();
        if (cleanName.isEmpty()) {
            throw new ValidationException("Enter a name.");
        }
        if (!cleanUsername.matches("[A-Za-z0-9._-]{3,30}")) {
            throw new ValidationException(
                    "Usernames need 3 to 30 letters, numbers, dots, dashes or underscores.");
        }
        checkNewPassword(password, repeated);
        if (users.find(cleanUsername).isPresent()) {
            throw new ValidationException("The username \"" + cleanUsername + "\" is already taken.");
        }
        return users.add(cleanName, cleanUsername, hasher.hash(password));
    }

    public void changePassword(User user, String current, String password, String repeated)
            throws ValidationException {
        String stored = users.passwordHash(user.id()).orElseThrow();
        if (!hasher.matches(current, stored)) {
            throw new ValidationException("Your current password isn't right.");
        }
        checkNewPassword(password, repeated);
        users.setPasswordHash(user.id(), hasher.hash(password));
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
