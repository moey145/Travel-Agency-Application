package travelagency.ui;

import java.util.List;
import javafx.geometry.Side;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import travelagency.model.Countries;

/** A text field that suggests country names while typing. */
public final class CountryField extends TextField {

    private static final int MAX_SUGGESTIONS = 6;

    private final ContextMenu suggestions = new ContextMenu();
    private boolean choosing;

    public CountryField() {
        textProperty().addListener((property, old, text) -> suggest(text));
        focusedProperty().addListener((property, old, focused) -> {
            if (!focused) {
                suggestions.hide();
                // Tidy up what was typed, for example "peru" becomes "Peru".
                Countries.find(getText()).ifPresent(this::choose);
            }
        });
    }

    private void suggest(String text) {
        if (choosing || !isFocused() || text == null) {
            return;
        }
        List<String> matches = Countries.suggest(text, MAX_SUGGESTIONS);
        if (matches.isEmpty() || matches.getFirst().equals(text)) {
            suggestions.hide();
            return;
        }
        suggestions.getItems().setAll(matches.stream().map(this::item).toList());
        if (!suggestions.isShowing()) {
            suggestions.show(this, Side.BOTTOM, 0, 4);
        }
    }

    private MenuItem item(String country) {
        MenuItem item = new MenuItem(country);
        item.setOnAction(event -> choose(country));
        return item;
    }

    private void choose(String country) {
        choosing = true;
        setText(country);
        positionCaret(country.length());
        choosing = false;
    }
}
