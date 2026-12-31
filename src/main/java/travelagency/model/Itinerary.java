package travelagency.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * An ordered list of stops and the legs that join them.
 *
 * <p>Legs are always worked out from the stops, so there is exactly one leg between each pair of
 * neighbouring stops and a flight can never end up beside the wrong one.
 */
public record Itinerary(List<Destination> stops, List<Leg> legs) {

    public static final int MIN_STOPS = 2;

    public Itinerary {
        stops = List.copyOf(stops);
        legs = List.copyOf(legs);
    }

    /** Joins the stops in order, using the cheapest available flight for each leg. */
    public static Itinerary plan(List<Destination> stops, Collection<Flight> flights) {
        List<Leg> legs = new ArrayList<>();
        for (int i = 1; i < stops.size(); i++) {
            Destination from = stops.get(i - 1);
            Destination to = stops.get(i);
            legs.add(new Leg(from, to, cheapest(from, to, flights)));
        }
        return new Itinerary(stops, legs);
    }

    private static Flight cheapest(Destination from, Destination to, Collection<Flight> flights) {
        if (from.country().equals(to.country())) {
            return null;
        }
        return flights.stream()
                .filter(flight -> flight.connects(from.country(), to.country()))
                .min(Comparator.comparing(Flight::price))
                .orElse(null);
    }

    public BigDecimal total() {
        return legs.stream()
                .filter(leg -> leg.flight() != null)
                .map(leg -> leg.flight().price())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public long missingFlights() {
        return legs.stream().filter(leg -> leg.kind() == Leg.Kind.NO_FLIGHT).count();
    }

    public boolean isBookable() {
        return stops.size() >= MIN_STOPS && missingFlights() == 0;
    }
}
