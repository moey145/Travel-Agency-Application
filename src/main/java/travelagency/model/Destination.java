package travelagency.model;

/** A place the agency sells trips to. */
public record Destination(long id, String name, String country) {

    @Override
    public String toString() {
        return name + ", " + country;
    }
}
