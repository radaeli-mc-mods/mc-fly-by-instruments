package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowProblem.Code;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Looks for what keeps a document from running, and for what the player probably did not mean. Pure. */
public final class FlowValidator {
    private final FlowContext context;
    private final List<FlowProblem> problems = new ArrayList<>();

    private FlowValidator(FlowContext context) {
        this.context = context;
    }

    /** What blocks first. */
    public static List<FlowProblem> check(FlowContext context, int maxNodes) {
        var validator = new FlowValidator(context);
        FlowDocument document = context.document();
        for (Flow flow : document.flows()) validator.flow(flow, false);
        for (Flow flow : document.subflows()) validator.flow(flow, true);
        if (validator.problems.stream().noneMatch(problem -> problem.code().blocks)) {
            int nodes = document.flows().stream().mapToInt(flow -> validator.size(flow)).sum();
            if (nodes > maxNodes) validator.add(Code.TOO_MANY_NODES, document.flows().getFirst(), 0, nodes + "/" + maxNodes);
        }
        return Stream.concat(validator.problems.stream().filter(problem -> problem.code().blocks),
                validator.problems.stream().filter(problem -> !problem.code().blocks)).toList();
    }

    /** With every subflow opened, because that is what runs. */
    private int size(Flow flow) {
        int size = 0;
        for (FlowNode node : flow.nodes()) {
            Flow inside = node.type().equals(FlowNodes.SUBFLOW) ? context.document().subflow(node.text(FlowNodes.FLOW, "")) : null;
            size = Math.min(1_000_000, size + 1 + (inside == null ? 0 : size(inside)));
        }
        return size;
    }

    private void add(Code code, Flow flow, int node, String detail) {
        var problem = new FlowProblem(code, flow.id(), node, detail);
        if (!problems.contains(problem)) problems.add(problem);
    }

    private void flow(Flow flow, boolean inside) {
        var graph = new FlowGraph(flow, context);
        for (FlowWire wire : flow.wires()) {
            FlowPin from = graph.pin(wire.from(), wire.out(), true), to = graph.pin(wire.to(), wire.in(), false);
            if (from == null || to == null) continue;
            if (!from.missing() && !to.missing() && !from.type().fits(to.type())) add(Code.WRONG_TYPE, flow, wire.to(), to.id());
        }
        for (FlowWire wire : graph.loops()) add(Code.LOOP, flow, wire.to(), "");
        Set<Integer> reached = reached(flow, graph);
        Map<String, List<Integer>> writes = new HashMap<>();
        for (FlowNode node : flow.nodes()) node(flow, graph, node, reached, writes);
    }

    private static Set<Integer> reached(Flow flow, FlowGraph graph) {
        Set<Integer> reached = new HashSet<>();
        List<Integer> open = new ArrayList<>();
        for (FlowNode node : flow.nodes()) {
            FlowNodeType type = FlowNodes.of(node.type());
            // A subflow can hold its own triggers, so what follows one may run without anything before it.
            if (type != null && (type.trigger() || type.category() == FlowNodeType.Category.SUBFLOW)) open.add(node.id());
        }
        while (!open.isEmpty()) {
            int id = open.removeLast();
            if (!reached.add(id)) continue;
            for (FlowWire wire : flow.wires()) if (wire.from() == id && graph.isFlow(wire)) open.add(wire.to());
        }
        return reached;
    }

    /** Whether one runs after the other without anything to decide between them. */
    private static boolean follows(Flow flow, FlowGraph graph, int first, int then) {
        Set<Integer> seen = new HashSet<>();
        List<Integer> open = new ArrayList<>(List.of(first));
        while (!open.isEmpty()) {
            int id = open.removeLast();
            if (!seen.add(id)) continue;
            String type = flow.node(id).type();
            if (id != first && (type.equals(FlowNodes.WAIT) || type.equals(FlowNodes.IF) || type.equals(FlowNodes.BY_OPTION))) continue;
            for (FlowWire wire : flow.wires()) {
                if (wire.from() != id || !graph.isFlow(wire) || flow.node(wire.to()) == null) continue;
                if (wire.to() == then) return true;
                open.add(wire.to());
            }
        }
        return false;
    }

