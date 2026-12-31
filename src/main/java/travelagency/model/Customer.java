package travelagency.model;

/** Someone the agency books trips for. Everything but the name may be empty. */
public record Customer(long id, String name, String email, String phone, String notes) {

    /** The best way to reach them, for telling apart people with the same name. */
    public String contact() {
        return email.isEmpty() ? phone : email;
    }
}
