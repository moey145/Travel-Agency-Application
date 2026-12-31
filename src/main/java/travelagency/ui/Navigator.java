package travelagency.ui;

/** What a page can ask the main window to do. */
public interface Navigator {

    void open(Page page);

    /** Opens the flights page with a new flight between two countries already started. */
    void startFlight(String from, String to);

    /** Shows a short message that disappears by itself. */
    void toast(String message);
}
