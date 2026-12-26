package com.radaeli.aeronauticsflybyinstruments.avionics;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Minimal world adapter so topology traversal can be tested without a running game. */
public interface NetworkAccess {
    boolean isLoaded(BlockPos pos);
    String endpointType(BlockPos pos);

    /** Wire connector at {@code pos}, or null. Only called for loaded positions. */
    @Nullable
    default WireConnectorView wireConnector(BlockPos pos) {
        return null;
    }

    /**
     * Whether a block the network reaches carries it on, so that the other connectors seated on it are followed too.
     * Only called for loaded positions.
     */
    default boolean relays(BlockPos pos) {
        return false;
    }

    /**
     * Devices docked directly to the device at {@code pos}: a Modular Table mounted on an Avionics Computer, and the
     * other way round. Docked devices act as one device. Only called for loaded positions.
     */
    default List<BlockPos> docked(BlockPos pos) {
        return List.of();
    }

    /**
     * Other tables of the joined panel {@code pos} belongs to. Their connectors carry the same network. Only called for
     * loaded positions.
     */
    default List<BlockPos> joined(BlockPos pos) {
        return List.of();
    }

    /**
     * Blocks a device is mounted on, whose faces carry the wire connectors that belong to the device: the Table Holder
     * under a Modular Table. Mounts are not endpoints. Only called for loaded positions.
     */
    default List<BlockPos> wiringMounts(BlockPos device) {
        return List.of();
    }

    /** A connector joins the block it is mounted on and the far ends of its wires (absolute positions). */
    record WireConnectorView(BlockPos host, List<BlockPos> farEnds) {
        public WireConnectorView {
            farEnds = List.copyOf(farEnds);
        }
    }
}
