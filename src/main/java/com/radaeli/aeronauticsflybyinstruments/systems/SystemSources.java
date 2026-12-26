package com.radaeli.aeronauticsflybyinstruments.systems;

import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice;
import com.simibubi.create.content.kinetics.gauge.StressGaugeBlockEntity;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Reads every systems source on a cable network (System Probes, Create Speedometers and Stressometers), for the
 * Avionics Computer and the Gauge Module. A source on another aircraft than the reader counts as missing: one vessel
 * never alerts on another's tanks.
 */
public final class SystemSources {
    private SystemSources() {}

    public static boolean isSystemType(String type) {
        return SystemProbeBlockEntity.TYPE.equals(type) || KineticGaugeEndpoint.SPEEDOMETER.equals(type)
                || KineticGaugeEndpoint.STRESSOMETER.equals(type);
    }

    /**
     * @param origin   where {@code devices} were discovered: their coordinates are relative to it, and so are the
     *                 sources'
     * @param reader   the block entity reading them (its aircraft is the one that counts)
     */
    public static List<SystemSource> gather(Level level, BlockPos origin, List<NetworkDevice> devices,
                                            BlockEntity reader) {
        Object host = reader == null ? null : Sable.HELPER.getContaining(reader);
        List<SystemSource> result = new ArrayList<>();
        for (NetworkDevice device : devices) {
            if (!isSystemType(device.type())) continue;
            BlockPos position = origin.offset(device.x(), device.y(), device.z());
            int x = device.x(), y = device.y(), z = device.z();
            if (!level.hasChunkAt(position)) {
                result.add(SystemSource.unavailable(device.type(), "", x, y, z, SystemSource.UNLOADED));
                continue;
            }
            BlockEntity source = level.getBlockEntity(position);
            if (source == null || !device.type().equals(com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsEndpoints.typeOf(source))
                    || !Objects.equals(Sable.HELPER.getContaining(source), host)) {
                String label = source instanceof SystemProbeBlockEntity probe ? probe.label() : "";
                result.add(SystemSource.unavailable(device.type(), label, x, y, z, SystemSource.OTHER_SUBLEVEL));
                continue;
            }
            result.add(read(source, x, y, z));
        }
        result.sort(ORDER);
        return List.copyOf(result);
    }

    /** The labelled numbers of every I/O Port on the network, for the Gauge Module and the EICAS. */
    public static List<SystemSource> ports(Level level, BlockPos origin, List<NetworkDevice> devices,
                                           BlockEntity reader) {
        Object host = reader == null ? null : Sable.HELPER.getContaining(reader);
        List<SystemSource> result = new ArrayList<>();
        for (NetworkDevice device : devices) {
            if (!IoPortBlockEntity.TYPE.equals(device.type())) continue;
            BlockPos position = origin.offset(device.x(), device.y(), device.z());
            if (!level.hasChunkAt(position) || !(level.getBlockEntity(position) instanceof IoPortBlockEntity port)
                    || !Objects.equals(Sable.HELPER.getContaining(port), host)) continue;
            result.addAll(port.systemSources(device.x(), device.y(), device.z()));
        }
        result.sort(ORDER);
        return List.copyOf(result);
    }

    /** One source's reading now. */
    public static SystemSource read(BlockEntity source, int x, int y, int z) {
        if (source instanceof SystemProbeBlockEntity probe) {
            return SystemSource.probe(x, y, z, probe.reading(), probe.config());
        }
        if (source instanceof StressGaugeBlockEntity stress) {
            return SystemSource.stress("", x, y, z, KineticGaugeEndpoint.stress(stress));
        }
        return SystemSource.speed("", x, y, z, KineticGaugeEndpoint.rpm(source));
    }

    /** Probes by label, then Stressometers, then Speedometers, then I/O labels, each by label and position. */
    public static final Comparator<SystemSource> ORDER = Comparator
            .comparingInt((SystemSource source) -> source.probe() ? 0
                    : source.io() ? 3 : KineticGaugeEndpoint.STRESSOMETER.equals(source.type()) ? 1 : 2)
            .thenComparing(SystemSource::label, String.CASE_INSENSITIVE_ORDER)
            .thenComparingInt(SystemSource::x).thenComparingInt(SystemSource::y).thenComparingInt(SystemSource::z);
}
