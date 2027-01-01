package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

/** The changes of the editor that take more than putting one thing in place of another. Pure: each returns a new flow. */
public final class FlowEditing {
    private static final int COLUMN = 112;

    private FlowEditing() {
    }

    public static String newId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    // Wires

    /** Why the wire may not be there, after the nodes that can change type have done so. Null when it may. */
    @Nullable
    public static FlowGraph.Refusal refusal(Flow flow, FlowContext context, FlowWire wire) {
        return new FlowGraph(adapted(flow, context, wire), context).refusal(wire);
    }

    /** Choose, Fallback and Constant take the type of the first thing connected to them. */
    private static Flow adapted(Flow flow, FlowContext context, FlowWire wire) {
        var graph = new FlowGraph(flow, context);
        FlowPin from = graph.pin(wire.from(), wire.out(), true), to = graph.pin(wire.to(), wire.in(), false);
        if (from == null || to == null || from.type().fits(to.type())) return flow;
        FlowNode changed = adapted(flow, wire, flow.node(wire.to()), to, from.type());
        if (changed == null) changed = adapted(flow, wire, flow.node(wire.from()), from, to.type());
        return changed == null ? flow : with(flow, changed);
    }

    @Nullable
    private static FlowNode adapted(Flow flow, FlowWire wire, FlowNode node, FlowPin pin, FlowType type) {
        FlowNodeType kind = FlowNodes.of(node.type());
        if (kind == null || kind.param(FlowNodes.TYPE) == null || pin.id().equals("if") || type == FlowType.FLOW || type == FlowType.ANY) return null;
        for (FlowWire other : flow.wires()) {
            boolean same = other.to() == wire.to() && other.in().equals(wire.in());
            boolean touches = other.to() == node.id() && !other.in().equals("if") || other.from() == node.id();
            if (touches && !same) return null;
        }
        FlowNode changed = node.with(FlowNodes.TYPE, type == FlowType.OPTION ? FlowType.TEXT.id() : type.id());
        if (!node.type().equals(FlowNodes.CONSTANT)) return changed;
        // What was typed as one type means nothing as another.
        return kind.param(FlowNodes.TYPE).text(node).equals(changed.text(FlowNodes.TYPE, "")) ? node : changed.with("content", null);
    }

    public static Flow with(Flow flow, FlowNode changed) {
        return flow.with(flow.nodes().stream().map(node -> node.id() == changed.id() ? changed : node).toList(), flow.wires());
    }

    private static Flow plus(Flow flow, FlowWire wire) {
        List<FlowWire> wires = new ArrayList<>(flow.wires());
        wires.add(wire);
        return flow.with(flow.nodes(), wires);
    }

    public static Flow without(Flow flow, FlowWire wire) {
        return flow.with(flow.nodes(), flow.wires().stream().filter(each -> !each.equals(wire)).toList());
    }

    /**
     * Connects two pins. A value takes the place of the one that was there. What already runs something gets a Sequence, so
     * both run, in the order they were connected. Settings that follow from the other end are filled while untouched.
     */
    public static Flow connect(Flow flow, FlowContext context, FlowWire wire) {
        if (flow.wires().contains(wire)) return flow;
        flow = adapted(flow, context, wire);
        var graph = new FlowGraph(flow, context);
        FlowPin from = graph.pin(wire.from(), wire.out(), true), to = graph.pin(wire.to(), wire.in(), false);
        if (from == null || to == null) return flow;
        if (from.type() == FlowType.FLOW) return runs(flow, graph, wire);
        Flow changed = flow.with(flow.nodes(), flow.wires().stream()
                .filter(each -> each.to() != wire.to() || !each.in().equals(wire.in())).toList());
        return filled(plus(changed, wire), from, to, wire);
    }

