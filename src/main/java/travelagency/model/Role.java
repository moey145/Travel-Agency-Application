package travelagency.model;

/** What someone is allowed to do. */
public enum Role {
    /** Can do everything, including managing people, flights, destinations and backups. */
    ADMIN("Admin"),
    /** Can look after customers and trips, and look up flights and destinations. */
    STAFF("Staff");

    private final String title;

    Role(String title) {
        this.title = title;
    }

    @Override
    public String toString() {
        return title;
    }
}
