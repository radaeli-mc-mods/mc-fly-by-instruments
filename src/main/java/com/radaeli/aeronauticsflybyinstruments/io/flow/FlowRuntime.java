package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.command.CommandKind;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Runs one flow, a tick at a time, on the server thread. */
public final class FlowRuntime {
    /** How long a command keeps its last value once the value it was given is not known any more. */
    public static final int UNKNOWN_TICKS = 20;

    private sealed interface Task {
    }

    private record Go(FlowPlan.End to) implements Task {
    }

    private record Around(FlowPlan.Step step, int index, int count) implements Task {
    }

    private final FlowPlan plan;
    private final FlowHost host;
    private final FlowState state;
    private final FlowValues values;
    private final List<FlowPlan.Step> watches;
    private boolean started;
    private long now;
    /** When each output that says what runs next was last taken, by path and pin. */
    private final Map<String, Long> fired = new HashMap<>();
    private final Map<String, Long> ran = new HashMap<>();
    /** What became of the last command of each input of each node. */
    private final Map<String, CommandResult> results = new HashMap<>();
    private long stoppedAt = Long.MIN_VALUE;

    /**
     * @param before what an earlier run of this flow left: after a reload everything goes on; after a change
     *               ({@code changed}) waits are dropped and what no node commands any more is let go
     */
    public FlowRuntime(FlowPlan plan, FlowHost host, FlowState before, boolean changed) {
        this.plan = plan;
        this.host = host;
        this.state = before;
        this.values = new FlowValues(host, state);
        this.watches = plan.steps.stream().filter(step -> step.type().equals(FlowNodes.STOPWATCH)).toList();
        if (changed) adopt();
    }

    private void adopt() {
        state.waits.clear();
        state.nodes.keySet().removeIf(path -> plan.step(path) == null);
        Set<String> commanded = new TreeSet<>();
        for (FlowPlan.Step step : plan.steps) {
            if (step.node.device() == null || !step.type().equals(FlowNodes.DEVICE)) continue;
            for (String command : commands(step)) commanded.add(FlowState.key(step.node.device(), command));
        }
        for (String key : List.copyOf(state.held.keySet())) {
            FlowState.Held held = state.held.get(key);
            held.pulse = null;
            if (held.value != null && commanded.contains(key)) continue;
            state.held.remove(key);
            host.release(held.device, held.command);
        }
    }

    /** Goes on from another run of the same flow, which already ran its start. */
    void resumed() {
        started = true;
    }

    public FlowState state() {
        return state;
    }

    public FlowPlan plan() {
        return plan;
    }

    public void tick(long tick) {
        now = tick;
        values.begin(tick);
        for (FlowPlan.Step step : watches) {
            var memory = state.of(step.path);
            Double ticks = memory.number("ticks");
            if (memory.number("running") != null) memory.put("ticks", ticks == null ? 1 : ticks + 1);
        }
        pulses();
        List<FlowState.Wait> due = new ArrayList<>();
        state.waits.removeIf(wait -> --wait.left <= 0 && due.add(wait));
        for (FlowState.Wait wait : due) follow(wait.path, wait.pin);
        for (FlowPlan.Step step : plan.triggers) {
            String pin;
            try {
                pin = poll(step);
            } catch (RuntimeException broken) {
                pin = null;
            }
            if (pin != null) follow(step.path, pin);
        }
        started = true;
        renew();
    }

    /** Lets go of everything, for a flow that is switched off or whose Manager goes away. */
    public void stop() {
        for (FlowState.Held held : state.held.values()) host.release(held.device, held.command);
        state.held.clear();
        state.waits.clear();
        state.nodes.clear();
    }

    private void pulses() {
        for (String key : List.copyOf(state.held.keySet())) {
            FlowState.Held held = state.held.get(key);
            if (held == null || held.pulse == null || --held.pulseLeft > 0) continue;
            held.pulse = null;
            if (held.value == null) {
                state.held.remove(key);
                host.release(held.device, held.command);
            }
            follow(held.pulsePath, FlowNodes.THEN);
        }
    }

    private void renew() {
        for (String key : List.copyOf(state.held.keySet())) {
            FlowState.Held held = state.held.get(key);
            if (held.unknown >= 0 && ++held.unknown > UNKNOWN_TICKS) {
                state.held.remove(key);
                host.release(held.device, held.command);
                continue;
            }
            if (held.now() == null) continue;
            CommandResult result = send(held.device, held.command, held.now());
            results.put(held.path + "<" + held.command, result);
        }
    }

