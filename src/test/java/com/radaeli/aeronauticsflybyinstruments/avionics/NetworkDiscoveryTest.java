package com.radaeli.aeronauticsflybyinstruments.avionics;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkDiscoveryTest {
    private static final BlockPos ORIGIN = new BlockPos(0, 0, 0);

    @Test
    void visitsBranchesAndCyclesOnlyOnce() {
        var world = new FakeAccess();
        BlockPos a = new BlockPos(0, 1, 0), b = new BlockPos(5, 1, 0), c = new BlockPos(5, 1, 5);
        BlockPos d = new BlockPos(9, 1, 0);
        world.connector(a, ORIGIN, b, c);
        world.connector(b, new BlockPos(5, 0, 0), a, c, d);
        world.connector(c, new BlockPos(5, 0, 5), a, b);
        world.connector(d, new BlockPos(9, 0, 0), b);
        world.endpoint(new BlockPos(9, 0, 0), "modular_table");

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 4096);

        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(1, snapshot.endpointCount());
        assertEquals(4, snapshot.wireCount());
        assertEquals(new NetworkDevice("modular_table", 9, 0, 0), snapshot.devices().getFirst());
    }

    @Test
    void reportsDisconnectedWhenNoWireTouchesEndpoint() {
        var snapshot = NetworkDiscovery.discover(ORIGIN, new FakeAccess(), 4096);
        assertEquals(NetworkSnapshot.disconnected(), snapshot);
    }

    @Test
    void unloadedBoundaryMakesResultIncompleteWithoutReturningPartialDevices() {
        var world = new FakeAccess();
        world.connector(new BlockPos(0, 1, 0), ORIGIN, new BlockPos(5, 1, 0), new BlockPos(0, 1, 40));
        world.connector(new BlockPos(5, 1, 0), new BlockPos(5, 0, 0), new BlockPos(0, 1, 0));
        world.endpoint(new BlockPos(5, 0, 0), "modular_table");
        world.unloaded.add(new BlockPos(0, 1, 40));

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 4096);

        assertEquals(NetworkStatus.INCOMPLETE, snapshot.status());
        assertFalse(snapshot.complete());
        assertEquals(1, snapshot.endpointCount());
        assertTrue(snapshot.devices().isEmpty());
    }

    @Test
    void neverQueriesBlocksInsideAnUnloadedChunk() {
        var world = new FakeAccess();
        world.unloaded.add(new BlockPos(1, 0, 0));
        world.throwWhenQueryingUnloaded = true;

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 4096);

        assertEquals(NetworkStatus.INCOMPLETE, snapshot.status());
        assertEquals(0, world.unloadedBlockQueries);

        // An unloaded origin itself (e.g. a remote Network Bridge over Wired Modem) must also never be queried.
        var unloadedOrigin = new FakeAccess();
        unloadedOrigin.unloaded.add(ORIGIN);
        unloadedOrigin.throwWhenQueryingUnloaded = true;
        var originSnapshot = NetworkDiscovery.discover(ORIGIN, unloadedOrigin, 4096);
        assertEquals(NetworkStatus.INCOMPLETE, originSnapshot.status());
        assertEquals(0, unloadedOrigin.unloadedBlockQueries);
    }

    @Test
    void stopsAtConfiguredVisitedBlockLimit() {
        var world = new FakeAccess();
        world.connector(new BlockPos(0, 1, 0), ORIGIN, new BlockPos(4, 1, 0));
        world.connector(new BlockPos(4, 1, 0), new BlockPos(4, 0, 0), new BlockPos(0, 1, 0));
        world.endpoint(new BlockPos(4, 0, 0), "modular_table");

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 1);

        assertEquals(NetworkStatus.LIMIT_EXCEEDED, snapshot.status());
        assertFalse(snapshot.complete());
        assertTrue(snapshot.devices().isEmpty());
    }

    @Test
    void aFreshDiscoveryReflectsWireRemovalAndReconnection() {
        var world = new FakeAccess();
        world.endpoint(new BlockPos(10, 0, 0), "modular_table");
        Runnable wire = () -> {
            world.connector(new BlockPos(0, 1, 0), ORIGIN, new BlockPos(10, 1, 0));
            world.connector(new BlockPos(10, 1, 0), new BlockPos(10, 0, 0), new BlockPos(0, 1, 0));
        };
        wire.run();
        assertEquals(NetworkStatus.CONNECTED, NetworkDiscovery.discover(ORIGIN, world, 4096).status());

        world.connectors.clear();
        assertEquals(NetworkStatus.DISCONNECTED, NetworkDiscovery.discover(ORIGIN, world, 4096).status());

        wire.run();
        assertEquals(NetworkStatus.CONNECTED, NetworkDiscovery.discover(ORIGIN, world, 4096).status());
    }

    @Test
    void followsAWireBetweenConnectorsOnTwoDevices() {
        var world = new FakeAccess();
        world.connector(new BlockPos(0, 1, 0), ORIGIN, new BlockPos(10, 1, 0));
        world.connector(new BlockPos(10, 1, 0), new BlockPos(10, 0, 0), new BlockPos(0, 1, 0));
        world.endpoint(new BlockPos(10, 0, 0), "radar_altimeter");

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 4096);

        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(1, snapshot.wireCount());
        assertEquals(new NetworkDevice("radar_altimeter", 10, 0, 0), snapshot.devices().getFirst());
    }

    @Test
    void aConnectorOnAPlainBlockIsAJunction() {
        var world = new FakeAccess();
        var junction = new BlockPos(5, 1, 0);
        world.foreign.add(new BlockPos(5, 0, 0));
        world.connector(new BlockPos(0, 1, 0), ORIGIN, junction);
        world.connector(junction, new BlockPos(5, 0, 0),
                new BlockPos(0, 1, 0), new BlockPos(9, 1, 0), new BlockPos(5, 1, 7));
        world.connector(new BlockPos(9, 1, 0), new BlockPos(9, 0, 0), junction);
        world.connector(new BlockPos(5, 1, 7), new BlockPos(5, 0, 7), junction);
        world.endpoint(new BlockPos(9, 0, 0), "radar_altimeter");
        world.endpoint(new BlockPos(5, 0, 7), "terrain_scanner");

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 4096);

        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(2, snapshot.endpointCount());
        assertEquals(3, snapshot.wireCount());
    }

    @Test
    void anUnloadedFarEndMakesTheNetworkIncomplete() {
        var world = new FakeAccess();
        world.connector(new BlockPos(0, 1, 0), ORIGIN, new BlockPos(40, 1, 0));
        world.unloaded.add(new BlockPos(40, 1, 0));
        world.throwWhenQueryingUnloaded = true;

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 4096);

        assertEquals(NetworkStatus.INCOMPLETE, snapshot.status());
        assertTrue(snapshot.devices().isEmpty());
    }

    @Test
    void aConnectorMountedElsewhereDoesNotJoinTheDeviceItTouches() {
        var world = new FakeAccess();
        // Sits next to the origin but hangs from the block above it.
        world.connector(new BlockPos(1, 0, 0), new BlockPos(1, 1, 0), new BlockPos(6, 0, 0));
        world.connector(new BlockPos(6, 0, 0), new BlockPos(7, 0, 0), new BlockPos(1, 0, 0));
        world.endpoint(new BlockPos(7, 0, 0), "radar_altimeter");

        assertEquals(NetworkStatus.DISCONNECTED, NetworkDiscovery.discover(ORIGIN, world, 4096).status());
    }

    @Test
    void fromAConnectorEveryEndpointCountsIncludingItsOwnDevice() {
        var world = new FakeAccess();
        world.connector(new BlockPos(0, 1, 0), ORIGIN, new BlockPos(10, 1, 0));
        world.connector(new BlockPos(10, 1, 0), new BlockPos(10, 0, 0), new BlockPos(0, 1, 0));
        world.endpoint(ORIGIN, "avionics_computer");
        world.endpoint(new BlockPos(10, 0, 0), "radar_altimeter");

        var snapshot = NetworkDiscovery.discoverFromConnector(new BlockPos(0, 1, 0), world, 4096);

        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(2, snapshot.endpointCount());
        assertEquals(NetworkSnapshot.disconnected(),
                NetworkDiscovery.discoverFromConnector(new BlockPos(3, 3, 3), world, 4096));
    }

    @Test
    void connectorsCountTowardsTheVisitLimit() {
        var world = new FakeAccess();
        world.connector(new BlockPos(0, 1, 0), ORIGIN, new BlockPos(4, 1, 0));
        world.connector(new BlockPos(4, 1, 0), new BlockPos(4, 0, 0), new BlockPos(0, 1, 0));

        assertEquals(NetworkStatus.LIMIT_EXCEEDED, NetworkDiscovery.discover(ORIGIN, world, 1).status());
    }

    @Test
    void aTableDockedOnTheComputerIsOnItsNetworkWithoutAWire() {
        var world = new FakeAccess();
        BlockPos computer = new BlockPos(0, 0, 0), table = new BlockPos(0, 1, 0);
        world.endpoint(computer, "avionics_computer");
        world.endpoint(table, "modular_table");
        world.dock(table, computer);

        var fromTable = NetworkDiscovery.discover(table, world, 64);
        assertEquals(NetworkStatus.CONNECTED, fromTable.status());
        assertEquals(1, fromTable.endpointCount());
        assertEquals("avionics_computer", fromTable.devices().getFirst().type());
        assertEquals(1, NetworkDiscovery.discover(computer, world, 64).endpointCount());
    }

    @Test
    void aDockedTableReachesTheComputersWireAndIsReachedThroughIt() {
        var world = new FakeAccess();
        BlockPos computer = new BlockPos(0, 0, 0), table = new BlockPos(0, 1, 0), sensor = new BlockPos(6, 0, 0);
        world.connector(new BlockPos(1, 0, 0), computer, new BlockPos(5, 0, 0));
        world.connector(new BlockPos(5, 0, 0), sensor, new BlockPos(1, 0, 0));
        world.endpoint(computer, "avionics_computer");
        world.endpoint(table, "modular_table");
        world.endpoint(sensor, "radar_altimeter");
        world.dock(table, computer);

        var fromTable = NetworkDiscovery.discover(table, world, 64);
        assertEquals(NetworkStatus.CONNECTED, fromTable.status());
        assertEquals(java.util.Set.of("avionics_computer", "radar_altimeter"),
                fromTable.devices().stream().map(NetworkDevice::type).collect(java.util.stream.Collectors.toSet()));
        var fromSensor = NetworkDiscovery.discover(sensor, world, 64);
        assertTrue(fromSensor.devices().stream().anyMatch(device -> device.type().equals("modular_table")),
                "reaching the computer reaches the table docked on it");
    }

    @Test
    void aDeviceThatIsItsOwnConnectorCarriesItsWires() {
        var world = new FakeAccess();
        BlockPos probe = new BlockPos(0, 0, 0), computer = new BlockPos(6, 0, 0), connector = new BlockPos(5, 0, 0);
        // The System Probe: a connector whose host is itself.
        world.connector(probe, probe, connector);
        world.connector(connector, computer, probe);
        world.endpoint(probe, "system_probe");
        world.endpoint(computer, "avionics_computer");

        var fromProbe = NetworkDiscovery.discover(probe, world, 64);
        assertEquals(NetworkStatus.CONNECTED, fromProbe.status());
        assertEquals("avionics_computer", fromProbe.devices().getFirst().type());
        var fromComputer = NetworkDiscovery.discover(computer, world, 64);
        assertEquals(1, fromComputer.endpointCount());
        assertEquals("system_probe", fromComputer.devices().getFirst().type());
    }

    /** Computer (origin) wired to one face of {@code relay}; a second wire leaves another face for an altimeter. */
    private static FakeAccess relayBetween(BlockPos relay, BlockPos altimeter) {
        var world = new FakeAccess();
        BlockPos atOrigin = new BlockPos(1, 0, 0), in = relay.west(), out = relay.above(), atAltimeter = altimeter.west();
        world.connector(atOrigin, ORIGIN, in);
        world.connector(in, relay, atOrigin);
        world.connector(out, relay, atAltimeter);
        world.connector(atAltimeter, altimeter, out);
        world.endpoint(ORIGIN, "avionics_computer");
        world.endpoint(altimeter, "radar_altimeter");
        return world;
    }

    private static java.util.Set<String> types(NetworkSnapshot snapshot) {
        return snapshot.devices().stream().map(NetworkDevice::type).collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void aDeviceRelaysBetweenTheConnectorsOnItsFaces() {
        BlockPos scanner = new BlockPos(10, 0, 0), altimeter = new BlockPos(20, 0, 0);
        var world = relayBetween(scanner, altimeter);
        world.endpoint(scanner, "terrain_scanner");

        var fromComputer = NetworkDiscovery.discover(ORIGIN, world, 64);
        assertEquals(NetworkStatus.CONNECTED, fromComputer.status());
        assertEquals(java.util.Set.of("terrain_scanner", "radar_altimeter"), types(fromComputer));
        assertEquals(2, fromComputer.wireCount());
        assertEquals(java.util.Set.of("terrain_scanner", "avionics_computer"),
                types(NetworkDiscovery.discover(altimeter, world, 64)));
        assertEquals(3, NetworkDiscovery.discoverFromConnector(scanner.above(), world, 64).endpointCount());
    }

    @Test
    void aPlainBlockFromOutsideTheModDoesNotRelayBetweenItsConnectors() {
        BlockPos stone = new BlockPos(10, 0, 0), altimeter = new BlockPos(20, 0, 0);
        var world = relayBetween(stone, altimeter);
        world.foreign.add(stone);

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 64);

        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(0, snapshot.endpointCount());
        assertTrue(NetworkDiscovery.discover(altimeter, world, 64).devices().isEmpty());
    }

    @Test
    void aDeviceFromAnotherModIsOnTheNetworkButDoesNotRelay() {
        BlockPos speedometer = new BlockPos(10, 0, 0), altimeter = new BlockPos(20, 0, 0);
        var world = relayBetween(speedometer, altimeter);
        world.endpoint(speedometer, "create_speedometer");
        world.foreign.add(speedometer);

        assertEquals(java.util.Set.of("create_speedometer"), types(NetworkDiscovery.discover(ORIGIN, world, 64)));
        assertEquals(java.util.Set.of("create_speedometer"), types(NetworkDiscovery.discover(altimeter, world, 64)));
    }

    @Test
    void anUnloadedNeighbourOfABlockThatDoesNotRelayLeavesTheNetworkComplete() {
        BlockPos stone = new BlockPos(10, 0, 0);
        var world = relayBetween(stone, new BlockPos(20, 0, 0));
        world.foreign.add(stone);
        world.unloaded.add(stone.east());
        world.throwWhenQueryingUnloaded = true;

        assertEquals(NetworkStatus.CONNECTED, NetworkDiscovery.discover(ORIGIN, world, 64).status());
    }

    @Test
    void removingTheSecondConnectorOfARelaySplitsTheNetwork() {
        BlockPos scanner = new BlockPos(10, 0, 0), altimeter = new BlockPos(20, 0, 0);
        var world = relayBetween(scanner, altimeter);
        world.endpoint(scanner, "terrain_scanner");
        world.connectors.remove(scanner.above());
        world.connector(altimeter.west(), altimeter);

        assertEquals(java.util.Set.of("terrain_scanner"), types(NetworkDiscovery.discover(ORIGIN, world, 64)));
        assertTrue(NetworkDiscovery.discover(altimeter, world, 64).devices().isEmpty());
    }

    @Test
    void aRingThroughTwoRelaysIsVisitedOnce() {
        var world = new FakeAccess();
        BlockPos sensor = new BlockPos(10, 0, 0);
        BlockPos a = new BlockPos(1, 0, 0), b = new BlockPos(0, 1, 0), c = sensor.west(), d = sensor.above();
        world.connector(a, ORIGIN, c);
        world.connector(c, sensor, a);
        world.connector(b, ORIGIN, d);
        world.connector(d, sensor, b);
        world.endpoint(ORIGIN, "avionics_computer");
        world.endpoint(sensor, "radar_altimeter");

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 64);

        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(1, snapshot.endpointCount());
        assertEquals(2, snapshot.wireCount());
    }

    @Test
    void anUnloadedNeighbourOfARelayingBlockMakesTheNetworkIncomplete() {
        BlockPos scanner = new BlockPos(10, 0, 0);
        var world = relayBetween(scanner, new BlockPos(20, 0, 0));
        world.endpoint(scanner, "terrain_scanner");
        world.unloaded.add(scanner.east());
        world.throwWhenQueryingUnloaded = true;

        var snapshot = NetworkDiscovery.discover(ORIGIN, world, 64);

        assertEquals(NetworkStatus.INCOMPLETE, snapshot.status());
        assertTrue(snapshot.devices().isEmpty());
    }

    @Test
    void aTableDockedOnARelayingComputerCarriesTheNetworkOn() {
        var world = new FakeAccess();
        BlockPos computer = new BlockPos(10, 0, 0), table = computer.above(), sensor = new BlockPos(20, 0, 0);
        world.connector(new BlockPos(1, 0, 0), ORIGIN, computer.west());
        world.connector(computer.west(), computer, new BlockPos(1, 0, 0));
        world.connector(table.east(), table, sensor.west());
        world.connector(sensor.west(), sensor, table.east());
        world.endpoint(computer, "avionics_computer");
        world.endpoint(table, "modular_table");
        world.endpoint(sensor, "radar_altimeter");
        world.dock(table, computer);

        assertEquals(java.util.Set.of("avionics_computer", "modular_table", "radar_altimeter"),
                types(NetworkDiscovery.discover(ORIGIN, world, 64)));
    }

    private static final class FakeAccess implements NetworkAccess {
        private final Map<BlockPos, WireConnectorView> connectors = new HashMap<>();
        private final Set<BlockPos> unloaded = new HashSet<>();
        private final Map<BlockPos, String> endpoints = new HashMap<>();
        private final Map<BlockPos, java.util.List<BlockPos>> docks = new HashMap<>();
        /** Hosts that are not blocks of this mod. */
        private final Set<BlockPos> foreign = new HashSet<>();
        private boolean throwWhenQueryingUnloaded;
        private int unloadedBlockQueries;

        void endpoint(BlockPos pos, String type) { endpoints.put(pos, type); }
        void dock(BlockPos a, BlockPos b) {
            docks.computeIfAbsent(a, ignored -> new java.util.ArrayList<>()).add(b);
            docks.computeIfAbsent(b, ignored -> new java.util.ArrayList<>()).add(a);
        }
        @Override public java.util.List<BlockPos> docked(BlockPos pos) {
            assertLoadedBeforeBlockQuery(pos);
            return docks.getOrDefault(pos, java.util.List.of());
        }
        void connector(BlockPos pos, BlockPos host, BlockPos... farEnds) {
            connectors.put(pos, new WireConnectorView(host, java.util.List.of(farEnds)));
        }
        @Override public WireConnectorView wireConnector(BlockPos pos) {
            assertLoadedBeforeBlockQuery(pos);
            return connectors.get(pos);
        }
        @Override public boolean relays(BlockPos pos) {
            assertLoadedBeforeBlockQuery(pos);
            return !foreign.contains(pos);
        }
        @Override public boolean isLoaded(BlockPos pos) { return !unloaded.contains(pos); }
        @Override public String endpointType(BlockPos pos) {
            assertLoadedBeforeBlockQuery(pos);
            return endpoints.get(pos);
        }
        private void assertLoadedBeforeBlockQuery(BlockPos pos) {
            if (unloaded.contains(pos)) {
                unloadedBlockQueries++;
                if (throwWhenQueryingUnloaded) throw new AssertionError("Queried block in unloaded chunk: " + pos);
            }
        }
    }
}
