package travelagency.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Turns a trip into a list of days, each with what happens on it. */
public final class Schedule {

    /** One day of a trip. */
    public record Day(LocalDate date, List<String> events) {
    }

    private Schedule() {
    }

    /** The days in order. Empty if the trip has no dates. */
    public static List<Day> of(List<Booking.Stop> stops) {
        Map<LocalDate, List<String>> days = new TreeMap<>();
        for (int i = 0; i < stops.size(); i++) {
            Booking.Stop stop = stops.get(i);
            if (stop.arrives() == null) {
                return List.of();
            }
            if (i > 0) {
                addJourney(days, stops.get(i - 1), stop);
            }
            addStay(days, stop);
        }
        return days.entrySet().stream().map(day -> new Day(day.getKey(), List.copyOf(day.getValue()))).toList();
    }

    private static void addJourney(Map<LocalDate, List<String>> days, Booking.Stop from, Booking.Stop to) {
        Booking.BookedFlight flight = to.flight();
        if (flight == null) {
            if (from.country().equals(to.country())) {
                add(days, to.arrives(), "Travel to " + to.name());
            }
            return;
        }
        LocalDateTime departs = flight.departs();
        LocalDateTime lands = flight.lands();
        add(days, departs.toLocalDate(), Dates.time(departs.toLocalTime()) + "  Fly from " + from.country()
                + " with " + flight.code());
        add(days, lands.toLocalDate(), Dates.time(lands.toLocalTime()) + "  Land in " + to.country());
    }

    private static void addStay(Map<LocalDate, List<String>> days, Booking.Stop stop) {
        if (stop.nights() == 0) {
            add(days, stop.arrives(), "Visit " + stop.name());
            return;
        }
        add(days, stop.arrives(), "Arrive at " + stop.name() + ", staying "
                + stop.nights() + (stop.nights() == 1 ? " night" : " nights"));
        for (int night = 1; night < stop.nights(); night++) {
            add(days, stop.arrives().plusDays(night), "At " + stop.name());
        }
        add(days, stop.leaves(), "Leave " + stop.name());
    }

    private static void add(Map<LocalDate, List<String>> days, LocalDate date, String event) {
        days.computeIfAbsent(date, day -> new ArrayList<>()).add(event);
    }
}
