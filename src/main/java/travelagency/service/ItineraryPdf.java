package travelagency.service;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import travelagency.model.Booking;
import travelagency.model.Dates;
import travelagency.model.Money;
import travelagency.model.Schedule;

/** Writes a booked trip as an A4 PDF to give to the customer. */
public final class ItineraryPdf implements AutoCloseable {

    private static final float MARGIN = 56;
    private static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;
    private static final float BOTTOM = 70;
    private static final Color INK = new Color(0x16262E);
    private static final Color MUTED = new Color(0x586A73);
    private static final Color LINE = new Color(0xDCE3E5);
    private static final Color ACCENT = new Color(0x0F7173);

    private final PDDocument document = new PDDocument();
    private final PDFont regular;
    private final PDFont bold;
    private PDPageContentStream content;
    private float y;

    private ItineraryPdf() throws IOException {
        regular = font("LiberationSans-Regular.ttf");
        bold = font("LiberationSans-Bold.ttf");
    }

    private PDFont font(String file) throws IOException {
        try (InputStream input = ItineraryPdf.class.getResourceAsStream("/travelagency/fonts/" + file)) {
            return PDType0Font.load(document, input);
        }
    }

    public static void write(Booking booking, Path file) throws IOException {
        try (ItineraryPdf pdf = new ItineraryPdf()) {
            pdf.newPage();
            pdf.heading(booking);
            pdf.schedule(booking);
            pdf.flights(booking);
            pdf.content.close();
            pdf.footers(booking);
            pdf.document.getDocumentInformation().setTitle(booking.name());
            pdf.document.getDocumentInformation().setCreationDate(Calendar.getInstance());
            pdf.document.save(file.toFile());
        }
    }

    @Override
    public void close() throws IOException {
        document.close();
    }

    // Sections

    private void heading(Booking booking) throws IOException {
        text("Travel Agency", bold, 11, ACCENT, MARGIN);
        textRight(booking.reference(), regular, 11, MUTED);
        y -= 40;
        paragraph(booking.name(), bold, 24, INK, 29);
        if (booking.customer() != null) {
            paragraph("Prepared for " + booking.customer().name(), regular, 12, INK, 17);
        }
        if (booking.starts() != null) {
            paragraph(Dates.longDate(booking.starts()) + " to " + Dates.longDate(booking.ends()),
                    regular, 12, MUTED, 17);
        }
        y -= 6;
    }

    private void schedule(Booking booking) throws IOException {
        List<Schedule.Day> days = Schedule.of(booking.stops());
        section(days.isEmpty() ? "Stops" : "Day by day");
        if (days.isEmpty()) {
            for (Booking.Stop stop : booking.stops()) {
                room(17);
                paragraph(stop.name() + ", " + stop.country(), regular, 11, INK, 17);
            }
            return;
        }
        for (Schedule.Day day : days) {
            room(24 + 16 * day.events().size());
            text(Dates.fullDate(day.date()), bold, 11, INK, MARGIN);
            y -= 16;
            for (String event : day.events()) {
                paragraph(event, regular, 11, INK, 16);
            }
            y -= 8;
        }
    }

    private void flights(Booking booking) throws IOException {
        List<Booking.Stop> stops = booking.stops();
        room(110);
        section("Flights");
        for (int i = 1; i < stops.size(); i++) {
            Booking.BookedFlight flight = stops.get(i).flight();
            if (flight == null) {
                continue;
            }
            room(44);
            text(fit(flight.code() + ", " + stops.get(i - 1).country() + " to " + stops.get(i).country(),
                    bold, 11, WIDTH - 90), bold, 11, INK, MARGIN);
            textRight(Money.format(flight.price()), regular, 11, INK);
            y -= 15;
            if (flight.departs() != null) {
                text("Departs " + Dates.shortDate(flight.departs().toLocalDate()) + " at "
                        + Dates.time(flight.departs().toLocalTime()) + ", lands "
                        + Dates.shortDate(flight.lands().toLocalDate()) + " at "
                        + Dates.time(flight.lands().toLocalTime()), regular, 10, MUTED, MARGIN);
                y -= 15;
            }
            y -= 7;
        }
        room(34);
        line();
        y -= 20;
        text("Total for flights", bold, 12, INK, MARGIN);
        textRight(Money.format(booking.total()), bold, 14, INK);
        y -= 20;
    }

