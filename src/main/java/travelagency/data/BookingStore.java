package travelagency.data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import travelagency.model.Booking;
import travelagency.model.Customer;

public final class BookingStore {

    private final Database database;

    public BookingStore(Database database) {
        this.database = database;
    }

    /** Every booking, newest first. */
    public List<Booking> all(Collection<Customer> customers) {
        Map<Long, Customer> byId = customers.stream()
                .collect(Collectors.toMap(Customer::id, Function.identity()));
        return database.query("""
                SELECT bookings.id, bookings.name, customer_id, booked_at, users.name AS booked_by_name
                FROM bookings LEFT JOIN users ON users.id = booked_by
                ORDER BY booked_at DESC, bookings.id DESC""",
                row -> new Booking(
                        row.getLong("id"),
                        row.getString("name"),
                        byId.get(row.getLong("customer_id")),
                        row.getString("booked_by_name"),
                        Instant.ofEpochMilli(row.getLong("booked_at")),
                        stops(row.getLong("id"))));
    }

    private List<Booking.Stop> stops(long bookingId) {
        return database.query("SELECT * FROM booking_stops WHERE booking_id = ? ORDER BY position",
                row -> {
                    String code = row.getString("flight");
                    Booking.BookedFlight flight = code == null ? null : new Booking.BookedFlight(
                            row.getLong("flight_id"), code,
                            dateTime(row.getString("departs_at")), dateTime(row.getString("lands_at")),
                            FlightStore.fromCents(row.getLong("price_cents")));
                    String arrives = row.getString("arrives_on");
                    return new Booking.Stop(row.getString("name"), row.getString("country"),
                            row.getInt("nights"), arrives == null ? null : LocalDate.parse(arrives), flight);
                },
                bookingId);
    }

    private static LocalDateTime dateTime(String text) {
        return text == null ? null : LocalDateTime.parse(text);
    }

    /** Saves a new booking and returns its id. */
    public long add(String name, long customerId, long userId, Instant bookedAt, List<Booking.Stop> stops) {
        long[] id = new long[1];
        database.transaction(() -> {
            id[0] = database.insert(
                    "INSERT INTO bookings (name, customer_id, booked_by, booked_at) VALUES (?, ?, ?, ?)",
                    name, customerId, userId, bookedAt.toEpochMilli());
            addStops(id[0], stops);
        });
        return id[0];
    }

    /** Changes a booking, keeping when and by whom it was first booked. */
    public void update(long id, String name, long customerId, List<Booking.Stop> stops) {
        database.transaction(() -> {
            database.update("UPDATE bookings SET name = ?, customer_id = ? WHERE id = ?", name, customerId, id);
            database.update("DELETE FROM booking_stops WHERE booking_id = ?", id);
            addStops(id, stops);
        });
    }

    private void addStops(long bookingId, List<Booking.Stop> stops) {
        for (int position = 0; position < stops.size(); position++) {
            Booking.Stop stop = stops.get(position);
            Booking.BookedFlight flight = stop.flight();
            database.update("""
                    INSERT INTO booking_stops (booking_id, position, name, country, nights, arrives_on,
                        flight, flight_id, departs_at, lands_at, price_cents)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    bookingId, position, stop.name(), stop.country(), stop.nights(), stop.arrives().toString(),
                    flight == null ? null : flight.code(),
                    flight == null ? null : flight.flightId(),
                    flight == null ? null : flight.departs().toString(),
                    flight == null ? null : flight.lands().toString(),
                    flight == null ? null : FlightStore.toCents(flight.price()));
        }
    }

    public void remove(long id) {
        database.update("DELETE FROM bookings WHERE id = ?", id);
    }
}
