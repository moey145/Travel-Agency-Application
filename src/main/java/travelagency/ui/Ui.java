package travelagency.ui;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;

/** Small building blocks shared by the pages. */
final class Ui {

    private Ui() {
    }

    static Label label(String text, String... styles) {
        Label label = new Label(text);
        label.getStyleClass().addAll(styles);
        return label;
    }

    /** An icon drawn by the stylesheet, for example "flights". */
    static Region icon(String name) {
        Region icon = new Region();
        icon.getStyleClass().addAll("icon", "icon-" + name);
        return icon;
    }

    static Button iconButton(String icon, String description, Runnable action) {
        Button button = new Button(null, icon(icon));
        button.getStyleClass().add("icon-button");
        button.setAccessibleText(description);
        button.setTooltip(new Tooltip(description));
        button.setOnAction(event -> action.run());
        return button;
    }

    /** Shows or hides a node, giving its space back when hidden. */
    static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /** Shows a message under a form, or hides it when the message is null. */
    static void showMessage(Label label, String message) {
        label.setText(message);
        show(label, message != null);
    }

    /** Fills a region with a photo, cropped to fit, with rounded corners. */
    static void photo(Region region, String file, double radius) {
        Image image = new Image(Views.resource("images/" + file));
        region.setBackground(new Background(new BackgroundImage(image,
                BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT, BackgroundPosition.CENTER,
                new BackgroundSize(1, 1, true, true, false, true))));
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(region.widthProperty());
        clip.heightProperty().bind(region.heightProperty());
        clip.setArcWidth(radius * 2);
        clip.setArcHeight(radius * 2);
        region.setClip(clip);
    }

    /** Makes two buttons work as a switch, where one is always on. */
    static void exclusive(ToggleButton first, ToggleButton second, Runnable onChange) {
        ToggleGroup group = new ToggleGroup();
        group.getToggles().setAll(first, second);
        first.setSelected(true);
        group.selectedToggleProperty().addListener((property, old, selected) -> {
            if (selected == null) {
                group.selectToggle(old);
            } else if (old != null) {
                onChange.run();
            }
        });
    }

    /**
     * Asks a question with two answers. Returns true if the action was chosen.
     *
     * @param isRisky whether the action loses something, which makes its button red
     */
    static boolean confirm(Window owner, String question, String detail, String action, String dismiss,
            boolean isRisky) {
        ButtonType yes = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType(dismiss, ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.NONE, detail, yes, no);
        alert.initOwner(owner);
        alert.setTitle("Travel Agency");
        alert.setHeaderText(question);
        alert.getDialogPane().getStylesheets().setAll(owner.getScene().getStylesheets());
        alert.getDialogPane().lookupButton(yes).getStyleClass().add(isRisky ? "danger" : "primary");
        return alert.showAndWait().filter(yes::equals).isPresent();
    }

    static String count(long number, String singular, String plural) {
        return number + " " + (number == 1 ? singular : plural);
    }
}
