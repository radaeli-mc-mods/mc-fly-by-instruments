package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.mojang.logging.LogUtils;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsEndpoints;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkSnapshot;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * The devices on the avionics network of a block (an I/O Manager), with what each one measures and a fixed id. Kept per
 * origin and rebuilt when the network changes. Server thread only.
 */
public final class DeviceDirectory {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** A directory nobody asked for in this long is forgotten. */
    private static final long IDLE_TICKS = 1200;
    private static final Map<Level, Shared> LEVELS = new WeakHashMap<>();

    /** What the directories of a level share: a device wired to two origins is still read once a tick. */
    private static final class Shared {
        private final Map<BlockPos, DeviceDirectory> directories = new HashMap<>();
        private final Map<BlockPos, DeviceSample> samples = new HashMap<>();
        private final Set<String> failed = new HashSet<>();
        private long sampledAt = Long.MIN_VALUE;
    }

    private final BlockPos origin;
    private final DeviceRoster roster = new DeviceRoster();
    private NetworkSnapshot network;
    private long usedAt;

    private DeviceDirectory(BlockPos origin) {
        this.origin = origin;
    }

    public static DeviceDirectory of(Level level, BlockPos origin) {
        if (level.isClientSide) throw new IllegalStateException("The devices are known to the server only");
        Shared shared = LEVELS.computeIfAbsent(level, ignored -> new Shared());
        long now = level.getGameTime();
        DeviceDirectory directory = shared.directories.get(origin);
        if (directory == null) {
            shared.directories.values().removeIf(other -> now - other.usedAt > IDLE_TICKS);
            directory = new DeviceDirectory(origin.immutable());
            shared.directories.put(directory.origin, directory);
        }
        directory.refresh(level, now);
        return directory;
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide) LEVELS.remove(level);
    }

    private void refresh(Level level, long now) {
        usedAt = now;
        // The manager hands out the same snapshot until something on the network changes.
        NetworkSnapshot current = AvionicsNetworkManager.snapshot(level, origin);
        if (current != network) {
            network = current;
            roster.network(current.status(), () -> search(level, current), now);
        }
        roster.tick(now, device -> present(level, device));
    }

    private List<Device> search(Level level, NetworkSnapshot snapshot) {
        List<Device> found = new ArrayList<>();
        for (NetworkDevice device : snapshot.devices()) {
            BlockPos offset = new BlockPos(device.x(), device.y(), device.z());
            var context = DeviceContext.at(level, origin.offset(offset));
            if (context == null || DeviceAdapters.of(device.type()) == null) continue;
            found.add(new Device(device.type(), DeviceIds.of(context.entity()), context.pos(), offset));
        }
        return found;
    }

    private static boolean present(Level level, Device device) {
        var context = DeviceContext.at(level, device.pos());
        return context != null && device.type().equals(AvionicsEndpoints.typeOf(context.entity()));
    }

    public List<Device> devices() {
        return roster.devices();
    }

    public NetworkStatus status() {
        return network.status();
    }

    /** True while the list is the last complete one, kept because part of the network is not loaded. */
    public boolean holding() {
        return roster.holding();
    }

    public DeviceRef.Match find(DeviceRef ref) {
        return ref.find(devices());
    }

    /** What the device measures; empty when it is gone. */
    public List<ChannelSpec> reads(Level level, Device device) {
        return describe(level, device, context -> DeviceAdapters.of(device.type()).reads(context));
    }

    public List<ChannelSpec> inputs(Level level, Device device) {
        return describe(level, device, context -> DeviceAdapters.of(device.type()).inputs(context));
    }

    private static List<ChannelSpec> describe(Level level, Device device, Function<DeviceContext, List<ChannelSpec>> specs) {
        if (!present(level, device)) return List.of();
        try {
            return specs.apply(DeviceContext.at(level, device.pos()));
        } catch (RuntimeException | LinkageError failure) {
            failed(shared(level), device, failure);
            return List.of();
        }
    }

    /** The device read now. Asking again in the same tick gives the same sample, whoever asks. */
    public DeviceSample sample(Level level, Device device) {
        Shared shared = shared(level);
        long now = level.getGameTime();
        if (shared.sampledAt != now) {
            shared.samples.clear();
            shared.sampledAt = now;
        }
        if (!present(level, device)) return DeviceSample.none(NoReading.OFF_NETWORK);
        return shared.samples.computeIfAbsent(device.pos(), pos -> {
            try {
                return DeviceAdapters.of(device.type()).sample(DeviceContext.at(level, pos));
            } catch (RuntimeException | LinkageError failure) {
                failed(shared, device, failure);
                return DeviceSample.none(NoReading.FAILED);
            }
        });
    }

    private static Shared shared(Level level) {
        return LEVELS.computeIfAbsent(level, ignored -> new Shared());
    }

    /** One line for each type: a getter another mod changed would fail on every read. */
    private static void failed(Shared shared, Device device, Throwable failure) {
        if (shared.failed.add(device.type())) LOGGER.warn("Reading {} at {} failed", device.type(), device.pos(), failure);
    }
}