    private void node(Flow flow, FlowGraph graph, FlowNode node, Set<Integer> reached, Map<String, List<Integer>> writes) {
        FlowNodeType type = FlowNodes.of(node.type());
        if (type == null) {
            add(Code.UNKNOWN_TYPE, flow, node.id(), node.type());
            return;
        }
        List<FlowPin> pins = graph.pins(node);
        boolean runs = false, leads = false, commanded = false;
        for (FlowPin pin : pins) {
            boolean wired = pin.output() ? !graph.outOf(node.id(), pin.id()).isEmpty() : graph.into(node.id(), pin.id()) != null;
            if (pin.missing() && context.device(node.device()) != null) add(Code.PIN_MISSING, flow, node.id(), pin.name());
            if (pin.type() == FlowType.FLOW) {
                if (!pin.output()) runs = true;
                else if (wired) leads = true;
                if (pin.output() && graph.outOf(node.id(), pin.id()).size() > 1) add(Code.TWO_NEXT, flow, node.id(), pin.id());
                continue;
            }
            if (pin.output()) continue;
            boolean set = wired || node.params().containsKey(pin.id());
            if (pin.kind() == FlowPin.Kind.COMMAND && set) {
                commanded = true;
                DeviceInfo info = context.device(node.device());
                if (pin.command() != null && pin.command().locked() && info != null && !info.assembly()) {
                    add(Code.LOCKED, flow, node.id(), pin.name());
                }
                if (node.device() == null) continue;
                // On for one thing and off for another is how a switch is made; one right after the other undoes it.
                for (int other : writes.computeIfAbsent(node.device().ref() + pin.id(), ignored -> new ArrayList<>())) {
                    if (follows(flow, graph, other, node.id()) || follows(flow, graph, node.id(), other)) add(Code.TWO_WRITES, flow, node.id(), pin.name());
                }
                writes.get(node.device().ref() + pin.id()).add(node.id());
            }
            if (!set && pin.kind() == FlowPin.Kind.NODE && pin.fallback() == null) add(Code.NOT_CONNECTED, flow, node.id(), pin.name());
        }
        device(flow, graph, node, type);
        document(flow, node);
        if (type.trigger() && !leads) add(Code.NOTHING_NEXT, flow, node.id(), "");
        boolean device = type.id().equals(FlowNodes.DEVICE);
        if (runs && !reached.contains(node.id()) && (!device || commanded)
                && type.category() != FlowNodeType.Category.SUBFLOW) add(Code.NEVER_RUNS, flow, node.id(), "");
        if (device && reached.contains(node.id()) && !commanded && context.device(node.device()) != null) {
            add(Code.NOTHING_TO_DO, flow, node.id(), "");
        }
    }

    private void device(Flow flow, FlowGraph graph, FlowNode node, FlowNodeType type) {
        boolean needs = type.id().equals(FlowNodes.DEVICE) || type.id().equals(FlowNodes.PULSE);
        if (node.device() == null) {
            if (needs) add(Code.NO_DEVICE, flow, node.id(), "");
            return;
        }
        DeviceInfo info = context.device(node.device());
        if (info == null) add(Code.DEVICE_MISSING, flow, node.id(), node.device().name());
        else if (type.trigger() && info.read(node.text(FlowNodes.CHANNEL, "")) == null) {
            add(Code.PIN_MISSING, flow, node.id(), node.text(FlowNodes.CHANNEL, ""));
        }
    }

    private void document(Flow flow, FlowNode node) {
        switch (node.type()) {
            case FlowNodes.GET, FlowNodes.SET, FlowNodes.ADD -> {
                if (context.document().variable(node.text(FlowNodes.VARIABLE, "")) == null) add(Code.NO_VARIABLE, flow, node.id(), "");
            }
            case FlowNodes.BECAME -> {
                if (node.text(FlowNodes.OPTION, "").isEmpty()) add(Code.NO_OPTION, flow, node.id(), "");
            }
            case FlowNodes.SUBFLOW -> {
                Flow inside = context.document().subflow(node.text(FlowNodes.FLOW, ""));
                if (inside == null) add(Code.NO_SUBFLOW, flow, node.id(), "");
                else if (holds(inside, flow.id(), new HashSet<>())) add(Code.SUBFLOW_LOOP, flow, node.id(), inside.name());
            }
            default -> {
            }
        }
    }

    /** Whether the subflow is, or holds, the one with this id, or holds itself. */
    private boolean holds(Flow subflow, String id, Set<String> path) {
        if (subflow.id().equals(id) || !path.add(subflow.id())) return true;
        for (FlowNode node : subflow.nodes()) {
            if (!node.type().equals(FlowNodes.SUBFLOW)) continue;
            Flow inside = context.document().subflow(node.text(FlowNodes.FLOW, ""));
            if (inside != null && holds(inside, id, path)) return true;
        }
        path.remove(subflow.id());
        return false;
    }
}
