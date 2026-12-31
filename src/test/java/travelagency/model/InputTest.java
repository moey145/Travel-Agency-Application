package travelagency.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class InputTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"1200|1200.00", "1,200.5|1200.50", "$89.99|89.99", " 5 |5.00"})
    void readsPrices(String text, BigDecimal expected) {
        assertEquals(Optional.of(expected), Money.parse(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-50", "abc", "NaN", "1e5", "1.234", "1,2", "1.2.3"})
    void rejectsThingsThatAreNotPrices(String text) {
        assertTrue(Money.parse(text).isEmpty());
    }

    @Test
    void showsPrices() {
        assertEquals("$1,200.00", Money.format(new BigDecimal("1200")));
        assertEquals("$784.60", Money.format(new BigDecimal("784.6")));
        assertEquals("$0.00", Money.format(BigDecimal.ZERO));
    }

    @Test
    void findsCountriesHoweverTheyAreTyped() {
        assertEquals(Optional.of("France"), Countries.find(" france "));
        assertEquals(Optional.of("United States"), Countries.find("usa"));
        assertEquals(Optional.empty(), Countries.find("zzz"));
        assertEquals(Optional.empty(), Countries.find(""));
    }

    @Test
    void suggestsCountries() {
        assertEquals("Peru", Countries.suggest("per", 5).getFirst());
        assertEquals(List.of(), Countries.suggest("  ", 5));
        assertEquals(3, Countries.suggest("a", 3).size());
    }

    @Test
    void shortensLargePrices() {
        assertEquals("$0", Money.brief(BigDecimal.ZERO));
        assertEquals("$940", Money.brief(new BigDecimal("940.20")));
        assertEquals("$12.4k", Money.brief(new BigDecimal("12400")));
    }

    @ParameterizedTest
    @CsvSource({"9:40, 09:40", "0940, 09:40", "940, 09:40", " 23.59 , 23:59", "0:05, 00:05"})
    void readsTimes(String text, LocalTime expected) {
        assertEquals(Optional.of(expected), Dates.parseTime(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "24:00", "12:60", "9", "2pm", "1:2"})
    void rejectsThingsThatAreNotTimes(String text) {
        assertTrue(Dates.parseTime(text).isEmpty());
    }

    @Test
    void describesDays() {
        assertEquals("Daily", Dates.days(EnumSet.allOf(DayOfWeek.class)));
        assertEquals("Mon, Fri", Dates.days(Set.of(DayOfWeek.FRIDAY, DayOfWeek.MONDAY)));
        assertEquals("Not Tue", Dates.days(EnumSet.complementOf(EnumSet.of(DayOfWeek.TUESDAY))));
        assertEquals("06:05 (+1 day)", Dates.arrival(LocalTime.of(6, 5), 1));
        assertEquals("23:10 (-1 day)", Dates.arrival(LocalTime.of(23, 10), -1));
    }
}
