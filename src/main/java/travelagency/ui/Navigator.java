package travelagency.ui;

import travelagency.model.Booking;
import travelagency.model.Customer;

/** What a page can ask the main window to do. */
public interface Navigator {

    void open(Page page);

    /** Opens the flights page with a new flight between two countries already started. */
    void startFlight(String from, String to);

    /** Opens the planner to plan a trip for a customer. */
    void planFor(Customer customer);

    /** Opens the planner to change a booked trip. */
    void changeTrip(Booking booking);

    /** Opens the planner with a new trip that has the same stops as a booked one. */
    void copyTrip(Booking booking);

    /** Opens the booked trips page at one trip. */
    void showBooking(Booking booking);

    /** Shows a short message that disappears by itself. */
    void toast(String message);
}
