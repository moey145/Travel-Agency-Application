package travelagency.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static travelagency.model.Trips.DAILY;
import static travelagency.model.Trips.MONDAY;
import static travelagency.model.Trips.flight;
import static travelagency.model.Trips.stop;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CheapestOrderTest {

    private static List<PlannedStop> stops(int count, Random random) {
        List<PlannedStop> stops = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            // Some places share a country.
            stops.add(stop(new Destination(i + 1, "Place " + i, "Country " + i * 3 / 4), random.nextInt(4)));
        }
        return stops;
    }

    private static Timetable timetable(int countries, Random random) {
        List<Flight> flights = new ArrayList<>();
        for (int from = 0; from < countries; from++) {
            for (int to = 0; to < countries; to++) {
                for (int i = 0; from != to && i < 2; i++) {
                    Set<DayOfWeek> days = random.nextBoolean() ? DAILY
                            : Set.of(DayOfWeek.of(random.nextInt(1, 8)));
                    flights.add(flight(flights.size() + 1, "Country " + from, "Country " + to,
                            Integer.toString(random.nextInt(50, 2000)), "10:00", "14:00", random.nextInt(2), days));
                }
            }
        }
        return new Timetable(flights);
    }

    /** The answer found by trying every order in full. */
    private static BigDecimal bruteForce(List<PlannedStop> fixed, List<PlannedStop> open, PlannedStop end,
            Timetable timetable) {
        if (open.isEmpty()) {
            List<PlannedStop> order = new ArrayList<>(fixed);
            if (end != null) {
                order.add(end);
            }
            Itinerary trip = Itinerary.plan(MONDAY, order, timetable);
            return trip.isBookable() ? trip.total() : null;
        }
        BigDecimal best = null;
        for (PlannedStop next : open) {
            List<PlannedStop> order = new ArrayList<>(fixed);
            order.add(next);
            List<PlannedStop> rest = new ArrayList<>(open);
            rest.remove(next);
            BigDecimal cost = bruteForce(order, rest, end, timetable);
            if (cost != null && (best == null || cost.compareTo(best) < 0)) {
                best = cost;
            }
        }
        return best;
    }

    @Test
    void matchesTryingEveryOrder() {
        int solved = 0;
        for (int seed = 0; seed < 60; seed++) {
            Random random = new Random(seed);
            List<PlannedStop> stops = stops(6, random);
            boolean roundTrip = seed % 2 == 0;
            PlannedStop end = roundTrip ? stop(stops.getFirst().destination(), 0) : null;
            Timetable timetable = timetable(5, random);
            BigDecimal expected = bruteForce(stops.subList(0, 1), stops.subList(1, 6), end, timetable);

            List<PlannedStop> all = new ArrayList<>(stops);
            if (roundTrip) {
                all.add(end);
            }
            List<PlannedStop> found = CheapestOrder.find(MONDAY, all, timetable);
            if (expected == null) {
                assertTrue(found.isEmpty(), "seed " + seed);
                continue;
            }
            solved++;
            assertEquals(all.getFirst(), found.getFirst());
            assertEquals(all.size(), found.size());
            assertEquals(Set.copyOf(all), Set.copyOf(found));
            assertEquals(expected, Itinerary.plan(MONDAY, found, timetable).total(), "seed " + seed);
        }
        assertTrue(solved > 20, "too few of the random trips were possible: " + solved);
    }

    @Test
    void theLargestTripIsQuickEnough() {
        Random random = new Random(1);
        List<PlannedStop> stops = stops(CheapestOrder.MAX_STOPS, random);
        Timetable timetable = timetable(CheapestOrder.MAX_STOPS, random);
        Assertions.assertTimeout(Duration.ofSeconds(20), () -> CheapestOrder.find(MONDAY, stops, timetable));
    }

    @Test
    void needsSomethingToReorder() {
        Random random = new Random(1);
        assertFalse(CheapestOrder.canImprove(List.of()));
        assertFalse(CheapestOrder.canImprove(stops(2, random)));
        assertTrue(CheapestOrder.canImprove(stops(3, random)));
        assertFalse(CheapestOrder.canImprove(stops(CheapestOrder.MAX_STOPS + 1, random)));
        List<PlannedStop> thereAndBack = new ArrayList<>(stops(2, random));
        thereAndBack.add(thereAndBack.getFirst());
        assertFalse(CheapestOrder.canImprove(thereAndBack));
    }
}
