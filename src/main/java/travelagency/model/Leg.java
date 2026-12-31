package travelagency.model;

/**
 * The journey between two consecutive stops.
 *
 * @param flight the flight used, or null when none is needed or none exists
 */
public record Leg(Destination from, Destination to, Flight flight) {

    public enum Kind {
        /** Covered by a flight. */
        FLIGHT,
        /** Both stops are in the same country, so no flight is needed. */
        OVERLAND,
        /** The stops are in different countries and no flight connects them. */
        NO_FLIGHT
    }

    public Kind kind() {
        if (flight != null) {
            return Kind.FLIGHT;
        }
        return from.country().equals(to.country()) ? Kind.OVERLAND : Kind.NO_FLIGHT;
    }
}
