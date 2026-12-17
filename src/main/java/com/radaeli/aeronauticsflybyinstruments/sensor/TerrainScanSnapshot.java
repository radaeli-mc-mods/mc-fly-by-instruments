package com.radaeli.aeronauticsflybyinstruments.sensor;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;

import java.util.List;
import java.util.Objects;

/** A scan result with explicit coverage so partial knowledge cannot look like an empty, complete scan. */
public record TerrainScanSnapshot(ReadingStatus status, List<TerrainScanContact> contacts, int sampledRays,
                                  int totalRays, long gameTime) {
    public TerrainScanSnapshot {
        Objects.requireNonNull(status, "status");
        contacts = List.copyOf(contacts);
        if (sampledRays < 0 || totalRays < 0 || sampledRays > totalRays) {
            throw new IllegalArgumentException("Invalid ray coverage counts");
        }
        if (status == ReadingStatus.VALID && sampledRays == 0) {
            throw new IllegalArgumentException("A valid scan must contain at least one completed ray");
        }
        if (status != ReadingStatus.VALID && !contacts.isEmpty()) {
            throw new IllegalArgumentException("Unavailable/failed scans cannot expose partial contacts");
        }
    }

    public double coverage() {
        return totalRays == 0 ? 0.0 : (double) sampledRays / totalRays;
    }

    public static TerrainScanSnapshot unavailable(int totalRays, long gameTime) {
        return new TerrainScanSnapshot(ReadingStatus.UNAVAILABLE, List.of(), 0, totalRays, gameTime);
    }

    public static TerrainScanSnapshot failed(int totalRays, long gameTime) {
        return new TerrainScanSnapshot(ReadingStatus.FAILED, List.of(), 0, totalRays, gameTime);
    }

    /** Distance change of the nearest contact that is worth a new scan event, in blocks. */
    public static final double NEAREST_CHANGE = 0.5;

    /**
     * Whether a scan differs enough from the previous one to be worth an event: status, coverage, how many contacts,
     * or the nearest one moving by {@link #NEAREST_CHANGE}. The rays turn from scan to scan, so the exact list of
     * contacts changes every time even over still terrain; comparing it would send an event every scan.
     */
    public static boolean meaningfullyChanged(TerrainScanSnapshot previous, TerrainScanSnapshot updated) {
        if (previous.status() != updated.status()
                || previous.sampledRays() != updated.sampledRays()
                || previous.totalRays() != updated.totalRays()
                || previous.contacts().size() != updated.contacts().size()) return true;
        double before = previous.nearestDistance(), after = updated.nearestDistance();
        if (Double.isInfinite(before) || Double.isInfinite(after)) return before != after;
        return Math.abs(before - after) >= NEAREST_CHANGE;
    }

    /** Distance of the nearest contact, or positive infinity without one. */
    public double nearestDistance() {
        double nearest = Double.POSITIVE_INFINITY;
        for (TerrainScanContact contact : contacts) nearest = Math.min(nearest, contact.distance());
        return nearest;
    }
}
