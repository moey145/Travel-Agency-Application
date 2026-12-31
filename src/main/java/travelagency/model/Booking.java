package travelagency.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A booked trip. It keeps its own copy of every stop, flight and price, so later changes to the
 * agency's flights and destinations do not alter it.
 *
 * <p>Trips booked before version 2.1 have no customer, dates or flight times.
 *
 * @param customer who the trip is for, or null
 * @param bookedBy the name of the person who booked it, or null if their account was removed
 */
public record Booking(long id, String name, Customer customer, String bookedBy, Instant bookedAt,
        List<Stop> stops) {

    public Booking {
        stops = List.copyOf(stops);
    }

    /**
     * One stop.
     *
     * @param arrives the day it is reached, or null if unknown
     * @param flight  the flight taken to reach it, or null for the first stop and overland travel
     */
    public record Stop(String name, String country, int nights, LocalDate arrives, BookedFlight flight) {

        public LocalDate leaves() {
            return arrives == null ? null : arrives.plusDays(nights);
        }
    }

    /**
     * A flight as it was when booked.
     *
     * @param flightId the agency's flight at the time, which may since have changed or gone
     * @param departs  local time, or null if unknown
     * @param lands    local time, or null if unknown
     */
    public record BookedFlight(long flightId, String code, LocalDateTime departs, LocalDateTime lands,
            BigDecimal price) {
    }

    /** Copies what needs to be kept from a planned trip. */
    public static List<Stop> stopsOf(Itinerary itinerary) {
        List<Stop> stops = new ArrayList<>();
        for (int i = 0; i < itinerary.visits().size(); i++) {
            Itinerary.Visit visit = itinerary.visits().get(i);
            Leg leg = i == 0 ? null : itinerary.legs().get(i - 1);
            BookedFlight booked = null;
            if (leg != null && leg.flight() != null) {
                Flight flight = leg.flight();
                booked = new BookedFlight(flight.id(), flight.code(), flight.departure(leg.date()),
                        flight.arrival(leg.date()), flight.price());
            }
            stops.add(new Stop(visit.destination().name(), visit.destination().country(),
                    visit.stop().nights(), visit.arrives(), booked));
        }
        return stops;
    }

    public BigDecimal total() {
        return stops.stream()
                .filter(stop -> stop.flight() != null)
                .map(stop -> stop.flight().price())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** The first day, or null if unknown. */
    public LocalDate starts() {
        return stops.getFirst().arrives();
    }

    /** The last day, or null if unknown. */
    public LocalDate ends() {
        return stops.getLast().leaves();
    }

    /** The stops in order, for example "Eiffel Tower → Machu Picchu". */
    public String route() {
        return stops.stream().map(Stop::name).collect(Collectors.joining(" → "));
    }

    /** A short number to quote, for example "TA-0012". */
    public String reference() {
        return String.format("TA-%04d", id);
    }
}
