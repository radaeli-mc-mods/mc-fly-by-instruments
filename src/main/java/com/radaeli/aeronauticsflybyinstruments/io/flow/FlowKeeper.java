package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandKind;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.Commanders;
import com.radaeli.aeronauticsflybyinstruments.io.device.Device;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceDirectory;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceIds;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceRef;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceSample;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;
import com.radaeli.aeronauticsflybyinstruments.io.device.NoReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** The flows of one I/O Manager: what runs, the draft, the history and the variables. Server thread only. */
public final class FlowKeeper {
    /** After a load, how long to wait for the rest of the network before running without it. */
    private static final int WARM_UP_TICKS = 40;
    private static final long SNAPSHOT_MILLIS = 5 * 60 * 1000;

    /** @param turnedOn names of the devices whose output had to be switched on */
    public record Applied(List<FlowProblem> problems, List<DeviceInfo> turnedOn) {
        public boolean ok() {
            return problems.stream().noneMatch(problem -> problem.code().blocks);
        }
    }

    private final BlockEntity manager;
    private final FlowHistory history = new FlowHistory();
    private final Map<String, DeviceValue> variables = new HashMap<>();
    private final Map<String, FlowRuntime> running = new LinkedHashMap<>();
    /** States read from the world, until their flows run again. */
    private final Map<String, CompoundTag> resting = new HashMap<>();
    private FlowDocument applied = FlowDocument.EMPTY;
    private FlowDocument draft = FlowDocument.EMPTY;
    private int revision;
    private long draftKeptAt;
    private long firstTick = -1;
    private int steps;
    private List<Device> devices;
    private final Map<FlowDevice, Device> found = new HashMap<>();
    private final Map<Device, Map<String, CommandKind>> kinds = new HashMap<>();

    public FlowKeeper(BlockEntity manager) {
        this.manager = manager;
    }

    public FlowDocument applied() { return applied; }
    public FlowDocument draft() { return draft; }
    /** Counts every change of either document. */
    public int revision() { return revision; }
    public List<FlowSnapshot> history() { return history.all(); }
    public Map<String, DeviceValue> variables() { return Map.copyOf(variables); }

    @Nullable
    public FlowRuntime running(String flow) {
        return running.get(flow);
    }

    public int runningCount() {
        return running.size();
    }

    private Level level() {
        return manager.getLevel();
    }

    private DeviceDirectory directory() {
        return DeviceDirectory.of(level(), manager.getBlockPos());
    }

    public FlowContext context(FlowDocument document) {
        return FlowContext.of(document, FlowDevices.describe(level(), directory()));
    }

    // Running

    public void tick() {
        found.clear();
        kinds.clear();
        long now = level().getGameTime();
        if (firstTick < 0) firstTick = now;
        if (applied.isEmpty() && draft.isEmpty()) return;
        DeviceDirectory directory = directory();
        boolean ready = directory.status() != NetworkStatus.INCOMPLETE || now - firstTick >= WARM_UP_TICKS;
        if (!ready) return;
        if (directory.devices() != devices) {
            devices = directory.devices();
            if (!directory.holding()) anchor();
        }
        for (Flow flow : applied.flows()) {
            if (flow.enabled() && !running.containsKey(flow.id())) {
                CompoundTag saved = resting.remove(flow.id());
                start(flow, saved == null ? new FlowState() : FlowState.load(saved), false);
            }
        }
        if (running.isEmpty()) return;
        steps = ModConfig.FLOW_MAX_STEPS_PER_TICK.get();
        running.values().forEach(runtime -> runtime.tick(now));
        // Time counted and values held are worth saving, but not worth an update a tick.
        if (now % 20 == 0) level().blockEntityChanged(manager.getBlockPos());
    }

    private void start(Flow flow, FlowState state, boolean changed) {
        running.put(flow.id(), new FlowRuntime(FlowPlan.of(flow, applied), new Host(flow), state, changed));
    }

    /**
     * Assembly, a schematic and a move change where a device is from here. Its id still finds it; the position is
     * written again while there is only one with that id, to be right if a copy ever shows up.
     */
    private void anchor() {
        Map<DeviceRef, DeviceRef> moved = new HashMap<>();
        FlowDocument newApplied = anchored(applied, moved), newDraft = anchored(draft, moved);
        if (moved.isEmpty()) return;
        draft = newDraft;
        applied = newApplied;
        revision++;
        for (String id : List.copyOf(running.keySet())) {
            FlowState state = running.get(id).state();
            List<FlowState.Held> held = List.copyOf(state.held.values());
            state.held.clear();
            for (FlowState.Held each : held) {
                DeviceRef ref = moved.getOrDefault(each.device.ref(), each.device.ref());
                FlowState.Held again = each.on(new FlowDevice(ref, each.device.type(), each.device.name()));
                state.held.put(FlowState.key(again.device, again.command), again);
            }
            start(applied.flow(id), state, false);
            running.get(id).resumed();
        }
        manager.setChanged();
    }

