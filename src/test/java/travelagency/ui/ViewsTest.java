package travelagency.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import travelagency.data.Database;
import travelagency.data.UserStore;
import travelagency.model.Booking;
import travelagency.model.Customer;
import travelagency.model.Destination;
import travelagency.model.Role;
import travelagency.model.User;
import travelagency.service.Accounts;
import travelagency.service.Agency;
import travelagency.service.FlightForm;
import travelagency.service.SampleData;
import travelagency.service.ValidationException;

/** Loads the real screens, without showing a window, and uses them. */
class ViewsTest {

    private Database database;
    private Agency agency;
    private User user;
    private Customer ana;
    private MainController main;
    private Parent root;

    @BeforeAll
    static void startJavaFx() throws Exception {
        CompletableFuture<Void> started = new CompletableFuture<>();
        Platform.startup(() -> started.complete(null));
        started.get(30, TimeUnit.SECONDS);
        Platform.setImplicitExit(false);
    }

    @BeforeEach
    void open() throws Exception {
        database = Database.inMemory(new SampleData(new Random(1))::fill);
        user = new UserStore(database).add("Sam", "sam", "unused", Role.ADMIN, false);
        agency = new Agency(database, user);
        ana = agency.addCustomer("Ana Silva", "ana@example.com", "", "");
        onFx(() -> {
            main = new MainController(user, agency, new Accounts(database), new FakeHost());
            root = Views.load("main", main);
            new Scene(root, 1180, 760).getStylesheets().setAll(Views.stylesheets(true));
            return null;
        });
    }

