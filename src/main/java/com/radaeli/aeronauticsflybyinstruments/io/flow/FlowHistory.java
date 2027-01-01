package com.radaeli.aeronauticsflybyinstruments.io.flow;

import java.util.ArrayList;
import java.util.List;

/** The last drafts and the last applied versions, newest first. */
public final class FlowHistory {
    public static final int DRAFTS = 5;
    public static final int APPLIED = 3;
    private final List<FlowSnapshot> all = new ArrayList<>();

    public List<FlowSnapshot> all() {
        return List.copyOf(all);
    }

    /** Keeps this one, unless it is empty or the newest of its kind is the same. */
    public boolean add(FlowSnapshot snapshot) {
        if (snapshot.document().isEmpty()) return false;
        for (FlowSnapshot each : all) {
            if (each.applied() != snapshot.applied()) continue;
            if (each.document().equals(snapshot.document())) return false;
            break;
        }
        all.addFirst(snapshot);
        int left = snapshot.applied() ? APPLIED : DRAFTS;
        for (var i = all.iterator(); i.hasNext(); ) {
            if (i.next().applied() == snapshot.applied() && --left < 0) i.remove();
        }
        return true;
    }

    void load(List<FlowSnapshot> saved) {
        all.clear();
        all.addAll(saved);
    }
}
