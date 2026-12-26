package com.radaeli.aeronauticsflybyinstruments.avionics;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Event-invalidated, per-level topology cache. World traversal only occurs on query or dirty events. */
public final class AvionicsNetworkManager {
    private static final Map<Level, Map<BlockPos, NetworkSnapshot>> CACHE = new WeakHashMap<>();
    private static final Map<Level, Map<BlockPos, NetworkSnapshot>> CONNECTOR_CACHE = new WeakHashMap<>();
    private static final Map<Level, Set<PeripheralEvents.Bridge>> ATTACHED_PERIPHERALS = new WeakHashMap<>();
    private static final Set<PeripheralEvents.Bridge> PENDING_BASELINES = new HashSet<>();
    private static final Set<Level> DIRTY_LEVELS = new HashSet<>();

    private AvionicsNetworkManager() {}

    /**
     * Never query {@link ServerLevel} chunks from non-server threads (e.g. CC:Tweaked computer worker threads):
     * {@code ServerChunkCache.getChunk} blocks on {@code mainThreadProcessor}, which deadlocks if called under {@code CACHE}.
     */
    private static boolean canAccessOnCurrentThread(Level level) {
        if (level == null || level.isClientSide) return false;
        if (level instanceof ServerLevel serverLevel && serverLevel.getServer() != null) {
            return serverLevel.getServer().isSameThread();
        }
        return true;
    }

    /** Only this mod's blocks relay the network; vanilla and other mods' blocks, devices among them, do not. */
    public static boolean relaysThrough(BlockState state) {
        return AeronauticsFlyByInstruments.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
    }

