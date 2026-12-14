package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Table Holder ball joint (plan v0.6 beta.2 §5): the disc, the panel's motion, the rods, the clearance boxes. */
class PanelTiltTest {
    private static final double EPS = 1e-9;

    private static void assertVec(Vec3 expected, Vec3 actual, String message) {
        assertEquals(expected.x, actual.x, 1e-6, message + " x");
        assertEquals(expected.y, actual.y, 1e-6, message + " y");
        assertEquals(expected.z, actual.z, 1e-6, message + " z");
    }

    // --- Disc --------------------------------------------------------------------------------

    @Test
    void settingsSnapToFiveDegreeStepsWithinTheLimit() {
        assertEquals(new PanelTilt(10, -5), PanelTilt.snap(11.9, -6.1, 45));
        assertEquals(PanelTilt.ZERO, PanelTilt.snap(2.4, -2.4, 45));
        // Past the rim: pulled back along the dot's direction, then kept inside on the grid.
        var rim = PanelTilt.snap(100, 100, 45);
        assertTrue(rim.valid(45), rim.toString());
        assertEquals(rim.x(), rim.y());
        assertTrue(rim.angle() > 40, rim.toString());
        assertEquals(new PanelTilt(45, 0), PanelTilt.snap(80, 0, 45));
        assertTrue(new PanelTilt(30, 30).valid(45));
        assertFalse(new PanelTilt(35, 30).valid(45));
        assertFalse(new PanelTilt(3, 0).valid(45));
        assertEquals(45, PanelTilt.limit(47));
        assertEquals(PanelTilt.CEILING, PanelTilt.limit(500));
        assertEquals(0, PanelTilt.limit(-3));
        assertEquals(PanelTilt.ZERO, PanelTilt.snap(30, 30, 0));
    }

    // --- Frame -------------------------------------------------------------------------------

    @Test
    void discAxesAreRightAndUpForSomeoneFacingThePanel() {
        assertVec(new Vec3(1, 0, 0), PanelTiltFrame.right(Direction.UP), "floor right is east (north up)");
        assertVec(new Vec3(0, 0, -1), PanelTiltFrame.up(Direction.UP), "floor up is north");
        // Facing a north wall table, you stand north of it looking south: your right is west.
        assertVec(new Vec3(-1, 0, 0), PanelTiltFrame.right(Direction.NORTH), "north wall");
        assertVec(new Vec3(0, 1, 0), PanelTiltFrame.up(Direction.EAST), "walls: up is the sky");
        for (var facing : Direction.values()) {
            var right = PanelTiltFrame.right(facing);
            assertEquals(1, right.length(), EPS);
            assertEquals(0, right.dot(PanelTiltFrame.normal(facing)), EPS);
            assertEquals(0, right.dot(PanelTiltFrame.up(facing)), EPS);
        }
    }

    @Test
    void aSingleHolderTurnsThePanelAboutItsBallAndTheFaceLooksWhereTheDotPoints() {
        var holder = new BlockPos(10, 64, -3);
        var frame = new PanelTiltFrame(Direction.UP, List.of(holder), 0, 30);
        assertEquals(30, frame.angle(), EPS);
        // The ball stays put: no lift, the rod keeps its rest length and stands straight.
        assertVec(frame.ballRest(holder), frame.ball(holder), "ball");
        assertEquals(0, frame.extension(holder), 1e-9);
        assertEquals(0, frame.lean(holder), 1e-6);
        assertTrue(frame.rodsFit());
        // The normal leans 30 degrees towards the disc's up (north).
        var normal = frame.applyDirection(new Vec3(0, 1, 0));
        assertEquals(Math.cos(Math.toRadians(30)), normal.y, 1e-9);
        assertEquals(-Math.sin(Math.toRadians(30)), normal.z, 1e-9);
        assertEquals(0, normal.x, 1e-9);
        // Rigid: apply and inverse undo each other; distances hold.
        var a = new Vec3(10.2, 65.1, -2.7);
        var b = new Vec3(12.9, 65.25, -1.1);
        assertVec(a, frame.inverse(frame.apply(a)), "inverse");
        assertEquals(a.distanceTo(b), frame.apply(a).distanceTo(frame.apply(b)), 1e-9);
    }

    @Test
    void twoHoldersLiftThePanelSoNoBallSinksAndTheRodsTelescope() {
        var west = new BlockPos(0, 64, 0);
        var east = new BlockPos(1, 64, 0);
        // Leaning the face to the right (east): the east side drops, so the panel lifts until that ball is at rest.
        var frame = new PanelTiltFrame(Direction.UP, List.of(west, east), 20, 0);
        var normal = new Vec3(0, 1, 0);
        assertEquals(0, frame.ball(east).subtract(frame.ballRest(east)).dot(normal), 1e-9, "lowest ball back at rest");
        double rise = frame.ball(west).subtract(frame.ballRest(west)).dot(normal);
        assertEquals(Math.sin(Math.toRadians(20)), rise, 1e-9, "the other one rises by the span times sin");
        assertTrue(frame.extension(west) > 0.3 && frame.extension(west) < PanelTiltFrame.MAX_EXTENSION);
        assertTrue(frame.rodsFit());
        // Steep enough, the rod cannot reach.
        assertFalse(new PanelTiltFrame(Direction.UP, List.of(west, new BlockPos(3, 64, 0)), 45, 0).rodsFit());
        // Tilting along the line of the holders' other axis leaves them level with each other.
        var along = new PanelTiltFrame(Direction.UP, List.of(west, east), 0, 25);
        assertEquals(0, along.extension(west), 1e-9);
        assertEquals(0, along.extension(east), 1e-9);
    }

