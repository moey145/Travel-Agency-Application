package travelagency.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import travelagency.data.Database;
import travelagency.data.UserStore;
import travelagency.model.Booking;
import travelagency.model.Customer;
import travelagency.model.Destination;
import travelagency.model.Flight;
import travelagency.model.Itinerary;
import travelagency.model.PlannedStop;
import travelagency.model.Role;
import travelagency.model.Timetable;
import travelagency.model.User;

class AgencyTest {

    private static final Set<DayOfWeek> DAILY = EnumSet.allOf(DayOfWeek.class);

    private Database database;
    private Agency agency;
    private User admin;
    private Customer ana;

    @BeforeEach
    void open() throws ValidationException {
        database = Database.inMemory(new SampleData(new Random(1))::fill);
        admin = new UserStore(database).add("Admin", "admin", "unused", Role.ADMIN, false);
        agency = new Agency(database, admin, new Random(2));
        ana = agency.addCustomer("Ana Silva", "ana@example.com", "+61 400 000 000", "");
    }

    @AfterEach
    void close() {
        database.close();
    }

    private static FlightForm flight(String airline, String number, String price, String from, String to) {
        return new FlightForm(airline, number, price, from, to, "09:40", "14:20", 0, DAILY);
    }

    private boolean hasFlight(String from, String to) {
        return agency.flights().stream().anyMatch(flight -> flight.connects(from, to));
    }

    private Destination destination(String name) {
        return agency.destinations().stream().filter(d -> d.name().equals(name)).findFirst().orElseThrow();
    }

    /** Plans a trip through countries joined by daily flights. */
    private Itinerary plan(String... names) throws ValidationException {
        String previous = null;
        for (String name : names) {
            String country = destination(name).country();
            if (previous != null && !previous.equals(country)) {
                try {
                    agency.addFlight(flight("Test Air", "1", "50", previous, country));
                } catch (ValidationException alreadyAdded) {
                    assertTrue(hasFlight(previous, country));
                }
            }
            previous = country;
        }
        return Itinerary.plan(LocalDate.now().plusDays(10),
                List.of(names).stream().map(name -> new PlannedStop(destination(name))).toList(),
                new Timetable(agency.flights()));
    }

    // Destinations and flights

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
        assertEquals(28, agency.addDestination("Colosseum", " italy "));
        assertEquals("Italy", destination("Colosseum").country());
        assertTrue(hasFlight("Italy", "France"));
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
    void flightsKeepTheirSchedule() throws ValidationException {
        agency.addFlight(new FlightForm("Qantas", "7", "1,200.50", "France", "Peru", "2215", "5:05", 1,
                Set.of(DayOfWeek.SUNDAY, DayOfWeek.MONDAY)));
        Flight saved = new Agency(database, admin).flights().stream()
                .filter(f -> f.code().equals("Qantas 7")).findFirst().orElseThrow();
        assertEquals(new BigDecimal("1200.50"), saved.price());
        assertEquals("22:15", saved.departs().toString());
        assertEquals("05:05", saved.arrives().toString());
        assertEquals(1, saved.daysLater());
        assertEquals(Set.of(DayOfWeek.SUNDAY, DayOfWeek.MONDAY), saved.days());
    }

    @ParameterizedTest
    @CsvSource({
        "'', 1, 100, France, Peru",
        "Qantas, 0, 100, France, Peru",
        "Qantas, 12x, 100, France, Peru",
        "Qantas, 99999, 100, France, Peru",
        "Qantas, 1, 100, France, France",
        "Qantas, 1, 100, France, zzz",
        "Qantas, 1, -50, France, Peru",
        "Qantas, 1, 0, France, Peru",
        "Qantas, 1, 1000001, France, Peru",
    })
    void rejectsBadFlights(String airline, String number, String price, String from, String to) {
        assertThrows(ValidationException.class, () -> agency.addFlight(flight(airline, number, price, from, to)));
    }

    @Test
    void rejectsBadSchedules() {
        assertThrows(ValidationException.class, () -> agency.addFlight(
                new FlightForm("Qantas", "7", "100", "France", "Peru", "25:00", "05:00", 0, DAILY)));
        assertThrows(ValidationException.class, () -> agency.addFlight(
                new FlightForm("Qantas", "7", "100", "France", "Peru", "09:00", "", 0, DAILY)));
        assertThrows(ValidationException.class, () -> agency.addFlight(
                new FlightForm("Qantas", "7", "100", "France", "Peru", "09:00", "05:00", 0, Set.of())));
    }

    @Test
    void rejectsTheSameFlightTwice() throws ValidationException {
        agency.addFlight(flight("Qantas", "7", "100", "France", "Peru"));
        assertThrows(ValidationException.class,
                () -> agency.addFlight(flight("QANTAS", "7", "200", "france", "peru")));
    }

