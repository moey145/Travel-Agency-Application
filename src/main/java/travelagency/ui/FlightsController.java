package travelagency.ui;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;
import travelagency.model.Dates;
import travelagency.model.Flight;
import travelagency.model.Money;
import travelagency.service.Agency;
import travelagency.service.FlightForm;
import travelagency.service.ValidationException;

public final class FlightsController {

    private final Session session;
    private final Agency agency;
    private final Map<DayOfWeek, ToggleButton> dayButtons = new EnumMap<>(DayOfWeek.class);
    private Flight editing;

    @FXML private Label count;
    @FXML private TextField search;
    @FXML private TableView<Flight> table;
    @FXML private TableColumn<Flight, String> codeColumn;
    @FXML private TableColumn<Flight, String> routeColumn;
    @FXML private TableColumn<Flight, String> timesColumn;
    @FXML private TableColumn<Flight, String> daysColumn;
    @FXML private TableColumn<Flight, BigDecimal> priceColumn;
    @FXML private Button editButton;
    @FXML private Button removeButton;
    @FXML private Node tableActions;
    @FXML private Node formCard;
    @FXML private Label formTitle;
    @FXML private TextField airlineField;
    @FXML private TextField numberField;
    @FXML private CountryField fromField;
    @FXML private CountryField toField;
    @FXML private TextField priceField;
    @FXML private TextField departsField;
    @FXML private TextField arrivesField;
    @FXML private ComboBox<Integer> daysLaterField;
    @FXML private HBox daysBox;
    @FXML private Label message;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    public FlightsController(Session session) {
        this.session = session;
        this.agency = session.agency();
    }

    @FXML
    private void initialize() {
        Tables.column(codeColumn, Flight::code);
        Tables.column(routeColumn, flight -> flight.from() + " to " + flight.to());
        Tables.column(timesColumn, FlightsController::times);
        Tables.column(daysColumn, flight -> Dates.days(flight.days()));
        Tables.column(priceColumn, Flight::price);
        Tables.showInFullOnHover(codeColumn);
        Tables.showInFullOnHover(routeColumn);
        Tables.showInFullOnHover(daysColumn);
        priceColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal price, boolean empty) {
                super.updateItem(price, empty);
                setText(empty || price == null ? null : Money.format(price));
            }
        });
        var matches = Tables.searchable(table, agency.flights(), search,
                flight -> flight.code() + " " + flight.from() + " " + flight.to());
        // Staff can look things up, but only admins can change them.
        Ui.show(formCard, session.user().isAdmin());
        Ui.show(tableActions, session.user().isAdmin());
        if (session.user().isAdmin()) {
            Tables.editable(table, this::edit, this::remove);
        }
        count.textProperty().bind(Bindings.createStringBinding(
                () -> Ui.count(matches.size(), "flight", "flights"), matches));

        var selected = table.getSelectionModel().getSelectedItems();
        editButton.disableProperty().bind(Bindings.size(selected).isNotEqualTo(1));
        removeButton.disableProperty().bind(Bindings.isEmpty(selected));
        setUpSchedule();
        edit(null);
    }

    /** For example "22:15 to 05:05 +1", where +1 means the next day. */
    private static String times(Flight flight) {
        String days = flight.daysLater() == 0 ? "" : String.format(" %+d", flight.daysLater());
        return Dates.time(flight.departs()) + " to " + Dates.time(flight.arrives()) + days;
    }

    private void setUpSchedule() {
        daysLaterField.getItems().setAll(0, 1, 2, -1);
        daysLaterField.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer daysLater) {
                return switch (daysLater == null ? 0 : daysLater) {
                    case -1 -> "Day before";
                    case 1 -> "Next day";
                    case 2 -> "2 days later";
                    default -> "Same day";
                };
            }

            @Override
            public Integer fromString(String text) {
                throw new UnsupportedOperationException("The list can't be typed in");
            }
        });
        for (DayOfWeek day : DayOfWeek.values()) {
            ToggleButton button = new ToggleButton(day.getDisplayName(TextStyle.NARROW, Locale.ENGLISH));
            button.setAccessibleText(day.getDisplayName(TextStyle.FULL, Locale.ENGLISH));
            button.getStyleClass().add("day-button");
            dayButtons.put(day, button);
            daysBox.getChildren().add(button);
        }
    }

    /** Starts a new flight with the countries already filled in. */
    void start(String from, String to) {
        edit(null);
        fromField.setText(from);
        toField.setText(to);
        airlineField.requestFocus();
    }

    @FXML
    private void editSelected() {
        edit(table.getSelectionModel().getSelectedItem());
    }

    /** Fills the form with a flight to change, or empties it to add a new one. */
    private void edit(Flight flight) {
        editing = flight;
        boolean adding = flight == null;
        formTitle.setText(adding ? "Add a flight" : "Edit flight");
        saveButton.setText(adding ? "Add flight" : "Save changes");
        airlineField.setText(adding ? "" : flight.airline());
        numberField.setText(adding ? "" : Integer.toString(flight.number()));
        fromField.setText(adding ? "" : flight.from());
        toField.setText(adding ? "" : flight.to());
        priceField.setText(adding ? "" : flight.price().toPlainString());
        departsField.setText(adding ? "" : Dates.time(flight.departs()));
        arrivesField.setText(adding ? "" : Dates.time(flight.arrives()));
        daysLaterField.setValue(adding ? 0 : flight.daysLater());
        dayButtons.forEach((day, button) -> button.setSelected(adding || flight.days().contains(day)));
        Ui.show(cancelButton, !adding);
        Ui.showMessage(message, null);
        airlineField.requestFocus();
    }

    @FXML
    private void cancelEdit() {
        edit(null);
    }

    @FXML
    private void save() {
        try {
            String what = airlineField.getText().strip() + " " + numberField.getText().strip() + ".";
            if (editing == null) {
                agency.addFlight(form());
                session.navigator().toast("Added " + what);
            } else {
                agency.updateFlight(editing.id(), form());
                session.navigator().toast("Saved " + what);
            }
            edit(null);
        } catch (ValidationException e) {
            Ui.showMessage(message, e.getMessage());
        }
    }

    private FlightForm form() {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        dayButtons.forEach((day, button) -> {
            if (button.isSelected()) {
                days.add(day);
            }
        });
        return new FlightForm(airlineField.getText(), numberField.getText(), priceField.getText(),
                fromField.getText(), toField.getText(), departsField.getText(), arrivesField.getText(),
                daysLaterField.getValue(), days);
    }

    @FXML
    private void remove() {
        List<Flight> selected = List.copyOf(table.getSelectionModel().getSelectedItems());
        String what = selected.size() == 1 ? selected.getFirst().code()
                : Ui.count(selected.size(), "flight", "flights");
        if (Ui.confirm(table.getScene().getWindow(), "Remove " + what + "?",
                "Trips that are already booked won't change.", "Remove", "Keep", true)) {
            try {
                removeConfirmed(selected);
                session.navigator().toast("Removed " + what + ".");
            } catch (ValidationException e) {
                session.navigator().toast(e.getMessage());
            }
        }
    }

    void removeConfirmed(List<Flight> selected) throws ValidationException {
        agency.removeFlights(selected);
        // List.contains(null) throws for immutable lists, so check that something is being edited.
        if (editing != null && selected.contains(editing)) {
            edit(null);
        }
    }
}
