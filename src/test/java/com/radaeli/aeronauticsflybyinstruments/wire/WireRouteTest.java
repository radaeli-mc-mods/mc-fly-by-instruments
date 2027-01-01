package com.radaeli.aeronauticsflybyinstruments.wire;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WireRouteTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private static final List<BlockPos> PATH = List.of(new BlockPos(10, 64, 10), new BlockPos(14, 65, 10),
            new BlockPos(14, 65, 18), new BlockPos(20, 64, 18));

    private static WireRoute route() {
        return WireRoute.of(ID, PATH, List.of(0, 1, 2, 0));
    }

    @Test
    void isStoredRelativeToTheFirstConnector() {
        var route = route();
        assertTrue(route.ownedByHolder());
        assertEquals(new BlockPos(10, 0, 8), route.farEnd());
        assertEquals(new BlockPos(4, 1, 0), route.anchors().get(1).offset());
    }

    @Test
    void rebasingKeepsEveryAbsolutePosition() {
        var route = route();
        for (var anchor : route.anchors()) {
            var seen = route.rebasedTo(anchor.offset());
            BlockPos holder = PATH.getFirst().offset(anchor.offset());
            for (int i = 0; i < PATH.size(); i++) {
                assertEquals(PATH.get(i), holder.offset(seen.anchors().get(i).offset()));
                assertEquals(route.anchors().get(i).lane(), seen.anchors().get(i).lane());
            }
            assertNotNull(seen.self());
        }
    }

    @Test
    void onlyTheEndsHaveAFarEnd() {
        var route = route();
        assertEquals(new BlockPos(-10, 0, -8), route.rebasedTo(new BlockPos(10, 0, 8)).farEnd());
        assertNull(route.rebasedTo(route.anchors().get(1).offset()).farEnd());
    }

    @Test
    void survivesACodecRoundTrip() {
        var route = route();
        var json = WireRoute.CODEC.encodeStart(JsonOps.INSTANCE, route).getOrThrow();
        assertEquals(route, WireRoute.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    @Test
    void rotatesWithAContraption() {
        // 90° clockwise around Y: (x, z) -> (-z, x).
        var rotated = route().transformed(pos -> new BlockPos(-pos.getZ(), pos.getY(), pos.getX()));
        assertEquals(new BlockPos(-8, 0, 10), rotated.farEnd());
        assertEquals(route().length(), rotated.length(), 1e-9);
        assertTrue(rotated.ownedByHolder());
    }

    @Test
    void rejectsRepeatedAnchorsAndSinglePoints() {
        assertThrows(IllegalArgumentException.class, () -> WireRoute.of(ID, List.of(BlockPos.ZERO), List.of(0)));
        assertThrows(IllegalArgumentException.class,
                () -> WireRoute.of(ID, List.of(BlockPos.ZERO, BlockPos.ZERO), List.of(0, 0)));
    }

    @Test
    void rulesCheckSpanPointsAndRepeats() {
        var path = List.of(BlockPos.ZERO, new BlockPos(5, 0, 0));
        assertEquals(WireRules.Check.OK, WireRules.canAppend(path, new BlockPos(5, 0, 24), 24, 32));
        assertEquals(WireRules.Check.TOO_LONG, WireRules.canAppend(path, new BlockPos(5, 0, 25), 24, 32));
        assertEquals(WireRules.Check.ALREADY_IN_ROUTE, WireRules.canAppend(path, BlockPos.ZERO, 24, 32));
        assertEquals(WireRules.Check.TOO_MANY_POINTS, WireRules.canAppend(path, new BlockPos(1, 0, 0), 24, 2));
    }

    @Test
    void costRoundsUpPerStartedItem() {
        assertEquals(1, WireRules.cost(0.5, 8));
        assertEquals(1, WireRules.cost(8, 8));
        assertEquals(2, WireRules.cost(8.01, 8));
        assertEquals(3, WireRules.cost(17, 8));
    }

    @Test
    void aLostSupportJoinsItsNeighbours() {
        var route = route();
        BlockPos first = route.anchors().get(1).offset(), second = route.anchors().get(2).offset();
        var spliced = route.spliced(offset -> !offset.equals(first), 24);
        assertEquals(List.of(route.anchors().get(0), route.anchors().get(2), route.anchors().get(3)), spliced.anchors());
        assertEquals(route.id(), spliced.id());
        assertTrue(spliced.length() < route.length());
        // Two neighbours lost at once, and nothing lost.
        assertEquals(2, route.spliced(offset -> !offset.equals(first) && !offset.equals(second), 24).anchors().size());
        assertEquals(route, route.spliced(offset -> true, 24));
    }

    @Test
    void aWireIsNotJoinedWithoutAnEndOrPastTheLongestSpan() {
        var route = route();
        assertNull(route.spliced(offset -> !offset.equals(BlockPos.ZERO), 24));
        assertNull(route.spliced(offset -> !offset.equals(route.farEnd()), 24));
        BlockPos support = route.anchors().get(1).offset();
        assertNull(route.spliced(offset -> !offset.equals(support), 8));
        assertNotNull(route.spliced(offset -> !offset.equals(support), 9));
    }

    @Test
    void wiresBundlePastThree() {
        assertEquals(2, WireRules.slot(2, List.of(0, 1, 2)));
        assertEquals(0, WireRules.slot(2, List.of(0, 1, 2, 3)));
        // Wires left on high lanes take distinct free places.
        assertEquals(1, WireRules.slot(5, List.of(0, 5, 7)));
        assertEquals(2, WireRules.slot(7, List.of(0, 5, 7)));
        assertFalse(WireRules.bundled(3, 3, 3));
        assertTrue(WireRules.bundled(4, 4, 4));
        assertTrue(WireRules.bundled(2, 4, 5));
        assertFalse(WireRules.bundled(2, 4, 3));
        assertFalse(WireRules.bundled(1, 8, 8));
    }

    @Test
    void spansAreSharedInEitherDirection() {
        var route = route();
        BlockPos a = route.anchors().get(1).offset(), b = route.anchors().get(2).offset();
        assertTrue(route.hasSpan(a, b) && route.hasSpan(b, a));
        assertFalse(route.hasSpan(BlockPos.ZERO, b));
    }

    @Test
    void lanesFillCentreFirst() {
        assertEquals(0, WireRules.freeLane(List.of()));
        assertEquals(1, WireRules.freeLane(List.of(0)));
        assertEquals(0, WireRules.freeLane(List.of(1, 2)));
        assertEquals(3, WireRules.freeLane(List.of(0, 1, 2)));
        assertEquals(-1, WireRules.freeLane(List.of(0, 1, 2, 3, 4, 5, 6, 7)));
    }
}
