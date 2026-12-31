package travelagency.model;

/**
 * A place on a trip that is being planned.
 *
 * @param nights   how long to stay
 * @param flightId the flight chosen for getting here, or null to use the cheapest
 */
public record PlannedStop(Destination destination, int nights, Long flightId) {

    public static final int DEFAULT_NIGHTS = 2;
    public static final int MAX_NIGHTS = 60;

    public PlannedStop(Destination destination) {
        this(destination, DEFAULT_NIGHTS, null);
    }

    public PlannedStop withNights(int changed) {
        return new PlannedStop(destination, Math.clamp(changed, 0, MAX_NIGHTS), flightId);
    }

    public PlannedStop withFlight(Long changed) {
        return new PlannedStop(destination, nights, changed);
    }

    public PlannedStop withDestination(Destination changed) {
        return new PlannedStop(changed, nights, flightId);
    }
}
