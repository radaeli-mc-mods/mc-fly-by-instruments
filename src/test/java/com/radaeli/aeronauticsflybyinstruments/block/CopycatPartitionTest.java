package com.radaeli.aeronauticsflybyinstruments.block;

import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static com.radaeli.aeronauticsflybyinstruments.block.CopycatPart.RIM;
import static com.radaeli.aeronauticsflybyinstruments.block.CopycatPart.TOP;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The partition of the Copycat Modular Table's front face (blockbench/copycat-modular-table/README.md): centre always
 * top, 2 px strips top when joined, corners top only when both edges and the diagonal are joined. Also the zone a
 * click lands on, which follows the same partition.
 */
class CopycatPartitionTest {
    private static CopycatPartition.Joined joinedOnly(int... offsets) {
        Set<Integer> set = new HashSet<>();
        for (int i = 0; i < offsets.length; i += 2) set.add(offsets[i] * 10 + offsets[i + 1]);
        return (du, dv) -> set.contains(du * 10 + dv);
    }

    private static CopycatPart at(CopycatPartition.Joined joined, int u0, int v0) {
        return CopycatPartition.front(joined).stream().filter(region -> region.u0() == u0 && region.v0() == v0)
                .findFirst().orElseThrow().part();
    }

    @Test
    void theNineRegionsTileTheFaceExactly() {
        for (var joined : new CopycatPartition.Joined[]{(du, dv) -> false, (du, dv) -> true, joinedOnly(-1, 0, 0, 1)}) {
            var regions = CopycatPartition.front(joined);
            assertEquals(9, regions.size());
            int area = regions.stream().mapToInt(region -> (region.u1() - region.u0()) * (region.v1() - region.v0())).sum();
            assertEquals(16 * 16, area, "no gap and no overlap");
            // Every texel is in exactly one region.
            for (int u = 0; u < 16; u++) for (int v = 0; v < 16; v++) {
                final int fu = u, fv = v;
                assertEquals(1, regions.stream().filter(region -> region.contains(fu + .5, fv + .5)).count(), u + "," + v);
            }
        }
    }

    @Test
    void aloneOnlyTheTwelveByTwelveCentreIsTop() {
        var regions = CopycatPartition.front((du, dv) -> false);
        assertEquals(CopycatPart.TOP, regions.getFirst().part());
        assertEquals(new CopycatPartition.Region(2, 2, 14, 14, TOP), regions.getFirst());
        assertTrue(regions.stream().skip(1).allMatch(region -> region.part() == RIM), "strips and corners are rim");
        assertTrue(CopycatPartition.isolated((du, dv) -> false));
    }

    @Test
    void aJoinedEdgeTurnsItsStripIntoTopAndLeavesTheCornersRim() {
        var joined = joinedOnly(1, 0);
        assertEquals(TOP, at(joined, 14, 2), "+u strip");
        assertEquals(RIM, at(joined, 0, 2), "-u strip");
        assertEquals(RIM, at(joined, 2, 0), "-v strip");
        assertEquals(RIM, at(joined, 14, 0), "corner needs its other edge and the diagonal");
        assertEquals(RIM, at(joined, 14, 14));
        assertFalse(CopycatPartition.isolated(joined));
    }

    @Test
    void aCornerIsTopOnlyWithBothEdgesAndTheDiagonal() {
        // Concave corner of an L: both edges joined, diagonal missing: a 2x2 square of rim stays.
        var inner = joinedOnly(1, 0, 0, 1);
        assertEquals(TOP, at(inner, 14, 2));
        assertEquals(TOP, at(inner, 2, 14));
        assertEquals(RIM, at(inner, 14, 14), "inner corner: the 2x2 square of rim");
        // With the diagonal it joins up.
        assertEquals(TOP, at(joinedOnly(1, 0, 0, 1, 1, 1), 14, 14));
        // The diagonal alone is not enough.
        assertEquals(RIM, at(joinedOnly(1, 1), 14, 14));
        assertEquals(RIM, at(joinedOnly(1, 1, 1, 0), 14, 14));
    }

    @Test
    void surroundedAllNineRegionsAreTop() {
        assertTrue(CopycatPartition.front((du, dv) -> true).stream().allMatch(region -> region.part() == TOP));
    }

    @Test
    void theCornersAgreeWithTheBaseTablesFiveTiles() {
        // The README: the five states of TableConnections.tile per quarter. A quarter's corner is TOP exactly when
        // the base table would draw its wood tile there; a strip is TOP exactly when that edge is joined.
        for (int bits = 0; bits < 8; bits++) {
            boolean side = (bits & 1) != 0, vertical = (bits & 2) != 0, diagonal = (bits & 4) != 0;
            CopycatPartition.Joined joined = (du, dv) -> du == 1 && dv == 0 ? side : du == 0 && dv == 1 ? vertical
                    : du == 1 && dv == 1 && diagonal;
            boolean wood = TableConnections.tile(side, vertical, diagonal) == TableConnections.Tile.WOOD;
            assertEquals(wood ? TOP : RIM, at(joined, 14, 14), "corner for " + bits);
            assertEquals(side ? TOP : RIM, at(joined, 14, 2));
            assertEquals(vertical ? TOP : RIM, at(joined, 2, 14));
        }
    }

