package com.radaeli.aeronauticsflybyinstruments.wire;

import net.minecraft.core.BlockPos;

import java.util.List;

/** Placement rules shared by the server (authority) and the client preview. */
public final class WireRules {
    public static final int CONNECTOR_CAPACITY = 8;
    public static final int SUPPORT_LANES = 8;
    /** Wires drawn apart on a support; with more, every wire runs through its centre as one thick cable. */
    public static final int SEPARATE_LANES = 3;

    private WireRules() {}

    public enum Check {
        OK(null),
        TOO_LONG("too_long"),
        TOO_MANY_POINTS("too_many_points"),
        ALREADY_IN_ROUTE("already_in_route"),
        FULL("full"),
        OTHER_STRUCTURE("other_structure");

        private final String key;

        Check(String key) { this.key = key; }

        public String translationKey() {
            return key == null ? null : "message.aeronautics_fly_by_instruments.wire." + key;
        }
    }

    /** Whether {@code next} can follow the route built so far (capacity and context are checked by the caller). */
    public static Check canAppend(List<BlockPos> route, BlockPos next, int maxSpan, int maxAnchors) {
        if (route.contains(next)) return Check.ALREADY_IN_ROUTE;
        if (route.size() + 1 > maxAnchors) return Check.TOO_MANY_POINTS;
        if (!route.isEmpty() && route.getLast().distSqr(next) > (double) maxSpan * maxSpan) return Check.TOO_LONG;
        return Check.OK;
    }

    /** Wire items needed for a route, rounding up; at least one. */
    public static int cost(double length, int blocksPerItem) {
        return Math.max(1, (int) Math.ceil(length / Math.max(1, blocksPerItem) - 1e-9));
    }

    /** First lane not in use, or -1 when the support is full. Centre first, then the sides. */
    public static int freeLane(List<Integer> usedLanes) {
        for (int lane = 0; lane < SUPPORT_LANES; lane++) if (!usedLanes.contains(lane)) return lane;
        return -1;
    }

    /** Whether a node holds too many wires to draw them apart. */
    public static boolean crowded(int wires) {
        return wires > SEPARATE_LANES;
    }

    /**
     * Where a wire on {@code lane} is drawn on a support with {@code usedLanes} (its own included): one of the
     * {@link #SEPARATE_LANES} places, or the centre on a crowded support. A wire left on a high lane after others were
     * removed takes the first free place.
     */
    public static int slot(int lane, List<Integer> usedLanes) {
        if (crowded(usedLanes.size())) return 0;
        if (lane < SEPARATE_LANES) return lane;
        var high = usedLanes.stream().filter(used -> used >= SEPARATE_LANES).sorted().toList();
        int skip = Math.max(0, high.indexOf(lane));
        for (int slot = 0; slot < SEPARATE_LANES; slot++) {
            if (!usedLanes.contains(slot) && skip-- == 0) return slot;
        }
        return 0;
    }

    /**
     * Whether the wires along one span are drawn as a single thick cable: more than {@link #SEPARATE_LANES} of them
     * share it, or several do between two crowded nodes, where they would lie on top of each other.
     */
    public static boolean bundled(int sharing, int wiresAtStart, int wiresAtEnd) {
        return crowded(sharing) || (sharing > 1 && crowded(wiresAtStart) && crowded(wiresAtEnd));
    }
}