    private void section(String title) throws IOException {
        room(60);
        y -= 10;
        line();
        y -= 24;
        text(title, bold, 14, ACCENT, MARGIN);
        y -= 22;
    }

    /** Page numbers need the page count, so these are added last. */
    private void footers(Booking booking) throws IOException {
        int pages = document.getNumberOfPages();
        for (int i = 0; i < pages; i++) {
            content = new PDPageContentStream(document, document.getPage(i),
                    PDPageContentStream.AppendMode.APPEND, true, true);
            y = 40;
            text("All times are local. This itinerary is not a ticket.", regular, 9, MUTED, MARGIN);
            textRight(booking.reference() + ", page " + (i + 1) + " of " + pages, regular, 9, MUTED);
            content.close();
        }
    }

    // Drawing

    private void newPage() throws IOException {
        if (content != null) {
            content.close();
        }
        PDPage page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        content = new PDPageContentStream(document, page);
        y = PDRectangle.A4.getHeight() - MARGIN;
    }

    /** Starts a new page unless this much height is left. */
    private void room(float height) throws IOException {
        if (y - height < BOTTOM) {
            newPage();
        }
    }

    private void line() throws IOException {
        content.setStrokingColor(LINE);
        content.moveTo(MARGIN, y);
        content.lineTo(MARGIN + WIDTH, y);
        content.stroke();
    }

    /** Writes text over as many lines as it needs, moving down after each. */
    private void paragraph(String text, PDFont font, float size, Color color, float lineHeight)
            throws IOException {
        for (String line : wrap(text, font, size)) {
            room(lineHeight);
            text(line, font, size, color, MARGIN);
            y -= lineHeight;
        }
    }

    private List<String> wrap(String text, PDFont font, float size) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && width(line + " " + word, font, size) > WIDTH) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    private String fit(String text, PDFont font, float size, float width) throws IOException {
        String shortened = text;
        while (width(shortened, font, size) > width) {
            shortened = shortened.substring(0, shortened.length() - 2).stripTrailing() + "…";
        }
        return shortened;
    }

    private void textRight(String text, PDFont font, float size, Color color) throws IOException {
        text(text, font, size, color, MARGIN + WIDTH - width(text, font, size));
    }

    private void text(String text, PDFont font, float size, Color color, float x) throws IOException {
        if (!canShow(text, font)) {
            image(text, font, size, color, x);
            return;
        }
        content.beginText();
        content.setFont(font, size);
        content.setNonStrokingColor(color);
        content.newLineAtOffset(x, y);
        content.showText(text);
        content.endText();
    }

    private float width(String text, PDFont font, float size) throws IOException {
        return canShow(text, font) ? font.getStringWidth(text) / 1000 * size : layout(text, font, size).getAdvance();
    }

    private static boolean canShow(String text, PDFont font) throws IOException {
        try {
            font.encode(text);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // The bundled fonts cover Latin, Greek and Cyrillic. Names in other scripts, such as Arabic or
    // Japanese, are drawn as a sharp picture with whichever font the computer has for them.

    private TextLayout layout(String text, PDFont font, float size) {
        Font system = new Font(Font.SANS_SERIF, font == bold ? Font.BOLD : Font.PLAIN, 1).deriveFont(size);
        return new TextLayout(text, system, new FontRenderContext(null, true, true));
    }

    private void image(String text, PDFont font, float size, Color color, float x) throws IOException {
        int scale = 6;
        TextLayout layout = layout(text, font, size);
        float height = layout.getAscent() + layout.getDescent();
        BufferedImage picture = new BufferedImage((int) Math.ceil(layout.getAdvance() * scale) + scale,
                (int) Math.ceil(height * scale), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = picture.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.scale(scale, scale);
        graphics.setColor(color);
        layout.draw(graphics, 0, layout.getAscent());
        graphics.dispose();
        PDImageXObject image = LosslessFactory.createFromImage(document, picture);
        content.drawImage(image, x, y - layout.getDescent(),
                picture.getWidth() / (float) scale, picture.getHeight() / (float) scale);
    }
}
