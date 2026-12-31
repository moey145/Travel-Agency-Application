package travelagency.ui;

import travelagency.model.User;
import travelagency.service.Accounts;
import travelagency.service.Agency;

/** Everything a page needs while someone is signed in. */
public record Session(User user, Agency agency, Accounts accounts, Navigator navigator, Host host) {
}
