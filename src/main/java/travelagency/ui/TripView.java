package travelagency.ui;

import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import travelagency.model.Booking;
import travelagency.model.Dates;
import travelagency.model.Schedule;

/** The rows that make up a trip, shared by the planner and the booked trips page. */
final class TripView {

    private TripView() {
    }

    static HBox stop(int number, String name, String detail, Node... controls) {
        VBox text = new VBox(1, Ui.label(name, "strong"), Ui.label(detail, "muted"));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(12, Ui.label(Integer.toString(number), "stop-number"), text);
        row.getChildren().addAll(controls);
        row.getStyleClass().add("stop-row");
        return row;
    }

    static HBox leg(String icon, String title, String detail, Node... controls) {
        VBox text = new VBox(1, Ui.label(title));
        if (detail != null) {
            text.getChildren().add(Ui.label(detail, "muted"));
        }
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(10, Ui.icon(icon), text);
        row.getChildren().addAll(controls);
        row.getStyleClass().add("leg-row");
        return row;
    }

    /** A label that never gets cut short. */
    static Label price(String text) {
        Label label = Ui.label(text, "price");
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
    }

    static List<Node> days(List<Booking.Stop> stops) {
        List<Schedule.Day> days = Schedule.of(stops);
        if (days.isEmpty()) {
            return List.of(Ui.label("This trip was booked without dates.", "muted"));
        }
        return days.stream().map(TripView::day).toList();
    }

    private static Node day(Schedule.Day day) {
        Label date = Ui.label(Dates.shortDate(day.date()), "strong");
        date.setMinWidth(90);
        VBox events = new VBox(3);
        day.events().forEach(event -> events.getChildren().add(Ui.label(event)));
        HBox row = new HBox(12, date, events);
        row.getStyleClass().add("day-row");
        return row;
    }
}
