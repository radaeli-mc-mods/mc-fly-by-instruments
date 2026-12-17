package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReferenceUnitBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;

/**
 * Reads the Attitude Reference Units on a table's cable network for a Turn Coordinator and hands them to
 * {@link TurnCoordinatorFeed}. Server only; never loads a chunk.
 */
final class TurnCoordinatorSampler {
    private TurnCoordinatorSampler() {}

    static TurnCoordinatorFeed.Sample sample(ServerLevel level, ModularTableBlockEntity table,
                                             ModularTableBlockEntity.NetworkSource source,
                                             TurnCoordinatorData settings, long now) {
        var topology = source.topology();
        if (topology.status() != NetworkStatus.CONNECTED) {
            return TurnCoordinatorFeed.Sample.DISCONNECTED.withSettings(settings);
        }
        long maxAge = ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get() * 2L;
        Object host = Sable.HELPER.getContaining(table);
        var units = new ArrayList<AttitudeIndicatorFeed.AttitudeSource>();
        for (NetworkDevice device : topology.devices()) {
            if (!device.type().equals("attitude_reference_unit")) continue;
            BlockPos at = source.position().offset(device.x(), device.y(), device.z());
            if (!level.hasChunkAt(at)) continue;
            BlockEntity found = level.getBlockEntity(at);
            if (!(found instanceof AttitudeReferenceUnitBlockEntity aru)) continue;
            long distance = (long) device.x() * device.x() + (long) device.y() * device.y()
                    + (long) device.z() * device.z();
            units.add(AttitudeIndicatorSampler.unitSource(aru, distance, host, now, maxAge));
        }
        return TurnCoordinatorFeed.resolve(true, units, settings);
    }
}