    @Test
    void theLocalMatrixDrawsWhatApplyComputes() {
        var holder = new BlockPos(-120, 70, 3500);
        var frame = new PanelTiltFrame(Direction.NORTH, List.of(holder), 15, -20);
        var table = holder.relative(Direction.NORTH).east();
        var local = frame.local(table);
        var point = new org.joml.Vector3f(0.3f, 0.9f, 0.1f);
        local.transformPosition(point);
        var expected = frame.apply(Vec3.atLowerCornerOf(table).add(0.3, 0.9, 0.1)).subtract(Vec3.atLowerCornerOf(table));
        assertVec(expected, new Vec3(point.x, point.y, point.z), "local");
    }

    // --- Boxes -------------------------------------------------------------------------------

    @Test
    void orientedBoxesOverlapOnlyWhenTheyShareVolume() {
        var unit = Obb.of(new AABB(0, 0, 0, 1, 1, 1));
        assertTrue(unit.overlaps(Obb.of(new AABB(0.5, 0.5, 0.5, 1.5, 1.5, 1.5))));
        assertFalse(unit.overlaps(Obb.of(new AABB(1, 0, 0, 2, 1, 1))), "touching faces do not count");
        // A slab turned 45 degrees about a ball at its middle edge dips into the cell beside it.
        var holder = new BlockPos(0, 0, 0);
        var frame = new PanelTiltFrame(Direction.UP, List.of(holder), 45, 0);
        var slab = Obb.of(new AABB(0, 1, 0, 1, 1.25, 1), frame, PanelTiltCheck.MARGIN);
        assertTrue(slab.overlaps(Obb.of(new AABB(1, 0, 0, 2, 1, 1))), "the east neighbour below");
        assertFalse(slab.overlaps(Obb.of(new AABB(-1, 0, 0, 0, 1, 1))), "the west side rises away");
        var bounds = slab.bounds();
        assertTrue(bounds.maxX > 1 && bounds.minY < 1, bounds.toString());
    }

    // --- State -------------------------------------------------------------------------------

    @Test
    void stateAnimatesFromWhereThePanelWasAndKeepsHoldersRelative() {
        var state = new PanelTiltState();
        var table = new BlockPos(4, 70, 4);
        var holder = table.below();
        state.set(new PanelTilt(20, 0), 100, 7, List.of(holder), table);
        assertArrayEquals(new double[]{0, 0}, state.shown(100), EPS);
        assertArrayEquals(new double[]{10, 0}, state.shown(100 + PanelTilt.ANIMATION_TICKS / 2.0), EPS);
        assertArrayEquals(new double[]{20, 0}, state.shown(100 + PanelTilt.ANIMATION_TICKS), EPS);
        assertEquals(List.of(holder), state.holders(table));
        // A new setting mid-way starts from where the panel is drawn.
        state.set(PanelTilt.ZERO, 103, 7, List.of(holder), table);
        double from = state.shown(103)[0];
        assertTrue(from > 0 && from < 20, "from " + from);
        assertTrue(state.moving(104));

        var tag = new CompoundTag();
        state.save(tag);
        var loaded = new PanelTiltState();
        loaded.load(tag);
        assertEquals(state.tilt(), loaded.tilt());
        assertEquals(7, loaded.signature());
        assertArrayEquals(state.shown(105), loaded.shown(105), EPS);
        // Moved whole (Sable assembly): the holders move with the table.
        var moved = table.offset(1000, 0, -400);
        assertEquals(List.of(holder.offset(1000, 0, -400)), loaded.holders(moved));
        // At rest and never tilted: nothing is saved.
        var empty = new CompoundTag();
        new PanelTiltState().save(empty);
        assertTrue(empty.isEmpty());
    }

    @Test
    void tiltedCollisionStaysInTheTablesCell() {
        var table = new BlockPos(0, 1, 0);
        var frame = new PanelTiltFrame(Direction.UP, List.of(BlockPos.ZERO), 0, 30);
        var shape = PanelTiltState.slabInCell(Direction.UP, table, frame);
        assertFalse(shape.isEmpty());
        var bounds = shape.bounds();
        assertTrue(bounds.minX >= 0 && bounds.minY >= 0 && bounds.minZ >= 0 && bounds.maxX <= 1 && bounds.maxY <= 1
                && bounds.maxZ <= 1, bounds.toString());
        // Looking north, the south edge of the slab rises above the flat slab's 4 px.
        assertTrue(bounds.maxY > 0.25 + 1e-3, bounds.toString());
        assertEquals(com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock.slabShape(Direction.UP).bounds(),
                PanelTiltState.slabInCell(Direction.UP, table, PanelTiltFrame.IDENTITY).bounds());
    }
}
