package travelagency.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The trip being put together in the planner. The same place can be visited more than once, but
 * never twice in a row.
 */
public final class TripDraft {

    private final ObservableList<Destination> stops = FXCollections.observableArrayList();
    private final ObservableList<Destination> readOnlyStops = FXCollections.unmodifiableObservableList(stops);

    public ObservableList<Destination> stops() {
        return readOnlyStops;
    }

    /** Adds a stop to the end. Returns false if it is already the last stop. */
    public boolean add(Destination destination) {
        List<Destination> changed = new ArrayList<>(stops);
        changed.add(destination);
        return apply(changed);
    }

    /** Moves a stop. Returns false if that would put the same place twice in a row. */
    public boolean move(int from, int to) {
        List<Destination> changed = new ArrayList<>(stops);
        changed.add(to, changed.remove(from));
        return apply(changed);
    }

    /** Removes a stop. If its neighbours were the same place, they become one stop. */
    public void remove(int index) {
        List<Destination> changed = new ArrayList<>(stops);
        changed.remove(index);
        stops.setAll(withoutRepeats(changed));
    }

    public void clear() {
        stops.clear();
    }

    /** Picks up edits to the agency's destinations and drops any that no longer exist. */
    public void sync(Collection<Destination> available) {
        Map<Long, Destination> byId = available.stream()
                .collect(Collectors.toMap(Destination::id, Function.identity()));
        List<Destination> changed = withoutRepeats(stops.stream()
                .map(stop -> byId.get(stop.id()))
                .filter(stop -> stop != null)
                .toList());
        if (!changed.equals(stops)) {
            stops.setAll(changed);
        }
    }

    private boolean apply(List<Destination> changed) {
        if (withoutRepeats(changed).size() != changed.size()) {
            return false;
        }
        stops.setAll(changed);
        return true;
    }

    private static List<Destination> withoutRepeats(List<Destination> list) {
        List<Destination> result = new ArrayList<>();
        for (Destination stop : list) {
            if (result.isEmpty() || result.getLast().id() != stop.id()) {
                result.add(stop);
            }
        }
        return result;
    }
}
