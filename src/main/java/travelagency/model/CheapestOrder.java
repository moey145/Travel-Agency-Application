package travelagency.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the cheapest order in which to visit the stops of a trip.
 *
 * <p>The first stop stays first and, for a round trip, the last stays last. Each stop keeps its
 * number of nights, and every leg uses the cheapest flight that works on the day.
 */
public final class CheapestOrder {

    /** With more stops than this there are too many orders to try. */
    public static final int MAX_STOPS = 10;

    private final Timetable timetable;
    private final PlannedStop end;
    private List<PlannedStop> best;
    private BigDecimal bestCost;

    private CheapestOrder(Timetable timetable, PlannedStop end) {
        this.timetable = timetable;
        this.end = end;
    }

    /** Whether there is anything to reorder, and few enough stops to try every order. */
    public static boolean canImprove(List<PlannedStop> stops) {
        return stops.size() <= MAX_STOPS && stops.size() - (isRoundTrip(stops) ? 2 : 1) >= 2;
    }

    /** Returns the cheapest order that can be booked, or an empty list if none can. */
    public static List<PlannedStop> find(LocalDate start, List<PlannedStop> stops, Timetable timetable) {
        List<PlannedStop> open = new ArrayList<>(stops.stream().map(stop -> stop.withFlight(null)).toList());
        PlannedStop end = isRoundTrip(open) ? open.removeLast() : null;
        PlannedStop first = open.removeFirst();

        CheapestOrder search = new CheapestOrder(timetable, end);
        search.visit(new ArrayList<>(List.of(first)), open, Itinerary.Position.start(first, start), BigDecimal.ZERO);
        return search.best == null ? List.of() : search.best;
    }

    private static boolean isRoundTrip(List<PlannedStop> stops) {
        return stops.size() > 2
                && stops.getFirst().destination().id() == stops.getLast().destination().id();
    }

    /** Tries each open stop next, giving up as soon as the cost reaches the best found so far. */
    private void visit(List<PlannedStop> order, List<PlannedStop> open, Itinerary.Position position,
            BigDecimal cost) {
        if (open.isEmpty()) {
            finish(order, position, cost);
            return;
        }
        for (int i = 0; i < open.size(); i++) {
            PlannedStop next = open.remove(i);
            order.add(next);
            Itinerary.Step step = travelIfCheaper(position, next, cost);
            if (step != null) {
                visit(order, open, step.next(), costAfter(cost, step));
            }
            order.removeLast();
            open.add(i, next);
        }
    }

    private void finish(List<PlannedStop> order, Itinerary.Position position, BigDecimal cost) {
        List<PlannedStop> complete = new ArrayList<>(order);
        BigDecimal total = cost;
        if (end != null) {
            Itinerary.Step step = travelIfCheaper(position, end, cost);
            if (step == null) {
                return;
            }
            complete.add(end);
            total = costAfter(cost, step);
        }
        best = complete;
        bestCost = total;
    }

    private Itinerary.Step travelIfCheaper(Itinerary.Position position, PlannedStop next, BigDecimal cost) {
        if (position.stop().destination().id() == next.destination().id()) {
            return null;
        }
        Itinerary.Step step = Itinerary.travel(position, next, timetable);
        boolean worse = step.leg().isProblem()
                || bestCost != null && costAfter(cost, step).compareTo(bestCost) >= 0;
        return worse ? null : step;
    }

    private static BigDecimal costAfter(BigDecimal cost, Itinerary.Step step) {
        Flight flight = step.leg().flight();
        return flight == null ? cost : cost.add(flight.price());
    }
}
