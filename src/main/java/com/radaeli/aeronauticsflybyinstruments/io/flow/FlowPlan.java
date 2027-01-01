package com.radaeli.aeronauticsflybyinstruments.io.flow;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A flow ready to run: each subflow is opened where it is used, and every pin knows what is at the other end. Immutable
 * once built.
 */
public final class FlowPlan {
    /** Where a value comes from, or what runs next. */
    public record End(Step step, String pin) {
    }

    public static final class Step {
        /** {@code 3}, or {@code 7/2} for node 2 inside the subflow of node 7. Names its state through reloads. */
        public final String path;
        public final FlowNode node;
        final Map<String, End> inputs = new HashMap<>();
        final Map<String, End> next = new HashMap<>();

        private Step(String path, FlowNode node) {
            this.path = path;
            this.node = node;
        }

        String type() {
            return node.type();
        }
    }

    private static final class Scope {
        private final Flow flow;
        @Nullable private final Scope parent;
        @Nullable private final FlowNode holder;
        private final String prefix;
        private final Map<Integer, Step> steps = new HashMap<>();
        private final Map<Integer, Scope> inside = new HashMap<>();

        private Scope(Flow flow, @Nullable Scope parent, @Nullable FlowNode holder, String prefix) {
            this.flow = flow;
            this.parent = parent;
            this.holder = holder;
            this.prefix = prefix;
        }
    }

    public final Flow flow;
    public final FlowDocument document;
    final List<Step> steps = new ArrayList<>();
    final List<Step> triggers = new ArrayList<>();
    private final Map<String, Step> byPath = new HashMap<>();
    /** What an output of a subflow shows: the value inside that leaves by it. */
    private final Map<String, End> outlets = new HashMap<>();
    private final Map<String, String> places = new HashMap<>();

    private FlowPlan(Flow flow, FlowDocument document) {
        this.flow = flow;
        this.document = document;
    }

    /** Only for a flow {@link FlowValidator} lets through: a subflow that holds itself would never end. */
    public static FlowPlan of(Flow flow, FlowDocument document) {
        var plan = new FlowPlan(flow, document);
        Scope top = plan.open(flow, null, null, "");
        plan.connect(top);
        plan.outlets(top);
        return plan;
    }

    /** For the screen: what the edges of a subflow show, at every depth. */
    private void outlets(Scope scope) {
        if (scope.parent != null) places.putIfAbsent(scope.flow.id(), scope.prefix);
        FlowNode entry = edge(scope.flow, FlowNodes.SUBFLOW_IN);
        for (FlowWire wire : scope.flow.wires()) {
            if (entry == null || wire.from() != entry.id() || scope.parent == null) continue;
            Flow.Port port = scope.flow.ports().stream().filter(each -> each.id().equals(wire.out())).findFirst().orElse(null);
            End source = port == null || port.type() == FlowType.FLOW ? null : source(scope, wire);
            if (source != null) outlets.put(scope.prefix + entry.id() + ">" + wire.out(), source);
        }
        scope.inside.forEach((id, inside) -> {
            for (Flow.Port port : inside.flow.ports()) {
                End source = port.output() && port.type() != FlowType.FLOW ? leaving(inside, port.id()) : null;
                if (source != null) outlets.put(scope.prefix + id + ">" + port.id(), source);
            }
            outlets(inside);
        });
    }

    /** Where a subflow is first used, to go before the numbers of its nodes, or null when it is not. */
    @Nullable
    public String place(String subflow) {
        return places.get(subflow);
    }

    private Scope open(Flow flow, @Nullable Scope parent, @Nullable FlowNode holder, String prefix) {
        var scope = new Scope(flow, parent, holder, prefix);
        for (FlowNode node : flow.nodes()) {
            Flow subflow = node.type().equals(FlowNodes.SUBFLOW) ? document.subflow(node.text(FlowNodes.FLOW, "")) : null;
            if (subflow != null) {
                scope.inside.put(node.id(), open(subflow, scope, node, prefix + node.id() + "/"));
                continue;
            }
            FlowNodeType type = FlowNodes.of(node.type());
            if (type == null || type.category() == FlowNodeType.Category.SUBFLOW) continue;
            Step step = new Step(prefix + node.id(), node);
            scope.steps.put(node.id(), step);
            byPath.put(step.path, step);
            steps.add(step);
            if (type.trigger()) triggers.add(step);
        }
        return scope;
    }

