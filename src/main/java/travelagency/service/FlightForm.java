package travelagency.service;

import java.time.DayOfWeek;
import java.util.Set;

/** A flight as typed into a form, before it has been checked. */
public record FlightForm(String airline, String number, String price, String from, String to,
        String departs, String arrives, int daysLater, Set<DayOfWeek> days) {
}
