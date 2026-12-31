package travelagency.ui;

import java.util.List;
import java.util.concurrent.Callable;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import travelagency.service.Accounts;

public final class AccountController {

    private final Session session;
    private final Accounts accounts;

    @FXML private Label signedInAs;
    @FXML private Node passwordForm;
    @FXML private PasswordField currentPassword;
    @FXML private PasswordField newPassword;
    @FXML private PasswordField repeatPassword;
    @FXML private Label passwordMessage;
    @FXML private Node accountForm;
    @FXML private TextField accountName;
    @FXML private TextField accountUsername;
    @FXML private PasswordField accountPassword;
    @FXML private PasswordField accountRepeat;
    @FXML private Label accountMessage;

    public AccountController(Session session) {
        this.session = session;
        this.accounts = session.accounts();
    }

    @FXML
    private void initialize() {
        signedInAs.setText("Signed in as " + session.user().name() + " (" + session.user().username() + ")");
        Ui.showMessage(passwordMessage, null);
        Ui.showMessage(accountMessage, null);
    }

    @FXML
    private void changePassword() {
        String current = currentPassword.getText();
        String password = newPassword.getText();
        String repeated = repeatPassword.getText();
        submit(passwordForm, passwordMessage, "Password changed.",
                List.of(currentPassword, newPassword, repeatPassword), () -> {
                    accounts.changePassword(session.user(), current, password, repeated);
                    return null;
                });
    }

    @FXML
    private void addAccount() {
        String name = accountName.getText();
        String username = accountUsername.getText();
        String password = accountPassword.getText();
        String repeated = accountRepeat.getText();
        submit(accountForm, accountMessage, "Account created for " + name.strip() + ".",
                List.of(accountName, accountUsername, accountPassword, accountRepeat),
                () -> accounts.create(name, username, password, repeated));
    }

    private void submit(Node form, Label message, String done, List<TextInputControl> fields, Callable<?> work) {
        Ui.showMessage(message, null);
        form.setDisable(true);
        Background.run(work, result -> {
            form.setDisable(false);
            fields.forEach(TextInputControl::clear);
            session.navigator().toast(done);
        }, problem -> {
            form.setDisable(false);
            Ui.showMessage(message, problem);
        });
    }
}
