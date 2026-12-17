package com.radaeli.aeronauticsflybyinstruments.systems;

import com.mojang.logging.LogUtils;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsDataChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsSensorEndpoint;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsSignalProvider;
import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorHeartbeat;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralBinding;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * System Probe: reads the tank or energy store of the block it is mounted on through NeoForge's standard
 * capabilities, so any mod's tanks and batteries work without code of their own (Create Fluid Tanks, diesel tanks,
 * FE accumulators...). It is also its own wire connector (routes kept by {@link WireNodeBlockEntity}). It publishes
 * the fill level on the avionics cable, judges it against the player's thresholds,
 * and gives off a comparator-like redstone signal (0 empty, 15 full) that a Redstone Link beside it can carry.
 */
public final class SystemProbeBlockEntity extends WireNodeBlockEntity implements AvionicsSensorEndpoint, AvionicsSignalProvider {
    public static final String TYPE = "system_probe";
    public static final String FLUID_RATIO = "system.fluid_ratio";
    public static final String FLUID_AMOUNT = "system.fluid_amount";
    public static final String FLUID_CAPACITY = "system.fluid_capacity";
    public static final String ENERGY_RATIO = "system.energy_ratio";
    public static final String ENERGY_STORED = "system.energy_stored";
    public static final String ENERGY_CAPACITY = "system.energy_capacity";
    public static final String ITEMS_RATIO = "system.items_ratio";
    public static final String ITEMS_AMOUNT = "system.items_amount";
    public static final String ITEMS_CAPACITY = "system.items_capacity";
    public static final String SEVERITY = "system.probe_severity";
    private static final Logger LOGGER = LogUtils.getLogger();

    private final PeripheralBinding<PeripheralEvents.Probe> peripheral =
            new PeripheralBinding<>(new PeripheralEvents.Probe() {});
    private final SensorHeartbeat heartbeat = new SensorHeartbeat();
    private SystemProbeConfig config = SystemProbeConfig.DEFAULT;
    private SystemProbeReading reading = SystemProbeReading.UNAVAILABLE;
    private int outputPower;
    private boolean loggedFailure;
    /** Capability lookups of the current target, kept across samples (rebuilt when the probe turns). */
    private TargetCaches caches;

