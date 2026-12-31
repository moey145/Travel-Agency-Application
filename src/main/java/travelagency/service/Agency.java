package travelagency.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import travelagency.data.BookingStore;
import travelagency.data.CustomerStore;
import travelagency.data.Database;
import travelagency.data.DestinationStore;
import travelagency.data.FlightStore;
import travelagency.model.Booking;
import travelagency.model.Countries;
import travelagency.model.Customer;
import travelagency.model.Dates;
import travelagency.model.Destination;
import travelagency.model.Flight;
import travelagency.model.Itinerary;
import travelagency.model.Money;
import travelagency.model.User;

/**
 * The agency's destinations, flights, customers and bookings, as used by one person. Every change is checked, saved, and then shown
 * in the observable lists, so all screens stay up to date.
 */
public final class Agency {

    private static final int MAX_NAME_LENGTH = 80;
    private static final int MAX_NOTES_LENGTH = 1000;
    private static final int MAX_FLIGHT_NUMBER = 9999;
    private static final BigDecimal MAX_PRICE = new BigDecimal("1000000");

    private final Database database;
    private final User user;
    private final DestinationStore destinationStore;
    private final FlightStore flightStore;
    private final CustomerStore customerStore;
    private final BookingStore bookingStore;
    private final SampleData sampleData;

    private final ObservableList<Destination> destinations = FXCollections.observableArrayList();
    private final ObservableList<Flight> flights = FXCollections.observableArrayList();
    private final ObservableList<Customer> customers = FXCollections.observableArrayList();
    private final ObservableList<Booking> bookings = FXCollections.observableArrayList();

    // Kept in fields because these views stop passing on changes once they are garbage collected.
    private final ObservableList<Destination> destinationsView = FXCollections.unmodifiableObservableList(destinations);
    private final ObservableList<Flight> flightsView = FXCollections.unmodifiableObservableList(flights);
    private final ObservableList<Customer> customersView = FXCollections.unmodifiableObservableList(customers);
    private final ObservableList<Booking> bookingsView = FXCollections.unmodifiableObservableList(bookings);

    public Agency(Database database, User user) {
        this(database, user, new Random());
    }

    Agency(Database database, User user, RandomGenerator random) {
        this.database = database;
        this.user = user;
        this.destinationStore = new DestinationStore(database);
        this.flightStore = new FlightStore(database);
        this.customerStore = new CustomerStore(database);
        this.bookingStore = new BookingStore(database);
        this.sampleData = new SampleData(random);
        destinations.setAll(destinationStore.all());
        flights.setAll(flightStore.all());
        customers.setAll(customerStore.all());
        bookings.setAll(bookingStore.all(customers));
    }

    public ObservableList<Destination> destinations() {
        return destinationsView;
    }

    public ObservableList<Flight> flights() {
        return flightsView;
    }

    public ObservableList<Customer> customers() {
        return customersView;
    }

    /** Every booking, newest first. */
    public ObservableList<Booking> bookings() {
        return bookingsView;
    }

    // Destinations

    /**
     * Adds a destination. If its country is new, sample flights are added to and from everywhere
     * else. Returns the number of flights added.
     */
    public int addDestination(String name, String country) throws ValidationException {
        checkAdmin();
        Destination checked = checkDestination(0, name, country);
        return saveDestination(checked.country(), () -> destinationStore.add(checked.name(), checked.country()));
    }

