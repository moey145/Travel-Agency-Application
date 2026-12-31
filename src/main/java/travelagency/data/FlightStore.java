package travelagency.data;

import java.math.BigDecimal;
import java.util.List;
import travelagency.model.Flight;

public final class FlightStore {

    private final Database database;

    public FlightStore(Database database) {
        this.database = database;
    }

    public List<Flight> all() {
        return database.query("SELECT * FROM flights ORDER BY origin, destination, price_cents",
                row -> new Flight(
                        row.getLong("id"),
                        row.getString("airline"),
                        row.getInt("number"),
                        row.getString("origin"),
                        row.getString("destination"),
                        fromCents(row.getLong("price_cents"))));
    }

    public Flight add(String airline, int number, String from, String to, BigDecimal price) {
        long id = database.insert(
                "INSERT INTO flights (airline, number, origin, destination, price_cents) VALUES (?, ?, ?, ?, ?)",
                airline, number, from, to, toCents(price));
        return new Flight(id, airline, number, from, to, price);
    }

    public void update(Flight flight) {
        database.update(
                "UPDATE flights SET airline = ?, number = ?, origin = ?, destination = ?, price_cents = ? WHERE id = ?",
                flight.airline(), flight.number(), flight.from(), flight.to(), toCents(flight.price()), flight.id());
    }

    public void remove(long id) {
        database.update("DELETE FROM flights WHERE id = ?", id);
    }

    static long toCents(BigDecimal price) {
        return price.movePointRight(2).longValueExact();
    }

    static BigDecimal fromCents(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }
}
