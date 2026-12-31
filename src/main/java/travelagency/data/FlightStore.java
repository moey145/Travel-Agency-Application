package travelagency.data;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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
                        fromCents(row.getLong("price_cents")),
                        fromMinutes(row.getInt("departs")),
                        fromMinutes(row.getInt("arrives")),
                        row.getInt("days_later"),
                        fromBits(row.getInt("days"))));
    }

    /** Saves a new flight. Its id is ignored. */
    public void add(Flight flight) {
        database.insert("""
                INSERT INTO flights
                    (airline, number, origin, destination, price_cents, departs, arrives, days_later, days)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                flight.airline(), flight.number(), flight.from(), flight.to(), toCents(flight.price()),
                toMinutes(flight.departs()), toMinutes(flight.arrives()), flight.daysLater(),
                toBits(flight.days()));
    }

    public void update(Flight flight) {
        database.update("""
                UPDATE flights
                SET airline = ?, number = ?, origin = ?, destination = ?, price_cents = ?,
                    departs = ?, arrives = ?, days_later = ?, days = ?
                WHERE id = ?""",
                flight.airline(), flight.number(), flight.from(), flight.to(), toCents(flight.price()),
                toMinutes(flight.departs()), toMinutes(flight.arrives()), flight.daysLater(),
                toBits(flight.days()), flight.id());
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

    private static int toMinutes(LocalTime time) {
        return time.toSecondOfDay() / 60;
    }

    private static LocalTime fromMinutes(int minutes) {
        return LocalTime.of(minutes / 60, minutes % 60);
    }

    private static int toBits(Set<DayOfWeek> days) {
        return days.stream().mapToInt(day -> 1 << day.ordinal()).sum();
    }

    private static Set<DayOfWeek> fromBits(int bits) {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            if ((bits & 1 << day.ordinal()) != 0) {
                days.add(day);
            }
        }
        return days;
    }
}
