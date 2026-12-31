package travelagency.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A booked trip. It keeps its own copy of every stop, flight and price, so later changes to the
 * agency's flights and destinations do not alter it.
 */
public record Booking(long id, String name, Instant bookedAt, List<Stop> stops) {

    public Booking {
        stops = List.copyOf(stops);
    }

    /**
     * One stop, and the flight taken to reach it.
     *
     * @param flight the flight's name, or null for the first stop and for overland travel
     * @param price  the flight's price, or null when there is no flight
     */
    public record Stop(String name, String country, String flight, BigDecimal price) {
    }

    public BigDecimal total() {
        return stops.stream()
                .filter(stop -> stop.price() != null)
                .map(Stop::price)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** The stops in order, for example "Eiffel Tower → Machu Picchu". */
    public String route() {
        return stops.stream().map(Stop::name).collect(Collectors.joining(" → "));
    }
}
