package travelagency.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;
import travelagency.data.Database;
import travelagency.data.DestinationStore;
import travelagency.data.FlightStore;
import travelagency.model.Destination;
import travelagency.model.Flight;

/** Made-up flights and a starting set of destinations, so the app is useful straight away. */
public final class SampleData {

    private static final List<String> AIRLINES = List.of(
            "Air Canada", "American Airlines", "British Airways", "Cathay Pacific", "EgyptAir",
            "Emirates", "Etihad", "Jetstar", "Qantas", "Singapore Airlines", "United Airlines");

    private static final String[][] DESTINATIONS = {
        {"Eiffel Tower", "France"},
        {"Sydney Opera House", "Australia"},
        {"Uluru", "Australia"},
        {"Machu Picchu", "Peru"},
        {"Pyramids of Giza", "Egypt"},
        {"Niagara Falls", "Canada"},
        {"Mount Fuji", "Japan"},
        {"Petra", "Jordan"},
    };

    private final RandomGenerator random;

    public SampleData(RandomGenerator random) {
        this.random = random;
    }

    /** Fills a new database. */
    public void fill(Database database) {
        DestinationStore destinations = new DestinationStore(database);
        FlightStore flights = new FlightStore(database);
        for (String[] destination : DESTINATIONS) {
            destinations.add(destination[0], destination[1]);
            connect(destination[1], destinations.all(), flights);
        }
    }

    /**
     * Adds flights in both directions between a country and every other country the agency covers,
     * skipping routes that already have one. Returns the number added.
     */
    public int connect(String country, Collection<Destination> destinations, FlightStore flights) {
        List<Flight> existing = flights.all();
        Set<String> others = new LinkedHashSet<>();
        destinations.forEach(destination -> others.add(destination.country()));
        others.remove(country);

        int added = 0;
        for (String other : others) {
            added += addIfMissing(country, other, existing, flights);
            added += addIfMissing(other, country, existing, flights);
        }
        return added;
    }

    private int addIfMissing(String from, String to, List<Flight> existing, FlightStore flights) {
        if (existing.stream().anyMatch(flight -> flight.connects(from, to))) {
            return 0;
        }
        // One flight that runs most days, and another that runs less often.
        int firstAirline = random.nextInt(AIRLINES.size());
        int secondAirline = (firstAirline + random.nextInt(1, AIRLINES.size())) % AIRLINES.size();
        flights.add(flight(AIRLINES.get(firstAirline), from, to, random.nextBoolean() ? 7 : 5));
        flights.add(flight(AIRLINES.get(secondAirline), from, to, random.nextInt(2, 5)));
        return 2;
    }

    private Flight flight(String airline, String from, String to, int daysAWeek) {
        BigDecimal price = BigDecimal.valueOf(random.nextLong(80_00, 1_800_00), 2);
        LocalTime departs = LocalTime.of(random.nextInt(6, 23), random.nextInt(12) * 5);
        int landsAfter = departs.toSecondOfDay() / 60 + random.nextInt(4 * 12, 18 * 12) * 5;
        return new Flight(0, airline, random.nextInt(10, 1000), from, to, price, departs,
                LocalTime.of(landsAfter / 60 % 24, landsAfter % 60), landsAfter / (24 * 60), someDays(daysAWeek));
    }

    private Set<DayOfWeek> someDays(int count) {
        Set<DayOfWeek> days = EnumSet.allOf(DayOfWeek.class);
        while (days.size() > count) {
            days.remove(DayOfWeek.of(random.nextInt(1, 8)));
        }
        return days;
    }
}