    private void connect(Scope scope) {
        for (FlowWire wire : scope.flow.wires()) {
            boolean flows = flows(scope, wire);
            Step to = scope.steps.get(wire.to());
            if (to != null && !flows) {
                End source = source(scope, wire);
                if (source != null) to.inputs.putIfAbsent(wire.in(), source);
            }
            Step from = scope.steps.get(wire.from());
            if (from != null && flows) {
                End target = target(scope, wire);
                if (target != null) from.next.putIfAbsent(wire.out(), target);
            }
        }
        scope.inside.values().forEach(this::connect);
    }

    /** Whether the wire says what runs next, going by where it leaves from. */
    private boolean flows(Scope scope, FlowWire wire) {
        FlowNode from = scope.flow.node(wire.from());
        FlowNodeType type = from == null ? null : FlowNodes.of(from.type());
        if (type == null) return false;
        // The pins of a device are only known in the world, but this one never changes.
        if (type.id().equals(FlowNodes.DEVICE)) return wire.out().equals(FlowNodes.THEN);
        return type.pins().apply(from, FlowContext.of(document, List.of())).stream()
                .anyMatch(pin -> pin.output() && pin.type() == FlowType.FLOW && pin.id().equals(wire.out()));
    }

    @Nullable
    private static FlowWire into(Scope scope, int node, String pin) {
        for (FlowWire wire : scope.flow.wires()) if (wire.to() == node && wire.in().equals(pin)) return wire;
        return null;
    }

    @Nullable
    private static FlowWire outOf(Scope scope, int node, String pin) {
        for (FlowWire wire : scope.flow.wires()) if (wire.from() == node && wire.out().equals(pin)) return wire;
        return null;
    }

    @Nullable
    private static FlowNode edge(Flow flow, String type) {
        for (FlowNode node : flow.nodes()) if (node.type().equals(type)) return node;
        return null;
    }

    @Nullable
    private End source(Scope scope, FlowWire wire) {
        Step step = scope.steps.get(wire.from());
        if (step != null) return new End(step, wire.out());
        Scope inside = scope.inside.get(wire.from());
        if (inside != null) return leaving(inside, wire.out());
        FlowNode entry = scope.flow.node(wire.from());
        if (entry == null || !entry.type().equals(FlowNodes.SUBFLOW_IN) || scope.parent == null) return null;
        FlowWire outside = into(scope.parent, scope.holder.id(), wire.out());
        if (outside != null) return source(scope.parent, outside);
        // A value typed on the node of the subflow: a constant that is not in any flow.
        Object typed = scope.holder.params().get(wire.out());
        if (typed == null) return null;
        String path = scope.prefix + "=" + wire.out();
        return new End(byPath.computeIfAbsent(path, ignored -> new Step(path, constant(typed))), FlowNodes.RESULT);
    }

    private static FlowNode constant(Object typed) {
        return new FlowNode(0, FlowNodes.CONSTANT, 0, 0).with(FlowNodes.TYPE, typed instanceof Double ? "number" : "text")
                .with("content", typed.toString());
    }

    @Nullable
    private End leaving(Scope inside, String port) {
        FlowNode exit = edge(inside.flow, FlowNodes.SUBFLOW_OUT);
        FlowWire wire = exit == null ? null : into(inside, exit.id(), port);
        return wire == null ? null : source(inside, wire);
    }

    @Nullable
    private End target(Scope scope, FlowWire wire) {
        Step step = scope.steps.get(wire.to());
        if (step != null) return new End(step, wire.in());
        Scope inside = scope.inside.get(wire.to());
        if (inside != null) {
            FlowNode entry = edge(inside.flow, FlowNodes.SUBFLOW_IN);
            FlowWire first = entry == null ? null : outOf(inside, entry.id(), wire.in());
            return first == null ? null : target(inside, first);
        }
        FlowNode exit = scope.flow.node(wire.to());
        if (exit == null || !exit.type().equals(FlowNodes.SUBFLOW_OUT) || scope.parent == null) return null;
        FlowWire after = outOf(scope.parent, scope.holder.id(), wire.in());
        return after == null ? null : target(scope.parent, after);
    }

    @Nullable
    Step step(String path) {
        return byPath.get(path);
    }

    /** Where the output of a node comes from, or null. */
    @Nullable
    End outlet(String node, String pin) {
        Step step = byPath.get(node);
        return step != null ? new End(step, pin) : outlets.get(node + ">" + pin);
    }

    public int size() {
        return steps.size();
    }
}