    private static Flow runs(Flow flow, FlowGraph graph, FlowWire wire) {
        List<FlowWire> before = graph.outOf(wire.from(), wire.out());
        if (before.isEmpty()) return plus(flow, wire);
        FlowWire old = before.getFirst();
        FlowNode next = flow.node(old.to());
        if (next.type().equals(FlowNodes.SEQUENCE) && old.in().equals(FlowNodes.RUN) && next.id() != wire.to()) {
            FlowParam count = FlowNodes.of(FlowNodes.SEQUENCE).grows();
            int rows = (int) count.number(next);
            for (int i = 1; i <= count.max(); i++) {
                if (!graph.outOf(next.id(), "then_" + i).isEmpty()) continue;
                if (i > rows) flow = with(flow, next.with("count", i));
                return plus(flow, new FlowWire(next.id(), "then_" + i, wire.to(), wire.in()));
            }
        }
        FlowNode first = flow.node(wire.from());
        int id = flow.nextId();
        int x = Math.max(first.x() + 160, next.x() - COLUMN);
        if (next.x() < x + COLUMN) flow = pushed(flow, Math.max(first.x() + 1, Math.min(next.x(), x)), x + COLUMN - next.x(), first.id());
        List<FlowNode> nodes = new ArrayList<>(flow.nodes());
        nodes.add(new FlowNode(id, FlowNodes.SEQUENCE, x, first.y()));
        List<FlowWire> wires = new ArrayList<>(flow.wires());
        wires.remove(old);
        wires.add(new FlowWire(wire.from(), wire.out(), id, FlowNodes.RUN));
        wires.add(new FlowWire(id, "then_1", old.to(), old.in()));
        wires.add(new FlowWire(id, "then_2", wire.to(), wire.in()));
        return flow.with(nodes, wires);
    }

    /** Makes room: everything from {@code x} on goes to the right, but for one node. */
    private static Flow pushed(Flow flow, int x, int by, int but) {
        if (by <= 0) return flow;
        int step = (by + 7) / 8 * 8;
        return flow.with(flow.nodes().stream().map(node -> node.x() >= x && node.id() != but ? node.at(node.x() + step, node.y()) : node).toList(),
                flow.wires()).withAreas(flow.frames().stream().map(area -> area.x() >= x ? new FlowArea(area.id(), area.x() + step, area.y(),
                        area.width(), area.height(), area.text()) : area.x() + area.width() > x ? new FlowArea(area.id(), area.x(), area.y(),
                        area.width() + step, area.height(), area.text()) : area).toList(),
                flow.notes().stream().map(area -> area.x() >= x ? new FlowArea(area.id(), area.x() + step, area.y(), area.width(),
                        area.height(), area.text()) : area).toList());
    }

    private static Flow filled(Flow flow, FlowPin from, FlowPin to, FlowWire wire) {
        FlowNode source = flow.node(wire.from()), target = flow.node(wire.to());
        ChannelSpec given = from.spec();
        switch (target.type()) {
            case FlowNodes.REMAP -> {
                if (to.id().equals(FlowNodes.VALUE) && given != null && given.range() != null) {
                    flow = with(flow, filled(target, "in_min", given.range().min(), "in_max", given.range().max()));
                }
            }
            case FlowNodes.BY_OPTION, FlowNodes.BECAME -> {
                if (given != null && !given.options().isEmpty()) flow = with(flow, optionsOf(target, given));
            }
            default -> {
            }
        }
        // A switch is a 0 to 1 that reads better as a yes or a no, so only what has a real range counts.
        ChannelSpec taken = to.kind() == FlowPin.Kind.COMMAND ? to.spec() : null;
        if (taken != null && taken.range() != null) {
            if (source.type().equals(FlowNodes.REMAP)) {
                flow = with(flow, filled(source, "out_min", taken.range().min(), "out_max", taken.range().max()));
            } else if (source.type().equals(FlowNodes.LIMIT)) {
                flow = with(flow, filled(source, "min", taken.range().min(), "max", taken.range().max()));
            }
        }
        return flow;
    }

    private static FlowNode filled(FlowNode node, String low, double min, String high, double max) {
        if (node.params().containsKey(low) || node.params().containsKey(high)) return node;
        return node.with(low, min).with(high, max);
    }

