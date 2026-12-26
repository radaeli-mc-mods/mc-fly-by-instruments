package com.radaeli.aeronauticsflybyinstruments.avionics;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** One GPWS evaluation input assembled from already-computed sensor snapshots. */
public record GpwsSample(long gameTime, NetworkStatus networkStatus, int endpointCount,
                         int altimeterCount, boolean altimeterFault, OptionalDouble clearance,
                         long clearanceGameTime, int terrainScannerCount, boolean terrainScannerFault,
                         boolean terrainCoverageComplete, boolean pullUpTerrainCoverageComplete,
                         List<TerrainContact> terrainContacts, OptionalDouble bankAngleDegrees,
                         boolean noTerrainBelow, Optional<Motion> motion) {
    public GpwsSample(long gameTime, NetworkStatus networkStatus, int endpointCount,
                      int altimeterCount, boolean altimeterFault, OptionalDouble clearance,
                      long clearanceGameTime, int terrainScannerCount, boolean terrainScannerFault,
                      boolean terrainCoverageComplete, boolean pullUpTerrainCoverageComplete,
                      List<TerrainContact> terrainContacts, OptionalDouble bankAngleDegrees) {
        this(gameTime, networkStatus, endpointCount, altimeterCount, altimeterFault, clearance, clearanceGameTime,
                terrainScannerCount, terrainScannerFault, terrainCoverageComplete, pullUpTerrainCoverageComplete,
                terrainContacts, bankAngleDegrees, false);
    }

    public GpwsSample(long gameTime, NetworkStatus networkStatus, int endpointCount,
                      int altimeterCount, boolean altimeterFault, OptionalDouble clearance,
                      long clearanceGameTime, int terrainScannerCount, boolean terrainScannerFault,
                      boolean terrainCoverageComplete, boolean pullUpTerrainCoverageComplete,
                      List<TerrainContact> terrainContacts, OptionalDouble bankAngleDegrees,
                      boolean noTerrainBelow) {
        this(gameTime, networkStatus, endpointCount, altimeterCount, altimeterFault, clearance, clearanceGameTime,
                terrainScannerCount, terrainScannerFault, terrainCoverageComplete, pullUpTerrainCoverageComplete,
                terrainContacts, bankAngleDegrees, noTerrainBelow, Optional.empty());
    }

    public GpwsSample {
        if (networkStatus == null || clearance == null || bankAngleDegrees == null || terrainContacts == null
                || motion == null) {
            throw new NullPointerException("GPWS sample fields cannot be null");
        }
        if (endpointCount < 0 || altimeterCount < 0 || terrainScannerCount < 0) {
            throw new IllegalArgumentException("Sensor and network counts cannot be negative");
        }
        if (noTerrainBelow && (altimeterCount == 0 || clearance.isPresent())) {
            throw new IllegalArgumentException("No terrain below requires an altimeter without measured clearance");
        }
        if (clearance.isPresent() && (!Double.isFinite(clearance.getAsDouble()) || clearance.getAsDouble() < 0)
                || bankAngleDegrees.isPresent() && !Double.isFinite(bankAngleDegrees.getAsDouble())) {
            throw new IllegalArgumentException("GPWS measurements must be finite and clearance cannot be negative");
        }
        terrainContacts = List.copyOf(terrainContacts);
    }

    /**
     * The aircraft's own motion, known when the computer rides one: {@code altitude} is its world height in blocks,
     * {@code verticalSpeed} in blocks per second (positive climbing) and {@code speed} its total speed. Unlike the
     * height above ground, none of them moves when terrain passes underneath.
     */
    public record Motion(double altitude, double verticalSpeed, double speed) {
        public Motion {
            if (!Double.isFinite(altitude) || !Double.isFinite(verticalSpeed) || !Double.isFinite(speed) || speed < 0) {
                throw new IllegalArgumentException("Aircraft motion must be finite and speed cannot be negative");
            }
        }
    }

    /**
     * One terrain contact. {@code closingSpeed} is how fast the aircraft approaches it, in blocks per second (the
     * aircraft's velocity along the line of sight, so negative when it moves away); empty when the motion is unknown,
     * and the engine then falls back to fixed distances.
     */
    public record TerrainContact(double distance, double angleFromForwardDegrees, boolean threatensFlightPath,
                                 OptionalDouble closingSpeed) {
        public TerrainContact(double distance, double angleFromForwardDegrees) {
            this(distance, angleFromForwardDegrees, true);
        }

        public TerrainContact(double distance, double angleFromForwardDegrees, boolean threatensFlightPath) {
            this(distance, angleFromForwardDegrees, threatensFlightPath, OptionalDouble.empty());
        }

        public TerrainContact {
            if (!Double.isFinite(distance) || distance < 0 || !Double.isFinite(angleFromForwardDegrees)
                    || angleFromForwardDegrees < 0 || angleFromForwardDegrees > 180
                    || closingSpeed == null
                    || closingSpeed.isPresent() && !Double.isFinite(closingSpeed.getAsDouble())) {
                throw new IllegalArgumentException("Invalid terrain contact");
            }
        }
    }
}
