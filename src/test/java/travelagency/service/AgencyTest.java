package travelagency.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import travelagency.data.Database;
import travelagency.data.UserStore;
import travelagency.model.Booking;
import travelagency.model.Destination;
import travelagency.model.Flight;
import travelagency.model.Itinerary;
import travelagency.model.User;

class AgencyTest {

    private Database database;
    private Agency agency;
    private User user;

    @BeforeEach
    void open() {
        database = Database.inMemory(new SampleData(new Random(1))::fill);
        agency = new Agency(database, new Random(2));
        user = new UserStore(database).add("Test", "test", "unused");
    }

    @AfterEach
    void close() {
        database.close();
    }

    private boolean hasFlight(String from, String to) {
        return agency.flights().stream().anyMatch(flight -> flight.connects(from, to));
    }

    private Destination destination(String name) {
        return agency.destinations().stream().filter(d -> d.name().equals(name)).findFirst().orElseThrow();
    }

    private Itinerary plan(String... names) {
        return Itinerary.plan(List.of(names).stream().map(this::destination).toList(), agency.flights());
    }

    @Test
    void sampleFlightsConnectEveryCountryButNeverItself() {
        List<String> countries = agency.destinations().stream().map(Destination::country).distinct().toList();
        for (String from : countries) {
            for (String to : countries) {
                assertEquals(!from.equals(to), hasFlight(from, to), from + " to " + to);
            }
        }
    }

    @Test
    void aNewCountryGetsFlights() throws ValidationException {
        assertEquals(14, agency.addDestination("Colosseum", " italy "));
        assertEquals("Italy", destination("Colosseum").country());
        assertTrue(plan("Colosseum", "Eiffel Tower", "Machu Picchu").isBookable());
    }

    @Test
    void deletedFlightsDoNotComeBackWithASecondDestination() throws ValidationException {
        agency.removeFlights(agency.flights().stream().filter(f -> f.connects("France", "Peru")).toList());
        assertEquals(0, agency.addDestination("Louvre", "France"));
        assertFalse(hasFlight("France", "Peru"));
    }

    @ParameterizedTest
    @CsvSource({"' eiffel  tower ', FRANCE", "'', France", "Somewhere, zzz", "Somewhere, ''"})
    void rejectsBadDestinations(String name, String country) {
        assertThrows(ValidationException.class, () -> agency.addDestination(name, country));
    }

    @Test
    void destinationsCanBeRenamedEvenOnlyInCapitals() throws ValidationException {
        agency.updateDestination(destination("Uluru").id(), "ULURU", "Australia");
        assertEquals("ULURU", destination("ULURU").name());
    }

    @Test
    void acceptsFlightsOverAThousandDollars() throws ValidationException {
        agency.addFlight("Qantas", "7", "France", "Peru", "1,200.50");
        assertTrue(agency.flights().stream().anyMatch(f -> f.price().equals(new BigDecimal("1200.50"))));
    }

    @ParameterizedTest
    @CsvSource({
        "'', 1, France, Peru, 100",
        "Qantas, 0, France, Peru, 100",
        "Qantas, 12x, France, Peru, 100",
        "Qantas, 99999, France, Peru, 100",
        "Qantas, 1, France, France, 100",
        "Qantas, 1, France, zzz, 100",
        "Qantas, 1, France, Peru, -50",
        "Qantas, 1, France, Peru, 0",
        "Qantas, 1, France, Peru, 1000001",
    })
    void rejectsBadFlights(String airline, String number, String from, String to, String price) {
        int before = agency.flights().size();
        assertThrows(ValidationException.class, () -> agency.addFlight(airline, number, from, to, price));
        assertEquals(before, agency.flights().size());
    }

    @Test
    void rejectsTheSameFlightTwice() throws ValidationException {
        agency.addFlight("Qantas", "7", "France", "Peru", "100");
        assertThrows(ValidationException.class, () -> agency.addFlight("QANTAS", "7", "france", "peru", "200"));
    }

    @Test
    void bookingsKeepTheirPricesWhenFlightsChange() throws ValidationException {
        Itinerary itinerary = plan("Eiffel Tower", "Uluru", "Sydney Opera House", "Machu Picchu");
        agency.book(user, " ", itinerary);
        agency.removeFlights(List.copyOf(agency.flights()));
        agency.removeDestinations(List.copyOf(agency.destinations()));

        Agency reopened = new Agency(database);
        reopened.loadBookings(user);
        Booking booking = reopened.bookings().getFirst();
        assertEquals("Eiffel Tower to Machu Picchu", booking.name());
        assertEquals("Eiffel Tower → Uluru → Sydney Opera House → Machu Picchu", booking.route());
        assertEquals(itinerary.total(), booking.total());
    }

    @Test
    void cannotBookATripWithAMissingFlight() {
        List<Flight> all = List.copyOf(agency.flights());
        agency.removeFlights(all);
        assertThrows(ValidationException.class, () -> agency.book(user, "", plan("Eiffel Tower", "Uluru")));
        assertTrue(agency.bookings().isEmpty());
    }

    @Test
    void cancelledTripsAreGone() throws ValidationException {
        agency.book(user, "Holiday", plan("Eiffel Tower", "Petra"));
        agency.cancel(user, agency.bookings().getFirst());
        assertTrue(agency.bookings().isEmpty());
    }

    @Test
    void peopleOnlySeeTheirOwnTrips() throws ValidationException {
        agency.book(user, "Holiday", plan("Eiffel Tower", "Petra"));
        agency.loadBookings(new UserStore(database).add("Other", "other", "unused"));
        assertTrue(agency.bookings().isEmpty());
    }
}
