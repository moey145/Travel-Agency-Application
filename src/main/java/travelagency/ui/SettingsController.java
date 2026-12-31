package travelagency.ui;

import java.io.File;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import travelagency.data.DataException;
import travelagency.model.Role;
import travelagency.model.User;
import travelagency.service.Accounts;
import travelagency.service.ValidationException;

/** Passwords for everyone, and people and backups for admins. */
public final class SettingsController {

    private static final FileChooser.ExtensionFilter BACKUP_FILES =
            new FileChooser.ExtensionFilter("Travel Agency backup", "*.db", "*.backup");

    private final Session session;
    private final Accounts accounts;
    private String temporaryPassword;

    @FXML private Label signedInAs;
    @FXML private Node passwordForm;
    @FXML private PasswordField currentPassword;
    @FXML private PasswordField newPassword;
    @FXML private PasswordField repeatPassword;
    @FXML private Label passwordMessage;
    @FXML private Node backupCard;
    @FXML private Label backupMessage;
    @FXML private Node peopleCard;
    @FXML private VBox people;
    @FXML private Node personForm;
    @FXML private TextField personName;
    @FXML private TextField personUsername;
    @FXML private ComboBox<Role> personRole;
    @FXML private Label personMessage;
    @FXML private Node temporaryBox;
    @FXML private Label temporaryText;
    @FXML private Label temporaryLabel;

    public SettingsController(Session session) {
        this.session = session;
        this.accounts = session.accounts();
    }

    @FXML
    private void initialize() {
        User user = session.user();
        signedInAs.setText("Signed in as " + user.name() + " (" + user.username() + ", "
                + user.role().toString().toLowerCase(Locale.ROOT) + ")");
        Ui.showMessage(passwordMessage, null);
        Ui.showMessage(backupMessage, null);
        Ui.showMessage(personMessage, null);
        Ui.show(temporaryBox, false);
        Ui.show(backupCard, user.isAdmin());
        Ui.show(peopleCard, user.isAdmin());
        personRole.getItems().setAll(Role.STAFF, Role.ADMIN);
        personRole.setValue(Role.STAFF);
        if (user.isAdmin()) {
            showPeople();
        }
    }

    // Password

    @FXML
    private void changePassword() {
        String current = currentPassword.getText();
        String password = newPassword.getText();
        String repeated = repeatPassword.getText();
        submit(passwordForm, passwordMessage,
                () -> accounts.changePassword(session.user(), current, password, repeated), changed -> {
                    List.of(currentPassword, newPassword, repeatPassword).forEach(TextInputControl::clear);
                    session.navigator().toast("Password changed.");
                });
    }

    private static <T> void submit(Node form, Label message, Callable<T> work, Consumer<T> onDone) {
        Ui.showMessage(message, null);
        form.setDisable(true);
        Background.run(work, result -> {
            form.setDisable(false);
            onDone.accept(result);
        }, problem -> {
            form.setDisable(false);
            Ui.showMessage(message, problem);
        });
    }

    // People

    private void showPeople() {
        people.getChildren().setAll(accounts.people().stream().map(this::personRow).toList());
    }

    private Node personRow(User person) {
        boolean isSelf = person.id() == session.user().id();
        VBox text = new VBox(1, Ui.label(person.name() + (isSelf ? " (you)" : ""), "strong"),
                Ui.label(person.username(), "muted"));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(8, text);
        row.getStyleClass().add("list-row");
        if (isSelf) {
            row.getChildren().add(Ui.label(person.role().toString(), "muted"));
            return row;
        }

        ComboBox<Role> role = new ComboBox<>();
        role.getItems().setAll(Role.values());
        role.setValue(person.role());
        role.setAccessibleText("Role of " + person.name());
        role.setOnAction(event -> change(() -> accounts.setRole(session.user(), person, role.getValue()),
                person.name() + " is now " + (role.getValue() == Role.ADMIN ? "an admin." : "a staff member.")));
        Button reset = new Button("Reset password");
        reset.setOnAction(event -> resetPassword(person));
        Button remove = Ui.iconButton("remove", "Remove " + person.name(), () -> remove(person));
        for (Region control : List.of(role, reset, remove)) {
            control.setMinWidth(Region.USE_PREF_SIZE);
        }
        row.getChildren().addAll(role, reset, remove);
        return row;
    }

    /** Something an admin does that may be refused. */
    @FunctionalInterface
    private interface AdminAction {
        void run() throws ValidationException;
    }

    private void change(AdminAction action, String done) {
        try {
            action.run();
            session.navigator().toast(done);
        } catch (ValidationException e) {
            session.navigator().toast(e.getMessage());
        }
        showPeople();
    }

    private void resetPassword(User person) {
        if (Ui.confirm(people.getScene().getWindow(), "Reset " + person.name() + "'s password?",
                "Their current password will stop working. You'll get a temporary one to give them.",
                "Reset password", "Leave it", true)) {
            submit(peopleCard, personMessage, () -> accounts.resetPassword(session.user(), person),
                    this::showTemporaryPassword);
        }
    }

    private void remove(User person) {
        if (Ui.confirm(people.getScene().getWindow(), "Remove " + person.name() + "?",
                "They won't be able to sign in. Trips they booked are kept.", "Remove", "Keep", true)) {
            change(() -> accounts.remove(session.user(), person), "Removed " + person.name() + ".");
        }
    }

    @FXML
    private void addPerson() {
        String name = personName.getText();
        String username = personUsername.getText();
        Role role = personRole.getValue();
        submit(personForm, personMessage, () -> accounts.add(session.user(), name, username, role), added -> {
            personName.clear();
            personUsername.clear();
            showPeople();
            showTemporaryPassword(added);
        });
    }

    private void showTemporaryPassword(Accounts.TemporaryPassword created) {
        temporaryPassword = created.password();
        temporaryText.setText("Give " + created.user().name() + " this temporary password. It won't be shown "
                + "again, and they'll choose their own when they sign in.");
        temporaryLabel.setText(temporaryPassword);
        Ui.show(temporaryBox, true);
    }

    @FXML
    private void copyTemporaryPassword() {
        ClipboardContent content = new ClipboardContent();
        content.putString(temporaryPassword);
        Clipboard.getSystemClipboard().setContent(content);
        session.navigator().toast("Copied.");
    }

    @FXML
    private void hideTemporaryPassword() {
        temporaryPassword = null;
        temporaryLabel.setText("");
        Ui.show(temporaryBox, false);
    }

    // Backups

    @FXML
    private void backUp() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save a backup");
        chooser.setInitialFileName("travel-agency-" + LocalDate.now() + ".db");
        chooser.getExtensionFilters().add(BACKUP_FILES);
        File file = chooser.showSaveDialog(people.getScene().getWindow());
        if (file != null) {
            runBackup(() -> {
                session.host().backUp(file.toPath());
                session.navigator().toast("Saved " + file.getName() + ".");
            });
        }
    }

    @FXML
    private void restore() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a backup");
        chooser.getExtensionFilters().add(BACKUP_FILES);
        File file = chooser.showOpenDialog(people.getScene().getWindow());
        if (file != null && Ui.confirm(people.getScene().getWindow(), "Restore " + file.getName() + "?",
                "This replaces everything in the app, including accounts, and signs you out. "
                        + "A copy of the current data is kept.", "Restore", "Keep current data", true)) {
            runBackup(() -> session.host().restore(file.toPath()));
        }
    }

    private void runBackup(Runnable work) {
        Ui.showMessage(backupMessage, null);
        try {
            work.run();
        } catch (DataException e) {
            Ui.showMessage(backupMessage, e.getMessage() + ".");
        }
    }
}
