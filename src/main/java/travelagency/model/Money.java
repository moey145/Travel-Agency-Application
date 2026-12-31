package travelagency.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;

/** Reads and shows prices the same way on every computer, whatever its regional settings. */
public final class Money {

    private Money() {
    }

    public static String format(BigDecimal amount) {
        return new DecimalFormat("$#,##0.00", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(amount);
    }

    /** A short form for small spaces, for example "$940" or "$12.4k". */
    public static String brief(BigDecimal amount) {
        boolean thousands = amount.compareTo(BigDecimal.valueOf(1000)) >= 0;
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        return thousands
                ? new DecimalFormat("$#,##0.#k", symbols).format(amount.movePointLeft(3))
                : new DecimalFormat("$0", symbols).format(amount);
    }

    /** Reads a price such as "1200", "$1,200" or "1,200.50". Empty if it isn't one. */
    public static Optional<BigDecimal> parse(String text) {
        String cleaned = text.strip();
        if (!cleaned.matches("\\$?\\s*(\\d{1,3}(,\\d{3})+|\\d{1,9})(\\.\\d{1,2})?")) {
            return Optional.empty();
        }
        return Optional.of(new BigDecimal(cleaned.replaceAll("[$,\\s]", "")).setScale(2, RoundingMode.UNNECESSARY));
    }
}