    private FlowDocument anchored(FlowDocument document, Map<DeviceRef, DeviceRef> moved) {
        return eachNode(document, node -> {
            if (node.device() == null) return node;
            var match = node.device().ref().find(devices);
            if (match.device() == null || match.device().ref().equals(node.device().ref())) return node;
            moved.put(node.device().ref(), match.device().ref());
            return node.withDevice(new FlowDevice(match.device().ref(), node.device().type(), node.device().name()));
        });
    }

    private static FlowDocument eachNode(FlowDocument document, UnaryOperator<FlowNode> change) {
        UnaryOperator<Flow> inFlow = flow -> flow.with(flow.nodes().stream().map(change).toList(), flow.wires());
        return new FlowDocument(document.format(), document.flows().stream().map(inFlow).toList(),
                document.subflows().stream().map(inFlow).toList(), document.variables());
    }

    @Nullable
    private Device find(FlowDevice device) {
        return found.computeIfAbsent(device, each -> directory().find(each.ref()).device());
    }

    private final class Host implements FlowHost {
        private final CommandOwner owner;

        private Host(Flow flow) {
            String self = DeviceIds.of(manager) + "@" + manager.getBlockPos().asLong() + "/" + flow.id();
            owner = new CommandOwner(CommandOwner.Kind.FLOW, UUID.nameUUIDFromBytes(self.getBytes(StandardCharsets.UTF_8)), flow.name());
        }

        @Override
        public DeviceSample sample(FlowDevice device) {
            Device there = find(device);
            return there == null ? DeviceSample.none(NoReading.OFF_NETWORK) : directory().sample(level(), there);
        }

        @Override
        public CommandKind kind(FlowDevice device, String command) {
            Device there = find(device);
            if (there == null) return null;
            return kinds.computeIfAbsent(there, each -> {
                Map<String, CommandKind> all = new HashMap<>();
                Commanders.commands(level(), each).forEach(spec -> all.put(spec.id(), spec.kind()));
                return all;
            }).get(command);
        }

        @Override
        public CommandResult send(FlowDevice device, String command, Object value) {
            Device there = find(device);
            return there == null ? CommandResult.refused(CommandResult.Status.UNAVAILABLE)
                    : Commanders.send(level(), there, owner, command, value);
        }

        @Override
        public void release(FlowDevice device, String command) {
            Device there = find(device);
            if (there != null) Commanders.release(level(), there, owner, command);
        }

        @Override
        public int redstone() {
            return level().getBestNeighborSignal(manager.getBlockPos());
        }

        @Override
        public DeviceValue variable(String id) {
            return variables.getOrDefault(id, DeviceValue.none(NoReading.NO_CHANNEL));
        }

        @Override
        public void setVariable(String id, Object value) {
            FlowKeeper.this.setVariable(id, value);
        }

        @Override
        public boolean tagged(String id, String tag) {
            ResourceLocation thing = ResourceLocation.tryParse(id), name = ResourceLocation.tryParse(tag);
            if (thing == null || name == null) return false;
            return BuiltInRegistries.BLOCK.getHolder(thing).map(block -> block.is(TagKey.create(Registries.BLOCK, name))).orElse(false)
                    || BuiltInRegistries.ITEM.getHolder(thing).map(item -> item.is(TagKey.create(Registries.ITEM, name))).orElse(false);
        }

        @Override
        public boolean spend() {
            return steps-- > 0;
        }
    }

    private final Map<String, Object> toldVariables = new HashMap<>();
    private final Map<String, Boolean> toldFlows = new HashMap<>();

    /** Tells the computers what changed since the last tick: a variable once, however often it was written. */
    public void tell(PeripheralEvents.Manager events) {
        for (FlowVariable variable : applied.variables()) {
            DeviceValue now = variables.get(variable.id());
            if (now == null || !now.available() || now.value().equals(toldVariables.get(variable.id()))) continue;
            boolean first = toldVariables.put(variable.id(), now.value()) == null;
            if (!first) events.variableChanged(variable.name(), now.value());
        }
        for (Flow flow : applied.flows()) {
            Boolean before = toldFlows.put(flow.id(), flow.enabled());
            if (before != null && before != flow.enabled()) events.flowSwitched(flow.name(), flow.enabled());
        }
    }

