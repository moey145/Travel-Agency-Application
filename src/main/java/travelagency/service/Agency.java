package travelagency.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import travelagency.data.BookingStore;
import travelagency.data.Database;
import travelagency.data.DestinationStore;
import travelagency.data.FlightStore;
import travelagency.model.Booking;
import travelagency.model.Countries;
import travelagency.model.Destination;
import travelagency.model.Flight;
import travelagency.model.Itinerary;
import travelagency.model.Leg;
import travelagency.model.Money;
import travelagency.model.User;

/**
 * The agency's destinations, flights and bookings. Every change is checked, saved, and then shown
 * in the observable lists, so all screens stay up to date.
 */
public final class Agency {

    private static final int MAX_NAME_LENGTH = 80;
    private static final int MAX_FLIGHT_NUMBER = 9999;
    private static final BigDecimal MAX_PRICE = new BigDecimal("1000000");

    private final Database database;
    private final DestinationStore destinationStore;
    private final FlightStore flightStore;
    private final BookingStore bookingStore;
    private final SampleData sampleData;

    private final ObservableList<Destination> destinations = FXCollections.observableArrayList();
    private final ObservableList<Flight> flights = FXCollections.observableArrayList();
    private final ObservableList<Booking> bookings = FXCollections.observableArrayList();

    // Kept in fields because these views stop passing on changes once they are garbage collected.
    private final ObservableList<Destination> destinationsView = FXCollections.unmodifiableObservableList(destinations);
    private final ObservableList<Flight> flightsView = FXCollections.unmodifiableObservableList(flights);
    private final ObservableList<Booking> bookingsView = FXCollections.unmodifiableObservableList(bookings);

    public Agency(Database database) {
        this(database, new Random());
    }

    Agency(Database database, RandomGenerator random) {
        this.database = database;
        this.destinationStore = new DestinationStore(database);
        this.flightStore = new FlightStore(database);
        this.bookingStore = new BookingStore(database);
        this.sampleData = new SampleData(random);
        destinations.setAll(destinationStore.all());
        flights.setAll(flightStore.all());
    }

    public ObservableList<Destination> destinations() {
        return destinationsView;
    }

    public ObservableList<Flight> flights() {
        return flightsView;
    }

    /** The bookings of the user last passed to {@link #loadBookings}. */
    public ObservableList<Booking> bookings() {
        return bookingsView;
    }

    // Destinations

    /**
     * Adds a destination. If its country is new, sample flights are added to and from everywhere
     * else. Returns the number of flights added.
     */
    public int addDestination(String name, String country) throws ValidationException {
        Destination checked = checkDestination(0, name, country);
        return saveDestination(checked.country(), () -> destinationStore.add(checked.name(), checked.country()));
    }

    /** Changes a destination. Returns the number of sample flights added, as for a new one. */
    public int updateDestination(long id, String name, String country) throws ValidationException {
        Destination checked = checkDestination(id, name, country);
        return saveDestination(checked.country(), () -> destinationStore.update(checked));
    }

    private int saveDestination(String country, Runnable save) {
        // Only for new countries: otherwise flights the user has deleted would come back.
        boolean newCountry = destinations.stream().noneMatch(other -> other.country().equals(country));
        int[] added = {0};
        database.transaction(() -> {
            save.run();
            if (newCountry) {
                added[0] = sampleData.connect(country, destinationStore.all(), flightStore);
            }
        });
        // Flights first, so a screen reacting to the destination already has its flights.
        flights.setAll(flightStore.all());
        destinations.setAll(destinationStore.all());
        return added[0];
    }

    public void removeDestinations(Collection<Destination> removed) {
        List<Destination> copy = List.copyOf(removed);
        database.transaction(() -> copy.forEach(destination -> destinationStore.remove(destination.id())));
        destinations.setAll(destinationStore.all());
    }

    private Destination checkDestination(long id, String name, String country) throws ValidationException {
        String cleanName = checkText(name, "a name");
        String cleanCountry = checkCountry(country, "a country");
        for (Destination other : destinations) {
            if (other.id() != id && other.name().equalsIgnoreCase(cleanName)
                    && other.country().equals(cleanCountry)) {
                throw new ValidationException(other + " is already on the list.");
            }
        }
        return new Destination(id, cleanName, cleanCountry);
    }

    // Flights

