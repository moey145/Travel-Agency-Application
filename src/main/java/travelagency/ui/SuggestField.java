package travelagency.ui;

import java.util.List;
import java.util.Optional;
import javafx.geometry.Side;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;

/** A text field that suggests values while typing. */
abstract class SuggestField extends TextField {

    static final int MAX_SUGGESTIONS = 6;

    /** One line in the list of suggestions, and what happens when it is chosen. */
    record Suggestion(String label, Runnable choose) {
    }

    private final ContextMenu menu = new ContextMenu();
    private boolean choosing;

    SuggestField() {
        textProperty().addListener((property, old, text) -> suggest(text));
        focusedProperty().addListener((property, old, focused) -> {
            if (!focused) {
                menu.hide();
                tidy(getText()).ifPresent(this::choose);
            }
        });
    }

    abstract List<Suggestion> suggestions(String text);

    /** The proper form of what was typed, for example "Peru" for "peru". */
    abstract Optional<String> tidy(String text);

    /** Fills in a value without suggesting anything. */
    final void choose(String text) {
        choosing = true;
        setText(text);
        positionCaret(text.length());
        choosing = false;
        menu.hide();
    }

    private void suggest(String text) {
        if (choosing || !isFocused() || text == null) {
            return;
        }
        List<Suggestion> found = suggestions(text);
        if (found.isEmpty() || found.getFirst().label().equals(text)) {
            menu.hide();
            return;
        }
        menu.getItems().setAll(found.stream().map(SuggestField::item).toList());
        if (!menu.isShowing()) {
            menu.show(this, Side.BOTTOM, 0, 4);
        }
    }

    private static MenuItem item(Suggestion suggestion) {
        MenuItem item = new MenuItem(suggestion.label());
        item.setMnemonicParsing(false);
        item.setOnAction(event -> suggestion.choose().run());
        return item;
    }
}
