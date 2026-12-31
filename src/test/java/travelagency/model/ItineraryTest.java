package travelagency.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItineraryTest {

    private final Destination colosseum = new Destination(1, "Colosseum", "Italy");
    private final Destination eiffel = new Destination(2, "Eiffel Tower", "France");
    private final Destination machuPicchu = new Destination(3, "Machu Picchu", "Peru");
    private final Destination uluru = new Destination(4, "Uluru", "Australia");
    private final Destination operaHouse = new Destination(5, "Sydney Opera House", "Australia");

    private final Flight franceToPeru = flight("Qantas", "France", "Peru", "988.84");
    private final Flight peruToFrance = flight("Etihad", "Peru", "France", "1200.00");

    private static Flight flight(String airline, String from, String to, String price) {
        return new Flight(0, airline, 100, from, to, new BigDecimal(price));
    }

    @Test
    void missingFlightIsReportedOnItsOwnLeg() {
        Itinerary trip = Itinerary.plan(List.of(colosseum, eiffel, machuPicchu), List.of(franceToPeru));

        assertEquals(Leg.Kind.NO_FLIGHT, trip.legs().get(0).kind());
        assertEquals(franceToPeru, trip.legs().get(1).flight());
        assertEquals(1, trip.missingFlights());
        assertFalse(trip.isBookable());
    }

    @Test
    void stopsInTheSameCountryNeedNoFlight() {
        Itinerary trip = Itinerary.plan(List.of(uluru, operaHouse), List.of());

        assertEquals(Leg.Kind.OVERLAND, trip.legs().getFirst().kind());
        assertTrue(trip.isBookable());
    }

    @Test
    void theSameRouteCanBeFlownTwice() {
        Itinerary trip = Itinerary.plan(List.of(eiffel, machuPicchu, eiffel, machuPicchu),
                List.of(franceToPeru, peruToFrance));

        assertTrue(trip.isBookable());
        assertEquals(new BigDecimal("3177.68"), trip.total());
    }

    @Test
    void cheapestFlightIsChosen() {
        Flight cheaper = flight("Jetstar", "France", "Peru", "450.00");
        Itinerary trip = Itinerary.plan(List.of(eiffel, machuPicchu), List.of(franceToPeru, cheaper));

        assertEquals(cheaper, trip.legs().getFirst().flight());
    }

    @Test
    void oneStopIsNotATrip() {
        assertFalse(Itinerary.plan(List.of(eiffel), List.of()).isBookable());
        assertFalse(Itinerary.plan(List.of(), List.of()).isBookable());
    }
}
