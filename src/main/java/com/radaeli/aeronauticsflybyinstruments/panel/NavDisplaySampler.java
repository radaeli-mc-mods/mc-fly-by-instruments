package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReferenceUnitBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.VelocitySensorEndpoint;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsLocation;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleIndex;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsMountedPose;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScannerBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.simulated_team.simulated.content.blocks.velocity_sensor.VelocitySensorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * Reads what a Navigation Display needs from the world and hands it to {@link NavDisplayFeed}: the Attitude
 * Reference Units and Velocity Sensors on the table's cable network, and the FMS it follows. Server only; never
 * loads a chunk. Positions use the table's sublevel logical pose, as the FMS compass does.
 */
final class NavDisplaySampler {
    private NavDisplaySampler() {}

    /** An FMS module the display could follow, and whether it is on the display's own panel. */
    record FmsCandidate(ModularTableBlockEntity owner, PanelGrid.Module module, FmsModuleData data, boolean onPanel) {
        UUID id() { return data.id(); }
    }

    /**
     * The FMS modules the display can follow: the ones on its own panel first (panel order), then those of the
     * other tables on the same cable network by position. Empty without a complete network.
     */
    static List<FmsCandidate> candidates(ServerLevel level, ModularTableBlockEntity table,
                                         ModularTableBlockEntity.NetworkSource source) {
        var panel = TablePanel.of(table);
        List<FmsCandidate> result = new ArrayList<>();
        for (var placed : panel.modules()) {
            if (!"fms".equals(placed.module().type())) continue;
            placed.owner().fmsAt(placed.module().column(), placed.module().row()).ifPresent(found ->
                    result.add(new FmsCandidate(placed.owner(), placed.module(), found.data(), true)));
        }
        if (source.topology().status() != NetworkStatus.CONNECTED) return result;
        var members = new HashSet<>(panel.members());
        List<ModularTableBlockEntity> tables = new ArrayList<>();
        for (NetworkDevice device : AvionicsNetworkManager.withJoinedTables(level, source.position(),
                source.topology().devices())) {
            if (!"modular_table".equals(device.type())) continue;
            BlockPos pos = source.position().offset(device.x(), device.y(), device.z());
            if (!level.hasChunkAt(pos)) continue;
            if (level.getBlockEntity(pos) instanceof ModularTableBlockEntity other && !members.contains(other)
                    && !tables.contains(other)) tables.add(other);
        }
        tables.sort(Comparator.comparingLong(other -> other.getBlockPos().asLong()));
        for (var other : tables) {
            for (var module : other.grid().modules()) {
                if (!"fms".equals(module.type())) continue;
                other.fmsAt(module.column(), module.row()).ifPresent(found ->
                        result.add(new FmsCandidate(other, module, found.data(), false)));
            }
        }
        return result;
    }

    /**
     * The FMS this display follows: the one it is linked to (wherever it is loaded), else one on its own panel (with a
     * destination before one without), else the first on the network. Null when there is none.
     */
    static FmsCandidate choose(ServerLevel level, List<FmsCandidate> candidates, NavDisplayData settings) {
        UUID link = settings.fmsLink().orElse(null);
        if (link != null) {
            for (var candidate : candidates) if (candidate.id().equals(link)) return candidate;
            var owner = FmsModuleIndex.find(level, link);
            if (owner == null) return null;
            var found = owner.findFmsById(link).orElse(null);
            var module = found == null ? null : owner.grid().at(found.column(), found.row()).orElse(null);
            return module == null ? null : new FmsCandidate(owner, module, found.data(), false);
        }
        FmsCandidate first = null;
        for (var candidate : candidates) {
            if (candidate.data().selectedWaypoint().isPresent() && candidate.onPanel()) return candidate;
            if (first == null) first = candidate;
        }
        return first;
    }

