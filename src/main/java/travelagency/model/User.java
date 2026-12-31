package travelagency.model;

/** Someone who can sign in. The password hash never leaves the data layer. */
public record User(long id, String name, String username) {
}
