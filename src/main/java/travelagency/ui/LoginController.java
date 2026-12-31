package travelagency.ui;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import travelagency.model.User;
import travelagency.service.Accounts;

/**
 * Signs someone in. The first time the app runs it creates the first account instead, and someone
 * with a temporary password has to choose their own before going on.
 */
public final class LoginController {

    private enum Mode {
        FIRST_ACCOUNT("Create your account",
                "This is the first time the app has run here. Your account is stored on this computer only.",
                "Create account", "Creating account…"),
        SIGN_IN("Sign in", "Enter your username and password to continue.", "Sign in", "Signing in…"),
        NEW_PASSWORD("Choose a password", "Yours was set by an admin. Choose one only you know.",
                "Save and continue", "Saving…");

        private final String heading;
        private final String intro;
        private final String action;
        private final String working;

        Mode(String heading, String intro, String action, String working) {
            this.heading = heading;
            this.intro = intro;
            this.action = action;
            this.working = working;
        }
    }

    private final Accounts accounts;
    private final Consumer<User> onSignedIn;
    private final String notice;
    private final BooleanProperty incomplete = new SimpleBooleanProperty();
    private Mode mode;
    private User newcomer;
    private String temporaryPassword;

    @FXML private Region photo;
    @FXML private Label heading;
    @FXML private Label intro;
    @FXML private Label noticeLabel;
    @FXML private VBox form;
    @FXML private VBox nameBox;
    @FXML private VBox usernameBox;
    @FXML private VBox repeatBox;
    @FXML private TextField nameField;
    @FXML private TextField usernameField;
    @FXML private Label passwordLabel;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField repeatField;
    @FXML private Label message;
    @FXML private Button submitButton;

    /**
     * @param notice something to tell the user above the form, or null
     */
    public LoginController(Accounts accounts, Consumer<User> onSignedIn, String notice) {
        this.accounts = accounts;
        this.onSignedIn = onSignedIn;
        this.notice = notice;
    }

    @FXML
    private void initialize() {
        Ui.photo(photo, "flight.jpg", 0);
        Ui.showMessage(noticeLabel, notice);
        submitButton.disableProperty().bind(incomplete);
        show(accounts.isFirstRun() ? Mode.FIRST_ACCOUNT : Mode.SIGN_IN);
    }

    private void show(Mode shown) {
        mode = shown;
        boolean signingIn = mode == Mode.SIGN_IN;
        heading.setText(mode.heading);
        intro.setText(mode.intro);
        submitButton.setText(mode.action);
        passwordLabel.setText(mode == Mode.NEW_PASSWORD ? "New password" : "Password");
        Ui.show(nameBox, mode == Mode.FIRST_ACCOUNT);
        Ui.show(usernameBox, mode != Mode.NEW_PASSWORD);
        Ui.show(repeatBox, !signingIn);
        Ui.showMessage(message, null);

        BooleanBinding missing = passwordField.textProperty().isEmpty();
        if (mode != Mode.NEW_PASSWORD) {
            missing = missing.or(usernameField.textProperty().isEmpty());
        }
        if (mode == Mode.FIRST_ACCOUNT) {
            missing = missing.or(nameField.textProperty().isEmpty());
        }
        if (!signingIn) {
            missing = missing.or(repeatField.textProperty().isEmpty());
        }
        incomplete.bind(missing);
        TextField first = switch (mode) {
            case FIRST_ACCOUNT -> nameField;
            case SIGN_IN -> usernameField;
            case NEW_PASSWORD -> passwordField;
        };
        Platform.runLater(first::requestFocus);
    }

    @FXML
    private void submit() {
        String name = nameField.getText();
        String username = usernameField.getText();
        String password = passwordField.getText();
        String repeated = repeatField.getText();
        Callable<User> work = switch (mode) {
            case FIRST_ACCOUNT -> () -> accounts.createFirst(name, username, password, repeated);
            case SIGN_IN -> () -> accounts.signIn(username, password);
            case NEW_PASSWORD -> () -> accounts.changePassword(newcomer, temporaryPassword, password, repeated);
        };

        Ui.showMessage(message, null);
        form.setDisable(true);
        submitButton.setText(mode.working);
        Background.run(work, user -> accepted(user, password), problem -> {
            form.setDisable(false);
            submitButton.setText(mode.action);
            Ui.showMessage(message, problem);
            passwordField.requestFocus();
            passwordField.selectAll();
        });
    }

    private void accepted(User user, String password) {
        if (!user.mustChangePassword()) {
            onSignedIn.accept(user);
            return;
        }
        newcomer = user;
        temporaryPassword = password;
        passwordField.clear();
        repeatField.clear();
        form.setDisable(false);
        show(Mode.NEW_PASSWORD);
    }
}