    /** False when there is no such variable, or it does not take this value. */
    public boolean setVariable(String id, Object value) {
        FlowVariable variable = applied.variable(id);
        Object kept = variable == null || value == null ? null : variable.accept(value);
        if (kept == null) return false;
        variables.put(id, new DeviceValue(kept, null));
        return true;
    }

    // Editing

    /** Replaces the draft. Keeps a copy of the one before every few minutes. */
    public void saveDraft(FlowDocument changed, String player) {
        if (changed.equals(draft)) return;
        if (draftKeptAt == 0) draftKeptAt = System.currentTimeMillis();
        else if (System.currentTimeMillis() - draftKeptAt > SNAPSHOT_MILLIS) keepDraft(player);
        draft = changed;
        changed();
    }

    /** A copy of the draft for the history, when it is not what runs. */
    public void keepDraft(String player) {
        draftKeptAt = System.currentTimeMillis();
        if (!draft.equals(applied) && history.add(new FlowSnapshot(false, draftKeptAt, player, draft))) manager.setChanged();
    }

    public void discard(String player) {
        keepDraft(player);
        draft = applied;
        changed();
    }

    /** Brings a version back to the draft, never straight to what runs. */
    public void restore(int index, String player) {
        List<FlowSnapshot> all = history.all();
        if (index < 0 || index >= all.size()) return;
        keepDraft(player);
        draft = all.get(index).document();
        changed();
    }

    /** Runs the draft from the next tick, or says what is in the way. */
    public Applied apply(String player) {
        FlowContext context = context(draft);
        List<FlowProblem> problems = FlowValidator.check(context, ModConfig.FLOW_MAX_NODES.get());
        if (!new Applied(problems, List.of()).ok()) return new Applied(problems, List.of());
        draft = remembering(draft, context);
        List<DeviceInfo> turnedOn = turnOn(draft, context);
        applied = draft;
        history.add(new FlowSnapshot(true, System.currentTimeMillis(), player, applied));
        keepVariables();
        found.clear();
        kinds.clear();
        for (String id : List.copyOf(running.keySet())) {
            Flow flow = applied.flow(id);
            if (flow == null || !flow.enabled()) running.remove(id).stop();
            else start(flow, running.get(id).state(), true);
        }
        resting.keySet().removeIf(id -> applied.flow(id) == null);
        changed();
        return new Applied(problems, turnedOn);
    }

    private static FlowDocument remembering(FlowDocument document, FlowContext context) {
        FlowDocument result = document;
        for (List<Flow> all : List.of(document.flows(), document.subflows())) {
            for (Flow flow : all) {
                var graph = new FlowGraph(flow, context);
                result = result.with(flow.with(flow.nodes().stream().map(graph::remembering).map(node -> {
                    DeviceInfo info = context.device(node.device());
                    return info == null ? node : node.withDevice(info.asDevice());
                }).toList(), flow.wires()));
            }
        }
        return result;
    }

    /** Every command a document gives, by device. */
    private static Map<DeviceInfo, Set<String>> commands(FlowDocument document, FlowContext context) {
        Map<DeviceInfo, Set<String>> result = new LinkedHashMap<>();
        for (List<Flow> all : List.of(document.flows(), document.subflows())) {
            for (Flow flow : all) {
                for (FlowNode node : flow.nodes()) {
                    DeviceInfo info = context.device(node.device());
                    if (info == null) continue;
                    if (node.type().equals(FlowNodes.PULSE)) {
                        result.computeIfAbsent(info, each -> new LinkedHashSet<>()).add(node.text("command", CommandSpec.REDSTONE));
                    } else if (node.type().equals(FlowNodes.DEVICE)) {
                        for (CommandSpec command : info.commands()) {
                            boolean used = node.params().containsKey(command.id())
                                    || flow.wires().stream().anyMatch(wire -> wire.to() == node.id() && wire.in().equals(command.id()));
                            if (used) result.computeIfAbsent(info, each -> new LinkedHashSet<>()).add(command.id());
                        }
                    }
                }
            }
        }
        return result;
    }

