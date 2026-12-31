package travelagency.model;

import java.time.LocalDate;
import java.util.List;

/**
 * The journey between two consecutive stops.
 *
 * @param date              the day it takes place
 * @param flight            the flight used, or null when none is needed or none works
 * @param options           every flight that would work, cheapest first
 * @param extraNights       how many more nights at the previous stop would make a flight work, or 0
 *                          if there is nothing to fix or waiting wouldn't help
 * @param choiceUnavailable true if a flight was picked by hand but can't be used on this date
 */
public record Leg(Destination from, Destination to, LocalDate date, Kind kind, Flight flight,
        List<Flight> options, int extraNights, boolean choiceUnavailable) {

    public enum Kind {
        /** Covered by a flight. */
        FLIGHT,
        /** Both stops are in the same country, so no flight is needed. */
        OVERLAND,
        /** No flight connects the two countries on any day. */
        NO_FLIGHT,
        /** There are flights, but not on this day of the week. */
        WRONG_DAY,
        /** There are flights that day, but they leave before the traveller can make them. */
        TOO_SOON
    }

    public Leg {
        options = List.copyOf(options);
    }

    public boolean isProblem() {
        return kind != Kind.FLIGHT && kind != Kind.OVERLAND;
    }
}
