package travelagency.data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import travelagency.model.Booking;

public final class BookingStore {

    private final Database database;

    public BookingStore(Database database) {
        this.database = database;
    }

    /** The user's bookings, newest first. */
    public List<Booking> forUser(long userId) {
        return database.query(
                "SELECT id, name, booked_at FROM bookings WHERE user_id = ? ORDER BY booked_at DESC, id DESC",
                row -> new Booking(
                        row.getLong("id"),
                        row.getString("name"),
                        Instant.ofEpochMilli(row.getLong("booked_at")),
                        stops(row.getLong("id"))),
                userId);
    }

    private List<Booking.Stop> stops(long bookingId) {
        return database.query("SELECT * FROM booking_stops WHERE booking_id = ? ORDER BY position",
                row -> {
                    String flight = row.getString("flight");
                    BigDecimal price = flight == null ? null : FlightStore.fromCents(row.getLong("price_cents"));
                    return new Booking.Stop(row.getString("name"), row.getString("country"), flight, price);
                },
                bookingId);
    }

    public void add(long userId, String name, Instant bookedAt, List<Booking.Stop> stops) {
        database.transaction(() -> {
            long id = database.insert("INSERT INTO bookings (user_id, name, booked_at) VALUES (?, ?, ?)",
                    userId, name, bookedAt.toEpochMilli());
            for (int position = 0; position < stops.size(); position++) {
                Booking.Stop stop = stops.get(position);
                database.update("""
                        INSERT INTO booking_stops (booking_id, position, name, country, flight, price_cents)
                        VALUES (?, ?, ?, ?, ?, ?)""",
                        id, position, stop.name(), stop.country(), stop.flight(),
                        stop.price() == null ? null : FlightStore.toCents(stop.price()));
            }
        });
    }

    public void remove(long id) {
        database.update("DELETE FROM bookings WHERE id = ?", id);
    }
}