    private CommandResult send(FlowDevice device, String command, Object value) {
        try {
            return host.send(device, command, value);
        } catch (RuntimeException broken) {
            return CommandResult.refused(CommandResult.Status.FAILED);
        }
    }

    // Triggers

    /** The output the trigger runs now, or null. */
    @Nullable
    private String poll(FlowPlan.Step step) {
        FlowNode node = step.node;
        switch (step.type()) {
            case FlowNodes.INTERVAL -> {
                var memory = state.of(step.path);
                Double left = memory.number("left");
                double next = left == null ? 0 : Math.min(left, FlowValues.amount(node, "ticks")) - 1;
                boolean due = next <= 0;
                memory.put("left", due ? FlowValues.amount(node, "ticks") : next);
                return due ? FlowNodes.THEN : null;
            }
            case FlowNodes.ON_START -> {
                return started ? null : FlowNodes.THEN;
            }
            case FlowNodes.MANAGER_REDSTONE -> {
                boolean on = host.redstone() >= FlowValues.amount(node, "level");
                return turned(step, on, !on);
            }
            case FlowNodes.READING_LOST -> {
                boolean lost = !values.watched(step).available();
                return turned(step, lost, !lost);
            }
            default -> {
                return watch(step);
            }
        }
    }

    @Nullable
    private String watch(FlowPlan.Step step) {
        FlowNode node = step.node;
        DeviceValue watched = values.watched(step);
        if (!watched.available()) return null;
        switch (step.type()) {
            case FlowNodes.CROSSED -> {
                Double value = FlowValues.number(watched), limit = FlowValues.number(values.input(step, "limit"));
                if (value == null || limit == null) return null;
                double margin = FlowValues.amount(node, "margin");
                return FlowValues.setting(node, "when").equals("below") ? turned(step, value < limit, value >= limit + margin)
                        : turned(step, value > limit, value <= limit - margin);
            }
            case FlowNodes.RANGE -> {
                Double value = FlowValues.number(watched), a = FlowValues.number(values.input(step, "min")),
                        b = FlowValues.number(values.input(step, "max"));
                if (value == null || a == null || b == null) return null;
                double margin = FlowValues.amount(node, "margin"), min = Math.min(a, b), max = Math.max(a, b);
                boolean inside = value >= min && value <= max;
                // The slack is always on the far side of where the value is going.
                return FlowValues.setting(node, "when").equals("inside")
                        ? turned(step, inside, value < min - margin || value > max + margin)
                        : turned(step, !inside, value >= min + Math.min(margin, (max - min) / 2) && value <= max - Math.min(margin, (max - min) / 2));
            }
            case FlowNodes.SWITCHED -> {
                Boolean value = FlowValues.flag(watched);
                if (value == null) return null;
                boolean on = value == FlowValues.setting(node, "when").equals("on");
                return turned(step, on, !on);
            }
            case FlowNodes.BECAME -> {
                boolean is = watched.value().toString().equals(FlowValues.setting(node, FlowNodes.OPTION));
                return turned(step, is, !is);
            }
            case FlowNodes.CHANGED -> {
                var memory = state.of(step.path);
                Object value = watched.value() instanceof Boolean flag ? (Object) (flag ? 1.0 : 0.0) : watched.value();
                Object last = memory.values.get("last");
                if (last == null) {
                    memory.values.put("last", value);
                    return null;
                }
                boolean changed = value instanceof Double a && last instanceof Double b
                        ? Math.abs(a - b) > FlowValues.amount(node, "tolerance") : !value.equals(last);
                if (!changed || early(step)) return null;
                memory.values.put("last", value);
                memory.at = now;
                return FlowNodes.THEN;
            }
            default -> {
                return null;
            }
        }
    }

    /**
     * Runs once when it begins and once when it ends. What is already so when the flow starts counts as beginning, so a
     * lamp for "low fuel" is right from the first tick.
     */
    @Nullable
    private String turned(FlowPlan.Step step, boolean begins, boolean ends) {
        var memory = state.of(step.path);
        boolean in = memory.number("in") != null && memory.number("in") != 0;
        if (in ? !ends : !begins) return null;
        if (early(step)) return null;
        memory.put("in", in ? 0 : 1);
        memory.at = now;
        return in ? FlowNodes.BACK : FlowNodes.THEN;
    }

