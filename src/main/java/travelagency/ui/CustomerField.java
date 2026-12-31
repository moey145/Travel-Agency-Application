package travelagency.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import travelagency.model.Customer;

/** A text field for picking a customer, or adding a new one by name. */
public final class CustomerField extends SuggestField {

    private ObservableList<Customer> customers = FXCollections.observableArrayList();
    private Consumer<String> onCreate = name -> { };

    /**
     * @param onCreate called with the name typed when the user asks for a new customer
     */
    void setUp(ObservableList<Customer> customers, Consumer<String> onCreate) {
        this.customers = customers;
        this.onCreate = onCreate;
    }

    /** The chosen customer, or null if what is typed isn't exactly one of them. */
    Customer customer() {
        List<Customer> matches = customers.stream()
                .filter(customer -> label(customer).equalsIgnoreCase(getText().strip()))
                .toList();
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    void select(Customer customer) {
        choose(customer == null ? "" : label(customer));
    }

    /** The name, plus something to tell people apart if several share it. */
    private String label(Customer customer) {
        boolean shared = customers.stream()
                .anyMatch(other -> other.id() != customer.id() && other.name().equalsIgnoreCase(customer.name()));
        if (!shared) {
            return customer.name();
        }
        String detail = customer.contact().isEmpty() ? "" : customer.contact() + ", ";
        return customer.name() + " (" + detail + "no. " + customer.id() + ")";
    }

    @Override
    List<Suggestion> suggestions(String text) {
        String typed = text.strip();
        if (typed.isEmpty()) {
            return List.of();
        }
        String[] words = typed.toLowerCase(Locale.ROOT).split("\\s+");
        List<Suggestion> found = new ArrayList<>(customers.stream()
                .filter(customer -> Tables.containsAll(
                        (customer.name() + " " + customer.email() + " " + customer.phone())
                                .toLowerCase(Locale.ROOT), words))
                .limit(MAX_SUGGESTIONS)
                .map(customer -> new Suggestion(label(customer), () -> select(customer)))
                .toList());
        if (customer() == null) {
            found.add(new Suggestion("Add \"" + typed + "\" as a new customer", () -> onCreate.accept(typed)));
        }
        return found;
    }

    @Override
    Optional<String> tidy(String text) {
        return Optional.ofNullable(customer()).map(this::label);
    }
}