    @Test
    void staffCannotChangeFlightsOrDestinations() throws ValidationException {
        Agency asStaff = new Agency(database, new UserStore(database).add("S", "staff", "x", Role.STAFF, false));
        Flight first = agency.flights().getFirst();
        assertThrows(ValidationException.class,
                () -> asStaff.addFlight(flight("Qantas", "7", "100", "France", "Peru")));
        assertThrows(ValidationException.class,
                () -> asStaff.updateFlight(first.id(), flight("Qantas", "7", "100", "France", "Peru")));
        assertThrows(ValidationException.class, () -> asStaff.removeFlights(List.of(first)));
        assertThrows(ValidationException.class, () -> asStaff.addDestination("Louvre", "France"));
        assertThrows(ValidationException.class, () -> asStaff.updateDestination(1, "Louvre", "France"));
        assertThrows(ValidationException.class, () -> asStaff.removeDestinations(asStaff.destinations()));
        asStaff.addCustomer("Bo", "", "", "");
        assertEquals("S", asStaff.book("", ana, plan("Eiffel Tower", "Petra")).bookedBy());
    }

    // Customers

    @ParameterizedTest
    @CsvSource({"'', '', ''", "Bo, not-an-email, ''", "Bo, a@b, ''", "Bo, '', call me", "Bo, '', 12"})
    void rejectsBadCustomers(String name, String email, String phone) {
        assertThrows(ValidationException.class, () -> agency.addCustomer(name, email, phone, ""));
    }

    @Test
    void customersWithTripsCannotBeRemoved() throws ValidationException {
        Booking booking = agency.book("", ana, plan("Eiffel Tower", "Petra"));
        assertEquals(List.of(booking), agency.bookingsFor(ana));
        assertThrows(ValidationException.class, () -> agency.removeCustomers(List.of(ana)));
        agency.cancel(booking);
        agency.removeCustomers(List.of(ana));
        assertTrue(agency.customers().isEmpty());
    }

    @Test
    void bookingsShowTheCustomersLatestDetails() throws ValidationException {
        agency.book("", ana, plan("Eiffel Tower", "Petra"));
        agency.updateCustomer(ana.id(), "Ana Costa", "", "", "Likes window seats");
        assertEquals("Ana Costa", agency.bookings().getFirst().customer().name());
    }

    // Bookings

    @Test
    void bookingsSurviveChangesToTheAgency() throws ValidationException {
        Itinerary itinerary = plan("Eiffel Tower", "Uluru", "Sydney Opera House", "Machu Picchu");
        Booking booked = agency.book(" ", ana, itinerary);
        agency.removeFlights(List.copyOf(agency.flights()));
        agency.removeDestinations(List.copyOf(agency.destinations()));

        Booking reopened = new Agency(database, admin).bookings().getFirst();
        assertEquals(booked, reopened);
        assertEquals("Eiffel Tower to Machu Picchu", reopened.name());
        assertEquals("Eiffel Tower → Uluru → Sydney Opera House → Machu Picchu", reopened.route());
        assertEquals(Booking.stopsOf(itinerary), reopened.stops());
        assertEquals(ana, reopened.customer());
        assertEquals("Admin", reopened.bookedBy());
    }

    @Test
    void aBookingCanBeChanged() throws ValidationException {
        Booking original = agency.book("Holiday", ana, plan("Eiffel Tower", "Petra"));
        Customer bo = agency.addCustomer("Bo", "", "", "");
        Booking changed = agency.updateBooking(original, "Bigger holiday", bo,
                plan("Eiffel Tower", "Petra", "Uluru"));
        assertEquals(1, agency.bookings().size());
        assertEquals(original.id(), changed.id());
        assertEquals(original.bookedAt(), changed.bookedAt());
        assertEquals("Bigger holiday", changed.name());
        assertEquals(bo, changed.customer());
        assertEquals(3, changed.stops().size());
    }

    @Test
    void refusesTripsThatCannotHappen() throws ValidationException {
        Itinerary good = plan("Eiffel Tower", "Petra");
        assertThrows(ValidationException.class, () -> agency.book("", null, good));
        Itinerary noFlights = Itinerary.plan(LocalDate.now().plusDays(1), good.stops(), new Timetable(List.of()));
        assertThrows(ValidationException.class, () -> agency.book("", ana, noFlights));
        Itinerary past = Itinerary.plan(LocalDate.now().minusDays(1), good.stops(),
                new Timetable(agency.flights()));
        assertThrows(ValidationException.class, () -> agency.book("", ana, past));
        assertTrue(agency.bookings().isEmpty());
    }

    @Test
    void tripsAreKeptWhenThePersonWhoBookedThemLeaves() throws ValidationException {
        User staff = new UserStore(database).add("Gone", "gone", "x", Role.STAFF, false);
        new Agency(database, staff).book("", ana, plan("Eiffel Tower", "Petra"));
        new Accounts(database).remove(admin, staff);
        assertNull(new Agency(database, admin).bookings().getFirst().bookedBy());
    }
}