    /** What a node that tells options apart needs to know about them. */
    public static FlowNode optionsOf(FlowNode node, ChannelSpec spec) {
        FlowNode changed = node.with(FlowNodes.OPTIONS, String.join(",", spec.options())).with(FlowNodes.OPTIONS_OF, spec.id());
        if (!node.type().equals(FlowNodes.BECAME) || spec.options().contains(node.text(FlowNodes.OPTION, ""))) return changed;
        return changed.with(FlowNodes.OPTION, spec.options().getFirst());
    }

    // New nodes

    /** A node of a device. The redstone of a port is set, so that the first thing that runs it does something. */
    public static FlowNode ofDevice(DeviceInfo info) {
        FlowNode node = new FlowNode(0, FlowNodes.DEVICE, 0, 0).withDevice(info.asDevice());
        for (CommandSpec command : info.commands()) {
            if (!command.id().equals(CommandSpec.REDSTONE)) continue;
            return node.with(command.id(), command.range() == null ? 1 : command.range().max());
        }
        return node;
    }

    /** Points a node to another device; the pins keep their names, so what both have stays connected. */
    public static FlowNode pointed(FlowNode node, DeviceInfo info) {
        return node.withDevice(info.asDevice());
    }

    // Copies

    /** Part of a flow as a document of its own, with the subflows and the variables it uses. */
    public static FlowDocument clip(FlowDocument document, String flowId, Collection<Integer> ids) {
        Flow flow = flow(document, flowId);
        List<FlowNode> nodes = flow.nodes().stream().filter(node -> ids.contains(node.id()) && !edge(node)).toList();
        Set<Integer> kept = new HashSet<>(nodes.stream().map(FlowNode::id).toList());
        var clip = new Flow("clip", flow.name(), true, nodes,
                flow.wires().stream().filter(wire -> kept.contains(wire.from()) && kept.contains(wire.to())).toList(),
                flow.frames().stream().filter(area -> ids.contains(area.id())).toList(),
                flow.notes().stream().filter(area -> ids.contains(area.id())).toList(), List.of());
        Map<String, Flow> subflows = new LinkedHashMap<>();
        used(document, clip, subflows);
        Set<String> variables = new HashSet<>();
        variables(clip, variables);
        subflows.values().forEach(each -> variables(each, variables));
        return new FlowDocument(FlowDocument.FORMAT, List.of(clip), List.copyOf(subflows.values()),
                document.variables().stream().filter(each -> variables.contains(each.id())).toList());
    }

    private static boolean edge(FlowNode node) {
        return node.type().equals(FlowNodes.SUBFLOW_IN) || node.type().equals(FlowNodes.SUBFLOW_OUT);
    }

    private static void used(FlowDocument document, Flow flow, Map<String, Flow> found) {
        for (FlowNode node : flow.nodes()) {
            Flow inside = node.type().equals(FlowNodes.SUBFLOW) ? document.subflow(node.text(FlowNodes.FLOW, "")) : null;
            if (inside != null && found.putIfAbsent(inside.id(), inside) == null) used(document, inside, found);
        }
    }

    private static void variables(Flow flow, Set<String> found) {
        for (FlowNode node : flow.nodes()) if (node.params().containsKey(FlowNodes.VARIABLE)) found.add(node.text(FlowNodes.VARIABLE, ""));
    }

    public static Flow flow(FlowDocument document, String id) {
        Flow flow = document.flow(id);
        return flow != null ? flow : document.subflow(id);
    }

    /** @param ids what was added */
    public record Pasted(FlowDocument document, Set<Integer> ids) {
    }

