package travelagency.ui;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import travelagency.model.Booking;
import travelagency.model.CheapestOrder;
import travelagency.model.Customer;
import travelagency.model.Dates;
import travelagency.model.Destination;
import travelagency.model.Flight;
import travelagency.model.Itinerary;
import travelagency.model.Leg;
import travelagency.model.Money;
import travelagency.model.PlannedStop;
import travelagency.model.Timetable;
import travelagency.model.TripDraft;
import travelagency.service.Agency;
import travelagency.service.ValidationException;

/** Builds a trip stop by stop, showing the dates, flights and total as it goes. */
public final class PlannerController {

    private static final int DEFAULT_DAYS_AHEAD = 14;

    private final Session session;
    private final Agency agency;
    private final TripDraft draft = new TripDraft();
    private Timetable timetable;
    private Itinerary itinerary;
    /** The booking being changed, or null when planning a new trip. */
    private Booking changing;

    @FXML private Label title;
    @FXML private Label subtitle;
    @FXML private Button stopChangingButton;
    @FXML private TextField search;
    @FXML private ListView<Destination> destinations;
    @FXML private Button addButton;
    @FXML private CustomerField customerField;
    @FXML private DatePicker startPicker;
    @FXML private TextField nameField;
    @FXML private ToggleButton stopsToggle;
    @FXML private ToggleButton daysToggle;
    @FXML private Button orderButton;
    @FXML private Button clearButton;
    @FXML private VBox emptyState;
    @FXML private Region emptyPhoto;
    @FXML private ScrollPane tripScroll;
    @FXML private VBox trip;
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
        setUpDestinations();
        customerField.setUp(agency.customers(), this::addCustomer);
        startPicker.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || changing == null && date.isBefore(LocalDate.now()));
            }
        });
        startPicker.setValue(defaultStart());
        startPicker.valueProperty().addListener((property, old, date) -> {
            if (date == null) {
                startPicker.setValue(old);
            } else {
                showTrip();
            }
        });
        Ui.exclusive(stopsToggle, daysToggle, this::showTrip);

        agency.destinations().addListener((ListChangeListener<Destination>) change ->
                draft.sync(agency.destinations()));
        agency.flights().addListener((ListChangeListener<Flight>) change -> showTrip());
        draft.stops().addListener((ListChangeListener<PlannedStop>) change -> showTrip());
        reset();
    }

    private void setUpDestinations() {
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
    }

    private static LocalDate defaultStart() {
        return LocalDate.now().plusDays(DEFAULT_DAYS_AHEAD);
    }

    // Starting from somewhere else in the app

    void planFor(Customer customer) {
        if (changing != null) {
            if (!mayReplaceDraft()) {
                return;
            }
            reset();
        }
        customerField.select(customer);
    }

    void change(Booking booking) {
        if (!mayReplaceDraft()) {
            return;
        }
        reset();
        changing = booking;
        startPicker.setValue(booking.starts() == null ? defaultStart() : booking.starts());
        customerField.select(booking.customer());
        nameField.setText(booking.name());
        draft.edit(booking, agency.destinations(), agency.flights());
        showMode();
    }

    void copy(Booking booking) {
        if (!mayReplaceDraft()) {
            return;
        }
        reset();
        draft.copy(booking, agency.destinations());
        session.navigator().toast("Copied. Choose a customer and start date for the new trip.");
    }

    private boolean mayReplaceDraft() {
        return draft.stops().isEmpty() || Ui.confirm(trip.getScene().getWindow(),
                "Replace the trip you're planning?", "What you've planned so far hasn't been saved.",
                "Replace it", "Keep planning", true);
    }

    /** Empties the planner, ready for a new trip. */
    @FXML
    private void reset() {
        changing = null;
        customerField.select(null);
        nameField.clear();
        startPicker.setValue(defaultStart());
        stopsToggle.setSelected(true);
        draft.clear();
        showMode();
        showTrip();
    }

    private void showMode() {
        boolean isNew = changing == null;
        title.setText(isNew ? "Plan a trip" : "Change " + changing.name());
        subtitle.setText(isNew
                ? "Add stops in order. The cheapest flight that works is chosen for each leg."
                : "Flights you keep stay at the price that was booked.");
        bookButton.setText(isNew ? "Book trip" : "Save changes");
        Ui.show(stopChangingButton, !isNew);
        Ui.show(clearButton, isNew);
    }

    // Changing the trip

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

    private void addCustomer(String name) {
        try {
            customerField.select(agency.addCustomer(name, "", "", ""));
            session.navigator().toast("Added " + name + ". You can fill in their details under Customers.");
        } catch (ValidationException e) {
            session.navigator().toast(e.getMessage());
        }
    }

    @FXML
    private void findCheapestOrder() {
        List<PlannedStop> stops = List.copyOf(draft.stops());
        LocalDate start = startPicker.getValue();
        Timetable flights = timetable;
        orderButton.setDisable(true);
        Background.run(() -> CheapestOrder.find(start, stops, flights), best -> {
            orderButton.setDisable(false);
            // Ignore the answer if the trip has changed in the meantime.
            if (stops.equals(draft.stops()) && start.equals(startPicker.getValue())) {
                suggestOrder(best, Itinerary.plan(start, best, flights));
            }
        }, problem -> {
            orderButton.setDisable(false);
            session.navigator().toast(problem);
        });
    }

    private void suggestOrder(List<PlannedStop> best, Itinerary cheapest) {
        if (best.isEmpty()) {
            session.navigator().toast("No order works with these dates. Try other dates or more nights.");
            return;
        }
        List<Destination> order = best.stream().map(PlannedStop::destination).toList();
        boolean sameOrder = order.equals(draft.stops().stream().map(PlannedStop::destination).toList());
        if (sameOrder || itinerary.isBookable() && cheapest.total().compareTo(itinerary.total()) >= 0) {
            session.navigator().toast("This is already the cheapest order.");
            return;
        }
        String route = String.join(" → ", order.stream().map(Destination::name).toList());
        String cost = itinerary.isBookable()
                ? "This saves " + Money.format(itinerary.total().subtract(cheapest.total())) + "."
                : "Every flight works in this order, for " + Money.format(cheapest.total()) + ".";
        if (Ui.confirm(trip.getScene().getWindow(), "Change the order?", route + "\n\n" + cost,
                "Use this order", "Keep mine", false)) {
            draft.replace(best);
        }
    }

    @FXML
    private void book() {
        Customer customer = customerField.customer();
        if (customer == null && !customerField.getText().isBlank()) {
            session.navigator().toast("Pick a customer from the list, or choose to add a new one.");
            customerField.requestFocus();
            return;
        }
        try {
            boolean isNew = changing == null;
            Booking booking = isNew
                    ? agency.book(nameField.getText(), customer, itinerary)
                    : agency.updateBooking(changing, nameField.getText(), customer, itinerary);
            reset();
            session.navigator().showBooking(booking);
            session.navigator().toast(isNew ? "Trip booked." : "Changes saved.");
        } catch (ValidationException e) {
            session.navigator().toast(e.getMessage());
        }
    }

    // Showing the trip

    private void showTrip() {
        String focused = focusedControl();
        timetable = new Timetable(agency.flights(), draft.heldFares());
        itinerary = Itinerary.plan(startPicker.getValue(), draft.stops(), timetable);
        int stops = itinerary.visits().size();

        trip.getChildren().clear();
        if (daysToggle.isSelected() && stops > 0) {
            trip.getChildren().addAll(TripView.days(Booking.stopsOf(itinerary)));
        } else {
            for (int i = 0; i < stops; i++) {
                if (i > 0) {
                    trip.getChildren().add(legRow(i, itinerary.legs().get(i - 1)));
                }
                trip.getChildren().add(stopRow(i, stops));
            }
        }
        restoreFocus(focused);

        Ui.show(emptyState, stops == 0);
        Ui.show(tripScroll, stops > 0);
        orderButton.setDisable(!CheapestOrder.canImprove(draft.stops()));
        nameField.setPromptText(stops < Itinerary.MIN_STOPS ? "Optional" : Agency.defaultName(itinerary));
        total.setText(Money.format(itinerary.total()));
        bookButton.setDisable(!itinerary.isBookable());
        showStatus(stops);
    }

    private void showStatus(int stops) {
        long problems = itinerary.problems();
        status.getStyleClass().remove("problem");
        if (problems > 0) {
            status.setText(Ui.count(problems, "problem", "problems") + " to fix");
            status.getStyleClass().add("problem");
        } else if (stops < Itinerary.MIN_STOPS) {
            status.setText("Add at least two stops");
        } else {
            status.setText(Dates.range(itinerary.visits().getFirst().arrives(),
                    itinerary.visits().getLast().leaves()));
        }
    }

    /** The rows are rebuilt after every change, so remember which button was in use. */
    private String focusedControl() {
        Node owner = trip.getScene() == null ? null : trip.getScene().getFocusOwner();
        return owner == null ? null : owner.getId();
    }

    private void restoreFocus(String id) {
        if (id != null && id.startsWith("trip-")) {
            Node control = trip.lookup("#" + id);
            if (control != null) {
                control.requestFocus();
            }
        }
    }

    private Button control(String id, String icon, String description, Runnable action) {
        Button button = Ui.iconButton(icon, description, action);
        button.setId("trip-" + id);
        return button;
    }

    private Node stopRow(int index, int stops) {
        Itinerary.Visit visit = itinerary.visits().get(index);
        String name = visit.destination().name();
        int nights = visit.stop().nights();

        Button fewer = control("fewer-" + index, "minus", "One night less at " + name,
                () -> draft.setNights(index, nights - 1));
        Button more = control("more-" + index, "plus", "One night more at " + name,
                () -> draft.setNights(index, nights + 1));
        fewer.setDisable(nights == 0);
        more.setDisable(nights == PlannedStop.MAX_NIGHTS);
        Label stay = Ui.label(Ui.count(nights, "night", "nights"), "nights");
        HBox stayControl = new HBox(fewer, stay, more);
        stayControl.getStyleClass().add("nights-control");
        stayControl.setMinWidth(Region.USE_PREF_SIZE);

        Button up = control("up-" + index, "up", "Move " + name + " earlier", () -> move(index, index - 1));
        Button down = control("down-" + index, "down", "Move " + name + " later", () -> move(index, index + 1));
        up.setDisable(index == 0);
        down.setDisable(index == stops - 1);
        HBox buttons = new HBox(2, up, down,
                control("remove-" + index, "remove", "Remove " + name, () -> draft.remove(index)));
        buttons.setMinWidth(Region.USE_PREF_SIZE);

        return TripView.stop(index + 1, name,
                visit.destination().country() + ", " + Dates.range(visit.arrives(), visit.leaves()),
                stayControl, buttons);
    }

    /**
     * @param index the stop that this leg leads to
     */
    private Node legRow(int index, Leg leg) {
        String from = leg.from().country();
        String to = leg.to().country();
        return switch (leg.kind()) {
            case FLIGHT -> flightRow(index, leg);
            case OVERLAND -> TripView.leg("overland", "Travel within " + to, "No flight needed");
            case NO_FLIGHT -> problemRow("No flight from " + from + " to " + to, "On any day",
                    session.user().isAdmin()
                            ? link("Add one", () -> session.navigator().startFlight(from, to)) : null);
            case WRONG_DAY -> problemRow("No flight from " + from + " to " + to,
                    "On " + Dates.shortDate(leg.date()), waitLink(index, leg));
            case TOO_SOON -> problemRow("Not enough time to catch a flight to " + to,
                    "On " + Dates.shortDate(leg.date()) + ", after landing in " + from, waitLink(index, leg));
        };
    }

    private Node flightRow(int index, Leg leg) {
        Flight flight = leg.flight();
        String detail = times(flight) + ", " + leg.from().country() + " to " + leg.to().country();
        if (timetable.isHeld(flight)) {
            detail += ", as booked";
        }
        HBox row = TripView.leg("flights", flight.code(), detail, TripView.price(Money.format(flight.price())));
        if (leg.options().size() > 1 || leg.choiceUnavailable()) {
            row.getChildren().add(flightMenu(index, leg));
        }
        if (leg.choiceUnavailable()) {
            ((VBox) row.getChildren().get(1)).getChildren().add(
                    Ui.label("The flight you chose doesn't work on " + Dates.shortDate(leg.date()), "problem"));
        }
        return row;
    }

    private static String times(Flight flight) {
        return Dates.time(flight.departs()) + " to " + Dates.arrival(flight.arrives(), flight.daysLater());
    }

    private MenuButton flightMenu(int index, Leg leg) {
        Long chosen = itinerary.visits().get(index).stop().flightId();
        MenuButton menu = new MenuButton("Change");
        menu.setId("trip-flight-" + index);
        menu.setMinWidth(Region.USE_PREF_SIZE);
        menu.setAccessibleText("Change the flight to " + leg.to().name());
        menu.getItems().add(option("Cheapest that works", chosen == null, index, null));
        for (Flight flight : leg.options()) {
            String text = Money.format(flight.price()) + "   " + flight.code() + ", " + times(flight)
                    + (timetable.isHeld(flight) ? ", as booked" : "");
            menu.getItems().add(option(text, chosen != null && chosen == flight.id(), index, flight.id()));
        }
        return menu;
    }

    private RadioMenuItem option(String text, boolean selected, int index, Long flightId) {
        RadioMenuItem item = new RadioMenuItem(text);
        item.setMnemonicParsing(false);
        item.setSelected(selected);
        item.setOnAction(event -> draft.chooseFlight(index, flightId));
        return item;
    }

    private Node problemRow(String text, String detail, Hyperlink fix) {
        HBox row = TripView.leg("warning", text, detail);
        ((VBox) row.getChildren().get(1)).getChildren().getFirst().getStyleClass().add("problem");
        row.getStyleClass().add("missing");
        if (fix != null) {
            row.getChildren().add(fix);
        }
        return row;
    }

    private Hyperlink waitLink(int index, Leg leg) {
        if (leg.extraNights() == 0) {
            return null;
        }
        int nights = itinerary.visits().get(index - 1).stop().nights() + leg.extraNights();
        return link("Stay " + leg.extraNights() + " more " + (leg.extraNights() == 1 ? "night" : "nights"),
                () -> draft.setNights(index - 1, nights));
    }

    private static Hyperlink link(String text, Runnable action) {
        Hyperlink link = new Hyperlink(text);
        link.setMinWidth(Region.USE_PREF_SIZE);
        link.setOnAction(event -> action.run());
        return link;
    }

    private static final class DestinationCell extends ListCell<Destination> {
        private DestinationCell() {
            // Take the width of the list, so long names are shortened instead of scrolling sideways.
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(Destination destination, boolean empty) {
            super.updateItem(destination, empty);
            setGraphic(empty || destination == null ? null
                    : new VBox(1, Ui.label(destination.name(), "strong"), Ui.label(destination.country(), "muted")));
        }
    }
}