    @Test
    void sidesDropTowardAJoinedTableAndShowOtherwise() {
        assertFalse(CopycatPartition.sideShown(true));
        assertTrue(CopycatPartition.sideShown(false));
    }

    @Test
    void frontPartFindsTheRegionUnderATexel() {
        var joined = joinedOnly(1, 0);
        assertEquals(TOP, CopycatPartition.frontPart(joined, 8, 8));
        assertEquals(TOP, CopycatPartition.frontPart(joined, 15.9, 8), "joined strip");
        assertEquals(RIM, CopycatPartition.frontPart(joined, 0.5, 8));
        assertEquals(RIM, CopycatPartition.frontPart(joined, 8, 1.99));
        assertEquals(TOP, CopycatPartition.frontPart(joined, 8, 2.0), "the centre starts at 2");
        assertEquals(RIM, CopycatPartition.frontPart(joined, -3, -3), "outside clamps to the corner");
        assertEquals(TOP, CopycatPartition.frontPart(joined, 16, 8), "the far edge belongs to the last strip");
    }

    // --- Zones --------------------------------------------------------------------------------

    private static int mask(Direction facing, int... du_dv) {
        var column = TablePanel.columnAxis(facing);
        var row = TablePanel.rowAxis(facing);
        int mask = 0;
        for (int i = 0; i < du_dv.length; i += 2) {
            mask |= TableConnections.bit(column.getX() * du_dv[i] + row.getX() * du_dv[i + 1],
                    column.getY() * du_dv[i] + row.getY() * du_dv[i + 1],
                    column.getZ() * du_dv[i] + row.getZ() * du_dv[i + 1]);
        }
        return mask;
    }

    @Test
    void sidesAndTheUndersideAreRimWhereverTheyAreHit() {
        for (Direction facing : Direction.values()) {
            for (Direction hit : Direction.values()) {
                if (hit == facing) continue;
                assertEquals(RIM, CopycatPartition.zoneAt(facing, hit, .5, .5, mask(facing, 1, 0)), facing + " hit " + hit);
            }
        }
    }

    @Test
    void onTheFrontTheCentreIsTopAndAFreeEdgeIsRim() {
        for (Direction facing : Direction.values()) {
            assertEquals(TOP, CopycatPartition.zoneAt(facing, facing, .5, .5, 0), "centre " + facing);
            assertEquals(TOP, CopycatPartition.zoneAt(facing, facing, 2.0 / 16, 2.0 / 16, 0), "centre corner " + facing);
            assertEquals(RIM, CopycatPartition.zoneAt(facing, facing, .5, 1.0 / 16, 0), "edge " + facing);
            assertEquals(RIM, CopycatPartition.zoneAt(facing, facing, 15.5 / 16, .5, 0), "edge " + facing);
            assertEquals(RIM, CopycatPartition.zoneAt(facing, facing, 1.0 / 16, 1.0 / 16, 0), "corner " + facing);
        }
    }

    @Test
    void aJoinedEdgeHasNoRimSoItsStripIsTop() {
        for (Direction facing : Direction.values()) {
            int mask = mask(facing, 1, 0);
            assertEquals(TOP, CopycatPartition.zoneAt(facing, facing, 15.5 / 16, .5, mask), "+u strip " + facing);
            assertEquals(RIM, CopycatPartition.zoneAt(facing, facing, .5 / 16, .5, mask), "-u strip " + facing);
            assertEquals(RIM, CopycatPartition.zoneAt(facing, facing, .5, .5 / 16, mask), "-v strip " + facing);
            assertEquals(RIM, CopycatPartition.zoneAt(facing, facing, 15.5 / 16, .5 / 16, mask),
                    "a corner with one edge joined stays rim " + facing);
        }
    }

    @Test
    void aCornerIsTopOnlyWhenBothEdgesAndTheDiagonalAreJoined() {
        for (Direction facing : Direction.values()) {
            assertEquals(RIM, CopycatPartition.zoneAt(facing, facing, 15.5 / 16, 15.5 / 16,
                    mask(facing, 1, 0, 0, 1)), "inner corner " + facing);
            assertEquals(TOP, CopycatPartition.zoneAt(facing, facing, 15.5 / 16, 15.5 / 16,
                    mask(facing, 1, 0, 0, 1, 1, 1)), "joined corner " + facing);
            assertEquals(TOP, CopycatPartition.zoneAt(facing, facing, .5 / 16, .5 / 16,
                    mask(facing, -1, 0, 0, -1, -1, -1)), "joined opposite corner " + facing);
        }
    }

    @Test
    void panelJoinedReadsTheMaskAlongTheColumnsAndRows() {
        for (Direction facing : Direction.values()) {
            var joined = CopycatPartition.panelJoined(facing, mask(facing, 1, 0, 0, -1));
            assertTrue(joined.at(1, 0));
            assertTrue(joined.at(0, -1));
            assertFalse(joined.at(-1, 0));
            assertFalse(joined.at(0, 1));
            assertFalse(joined.at(1, -1));
        }
    }
}