    private boolean early(FlowPlan.Step step) {
        long at = state.of(step.path).at;
        return at >= 0 && now - at < FlowValues.amount(step.node, "gap");
    }

    // Execution

    private void follow(String path, String pin) {
        FlowPlan.Step step = plan.step(path);
        if (step == null) return;
        values.forget();
        ran.put(path, now);
        Deque<Task> tasks = new ArrayDeque<>();
        next(tasks, step, pin);
        while (!tasks.isEmpty()) {
            if (!host.spend()) {
                stoppedAt = now;
                return;
            }
            switch (tasks.pop()) {
                case Go go -> {
                    ran.put(go.to.step().path, now);
                    try {
                        execute(tasks, go.to.step(), go.to.pin());
                    } catch (RuntimeException broken) {
                        // The rest of the flow goes on; this branch stops here.
                        results.put(go.to.step().path + "<", CommandResult.refused(CommandResult.Status.FAILED));
                    }
                }
                case Around around -> {
                    if (around.index > around.count) {
                        next(tasks, around.step, FlowNodes.DONE);
                        continue;
                    }
                    state.of(around.step.path).put("index", around.index);
                    values.forget();
                    tasks.push(new Around(around.step, around.index + 1, around.count));
                    next(tasks, around.step, FlowNodes.BODY);
                }
            }
        }
    }

    private void next(Deque<Task> tasks, FlowPlan.Step step, String pin) {
        FlowPlan.End to = step.next.get(pin);
        if (to == null) return;
        fired.put(step.path + ">" + pin, now);
        tasks.push(new Go(to));
    }

    private void execute(Deque<Task> tasks, FlowPlan.Step step, String entered) {
        FlowNode node = step.node;
        switch (step.type()) {
            case FlowNodes.DEVICE -> {
                if (node.device() != null) for (String command : commands(step)) command(step, command);
                next(tasks, step, FlowNodes.THEN);
            }
            case FlowNodes.SEQUENCE -> {
                for (int i = FlowNodes.of(step.type()).rows(node); i >= 1; i--) next(tasks, step, "then_" + i);
            }
            case FlowNodes.IF -> decide(tasks, step);
            case FlowNodes.BY_OPTION -> {
                DeviceValue value = values.input(step, FlowNodes.VALUE);
                if (!value.available()) return;
                String word = value.value().toString();
                next(tasks, step, FlowNodes.options(node).contains(word) ? "is_" + word : FlowNodes.OTHER);
            }
            case FlowNodes.WAIT -> {
                Double ticks = FlowValues.number(values.input(step, "ticks"));
                if (ticks == null) return;
                FlowState.Wait waiting = state.waits.stream().filter(wait -> wait.path.equals(step.path)).findFirst().orElse(null);
                int left = (int) Math.clamp(Math.round(ticks), 1, 72000);
                if (waiting == null) state.waits.add(new FlowState.Wait(step.path, FlowNodes.THEN, left));
                else if (FlowValues.setting(node, "again").equals("restart")) waiting.left = left;
            }
            case FlowNodes.PULSE -> pulse(step);
            case FlowNodes.REPEAT -> {
                Double count = FlowValues.number(values.input(step, "count"));
                if (count != null) tasks.push(new Around(step, 1, (int) Math.clamp(Math.round(count), 0, FlowNodes.MAX_REPEAT)));
            }
            case FlowNodes.STOPWATCH -> {
                var memory = state.of(step.path);
                switch (entered) {
                    case "start" -> memory.put("running", 1);
                    case "stop" -> memory.values.remove("running");
                    default -> memory.values.remove("ticks");
                }
                values.forget();
            }
            case FlowNodes.SET, FlowNodes.ADD -> {
                store(step);
                next(tasks, step, FlowNodes.THEN);
            }
            default -> {
            }
        }
    }

    /** What is not known is neither yes nor no: it goes to its own output, or nowhere. */
    private void decide(Deque<Task> tasks, FlowPlan.Step step) {
        for (int i = 1; i <= FlowNodes.of(step.type()).rows(step.node); i++) {
            Boolean yes = FlowValues.flag(values.input(step, "if_" + i));
            if (yes == null) {
                next(tasks, step, FlowNodes.NO_READING);
                return;
            }
            if (yes) {
                next(tasks, step, "then_" + i);
                return;
            }
        }
        next(tasks, step, FlowNodes.ELSE);
    }

