package travelagency.ui;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import travelagency.model.Booking;
import travelagency.model.Dates;
import travelagency.model.Money;
import travelagency.service.Agency;
import travelagency.service.ItineraryPdf;
import travelagency.service.ValidationException;

public final class BookingsController {

    private final Session session;
    private final Agency agency;
    private FilteredList<Booking> matches;
    private Booking shown;

    @FXML private HBox bookingsPane;
    @FXML private VBox emptyState;
    @FXML private Region emptyPhoto;
    @FXML private TextField search;
    @FXML private ListView<Booking> list;
    @FXML private VBox details;
    @FXML private Label name;
    @FXML private Label who;
    @FXML private Label booked;
    @FXML private ToggleButton stopsToggle;
    @FXML private ToggleButton daysToggle;
    @FXML private Label total;
    @FXML private VBox stops;

    public BookingsController(Session session) {
        this.session = session;
        this.agency = session.agency();
    }

    @FXML
    private void initialize() {
        Ui.photo(emptyPhoto, "destination.jpg", 10);
        Ui.exclusive(stopsToggle, daysToggle, this::showStops);
        matches = new FilteredList<>(agency.bookings());
        search.textProperty().addListener((property, old, wanted) -> {
            String[] words = wanted.strip().toLowerCase(Locale.ROOT).split("\\s+");
            matches.setPredicate(booking -> Tables.containsAll(searchText(booking), words));
            selectFirst();
        });
        list.setItems(matches);
        list.setPlaceholder(Ui.label("No trips match.", "muted"));
        list.setCellFactory(view -> new BookingCell());
        list.getSelectionModel().selectedItemProperty().addListener((property, old, booking) -> show(booking));
        agency.bookings().addListener((ListChangeListener<Booking>) change -> showList());
        showList();
    }

    private static String searchText(Booking booking) {
        String customer = booking.customer() == null ? "" : booking.customer().name();
        return (booking.name() + " " + booking.reference() + " " + customer + " " + booking.route())
                .toLowerCase(Locale.ROOT);
    }

    void select(Booking booking) {
        search.clear();
        for (Booking candidate : list.getItems()) {
            if (candidate.id() == booking.id()) {
                list.getSelectionModel().select(candidate);
                list.scrollTo(candidate);
            }
        }
    }

    private void showList() {
        boolean empty = agency.bookings().isEmpty();
        Ui.show(emptyState, empty);
        Ui.show(bookingsPane, !empty);
        if (list.getSelectionModel().isEmpty()) {
            selectFirst();
        }
    }

    private void selectFirst() {
        list.getSelectionModel().clearSelection();
        list.getSelectionModel().selectFirst();
    }

    private void show(Booking booking) {
        shown = booking;
        details.setVisible(booking != null);
        if (booking == null) {
            return;
        }
        name.setText(booking.name());
        String customer = booking.customer() == null ? "No customer" : booking.customer().name();
        who.setText(booking.starts() == null ? customer
                : customer + ", " + Dates.range(booking.starts(), booking.ends()) + " " + booking.ends().getYear());
        LocalDate bookedOn = LocalDate.ofInstant(booking.bookedAt(), ZoneId.systemDefault());
        booked.setText(booking.reference() + ", booked " + Dates.longDate(bookedOn)
                + (booking.bookedBy() == null ? "" : " by " + booking.bookedBy()));
        total.setText(Money.format(booking.total()));
        showStops();
    }

    private void showStops() {
        stops.getChildren().clear();
        if (shown == null) {
            return;
        }
        if (daysToggle.isSelected()) {
            stops.getChildren().addAll(TripView.days(shown.stops()));
            return;
        }
        for (int i = 0; i < shown.stops().size(); i++) {
            Booking.Stop stop = shown.stops().get(i);
            if (i > 0) {
                stops.getChildren().add(legRow(stop));
            }
            String dates = stop.arrives() == null ? ""
                    : ", " + Dates.range(stop.arrives(), stop.leaves()) + ", "
                            + Ui.count(stop.nights(), "night", "nights");
            stops.getChildren().add(TripView.stop(i + 1, stop.name(), stop.country() + dates));
        }
    }

    private static HBox legRow(Booking.Stop stop) {
        Booking.BookedFlight flight = stop.flight();
        if (flight == null) {
            return TripView.leg("overland", "Travel within " + stop.country(), null);
        }
        String times = flight.departs() == null ? null
                : Dates.shortDate(flight.departs().toLocalDate()) + " at "
                        + Dates.time(flight.departs().toLocalTime()) + ", lands "
                        + Dates.shortDate(flight.lands().toLocalDate()) + " at "
                        + Dates.time(flight.lands().toLocalTime());
        return TripView.leg("flights", flight.code(), times, TripView.price(Money.format(flight.price())));
    }

    @FXML
    private void savePdf() {
        Booking booking = shown;
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save itinerary");
        chooser.setInitialFileName(booking.reference() + " " + booking.name().replaceAll("[^\\p{L}\\p{N} -]", "") + ".pdf");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        File file = chooser.showSaveDialog(list.getScene().getWindow());
        if (file == null) {
            return;
        }
        Background.run(() -> {
            try {
                ItineraryPdf.write(booking, file.toPath());
                return file.toPath();
            } catch (IOException e) {
                throw new ValidationException("Couldn't save there. If the file is open, close it and try again.");
            }
        }, saved -> {
            session.host().openFile(saved);
            session.navigator().toast("Saved " + saved.getFileName() + ".");
        }, session.navigator()::toast);
    }

    @FXML
    private void changeTrip() {
        session.navigator().changeTrip(shown);
    }

    @FXML
    private void copyTrip() {
        session.navigator().copyTrip(shown);
    }

    @FXML
    private void cancelTrip() {
        Booking booking = shown;
        if (Ui.confirm(list.getScene().getWindow(), "Cancel " + booking.name() + "?",
                "This removes the booking for good.", "Cancel trip", "Keep trip", true)) {
            agency.cancel(booking);
            session.navigator().toast("Cancelled " + booking.name() + ".");
        }
    }

    @FXML
    private void planTrip() {
        session.navigator().open(Page.PLANNER);
    }

    private static final class BookingCell extends ListCell<Booking> {
        private BookingCell() {
            // Take the width of the list, so long names are shortened instead of scrolling sideways.
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(Booking booking, boolean empty) {
            super.updateItem(booking, empty);
            if (empty || booking == null) {
                setGraphic(null);
                return;
            }
            String who = booking.customer() == null ? "No customer" : booking.customer().name();
            String when = booking.starts() == null ? "" : ", " + Dates.shortDate(booking.starts());
            setGraphic(new VBox(1, Ui.label(booking.name(), "strong"), Ui.label(who + when, "muted")));
        }
    }
}