    /** The devices that applying this document switches on, for the player to know before. */
    public static List<DeviceInfo> toTurnOn(FlowContext context) {
        List<DeviceInfo> result = new ArrayList<>();
        commands(context.document(), context).forEach((info, used) -> {
            boolean redstone = used.contains(CommandSpec.REDSTONE) && !info.output();
            boolean direct = !info.direct() && used.stream().anyMatch(id -> !id.equals(CommandSpec.REDSTONE) && !id.equals("link"));
            if (redstone || direct) result.add(info);
        });
        return result;
    }

    private List<DeviceInfo> turnOn(FlowDocument document, FlowContext context) {
        List<DeviceInfo> off = toTurnOn(context);
        Map<DeviceInfo, Set<String>> used = commands(document, context);
        for (DeviceInfo info : off) {
            Device device = directory().find(info.ref()).device();
            if (device == null || !(level().getBlockEntity(device.pos()) instanceof IoPortBlockEntity port)) continue;
            if (used.get(info).contains(CommandSpec.REDSTONE)) port.setOutputEnabled(true);
            if (used.get(info).stream().anyMatch(id -> !id.equals(CommandSpec.REDSTONE) && !id.equals("link"))) port.setDirectCommands(true);
        }
        return off;
    }

    private void keepVariables() {
        variables.keySet().removeIf(id -> applied.variable(id) == null);
        for (FlowVariable variable : applied.variables()) {
            DeviceValue now = variables.get(variable.id());
            Object kept = now == null ? null : variable.accept(now.value());
            variables.put(variable.id(), kept == null ? variable.start() : new DeviceValue(kept, null));
        }
    }

    /** Takes effect at once, in what runs and in the draft. */
    public boolean setEnabled(String flow, boolean on) {
        Flow now = applied.flow(flow), drawn = draft.flow(flow);
        if (now == null && drawn == null) return false;
        if (now != null && now.enabled() != on) {
            applied = applied.with(now.enabled(on));
            if (!on) {
                found.clear();
                FlowRuntime runtime = running.remove(flow);
                if (runtime != null) runtime.stop();
                resting.remove(flow);
            }
        }
        if (drawn != null) draft = draft.with(drawn.enabled(on));
        changed();
        return true;
    }

    private void changed() {
        revision++;
        manager.setChanged();
    }

    // Saving

    @Nullable
    public FlowCargo cargo() {
        return FlowCargo.of(applied, draft);
    }

    public void unload(FlowCargo cargo) {
        applied = cargo.applied();
        draft = cargo.draft();
        keepVariables();
        revision++;
    }

    /** @param whole also the history, which a schematic does without */
    public void save(CompoundTag tag, boolean whole) {
        if (applied.isEmpty() && draft.isEmpty() && history.all().isEmpty()) return;
        CompoundTag saved = new CompoundTag();
        FlowDocument.CODEC.encodeStart(NbtOps.INSTANCE, applied).result().ifPresent(data -> saved.put("Applied", data));
        if (!draft.equals(applied)) {
            FlowDocument.CODEC.encodeStart(NbtOps.INSTANCE, draft).result().ifPresent(data -> saved.put("Draft", data));
        }
        CompoundTag values = new CompoundTag();
        variables.forEach((id, value) -> FlowState.put(values, id, value.value()));
        saved.put("Variables", values);
        if (whole) {
            CompoundTag states = new CompoundTag();
            resting.forEach(states::put);
            running.forEach((id, runtime) -> states.put(id, runtime.state().save()));
            saved.put("Running", states);
            FlowSnapshot.CODEC.listOf().encodeStart(NbtOps.INSTANCE, history.all()).result()
                    .ifPresent(data -> saved.put("History", data));
        }
        tag.put("Flows", saved);
    }

    public void load(CompoundTag tag) {
        CompoundTag saved = tag.getCompound("Flows");
        applied = saved.contains("Applied") ? FlowMigrations.read(NbtOps.INSTANCE, saved.get("Applied")) : FlowDocument.EMPTY;
        draft = saved.contains("Draft") ? FlowMigrations.read(NbtOps.INSTANCE, saved.get("Draft")) : applied;
        variables.clear();
        CompoundTag values = saved.getCompound("Variables");
        for (String id : values.getAllKeys()) {
            Object value = FlowState.get(values, id);
            if (value != null) variables.put(id, new DeviceValue(value, null));
        }
        keepVariables();
        running.clear();
        resting.clear();
        CompoundTag states = saved.getCompound("Running");
        for (String id : states.getAllKeys()) resting.put(id, states.getCompound(id));
        history.load(FlowSnapshot.CODEC.listOf().parse(NbtOps.INSTANCE, saved.getList("History", 10)).result().orElse(List.of()));
        revision++;
    }
}
