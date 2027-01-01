package com.radaeli.aeronauticsflybyinstruments.io;

import com.mojang.logging.LogUtils;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsDataChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsSensorEndpoint;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsSignalProvider;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice;
import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorHeartbeat;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralBinding;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoCatalog;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoContext;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandKind;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandValues;
import com.radaeli.aeronauticsflybyinstruments.io.command.OutputArbiter;
import com.radaeli.aeronauticsflybyinstruments.io.command.RedstoneMeaning;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * I/O Port: samples everything its host block says (see {@link IoCatalog}), publishes it on the avionics cable under
 * the player's labels, and drives its host with redstone as {@link IoOutput} commands. Also its own wire connector.
 * The port has a stable id, so later logic can point at it whatever it is renamed to.
 */
public final class IoPortBlockEntity extends WireNodeBlockEntity implements AvionicsSensorEndpoint, AvionicsSignalProvider {
    public static final String TYPE = "io_port";
    /** Prefix of the channels on the network, so they never collide with another device's. */
    public static final String CHANNEL_PREFIX = "io.";
    /** The port's own output, listed with the host's channels so it can carry a label and be written by it. */
    public static final String OUTPUT_CHANNEL = "output";
    private static final Set<String> TEXT_CHANNELS = Set.of("block", "item", "keys", "heat_level", "mode", "phase",
            "text", "tyre", "block_id", "item_id", "tyre_id");
    /** Long enough for every diode and block to see the signal rise. */
    private static final int EVENT_PULSE_TICKS = 4;
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Why a label was refused; {@code holder} names the port that already uses it. */
    public record LabelResult(Status status, String holder) {
        public enum Status { OK, DUPLICATE, UNKNOWN_CHANNEL }

        public boolean ok() {
            return status == Status.OK;
        }
    }

    private static final LabelResult LABEL_OK = new LabelResult(LabelResult.Status.OK, "");

    private final PeripheralBinding<PeripheralEvents.IoPort> peripheral =
            new PeripheralBinding<>(new PeripheralEvents.IoPort() {});
    private final SensorHeartbeat heartbeat = new SensorHeartbeat();
    private final IoOutput output = new IoOutput();
    private final Map<String, String> labels = new LinkedHashMap<>();
    private UUID portId = UUID.randomUUID();
    private String name = "";
    private List<IoValue> values = List.of();
    private long sampledAt = -1;
    private boolean sampleRequested = true;
    private boolean loggedFailure;
    /** The redstone level the world was last told about. */
    private int applied;
    /** Who has the redstone output. */
    private final OutputArbiter arbiter = new OutputArbiter();
    private final PortCommands commands = new PortCommands(this);