    public void addFlight(String airline, String number, String from, String to, String price)
            throws ValidationException {
        Flight checked = checkFlight(0, airline, number, from, to, price);
        flightStore.add(checked.airline(), checked.number(), checked.from(), checked.to(), checked.price());
        flights.setAll(flightStore.all());
    }

    public void updateFlight(long id, String airline, String number, String from, String to, String price)
            throws ValidationException {
        flightStore.update(checkFlight(id, airline, number, from, to, price));
        flights.setAll(flightStore.all());
    }

    public void removeFlights(Collection<Flight> removed) {
        List<Flight> copy = List.copyOf(removed);
        database.transaction(() -> copy.forEach(flight -> flightStore.remove(flight.id())));
        flights.setAll(flightStore.all());
    }

    private Flight checkFlight(long id, String airline, String number, String from, String to, String price)
            throws ValidationException {
        String cleanAirline = checkText(airline, "an airline");
        int cleanNumber = checkFlightNumber(number);
        String cleanFrom = checkCountry(from, "a departure country");
        String cleanTo = checkCountry(to, "an arrival country");
        if (cleanFrom.equals(cleanTo)) {
            throw new ValidationException("Departure and arrival need to be different countries.");
        }
        BigDecimal cleanPrice = Money.parse(price)
                .filter(amount -> amount.signum() > 0 && amount.compareTo(MAX_PRICE) <= 0)
                .orElseThrow(() -> new ValidationException("Enter a price above zero, such as 1,250 or 89.50."));
        for (Flight other : flights) {
            if (other.id() != id && other.airline().equalsIgnoreCase(cleanAirline)
                    && other.number() == cleanNumber && other.connects(cleanFrom, cleanTo)) {
                throw new ValidationException(other.code() + " already flies this route.");
            }
        }
        return new Flight(id, cleanAirline, cleanNumber, cleanFrom, cleanTo, cleanPrice);
    }

    private static int checkFlightNumber(String text) throws ValidationException {
        String cleaned = text.strip();
        if (cleaned.matches("\\d{1,4}")) {
            int number = Integer.parseInt(cleaned);
            if (number > 0) {
                return number;
            }
        }
        throw new ValidationException("Enter a flight number from 1 to " + MAX_FLIGHT_NUMBER + ".");
    }

    // Bookings

    public void loadBookings(User user) {
        bookings.setAll(bookingStore.forUser(user.id()));
    }

    /** Books a trip. A blank name becomes, for example, "Eiffel Tower to Petra". */
    public void book(User user, String name, Itinerary itinerary) throws ValidationException {
        if (itinerary.stops().size() < Itinerary.MIN_STOPS) {
            throw new ValidationException("Add at least two stops first.");
        }
        if (!itinerary.isBookable()) {
            throw new ValidationException("Some stops have no flight between them yet.");
        }
        List<Booking.Stop> stops = new ArrayList<>();
        Destination first = itinerary.stops().getFirst();
        stops.add(new Booking.Stop(first.name(), first.country(), null, null));
        for (Leg leg : itinerary.legs()) {
            Flight flight = leg.flight();
            stops.add(new Booking.Stop(leg.to().name(), leg.to().country(),
                    flight == null ? null : flight.code(),
                    flight == null ? null : flight.price()));
        }
        String cleanName = name.isBlank() ? defaultName(itinerary) : checkText(name, "a trip name");
        bookingStore.add(user.id(), cleanName, Instant.now(), stops);
        loadBookings(user);
    }

    public static String defaultName(Itinerary itinerary) {
        return itinerary.stops().getFirst().name() + " to " + itinerary.stops().getLast().name();
    }

    public void cancel(User user, Booking booking) {
        bookingStore.remove(booking.id());
        loadBookings(user);
    }

    // Shared checks

    private static String checkText(String text, String what) throws ValidationException {
        String cleaned = text.strip().replaceAll("\\s+", " ");
        if (cleaned.isEmpty()) {
            throw new ValidationException("Enter " + what + ".");
        }
        if (cleaned.length() > MAX_NAME_LENGTH) {
            throw new ValidationException("Keep names to " + MAX_NAME_LENGTH + " characters or fewer.");
        }
        return cleaned;
    }

    private static String checkCountry(String text, String what) throws ValidationException {
        if (text.isBlank()) {
            throw new ValidationException("Enter " + what + ".");
        }
        return Countries.find(text).orElseThrow(() ->
                new ValidationException("\"" + text.strip() + "\" isn't a country we know. Pick one from the list."));
    }
}
