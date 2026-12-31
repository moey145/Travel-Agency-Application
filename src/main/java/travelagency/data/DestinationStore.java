package travelagency.data;

import java.util.List;
import travelagency.model.Destination;

public final class DestinationStore {

    private final Database database;

    public DestinationStore(Database database) {
        this.database = database;
    }

    public List<Destination> all() {
        return database.query("SELECT id, name, country FROM destinations ORDER BY name",
                row -> new Destination(row.getLong("id"), row.getString("name"), row.getString("country")));
    }

    public Destination add(String name, String country) {
        long id = database.insert("INSERT INTO destinations (name, country) VALUES (?, ?)", name, country);
        return new Destination(id, name, country);
    }

    public void update(Destination destination) {
        database.update("UPDATE destinations SET name = ?, country = ? WHERE id = ?",
                destination.name(), destination.country(), destination.id());
    }

    public void remove(long id) {
        database.update("DELETE FROM destinations WHERE id = ?", id);
    }
}