    @AfterEach
    void close() {
        database.close();
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(work.call());
            } catch (Throwable e) {
                result.completeExceptionally(e);
            }
        });
        return result.get(30, TimeUnit.SECONDS);
    }

    @SuppressWarnings("unchecked")
    private <T> T find(String id) {
        root.applyCss();
        root.layout();
        return (T) root.lookup("#" + id);
    }

    @Test
    void everyPageOpens() throws Exception {
        onFx(() -> {
            for (Page page : Page.values()) {
                main.open(page);
                root.applyCss();
                root.layout();
            }
            Views.load("login", new LoginController(new Accounts(database), signedIn -> { }, null));
            return null;
        });
    }

    @Test
    void theFirstPersonCreatesAnAccountAndCanThenSignIn() throws Exception {
        try (Database empty = Database.inMemory(db -> { })) {
            Accounts accounts = new Accounts(empty);
            User created = submitLogin(accounts, "Create account");
            User signedIn = submitLogin(accounts, "Sign in");
            assertEquals(created, signedIn);
        }
    }

    /** Fills in the sign-in screen, presses its button and waits for the result. */
    private User submitLogin(Accounts accounts, String expectedButton) throws Exception {
        CompletableFuture<User> result = new CompletableFuture<>();
        onFx(() -> {
            root = Views.load("login", new LoginController(accounts, result::complete, null));
            new Scene(root);
            this.<TextField>find("nameField").setText("Sam Lee");
            this.<TextField>find("usernameField").setText("sam");
            this.<TextField>find("passwordField").setText("correct horse");
            this.<TextField>find("repeatField").setText("correct horse");
            Button submit = find("submitButton");
            assertEquals(expectedButton, submit.getText());
            submit.fire();
            return null;
        });
        return result.get(30, TimeUnit.SECONDS);
    }

    @Test
    void searchNarrowsTheFlightsTable() throws Exception {
        onFx(() -> {
            main.open(Page.FLIGHTS);
            TableView<?> table = find("table");
            assertEquals(agency.flights().size(), table.getItems().size());
            this.<TextField>find("search").setText("france PERU");
            assertEquals(4, table.getItems().size());
            assertEquals("4 flights", this.<Label>find("count").getText());
            return null;
        });
    }

    @Test
    void aBadFlightShowsAMessageAndAGoodOneIsAdded() throws Exception {
        onFx(() -> {
            int before = agency.flights().size();
            main.startFlight("France", "Peru");
            this.<TextField>find("airlineField").setText("Qantas");
            this.<TextField>find("numberField").setText("5000");
            this.<TextField>find("priceField").setText("-1");
            this.<TextField>find("departsField").setText("9:40");
            this.<TextField>find("arrivesField").setText("14:20");
            this.<Button>find("saveButton").fire();
            assertTrue(this.<Label>find("message").isVisible());
            assertEquals(before, agency.flights().size());

            this.<TextField>find("priceField").setText("1,500");
            this.<Button>find("saveButton").fire();
            assertFalse(this.<Label>find("message").isVisible());
            assertEquals(before + 1, agency.flights().size());
            return null;
        });
    }

    @Test
    void rowsCanBeRemovedWhetherOrNotOneIsBeingEdited() throws Exception {
        onFx(() -> {
            Session session = new Session(user, agency, new Accounts(database), main, new FakeHost());
            DestinationsController destinations = new DestinationsController(session);
            root = Views.load("destinations", destinations);
            new Scene(root);
            destinations.removeConfirmed(List.of(agency.destinations().getFirst()));
            this.<TableView<?>>find("table").getSelectionModel().select(0);
            this.<Button>find("editButton").fire();
            assertEquals("Edit destination", this.<Label>find("formTitle").getText());
            destinations.removeConfirmed(List.of(agency.destinations().getFirst()));
            assertEquals("Add a destination", this.<Label>find("formTitle").getText());

            FlightsController flights = new FlightsController(session);
            root = Views.load("flights", flights);
            new Scene(root);
            flights.removeConfirmed(List.of(agency.flights().getFirst()));
            this.<TableView<?>>find("table").getSelectionModel().select(0);
            this.<Button>find("editButton").fire();
            assertEquals("Edit flight", this.<Label>find("formTitle").getText());
            flights.removeConfirmed(List.of(agency.flights().getFirst()));
            assertEquals("Add a flight", this.<Label>find("formTitle").getText());
            return null;
        });
    }

    /** Adds two stops in different countries that have a daily flight between them. */
    private void planTwoStops() throws ValidationException {
        agency.addFlight(new FlightForm("Test Air", "1", "50", "France", "Peru", "09:00", "15:00", 0,
                EnumSet.allOf(DayOfWeek.class)));
        main.open(Page.PLANNER);
        ListView<Destination> destinations = find("destinations");
        for (String name : List.of("Eiffel Tower", "Machu Picchu")) {
            destinations.getSelectionModel().select(agency.destinations().stream()
                    .filter(destination -> destination.name().equals(name)).findFirst().orElseThrow());
            this.<Button>find("addButton").fire();
        }
    }

    @Test
    void aTripCanBePlannedBookedChangedAndCopied() throws Exception {
        onFx(() -> {
            planTwoStops();
            Button book = find("bookButton");
            assertFalse(book.isDisabled());
            book.fire();
            assertTrue(agency.bookings().isEmpty(), "a trip needs a customer");

            this.<CustomerField>find("customerField").select(ana);
            book.fire();
            Booking booking = agency.bookings().getFirst();
            assertEquals(ana, booking.customer());
            assertEquals("Eiffel Tower to Machu Picchu", this.<Label>find("name").getText());

            main.changeTrip(booking);
            assertEquals("Change Eiffel Tower to Machu Picchu", this.<Label>find("title").getText());
            this.<Button>find("trip-more-0").fire();
            this.<Button>find("bookButton").fire();
            assertEquals(1, agency.bookings().size());
            assertEquals(3, agency.bookings().getFirst().stops().getFirst().nights());

            main.copyTrip(agency.bookings().getFirst());
            assertEquals("Plan a trip", this.<Label>find("title").getText());
            this.<CustomerField>find("customerField").select(ana);
            this.<Button>find("bookButton").fire();
            assertEquals(2, agency.bookings().size());
            return null;
        });
    }

    @Test
    void anotherFlightCanBeChosen() throws Exception {
        onFx(() -> {
            planTwoStops();
            agency.addFlight(new FlightForm("Dear Air", "2", "999", "France", "Peru", "10:00", "16:00", 0,
                    EnumSet.allOf(DayOfWeek.class)));
            assertEquals("$50.00", this.<Label>find("total").getText());
            MenuButton menu = find("trip-flight-1");
            menu.getItems().stream().filter(item -> item.getText().contains("Dear Air 2"))
                    .findFirst().orElseThrow().fire();
            assertEquals("$999.00", this.<Label>find("total").getText());
            this.<MenuButton>find("trip-flight-1").getItems().getFirst().fire();
            assertEquals("$50.00", this.<Label>find("total").getText());
            return null;
        });
    }

    @Test
    void thePlannerReactsWhenFlightsDisappear() throws Exception {
        onFx(() -> {
            planTwoStops();
            agency.removeFlights(agency.flights());
            assertTrue(this.<Button>find("bookButton").isDisabled());
            assertEquals("1 problem to fix", this.<Label>find("status").getText());
            return null;
        });
    }

    @Test
    void staffDoNotSeeAdminControls() throws Exception {
        onFx(() -> {
            User kim = new UserStore(database).add("Kim", "kim", "unused", Role.STAFF, false);
            root = Views.load("main", main = new MainController(kim, new Agency(database, kim),
                    new Accounts(database), new FakeHost()));
            new Scene(root);
            main.open(Page.FLIGHTS);
            assertFalse(this.<Node>find("formCard").isVisible());
            assertFalse(this.<Node>find("tableActions").isVisible());
            main.open(Page.DESTINATIONS);
            assertFalse(this.<Node>find("formCard").isVisible());
            main.open(Page.SETTINGS);
            assertFalse(this.<Node>find("peopleCard").isVisible());
            assertFalse(this.<Node>find("backupCard").isVisible());
            assertTrue(this.<Node>find("passwordForm").isVisible());
            return null;
        });
    }

    @Test
    void aTemporaryPasswordMustBeReplacedAtSignIn() throws Exception {
        Accounts accounts = new Accounts(database);
        String temporary = accounts.add(user, "Kim", "kim", Role.STAFF).password();
        CompletableFuture<User> signedIn = new CompletableFuture<>();
        onFx(() -> {
            root = Views.load("login", new LoginController(accounts, signedIn::complete, null));
            new Scene(root);
            this.<TextField>find("usernameField").setText("kim");
            this.<TextField>find("passwordField").setText(temporary);
            this.<Button>find("submitButton").fire();
            return null;
        });
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (!onFx(() -> this.<Label>find("heading").getText().equals("Choose a password"))) {
            assertTrue(System.nanoTime() < deadline, "the new password form never appeared");
            Thread.sleep(50);
        }
        assertFalse(signedIn.isDone());
        onFx(() -> {
            this.<TextField>find("passwordField").setText("my own words");
            this.<TextField>find("repeatField").setText("my own words");
            this.<Button>find("submitButton").fire();
            return null;
        });
        assertFalse(signedIn.get(30, TimeUnit.SECONDS).mustChangePassword());
    }

    /** Stands in for the app window. */
    private static final class FakeHost implements Host {
        @Override
        public void signOut() {
        }

        @Override
        public boolean isDark() {
            return false;
        }

        @Override
        public void setDark(boolean dark) {
        }

        @Override
        public void openFile(Path file) {
        }

        @Override
        public void backUp(Path file) {
        }

        @Override
        public void restore(Path file) {
        }
    }
}
