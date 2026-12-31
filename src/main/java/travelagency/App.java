package travelagency;

import java.nio.file.Path;
import java.util.Random;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import travelagency.data.Backups;
import travelagency.data.DataException;
import travelagency.data.Database;
import travelagency.data.SettingStore;
import travelagency.model.User;
import travelagency.service.Accounts;
import travelagency.service.Agency;
import travelagency.service.SampleData;
import travelagency.ui.Host;
import travelagency.ui.LoginController;
import travelagency.ui.MainController;
import travelagency.ui.Views;

public final class App extends Application implements Host {

    /** Set with -Dtravelagency.data=folder to keep the data somewhere else. */
    private static final String DATA_FOLDER_PROPERTY = "travelagency.data";
    private static final String DARK_SETTING = "dark";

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
            openDatabase();
        } catch (DataException e) {
            showError(e);
            return;
        }
        scene = new Scene(loginView(null), 1280, 800);
        applyTheme();
        stage.setScene(scene);
        stage.setTitle("Travel Agency");
        stage.getIcons().add(new Image(Views.resource("images/app-icon.png")));
        stage.setMinWidth(1200);
        stage.setMinHeight(710);
        stage.show();
    }

    @Override
    public void stop() {
        if (database != null) {
            database.close();
        }
    }

    private void openDatabase() {
        database = Database.open(dataFile(), new SampleData(new Random())::fill);
        accounts = new Accounts(database);
    }

    private Parent loginView(String notice) {
        return Views.load("login", new LoginController(accounts, this::signedIn, notice));
    }

    private void signedIn(User user) {
        // A new Agency for each session, so nothing from the previous user is left behind.
        scene.setRoot(Views.load("main", new MainController(user, new Agency(database, user), accounts, this)));
    }

    private static Path dataFile() {
        String folder = System.getProperty(DATA_FOLDER_PROPERTY);
        Path path = folder == null ? Path.of(System.getProperty("user.home"), ".travel-agency") : Path.of(folder);
        return path.resolve("travel-agency.db");
    }

    // Host

    @Override
    public void signOut() {
        scene.setRoot(loginView(null));
    }

    @Override
    public boolean isDark() {
        return new SettingStore(database).get(DARK_SETTING).map(Boolean::parseBoolean).orElse(false);
    }

    @Override
    public void setDark(boolean dark) {
        new SettingStore(database).set(DARK_SETTING, Boolean.toString(dark));
        applyTheme();
    }

    private void applyTheme() {
        scene.getStylesheets().setAll(Views.stylesheets(isDark()));
    }

    @Override
    public void openFile(Path file) {
        getHostServices().showDocument(file.toUri().toString());
    }

    @Override
    public void backUp(Path file) {
        if (file.toAbsolutePath().equals(dataFile().toAbsolutePath())) {
            throw new DataException("That is the file the app is using. Choose another name", null);
        }
        database.copyTo(file);
    }

    @Override
    public void restore(Path file) {
        // Everything that can go wrong with the backup is checked before the current data is closed.
        Path prepared = Backups.prepare(file, dataFile());
        database.close();
        try {
            Backups.replace(prepared, dataFile());
        } finally {
            openDatabase();
        }
        applyTheme();
        scene.setRoot(loginView("Your backup has been restored. Sign in with an account from it."));
    }

    private static void showError(Throwable error) {
        System.getLogger(App.class.getName()).log(System.Logger.Level.ERROR, "Unexpected error", error);
        Throwable cause = error;
        while (cause.getCause() != null && !(cause instanceof DataException)) {
            cause = cause.getCause();
        }
        String message = cause instanceof DataException
                ? cause.getMessage() + ". If this keeps happening, check that no other copy of the app is open."
                : "Something unexpected happened. If it keeps happening, restart the app.";
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setTitle("Travel Agency");
        alert.setHeaderText("That didn't work");
        alert.show();
    }
}
