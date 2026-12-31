package travelagency.ui;

import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import travelagency.model.Booking;
import travelagency.model.Destination;
import travelagency.model.Money;
import travelagency.service.Agency;

public final class DashboardController {

    private static final int RECENT_TRIPS = 4;

    private final Session session;

    @FXML private StackPane hero;
    @FXML private Label greeting;
    @FXML private Label destinationCount;
    @FXML private Label countryCount;
    @FXML private Label flightCount;
    @FXML private Label bookingCount;
    @FXML private VBox recentTrips;
    @FXML private VBox noTrips;

    public DashboardController(Session session) {
        this.session = session;
    }

    @FXML
    private void initialize() {
        Agency agency = session.agency();
        Ui.photo(hero, "agency.jpg", 12);
        greeting.setText("Welcome, " + session.user().name());

        destinationCount.textProperty().bind(Bindings.size(agency.destinations()).asString());
        flightCount.textProperty().bind(Bindings.size(agency.flights()).asString());
        bookingCount.textProperty().bind(Bindings.size(agency.bookings()).asString());
        countryCount.textProperty().bind(Bindings.createStringBinding(
                () -> Long.toString(agency.destinations().stream().map(Destination::country).distinct().count()),
                agency.destinations()));

        agency.bookings().addListener((ListChangeListener<Booking>) change -> showRecentTrips());
        showRecentTrips();
    }

    private void showRecentTrips() {
        var bookings = session.agency().bookings();
        recentTrips.getChildren().setAll(bookings.stream().limit(RECENT_TRIPS).map(this::row).toList());
        Ui.show(recentTrips, !bookings.isEmpty());
        Ui.show(noTrips, bookings.isEmpty());
    }

    private HBox row(Booking booking) {
        VBox text = new VBox(2, Ui.label(booking.name(), "strong"), Ui.label(booking.route(), "muted"));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label total = Ui.label(Money.format(booking.total()), "price");
        total.setMinWidth(Label.USE_PREF_SIZE);
        HBox row = new HBox(16, text, total);
        row.getStyleClass().add("list-row");
        return row;
    }

    @FXML
    private void planTrip() {
        session.navigator().open(Page.PLANNER);
    }

    @FXML
    private void openBookings() {
        session.navigator().open(Page.BOOKINGS);
    }
}