    public IoPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.IO_PORT_ENTITY.get(), pos, state);
    }

    @Override public String avionicsType() { return TYPE; }
    @Override public SensorAvailability sensorAvailability() { return heartbeat.snapshot(); }
    public PeripheralBinding<PeripheralEvents.IoPort> peripheral() { return peripheral; }
    public UUID portId() { return portId; }
    public String name() { return name; }
    public IoOutput output() { return output; }
    public PortCommands commands() { return commands; }
    public int outputPower() { return applied; }
    public Map<String, String> labels() { return Map.copyOf(labels); }
    public String label(String channel) { return labels.getOrDefault(channel, ""); }

    public Direction face() {
        BlockState state = getBlockState();
        return state.hasProperty(IoPortBlock.FACING) ? state.getValue(IoPortBlock.FACING) : Direction.UP;
    }

    public BlockPos hostPos() {
        return worldPosition.relative(face().getOpposite());
    }

    @Nullable
    public BlockState hostState() {
        return level != null && level.hasChunkAt(hostPos()) ? level.getBlockState(hostPos()) : null;
    }

    /** The host as the readers take it, or null while it is not loaded or there is no block. */
    @Nullable
    public IoContext hostContext() {
        BlockState state = hostState();
        if (state == null || state.isAir()) return null;
        return new IoContext(level, hostPos(), state, level.getBlockEntity(hostPos()), face());
    }

    /** The last sample of the host, then the port's own output. */
    public List<IoValue> values() {
        List<IoValue> result = new ArrayList<>(values);
        result.add(new IoValue(OUTPUT_CHANNEL, "", (double) applied));
        return result;
    }

    /** The reading of {@code channel}, sampled now if the port never did; null if the host has no such channel. */
    @Nullable
    public IoValue value(String channel) {
        if (sampledAt < 0) sample();
        for (IoValue value : values()) {
            if (value.channel().equals(channel)) return value;
        }
        return null;
    }

    public void requestSample() {
        sampleRequested = true;
    }

    void serverTick() {
        if (level == null || level.isClientSide) return;
        long now = level.getGameTime();
        heartbeat.tick(now);
        int interval = scanInterval();
        if (arbiter.expire(now)) outputFreed();
        commands.tick(now);
        if (sampleRequested || Math.floorMod(now + worldPosition.asLong(), (long) interval) == 0) sample();
        applyOutput();
        output.tick();
    }

    /** Reads the host now (server only). */
    public void sample() {
        if (level == null || level.isClientSide) return;
        sampleRequested = false;
        long now = level.getGameTime();
        IoContext context = hostContext();
        List<IoValue> updated = context == null ? List.of() : IoCatalog.read(context, this::readFailed);
        sampledAt = now;
        heartbeat.sampled(ReadingStatus.VALID, now);
        if (!updated.equals(values)) {
            values = updated;
            peripheral.events().publishReading();
        }
    }

    private void readFailed(Throwable failure) {
        if (!loggedFailure) {
            LOGGER.warn("I/O Port read failed at {}", worldPosition, failure);
            loggedFailure = true;
        }
    }

    /** Puts the commanded level into the world: the lit indicator, and the neighbours of the port and of its host. */
    private void applyOutput() {
        if (level == null) return;
        int value = output.value();
        BlockState state = getBlockState();
        boolean lit = state.hasProperty(IoPortBlock.POWERED) && state.getValue(IoPortBlock.POWERED);
        if (value == applied && lit == value > 0) return;
        applied = value;
        setChanged();
        if (state.hasProperty(IoPortBlock.POWERED) && lit != value > 0) {
            level.setBlock(worldPosition, state.setValue(IoPortBlock.POWERED, value > 0), Block.UPDATE_ALL);
        }
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        level.updateNeighborsAt(hostPos(), getBlockState().getBlock());
        peripheral.events().publishOutput();
    }

    // ---- commands, from the screen and from computers (server thread) ----

    public void setName(String value) {
        String cleaned = IoLabels.clean(value);
        if (cleaned.equals(name)) return;
        name = cleaned;
        changed();
    }

    /**
     * Sets or, with an empty text, removes the label of a channel. A label already used by another channel of this
     * port or of any port on the same network is refused.
     */
    public LabelResult setLabel(String channel, String text) {
        String label = IoLabels.clean(text);
        if (label.isEmpty()) {
            if (labels.remove(channel) != null) changed();
            return LABEL_OK;
        }
        if (value(channel) == null) return new LabelResult(LabelResult.Status.UNKNOWN_CHANNEL, "");
        String key = IoLabels.key(label);
        for (IoPortBlockEntity port : networkPorts(level, worldPosition)) {
            for (var entry : port.publishedLabels().entrySet()) {
                boolean itself = port == this && entry.getKey().equals(channel);
                if (!itself && IoLabels.key(entry.getValue()).equals(key)) {
                    return new LabelResult(LabelResult.Status.DUPLICATE, port.name());
                }
            }
        }
        if (!label.equals(labels.put(channel, label))) changed();
        return LABEL_OK;
    }

    /** The labelled numbers (a yes is 1) as gauge and EICAS sources, at the given position. */
    public List<SystemSource> systemSources(int x, int y, int z) {
        Map<String, Double> numbers = new LinkedHashMap<>();
        for (IoValue value : values()) {
            Double number = value.asNumber();
            if (number != null) numbers.put(value.channel(), number);
        }
        numbers.put(OUTPUT_CHANNEL, (double) outputPower());
        List<SystemSource> result = new ArrayList<>();
        publishedLabels().forEach((channel, label) -> {
            if (TEXT_CHANNELS.contains(channel)) return;
            Double number = numbers.get(channel);
            if (number == null) {
                result.add(SystemSource.unavailable(TYPE, label, x, y, z, SystemSource.NO_TARGET));
                return;
            }
            IoRanges.Scaled scaled = IoRanges.scale(channel, number, numbers);
            String unit = OUTPUT_CHANNEL.equals(channel) ? "" : value(channel).unit();
            result.add(SystemSource.io(label, x, y, z, number, scaled == null ? Double.NaN : scaled.ratio(),
                    scaled == null ? Double.NaN : scaled.full(), unit));
        });
        return result;
    }

    /** Labels of the channels the host has now; labels of a block that was replaced wait unseen. */
    public Map<String, String> publishedLabels() {
        if (sampledAt < 0) sample();
        Map<String, String> result = new LinkedHashMap<>();
        for (IoValue value : values()) {
            String label = labels.get(value.channel());
            if (label != null) result.put(value.channel(), label);
        }
        return result;
    }

    /** What the redstone output does to the block the port sits on; null where it does nothing. */
    @Nullable
    public CommandSpec redstoneCommand() {
        IoContext host = hostContext();
        return host == null ? null : RedstoneMeaning.of(host);
    }

    /** Who has the output now, or null while it follows the screen or the safe value. */
    @Nullable
    public CommandOwner outputOwner() {
        return arbiter.owner();
    }

    public void setOutputEnabled(boolean enabled) {
        if (output.enabled() == enabled) return;
        output.setEnabled(enabled);
        arbiter.clear();
        outputChanged();
    }

    /** The value of the screen. Takes the output back from a computer, as always; a flow or an autopilot keeps it. */
    public void setManualOutput(int value) {
        CommandOwner owner = arbiter.owner();
        if (owner != null && owner.kind().leased()) {
            output.storeManual(value);
        } else {
            if (owner != null) arbiter.release(CommandOwner.computer((int) owner.id().getLeastSignificantBits()));
            output.setManual(value);
        }
        outputChanged();
    }

    public void setSafeOutput(int value) {
        output.setSafe(value);
        outputChanged();
    }

    /** The player takes the output: nobody else gets it until {@link #giveBackOutput}. */
    public void takeOverOutput() {
        if (!output.enabled() || level == null) return;
        arbiter.claim(CommandOwner.SCREEN, 0, level.getGameTime());
        output.release();
        outputChanged();
    }

    public void giveBackOutput() {
        if (!arbiter.release(CommandOwner.SCREEN)) return;
        var next = arbiter.next(level.getGameTime());
        if (next != null) command(next.owner(), CommandSpec.REDSTONE, next.value());
        outputChanged();
    }

    /** Gives one of the commands of the port, its redstone output or one of {@link #commands()}. */
    public CommandResult command(CommandOwner who, String id, Object value) {
        if (level == null || level.isClientSide) return CommandResult.refused(CommandResult.Status.UNAVAILABLE);
        long now = level.getGameTime();
        if (!id.equals(CommandSpec.REDSTONE)) return commands.send(who, id, value, now);
        CommandSpec spec = redstoneCommand();
        if (spec == null) return CommandResult.refused(CommandResult.Status.UNAVAILABLE);
        if (!output.enabled()) return CommandResult.refused(CommandResult.Status.OFF);
        boolean average = who.kind() == CommandOwner.Kind.AUTOPILOT;
        var converted = CommandValues.convert(spec, value, !average);
        if (converted == null) return CommandResult.refused(CommandResult.Status.UNAVAILABLE);
        if (!arbiter.claim(who, value, now)) return CommandResult.owned(arbiter.owner());
        double level = converted.value() instanceof Boolean on ? (on ? IoOutput.MAX : 0) : (Double) converted.value();
        int before = output.value();
        IoOutput.Source source = output.source();
        if (spec.kind() == CommandKind.EVENT) {
            // A pulse needs the signal low first, or the block would not see it rise.
            if (source != IoOutput.Source.PROGRAM) output.claim(0);
            if (level > 0 && !output.pulsing() && applied == 0) output.pulse(IoOutput.MAX, EVENT_PULSE_TICKS);
        } else if (average && converted.value() instanceof Double) {
            output.claimAverage(level);
        } else {
            output.claim((int) Math.round(level));
        }
        if (before != output.value() || source != output.source()) outputChanged();
        return CommandResult.sent(converted.value(), converted.limited());
    }

    public void releaseCommand(CommandOwner who, String id) {
        if (!id.equals(CommandSpec.REDSTONE)) commands.release(who, id);
        else if (arbiter.release(who)) outputFreed();
    }

    /** The output lost its owner: whoever was waiting takes it, or it falls to the safe value. */
    private void outputFreed() {
        var next = level == null ? null : arbiter.next(level.getGameTime());
        if (next != null && command(next.owner(), CommandSpec.REDSTONE, next.value()).accepted()) return;
        output.detach();
        outputChanged();
    }

    /** A computer takes the output; false while the player keeps it off or someone else has it. */
    public boolean claimOutput(int computer, int value) {
        if (!output.enabled() || level == null
                || !arbiter.claim(CommandOwner.computer(computer), (double) value, level.getGameTime())) return false;
        output.claim(value);
        outputChanged();
        return true;
    }

    /** False while the output is off or in the hands of someone a computer does not interrupt. */
    public boolean pulseOutput(int value, int ticks) {
        CommandOwner owner = arbiter.owner();
        if (owner != null && owner.kind() != CommandOwner.Kind.COMPUTER) return false;
        if (!output.pulse(value, ticks)) return false;
        outputChanged();
        return true;
    }

    /** A computer gives the output back to the screen value; what a flow or the player has stays theirs. */
    public void releaseOutput() {
        CommandOwner owner = arbiter.owner();
        if (owner != null && owner.kind() != CommandOwner.Kind.COMPUTER) return;
        arbiter.clear();
        output.release();
        outputChanged();
    }

    /** A computer detached: if it held the output, the port falls to the safe value. */
    public void computerDetached(int computer) {
        if (arbiter.release(CommandOwner.computer(computer))) outputFreed();
    }

    /** The port is going away for good: the block goes back to how it was. */
    void dismantled() {
        commands.releaseAll();
    }

    public void setDirectCommands(boolean enabled) {
        commands.setEnabled(enabled);
        changed();
    }

    public void setAssemblyCommands(boolean allowed) {
        commands.setAssembly(allowed);
        changed();
    }

    public void setLinkItem(int slot, net.minecraft.world.item.Item item) {
        commands.setLinkItem(slot, item);
        changed();
    }

    private void outputChanged() {
        setChanged();
        applyOutput();
        sync();
    }

    /** Every loaded I/O Port on the network of {@code origin}, including the one at it. */
    public static List<IoPortBlockEntity> networkPorts(@Nullable Level level, BlockPos origin) {
        List<IoPortBlockEntity> result = new ArrayList<>();
        if (level == null || level.isClientSide) return result;
        if (level.getBlockEntity(origin) instanceof IoPortBlockEntity self) result.add(self);
        for (NetworkDevice device : AvionicsNetworkManager.snapshot(level, origin).devices()) {
            if (!TYPE.equals(device.type())) continue;
            BlockPos at = origin.offset(device.x(), device.y(), device.z());
            if (level.hasChunkAt(at) && level.getBlockEntity(at) instanceof IoPortBlockEntity port && !result.contains(port)) {
                result.add(port);
            }
        }
        return result;
    }

    @Override
    public List<AvionicsDataChannel<?>> avionicsSignals() {
        long time = Math.max(0, sampledAt);
        List<AvionicsDataChannel<?>> result = new ArrayList<>();
        for (IoValue value : values()) {
            Map<String, Object> metadata = Map.of("label", label(value.channel()), "port", name,
                    "channel", value.channel());
            result.add(channel(value, time, metadata));
        }
        return List.copyOf(result);
    }

    private static AvionicsDataChannel<?> channel(IoValue value, long time, Map<String, Object> metadata) {
        String id = CHANNEL_PREFIX + value.channel();
        if (value.value() instanceof Double number) {
            return new AvionicsDataChannel<>(id, SensorReading.valid(number, value.unit(), time), metadata);
        }
        if (value.value() instanceof Boolean flag) {
            return new AvionicsDataChannel<>(id, SensorReading.valid(flag, "boolean", time), metadata);
        }
        if (value.value() instanceof String text) {
            return new AvionicsDataChannel<>(id, SensorReading.valid(text, "text", time), metadata);
        }
        return new AvionicsDataChannel<>(id, SensorReading.<Double>unavailable(value.unit(), time), metadata);
    }

    private static int scanInterval() {
        try {
            return ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get();
        } catch (IllegalStateException unloaded) {
            return ModConfig.SENSOR_SCAN_INTERVAL_TICKS.getDefault();
        }
    }

    private void changed() {
        setChanged();
        sync();
        peripheral.events().publishReading();
        if (level != null && !level.isClientSide) AvionicsNetworkManager.markDirty(level);
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override public void onChunkUnloaded() { commands.unloaded(); heartbeat.invalidate(); super.onChunkUnloaded(); }
    @Override public void setRemoved() { commands.unloaded(); heartbeat.invalidate(); super.setRemoved(); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID("PortId", portId);
        tag.putString("PortName", name);
        CompoundTag saved = new CompoundTag();
        labels.forEach(saved::putString);
        tag.put("Labels", saved);
        CompoundTag command = new CompoundTag();
        command.putBoolean("Enabled", output.enabled());
        command.putInt("Manual", output.manual());
        command.putInt("Safe", output.safe());
        command.putString("Source", output.source().name());
        CommandOwner owner = arbiter.owner();
        command.putBoolean("Screen", owner != null && owner.kind() == CommandOwner.Kind.SCREEN);
        tag.put("Output", command);
        commands.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID("PortId")) portId = tag.getUUID("PortId");
        name = IoLabels.clean(tag.getString("PortName"));
        labels.clear();
        CompoundTag saved = tag.getCompound("Labels");
        for (String channel : saved.getAllKeys()) {
            String label = IoLabels.clean(saved.getString(channel));
            if (!label.isEmpty()) labels.put(channel, label);
        }
        if (tag.contains("Output", Tag.TAG_COMPOUND)) {
            CompoundTag command = tag.getCompound("Output");
            IoOutput.Source source = IoOutput.Source.MANUAL;
            try {
                source = IoOutput.Source.valueOf(command.getString("Source"));
            } catch (IllegalArgumentException ignored) {
            }
            arbiter.clear();
            if (command.getBoolean("Screen")) arbiter.claim(CommandOwner.SCREEN, 0, 0);
            output.restore(command.getBoolean("Enabled"), command.getInt("Manual"), command.getInt("Safe"), source);
        }
        commands.load(tag);
        applied = output.value();
    }
}
