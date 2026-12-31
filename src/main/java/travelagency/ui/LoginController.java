package travelagency.ui;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import travelagency.model.User;
import travelagency.service.Accounts;

/** Signs someone in or, the first time the app runs, creates the first account. */
public final class LoginController {

    private final Accounts accounts;
    private final Consumer<User> onSignedIn;
    private final boolean firstRun;

    @FXML private Region photo;
    @FXML private Label heading;
    @FXML private Label intro;
    @FXML private VBox form;
    @FXML private VBox nameBox;
    @FXML private VBox repeatBox;
    @FXML private TextField nameField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField repeatField;
    @FXML private Label message;
    @FXML private Button submitButton;

    public LoginController(Accounts accounts, Consumer<User> onSignedIn) {
        this.accounts = accounts;
        this.onSignedIn = onSignedIn;
        this.firstRun = accounts.isFirstRun();
    }

    @FXML
    private void initialize() {
        Ui.photo(photo, "flight.jpg", 0);
        Ui.showMessage(message, null);
        Ui.show(nameBox, firstRun);
        Ui.show(repeatBox, firstRun);
        heading.setText(firstRun ? "Create your account" : "Sign in");
        intro.setText(firstRun
                ? "This is the first time the app has run here. Your account is stored on this computer only."
                : "Enter your username and password to continue.");
        submitButton.setText(submitText());

        BooleanBinding incomplete = usernameField.textProperty().isEmpty()
                .or(passwordField.textProperty().isEmpty());
        if (firstRun) {
            incomplete = incomplete.or(nameField.textProperty().isEmpty())
                    .or(repeatField.textProperty().isEmpty());
        }
        submitButton.disableProperty().bind(incomplete);
        Platform.runLater((firstRun ? nameField : usernameField)::requestFocus);
    }

    private String submitText() {
        return firstRun ? "Create account" : "Sign in";
    }

    @FXML
    private void submit() {
        String name = nameField.getText();
        String username = usernameField.getText();
        String password = passwordField.getText();
        String repeated = repeatField.getText();
        Callable<User> work = firstRun
                ? () -> accounts.create(name, username, password, repeated)
                : () -> accounts.signIn(username, password);

        Ui.showMessage(message, null);
        form.setDisable(true);
        submitButton.setText(firstRun ? "Creating account…" : "Signing in…");
        Background.run(work, onSignedIn, problem -> {
            form.setDisable(false);
            submitButton.setText(submitText());
            Ui.showMessage(message, problem);
            passwordField.requestFocus();
            passwordField.selectAll();
        });
    }
}
