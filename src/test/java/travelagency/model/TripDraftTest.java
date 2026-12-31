package travelagency.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static travelagency.model.Trips.EIFFEL;
import static travelagency.model.Trips.MACHU_PICCHU;
import static travelagency.model.Trips.MONDAY;
import static travelagency.model.Trips.ULURU;
import static travelagency.model.Trips.flight;
import static travelagency.model.Trips.stop;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class TripDraftTest {

    private static TripDraft draft(Destination... stops) {
        TripDraft draft = new TripDraft();
        for (Destination stop : stops) {
            assertTrue(draft.add(stop));
        }
        return draft;
    }

    private static List<Destination> places(TripDraft draft) {
        return draft.stops().stream().map(PlannedStop::destination).toList();
    }

    private static Booking booking(List<Flight> flights, PlannedStop... stops) {
        Itinerary trip = Itinerary.plan(MONDAY, List.of(stops), new Timetable(flights));
        return new Booking(1, "Trip", null, null, Instant.EPOCH, Booking.stopsOf(trip));
    }

    private static Itinerary replan(TripDraft draft, List<Flight> flights) {
        return Itinerary.plan(MONDAY, draft.stops(), new Timetable(flights, draft.heldFares()));
    }

    @Test
    void refusesTheSamePlaceTwiceInARow() {
        TripDraft draft = draft(EIFFEL, ULURU);
        assertFalse(draft.add(ULURU));
        assertTrue(draft.add(EIFFEL));
        assertFalse(draft.move(0, 1));
        assertEquals(List.of(EIFFEL, ULURU, EIFFEL), places(draft));
    }

    @Test
    void movingAStopKeepsItsNights() {
        TripDraft draft = draft(EIFFEL, ULURU, MACHU_PICCHU);
        draft.setNights(2, 5);
        assertTrue(draft.move(2, 0));
        assertEquals(List.of(MACHU_PICCHU, EIFFEL, ULURU), places(draft));
        assertEquals(5, draft.stops().getFirst().nights());
    }

    @Test
    void nightsStayWithinLimits() {
        TripDraft draft = draft(EIFFEL);
        draft.setNights(0, -1);
        assertEquals(0, draft.stops().getFirst().nights());
        draft.setNights(0, 1000);
        assertEquals(PlannedStop.MAX_NIGHTS, draft.stops().getFirst().nights());
    }

    @Test
    void removingAStopJoinsIdenticalNeighbours() {
        TripDraft draft = draft(EIFFEL, ULURU, EIFFEL, MACHU_PICCHU);
        draft.remove(1);
        assertEquals(List.of(EIFFEL, MACHU_PICCHU), places(draft));
    }

    @Test
    void followsChangesToTheAgencysDestinations() {
        TripDraft draft = draft(EIFFEL, ULURU, MACHU_PICCHU);
        Destination renamed = new Destination(EIFFEL.id(), "Renamed", "France");
        draft.sync(List.of(renamed, MACHU_PICCHU));
        assertEquals(List.of(renamed, MACHU_PICCHU), places(draft));
    }

    @Test
    void changingATripKeepsTheChosenFlight() {
        Flight cheap = flight(1, "France", "Peru", "100.00");
        Flight chosen = flight(2, "France", "Peru", "900.00");
        List<Flight> flights = List.of(cheap, chosen);
        Booking booking = booking(flights, stop(EIFFEL, 1), stop(MACHU_PICCHU, 1).withFlight(2L));

        TripDraft draft = new TripDraft();
        draft.edit(booking, List.of(EIFFEL, MACHU_PICCHU), flights);
        assertTrue(draft.heldFares().isEmpty());
        assertEquals(chosen, replan(draft, flights).legs().getFirst().flight());
    }

    @Test
    void changingATripKeepsTheBookedPriceOnlyOnTheSameDay() {
        Booking booking = booking(List.of(flight(1, "France", "Peru", "100.00")),
                stop(EIFFEL, 1), stop(MACHU_PICCHU, 1));
        Flight nowDearer = flight(1, "France", "Peru", "700.00");

        TripDraft draft = new TripDraft();
        draft.edit(booking, List.of(EIFFEL, MACHU_PICCHU), List.of(nowDearer));
        assertEquals(new BigDecimal("100.00"), replan(draft, List.of(nowDearer)).total());
        assertEquals(booking.stops().get(1).arrives(),
                replan(draft, List.of(nowDearer)).visits().get(1).arrives());

        draft.setNights(0, 2);
        assertEquals(new BigDecimal("700.00"), replan(draft, List.of(nowDearer)).total());
    }

    @Test
    void aBookedTripCanBeChangedAfterItsFlightAndDestinationAreGone() {
        Booking booking = booking(List.of(flight(1, "France", "Peru", "100.00")),
                stop(EIFFEL, 1), stop(MACHU_PICCHU, 1));
        TripDraft draft = new TripDraft();
        draft.edit(booking, List.of(EIFFEL), List.of());
        draft.sync(List.of(EIFFEL));
        assertEquals("Machu Picchu", draft.stops().get(1).destination().name());
        assertTrue(replan(draft, List.of()).isBookable());
    }

    @Test
    void aCopyUsesTodaysPrices() {
        Booking booking = booking(List.of(flight(1, "France", "Peru", "100.00")),
                stop(EIFFEL, 4), stop(MACHU_PICCHU, 1));
        TripDraft draft = new TripDraft();
        draft.copy(booking, List.of(EIFFEL, MACHU_PICCHU));
        assertEquals(4, draft.stops().getFirst().nights());
        assertEquals(new BigDecimal("700.00"),
                replan(draft, List.of(flight(1, "France", "Peru", "700.00"))).total());
    }
}
