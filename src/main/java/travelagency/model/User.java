package travelagency.model;

/**
 * Someone who can sign in. The password hash never leaves the data layer.
 *
 * @param mustChangePassword true after an admin has given them a temporary password
 */
public record User(long id, String name, String username, Role role, boolean mustChangePassword) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