    /** The feed of the Navigation Display at {@code settings}, as of {@code now}. */
    static NavDisplayFeed.Sample sample(ServerLevel level, ModularTableBlockEntity table,
                                        ModularTableBlockEntity.NetworkSource source, NavDisplayData settings,
                                        long now) {
        var topology = source.topology();
        if (topology.status() != NetworkStatus.CONNECTED) return NavDisplayFeed.Sample.DISCONNECTED.withSettings(settings);
        long maxAge = ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get() * 2L;
        Object host = Sable.HELPER.getContaining(table);
        var units = new ArrayList<AttitudeIndicatorFeed.AttitudeSource>();
        var velocities = new ArrayList<NavDisplayFeed.VelocitySource>();
        var terrainSource = NavDisplayFeed.TerrainSource.NONE;
        var terrainAlert = NavDisplayFeed.TerrainAlert.NONE;
        for (NetworkDevice device : topology.devices()) {
            var terrain = terrainSource(device.type());
            if (terrain != NavDisplayFeed.TerrainSource.NONE || device.type().equals("avionics_computer")) {
                BlockPos at = source.position().offset(device.x(), device.y(), device.z());
                if (!level.hasChunkAt(at)) continue;
                BlockEntity found = level.getBlockEntity(at);
                // A scanner enables the map only on the table's own aircraft.
                if (found instanceof TerrainScannerBlockEntity && Sable.HELPER.getContaining(found) == host) {
                    terrainSource = terrainSource.or(terrain);
                } else if (found instanceof AvionicsComputerBlockEntity computer) {
                    var alerts = computer.evaluation().alerts();
                    terrainAlert = terrainAlert.or(NavDisplayFeed.terrainAlert(alerts.get(AlertChannel.TERRAIN),
                            alerts.get(AlertChannel.PULL_UP)));
                }
                continue;
            }
            boolean unit = device.type().equals("attitude_reference_unit");
            if (!unit && !device.type().equals(VelocitySensorEndpoint.TYPE)) continue;
            BlockPos at = source.position().offset(device.x(), device.y(), device.z());
            if (!level.hasChunkAt(at)) continue;
            BlockEntity found = level.getBlockEntity(at);
            long distance = (long) device.x() * device.x() + (long) device.y() * device.y()
                    + (long) device.z() * device.z();
            if (unit && found instanceof AttitudeReferenceUnitBlockEntity aru) {
                units.add(AttitudeIndicatorSampler.unitSource(aru, distance, host, now, maxAge));
            } else if (found instanceof VelocitySensorBlockEntity sensor) {
                velocities.add(velocitySource(sensor, distance, host, now, maxAge));
            }
        }
        var candidates = candidates(level, table, source);
        var chosen = withCourse(choose(level, candidates, settings));
        NavDisplayFeed.FmsSource fms = null;
        if (chosen != null) {
            var pose = FmsMountedPose.ofWorld(chosen.owner(), chosen.module());
            Vec3 position = pose.position();
            fms = new NavDisplayFeed.FmsSource(chosen.id(), chosen.data(), position.x, position.z,
                    chosen.owner().dimensionId());
        }
        return NavDisplayFeed.resolve(true, units, velocities, fms, chosen == null && settings.fmsLink().isPresent(),
                settings).withTerrain(terrainSource, terrainAlert);
    }

    private static NavDisplayFeed.TerrainSource terrainSource(String type) {
        return switch (type) {
            case "terrain_scanner_advanced" -> NavDisplayFeed.TerrainSource.ADVANCED;
            case "terrain_scanner" -> NavDisplayFeed.TerrainSource.BASIC;
            default -> NavDisplayFeed.TerrainSource.NONE;
        };
    }

    /**
     * The followed FMS with a course to its destination: one selected without a course (a save from before courses)
     * gets the direct-to course from where the aircraft is now, once, so the course pointer shows without a new
     * select.
     */
    private static FmsCandidate withCourse(FmsCandidate chosen) {
        if (chosen == null || chosen.data().selectedWaypoint().isEmpty() || chosen.data().courseOrigin().isPresent()) {
            return chosen;
        }
        var owner = chosen.owner();
        int column = chosen.module().column(), row = chosen.module().row();
        if (!owner.captureMissingFmsCourse(column, row)) return chosen;
        return owner.fmsAt(column, row)
                .map(found -> new FmsCandidate(owner, chosen.module(), found.data(), chosen.onPanel()))
                .orElse(chosen);
    }

    private static NavDisplayFeed.VelocitySource velocitySource(VelocitySensorBlockEntity sensor, long distance,
                                                                Object host, long now, long maxAge) {
        SensorReading<Double> reading = VelocitySensorEndpoint.reading(sensor, now);
        // The face as the world sees it: the sensor stores it in its own frame, the sublevel turns it.
        var local = sensor.getCurrentNormal();
        Vec3 normal = new Vec3(local.x(), local.y(), local.z());
        var subLevel = FmsLocation.subLevel(sensor);
        if (subLevel != null) normal = subLevel.logicalPose().transformNormal(normal);
        return new NavDisplayFeed.VelocitySource(distance, Sable.HELPER.getContaining(sensor) == host,
                VelocitySensorEndpoint.availability(reading).isOperating(now, maxAge),
                reading.status() == ReadingStatus.VALID ? OptionalDouble.of(reading.value().orElseThrow())
                        : OptionalDouble.empty(),
                normal.x, normal.z);
    }
}
