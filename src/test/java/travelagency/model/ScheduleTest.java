package travelagency.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static travelagency.model.Trips.DAILY;
import static travelagency.model.Trips.EIFFEL;
import static travelagency.model.Trips.MONDAY;
import static travelagency.model.Trips.OPERA_HOUSE;
import static travelagency.model.Trips.ULURU;
import static travelagency.model.Trips.flight;
import static travelagency.model.Trips.stop;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScheduleTest {

    @Test
    void listsEveryDay() {
        Flight overnight = flight(7, "France", "Australia", "100", "21:30", "06:05", 1, DAILY);
        Itinerary trip = Itinerary.plan(MONDAY, List.of(stop(EIFFEL, 2), stop(ULURU, 1), stop(OPERA_HOUSE, 0)),
                new Timetable(List.of(overnight)));

        assertEquals(List.of(
                new Schedule.Day(MONDAY, List.of("Arrive at Eiffel Tower, staying 2 nights")),
                new Schedule.Day(MONDAY.plusDays(1), List.of("At Eiffel Tower")),
                new Schedule.Day(MONDAY.plusDays(2),
                        List.of("Leave Eiffel Tower", "21:30  Fly from France with Qantas 7")),
                new Schedule.Day(MONDAY.plusDays(3),
                        List.of("06:05  Land in Australia", "Arrive at Uluru, staying 1 night")),
                new Schedule.Day(MONDAY.plusDays(4),
                        List.of("Leave Uluru", "Travel to Sydney Opera House", "Visit Sydney Opera House"))),
                Schedule.of(Booking.stopsOf(trip)));
    }

    @Test
    void tripsWithoutDatesHaveNoSchedule() {
        assertTrue(Schedule.of(List.of(new Booking.Stop("Petra", "Jordan", 0, null, null))).isEmpty());
    }
}