    public SystemProbeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SYSTEM_PROBE_ENTITY.get(), pos, state);
    }

    @Override public String avionicsType() { return TYPE; }
    @Override public SensorAvailability sensorAvailability() { return heartbeat.snapshot(); }
    public PeripheralBinding<PeripheralEvents.Probe> peripheral() { return peripheral; }
    public SystemProbeConfig config() { return config; }
    public SystemProbeReading reading() { return reading; }
    public String label() { return config.effectiveLabel(reading.kind()); }
    public int severity() { return reading.ok() ? config.severity(reading.ratio()) : 0; }
    public int outputPower() { return outputPower; }

    /** The block being read and the face of it the probe touches. */
    public BlockPos targetPos() {
        return worldPosition.relative(facing().getOpposite());
    }

    public Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(SystemProbeBlock.FACING) ? state.getValue(SystemProbeBlock.FACING) : Direction.UP;
    }

    /** Applies new settings; false (and nothing changes) when they are invalid. */
    public boolean applyConfig(SystemProbeConfig updated) {
        if (updated == null || !updated.valid()) return false;
        if (updated.equals(config)) return true;
        config = updated;
        setChanged();
        sync();
        peripheral.events().publishConfiguration();
        if (level != null && !level.isClientSide) sample();
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SystemProbeBlockEntity probe) {
        if (level.isClientSide) return;
        probe.heartbeat.tick(level.getGameTime());
        int interval = scanInterval();
        long offset = Math.floorMod(pos.asLong(), (long) interval);
        if (probe.reading.gameTime() < 0 || Math.floorMod(level.getGameTime(), interval) == offset) probe.sample();
    }

    /** Reads the target now (server only). */
    public void sample() {
        if (level == null || level.isClientSide) return;
        long now = level.getGameTime();
        SystemProbeReading updated;
        try {
            updated = level instanceof ServerLevel server
                    ? caches(server).read(level, config, now)
                    : read(level, targetPos(), facing(), config, now);
            loggedFailure = false;
        } catch (RuntimeException exception) {
            if (!loggedFailure) {
                LOGGER.warn("System Probe read failed at {}", worldPosition, exception);
                loggedFailure = true;
            }
            updated = new SystemProbeReading(SystemProbeReading.Status.NO_TARGET, SystemProbeReading.Kind.NONE, 0, 0, now);
        }
        accept(updated);
    }

    void accept(SystemProbeReading updated) {
        SystemProbeReading previous = reading;
        reading = updated;
        heartbeat.sampled(updated.ok() || updated.status() == SystemProbeReading.Status.NO_TARGET
                ? ReadingStatus.VALID : ReadingStatus.UNAVAILABLE, updated.gameTime());
        int power = power(updated);
        if (power != outputPower) {
            outputPower = power;
            if (level != null && !level.isClientSide) level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
        if (changed(previous, updated)) {
            sync();
            peripheral.events().publishReading();
        }
    }

    /** Comparator-like output: 0 without a reading or when empty, 1..15 with any content. */
    public static int power(SystemProbeReading reading) {
        if (!reading.ok() || reading.amount() <= 0) return 0;
        return Math.clamp((int) Math.floor(reading.ratio() * 14.0) + 1, 1, 15);
    }

    /** A change worth telling clients and Lua about: status, kind, or 1% of the level. */
    static boolean changed(SystemProbeReading previous, SystemProbeReading updated) {
        if (previous.status() != updated.status() || previous.kind() != updated.kind()) return true;
        if (!updated.ok()) return false;
        return previous.capacity() != updated.capacity()
                || Math.round(previous.ratio() * 100) != Math.round(updated.ratio() * 100);
    }

    /** Sums every tank (or energy store, or item slot) of the block at {@code target}, seen from {@code side}. */
    public static SystemProbeReading read(Level level, BlockPos target, Direction side, SystemProbeConfig config,
                                          long now) {
        boolean items = config.mode() == SystemProbeConfig.Mode.ITEMS;
        return read(level.hasChunkAt(target), config.mode(), now,
                () -> either(level.getCapability(Capabilities.FluidHandler.BLOCK, target, side),
                        () -> level.getCapability(Capabilities.FluidHandler.BLOCK, target, null)),
                () -> either(level.getCapability(Capabilities.EnergyStorage.BLOCK, target, side),
                        () -> level.getCapability(Capabilities.EnergyStorage.BLOCK, target, null)),
                items ? () -> either(level.getCapability(Capabilities.ItemHandler.BLOCK, target, side),
                        () -> level.getCapability(Capabilities.ItemHandler.BLOCK, target, null)) : () -> null,
                config.filter());
    }

    static SystemProbeReading read(boolean loaded, SystemProbeConfig.Mode mode, long now,
                                   Supplier<IFluidHandler> fluidHandler, Supplier<IEnergyStorage> energyStorage) {
        return read(loaded, mode, now, fluidHandler, energyStorage, () -> null, List.of());
    }

    /** The reading from the capabilities found: the face toward the probe first, then the block's unsided one. */
    static SystemProbeReading read(boolean loaded, SystemProbeConfig.Mode mode, long now,
                                   Supplier<IFluidHandler> fluidHandler, Supplier<IEnergyStorage> energyStorage,
                                   Supplier<IItemHandler> itemHandler,
                                   List<net.minecraft.resources.ResourceLocation> filter) {
        if (!loaded) return new SystemProbeReading(SystemProbeReading.Status.UNAVAILABLE,
                SystemProbeReading.Kind.NONE, 0, 0, now);
        SystemProbeReading.Totals fluid = null;
        SystemProbeReading.Totals energy = null;
        SystemProbeReading.Totals items = null;
        if (mode == SystemProbeConfig.Mode.ITEMS) {
            IItemHandler handler = itemHandler.get();
            if (handler != null) items = itemTotals(handler, wantedItems(filter));
        } else {
            if (mode != SystemProbeConfig.Mode.ENERGY) {
                IFluidHandler handler = fluidHandler.get();
                if (handler != null) fluid = fluidTotals(handler);
            }
            if (mode != SystemProbeConfig.Mode.FLUID) {
                IEnergyStorage storage = energyStorage.get();
                if (storage != null) energy = new SystemProbeReading.Totals(Math.max(0, storage.getEnergyStored()),
                        Math.max(0, storage.getMaxEnergyStored()));
            }
        }
        return SystemProbeReading.resolve(mode, fluid, energy, items, now);
    }

    /** The items the filter names (unknown ids are skipped); empty means every item counts. */
    static java.util.Set<Item> wantedItems(List<net.minecraft.resources.ResourceLocation> filter) {
        java.util.Set<Item> wanted = new java.util.HashSet<>();
        for (var id : filter) BuiltInRegistries.ITEM.getOptional(id).ifPresent(wanted::add);
        return wanted;
    }

    /** Every slot of the inventory, so a Create Vault asked through any of its blocks counts the whole vault. */
    static SystemProbeReading.Totals itemTotals(IItemHandler handler, java.util.Set<Item> wanted) {
        int slots = Math.max(0, handler.getSlots());
        long[] counts = new long[slots];
        int[] limits = new int[slots];
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.isEmpty() || !wanted.isEmpty() && !wanted.contains(stack.getItem())) continue;
            counts[slot] = stack.getCount();
            limits[slot] = Math.max(1, Math.min(stack.getMaxStackSize(), handler.getSlotLimit(slot)));
        }
        return SystemProbeReading.Totals.ofItems(slots, counts, limits);
    }

    private static <T> T either(T first, Supplier<T> fallback) {
        return first != null ? first : fallback.get();
    }

    private TargetCaches caches(ServerLevel server) {
        BlockPos target = targetPos();
        Direction side = facing();
        if (caches == null || caches.level != server || !caches.target.equals(target) || caches.side != side) {
            caches = new TargetCaches(server, target, side,
                    BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, server, target, side),
                    BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, server, target, null),
                    BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, server, target, side),
                    BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, server, target, null),
                    BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, server, target, side),
                    BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, server, target, null));
        }
        return caches;
    }

    /** NeoForge capability caches of one target, so a sample does not search the providers again. */
    private record TargetCaches(ServerLevel level, BlockPos target, Direction side,
                                BlockCapabilityCache<IFluidHandler, Direction> fluidSided,
                                BlockCapabilityCache<IFluidHandler, Direction> fluidAny,
                                BlockCapabilityCache<IEnergyStorage, Direction> energySided,
                                BlockCapabilityCache<IEnergyStorage, Direction> energyAny,
                                BlockCapabilityCache<IItemHandler, Direction> itemSided,
                                BlockCapabilityCache<IItemHandler, Direction> itemAny) {
        SystemProbeReading read(Level level, SystemProbeConfig config, long now) {
            return SystemProbeBlockEntity.read(level.hasChunkAt(target), config.mode(), now,
                    () -> either(fluidSided.getCapability(), fluidAny::getCapability),
                    () -> either(energySided.getCapability(), energyAny::getCapability),
                    () -> either(itemSided.getCapability(), itemAny::getCapability), config.filter());
        }
    }

    static SystemProbeReading.Totals fluidTotals(IFluidHandler handler) {
        int tanks = Math.max(0, handler.getTanks());
        long[] amounts = new long[tanks];
        long[] capacities = new long[tanks];
        for (int tank = 0; tank < tanks; tank++) {
            amounts[tank] = handler.getFluidInTank(tank).getAmount();
            capacities[tank] = handler.getTankCapacity(tank);
        }
        return SystemProbeReading.Totals.of(amounts, capacities);
    }

    @Override
    public List<AvionicsDataChannel<?>> avionicsSignals() {
        long time = Math.max(0, reading.gameTime());
        List<AvionicsDataChannel<?>> result = new ArrayList<>();
        var metadata = java.util.Map.<String, Object>of("label", label());
        boolean fluid = reading.ok() && reading.kind() == SystemProbeReading.Kind.FLUID;
        boolean energy = reading.ok() && reading.kind() == SystemProbeReading.Kind.ENERGY;
        result.add(channel(FLUID_RATIO, fluid, reading.ratio(), "ratio", time, metadata));
        result.add(channel(FLUID_AMOUNT, fluid, reading.amount(), "mB", time, metadata));
        result.add(channel(FLUID_CAPACITY, fluid, reading.capacity(), "mB", time, metadata));
        result.add(channel(ENERGY_RATIO, energy, reading.ratio(), "ratio", time, metadata));
        result.add(channel(ENERGY_STORED, energy, reading.amount(), "FE", time, metadata));
        result.add(channel(ENERGY_CAPACITY, energy, reading.capacity(), "FE", time, metadata));
        boolean items = reading.ok() && reading.kind() == SystemProbeReading.Kind.ITEMS;
        result.add(channel(ITEMS_RATIO, items, reading.ratio(), "ratio", time, metadata));
        result.add(channel(ITEMS_AMOUNT, items, reading.displayAmount(), "slots", time, metadata));
        result.add(channel(ITEMS_CAPACITY, items, reading.displayCapacity(), "slots", time, metadata));
        result.add(new AvionicsDataChannel<>(SEVERITY, reading.ok()
                ? SensorReading.valid(severity(), "severity", time)
                : SensorReading.<Integer>unavailable("severity", time), metadata));
        return List.copyOf(result);
    }

    private static AvionicsDataChannel<Double> channel(String name, boolean valid, double value, String unit, long time,
                                                       java.util.Map<String, Object> metadata) {
        return new AvionicsDataChannel<>(name, valid ? SensorReading.valid(value, unit, time)
                : SensorReading.unavailable(unit, time), metadata);
    }

    private static int scanInterval() {
        try {
            return ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get();
        } catch (IllegalStateException unloaded) {
            return ModConfig.SENSOR_SCAN_INTERVAL_TICKS.getDefault();
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override public void onChunkUnloaded() { heartbeat.invalidate(); super.onChunkUnloaded(); }
    @Override public void setRemoved() { heartbeat.invalidate(); caches = null; super.setRemoved(); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("ProbeConfig", config.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        config = tag.contains("ProbeConfig", Tag.TAG_COMPOUND)
                ? SystemProbeConfig.load(tag.getCompound("ProbeConfig")) : SystemProbeConfig.DEFAULT;
        if (tag.contains("Reading", Tag.TAG_COMPOUND)) {
            CompoundTag saved = tag.getCompound("Reading");
            SystemProbeReading.Status status = SystemProbeReading.Status.UNAVAILABLE;
            SystemProbeReading.Kind kind = SystemProbeReading.Kind.NONE;
            try { status = SystemProbeReading.Status.valueOf(saved.getString("Status")); } catch (IllegalArgumentException ignored) { }
            try { kind = SystemProbeReading.Kind.valueOf(saved.getString("Kind")); } catch (IllegalArgumentException ignored) { }
            reading = new SystemProbeReading(status, kind, saved.getLong("Amount"), saved.getLong("Capacity"),
                    saved.getLong("Time"));
        }
    }

    /** Clients get the settings and the last reading (for tooltips and goggles-style readers). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        CompoundTag saved = new CompoundTag();
        saved.putString("Status", reading.status().name());
        saved.putString("Kind", reading.kind().name());
        saved.putLong("Amount", reading.amount());
        saved.putLong("Capacity", reading.capacity());
        saved.putLong("Time", reading.gameTime());
        tag.put("Reading", saved);
        return tag;
    }

}
