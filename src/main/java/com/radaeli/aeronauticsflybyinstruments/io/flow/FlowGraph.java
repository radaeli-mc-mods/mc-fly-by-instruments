package com.radaeli.aeronauticsflybyinstruments.io.flow;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Questions about the shape of a flow: which pins a node has, and what may be connected. Pure. */
public final class FlowGraph {
    /** Why two pins may not be connected. The names are keys of the screen's texts. */
    public enum Refusal { SAME_NODE, TYPE, CYCLE, MISSING, READ_ONLY }

    private final Flow flow;
    private final FlowContext context;
    private final Map<Integer, List<FlowPin>> pins = new HashMap<>();

    public FlowGraph(Flow flow, FlowContext context) {
        this.flow = flow;
        this.context = context;
    }

    /** The pins the node has now, then the ones that are gone but still have a wire. */
    public List<FlowPin> pins(FlowNode node) {
        return pins.computeIfAbsent(node.id(), id -> {
            FlowNodeType type = FlowNodes.of(node.type());
            List<FlowPin> result = new ArrayList<>(type == null ? List.of() : type.pins().apply(node, context));
            Map<String, FlowType> held = new LinkedHashMap<>();
            for (FlowWire wire : flow.wires()) {
                if (wire.from() == id && find(result, wire.out(), true) == null) held.put(">" + wire.out(), null);
                if (wire.to() == id && find(result, wire.in(), false) == null) held.put("<" + wire.in(), null);
            }
            for (String name : held.keySet()) {
                boolean output = name.startsWith(">");
                String pin = name.substring(1);
                result.add(FlowPin.missing(pin, output, seenType(node, pin, output)));
            }
            return List.copyOf(result);
        });
    }

    private FlowType seenType(FlowNode node, String pin, boolean output) {
        for (FlowNode.Seen seen : node.seen()) {
            if (seen.output() == output && seen.pin().equals(pin)) return seen.type();
        }
        if (pin.equals(FlowNodes.RUN) || pin.startsWith(FlowNodes.THEN) || pin.equals(FlowNodes.ELSE)) return FlowType.FLOW;
        return FlowType.NUMBER;
    }

    @Nullable
    private static FlowPin find(List<FlowPin> pins, String id, boolean output) {
        for (FlowPin pin : pins) if (pin.output() == output && pin.id().equals(id)) return pin;
        return null;
    }

    @Nullable
    public FlowPin pin(int node, String id, boolean output) {
        FlowNode found = flow.node(node);
        return found == null ? null : find(pins(found), id, output);
    }

    @Nullable
    public FlowWire into(int node, String pin) {
        for (FlowWire wire : flow.wires()) if (wire.to() == node && wire.in().equals(pin)) return wire;
        return null;
    }

    public List<FlowWire> outOf(int node, String pin) {
        return flow.wires().stream().filter(wire -> wire.from() == node && wire.out().equals(pin)).toList();
    }

    public boolean isFlow(FlowWire wire) {
        FlowPin from = pin(wire.from(), wire.out(), true);
        return from != null && from.type() == FlowType.FLOW;
    }

    /** Null when the wire may be added. Whatever is in the input already is ignored: the new wire takes its place. */
    @Nullable
    public Refusal refusal(FlowWire wire) {
        FlowPin from = pin(wire.from(), wire.out(), true), to = pin(wire.to(), wire.in(), false);
        if (from == null || to == null || from.missing() || to.missing()) return Refusal.MISSING;
        if (!from.type().fits(to.type())) return Refusal.TYPE;
        // A device may be told something worked out from what it measures: it was measured before it is told.
        if (wire.from() == wire.to() && !(FlowNodes.DEVICE.equals(flow.node(wire.from()).type()) && from.type() != FlowType.FLOW)) {
            return Refusal.SAME_NODE;
        }
        return reaches(wire.to(), wire.from(), from.type() == FlowType.FLOW) ? Refusal.CYCLE : null;
    }

    private boolean reaches(int start, int goal, boolean running) {
        Set<Integer> seen = new HashSet<>();
        List<Integer> open = new ArrayList<>(List.of(start));
        while (!open.isEmpty()) {
            int id = open.removeLast();
            if (!seen.add(id)) continue;
            FlowNode node = flow.node(id);
            if (node == null || !running && !passes(node)) continue;
            if (id == goal) return true;
            for (FlowWire wire : flow.wires()) {
                if (wire.from() == id && isFlow(wire) == running) open.add(wire.to());
            }
        }
        return false;
    }

    /** Whether what the node gives depends on what it is given, in the same moment. */
    private boolean passes(FlowNode node) {
        return switch (node.type()) {
            case FlowNodes.DEVICE -> pins(node).stream().anyMatch(pin -> pin.kind() == FlowPin.Kind.QUESTION);
            case FlowNodes.REPEAT, FlowNodes.STOPWATCH, FlowNodes.GET -> false;
            default -> true;
        };
    }

    /** Wires that are part of a loop, which an old or edited file could hold. */
    public List<FlowWire> loops() {
        return flow.wires().stream().filter(wire -> {
            FlowNode from = flow.node(wire.from());
            if (from == null || flow.node(wire.to()) == null) return false;
            if (wire.from() == wire.to()) return isFlow(wire) || passes(from);
            return reaches(wire.to(), wire.from(), isFlow(wire));
        }).toList();
    }

    /** The node with the pins that have wires remembered, for when its device goes away. */
    public FlowNode remembering(FlowNode node) {
        List<FlowNode.Seen> seen = new ArrayList<>();
        for (FlowPin pin : pins(node)) {
            boolean wired = pin.output() ? !outOf(node.id(), pin.id()).isEmpty() : into(node.id(), pin.id()) != null;
            if (wired) seen.add(new FlowNode.Seen(pin.id(), pin.output(), pin.type()));
        }
        return seen.equals(node.seen()) ? node : node.withSeen(seen);
    }
}