    /** Adds a clip with its top left corner there. A device that is not here points to the one with its type and name, if any. */
    public static Pasted paste(FlowDocument document, String flowId, FlowDocument clip, int x, int y, List<DeviceInfo> devices) {
        Flow flow = flow(document, flowId), part = clip.flows().getFirst();
        List<Flow> subflows = new ArrayList<>(document.subflows());
        for (Flow each : clip.subflows()) if (document.subflow(each.id()) == null) subflows.add(each.with(repointed(each.nodes(), devices), each.wires()));
        List<FlowVariable> variables = new ArrayList<>(document.variables());
        for (FlowVariable each : clip.variables()) if (document.variable(each.id()) == null) variables.add(each);

        int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE;
        for (FlowNode node : part.nodes()) {
            left = Math.min(left, node.x());
            top = Math.min(top, node.y());
        }
        for (List<FlowArea> areas : List.of(part.frames(), part.notes())) {
            for (FlowArea area : areas) {
                left = Math.min(left, area.x());
                top = Math.min(top, area.y());
            }
        }
        int dx = x - left, dy = y - top;
        Map<Integer, Integer> ids = new HashMap<>();
        int[] next = {flow.nextId()};
        List<FlowNode> nodes = new ArrayList<>(flow.nodes());
        for (FlowNode node : repointed(part.nodes(), devices)) {
            ids.put(node.id(), next[0]);
            nodes.add(node.at(node.x() + dx, node.y() + dy).withId(next[0]++));
        }
        List<FlowWire> wires = new ArrayList<>(flow.wires());
        for (FlowWire wire : part.wires()) {
            if (ids.containsKey(wire.from()) && ids.containsKey(wire.to())) {
                wires.add(new FlowWire(ids.get(wire.from()), wire.out(), ids.get(wire.to()), wire.in()));
            }
        }
        List<FlowArea> frames = new ArrayList<>(flow.frames()), notes = new ArrayList<>(flow.notes());
        for (FlowArea area : part.frames()) frames.add(moved(area, ids, next, dx, dy));
        for (FlowArea area : part.notes()) notes.add(moved(area, ids, next, dx, dy));
        var changed = new FlowDocument(document.format(), document.flows(), subflows, variables)
                .with(flow.with(nodes, wires).withAreas(frames, notes));
        return new Pasted(changed, Set.copyOf(ids.values()));
    }

    private static FlowArea moved(FlowArea area, Map<Integer, Integer> ids, int[] next, int dx, int dy) {
        ids.put(area.id(), next[0]);
        return new FlowArea(next[0]++, area.x() + dx, area.y() + dy, area.width(), area.height(), area.text());
    }

    private static List<FlowNode> repointed(List<FlowNode> nodes, List<DeviceInfo> devices) {
        FlowContext context = FlowContext.of(FlowDocument.EMPTY, devices);
        return nodes.stream().map(node -> {
            FlowDevice device = node.device();
            if (device == null || device.name().isEmpty() || context.device(device) != null) return node;
            var same = devices.stream().filter(info -> info.type().equals(device.type()) && info.name().equals(device.name())).toList();
            return same.size() == 1 ? pointed(node, same.getFirst()) : node;
        }).toList();
    }

    // Subflows

