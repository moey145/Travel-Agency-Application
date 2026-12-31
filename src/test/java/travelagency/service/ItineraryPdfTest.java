package travelagency.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import travelagency.model.Booking;
import travelagency.model.Customer;

class ItineraryPdfTest {

    private static final LocalDate START = LocalDate.of(2027, 3, 1);

    @TempDir
    private Path folder;

    private static Booking booking(String name, String customer, int stops, boolean dated) {
        List<Booking.Stop> list = new ArrayList<>();
        for (int i = 0; i < stops; i++) {
            LocalDate arrives = START.plusDays(2L * i);
            Booking.BookedFlight flight = i == 0 ? null : new Booking.BookedFlight(i, "Qantas " + i,
                    dated ? arrives.atTime(9, 40) : null, dated ? arrives.atTime(14, 20) : null,
                    new BigDecimal("1234.50"));
            list.add(new Booking.Stop("Place " + i, "Country " + i, 2, dated ? arrives : null, flight));
        }
        return new Booking(12, name, new Customer(1, customer, "", "", ""), "Sam", Instant.EPOCH, list);
    }

    private String write(Booking booking, int expectedPages) throws IOException {
        Path file = folder.resolve("trip.pdf");
        ItineraryPdf.write(booking, file);
        try (PDDocument document = Loader.loadPDF(file.toFile())) {
            if (expectedPages > 0) {
                assertEquals(expectedPages, document.getNumberOfPages());
            } else {
                assertTrue(document.getNumberOfPages() > 1);
            }
            return new PDFTextStripper().getText(document);
        }
    }

    private static void assertContains(String text, String... wanted) {
        for (String part : wanted) {
            assertTrue(text.contains(part), () -> "\"" + part + "\" is missing from:\n" + text);
        }
    }

    @Test
    void containsTheWholeTrip() throws IOException {
        assertContains(write(booking("Été à Kraków", "Zoë Łukasz", 2, true), 1),
                "Été à Kraków", "Prepared for Zoë Łukasz", "TA-0012", "1 March 2027 to 5 March 2027",
                "Wednesday 3 March 2027", "09:40", "Land in Country 1", "Qantas 1, Country 0 to Country 1",
                "$1,234.50", "page 1 of 1");
    }

    @Test
    void longTripsContinueOnMorePages() throws IOException {
        assertContains(write(booking("Grand tour", "Ana", 25, true), 0), "Place 24", "$29,628.00", "page 2 of ");
    }

    @Test
    void worksForOldTripsAndUnusualText() throws IOException {
        assertContains(write(booking("Old", "Ana", 3, false), 1), "Place 2, Country 2", "Qantas 2");
        write(booking("رحلة إلى باريس", "山田太郎 😀", 2, true), 1);
        write(booking("A very long name ".repeat(5).strip(), "x".repeat(80), 2, true), 1);
    }
}
