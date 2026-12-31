package travelagency;

import java.nio.file.Path;
import java.util.Random;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import travelagency.data.DataException;
import travelagency.data.Database;
import travelagency.model.User;
import travelagency.service.Accounts;
import travelagency.service.Agency;
import travelagency.service.SampleData;
import travelagency.ui.LoginController;
import travelagency.ui.MainController;
import travelagency.ui.Views;

public final class App extends Application {

    /** Set with -Dtravelagency.data=folder to keep the data somewhere else. */
    private static final String DATA_FOLDER_PROPERTY = "travelagency.data";

    private Database database;
    private Accounts accounts;
    private Scene scene;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> showError(error));
        try {
            database = Database.open(dataFile(), new SampleData(new Random())::fill);
        } catch (DataException e) {
            showError(e);
            return;
        }
        accounts = new Accounts(database);

        scene = new Scene(loginView(), 1180, 760);
        scene.getStylesheets().add(Views.stylesheet());
        stage.setScene(scene);
        stage.setTitle("Travel Agency");
        stage.getIcons().add(new Image(Views.resource("images/app-icon.png")));
        stage.setMinWidth(1080);
        stage.setMinHeight(710);
        stage.show();
    }

    @Override
    public void stop() {
        if (database != null) {
            database.close();
        }
    }

    private Parent loginView() {
        return Views.load("login", new LoginController(accounts, this::signedIn));
    }

    private void signedIn(User user) {
        // A new Agency for each session, so nothing from the previous user is left behind.
        Agency agency = new Agency(database);
        agency.loadBookings(user);
        scene.setRoot(Views.load("main",
                new MainController(user, agency, accounts, () -> scene.setRoot(loginView()))));
    }

    private static Path dataFile() {
        String folder = System.getProperty(DATA_FOLDER_PROPERTY);
        Path path = folder == null ? Path.of(System.getProperty("user.home"), ".travel-agency") : Path.of(folder);
        return path.resolve("travel-agency.db");
    }

    private static void showError(Throwable error) {
        System.getLogger(App.class.getName()).log(System.Logger.Level.ERROR, "Unexpected error", error);
        Throwable cause = error;
        while (cause.getCause() != null && !(cause instanceof DataException)) {
            cause = cause.getCause();
        }
        String message = cause instanceof DataException
                ? cause.getMessage() + ". Check that no other copy of the app is open, then try again."
                : "Something unexpected happened. If it keeps happening, restart the app.";
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setTitle("Travel Agency");
        alert.setHeaderText("That didn't work");
        alert.show();
    }
}
