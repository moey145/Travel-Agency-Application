package travelagency.ui;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import travelagency.model.Booking;
import travelagency.model.Money;
import travelagency.service.Agency;

public final class BookingsController {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withZone(ZoneId.systemDefault());

    private final Session session;
    private final Agency agency;

    @FXML private HBox bookingsPane;
    @FXML private VBox emptyState;
    @FXML private Region emptyPhoto;
    @FXML private ListView<Booking> list;
    @FXML private Label name;
    @FXML private Label date;
    @FXML private Label total;
    @FXML private VBox stops;

    public BookingsController(Session session) {
        this.session = session;
        this.agency = session.agency();
    }

    @FXML
    private void initialize() {
        Ui.photo(emptyPhoto, "destination.jpg", 10);
        list.setItems(agency.bookings());
        list.setCellFactory(view -> new BookingCell());
        list.getSelectionModel().selectedItemProperty().addListener((property, old, booking) -> {
            if (booking != null) {
                showBooking(booking);
            }
        });
        agency.bookings().addListener((ListChangeListener<Booking>) change -> showList());
        showList();
    }

    private void showList() {
        boolean empty = agency.bookings().isEmpty();
        Ui.show(emptyState, empty);
        Ui.show(bookingsPane, !empty);
        if (!empty) {
            list.getSelectionModel().selectFirst();
            showBooking(agency.bookings().getFirst());
        }
    }

    private void showBooking(Booking booking) {
        name.setText(booking.name());
        date.setText("Booked on " + DATE.format(booking.bookedAt()));
        total.setText(Money.format(booking.total()));
        stops.getChildren().clear();
        for (int i = 0; i < booking.stops().size(); i++) {
            Booking.Stop stop = booking.stops().get(i);
            if (i > 0) {
                stops.getChildren().add(legRow(stop));
            }
            HBox row = new HBox(12, Ui.label(Integer.toString(i + 1), "stop-number"),
                    new VBox(1, Ui.label(stop.name(), "strong"), Ui.label(stop.country(), "muted")));
            row.getStyleClass().add("stop-row");
            stops.getChildren().add(row);
        }
    }

    private static Node legRow(Booking.Stop stop) {
        HBox row = new HBox(10);
        row.getStyleClass().add("leg-row");
        if (stop.flight() == null) {
            row.getChildren().addAll(Ui.icon("overland"),
                    Ui.label("Travel within " + stop.country(), "muted"));
        } else {
            Region gap = new Region();
            HBox.setHgrow(gap, Priority.ALWAYS);
            row.getChildren().addAll(Ui.icon("flights"), Ui.label(stop.flight()), gap,
                    Ui.label(Money.format(stop.price()), "price"));
        }
        return row;
    }

    @FXML
    private void cancelTrip() {
        Booking booking = list.getSelectionModel().getSelectedItem();
        if (booking != null && Ui.confirm(list.getScene().getWindow(), "Cancel " + booking.name() + "?",
                "This removes the booking for good.", "Cancel trip", "Keep trip")) {
            agency.cancel(session.user(), booking);
            session.navigator().toast("Cancelled " + booking.name() + ".");
        }
    }

    @FXML
    private void planTrip() {
        session.navigator().open(Page.PLANNER);
    }

    private static final class BookingCell extends ListCell<Booking> {
        @Override
        protected void updateItem(Booking booking, boolean empty) {
            super.updateItem(booking, empty);
            setGraphic(empty || booking == null ? null
                    : new VBox(1, Ui.label(booking.name(), "strong"),
                            Ui.label(Ui.count(booking.stops().size(), "stop", "stops") + ", "
                                    + Money.format(booking.total()), "muted")));
        }
    }
}
