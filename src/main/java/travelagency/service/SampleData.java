package travelagency.service;

import java.math.BigDecimal;
import java.util.Collection;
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
        String airline = AIRLINES.get(random.nextInt(AIRLINES.size()));
        BigDecimal price = BigDecimal.valueOf(random.nextLong(80_00, 1_800_00), 2);
        flights.add(airline, random.nextInt(10, 1000), from, to, price);
        return 1;
    }
}
