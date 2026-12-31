package travelagency.ui;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;

/** Shared set-up for the searchable tables. */
final class Tables {

    private Tables() {
    }

    static <S, T> void column(TableColumn<S, T> column, Function<S, T> value) {
        column.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(value.apply(row.getValue())));
    }

    /** For text that may not fit in a narrow window. */
    static <S> void showInFullOnHover(TableColumn<S, String> column) {
        column.setCellFactory(unused -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                setText(empty ? null : text);
                setTooltip(empty || text == null ? null : new Tooltip(text));
            }
        });
    }

    /**
     * Shows the items whose text contains every word in the search field.
     *
     * @return the matching items, for showing a count
     */
    static <S> FilteredList<S> searchable(TableView<S> table, ObservableList<S> items, TextField search,
            Function<S, String> text) {
        FilteredList<S> matches = new FilteredList<>(items);
        search.textProperty().addListener((property, old, wanted) -> {
            String[] words = wanted.strip().toLowerCase(Locale.ROOT).split("\\s+");
            matches.setPredicate(item -> containsAll(text.apply(item).toLowerCase(Locale.ROOT), words));
        });
        SortedList<S> sorted = new SortedList<>(matches);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        return matches;
    }

    static boolean containsAll(String text, String... words) {
        for (String word : words) {
            if (!text.contains(word)) {
                return false;
            }
        }
        return true;
    }

    /** Allows several rows to be selected, double-click to edit, and the Delete key to remove. */
    static <S> void editable(TableView<S> table, Consumer<S> edit, Runnable remove) {
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setRowFactory(view -> {
            TableRow<S> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    edit.accept(row.getItem());
                }
            });
            return row;
        });
        table.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.DELETE && !table.getSelectionModel().isEmpty()) {
                remove.run();
            }
        });
    }
}
