package travelagency.ui;

import java.util.EnumMap;
import java.util.Map;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import travelagency.model.Booking;
import travelagency.model.Customer;
import travelagency.model.User;
import travelagency.service.Accounts;
import travelagency.service.Agency;

/** The main window: a sidebar, the current page, and short messages on top. */
public final class MainController implements Navigator {

    private final Session session;
    private final Map<Page, Parent> pages = new EnumMap<>(Page.class);
    private final Map<Page, ToggleButton> buttons = new EnumMap<>(Page.class);
    private final FlightsController flights;
    private final PlannerController planner;
    private final BookingsController bookings;
    private SequentialTransition toastAnimation;

    @FXML private VBox menu;
    @FXML private Label userName;
    @FXML private Button themeButton;
    @FXML private StackPane content;
    @FXML private Label toast;

    public MainController(User user, Agency agency, Accounts accounts, Host host) {
        this.session = new Session(user, agency, accounts, this, host);
        this.flights = new FlightsController(session);
        this.planner = new PlannerController(session);
        this.bookings = new BookingsController(session);
    }

    @FXML
    private void initialize() {
        userName.setText(session.user().name() + " (" + session.user().role() + ")");
        showThemeButton();
        ToggleGroup group = new ToggleGroup();
        for (Page page : Page.values()) {
            ToggleButton button = new ToggleButton(page.title(), menuIcon(page));
            button.getStyleClass().add("side-button");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setToggleGroup(group);
            button.setOnAction(event -> open(page));
            buttons.put(page, button);
            menu.getChildren().add(button);
        }
        open(Page.DASHBOARD);
    }

    /** Icons differ in width, so each is centred in a box of the same size to line up the titles. */
    private static StackPane menuIcon(Page page) {
        StackPane box = new StackPane(Ui.icon(page.id()));
        box.getStyleClass().add("menu-icon");
        return box;
    }

    @Override
    public void open(Page page) {
        // Pages are kept once opened, so searches and half-planned trips survive moving around.
        Parent view = pages.get(page);
        if (view == null) {
            view = load(page);
            pages.put(page, view);
        }
        content.getChildren().setAll(view);
        buttons.get(page).setSelected(true);
    }

    private Parent load(Page page) {
        Object controller = switch (page) {
            case DASHBOARD -> new DashboardController(session);
            case PLANNER -> planner;
            case BOOKINGS -> bookings;
            case CUSTOMERS -> new CustomersController(session);
            case DESTINATIONS -> new DestinationsController(session);
            case FLIGHTS -> flights;
            case SETTINGS -> new SettingsController(session);
        };
        return Views.load(page.id(), controller);
    }

    @Override
    public void startFlight(String from, String to) {
        open(Page.FLIGHTS);
        flights.start(from, to);
    }

    @Override
    public void planFor(Customer customer) {
        open(Page.PLANNER);
        planner.planFor(customer);
    }

    @Override
    public void changeTrip(Booking booking) {
        open(Page.PLANNER);
        planner.change(booking);
    }

    @Override
    public void copyTrip(Booking booking) {
        open(Page.PLANNER);
        planner.copy(booking);
    }

    @Override
    public void showBooking(Booking booking) {
        open(Page.BOOKINGS);
        bookings.select(booking);
    }

    @Override
    public void toast(String message) {
        if (toastAnimation != null) {
            toastAnimation.stop();
        }
        toast.setText(message);
        toast.setOpacity(1);
        toast.setVisible(true);
        FadeTransition fade = new FadeTransition(Duration.millis(300), toast);
        fade.setToValue(0);
        toastAnimation = new SequentialTransition(new PauseTransition(Duration.seconds(4)), fade);
        toastAnimation.setOnFinished(event -> toast.setVisible(false));
        toastAnimation.play();
    }

    @FXML
    private void switchTheme() {
        session.host().setDark(!session.host().isDark());
        showThemeButton();
    }

    private void showThemeButton() {
        themeButton.setText(session.host().isDark() ? "Light mode" : "Dark mode");
    }

    @FXML
    private void signOut() {
        session.host().signOut();
    }
}
