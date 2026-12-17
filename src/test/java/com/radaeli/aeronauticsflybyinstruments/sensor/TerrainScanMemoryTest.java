package com.radaeli.aeronauticsflybyinstruments.sensor;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

class TerrainScanMemoryTest {
    private static final double CONE_90 = Math.cos(Math.toRadians(45));
    /** A scanner facing south (+Z) in an unrotated level. */
    private static final Direction FACING = Direction.SOUTH;

    private static List<TerrainScanContact> update(TerrainScanMemory memory, List<TerrainScanMemory.Hit> hits,
                                                   long now, Vec3 origin) {
        return memory.update(hits, now, 20, origin, UnaryOperator.identity(), FACING, CONE_90, 128, 81);
    }

    @Test
    void aReturnIsRememberedFromWhereTheScannerIsNow() {
        var memory = new TerrainScanMemory();
        update(memory, List.of(new TerrainScanMemory.Hit(3, new Vec3(0.5, 0.5, 40.5))), 100, new Vec3(0.5, 0.5, 0.5));
        // Five ticks later the aircraft has moved ten blocks south: the same point is now 30 blocks ahead.
        var remembered = update(memory, List.of(), 105, new Vec3(0.5, 0.5, 10.5));
        assertEquals(1, remembered.size());
        var contact = remembered.getFirst();
        assertEquals(30, contact.distance(), 1.0E-9);
        assertEquals(1, contact.directionZ(), 1.0E-9);
        assertEquals(5, contact.ageTicks());
        assertEquals(3, contact.rayIndex());
    }

    @Test
    void rememberedReturnsExpire() {
        var memory = new TerrainScanMemory();
        var origin = new Vec3(0.5, 0.5, 0.5);
        update(memory, List.of(new TerrainScanMemory.Hit(1, new Vec3(0.5, 0.5, 40.5))), 100, origin);
        assertEquals(1, update(memory, List.of(), 120, origin).size());
        assertTrue(update(memory, List.of(), 121, origin).isEmpty());
        assertEquals(0, memory.size());
    }

    @Test
    void aReturnThatLeftTheConeOrTheRangeIsNotHandedBack() {
        var memory = new TerrainScanMemory();
        update(memory, List.of(new TerrainScanMemory.Hit(1, new Vec3(0.5, 0.5, 40.5)),
                new TerrainScanMemory.Hit(2, new Vec3(20.5, 0.5, 60.5))), 100, new Vec3(0.5, 0.5, 0.5));
        // Flown past the first point; the second is now 20 east and 5 ahead: 76 degrees off the axis.
        assertTrue(update(memory, List.of(), 105, new Vec3(0.5, 0.5, 55.5)).isEmpty());
        // Out of range.
        var far = new TerrainScanMemory();
        far.update(List.of(new TerrainScanMemory.Hit(1, new Vec3(0.5, 0.5, 100.5))), 100, 20,
                new Vec3(0.5, 0.5, 0.5), UnaryOperator.identity(), FACING, CONE_90, 128, 81);
        assertTrue(far.update(List.of(), 105, 20, new Vec3(0.5, 0.5, -40.5), UnaryOperator.identity(), FACING,
                CONE_90, 128, 81).isEmpty());
    }

    @Test
    void theSublevelPoseIsUndoneBeforeTheConeTest() {
        var memory = new TerrainScanMemory();
        var origin = new Vec3(0.5, 0.5, 0.5);
        update(memory, List.of(new TerrainScanMemory.Hit(1, new Vec3(40.5, 0.5, 0.5))), 100, origin);
        // The aircraft turned 90 degrees: what is east in the world is south (forward) in its level.
        UnaryOperator<Vec3> worldToLevel = direction -> new Vec3(-direction.z, direction.y, direction.x);
        var remembered = memory.update(List.of(), 105, 20, origin, worldToLevel, FACING, CONE_90, 128, 81);
        assertEquals(1, remembered.size());
        assertEquals(1, remembered.getFirst().directionZ(), 1.0E-9);
    }

    @Test
    void aFreshReturnInTheSameBlockReplacesTheRememberedOne() {
        var memory = new TerrainScanMemory();
        var origin = new Vec3(0.5, 0.5, 0.5);
        update(memory, List.of(new TerrainScanMemory.Hit(1, new Vec3(0.2, 0.5, 40.2))), 100, origin);
        var remembered = update(memory, List.of(new TerrainScanMemory.Hit(7, new Vec3(0.8, 0.5, 40.8))), 105, origin);
        assertTrue(remembered.isEmpty());
        assertEquals(1, memory.size());
    }

    @Test
    void handsBackOnlyTheNearestUpToTheLimit() {
        var memory = new TerrainScanMemory();
        var origin = new Vec3(0.5, 0.5, 0.5);
        update(memory, List.of(new TerrainScanMemory.Hit(1, new Vec3(0.5, 0.5, 50.5)),
                new TerrainScanMemory.Hit(2, new Vec3(0.5, 0.5, 20.5)),
                new TerrainScanMemory.Hit(3, new Vec3(0.5, 0.5, 30.5))), 100, origin);
        var remembered = memory.update(List.of(), 105, 20, origin, UnaryOperator.identity(), FACING, CONE_90, 128, 2);
        assertEquals(List.of(20.0, 30.0), remembered.stream().map(TerrainScanContact::distance).toList());
    }

    @Test
    void withoutMemoryNothingIsKept() {
        var memory = new TerrainScanMemory();
        var origin = new Vec3(0.5, 0.5, 0.5);
        memory.update(List.of(new TerrainScanMemory.Hit(1, new Vec3(0.5, 0.5, 40.5))), 100, 0, origin,
                UnaryOperator.identity(), FACING, CONE_90, 128, 81);
        assertEquals(0, memory.size());
    }

    @Test
    void scanEventsFollowTheNearestContactNotTheExactList() {
        var a = new TerrainScanSnapshot(ReadingStatus.VALID,
                List.of(new TerrainScanContact(1, 20.0, 0, 0, 1), new TerrainScanContact(4, 35.0, 0.3, 0, 0.95)),
                9, 9, 100);
        // Rays turned: other indices and directions, the same nearest distance and count.
        var turned = new TerrainScanSnapshot(ReadingStatus.VALID,
                List.of(new TerrainScanContact(1, 20.2, 0, 0, 1), new TerrainScanContact(6, 33.0, -0.3, 0, 0.95)),
                9, 9, 105);
        assertFalse(TerrainScanSnapshot.meaningfullyChanged(a, turned));
        var closer = new TerrainScanSnapshot(ReadingStatus.VALID,
                List.of(new TerrainScanContact(1, 19.0, 0, 0, 1), new TerrainScanContact(4, 35.0, 0.3, 0, 0.95)),
                9, 9, 110);
        assertTrue(TerrainScanSnapshot.meaningfullyChanged(a, closer));
        var fewer = new TerrainScanSnapshot(ReadingStatus.VALID, List.of(new TerrainScanContact(1, 20.0, 0, 0, 1)),
                9, 9, 115);
        assertTrue(TerrainScanSnapshot.meaningfullyChanged(a, fewer));
        var empty = new TerrainScanSnapshot(ReadingStatus.VALID, List.of(), 9, 9, 120);
        assertTrue(TerrainScanSnapshot.meaningfullyChanged(fewer, empty));
        assertFalse(TerrainScanSnapshot.meaningfullyChanged(empty, empty));
    }
}
