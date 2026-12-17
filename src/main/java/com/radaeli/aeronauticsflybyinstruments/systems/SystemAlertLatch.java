package com.radaeli.aeronauticsflybyinstruments.systems;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The acknowledgement of the systems alerts (docs/eicas-plan.md §5.4): the ids the pilot has acknowledged. A new alert
 * is unacknowledged; acknowledging marks every active one; an id that clears leaves the set, so if it comes back it
 * is new again. Not saved. Pure: the Avionics Computer feeds it the active ids at every evaluation.
 */
public final class SystemAlertLatch {
    private final Set<String> active = new HashSet<>();
    private final Set<String> acknowledged = new HashSet<>();

    /**
     * Takes the ids active now.
     *
     * @return the ids that were not active at the last update, in the order given
     */
    public List<String> update(Collection<String> ids) {
        List<String> appeared = new ArrayList<>();
        Set<String> now = new HashSet<>();
        for (String id : ids) {
            if (now.add(id) && !active.contains(id)) appeared.add(id);
        }
        active.clear();
        active.addAll(now);
        acknowledged.retainAll(now);
        return appeared;
    }

    /** Marks every alert active now as acknowledged. */
    public void acknowledgeAll() {
        acknowledged.addAll(active);
    }

    public boolean acknowledged(String id) {
        return acknowledged.contains(id);
    }

    public Set<String> acknowledgedIds() {
        return Set.copyOf(acknowledged);
    }
}
