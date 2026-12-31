package travelagency.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Looks up flights by route and date. */
public final class Timetable {

    private static final Comparator<Flight> CHEAPEST_FIRST =
            Comparator.comparing(Flight::price).thenComparing(Flight::departs);

    private record Route(String from, String to) {
    }

    private final Map<Route, List<Flight>> flights = new HashMap<>();
    private final List<HeldFare> heldFares;

    public Timetable(Collection<Flight> flights) {
        this(flights, List.of());
    }

    public Timetable(Collection<Flight> flights, Collection<HeldFare> heldFares) {
        for (Flight flight : flights) {
            this.flights.computeIfAbsent(new Route(flight.from(), flight.to()), route -> new ArrayList<>())
                    .add(flight);
        }
        this.heldFares = List.copyOf(heldFares);
    }

    /** The flights leaving on a date, cheapest first. */
    public List<Flight> on(String from, String to, LocalDate date) {
        List<Flight> found = new ArrayList<>();
        for (Flight flight : flights.getOrDefault(new Route(from, to), List.of())) {
            if (flight.runsOn(date)) {
                found.add(flight);
            }
        }
        for (HeldFare held : heldFares) {
            if (held.date().equals(date) && held.flight().connects(from, to)) {
                found.add(held.flight());
            }
        }
        found.sort(CHEAPEST_FIRST);
        return found;
    }

    /** Whether any flight ever flies this route. */
    public boolean covers(String from, String to) {
        return flights.containsKey(new Route(from, to));
    }

    /** Whether this is a fare kept from an existing booking. */
    public boolean isHeld(Flight flight) {
        return heldFares.stream().anyMatch(held -> held.flight().equals(flight));
    }
}
