package travelagency.ui;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import travelagency.model.Booking;
import travelagency.model.Dates;
import travelagency.model.Money;
import travelagency.service.Agency;

public final class DashboardController {

    private static final int RECENT_TRIPS = 5;
    private static final int CHART_MONTHS = 6;

    private final Session session;

    @FXML private StackPane hero;
    @FXML private Label greeting;
    @FXML private Label upcomingCount;
    @FXML private Label customerCount;
    @FXML private Label destinationCount;
    @FXML private Label flightCount;
    @FXML private BarChart tripsChart;
    @FXML private BarChart salesChart;
    @FXML private VBox recentTrips;
    @FXML private VBox noTrips;

    public DashboardController(Session session) {
        this.session = session;
    }

    @FXML
    private void initialize() {
        Agency agency = session.agency();
        Ui.photo(hero, "agency.jpg", 12);
        greeting.setText("Welcome, " + session.user().name());
        customerCount.textProperty().bind(Bindings.size(agency.customers()).asString());
        destinationCount.textProperty().bind(Bindings.size(agency.destinations()).asString());
        flightCount.textProperty().bind(Bindings.size(agency.flights()).asString());
        agency.bookings().addListener((ListChangeListener<Booking>) change -> showBookings());
        showBookings();
    }

    private void showBookings() {
        List<Booking> bookings = session.agency().bookings();
        LocalDate today = LocalDate.now();
        upcomingCount.setText(Long.toString(bookings.stream()
                .filter(booking -> booking.starts() != null && !booking.starts().isBefore(today))
                .count()));
        showCharts(bookings, YearMonth.from(today));
        recentTrips.getChildren().setAll(bookings.stream().limit(RECENT_TRIPS).map(this::row).toList());
        Ui.show(recentTrips, !bookings.isEmpty());
        Ui.show(noTrips, bookings.isEmpty());
    }

    private void showCharts(List<Booking> bookings, YearMonth current) {
        List<BarChart.Bar> trips = new ArrayList<>();
        List<BarChart.Bar> sales = new ArrayList<>();
        for (int ago = CHART_MONTHS - 1; ago >= 0; ago--) {
            YearMonth month = current.minusMonths(ago);
            List<Booking> booked = bookings.stream()
                    .filter(booking -> YearMonth.from(booking.bookedAt().atZone(ZoneId.systemDefault())).equals(month))
                    .toList();
            BigDecimal total = booked.stream().map(Booking::total).reduce(BigDecimal.ZERO, BigDecimal::add);
            String label = month.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            String fullName = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear();
            trips.add(new BarChart.Bar(label, booked.size(), Integer.toString(booked.size()),
                    Ui.count(booked.size(), "trip", "trips") + " booked in " + fullName));
            sales.add(new BarChart.Bar(label, total.doubleValue(), Money.brief(total),
                    Money.format(total) + " in " + fullName));
        }
        tripsChart.setBars(trips);
        salesChart.setBars(sales);
    }

    private HBox row(Booking booking) {
        String who = booking.customer() == null ? "No customer" : booking.customer().name();
        String when = booking.starts() == null ? "" : ", " + Dates.shortDate(booking.starts());
        VBox text = new VBox(2, Ui.label(booking.name(), "strong"), Ui.label(who + when, "muted"));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(16, text, TripView.price(Money.format(booking.total())));
        row.getStyleClass().addAll("list-row", "clickable");
        row.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                session.navigator().showBooking(booking);
            }
        });
        return row;
    }

    @FXML
    private void planTrip() {
        session.navigator().open(Page.PLANNER);
    }

    @FXML
    private void openBookings() {
        session.navigator().open(Page.BOOKINGS);
    }
}
