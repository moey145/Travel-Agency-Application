package travelagency.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TripDraftTest {

    private final Destination a = new Destination(1, "A", "France");
    private final Destination b = new Destination(2, "B", "Peru");
    private final Destination c = new Destination(3, "C", "Egypt");

    private static TripDraft draft(Destination... stops) {
        TripDraft draft = new TripDraft();
        for (Destination stop : stops) {
            assertTrue(draft.add(stop));
        }
        return draft;
    }

    @Test
    void refusesTheSamePlaceTwiceInARow() {
        TripDraft draft = draft(a, b);
        assertFalse(draft.add(b));
        assertTrue(draft.add(a));
        assertFalse(draft.move(0, 1));
        assertEquals(List.of(a, b, a), draft.stops());
    }

    @Test
    void movesStops() {
        TripDraft draft = draft(a, b, c);
        assertTrue(draft.move(2, 0));
        assertEquals(List.of(c, a, b), draft.stops());
    }

    @Test
    void removingAStopJoinsIdenticalNeighbours() {
        TripDraft draft = draft(a, b, a, c);
        draft.remove(1);
        assertEquals(List.of(a, c), draft.stops());
    }

    @Test
    void followsChangesToTheAgencysDestinations() {
        TripDraft draft = draft(a, b, c);
        Destination renamed = new Destination(1, "Renamed", "France");
        draft.sync(List.of(renamed, c));
        assertEquals(List.of(renamed, c), draft.stops());
    }
}