    /** Changes a destination. Returns the number of sample flights added, as for a new one. */
    public int updateDestination(long id, String name, String country) throws ValidationException {
        checkAdmin();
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

    public void removeDestinations(Collection<Destination> removed) throws ValidationException {
        checkAdmin();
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

    public void addFlight(FlightForm form) throws ValidationException {
        checkAdmin();
        flightStore.add(checkFlight(0, form));
        flights.setAll(flightStore.all());
    }

    public void updateFlight(long id, FlightForm form) throws ValidationException {
        checkAdmin();
        flightStore.update(checkFlight(id, form));
        flights.setAll(flightStore.all());
    }

    public void removeFlights(Collection<Flight> removed) throws ValidationException {
        checkAdmin();
        List<Flight> copy = List.copyOf(removed);
        database.transaction(() -> copy.forEach(flight -> flightStore.remove(flight.id())));
        flights.setAll(flightStore.all());
    }

    private Flight checkFlight(long id, FlightForm form) throws ValidationException {
        String airline = checkText(form.airline(), "an airline");
        int number = checkFlightNumber(form.number());
        BigDecimal price = Money.parse(form.price())
                .filter(amount -> amount.signum() > 0 && amount.compareTo(MAX_PRICE) <= 0)
                .orElseThrow(() -> new ValidationException("Enter a price above zero, such as 1,250 or 89.50."));
        String from = checkCountry(form.from(), "a departure country");
        String to = checkCountry(form.to(), "an arrival country");
        if (from.equals(to)) {
            throw new ValidationException("Departure and arrival need to be different countries.");
        }
        LocalTime departs = checkTime(form.departs(), "departure");
        LocalTime arrives = checkTime(form.arrives(), "arrival");
        if (form.daysLater() < -1 || form.daysLater() > 2) {
            throw new ValidationException("A flight can land from 1 day before to 2 days after it leaves.");
        }
        if (form.days().isEmpty()) {
            throw new ValidationException("Pick at least one day of the week.");
        }
        for (Flight other : flights) {
            if (other.id() != id && other.airline().equalsIgnoreCase(airline)
                    && other.number() == number && other.connects(from, to)) {
                throw new ValidationException(other.code() + " already flies this route.");
            }
        }
        return new Flight(id, airline, number, from, to, price, departs, arrives, form.daysLater(), form.days());
    }

    private static LocalTime checkTime(String text, String what) throws ValidationException {
        return Dates.parseTime(text).orElseThrow(() ->
                new ValidationException("Enter the " + what + " time as 24-hour time, such as 14:30."));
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

    // Customers

    public Customer addCustomer(String name, String email, String phone, String notes) throws ValidationException {
        Customer added = customerStore.add(checkCustomer(0, name, email, phone, notes));
        customers.setAll(customerStore.all());
        return added;
    }

    public void updateCustomer(long id, String name, String email, String phone, String notes)
            throws ValidationException {
        customerStore.update(checkCustomer(id, name, email, phone, notes));
        customers.setAll(customerStore.all());
        // Bookings show their customer's details.
        bookings.setAll(bookingStore.all(customers));
    }

    /** Removes customers. Refused if any of them has a trip. */
    public void removeCustomers(Collection<Customer> removed) throws ValidationException {
        List<Customer> copy = List.copyOf(removed);
        for (Customer customer : copy) {
            if (!bookingsFor(customer).isEmpty()) {
                throw new ValidationException(customer.name() + " has booked trips. Cancel those first.");
            }
        }
        database.transaction(() -> copy.forEach(customer -> customerStore.remove(customer.id())));
        customers.setAll(customerStore.all());
    }

    public List<Booking> bookingsFor(Customer customer) {
        return bookings.stream()
                .filter(booking -> booking.customer() != null && booking.customer().id() == customer.id())
                .toList();
    }

    private static Customer checkCustomer(long id, String name, String email, String phone, String notes)
            throws ValidationException {
        String cleanName = checkText(name, "a name");
        String cleanEmail = email.strip();
        if (!cleanEmail.isEmpty() && !cleanEmail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new ValidationException("That email address doesn't look right.");
        }
        String cleanPhone = phone.strip();
        if (!cleanPhone.isEmpty() && !cleanPhone.matches("[+()\\d][-+(). \\d]{4,29}")) {
            throw new ValidationException("That phone number doesn't look right.");
        }
        String cleanNotes = notes.strip();
        if (cleanNotes.length() > MAX_NOTES_LENGTH) {
            throw new ValidationException("Keep notes to " + MAX_NOTES_LENGTH + " characters or fewer.");
        }
        return new Customer(id, cleanName, cleanEmail, cleanPhone, cleanNotes);
    }

    // Bookings

    /** Books a trip. A blank name becomes, for example, "Eiffel Tower to Petra". */
    public Booking book(String name, Customer customer, Itinerary itinerary) throws ValidationException {
        checkTrip(customer, itinerary);
        if (itinerary.visits().getFirst().arrives().isBefore(LocalDate.now())) {
            throw new ValidationException("The trip can't start in the past.");
        }
        long id = bookingStore.add(tripName(name, itinerary), customer.id(), user.id(), Instant.now(),
                Booking.stopsOf(itinerary));
        return reloadBooking(id);
    }

    public Booking updateBooking(Booking booking, String name, Customer customer, Itinerary itinerary)
            throws ValidationException {
        checkTrip(customer, itinerary);
        bookingStore.update(booking.id(), tripName(name, itinerary), customer.id(), Booking.stopsOf(itinerary));
        return reloadBooking(booking.id());
    }

    private Booking reloadBooking(long id) {
        bookings.setAll(bookingStore.all(customers));
        return bookings.stream().filter(booking -> booking.id() == id).findFirst().orElseThrow();
    }

    private static void checkTrip(Customer customer, Itinerary itinerary) throws ValidationException {
        if (customer == null) {
            throw new ValidationException("Choose who the trip is for.");
        }
        if (itinerary.visits().size() < Itinerary.MIN_STOPS) {
            throw new ValidationException("Add at least two stops first.");
        }
        if (!itinerary.isBookable()) {
            throw new ValidationException("Some stops can't be reached yet.");
        }
    }

    private static String tripName(String name, Itinerary itinerary) throws ValidationException {
        return name.isBlank() ? defaultName(itinerary) : checkText(name, "a trip name");
    }

    public static String defaultName(Itinerary itinerary) {
        return itinerary.visits().getFirst().destination().name() + " to "
                + itinerary.visits().getLast().destination().name();
    }

    public void cancel(Booking booking) {
        bookingStore.remove(booking.id());
        bookings.setAll(bookingStore.all(customers));
    }

    // Shared checks

    private void checkAdmin() throws ValidationException {
        if (!user.isAdmin()) {
            throw new ValidationException("Only an admin can do that.");
        }
    }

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
