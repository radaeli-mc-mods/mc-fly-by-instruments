package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkAccess;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDiscovery;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkSnapshot;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableStructureWorld;
import com.radaeli.aeronauticsflybyinstruments.integration.TablePeripheral;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.radaeli.aeronauticsflybyinstruments.block.TableStructureWorld.holder;
import static com.radaeli.aeronauticsflybyinstruments.block.TableStructureWorld.table;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The Table Holder in the avionics network (plan beta.6, 3.3) over a map of blocks, with the connector and mount glue
 * the manager uses ({@link TableHolderBlock#resolveHost}, {@link TableHolderBlock#holderMounts}): the holder relays the
 * table it carries and is never a device itself.
 */
class TableHolderNetworkTest {
    // T0 T1 T2 on row y = 1, the holder under T1 and air under the others; the computer and a sensor far away.
    private static final BlockPos T0 = new BlockPos(0, 1, 0), T1 = new BlockPos(1, 1, 0), T2 = new BlockPos(2, 1, 0);
    private static final BlockPos HOLDER = new BlockPos(1, 0, 0), HOLDER_WIRE = new BlockPos(1, 0, 1);
    private static final BlockPos COMPUTER = new BlockPos(10, 0, 0), COMPUTER_WIRE = new BlockPos(11, 0, 0);
    private static final BlockPos SENSOR = new BlockPos(20, 0, 0), SENSOR_WIRE = new BlockPos(19, 0, 0);

    private final Map<BlockPos, ModularTableBlockEntity> tables = new HashMap<>();
    private TablePanel.Lookup original;

    @BeforeEach
    void useFakeWorld() {
        original = TablePanel.lookup;
        TablePanel.lookup = (from, pos) -> tables.get(pos);
    }

    @AfterEach
    void restoreLookup() {
        TablePanel.lookup = original;
    }

    private static final class Access implements NetworkAccess {
        final TableStructureWorld world = new TableStructureWorld();
        /** Connector position to {host block as the connector block reports it, far ends}. */
        final Map<BlockPos, BlockPos> rawHosts = new HashMap<>();
        final Map<BlockPos, List<BlockPos>> farEnds = new HashMap<>();
        final Map<BlockPos, String> sensors = new HashMap<>();
        final Map<BlockPos, ModularTableBlockEntity> tables;
        final List<BlockPos> queried = new ArrayList<>();

        Access(Map<BlockPos, ModularTableBlockEntity> tables) {
            this.tables = tables;
        }

        void connector(BlockPos pos, BlockPos host, BlockPos... far) {
            rawHosts.put(pos, host);
            farEnds.put(pos, List.of(far));
        }

        @Override public boolean isLoaded(BlockPos pos) { return world.loaded(pos); }

        @Override public WireConnectorView wireConnector(BlockPos pos) {
            queried.add(pos);
            return rawHosts.containsKey(pos) ? new WireConnectorView(
                    TableHolderBlock.resolveHost(world, rawHosts.get(pos), world::loaded), farEnds.get(pos)) : null;
        }

        @Override public boolean relays(BlockPos pos) {
            // The sensors are only names in this map; every other block is judged as the game judges it.
            return sensors.containsKey(pos) || AvionicsNetworkManager.relaysThrough(world.getBlockState(pos));
        }

        @Override public List<BlockPos> joined(BlockPos pos) {
            var table = tables.get(pos);
            return table == null ? List.of() : TablePanel.of(table).members().stream()
                    .map(member -> member.getBlockPos()).filter(at -> !at.equals(pos)).toList();
        }

        @Override public List<BlockPos> wiringMounts(BlockPos device) {
            return TableHolderBlock.holderMounts(world, device, world::loaded);
        }

        @Override public List<BlockPos> docked(BlockPos pos) {
            var state = world.getBlockState(pos);
            var result = new ArrayList<BlockPos>();
            if (state.getBlock() instanceof ModularTableBaseBlock) {
                var support = ModularTableBaseBlock.support(state, pos);
                if (world.getBlockState(support).is(ModBlocks.AVIONICS_COMPUTER.get())) result.add(support);
            } else if (state.is(ModBlocks.AVIONICS_COMPUTER.get())) {
                for (Direction direction : Direction.values()) {
                    var neighbor = world.getBlockState(pos.relative(direction));
                    if (neighbor.getBlock() instanceof ModularTableBaseBlock
                            && ModularTableBaseBlock.support(neighbor, pos.relative(direction)).equals(pos)) {
                        result.add(pos.relative(direction));
                    }
                }
            }
            return result;
        }

        @Override public String endpointType(BlockPos pos) {
            var state = world.getBlockState(pos);
            if (state.getBlock() instanceof ModularTableBaseBlock) return "modular_table";
            if (state.is(ModBlocks.AVIONICS_COMPUTER.get())) return "avionics_computer";
            return sensors.get(pos); // never the holder
        }
    }

    /** T0 T1 T2 on a holder under T1, a wire from a connector on the holder to the computer, which has a sensor wired on. */
    private Access cabin(boolean withTable) {
        var access = new Access(tables);
        var world = access.world;
        world.set(HOLDER, holder(Direction.UP));
        if (withTable) for (var pos : List.of(T0, T1, T2)) world.set(pos, table(Direction.UP));
        world.set(COMPUTER, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        access.sensors.put(SENSOR, "radar_altimeter");
        access.connector(HOLDER_WIRE, HOLDER, COMPUTER_WIRE);
        access.connector(COMPUTER_WIRE, COMPUTER, HOLDER_WIRE, SENSOR_WIRE);
        access.connector(SENSOR_WIRE, SENSOR, COMPUTER_WIRE);
        if (withTable) for (var pos : List.of(T0, T1, T2)) {
            tables.put(pos, new ModularTableBlockEntity(pos, world.getBlockState(pos)));
        }
        return access;
    }

    private static Set<String> types(List<NetworkDevice> devices) {
        return devices.stream().map(NetworkDevice::type).collect(Collectors.toSet());
    }

    @Test
    void theComputerSeesTheTableCarriedByTheHolderAndNeverTheHolder() {
        var access = cabin(true);
        var snapshot = NetworkDiscovery.discover(COMPUTER, access, 64);
        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(Set.of("modular_table", "radar_altimeter"), types(snapshot.devices()));
        assertEquals(2, snapshot.endpointCount(), "the held table and the sensor: the holder adds no device");
        var table = snapshot.devices().stream().filter(device -> device.type().equals("modular_table")).findFirst().orElseThrow();
        assertEquals(new NetworkDevice("modular_table", T1.getX() - COMPUTER.getX(), T1.getY() - COMPUTER.getY(),
                T1.getZ() - COMPUTER.getZ()), table, "the table on the flange, not the holder under it");
        assertNull(access.endpointType(HOLDER));
    }

    @Test
    void theHeldTableSeesTheComputerAndTheSensorThroughTheWireOnTheHolder() {
        var access = cabin(true);
        var snapshot = NetworkDiscovery.discover(T1, access, 64);
        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(Set.of("avionics_computer", "radar_altimeter"), types(snapshot.devices()));
        assertEquals(2, snapshot.endpointCount());
    }

    @Test
    void aConnectorOnTheHolderIsSeenFromItselfAsTheTableOnTheNetwork() {
        var access = cabin(true);
        var snapshot = NetworkDiscovery.discoverFromConnector(HOLDER_WIRE, access, 64);
        assertEquals(NetworkStatus.CONNECTED, snapshot.status());
        assertEquals(Set.of("modular_table", "avionics_computer", "radar_altimeter"), types(snapshot.devices()));
        assertEquals(3, snapshot.endpointCount());
    }

    @Test
    void aWireOnAnEmptyHolderConnectsNoDevice() {
        var access = cabin(false);
        var fromSensor = NetworkDiscovery.discover(SENSOR, access, 64);
        assertEquals(Set.of("avionics_computer"), types(fromSensor.devices()), "the holder is not a device");
        var viaHolder = NetworkDiscovery.discoverFromConnector(HOLDER_WIRE, access, 64);
        assertFalse(types(viaHolder.devices()).contains("modular_table"));
        assertEquals(2, viaHolder.endpointCount(), "computer and sensor only");
    }

    @Test
    void aTableNotOnTheHolderIsNotWiredByIt() {
        var access = cabin(true);
        // Next to the holder, not on its flange: neither side of the wire reaches the other.
        access.world.blocks.remove(HOLDER);
        access.world.set(HOLDER.east(), holder(Direction.UP));
        assertEquals(List.of(), TableHolderBlock.holderMounts(access.world, T1, access.world::loaded));
        var fromTable = NetworkDiscovery.discover(T1, access, 64);
        assertEquals(NetworkStatus.DISCONNECTED, fromTable.status());
    }

    @Test
    void aHolderFacingAwayFromTheTableDoesNotMountIt() {
        var access = cabin(true);
        access.world.set(HOLDER, holder(Direction.DOWN));
        assertEquals(List.of(), TableHolderBlock.holderMounts(access.world, T1, access.world::loaded));
        assertEquals(HOLDER, TableHolderBlock.resolveHost(access.world, HOLDER, access.world::loaded),
                "a holder pointing elsewhere stands for itself, so it connects nothing");
        assertNull(TableHolderBlock.resolveMountedTable(access.world, HOLDER));
    }

    @Test
    void theHostOfAConnectorOnAHolderIsTheMountedTableOnEveryFace() {
        for (Direction facing : Direction.values()) {
            var world = new TableStructureWorld();
            var holderPos = new BlockPos(5, 5, 5);
            var tablePos = TableHolderBlock.mountedTablePos(holder(facing), holderPos);
            assertEquals(holderPos.relative(facing), tablePos);
            assertEquals(holderPos, TableHolderBlock.resolveHost(world.set(holderPos, holder(facing)), holderPos, world::loaded),
                    "empty holder, " + facing);
            world.set(tablePos, table(facing));
            assertEquals(tablePos, TableHolderBlock.resolveMountedTable(world, holderPos), facing.toString());
            assertEquals(tablePos, TableHolderBlock.resolveHost(world, holderPos, world::loaded), facing.toString());
            assertEquals(List.of(holderPos), TableHolderBlock.holderMounts(world, tablePos, world::loaded));
            // A block that is not a holder resolves to itself.
            assertEquals(tablePos, TableHolderBlock.resolveHost(world, tablePos, world::loaded));
        }
    }

    @Test
    void anUnloadedNeighbourOfTheHolderMakesTheTableNetworkIncomplete() {
        var access = cabin(true);
        access.world.unloaded.add(HOLDER.below());
        var snapshot = NetworkDiscovery.discover(T1, access, 64);
        assertEquals(NetworkStatus.INCOMPLETE, snapshot.status());
        assertTrue(snapshot.devices().isEmpty());
        assertFalse(access.queried.contains(HOLDER.below()), "never asks the unloaded chunk");
    }

    @Test
    void anUnloadedTableInFrontOfTheHolderIsLeftUnresolvedSoItReadsAsNotLoaded() {
        var access = cabin(true);
        access.world.unloaded.add(T1);
        assertEquals(T1, TableHolderBlock.resolveHost(access.world, HOLDER, access.world::loaded));
        var snapshot = NetworkDiscovery.discover(COMPUTER, access, 64);
        assertEquals(NetworkStatus.INCOMPLETE, snapshot.status());
    }

    @Test
    void anyTableOfThePanelReadsTheNetworkOfTheOneOnTheHolder() {
        var access = cabin(true);
        var panel = TablePanel.of(tables.get(T0));
        assertEquals(3, panel.members().size());
        assertSame(tables.get(T0), panel.leader(), "the end table leads, and has no holder of its own");
        for (var member : List.of(T0, T1, T2)) {
            var snapshot = NetworkDiscovery.discover(member, access, 64);
            assertEquals(NetworkStatus.CONNECTED, snapshot.status(), member.toString());
            assertEquals(Set.of("avionics_computer", "radar_altimeter"), types(snapshot.devices()), member.toString());
        }
        // A member whose own network is complete wins over a leader without one.
        var source = ModularTableBlockEntity.pickSource(panel, position -> position.equals(T1)
                ? NetworkDiscovery.discover(position, access, 64) : NetworkSnapshot.disconnected());
        assertEquals(T1, source.position());
    }

    @Test
    void networkSignalsOfAnEndTableComeRelativeToItselfWhateverMemberFoundThem() {
        var access = cabin(true);
        var computer = NetworkDiscovery.discover(T1, access, 64).devices().stream()
                .filter(device -> device.type().equals("avionics_computer")).findFirst().orElseThrow();
        // Found from T1 at (1,1,0); from T0 at (0,1,0) the computer is one block further east.
        var fromT0 = TablePeripheral.relativeTo(computer, T1, T0);
        assertEquals(new NetworkDevice("avionics_computer", COMPUTER.getX() - T0.getX(), COMPUTER.getY() - T0.getY(),
                COMPUTER.getZ() - T0.getZ()), fromT0);
        assertEquals(computer, TablePeripheral.relativeTo(computer, T1, T1), "from the same table nothing moves");
    }

    @Test
    void aSecondHolderWiredFromTheOtherSideOfTheFirstIsOnTheNetwork() {
        var access = cabin(true);
        BlockPos otherHolder = new BlockPos(1, 0, -10), otherTable = otherHolder.above();
        BlockPos out = HOLDER.north(), in = otherHolder.south();
        access.world.set(otherHolder, holder(Direction.UP));
        access.world.set(otherTable, table(Direction.UP));
        tables.put(otherTable, new ModularTableBlockEntity(otherTable, access.world.getBlockState(otherTable)));
        access.connector(out, HOLDER, in);
        access.connector(in, otherHolder, out);

        var fromComputer = NetworkDiscovery.discover(COMPUTER, access, 64);
        assertEquals(NetworkStatus.CONNECTED, fromComputer.status());
        assertTrue(fromComputer.devices().contains(new NetworkDevice("modular_table", otherTable.getX() - COMPUTER.getX(),
                otherTable.getY() - COMPUTER.getY(), otherTable.getZ() - COMPUTER.getZ())), fromComputer.toString());
        var fromOther = NetworkDiscovery.discover(otherTable, access, 64);
        assertEquals(Set.of("modular_table", "avionics_computer", "radar_altimeter"), types(fromOther.devices()));
    }

    @Test
    void onlyThisModsBlocksRelay() {
        assertTrue(AvionicsNetworkManager.relaysThrough(holder(Direction.UP)));
        assertTrue(AvionicsNetworkManager.relaysThrough(table(Direction.UP)));
        assertTrue(AvionicsNetworkManager.relaysThrough(ModBlocks.TERRAIN_SCANNER.get().defaultBlockState()));
        assertFalse(AvionicsNetworkManager.relaysThrough(TableStructureWorld.stone()));
    }

    @Test
    void aCableLeavingAnEndTableOfThePanelBranchesTheNetwork() {
        var access = cabin(true);
        BlockPos scanner = new BlockPos(-20, 1, 0), out = T0.west(), in = scanner.east();
        access.sensors.put(scanner, "terrain_scanner");
        access.connector(out, T0, in);
        access.connector(in, scanner, out);

        var fromComputer = NetworkDiscovery.discover(COMPUTER, access, 64);
        assertEquals(Set.of("modular_table", "radar_altimeter", "terrain_scanner"), types(fromComputer.devices()));
        var fromScanner = NetworkDiscovery.discover(scanner, access, 64);
        assertEquals(Set.of("modular_table", "avionics_computer", "radar_altimeter"), types(fromScanner.devices()));
    }
}