    public static NetworkSnapshot snapshot(Level level, BlockPos position) {
        if (!canAccessOnCurrentThread(level)) return NetworkSnapshot.disconnected();
        BlockPos origin = position.immutable();
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(level, ignored -> new HashMap<>()).computeIfAbsent(origin,
                    ignored -> NetworkDiscovery.discover(origin, new LevelAccess(level), ModConfig.MAX_AVIONICS_NETWORK_BLOCKS.get()));
        }
    }

    /** Network of a wire connector, for the Wiring View. Cached and invalidated like {@link #snapshot}. */
    public static NetworkSnapshot connectorSnapshot(Level level, BlockPos connector) {
        if (!canAccessOnCurrentThread(level)) return NetworkSnapshot.disconnected();
        BlockPos origin = connector.immutable();
        synchronized (CACHE) {
            return CONNECTOR_CACHE.computeIfAbsent(level, ignored -> new HashMap<>()).computeIfAbsent(origin,
                    ignored -> NetworkDiscovery.discoverFromConnector(origin, new LevelAccess(level),
                            ModConfig.MAX_AVIONICS_NETWORK_BLOCKS.get()));
        }
    }

    /** Reads published channels from endpoints in the complete physical network without loading chunks. */
    public static List<ConnectedSignal> connectedSignals(Level level, BlockPos origin) {
        NetworkSnapshot topology = snapshot(level, origin);
        if (topology.status() != NetworkStatus.CONNECTED) return List.of();
        List<ConnectedSignal> result = new ArrayList<>();
        for (NetworkDevice device : withJoinedTables(level, origin, topology.devices())) {
            BlockPos position = origin.offset(device.x(), device.y(), device.z());
            if (!level.hasChunkAt(position)) continue;
            for (AvionicsDataChannel<?> signal : AvionicsEndpoints.signalsOf(level, level.getBlockEntity(position))) {
                result.add(new ConnectedSignal(device, signal));
            }
        }
        return List.copyOf(result);
    }

    /**
     * Joined modular tables are one panel: a wire on any of them puts every joined table on the network. Discovery
     * follows the connectors of the whole panel but counts only the tables a wire reaches, so each table found is
     * expanded to its panel here. The origin's own panel stays out, as the origin itself does.
     */
    public static List<NetworkDevice> withJoinedTables(Level level, BlockPos origin, List<NetworkDevice> devices) {
        Set<BlockPos> seen = new HashSet<>();
        Set<BlockPos> own = new HashSet<>();
        if (level.hasChunkAt(origin) && level.getBlockEntity(origin) instanceof ModularTableBlockEntity originTable) {
            for (var member : TablePanel.of(originTable).members()) own.add(member.getBlockPos());
        }
        List<NetworkDevice> result = new ArrayList<>();
        for (NetworkDevice device : devices) {
            BlockPos position = origin.offset(device.x(), device.y(), device.z());
            if (seen.add(position) && !own.contains(position)) result.add(device);
            if (!"modular_table".equals(device.type()) || !level.hasChunkAt(position)
                    || !(level.getBlockEntity(position) instanceof ModularTableBlockEntity table)) continue;
            for (var member : TablePanel.of(table).members()) {
                BlockPos at = member.getBlockPos();
                if (own.contains(at) || !seen.add(at)) continue;
                result.add(new NetworkDevice(device.type(), at.getX() - origin.getX(), at.getY() - origin.getY(),
                        at.getZ() - origin.getZ()));
            }
        }
        return List.copyOf(result);
    }

    public record ConnectedSignal(NetworkDevice device, AvionicsDataChannel<?> channel) {}

    public static void register(PeripheralEvents.Bridge peripheral, Level level) {
        if (level == null || level.isClientSide) return;
        synchronized (ATTACHED_PERIPHERALS) {
            ATTACHED_PERIPHERALS.computeIfAbsent(level, ignored -> new HashSet<>()).add(peripheral);
            PENDING_BASELINES.add(peripheral);
        }
    }

    public static void unregister(PeripheralEvents.Bridge peripheral, Level level) {
        synchronized (ATTACHED_PERIPHERALS) {
            PENDING_BASELINES.remove(peripheral);
            if (level == null || level.isClientSide) return;
            Set<PeripheralEvents.Bridge> set = ATTACHED_PERIPHERALS.get(level);
            if (set != null) {
                set.remove(peripheral);
                if (set.isEmpty()) ATTACHED_PERIPHERALS.remove(level);
            }
        }
    }

    public static void markDirty(Level level) {
        if (level == null || level.isClientSide) return;
        synchronized (DIRTY_LEVELS) {
            DIRTY_LEVELS.add(level);
        }
    }

    public static void clearLevel(Level level) {
        synchronized (CACHE) {
            CACHE.remove(level);
            CONNECTOR_CACHE.remove(level);
        }
        synchronized (ATTACHED_PERIPHERALS) {
            Set<PeripheralEvents.Bridge> removed = ATTACHED_PERIPHERALS.remove(level);
            if (removed != null) PENDING_BASELINES.removeAll(removed);
        }
        synchronized (DIRTY_LEVELS) { DIRTY_LEVELS.remove(level); }
    }

    /** Called at server tick end; multiple block/chunk events are coalesced into one refresh. */
    public static void flushDirty() {
        Set<Level> dirty;
        synchronized (DIRTY_LEVELS) {
            dirty = Set.copyOf(DIRTY_LEVELS);
            DIRTY_LEVELS.clear();
        }
        for (Level level : dirty) {
            synchronized (CACHE) {
                CACHE.remove(level);
                CONNECTOR_CACHE.remove(level);
            }
            Set<PeripheralEvents.Bridge> peripherals;
            synchronized (ATTACHED_PERIPHERALS) {
                peripherals = new HashSet<>(ATTACHED_PERIPHERALS.getOrDefault(level, Set.of()));
            }
            peripherals.forEach(PeripheralEvents.Bridge::refreshNetworkAndNotify);
        }
        Set<PeripheralEvents.Bridge> pending;
        synchronized (ATTACHED_PERIPHERALS) {
            if (PENDING_BASELINES.isEmpty()) return;
            pending = Set.copyOf(PENDING_BASELINES);
            PENDING_BASELINES.clear();
        }
        pending.forEach(PeripheralEvents.Bridge::ensureBaseline);
    }

    private record LevelAccess(Level level) implements NetworkAccess {
        @Override public boolean isLoaded(BlockPos pos) { return level.hasChunkAt(pos); }
        @Override public WireConnectorView wireConnector(BlockPos pos) {
            if (!isLoaded(pos) || !(level.getBlockEntity(pos) instanceof WireNodeBlockEntity node) || !node.isConnector()) {
                return null;
            }
            // A connector on a Table Holder stands for the table the holder carries (none: the holder, no device).
            return new WireConnectorView(TableHolderBlock.resolveHost(level, node.wireHost(), this::isLoaded),
                    node.farEnds());
        }
        @Override public boolean relays(BlockPos pos) {
            return isLoaded(pos) && relaysThrough(level.getBlockState(pos));
        }
        @Override public List<BlockPos> docked(BlockPos pos) {
            if (!isLoaded(pos)) return List.of();
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof ModularTableBaseBlock) {
                BlockPos support = ModularTableBaseBlock.support(state, pos);
                return isLoaded(support) && level.getBlockState(support).is(ModBlocks.AVIONICS_COMPUTER.get())
                        ? List.of(support) : List.of();
            }
            if (!state.is(ModBlocks.AVIONICS_COMPUTER.get())) return List.of();
            var tables = new ArrayList<BlockPos>();
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = pos.relative(direction);
                if (!isLoaded(neighbor)) continue;
                var table = level.getBlockState(neighbor);
                if (table.getBlock() instanceof ModularTableBaseBlock
                        && ModularTableBaseBlock.support(table, neighbor).equals(pos)) tables.add(neighbor);
            }
            return tables;
        }
        @Override public List<BlockPos> joined(BlockPos pos) {
            if (!isLoaded(pos) || !(level.getBlockEntity(pos) instanceof ModularTableBlockEntity table)) return List.of();
            return TablePanel.of(table).members().stream().map(member -> member.getBlockPos())
                    .filter(at -> !at.equals(pos)).toList();
        }
        @Override public List<BlockPos> wiringMounts(BlockPos pos) {
            return TableHolderBlock.holderMounts(level, pos, this::isLoaded);
        }
        @Override public String endpointType(BlockPos pos) {
            if (!isLoaded(pos)) return null;
            return AvionicsEndpoints.typeOf(level.getBlockEntity(pos));
        }
    }
}
