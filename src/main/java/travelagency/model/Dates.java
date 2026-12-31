package travelagency.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Shows and reads dates and times the same way everywhere. */
public final class Dates {

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private Dates() {
    }

    /** For example "Thu 7 Jan". */
    public static String shortDate(LocalDate date) {
        return SHORT.format(date);
    }

    /** For example "7 January 2027". */
    public static String longDate(LocalDate date) {
        return LONG.format(date);
    }

    /** For example "Thursday 7 January 2027". */
    public static String fullDate(LocalDate date) {
        return FULL.format(date);
    }

    /** For example "Thu 7 Jan to Sat 9 Jan", or one date if they are the same. */
    public static String range(LocalDate from, LocalDate to) {
        return from.equals(to) ? shortDate(from) : shortDate(from) + " to " + shortDate(to);
    }

    /** For example "09:40". */
    public static String time(LocalTime time) {
        return TIME.format(time);
    }

    /** For example "14:20", "06:05 (+1 day)" or "23:10 (-1 day)". */
    public static String arrival(LocalTime time, int daysLater) {
        if (daysLater == 0) {
            return time(time);
        }
        return time(time) + " (" + (daysLater > 0 ? "+" : "") + daysLater
                + (Math.abs(daysLater) == 1 ? " day)" : " days)");
    }

    /** Reads a 24-hour time such as "9:40", "09:40" or "0940". */
    public static Optional<LocalTime> parseTime(String text) {
        String cleaned = text.strip().replace('.', ':');
        if (!cleaned.matches("([01]?\\d|2[0-3]):?[0-5]\\d")) {
            return Optional.empty();
        }
        String digits = cleaned.replace(":", "");
        int split = digits.length() - 2;
        return Optional.of(LocalTime.of(
                Integer.parseInt(digits.substring(0, split)), Integer.parseInt(digits.substring(split))));
    }

    /** For example "Daily", "Mon, Wed, Fri" or "Not Tue". */
    public static String days(Collection<DayOfWeek> days) {
        if (days.size() == 7) {
            return "Daily";
        }
        return days.size() >= 5 ? "Not " + names(day -> !days.contains(day)) : names(days::contains);
    }

    private static String names(Predicate<DayOfWeek> wanted) {
        return Arrays.stream(DayOfWeek.values())
                .filter(wanted)
                .map(day -> day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH))
                .collect(Collectors.joining(", "));
    }
}