    private void store(FlowPlan.Step step) {
        String variable = step.node.text(FlowNodes.VARIABLE, "");
        boolean adds = step.type().equals(FlowNodes.ADD);
        DeviceValue value = values.input(step, adds ? "amount" : FlowNodes.VALUE);
        if (!value.available()) return;
        if (adds) {
            Double now = FlowValues.number(host.variable(variable)), amount = FlowValues.number(value);
            if (now == null || amount == null) return;
            host.setVariable(variable, now + amount);
        } else {
            host.setVariable(variable, value.value());
        }
        values.forget();
    }

    /** The commands a node gives: the ones with a wire or a value of their own. */
    static Set<String> commands(FlowPlan.Step step) {
        Set<String> commands = new TreeSet<>(step.inputs.keySet());
        commands.addAll(step.node.params().keySet());
        commands.removeIf(name -> name.startsWith(FlowNode.VIEW) || name.startsWith(FlowPin.INPUT));
        return commands;
    }

    private void command(FlowPlan.Step step, String command) {
        FlowDevice device = step.node.device();
        DeviceValue value = values.input(step, command);
        String key = FlowState.key(device, command), shown = step.path + "<" + command;
        if (!value.available()) {
            FlowState.Held held = state.held.get(key);
            if (held != null && held.unknown < 0) held.unknown = 0;
            results.remove(shown);
            return;
        }
        CommandKind kind = host.kind(device, command);
        if (kind == CommandKind.EVENT) {
            if (Boolean.TRUE.equals(FlowValues.flag(value)) || value.value() instanceof String) {
                results.put(shown, send(device, command, value.value()));
            }
            return;
        }
        FlowState.Held held = state.held.computeIfAbsent(key, ignored -> new FlowState.Held(device, command, step.path));
        held.path = step.path;
        held.value = value.value();
        held.unknown = -1;
        results.put(shown, send(device, command, held.now()));
    }

    private void pulse(FlowPlan.Step step) {
        FlowDevice device = step.node.device();
        DeviceValue strength = values.input(step, "strength");
        Double ticks = FlowValues.number(values.input(step, "ticks"));
        if (device == null || !strength.available() || ticks == null) return;
        String command = FlowValues.setting(step.node, "command");
        var held = state.held.computeIfAbsent(FlowState.key(device, command), ignored -> new FlowState.Held(device, command, step.path));
        held.pulse = strength.value();
        held.pulseLeft = (int) Math.clamp(Math.round(ticks), 1, 1200);
        held.pulsePath = step.path;
        held.unknown = -1;
        results.put(step.path + "<strength", send(device, command, held.pulse));
    }

    // For the screen

    /** The value of an output of a node of the flow itself, as it is now. Nothing remembered changes. */
    public DeviceValue look(int node, String pin) {
        FlowPlan.End end = plan.outlet(node, pin);
        return end == null ? null : values.output(end.step(), end.pin());
    }

    /** Around any number of {@link #look} calls. */
    public void looking(boolean on) {
        values.looking(on);
    }

    /** The value an input has now: its wire, or what was typed. */
    public DeviceValue lookInput(int node, String pin) {
        FlowPlan.Step step = plan.step(Integer.toString(node));
        return step == null ? null : values.input(step, pin);
    }

    /** What became of the last command, or null when none was given. */
    @Nullable
    public CommandResult result(int node, String command) {
        return results.get(node + "<" + command);
    }

    /** Whether the wire out of this pin ran in the last {@code ticks}. */
    public boolean firedWithin(int node, String pin, int ticks) {
        Long at = fired.get(node + ">" + pin);
        return at != null && now - at < ticks;
    }

    public boolean ranWithin(int node, int ticks) {
        Long at = ran.get(Integer.toString(node));
        return at != null && now - at < ticks;
    }

    /** Ticks a Wait still has, or 0. */
    public int waiting(int node) {
        String path = Integer.toString(node);
        return state.waits.stream().filter(wait -> wait.path.equals(path)).mapToInt(wait -> wait.left).findFirst().orElse(0);
    }

    /** Whether the limit of steps cut a run short lately. */
    public boolean stoppedWithin(int ticks) {
        return stoppedAt != Long.MIN_VALUE && now - stoppedAt < ticks;
    }
}
