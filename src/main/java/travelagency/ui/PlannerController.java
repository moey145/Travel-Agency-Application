package travelagency.ui;

import java.util.Locale;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import travelagency.model.Destination;
import travelagency.model.Flight;
import travelagency.model.Itinerary;
import travelagency.model.Leg;
import travelagency.model.Money;
import travelagency.model.TripDraft;
import travelagency.service.Agency;
import travelagency.service.ValidationException;

/** Builds a trip stop by stop, showing the flights and total as it goes. */
public final class PlannerController {

    private final Session session;
    private final Agency agency;
    private final TripDraft draft = new TripDraft();
    private Itinerary itinerary;

    @FXML private TextField search;
    @FXML private ListView<Destination> destinations;
    @FXML private Button addButton;
    @FXML private VBox emptyState;
    @FXML private Region emptyPhoto;
    @FXML private ScrollPane tripScroll;
    @FXML private VBox trip;
    @FXML private Button clearButton;
    @FXML private TextField nameField;
    @FXML private Label status;
    @FXML private Label total;
    @FXML private Button bookButton;

    public PlannerController(Session session) {
        this.session = session;
        this.agency = session.agency();
    }

    @FXML
    private void initialize() {
        Ui.photo(emptyPhoto, "trip.jpg", 10);

        FilteredList<Destination> matches = new FilteredList<>(agency.destinations());
        search.textProperty().addListener((property, old, wanted) -> {
            String[] words = wanted.strip().toLowerCase(Locale.ROOT).split("\\s+");
            matches.setPredicate(item -> Tables.containsAll(item.toString().toLowerCase(Locale.ROOT), words));
        });
        destinations.setItems(matches);
        destinations.setPlaceholder(Ui.label("No destinations match.", "muted"));
        destinations.setCellFactory(list -> new DestinationCell());
        destinations.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                addStop();
            }
        });
        destinations.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                addStop();
            }
        });
        addButton.disableProperty().bind(
                Bindings.isNull(destinations.getSelectionModel().selectedItemProperty()));

        agency.destinations().addListener((ListChangeListener<Destination>) change ->
                draft.sync(agency.destinations()));
        agency.flights().addListener((ListChangeListener<Flight>) change -> showTrip());
        draft.stops().addListener((ListChangeListener<Destination>) change -> showTrip());
        showTrip();
    }

    @FXML
    private void addStop() {
        Destination selected = destinations.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (draft.add(selected)) {
            // Wait for the new row to be laid out, then bring it into view.
            Platform.runLater(() -> tripScroll.setVvalue(tripScroll.getVmax()));
        } else {
            session.navigator().toast(selected.name() + " is already your last stop.");
        }
    }

    private void move(int from, int to) {
        if (!draft.move(from, to)) {
            session.navigator().toast("That would put the same place twice in a row.");
        }
    }

    @FXML
    private void clear() {
        draft.clear();
        nameField.clear();
    }

    @FXML
    private void book() {
        try {
            agency.book(session.user(), nameField.getText(), itinerary);
            clear();
            session.navigator().toast("Trip booked.");
            session.navigator().open(Page.BOOKINGS);
        } catch (ValidationException e) {
            session.navigator().toast(e.getMessage());
        }
    }

    private void showTrip() {
        itinerary = Itinerary.plan(draft.stops(), agency.flights());
        int stops = itinerary.stops().size();

        trip.getChildren().clear();
        for (int i = 0; i < stops; i++) {
            if (i > 0) {
                trip.getChildren().add(legRow(itinerary.legs().get(i - 1)));
            }
            trip.getChildren().add(stopRow(i, stops));
        }
        Ui.show(emptyState, stops == 0);
        Ui.show(tripScroll, stops > 0);
        clearButton.setDisable(stops == 0);
        nameField.setPromptText(stops < Itinerary.MIN_STOPS ? "Optional" : Agency.defaultName(itinerary));
        total.setText(Money.format(itinerary.total()));
        bookButton.setDisable(!itinerary.isBookable());
        showStatus(stops);
    }

    private void showStatus(int stops) {
        long missing = itinerary.missingFlights();
        status.getStyleClass().remove("problem");
        if (missing > 0) {
            status.setText(Ui.count(missing, "flight", "flights") + " missing");
            status.getStyleClass().add("problem");
        } else if (stops < Itinerary.MIN_STOPS) {
            status.setText("Add at least two stops");
        } else {
            long flights = itinerary.legs().stream().filter(leg -> leg.flight() != null).count();
            status.setText(Ui.count(stops, "stop", "stops") + ", " + Ui.count(flights, "flight", "flights"));
        }
    }

    private Node stopRow(int index, int stops) {
        Destination stop = itinerary.stops().get(index);
        VBox text = new VBox(1, Ui.label(stop.name(), "strong"), Ui.label(stop.country(), "muted"));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);

        Button up = Ui.iconButton("up", "Move " + stop.name() + " earlier", () -> move(index, index - 1));
        Button down = Ui.iconButton("down", "Move " + stop.name() + " later", () -> move(index, index + 1));
        Button remove = Ui.iconButton("remove", "Remove " + stop.name(), () -> draft.remove(index));
        up.setDisable(index == 0);
        down.setDisable(index == stops - 1);

        HBox row = new HBox(12, Ui.label(Integer.toString(index + 1), "stop-number"), text,
                new HBox(2, up, down, remove));
        row.getStyleClass().add("stop-row");
        return row;
    }

    private Node legRow(Leg leg) {
        HBox row = new HBox(10);
        row.getStyleClass().add("leg-row");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        String from = leg.from().country();
        String to = leg.to().country();
        switch (leg.kind()) {
            case FLIGHT -> {
                Label price = Ui.label(Money.format(leg.flight().price()), "price");
                price.setMinWidth(Region.USE_PREF_SIZE);
                row.getChildren().addAll(Ui.icon("flights"),
                        Ui.label(leg.flight().code() + ", " + from + " to " + to), gap, price);
            }
            case OVERLAND -> row.getChildren().addAll(Ui.icon("overland"),
                    Ui.label("Travel within " + to + ", no flight needed", "muted"));
            case NO_FLIGHT -> {
                Hyperlink add = new Hyperlink("Add one");
                add.setMinWidth(Region.USE_PREF_SIZE);
                add.setOnAction(event -> session.navigator().startFlight(from, to));
                row.getStyleClass().add("missing");
                row.getChildren().addAll(Ui.icon("warning"),
                        Ui.label("No flight from " + from + " to " + to, "problem"), gap, add);
            }
        }
        return row;
    }

    private static final class DestinationCell extends ListCell<Destination> {
        @Override
        protected void updateItem(Destination destination, boolean empty) {
            super.updateItem(destination, empty);
            setGraphic(empty || destination == null ? null
                    : new VBox(1, Ui.label(destination.name(), "strong"), Ui.label(destination.country(), "muted")));
        }
    }
}
