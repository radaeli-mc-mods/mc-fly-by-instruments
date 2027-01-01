package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandKind;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceRef;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceSample;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;
import com.radaeli.aeronauticsflybyinstruments.io.device.NoReading;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A network of made-up devices, and a small way to write flows. */
final class FlowTestHost implements FlowHost {
    static final FlowDevice TANK = device(1, "system_probe"), PORT = device(2, "io_port"), SECOND = device(3, "io_port"),
            SCANNER = device(4, "terrain_scanner");

    final Map<FlowDevice, Map<String, DeviceValue>> readings = new HashMap<>();
    final Map<String, DeviceValue> variables = new HashMap<>();
    /** What each command of each device is at, as the world would have it. */
    final Map<String, Object> outputs = new HashMap<>();
    final List<String> log = new ArrayList<>();
    /** How far each thing the scanner sees is, the nearest first. */
    List<Double> contacts = List.of();
    int redstone;
    int steps;
    int limit = 512;

    final List<FlowNode> nodes = new ArrayList<>();
    final List<FlowWire> wires = new ArrayList<>();
    final List<Flow> subflows = new ArrayList<>();
    final List<FlowVariable> declared = new ArrayList<>();
    FlowRuntime runtime;
    private long now;

    private static FlowDevice device(int id, String type) {
        return new FlowDevice(new DeviceRef(new UUID(0, id), new BlockPos(id, 0, 0)), type, type + id);
    }

    void read(FlowDevice device, String channel, Object value) {
        readings.computeIfAbsent(device, ignored -> new HashMap<>()).put(channel, value instanceof NoReading reason
                ? DeviceValue.none(reason) : new DeviceValue(value instanceof Integer whole ? (Object) whole.doubleValue() : value, null));
    }

    /** {@code params} alternate name and value. */
    int node(String type, Object... params) {
        return node(type, null, params);
    }

    int node(String type, FlowDevice device, Object... params) {
        FlowNode node = new FlowNode(nodes.size() + 1, type, 0, 0).withDevice(device);
        for (int i = 0; i < params.length; i += 2) node = node.with((String) params[i], params[i + 1]);
        nodes.add(node);
        return node.id();
    }

    void wire(int from, String out, int to, String in) {
        wires.add(new FlowWire(from, out, to, in));
    }

    FlowDocument document() {
        return new FlowDocument(1, List.of(new Flow("main", "Main", true, nodes, wires, List.of(), List.of(), List.of())),
                subflows, declared);
    }

    FlowContext context() {
        var level = ChannelSpec.number("percent", "%", new ValueRange(0, 100));
        var signal = new CommandSpec("signal", CommandKind.HOLD, ChannelSpec.number("redstone", "", ValueRange.REDSTONE), false);
        var start = new CommandSpec(CommandKind.EVENT, ChannelSpec.flag("start"));
        var assemble = new CommandSpec("assemble", CommandKind.EVENT, ChannelSpec.flag("assemble"), true);
        return FlowContext.of(document(), List.of(
                new DeviceInfo(TANK.ref(), TANK.type(), "Fuel", "", "", List.of(level, ChannelSpec.flag("valid"),
                        ChannelSpec.option("severity", List.of("low", "ok"))), List.of(), List.of(), Map.of(), true, true, false),
                new DeviceInfo(PORT.ref(), PORT.type(), "Burner", "", "", List.of(level, ChannelSpec.text("text")), List.of(),
                        List.of(signal, start, assemble), Map.of(), true, true, false),
                new DeviceInfo(SECOND.ref(), SECOND.type(), "Other", "", "", List.of(level), List.of(), List.of(signal), Map.of(), true, true, false)));
    }

    FlowTestHost start() {
        runtime = new FlowRuntime(FlowPlan.of(document().flows().getFirst(), document()), this, new FlowState(), false);
        return this;
    }

    /** The same flow after the world was saved and loaded, or after a change to the nodes. */
    void restart(boolean changed) {
        var saved = FlowState.load(runtime.state().save());
        runtime = new FlowRuntime(FlowPlan.of(document().flows().getFirst(), document()), this, saved, changed);
    }

    void ticks(int count) {
        for (int i = 0; i < count; i++) {
            steps = 0;
            runtime.tick(++now);
        }
    }

    Object out(FlowDevice device, String command) {
        return outputs.get(FlowState.key(device, command));
    }

    DeviceValue result(int node) {
        runtime.looking(true);
        DeviceValue value = runtime.look("" + node, FlowNodes.RESULT);
        runtime.looking(false);
        return value;
    }

    @Override
    public DeviceSample sample(FlowDevice device) {
        if (device.equals(SCANNER)) return DeviceSample.of(Map.of(), inputs -> {
            int contact = (int) Math.round(inputs.getOrDefault("contact", 1.0));
            return Map.of("contact_distance", contact <= contacts.size() ? DeviceValue.of(contacts.get(contact - 1))
                    : DeviceValue.none(NoReading.NO_TARGET));
        });
        var values = readings.get(device);
        return values == null ? DeviceSample.none(NoReading.OFF_NETWORK) : DeviceSample.of(Map.copyOf(values));
    }

    @Override
    public CommandKind kind(FlowDevice device, String command) {
        return command.equals("start") ? CommandKind.EVENT : CommandKind.HOLD;
    }

    @Override
    public CommandResult send(FlowDevice device, String command, Object value) {
        if (!value.equals(outputs.put(FlowState.key(device, command), value)) || command.equals("start")) log.add(command + "=" + value);
        return CommandResult.sent(value, false);
    }

    @Override
    public void release(FlowDevice device, String command) {
        outputs.remove(FlowState.key(device, command));
        log.add(command + " released");
    }

    @Override public int redstone() { return redstone; }

    @Override
    public DeviceValue variable(String id) {
        return variables.getOrDefault(id, DeviceValue.none(NoReading.NO_CHANNEL));
    }

    @Override
    public void setVariable(String id, Object value) {
        variables.put(id, new DeviceValue(value, null));
    }

    @Override public boolean tagged(String id, String tag) { return id.equals("minecraft:oak_planks") && tag.equals("minecraft:planks"); }
    @Override public boolean spend() { return ++steps <= limit; }
}
