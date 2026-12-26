package com.radaeli.aeronauticsflybyinstruments.avionics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Bounded graph traversal over wire connectors (their host block plus the far end of each wire). This mod's blocks
 * relay: reaching one over a connector also follows every other connector seated on it. Other blocks do not. Docked
 * devices (a table on an Avionics Computer) and joined tables are one body, so the connectors of all of them belong to
 * the same network. It never queries blocks in unloaded chunks.
 */
public final class NetworkDiscovery {
    private NetworkDiscovery() {}

    public static NetworkSnapshot discover(BlockPos origin, NetworkAccess world, int maxVisitedBlocks) {
        return new Traversal(origin, world, maxVisitedBlocks, false).run();
    }

    /**
     * The network a wire connector belongs to, seen from the connector itself: every endpoint counts,
     * including the device it is mounted on. Device offsets are relative to the connector.
     */
    public static NetworkSnapshot discoverFromConnector(BlockPos connector, NetworkAccess world, int maxVisitedBlocks) {
        return new Traversal(connector, world, maxVisitedBlocks, true).run();
    }

    private static final class Traversal {
        private final BlockPos origin;
        private final NetworkAccess world;
        private final int limit;
        private final Set<BlockPos> connectors = new HashSet<>();
        private final Set<BlockPos> endpoints = new HashSet<>();
        private final Set<BlockPos> relayed = new HashSet<>();
        /** The tables of the origin's own panel: part of the origin, so never devices of its network. */
        private final Set<BlockPos> ownPanel = new HashSet<>();
        private final ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        private boolean incomplete;
        private boolean exceeded;
        private int wireEnds;
        private final boolean fromConnector;

        private Traversal(BlockPos origin, NetworkAccess world, int limit, boolean fromConnector) {
            if (limit < 1) throw new IllegalArgumentException("maxVisitedBlocks must be positive");
            this.origin = origin;
            this.world = world;
            this.limit = limit;
            this.fromConnector = fromConnector;
        }

        private NetworkSnapshot run() {
            if (fromConnector) {
                if (world.isLoaded(origin) && world.wireConnector(origin) != null) visit(connectors, origin);
            } else {
                seedFromEndpoint();
            }
            if (pending.isEmpty() && endpoints.isEmpty() && !exceeded) {
                return incomplete
                        ? new NetworkSnapshot(NetworkStatus.INCOMPLETE, 0, List.of())
                        : NetworkSnapshot.disconnected();
            }

            while (!pending.isEmpty() && !exceeded) {
                expandConnector(pending.removeFirst());
            }
            if (exceeded) {
                return new NetworkSnapshot(NetworkStatus.LIMIT_EXCEEDED, endpoints.size(), List.of(), wires());
            }

            var status = incomplete ? NetworkStatus.INCOMPLETE : NetworkStatus.CONNECTED;
            List<NetworkDevice> devices = new ArrayList<>();
            if (!incomplete) {
                for (BlockPos pos : endpoints) {
                    String type = world.endpointType(pos);
                    if (type != null) devices.add(new NetworkDevice(type,
                            pos.getX() - origin.getX(), pos.getY() - origin.getY(), pos.getZ() - origin.getZ()));
                }
            }
            return new NetworkSnapshot(status, endpoints.size(), devices, wires());
        }

        private void seedFromEndpoint() {
            if (!world.isLoaded(origin)) {
                incomplete = true;
                return;
            }
            ownPanel.addAll(world.joined(origin));
            reach(origin);
        }

        /**
         * A loaded block the network got to: counts it (and what is docked to it) and follows the connectors seated on
         * it, on whatever is docked to it and on the tables joined to it.
         */
        private void reach(BlockPos block) {
            count(block);
            var queue = new ArrayDeque<BlockPos>();
            queue.add(block);
            while (!queue.isEmpty()) {
                BlockPos body = queue.removeFirst();
                if (!relayed.add(body)) continue;
                seedAround(body);
                for (BlockPos partner : world.docked(body)) {
                    if (!world.isLoaded(partner)) {
                        incomplete = true;
                    } else if (world.endpointType(partner) != null) {
                        count(partner);
                        queue.add(partner);
                    }
                }
                // Joined tables relay too. One counts as a device only if a connector sits on it; panels are listed whole later.
                for (BlockPos table : world.joined(body)) {
                    if (world.isLoaded(table)) queue.add(table); else incomplete = true;
                }
            }
        }

        private void count(BlockPos pos) {
            if (!pos.equals(origin) && !ownPanel.contains(pos) && world.endpointType(pos) != null && endpoints.add(pos)) {
                checkLimit();
            }
        }

        private void seedAround(BlockPos device) {
            // A device that is its own connector (the System Probe) carries its wires itself.
            var own = world.wireConnector(device);
            if (own != null && own.host().equals(device)) visit(connectors, device);
            // Connectors seat on the device's own faces and on those of whatever it is mounted on (a table's holder).
            var sources = new ArrayList<BlockPos>();
            sources.add(device);
            for (BlockPos mount : world.wiringMounts(device)) {
                if (world.isLoaded(mount)) sources.add(mount); else incomplete = true;
            }
            for (BlockPos source : sources) {
                for (Direction direction : Direction.values()) {
                    BlockPos adjacent = source.relative(direction);
                    if (!world.isLoaded(adjacent)) {
                        incomplete = true;
                        continue;
                    }
                    var connector = world.wireConnector(adjacent);
                    if (connector != null && connector.host().equals(device)) visit(connectors, adjacent);
                }
            }
        }

        private void expandConnector(BlockPos pos) {
            var connector = world.wireConnector(pos);
            if (connector == null) return;
            BlockPos host = connector.host();
            if (!world.isLoaded(host)) {
                incomplete = true;
            } else if (world.relays(host)) {
                reach(host);
            } else {
                count(host);
            }
            for (BlockPos far : connector.farEnds()) {
                wireEnds++;
                if (!world.isLoaded(far)) {
                    incomplete = true;
                } else if (world.wireConnector(far) != null) {
                    visit(connectors, far);
                }
            }
        }

        private void visit(Set<BlockPos> kind, BlockPos pos) {
            if (kind.add(pos)) {
                pending.addLast(pos);
                checkLimit();
            }
        }

        private void checkLimit() {
            if (connectors.size() + endpoints.size() > limit) exceeded = true;
        }

        private int wires() {
            return (wireEnds + 1) / 2;
        }
    }
}
