package travelagency.ui;

import java.util.List;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import travelagency.model.Booking;
import travelagency.model.Customer;
import travelagency.model.Dates;
import travelagency.model.Money;
import travelagency.service.Agency;
import travelagency.service.ValidationException;

public final class CustomersController {

    private final Session session;
    private final Agency agency;
    private Customer editing;

    @FXML private Label count;
    @FXML private TextField search;
    @FXML private TableView<Customer> table;
    @FXML private TableColumn<Customer, String> nameColumn;
    @FXML private TableColumn<Customer, String> emailColumn;
    @FXML private TableColumn<Customer, String> phoneColumn;
    @FXML private Button planButton;
    @FXML private Button editButton;
    @FXML private Button removeButton;
    @FXML private VBox history;
    @FXML private Label historyTitle;
    @FXML private VBox trips;
    @FXML private Label formTitle;
    @FXML private TextField nameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private TextArea notesField;
    @FXML private Label message;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    public CustomersController(Session session) {
        this.session = session;
        this.agency = session.agency();
    }

    @FXML
    private void initialize() {
        Tables.column(nameColumn, Customer::name);
        Tables.column(emailColumn, Customer::email);
        Tables.column(phoneColumn, Customer::phone);
        var matches = Tables.searchable(table, agency.customers(), search,
                customer -> String.join(" ", customer.name(), customer.email(), customer.phone(), customer.notes()));
        Tables.editable(table, this::edit, this::remove);
        count.textProperty().bind(Bindings.createStringBinding(
                () -> Ui.count(matches.size(), "customer", "customers"), matches));

        var selected = table.getSelectionModel().getSelectedItems();
        planButton.disableProperty().bind(Bindings.size(selected).isNotEqualTo(1));
        editButton.disableProperty().bind(Bindings.size(selected).isNotEqualTo(1));
        removeButton.disableProperty().bind(Bindings.isEmpty(selected));
        table.getSelectionModel().selectedItemProperty().addListener((property, old, customer) -> showHistory());
        agency.bookings().addListener((ListChangeListener<Booking>) change -> showHistory());
        showHistory();
        edit(null);
    }

    private void showHistory() {
        Customer customer = table.getSelectionModel().getSelectedItem();
        Ui.show(history, customer != null);
        if (customer == null) {
            return;
        }
        List<Booking> booked = agency.bookingsFor(customer);
        historyTitle.setText("Trips for " + customer.name());
        trips.getChildren().setAll(booked.stream().map(this::tripRow).toList());
        if (booked.isEmpty()) {
            trips.getChildren().add(Ui.label("No trips yet.", "muted"));
        }
    }

    private Node tripRow(Booking booking) {
        Hyperlink name = new Hyperlink(booking.name());
        name.setMnemonicParsing(false);
        name.setMinWidth(0);
        name.setOnAction(event -> session.navigator().showBooking(booking));
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Label dates = Ui.label(booking.starts() == null ? "" : Dates.longDate(booking.starts()), "muted");
        dates.setMinWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(12, name, gap, dates, TripView.price(Money.format(booking.total())));
        row.getStyleClass().add("trip-link");
        return row;
    }

    @FXML
    private void planTrip() {
        session.navigator().planFor(table.getSelectionModel().getSelectedItem());
    }

    @FXML
    private void editSelected() {
        edit(table.getSelectionModel().getSelectedItem());
    }

    /** Fills the form with a customer to change, or empties it to add a new one. */
    private void edit(Customer customer) {
        editing = customer;
        boolean adding = customer == null;
        formTitle.setText(adding ? "Add a customer" : "Edit customer");
        saveButton.setText(adding ? "Add customer" : "Save changes");
        nameField.setText(adding ? "" : customer.name());
        emailField.setText(adding ? "" : customer.email());
        phoneField.setText(adding ? "" : customer.phone());
        notesField.setText(adding ? "" : customer.notes());
        Ui.show(cancelButton, !adding);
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
            if (editing == null) {
                agency.addCustomer(name, emailField.getText(), phoneField.getText(), notesField.getText());
            } else {
                agency.updateCustomer(editing.id(), name, emailField.getText(), phoneField.getText(),
                        notesField.getText());
            }
            session.navigator().toast((editing == null ? "Added " : "Saved ") + name + ".");
            edit(null);
        } catch (ValidationException e) {
            Ui.showMessage(message, e.getMessage());
        }
    }

    @FXML
    private void remove() {
        List<Customer> selected = List.copyOf(table.getSelectionModel().getSelectedItems());
        String what = selected.size() == 1 ? selected.getFirst().name()
                : Ui.count(selected.size(), "customer", "customers");
        if (!Ui.confirm(table.getScene().getWindow(), "Remove " + what + "?",
                "Their contact details will be deleted for good.", "Remove", "Keep", true)) {
            return;
        }
        try {
            agency.removeCustomers(selected);
            if (editing != null && selected.contains(editing)) {
                edit(null);
            }
            session.navigator().toast("Removed " + what + ".");
        } catch (ValidationException e) {
            session.navigator().toast(e.getMessage());
        }
    }
}
