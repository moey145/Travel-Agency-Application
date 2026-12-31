package travelagency.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A trip worked out day by day: when each stop is reached and left, and how to get to the next.
 *
 * <p>Everything follows from the start date and the stops, so there is exactly one leg between each
 * pair of neighbouring stops and dates can never contradict each other.
 */
public record Itinerary(List<Visit> visits, List<Leg> legs) {

    public static final int MIN_STOPS = 2;

    /** The least time allowed between landing and the next departure. */
    public static final Duration MIN_CONNECTION = Duration.ofHours(2);

    private static final int MAX_WAIT_DAYS = 14;

    /** A stop, and the day it is reached. */
    public record Visit(PlannedStop stop, LocalDate arrives) {

        public Destination destination() {
            return stop.destination();
        }

        public LocalDate leaves() {
            return arrives.plusDays(stop.nights());
        }
    }

    /** Where the traveller is while a trip is being worked out. */
    record Position(PlannedStop stop, LocalDate arrived, LocalDateTime readyToFly) {

        static Position start(PlannedStop first, LocalDate date) {
            return new Position(first, date, date.atStartOfDay());
        }
    }

    record Step(Leg leg, Position next) {
    }

    public Itinerary {
        visits = List.copyOf(visits);
        legs = List.copyOf(legs);
    }

    /** Works out a trip, using the chosen flight for each leg or else the cheapest that works. */
    public static Itinerary plan(LocalDate start, List<PlannedStop> stops, Timetable timetable) {
        List<Visit> visits = new ArrayList<>();
        List<Leg> legs = new ArrayList<>();
        if (!stops.isEmpty()) {
            Position position = Position.start(stops.getFirst(), start);
            visits.add(new Visit(position.stop(), position.arrived()));
            for (PlannedStop next : stops.subList(1, stops.size())) {
                Step step = travel(position, next, timetable);
                position = step.next();
                legs.add(step.leg());
                visits.add(new Visit(next, position.arrived()));
            }
        }
        return new Itinerary(visits, legs);
    }

    /** Travels from the current position to the next stop. */
    static Step travel(Position position, PlannedStop next, Timetable timetable) {
        Destination from = position.stop().destination();
        Destination to = next.destination();
        LocalDate date = position.arrived().plusDays(position.stop().nights());

        if (from.country().equals(to.country())) {
            Leg leg = new Leg(from, to, date, Leg.Kind.OVERLAND, null, List.of(), 0, false);
            return new Step(leg, new Position(next, date, position.readyToFly()));
        }

        List<Flight> options = options(from, to, date, position.readyToFly(), timetable);
        if (options.isEmpty()) {
            Leg leg = new Leg(from, to, date, problem(from, to, date, timetable), null, options,
                    extraNights(from, to, date, position.readyToFly(), timetable), false);
            // Carry on as if the journey took no time, so the rest of the trip can still be shown.
            return new Step(leg, new Position(next, date, position.readyToFly()));
        }

        Flight chosen = options.stream()
                .filter(option -> next.flightId() != null && option.id() == next.flightId())
                .findFirst().orElse(null);
        Flight flight = chosen == null ? options.getFirst() : chosen;
        Leg leg = new Leg(from, to, date, Leg.Kind.FLIGHT, flight, options, 0,
                next.flightId() != null && chosen == null);
        LocalDateTime lands = flight.arrival(date);
        return new Step(leg, new Position(next, lands.toLocalDate(), lands.plus(MIN_CONNECTION)));
    }

    private static List<Flight> options(Destination from, Destination to, LocalDate date, LocalDateTime ready,
            Timetable timetable) {
        return timetable.on(from.country(), to.country(), date).stream()
                .filter(flight -> !flight.departure(date).isBefore(ready))
                .toList();
    }

    private static Leg.Kind problem(Destination from, Destination to, LocalDate date, Timetable timetable) {
        if (!timetable.covers(from.country(), to.country())) {
            return Leg.Kind.NO_FLIGHT;
        }
        return timetable.on(from.country(), to.country(), date).isEmpty() ? Leg.Kind.WRONG_DAY : Leg.Kind.TOO_SOON;
    }

    private static int extraNights(Destination from, Destination to, LocalDate date, LocalDateTime ready,
            Timetable timetable) {
        for (int nights = 1; nights <= MAX_WAIT_DAYS; nights++) {
            if (!options(from, to, date.plusDays(nights), ready, timetable).isEmpty()) {
                return nights;
            }
        }
        return 0;
    }

    public BigDecimal total() {
        return legs.stream()
                .filter(leg -> leg.flight() != null)
                .map(leg -> leg.flight().price())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public long problems() {
        return legs.stream().filter(Leg::isProblem).count();
    }

    public boolean isBookable() {
        return visits.size() >= MIN_STOPS && problems() == 0;
    }

    public List<PlannedStop> stops() {
        return visits.stream().map(Visit::stop).toList();
    }
}
