package travelagency.data;

import java.util.Optional;
import travelagency.model.User;

public final class UserStore {

    private final Database database;

    public UserStore(Database database) {
        this.database = database;
    }

    public boolean isEmpty() {
        return database.query("SELECT 1 FROM users LIMIT 1", row -> true).isEmpty();
    }

    public Optional<User> find(String username) {
        return database.query("SELECT id, name, username FROM users WHERE username = ?",
                row -> new User(row.getLong("id"), row.getString("name"), row.getString("username")),
                username).stream().findFirst();
    }

    public Optional<String> passwordHash(long userId) {
        return database.query("SELECT password_hash FROM users WHERE id = ?",
                row -> row.getString(1), userId).stream().findFirst();
    }

    public User add(String name, String username, String passwordHash) {
        long id = database.insert("INSERT INTO users (name, username, password_hash) VALUES (?, ?, ?)",
                name, username, passwordHash);
        return new User(id, name, username);
    }

    public void setPasswordHash(long userId, String passwordHash) {
        database.update("UPDATE users SET password_hash = ? WHERE id = ?", passwordHash, userId);
    }
}
