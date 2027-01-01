package com.radaeli.aeronauticsflybyinstruments.wire;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/** Wire nodes loaded on the client, for the Wiring View and the wire picker. Common code, no client classes. */
public final class ClientWireIndex {
    private static final Set<WireNodeBlockEntity> NODES = Collections.newSetFromMap(new WeakHashMap<>());

    private static int version;

    private ClientWireIndex() {}

    /** Grows whenever a wire or a node on the client changes: how wires are bundled depends on the other wires. */
    public static synchronized int version() {
        return version;
    }

    static synchronized void changed() {
        version++;
    }

    static synchronized void add(WireNodeBlockEntity node) {
        NODES.add(node);
        version++;
    }

    static synchronized void remove(WireNodeBlockEntity node) {
        NODES.remove(node);
        version++;
    }

    /** Snapshot of the live nodes whose level is still the given one. */
    public static synchronized List<WireNodeBlockEntity> nodes(Object level) {
        return NODES.stream().filter(node -> node.getLevel() == level && !node.isRemoved()).toList();
    }

    public static synchronized void clear() {
        NODES.clear();
    }
}
