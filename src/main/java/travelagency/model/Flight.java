package travelagency.model;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;

/**
 * A one-way flight that runs at the same time on certain days of the week.
 *
 * @param departs   local time at the departure airport
 * @param arrives   local time at the arrival airport
 * @param daysLater how many calendar days after departure it lands; -1 is possible when crossing
 *                  the date line
 */
public record Flight(long id, String airline, int number, String from, String to, BigDecimal price,
        LocalTime departs, LocalTime arrives, int daysLater, Set<DayOfWeek> days) {

    public Flight {
        days = Set.copyOf(days);
    }

    /** The airline and flight number, for example "Qantas 584". */
    public String code() {
        return airline + " " + number;
    }

    public boolean connects(String origin, String destination) {
        return from.equals(origin) && to.equals(destination);
    }

    public boolean runsOn(LocalDate date) {
        return days.contains(date.getDayOfWeek());
    }

    public LocalDateTime departure(LocalDate date) {
        return date.atTime(departs);
    }

    /** When it lands, if it departs on the given date. */
    public LocalDateTime arrival(LocalDate departureDate) {
        return departureDate.plusDays(daysLater).atTime(arrives);
    }
}
