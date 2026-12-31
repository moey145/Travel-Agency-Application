package travelagency.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static travelagency.model.Trips.COLOSSEUM;
import static travelagency.model.Trips.DAILY;
import static travelagency.model.Trips.EIFFEL;
import static travelagency.model.Trips.MACHU_PICCHU;
import static travelagency.model.Trips.MONDAY;
import static travelagency.model.Trips.OPERA_HOUSE;
import static travelagency.model.Trips.ULURU;
import static travelagency.model.Trips.flight;
import static travelagency.model.Trips.stop;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ItineraryTest {

    private static Itinerary plan(List<Flight> flights, PlannedStop... stops) {
        return Itinerary.plan(MONDAY, List.of(stops), new Timetable(flights));
    }

    @Test
    void datesFollowFromNightsAndFlights() {
        Flight overnight = flight(1, "France", "Peru", "500", "22:00", "06:00", 1, DAILY);
        Itinerary trip = plan(List.of(overnight, flight(2, "Peru", "Italy", "300")),
                stop(EIFFEL, 2), stop(MACHU_PICCHU, 3), stop(COLOSSEUM, 1));

        assertEquals(MONDAY.plusDays(2), trip.legs().get(0).date());
        assertEquals(MONDAY.plusDays(3), trip.visits().get(1).arrives());
        assertEquals(MONDAY.plusDays(6), trip.visits().get(2).arrives());
        assertEquals(MONDAY.plusDays(7), trip.visits().get(2).leaves());
        assertEquals(new BigDecimal("800"), trip.total());
        assertTrue(trip.isBookable());
    }

    @Test
    void missingFlightIsReportedOnItsOwnLeg() {
        Flight franceToPeru = flight(1, "France", "Peru", "500");
        Itinerary trip = plan(List.of(franceToPeru), stop(COLOSSEUM, 1), stop(EIFFEL, 1), stop(MACHU_PICCHU, 1));

        assertEquals(Leg.Kind.NO_FLIGHT, trip.legs().get(0).kind());
        assertEquals(0, trip.legs().get(0).extraNights());
        assertEquals(franceToPeru, trip.legs().get(1).flight());
        assertEquals(1, trip.problems());
        assertFalse(trip.isBookable());
    }

    @Test
    void wrongDaySuggestsHowLongToWait() {
        Flight thursdays = flight(1, "France", "Peru", "500", "10:00", "14:00", 0, Set.of(DayOfWeek.THURSDAY));
        Itinerary trip = plan(List.of(thursdays), stop(EIFFEL, 1), stop(MACHU_PICCHU, 1));

        Leg leg = trip.legs().getFirst();
        assertEquals(Leg.Kind.WRONG_DAY, leg.kind());
        assertEquals(2, leg.extraNights());
        assertTrue(plan(List.of(thursdays), stop(EIFFEL, 1 + 2), stop(MACHU_PICCHU, 1)).isBookable());
    }

    @Test
    void impossibleConnectionsAreCaught() {
        Flight landsAtTwo = flight(1, "France", "Peru", "500");
        Flight leavesAtThree = flight(2, "Peru", "Italy", "300", "15:00", "20:00", 0, DAILY);
        Leg tooSoon = plan(List.of(landsAtTwo, leavesAtThree),
                stop(EIFFEL, 0), stop(MACHU_PICCHU, 0), stop(COLOSSEUM, 0)).legs().get(1);
        assertEquals(Leg.Kind.TOO_SOON, tooSoon.kind());
        assertEquals(1, tooSoon.extraNights());

        Flight leavesAtFour = flight(3, "Peru", "Italy", "300", "16:00", "20:00", 0, DAILY);
        assertTrue(plan(List.of(landsAtTwo, leavesAtFour),
                stop(EIFFEL, 0), stop(MACHU_PICCHU, 0), stop(COLOSSEUM, 0)).isBookable());
    }

    @Test
    void aCheapFlightThatCannotBeCaughtIsNotChosen() {
        Flight inbound = flight(1, "France", "Peru", "500");
        Flight cheapButEarly = flight(2, "Peru", "Italy", "100", "09:00", "12:00", 0, DAILY);
        Flight later = flight(3, "Peru", "Italy", "300", "18:00", "22:00", 0, DAILY);
        Itinerary trip = plan(List.of(inbound, cheapButEarly, later),
                stop(EIFFEL, 0), stop(MACHU_PICCHU, 0), stop(COLOSSEUM, 0));
        assertEquals(later, trip.legs().get(1).flight());
    }

    @Test
    void overlandTravelDoesNotTurnBackTheClock() {
        Flight evening = flight(1, "France", "Australia", "500", "10:00", "20:00", 0, DAILY);
        Flight afternoon = flight(2, "Australia", "Peru", "300", "15:00", "19:00", 0, DAILY);
        Itinerary trip = plan(List.of(evening, afternoon),
                stop(EIFFEL, 0), stop(ULURU, 0), stop(OPERA_HOUSE, 0), stop(MACHU_PICCHU, 0));
        assertEquals(Leg.Kind.OVERLAND, trip.legs().get(1).kind());
        assertEquals(Leg.Kind.TOO_SOON, trip.legs().get(2).kind());
    }

    @Test
    void aChosenFlightIsUsedOnlyWhenItWorks() {
        Flight cheap = flight(1, "France", "Peru", "100");
        Flight mondays = flight(2, "France", "Peru", "900", "12:00", "16:00", 0, Set.of(DayOfWeek.MONDAY));
        PlannedStop peru = stop(MACHU_PICCHU, 1).withFlight(2L);

        Leg onMonday = plan(List.of(cheap, mondays), stop(EIFFEL, 0), peru).legs().getFirst();
        assertEquals(mondays, onMonday.flight());
        assertEquals(List.of(cheap, mondays), onMonday.options());
        assertFalse(onMonday.choiceUnavailable());

        Leg onTuesday = plan(List.of(cheap, mondays), stop(EIFFEL, 1), peru).legs().getFirst();
        assertEquals(cheap, onTuesday.flight());
        assertTrue(onTuesday.choiceUnavailable());
    }

    @Test
    void stopsInTheSameCountryNeedNoFlight() {
        Itinerary trip = plan(List.of(), stop(ULURU, 1), stop(OPERA_HOUSE, 1));
        assertNull(trip.legs().getFirst().flight());
        assertTrue(trip.isBookable());
        assertEquals(BigDecimal.ZERO, trip.total());
    }

    @Test
    void oneStopIsNotATrip() {
        assertFalse(plan(List.of(), stop(EIFFEL, 1)).isBookable());
        assertFalse(plan(List.of()).isBookable());
    }
}
