package travelagency.data;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import travelagency.model.Role;
import travelagency.model.User;

public final class UserStore {

    private final Database database;

    public UserStore(Database database) {
        this.database = database;
    }

    private static User read(ResultSet row) throws SQLException {
        return new User(row.getLong("id"), row.getString("name"), row.getString("username"),
                Role.valueOf(row.getString("role")), row.getBoolean("must_change_password"));
    }

    public List<User> all() {
        return database.query("SELECT * FROM users ORDER BY name COLLATE NOCASE", UserStore::read);
    }

    public Optional<User> find(String username) {
        return database.query("SELECT * FROM users WHERE username = ?", UserStore::read, username)
                .stream().findFirst();
    }

    public Optional<User> find(long id) {
        return database.query("SELECT * FROM users WHERE id = ?", UserStore::read, id).stream().findFirst();
    }

    public Optional<String> passwordHash(long userId) {
        return database.query("SELECT password_hash FROM users WHERE id = ?",
                row -> row.getString(1), userId).stream().findFirst();
    }

    public User add(String name, String username, String passwordHash, Role role, boolean mustChangePassword) {
        long id = database.insert("""
                INSERT INTO users (name, username, password_hash, role, must_change_password)
                VALUES (?, ?, ?, ?, ?)""",
                name, username, passwordHash, role.name(), mustChangePassword);
        return new User(id, name, username, role, mustChangePassword);
    }

    public void setPassword(long userId, String passwordHash, boolean mustChangePassword) {
        database.update("UPDATE users SET password_hash = ?, must_change_password = ? WHERE id = ?",
                passwordHash, mustChangePassword, userId);
    }

    public void setRole(long userId, Role role) {
        database.update("UPDATE users SET role = ? WHERE id = ?", role.name(), userId);
    }

    public void remove(long userId) {
        database.update("DELETE FROM users WHERE id = ?", userId);
    }
}
