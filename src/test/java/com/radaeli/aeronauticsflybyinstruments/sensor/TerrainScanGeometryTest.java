package com.radaeli.aeronauticsflybyinstruments.sensor;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TerrainScanGeometryTest {
    @Test
    void simpleScannerUsesNineUnitRaysInsideFixedNinetyDegreeCone() {
        var directions = TerrainScanGeometry.simpleDirections();
        assertEquals(9, directions.size());
        assertEquals(new TerrainScanGeometry.DirectionVector(0.0, 0.0, 1.0), directions.getFirst());
        for (var direction : directions) {
            double length = Math.sqrt(direction.x() * direction.x() + direction.y() * direction.y()
                    + direction.z() * direction.z());
            assertEquals(1.0, length, 1.0E-12);
            assertTrue(direction.z() >= Math.cos(Math.toRadians(45.0)) - 1.0E-12);
        }
    }

    @Test
    void advancedRayBudgetScalesWithApertureAreaAndStaysBounded() {
        int narrow = TerrainScanGeometry.advancedRayCount(30);
        int defaultAngle = TerrainScanGeometry.advancedRayCount(90);
        int widest = TerrainScanGeometry.advancedRayCount(180);

        assertTrue(narrow >= 9 && narrow <= 81);
        assertTrue(defaultAngle > narrow);
        assertEquals(81, widest);
        assertEquals(widest, TerrainScanGeometry.advancedDirections(180).size());
        assertTrue(TerrainScanGeometry.advancedDirections(90).stream().allMatch(direction -> {
            double length = Math.sqrt(direction.x() * direction.x() + direction.y() * direction.y()
                    + direction.z() * direction.z());
            return Math.abs(length - 1.0) < 1.0E-12
                    && direction.z() >= Math.cos(Math.toRadians(45.0)) - 1.0E-12;
        }));
        assertThrows(IllegalArgumentException.class, () -> TerrainScanGeometry.advancedRayCount(29));
        assertThrows(IllegalArgumentException.class, () -> TerrainScanGeometry.advancedRayCount(181));
    }

    @Test
    void centerRayFollowsHorizontalBlockFacing() {
        var center = new TerrainScanGeometry.DirectionVector(0.0, 0.0, 1.0);
        assertEquals(new Vec3(0, 0, -1), TerrainScanGeometry.toLevelLocal(Direction.NORTH, center));
        assertEquals(new Vec3(1, 0, 0), TerrainScanGeometry.toLevelLocal(Direction.EAST, center));
        assertEquals(new Vec3(0, 0, 1), TerrainScanGeometry.toLevelLocal(Direction.SOUTH, center));
        assertEquals(new Vec3(-1, 0, 0), TerrainScanGeometry.toLevelLocal(Direction.WEST, center));
    }

    @ParameterizedTest
    @ValueSource(ints = {30, 90, 180})
    void rotatedPatternsStayInsideTheConeWithTheSameBudget(int aperture) {
        double minCosine = TerrainScanGeometry.minimumCosine(true, aperture);
        for (long phase = 0; phase < 12; phase++) {
            var directions = TerrainScanGeometry.advancedDirections(aperture, phase);
            assertEquals(TerrainScanGeometry.advancedRayCount(aperture), directions.size());
            assertEquals(new TerrainScanGeometry.DirectionVector(0.0, 0.0, 1.0), directions.getFirst());
            for (var direction : directions) {
                assertEquals(1.0, length(direction), 1.0E-12);
                assertTrue(direction.z() >= minCosine - 1.0E-12);
            }
        }
    }

    @Test
    void aCycleOfScansTogetherHalvesTheGapsOfTheFixedPattern() {
        for (int aperture : new int[] {30, 90, 180}) {
            // Inside 85% of the cone: at the rim the gap is the cone's edge, not the rays.
            double fixed = widestGapDegrees(TerrainScanGeometry.advancedDirections(aperture), aperture, 0.85);
            List<TerrainScanGeometry.DirectionVector> cycle = new ArrayList<>();
            for (long phase = 0; phase < TerrainScanGeometry.INTERLEAVE; phase++) {
                cycle.addAll(TerrainScanGeometry.advancedDirections(aperture, phase));
            }
            double together = widestGapDegrees(cycle, aperture, 0.85);
            assertTrue(together < fixed * 0.6, aperture + ": fixed " + fixed + " vs cycle " + together);
        }

        double simple = widestGapDegrees(TerrainScanGeometry.simpleDirections(0), 90, 1.0);
        List<TerrainScanGeometry.DirectionVector> simplePair = new ArrayList<>(TerrainScanGeometry.simpleDirections(0));
        simplePair.addAll(TerrainScanGeometry.simpleDirections(1));
        assertTrue(widestGapDegrees(simplePair, 90, 1.0) < simple);
    }

    @Test
    void scannerFrameRoundTripsThroughTheLevelFrame() {
        var direction = new TerrainScanGeometry.DirectionVector(0.3, -0.2, Math.sqrt(1 - 0.09 - 0.04));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var back = TerrainScanGeometry.toScannerLocal(facing, TerrainScanGeometry.toLevelLocal(facing, direction));
            assertEquals(direction.x(), back.x(), 1.0E-12);
            assertEquals(direction.y(), back.y(), 1.0E-12);
            assertEquals(direction.z(), back.z(), 1.0E-12);
        }
    }

    @Test
    void phaseStepsOncePerScanInterval() {
        assertEquals(0, TerrainScanGeometry.phase(4, 5));
        assertEquals(1, TerrainScanGeometry.phase(5, 5));
        assertEquals(20, TerrainScanGeometry.phase(100, 5));
    }

    private static double length(TerrainScanGeometry.DirectionVector direction) {
        return Math.sqrt(direction.x() * direction.x() + direction.y() * direction.y()
                + direction.z() * direction.z());
    }

    /** The widest angle from any direction of the inner {@code share} of the cone to its nearest ray. */
    private static double widestGapDegrees(List<TerrainScanGeometry.DirectionVector> rays, int aperture,
                                           double share) {
        double minCosine = Math.cos(Math.toRadians(aperture * share / 2.0));
        int probes = 4000;
        double worst = 1.0;
        double golden = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < probes; i++) {
            double cosine = 1.0 - (i + 0.5) / probes * (1.0 - minCosine);
            double radial = Math.sqrt(1.0 - cosine * cosine);
            double azimuth = i * golden;
            double px = radial * Math.cos(azimuth), py = radial * Math.sin(azimuth);
            double best = -1.0;
            for (var ray : rays) best = Math.max(best, px * ray.x() + py * ray.y() + cosine * ray.z());
            worst = Math.min(worst, best);
        }
        return Math.toDegrees(Math.acos(Math.clamp(worst, -1.0, 1.0)));
    }
}
