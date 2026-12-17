package com.radaeli.aeronauticsflybyinstruments.avionics;

import com.radaeli.aeronauticsflybyinstruments.sensor.terrain.TerrainColumns;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GpwsTerrainLookaheadTest {
    private static final Vec3 ORIGIN = new Vec3(0.5, 100, 0.5);
    /** Level flight east at 20 blocks/s. */
    private static final Vec3 EAST = new Vec3(20, 0, 0);

    private static TerrainColumns ground(int y) {
        return (x, z) -> y;
    }

    @Test
    void ridgeAcrossThePathIsAContactStraightAhead() {
        TerrainColumns ridge = (x, z) -> x >= 80 && x <= 84 ? 105 : 60;
        var contact = GpwsTerrainLookahead.scan(ridge, ORIGIN, EAST, 24, 256).orElseThrow();
        assertEquals(80 - 0.5, contact.distance(), 1.0);
        assertEquals(0, contact.angleFromForwardDegrees());
        assertTrue(contact.threatensFlightPath());
        assertEquals(20, contact.closingSpeed().getAsDouble(), 1e-9);
    }

    @Test
    void aSingleColumnTowerOnThePathCannotSlipThrough() {
        // A 1x1 tower slightly off the centre line, diagonal path: rays would pass between it.
        Vec3 northEast = new Vec3(14.142, 0, -14.142);
        TerrainColumns tower = (x, z) -> x == 41 && z == -40 ? 140 : 60;
        assertTrue(GpwsTerrainLookahead.scan(tower, ORIGIN, northEast, 24, 256).isPresent());
    }

    @Test
    void terrainBesideTheCorridorIsIgnored() {
        TerrainColumns wallToTheSide = (x, z) -> Math.abs(z) >= 30 ? 150 : 60;
        assertTrue(GpwsTerrainLookahead.scan(wallToTheSide, ORIGIN, EAST, 24, 120).isEmpty());
    }

    @Test
    void theCorridorWidensWithDistance() {
        // Six blocks to the side: outside at the aircraft (half width 2), inside 60 blocks ahead (half width 8).
        TerrainColumns side = (x, z) -> z == 6 && x >= 60 ? 150 : 60;
        assertTrue(GpwsTerrainLookahead.scan(side, ORIGIN, EAST, 24, 256).isPresent());
        TerrainColumns near = (x, z) -> z == 6 && x < 20 ? 150 : 60;
        assertTrue(GpwsTerrainLookahead.scan(near, ORIGIN, EAST, 24, 256).isEmpty());
    }

    @Test
    void aClimbThatClearsTheRidgeIsNotAThreat() {
        TerrainColumns ridge = (x, z) -> x >= 80 && x <= 84 ? 105 : 60;
        // Climbing 5 blocks/s at 20 blocks/s forward: 20 blocks higher by the ridge.
        assertTrue(GpwsTerrainLookahead.scan(ridge, ORIGIN, new Vec3(20, 5, 0), 24, 256).isEmpty());
        // Descending into flat ground is a threat even without a ridge.
        assertTrue(GpwsTerrainLookahead.scan(ground(60), ORIGIN, new Vec3(20, -5, 0), 24, 256).isPresent());
    }

    @Test
    void levelFlightOverLowGroundIsClear() {
        assertTrue(GpwsTerrainLookahead.scan(ground(60), ORIGIN, EAST, 24, 256).isEmpty());
        // Ground one block below the path is inside the margin, two blocks below is not.
        assertTrue(GpwsTerrainLookahead.scan(ground(99), ORIGIN, EAST, 24, 256).isPresent());
        assertTrue(GpwsTerrainLookahead.scan(ground(98), ORIGIN, EAST, 24, 256).isEmpty());
    }

    @Test
    void theWalkStopsAtUnloadedTerrainWithoutGuessing() {
        // Unloaded from x=50; a ridge beyond it must not be reported.
        TerrainColumns columns = (x, z) -> x >= 50 ? TerrainColumns.UNKNOWN : 60;
        assertTrue(GpwsTerrainLookahead.scan(columns, ORIGIN, EAST, 24, 256).isEmpty());
    }

    @Test
    void reachIsBoundedByTheHorizonAndTheMaximumDistance() {
        TerrainColumns farRidge = (x, z) -> x >= 200 ? 150 : 60;
        // 20 blocks/s for 24 s reaches 480, but the cap is 150.
        assertTrue(GpwsTerrainLookahead.scan(farRidge, ORIGIN, EAST, 24, 150).isEmpty());
        // 5 blocks/s for 24 s reaches only 120.
        assertTrue(GpwsTerrainLookahead.scan(farRidge, ORIGIN, new Vec3(5, 0, 0), 24, 256).isEmpty());
        assertTrue(GpwsTerrainLookahead.scan(farRidge, ORIGIN, EAST, 24, 256).isPresent());
    }

    @Test
    void hoveringOrUnknownMotionAddsNothing() {
        TerrainColumns wall = ground(150);
        assertTrue(GpwsTerrainLookahead.scan(wall, ORIGIN, new Vec3(0.1, -3, 0), 24, 256).isEmpty());
        assertTrue(GpwsTerrainLookahead.scan(wall, ORIGIN, new Vec3(Double.NaN, 0, 0), 24, 256).isEmpty());
    }
}