    /**
     * Puts nodes inside a new subflow, with a pin for every wire that crossed the edge. Null when what is left outside would
     * have to run in the middle of it.
     *
     * @param names gives the name of the pin of the subflow for a pin of a node
     */
    @Nullable
    public static FlowDocument group(FlowDocument document, String flowId, Collection<Integer> ids, String subflowId, String name,
                                     List<DeviceInfo> devices, BiFunction<FlowNode, FlowPin, String> names) {
        Flow flow = flow(document, flowId);
        var graph = new FlowGraph(flow, FlowContext.of(document, devices));
        List<FlowNode> inside = flow.nodes().stream().filter(node -> ids.contains(node.id()) && !edge(node)).toList();
        if (inside.isEmpty()) return null;
        Set<Integer> moved = new HashSet<>(inside.stream().map(FlowNode::id).toList());
        int left = inside.stream().mapToInt(FlowNode::x).min().orElse(0), right = inside.stream().mapToInt(FlowNode::x).max().orElse(0);
        int top = inside.stream().mapToInt(FlowNode::y).min().orElse(0);
        int holder = flow.nextId(), entry = holder + 1, exit = holder + 2;

        Map<String, Flow.Port> ports = new LinkedHashMap<>();
        List<FlowWire> outer = new ArrayList<>(), inner = new ArrayList<>();
        for (FlowWire wire : flow.wires()) {
            boolean from = moved.contains(wire.from()), to = moved.contains(wire.to());
            if (from && to) {
                inner.add(wire);
            } else if (!from && !to) {
                outer.add(wire);
            } else {
                FlowPin source = graph.pin(wire.from(), wire.out(), true), target = graph.pin(wire.to(), wire.in(), false);
                if (source == null || target == null) continue;
                // One pin for each value that comes in, and for each thing that can be told to run.
                boolean bySource = from || source.type() != FlowType.FLOW;
                String key = (from ? "out " : "in ") + (bySource ? wire.from() + ">" + wire.out() : wire.to() + "<" + wire.in());
                Flow.Port port = ports.get(key);
                if (port == null) {
                    FlowPin shown = from ? source : target;
                    port = new Flow.Port("p" + (ports.size() + 1), names.apply(flow.node(from ? wire.from() : wire.to()), shown), from,
                            source.type());
                    ports.put(key, port);
                    if (from) inner.add(new FlowWire(wire.from(), wire.out(), exit, port.id()));
                    else if (!bySource) inner.add(new FlowWire(entry, port.id(), wire.to(), wire.in()));
                }
                if (from) {
                    outer.add(new FlowWire(holder, port.id(), wire.to(), wire.in()));
                } else {
                    if (bySource) inner.add(new FlowWire(entry, port.id(), wire.to(), wire.in()));
                    FlowWire outside = new FlowWire(wire.from(), wire.out(), holder, port.id());
                    if (!outer.contains(outside)) outer.add(outside);
                }
            }
        }
        List<FlowNode> nodes = new ArrayList<>(inside);
        nodes.add(new FlowNode(entry, FlowNodes.SUBFLOW_IN, left - 160, top).with(FlowNodes.FLOW, subflowId));
        nodes.add(new FlowNode(exit, FlowNodes.SUBFLOW_OUT, right + 200, top).with(FlowNodes.FLOW, subflowId));
        Flow subflow = new Flow(subflowId, name, true, nodes, inner, flow.frames().stream().filter(area -> ids.contains(area.id())).toList(),
                flow.notes().stream().filter(area -> ids.contains(area.id())).toList(), List.copyOf(ports.values()));
        List<FlowNode> rest = new ArrayList<>(flow.nodes().stream().filter(node -> !moved.contains(node.id())).toList());
        rest.add(new FlowNode(holder, FlowNodes.SUBFLOW, left, top).with(FlowNodes.FLOW, subflowId));
        Flow changed = flow.with(rest, outer).withAreas(flow.frames().stream().filter(area -> !ids.contains(area.id())).toList(),
                flow.notes().stream().filter(area -> !ids.contains(area.id())).toList());
        List<Flow> subflows = new ArrayList<>(document.subflows());
        subflows.add(subflow);
        FlowDocument result = document.withSubflows(subflows).with(changed);
        return new FlowGraph(changed, FlowContext.of(result, devices)).loops().isEmpty() ? result : null;
    }

    /** A new, empty subflow, with the two nodes its pins are on. */
    public static Flow emptySubflow(String id, String name) {
        return new Flow(id, name, true, List.of(new FlowNode(1, FlowNodes.SUBFLOW_IN, 0, 0).with(FlowNodes.FLOW, id),
                new FlowNode(2, FlowNodes.SUBFLOW_OUT, 320, 0).with(FlowNodes.FLOW, id)), List.of(), List.of(), List.of(), List.of());
    }

    /** The document with the pins in use written in each node, to draw them when the device is away. */
    public static FlowDocument remembering(FlowDocument document, List<DeviceInfo> devices) {
        FlowContext context = FlowContext.of(document, devices);
        for (List<Flow> all : List.of(document.flows(), document.subflows())) {
            for (Flow flow : all) {
                var graph = new FlowGraph(flow, context);
                List<FlowNode> nodes = flow.nodes().stream().map(node -> {
                    DeviceInfo info = context.device(node.device());
                    if (info == null) return node;
                    FlowNode named = node.device().equals(info.asDevice()) ? node : node.withDevice(info.asDevice());
                    return named.type().equals(FlowNodes.DEVICE) ? graph.remembering(named) : named;
                }).toList();
                if (!nodes.equals(flow.nodes())) document = document.with(flow.with(nodes, flow.wires()));
            }
        }
        return document;
    }
}
