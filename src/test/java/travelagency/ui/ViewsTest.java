package travelagency.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import travelagency.data.Database;
import travelagency.data.UserStore;
import travelagency.model.User;
import travelagency.service.Accounts;
import travelagency.service.Agency;
import travelagency.service.SampleData;

/** Loads the real screens, without showing a window, and uses them. */
class ViewsTest {

    private Database database;
    private Agency agency;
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
        User user = new UserStore(database).add("Sam", "sam", "unused");
        agency = new Agency(database);
        onFx(() -> {
            main = new MainController(user, agency, new Accounts(database), () -> { });
            root = Views.load("main", main);
            new Scene(root, 1180, 760).getStylesheets().add(Views.stylesheet());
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
            Views.load("login", new LoginController(new Accounts(database), user -> { }));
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
            root = Views.load("login", new LoginController(accounts, result::complete));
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
            assertEquals(2, table.getItems().size());
            assertEquals("2 flights", this.<Label>find("count").getText());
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
            Session session = new Session(new User(1, "Sam", "sam"), agency, new Accounts(database), main);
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

    @Test
    void aTripCanBePlannedAndBooked() throws Exception {
        onFx(() -> {
            main.open(Page.PLANNER);
            ListView<?> destinations = find("destinations");
            Button add = find("addButton");
            Button book = find("bookButton");
            destinations.getSelectionModel().select(0);
            add.fire();
            assertTrue(book.isDisabled());
            destinations.getSelectionModel().select(1);
            add.fire();
            assertFalse(book.isDisabled());
            book.fire();
            assertEquals(1, agency.bookings().size());
            assertEquals(agency.bookings().getFirst().name(), this.<Label>find("name").getText());
            return null;
        });
    }

    @Test
    void thePlannerReactsWhenAFlightDisappears() throws Exception {
        onFx(() -> {
            main.open(Page.PLANNER);
            ListView<?> destinations = find("destinations");
            for (int i = 0; i < 2; i++) {
                destinations.getSelectionModel().select(i);
                this.<Button>find("addButton").fire();
            }
            agency.removeFlights(agency.flights());
            assertTrue(this.<Button>find("bookButton").isDisabled());
            assertEquals("1 flight missing", this.<Label>find("status").getText());
            return null;
        });
    }
}
