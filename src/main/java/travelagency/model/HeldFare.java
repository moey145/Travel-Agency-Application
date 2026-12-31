package travelagency.model;

import java.time.LocalDate;

/**
 * A flight already booked on a trip that is being changed. It can be kept at its booked price, but
 * only on the date it was booked for.
 */
public record HeldFare(Flight flight, LocalDate date) {
}
