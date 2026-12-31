package travelagency.ui;

import java.util.Locale;

/** The pages in the sidebar, in order. */
public enum Page {
    DASHBOARD("Dashboard"),
    PLANNER("Plan a trip"),
    BOOKINGS("Booked trips"),
    CUSTOMERS("Customers"),
    DESTINATIONS("Destinations"),
    FLIGHTS("Flights"),
    SETTINGS("Settings");

    private final String title;

    Page(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }

    /** The name of both the page's FXML file and its icon's style class. */
    String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
