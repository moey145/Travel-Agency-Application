package travelagency.data;

import java.util.Optional;

/** Small preferences, such as the colour theme. */
public final class SettingStore {

    private final Database database;

    public SettingStore(Database database) {
        this.database = database;
    }

    public Optional<String> get(String name) {
        return database.query("SELECT value FROM settings WHERE name = ?", row -> row.getString(1), name)
                .stream().findFirst();
    }

    public void set(String name, String value) {
        database.update("INSERT INTO settings (name, value) VALUES (?, ?) "
                + "ON CONFLICT (name) DO UPDATE SET value = excluded.value", name, value);
    }
}
