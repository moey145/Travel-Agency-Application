package travelagency.ui;

import java.util.List;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import travelagency.model.Destination;
import travelagency.service.Agency;
import travelagency.service.ValidationException;

public final class DestinationsController {

    private final Session session;
    private final Agency agency;
    private Destination editing;

    @FXML private Label count;
    @FXML private TextField search;
    @FXML private TableView<Destination> table;
    @FXML private TableColumn<Destination, String> nameColumn;
    @FXML private TableColumn<Destination, String> countryColumn;
    @FXML private Button editButton;
    @FXML private Button removeButton;
    @FXML private Node tableActions;
    @FXML private Node formCard;
    @FXML private Label formTitle;
    @FXML private TextField nameField;
    @FXML private CountryField countryField;
    @FXML private Label message;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    public DestinationsController(Session session) {
        this.session = session;
        this.agency = session.agency();
    }

    @FXML
    private void initialize() {
        Tables.column(nameColumn, Destination::name);
        Tables.column(countryColumn, Destination::country);
        var matches = Tables.searchable(table, agency.destinations(), search, Destination::toString);
        // Staff can look things up, but only admins can change them.
        Ui.show(formCard, session.user().isAdmin());
        Ui.show(tableActions, session.user().isAdmin());
        if (session.user().isAdmin()) {
            Tables.editable(table, this::edit, this::remove);
        }
        count.textProperty().bind(Bindings.createStringBinding(
                () -> Ui.count(matches.size(), "destination", "destinations"), matches));

        var selected = table.getSelectionModel().getSelectedItems();
        editButton.disableProperty().bind(Bindings.size(selected).isNotEqualTo(1));
        removeButton.disableProperty().bind(Bindings.isEmpty(selected));
        edit(null);
    }

    @FXML
    private void editSelected() {
        edit(table.getSelectionModel().getSelectedItem());
    }

    /** Fills the form with a destination to change, or empties it to add a new one. */
    private void edit(Destination destination) {
        editing = destination;
        formTitle.setText(destination == null ? "Add a destination" : "Edit destination");
        saveButton.setText(destination == null ? "Add destination" : "Save changes");
        nameField.setText(destination == null ? "" : destination.name());
        countryField.setText(destination == null ? "" : destination.country());
        Ui.show(cancelButton, destination != null);
        Ui.showMessage(message, null);
        nameField.requestFocus();
    }

    @FXML
    private void cancelEdit() {
        edit(null);
    }

    @FXML
    private void save() {
        try {
            String name = nameField.getText().strip();
            int flights;
            if (editing == null) {
                flights = agency.addDestination(name, countryField.getText());
            } else {
                flights = agency.updateDestination(editing.id(), name, countryField.getText());
            }
            String done = (editing == null ? "Added " : "Saved ") + name + ".";
            session.navigator().toast(flights == 0 ? done
                    : done + " It's a new country, so " + Ui.count(flights, "sample flight was", "sample flights were")
                            + " added too.");
            edit(null);
        } catch (ValidationException e) {
            Ui.showMessage(message, e.getMessage());
        }
    }

    @FXML
    private void remove() {
        List<Destination> selected = List.copyOf(table.getSelectionModel().getSelectedItems());
        String what = selected.size() == 1 ? selected.getFirst().name()
                : Ui.count(selected.size(), "destination", "destinations");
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

    void removeConfirmed(List<Destination> selected) throws ValidationException {
        agency.removeDestinations(selected);
        // List.contains(null) throws for immutable lists, so check that something is being edited.
        if (editing != null && selected.contains(editing)) {
            edit(null);
        }
    }
}
