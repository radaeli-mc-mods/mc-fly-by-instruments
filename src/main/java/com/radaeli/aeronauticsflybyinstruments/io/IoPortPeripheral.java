package com.radaeli.aeronauticsflybyinstruments.io;

import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CC:Tweaked view of one I/O Port: everything it reads, its labels and its output. Events: {@code io_port_reading}
 * when a reading or a label changes, {@code io_port_output} when the output does.
 */
public final class IoPortPeripheral implements IPeripheral, PeripheralEvents.IoPort {
    public static final String TYPE = "io_port";
    public static final String READING_EVENT = "io_port_reading";
    public static final String OUTPUT_EVENT = "io_port_output";

    private final IoPortBlockEntity port;
    private final Set<IComputerAccess> computers = ConcurrentHashMap.newKeySet();

    public IoPortPeripheral(IoPortBlockEntity port) {
        this.port = port;
    }

    @Override public String getType() { return TYPE; }
    @Override public Object getTarget() { return port; }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof IoPortPeripheral peripheral && peripheral.port == port;
    }

    @Override
    public void attach(IComputerAccess attached) {
        computers.add(attached);
    }

    /** A computer that goes away must not leave the output where its program put it. */
    @Override
    public void detach(IComputerAccess detached) {
        computers.remove(detached);
        int id = detached.getID();
        if (port.getLevel() instanceof ServerLevel level) {
            level.getServer().execute(() -> port.computerDetached(id));
        }
    }

    @LuaFunction(mainThread = true)
    public String getName() { return port.name(); }

    @LuaFunction(mainThread = true)
    public void setName(String name) { port.setName(name); }

    /** The block the port reads and the face of it the port is on. */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getHost() {
        return Map.of("block", IoLua.blockId(port), "face", port.face().getName());
    }

    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getChannels() {
        port.sample();
        return IoLua.channels(port);
    }

    /** The value of a channel, by its id or by a label of this port; nil while the block cannot say. */
    @LuaFunction(mainThread = true)
    public Object read(String key) throws LuaException {
        port.sample();
        IoValue value = find(key).orElseThrow(() -> new LuaException("Unknown channel or label: " + key));
        return value.value();
    }

    @LuaFunction(mainThread = true)
    public void setLabel(String channel, Optional<String> label) throws LuaException {
        var result = port.setLabel(channel, label.orElse(""));
        if (result.status() == IoPortBlockEntity.LabelResult.Status.UNKNOWN_CHANNEL) {
            throw new LuaException("Unknown channel: " + channel);
        }
        if (result.status() == IoPortBlockEntity.LabelResult.Status.DUPLICATE) {
            throw new LuaException("Label already used on this network");
        }
    }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getOutput() { return IoLua.output(port); }

    /** Takes the output until {@code releaseOutput} or until this computer disconnects. */
    @LuaFunction(mainThread = true)
    public void setOutput(IComputerAccess computer, int value) throws LuaException {
        check(value);
        if (!port.claimOutput(computer.getID(), value)) throw new LuaException(refusal(port));
    }

    /** Full strength (or {@code value}) for {@code ticks} game ticks. */
    @LuaFunction(mainThread = true)
    public void pulse(int ticks, Optional<Integer> value) throws LuaException {
        int strength = value.orElse(IoOutput.MAX);
        check(strength);
        if (ticks < 1 || ticks > IoOutput.MAX_PULSE_TICKS) {
            throw new LuaException("Ticks must be 1 to " + IoOutput.MAX_PULSE_TICKS);
        }
        if (!port.pulseOutput(strength, ticks)) throw new LuaException(refusal(port));
    }

    @LuaFunction(mainThread = true)
    public void releaseOutput() { port.releaseOutput(); }

    /** Who has the output: {@code {kind, name}} with kind computer, flow, autopilot or screen; nil for nobody. */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getOutputOwner() { return IoLua.owner(port.outputOwner()); }

    @Override
    public void publishReading() {
        publish(READING_EVENT, IoLua.channels(port));
    }

    @Override
    public void publishOutput() {
        publish(OUTPUT_EVENT, IoLua.output(port));
    }

    private void publish(String event, Object snapshot) {
        for (IComputerAccess attached : computers) attached.queueEvent(event, attached.getAttachmentName(), snapshot);
    }

    private Optional<IoValue> find(String key) {
        for (IoValue value : port.values()) {
            if (value.channel().equals(key)) return Optional.of(value);
        }
        String wanted = IoLabels.key(key);
        for (IoValue value : port.values()) {
            String label = port.label(value.channel());
            if (!label.isEmpty() && IoLabels.key(label).equals(wanted)) return Optional.of(value);
        }
        return Optional.empty();
    }

    static void check(int value) throws LuaException {
        if (value < 0 || value > IoOutput.MAX) throw new LuaException("Value must be 0 to " + IoOutput.MAX);
    }

    /** Why a computer did not get the output. */
    static String refusal(IoPortBlockEntity port) {
        var owner = port.outputOwner();
        if (!port.output().enabled() || owner == null) return "The output is off; enable it on the port";
        return switch (owner.kind()) {
            case FLOW -> "The output is driven by the flow \"" + owner.name() + "\"";
            case AUTOPILOT -> "The output is driven by the autopilot";
            case SCREEN -> "The output was taken over on the port's screen";
            case COMPUTER -> "The output is driven by computer " + owner.name();
        };
    }
}
