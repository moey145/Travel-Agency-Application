package travelagency.ui;

import java.math.BigDecimal;
import java.util.List;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import travelagency.model.Flight;
import travelagency.model.Money;
import travelagency.service.Agency;
import travelagency.service.ValidationException;

public final class FlightsController {

    private final Session session;
    private final Agency agency;
    private Flight editing;

    @FXML private Label count;
    @FXML private TextField search;
    @FXML private TableView<Flight> table;
    @FXML private TableColumn<Flight, String> codeColumn;
    @FXML private TableColumn<Flight, String> fromColumn;
    @FXML private TableColumn<Flight, String> toColumn;
    @FXML private TableColumn<Flight, BigDecimal> priceColumn;
    @FXML private Button editButton;
    @FXML private Button removeButton;
    @FXML private Label formTitle;
    @FXML private TextField airlineField;
    @FXML private TextField numberField;
    @FXML private CountryField fromField;
    @FXML private CountryField toField;
    @FXML private TextField priceField;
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
        Tables.column(fromColumn, Flight::from);
        Tables.column(toColumn, Flight::to);
        Tables.column(priceColumn, Flight::price);
        priceColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal price, boolean empty) {
                super.updateItem(price, empty);
                setText(empty || price == null ? null : Money.format(price));
            }
        });
        var matches = Tables.searchable(table, agency.flights(), search,
                flight -> flight.code() + " " + flight.from() + " " + flight.to());
        Tables.editable(table, this::edit, this::remove);
        count.textProperty().bind(Bindings.createStringBinding(
                () -> Ui.count(matches.size(), "flight", "flights"), matches));

        var selected = table.getSelectionModel().getSelectedItems();
        editButton.disableProperty().bind(Bindings.size(selected).isNotEqualTo(1));
        removeButton.disableProperty().bind(Bindings.isEmpty(selected));
        edit(null);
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
                agency.addFlight(airlineField.getText(), numberField.getText(), fromField.getText(),
                        toField.getText(), priceField.getText());
                session.navigator().toast("Added " + what);
            } else {
                agency.updateFlight(editing.id(), airlineField.getText(), numberField.getText(),
                        fromField.getText(), toField.getText(), priceField.getText());
                session.navigator().toast("Saved " + what);
            }
            edit(null);
        } catch (ValidationException e) {
            Ui.showMessage(message, e.getMessage());
        }
    }

    @FXML
    private void remove() {
        List<Flight> selected = List.copyOf(table.getSelectionModel().getSelectedItems());
        String what = selected.size() == 1 ? selected.getFirst().code()
                : Ui.count(selected.size(), "flight", "flights");
        if (Ui.confirm(table.getScene().getWindow(), "Remove " + what + "?",
                "Trips that are already booked won't change.", "Remove", "Keep")) {
            removeConfirmed(selected);
            session.navigator().toast("Removed " + what + ".");
        }
    }

    void removeConfirmed(List<Flight> selected) {
        agency.removeFlights(selected);
        // List.contains(null) throws for immutable lists, so check that something is being edited.
        if (editing != null && selected.contains(editing)) {
            edit(null);
        }
    }
}
