package travelagency.model;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** The list of real countries, so that names are always spelled the same way. */
public final class Countries {

    private static final List<String> NAMES = Arrays.stream(Locale.getISOCountries())
            .map(code -> Locale.of("", code).getDisplayCountry(Locale.ENGLISH))
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .toList();

    private static final Map<String, String> ALIASES = Map.of(
            "usa", "US",
            "us", "US",
            "america", "US",
            "uk", "GB",
            "england", "GB",
            "great britain", "GB",
            "uae", "AE",
            "turkey", "TR",
            "czech republic", "CZ",
            "holland", "NL");

    private Countries() {
    }

    /** Finds a country whatever its capitals or surrounding spaces. */
    public static Optional<String> find(String text) {
        String wanted = text.strip().toLowerCase(Locale.ROOT);
        String code = ALIASES.get(wanted);
        if (code != null) {
            return Optional.of(Locale.of("", code).getDisplayCountry(Locale.ENGLISH));
        }
        return NAMES.stream().filter(name -> name.equalsIgnoreCase(wanted)).findFirst();
    }

    /** Suggests countries for what has been typed so far, best matches first. */
    public static List<String> suggest(String text, int limit) {
        String wanted = text.strip().toLowerCase(Locale.ROOT);
        if (wanted.isEmpty()) {
            return List.of();
        }
        var exact = find(wanted).stream();
        var starts = NAMES.stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(wanted));
        var contains = NAMES.stream().filter(name -> name.toLowerCase(Locale.ROOT).contains(wanted));
        return Stream.of(exact, starts, contains)
                .flatMap(matches -> matches)
                .distinct()
                .limit(limit)
                .toList();
    }
}
