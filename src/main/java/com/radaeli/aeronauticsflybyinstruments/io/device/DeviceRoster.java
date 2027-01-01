package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The devices last known, held for a moment while part of the network is not loaded: a chunk border passing by must not
 * look like every device unplugged at once. Pure; the directory feeds it.
 */
final class DeviceRoster {
    /** How long, in ticks, an incomplete network keeps the last complete list. */
    static final long GRACE_TICKS = 40;

    private List<Device> devices = List.of();
    private long incompleteSince = -1;

    List<Device> devices() {
        return devices;
    }

    /** The network was searched again and ended in {@code status}; {@code found} is asked only if it was complete. */
    void network(NetworkStatus status, Supplier<List<Device>> found, long now) {
        if (status == NetworkStatus.INCOMPLETE) {
            if (incompleteSince < 0) incompleteSince = now;
            return;
        }
        incompleteSince = -1;
        devices = status == NetworkStatus.CONNECTED ? List.copyOf(found.get()) : List.of();
    }

    /** Drops what is gone from a held list, and the whole list once the grace is over. */
    void tick(long now, Predicate<Device> present) {
        if (incompleteSince < 0) return;
        devices = now - incompleteSince >= GRACE_TICKS ? List.of() : devices.stream().filter(present).toList();
    }

    boolean holding() {
        return incompleteSince >= 0 && !devices.isEmpty();
    }
}
