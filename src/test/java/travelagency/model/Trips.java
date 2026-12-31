package travelagency.model;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

/** Shared building blocks for trip tests. */
final class Trips {

    /** A Monday. */
    static final LocalDate MONDAY = LocalDate.of(2027, 3, 1);
    static final Set<DayOfWeek> DAILY = EnumSet.allOf(DayOfWeek.class);

    static final Destination EIFFEL = new Destination(1, "Eiffel Tower", "France");
    static final Destination MACHU_PICCHU = new Destination(2, "Machu Picchu", "Peru");
    static final Destination ULURU = new Destination(3, "Uluru", "Australia");
    static final Destination OPERA_HOUSE = new Destination(4, "Sydney Opera House", "Australia");
    static final Destination COLOSSEUM = new Destination(5, "Colosseum", "Italy");

    private Trips() {
    }

    static Flight flight(long id, String from, String to, String price) {
        return flight(id, from, to, price, "10:00", "14:00", 0, DAILY);
    }

    static Flight flight(long id, String from, String to, String price, String departs, String arrives,
            int daysLater, Set<DayOfWeek> days) {
        return new Flight(id, "Qantas", (int) id, from, to, new BigDecimal(price), LocalTime.parse(departs),
                LocalTime.parse(arrives), daysLater, days);
    }

    static PlannedStop stop(Destination destination, int nights) {
        return new PlannedStop(destination, nights, null);
    }
}
