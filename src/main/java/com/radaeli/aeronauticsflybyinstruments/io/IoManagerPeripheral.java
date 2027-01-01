package com.radaeli.aeronauticsflybyinstruments.io;

import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowVariable;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** CC:Tweaked view of an I/O Manager: every port on its network, read and commanded by label. */
public final class IoManagerPeripheral implements IPeripheral, PeripheralEvents.Manager {
    public static final String TYPE = "io_manager";
    public static final String FLOW_EVENT = "io_flow_switched";
    public static final String VARIABLE_EVENT = "io_variable_changed";

    private final Set<IComputerAccess> computers = ConcurrentHashMap.newKeySet();

    private final IoManagerBlockEntity manager;

    public IoManagerPeripheral(IoManagerBlockEntity manager) {
        this.manager = manager;
    }

    @Override public String getType() { return TYPE; }
    @Override public Object getTarget() { return manager; }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof IoManagerPeripheral peripheral && peripheral.manager == manager;
    }

    @Override
    public void attach(IComputerAccess attached) {
        computers.add(attached);
    }

    @Override
    public void detach(IComputerAccess detached) {
        computers.remove(detached);
        int id = detached.getID();
        if (manager.getLevel() instanceof ServerLevel level) {
            level.getServer().execute(() -> ports().forEach(port -> port.computerDetached(id)));
        }
    }

    /** Every port: name, block, position relative to the manager, output and channels. */
    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (IoPortBlockEntity port : ports()) {
            port.sample();
            BlockPos offset = port.getBlockPos().subtract(manager.getBlockPos());
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", port.portId().toString());
            entry.put("name", port.name());
            entry.put("block", IoLua.blockId(port));
            entry.put("x", offset.getX());
            entry.put("y", offset.getY());
            entry.put("z", offset.getZ());
            entry.put("output", IoLua.output(port));
            entry.put("channels", IoLua.channels(port));
            result.add(entry);
        }
        return result;
    }

    /** The value a label names; nil while its block cannot say. */
    @LuaFunction(mainThread = true)
    public Object read(String label) throws LuaException {
        var target = find(label);
        target.port().sample();
        var value = target.port().value(target.channel());
        return value == null ? null : value.value();
    }

    /** Drives the output of the port whose output carries this label. */
    @LuaFunction(mainThread = true)
    public void write(IComputerAccess computer, String label, int value) throws LuaException {
        IoPortPeripheral.check(value);
        var target = find(label);
        if (!target.channel().equals(IoPortBlockEntity.OUTPUT_CHANNEL)) {
            throw new LuaException("Not an output: put the label on the port's output");
        }
        if (!target.port().claimOutput(computer.getID(), value)) throw new LuaException(IoPortPeripheral.refusal(target.port()));
    }

    /** Gives the output a label names back to the port's screen value. */
    @LuaFunction(mainThread = true)
    public void release(String label) throws LuaException {
        find(label).port().releaseOutput();
    }

    /** The flows that were applied: name, whether it is on, and whether it is running now. */
    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getFlows() {
        return manager.flows().applied().flows().stream().map(flow -> Map.<String, Object>of("name", flow.name(),
                "enabled", flow.enabled(), "running", manager.flows().running(flow.id()) != null)).toList();
    }

    /** Switches a flow on or off, as its switch in the editor does. */
    @LuaFunction(mainThread = true)
    public void setFlowEnabled(String name, boolean enabled) throws LuaException {
        Flow flow = only(manager.flows().applied().flows(), Flow::name, name, "flow");
        manager.flows().setEnabled(flow.id(), enabled);
    }

    /** Every variable of the flows by name. */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getVariables() {
        Map<String, Object> result = new LinkedHashMap<>();
        var values = manager.flows().variables();
        for (FlowVariable variable : manager.flows().applied().variables()) {
            var value = values.get(variable.id());
            if (value != null && value.available()) result.put(variable.name(), value.value());
        }
        return result;
    }

    @LuaFunction(mainThread = true)
    public Object getVariable(String name) throws LuaException {
        var value = manager.flows().variables().get(variable(name).id());
        return value == null ? null : value.value();
    }

    /** Writes a variable: a number, true or false, or text, as its type asks. */
    @LuaFunction(mainThread = true)
    public void setVariable(String name, Object value) throws LuaException {
        FlowVariable variable = variable(name);
        if (!(value instanceof Number || value instanceof Boolean || value instanceof String)) {
            throw new LuaException("The value must be a number, a boolean or a string");
        }
        Object wanted = value instanceof Number number ? (Object) number.doubleValue() : value;
        if (!manager.flows().setVariable(variable.id(), wanted)) {
            throw new LuaException("\"" + name + "\" takes a value of type " + variable.type().id());
        }
    }

    private FlowVariable variable(String name) throws LuaException {
        return only(manager.flows().applied().variables(), FlowVariable::name, name, "variable");
    }

    private static <T> T only(List<T> all, Function<T, String> nameOf, String name, String kind) throws LuaException {
        List<T> found = all.stream().filter(each -> nameOf.apply(each).equalsIgnoreCase(name)).toList();
        if (found.isEmpty()) throw new LuaException("Unknown " + kind + ": " + name);
        if (found.size() > 1) throw new LuaException("More than one " + kind + " is called " + name);
        return found.getFirst();
    }

    @Override
    public void flowSwitched(String name, boolean enabled) {
        for (IComputerAccess each : computers) each.queueEvent(FLOW_EVENT, each.getAttachmentName(), name, enabled);
    }

    @Override
    public void variableChanged(String name, Object value) {
        for (IComputerAccess each : computers) each.queueEvent(VARIABLE_EVENT, each.getAttachmentName(), name, value);
    }

    private List<IoPortBlockEntity> ports() {
        return IoPortBlockEntity.networkPorts(manager.getLevel(), manager.getBlockPos());
    }

    private IoDirectory.Target<IoPortBlockEntity> find(String label) throws LuaException {
        var lookup = IoDirectory.of(ports()).find(label);
        if (lookup.status() == IoDirectory.Status.UNKNOWN) throw new LuaException("Unknown label: " + label);
        if (lookup.status() == IoDirectory.Status.AMBIGUOUS) {
            throw new LuaException("Ambiguous label, used by more than one port: " + label);
        }
        return lookup.target();
    }
}
