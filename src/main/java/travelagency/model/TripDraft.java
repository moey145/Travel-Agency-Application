package travelagency.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The trip being put together in the planner. The same place can be visited more than once, but
 * never twice in a row.
 */
public final class TripDraft {

    private final ObservableList<PlannedStop> stops = FXCollections.observableArrayList();
    private final ObservableList<PlannedStop> readOnlyStops = FXCollections.unmodifiableObservableList(stops);
    private List<HeldFare> heldFares = List.of();

    public ObservableList<PlannedStop> stops() {
        return readOnlyStops;
    }

    /** Fares that can be kept from the booking being changed. */
    public List<HeldFare> heldFares() {
        return heldFares;
    }

    /** Adds a stop to the end. Returns false if it is already the last stop. */
    public boolean add(Destination destination) {
        List<PlannedStop> changed = new ArrayList<>(stops);
        changed.add(new PlannedStop(destination));
        return apply(changed);
    }

    /** Moves a stop. Returns false if that would put the same place twice in a row. */
    public boolean move(int from, int to) {
        List<PlannedStop> changed = new ArrayList<>(stops);
        changed.add(to, changed.remove(from));
        return apply(changed);
    }

    /** Removes a stop. If its neighbours were the same place, they become one stop. */
    public void remove(int index) {
        List<PlannedStop> changed = new ArrayList<>(stops);
        changed.remove(index);
        stops.setAll(withoutRepeats(changed));
    }

    public void setNights(int index, int nights) {
        stops.set(index, stops.get(index).withNights(nights));
    }

    /** Chooses the flight used to reach a stop, or null for the cheapest. */
    public void chooseFlight(int index, Long flightId) {
        stops.set(index, stops.get(index).withFlight(flightId));
    }

    public void replace(List<PlannedStop> changed) {
        stops.setAll(withoutRepeats(changed));
    }

    public void clear() {
        heldFares = List.of();
        stops.clear();
    }

    /** Starts a new trip with the same stops as a booking, at today's prices. */
    public void copy(Booking booking, Collection<Destination> destinations) {
        heldFares = List.of();
        stops.setAll(plannedStops(booking, destinations));
    }

    /**
     * Loads a booking so that it can be changed. Its flights stay selected, at the price that was
     * booked, even if the agency's own flights have changed since.
     */
    public void edit(Booking booking, Collection<Destination> destinations, Collection<Flight> flights) {
        List<PlannedStop> planned = plannedStops(booking, destinations);
        List<HeldFare> held = new ArrayList<>();
        for (int i = 1; i < planned.size(); i++) {
            Booking.BookedFlight booked = booking.stops().get(i).flight();
            if (booked == null || booked.departs() == null) {
                continue;
            }
            Flight flight = asBooked(booked, -i, booking.stops().get(i - 1).country(),
                    booking.stops().get(i).country());
            Flight current = flights.stream()
                    .filter(candidate -> isUnchanged(candidate, booked, flight))
                    .findFirst().orElse(null);
            if (current == null) {
                held.add(new HeldFare(flight, booked.departs().toLocalDate()));
            }
            planned.set(i, planned.get(i).withFlight(current == null ? flight.id() : current.id()));
        }
        heldFares = List.copyOf(held);
        stops.setAll(planned);
    }

    private static List<PlannedStop> plannedStops(Booking booking, Collection<Destination> destinations) {
        List<PlannedStop> planned = new ArrayList<>();
        for (Booking.Stop stop : booking.stops()) {
            // A negative id marks a place that is no longer on the agency's list.
            long missingId = -1 - planned.size();
            Destination destination = destinations.stream()
                    .filter(d -> d.name().equalsIgnoreCase(stop.name()) && d.country().equals(stop.country()))
                    .findFirst().orElse(new Destination(missingId, stop.name(), stop.country()));
            planned.add(new PlannedStop(destination,
                    stop.arrives() == null ? PlannedStop.DEFAULT_NIGHTS : stop.nights(), null));
        }
        return planned;
    }

    private static Flight asBooked(Booking.BookedFlight booked, long id, String from, String to) {
        int space = booked.code().lastIndexOf(' ');
        LocalDateTime departs = booked.departs();
        LocalDateTime lands = booked.lands();
        return new Flight(id, booked.code().substring(0, space),
                Integer.parseInt(booked.code().substring(space + 1)), from, to, booked.price(),
                departs.toLocalTime(), lands.toLocalTime(),
                (int) ChronoUnit.DAYS.between(departs.toLocalDate(), lands.toLocalDate()),
                Set.of(departs.getDayOfWeek()));
    }

    private static boolean isUnchanged(Flight current, Booking.BookedFlight booked, Flight asBooked) {
        LocalDate date = booked.departs().toLocalDate();
        return current.id() == booked.flightId()
                && current.code().equals(booked.code())
                && current.connects(asBooked.from(), asBooked.to())
                && current.price().equals(booked.price())
                && current.runsOn(date)
                && current.departure(date).equals(booked.departs())
                && current.arrival(date).equals(booked.lands());
    }

    /** Picks up edits to the agency's destinations and drops any that have just been removed. */
    public void sync(Collection<Destination> available) {
        Map<Long, Destination> byId = available.stream()
                .collect(Collectors.toMap(Destination::id, Function.identity()));
        List<PlannedStop> changed = withoutRepeats(stops.stream()
                .filter(stop -> stop.destination().id() < 0 || byId.containsKey(stop.destination().id()))
                .map(stop -> stop.withDestination(
                        byId.getOrDefault(stop.destination().id(), stop.destination())))
                .toList());
        if (!changed.equals(stops)) {
            stops.setAll(changed);
        }
    }

    private boolean apply(List<PlannedStop> changed) {
        if (withoutRepeats(changed).size() != changed.size()) {
            return false;
        }
        stops.setAll(changed);
        return true;
    }

    private static List<PlannedStop> withoutRepeats(List<PlannedStop> list) {
        List<PlannedStop> result = new ArrayList<>();
        for (PlannedStop stop : list) {
            if (result.isEmpty() || result.getLast().destination().id() != stop.destination().id()) {
                result.add(stop);
            }
        }
        return result;
    }
}
