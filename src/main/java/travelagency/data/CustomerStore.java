package travelagency.data;

import java.util.List;
import travelagency.model.Customer;

public final class CustomerStore {

    private final Database database;

    public CustomerStore(Database database) {
        this.database = database;
    }

    public List<Customer> all() {
        return database.query("SELECT * FROM customers ORDER BY name COLLATE NOCASE, id",
                row -> new Customer(row.getLong("id"), row.getString("name"), row.getString("email"),
                        row.getString("phone"), row.getString("notes")));
    }

    /** Saves a new customer and returns it with its id. */
    public Customer add(Customer customer) {
        long id = database.insert("INSERT INTO customers (name, email, phone, notes) VALUES (?, ?, ?, ?)",
                customer.name(), customer.email(), customer.phone(), customer.notes());
        return new Customer(id, customer.name(), customer.email(), customer.phone(), customer.notes());
    }

    public void update(Customer customer) {
        database.update("UPDATE customers SET name = ?, email = ?, phone = ?, notes = ? WHERE id = ?",
                customer.name(), customer.email(), customer.phone(), customer.notes(), customer.id());
    }

    public void remove(long id) {
        database.update("DELETE FROM customers WHERE id = ?", id);
    }
}
