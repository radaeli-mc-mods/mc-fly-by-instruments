package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowContext;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowEditing;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodeType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowPin;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowWire;
import com.radaeli.aeronauticsflybyinstruments.network.FlowLivePayload.Live;
import com.radaeli.aeronauticsflybyinstruments.network.FlowNetwork;
import com.radaeli.ruilib.ui.graph.GraphNode;
import com.radaeli.ruilib.ui.graph.GraphPlace;
import com.radaeli.ruilib.ui.graph.GraphWire;
import com.radaeli.ruilib.ui.graph.NodeChoice;
import com.radaeli.ruilib.ui.graph.PinRef;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything that can be added, and at a pin or on a wire, only what fits there. */
final class FlowPalette {
    static final String FRAME = "frame", NOTE = "note";

    private final FlowEditor editor;
    private final Map<String, FlowNode> nodes = new LinkedHashMap<>();
    private final List<NodeChoice> choices = new ArrayList<>();

    FlowPalette(FlowEditor editor) {
        this.editor = editor;
    }

    private void add(String id, FlowNode node, NodeChoice choice) {
        if (nodes.putIfAbsent(id, node) == null) choices.add(choice);
    }

    private static Component category(String name) {
        return FlowText.tr("category." + name);
    }

    /** @param at the pin, when there is one, to put what follows from its value first */
    private void fill(@Nullable PinRef at) {
        if (at != null && at.output()) following(at);
        for (String type : List.of(FlowNodes.INTERVAL, FlowNodes.ON_START, FlowNodes.MANAGER_REDSTONE)) type(type);
        devices();
        ready();
        for (FlowNodeType type : FlowNodes.all()) {
            switch (type.category()) {
                case DEVICE, SUBFLOW -> {
                }
                case TRIGGER -> {
                    // Without a wire to watch, the ready ones of each sensor are what the player looks for.
                    if (at != null) type(type.id());
                }
                default -> type(type.id());
            }
        }
        for (Flow subflow : editor.document().subflows()) {
            if (subflow.id().equals(editor.flowId())) continue;
            add("subflow:" + subflow.id(), new FlowNode(0, FlowNodes.SUBFLOW, 0, 0).with(FlowNodes.FLOW, subflow.id()),
                    NodeChoice.of("subflow:" + subflow.id(), Component.literal(subflow.name()), category("subflow"))
                            .withIcon(FlowLook.SUBFLOW, FlowLook.SUBFLOW.color));
        }
    }

    private void type(String id) {
        FlowNode node = new FlowNode(0, id, 0, 0);
        if (id.equals(FlowNodes.GET) || id.equals(FlowNodes.SET) || id.equals(FlowNodes.ADD)) {
            var fitting = editor.document().variables().stream().filter(variable -> !id.equals(FlowNodes.ADD) || variable.type() == FlowType.NUMBER).toList();
            node = node.with(FlowNodes.VARIABLE, fitting.isEmpty() ? "" : fitting.getLast().id());
        }
        if (id.equals(FlowNodes.PULSE)) {
            var ports = editor.devices().stream().filter(info -> !info.commands().isEmpty()).toList();
            if (ports.size() == 1) node = node.withDevice(ports.getFirst().asDevice()).with("command", ports.getFirst().commands().getFirst().id());
        }
        FlowLook look = FlowLook.of(node);
        String hint = FlowText.has("hint." + id) ? FlowText.str("hint." + id) : "";
        add("type:" + id, node, NodeChoice.of("type:" + id, Component.literal(FlowText.type(id)),
                category(FlowNodes.of(id).category().name().toLowerCase(java.util.Locale.ROOT))).withIcon(look, look.color)
                .withKeywords(hint + " " + (FlowText.has("words." + id) ? FlowText.str("words." + id) : "")));
    }

    /** The ones that are not in the flow yet come first. */
    private void devices() {
        Set<DeviceInfo> used = new HashSet<>();
        for (FlowNode node : editor.flow().nodes()) {
            DeviceInfo info = node.type().equals(FlowNodes.DEVICE) ? editor.context().device(node.device()) : null;
            if (info != null) used.add(info);
        }
        List<DeviceInfo> devices = new ArrayList<>(editor.devices());
        devices.sort(Comparator.<DeviceInfo, Boolean>comparing(used::contains)
                .thenComparing(info -> info.name().isBlank()).thenComparing(FlowText::device, String.CASE_INSENSITIVE_ORDER));
        for (DeviceInfo info : devices) {
            String id = "device:" + FlowNetwork.key(info.ref());
            FlowLook look = FlowLook.device(info.type());
            String block = FlowText.block(info);
            add(id, FlowEditing.ofDevice(info), NodeChoice.of(id, Component.literal(FlowText.device(info)), category("device"))
                    .withDetail(Component.literal(FlowText.detail(info, devices))).withIcon(look, look.color)
                    .withStatus(new GraphNode.Status(FlowLook.ONLINE, used.contains(info), FlowText.tr(used.contains(info) ? "in_flow" : "not_in_flow")))
                    .withKeywords(block + " " + FlowText.deviceType(info.type()) + " " + String.join(" ", info.labels().values())));
        }
    }

    private void ready() {
        for (DeviceInfo info : editor.devices()) {
            for (FlowTriggers.Ready ready : FlowTriggers.named(info)) {
                String id = "ready:" + FlowNetwork.key(info.ref()) + ":" + ready.name();
                FlowNode node = ready.node().with(FlowNode.TITLE, FlowText.str("ready." + ready.name()));
                add(id, node, NodeChoice.of(id, FlowText.tr("ready." + ready.name()), category("ready"))
                        .withDetail(Component.literal(FlowText.deviceAt(info, editor.devices()))).withIcon(FlowLook.TRIGGER, FlowLook.TRIGGER.color)
                        .withKeywords(FlowText.device(info) + " " + FlowText.block(info)));
            }
        }
    }

    /** What can be waited for in the value of a pin. */
    private void following(PinRef at) {
        FlowPin pin = editor.graph().pin(at.node(), at.pin(), true);
        if (pin == null || pin.type() == FlowType.FLOW) return;
        Live now = editor.now(at);
        ChannelSpec spec = pin.spec() != null ? pin.spec() : switch (pin.type()) {
            case NUMBER -> ChannelSpec.number(at.pin(), "", null);
            case BOOL -> ChannelSpec.flag(at.pin());
            default -> ChannelSpec.text(at.pin());
        };
        for (FlowTriggers.Ready ready : FlowTriggers.of(spec, now == null ? null : now.value())) {
            String id = "when:" + ready.name();
            add(id, ready.node().with(FlowNodes.CHANNEL, null), NodeChoice.of(id, FlowText.tr("when." + ready.name()), category("when"))
                    .withIcon(FlowLook.TRIGGER, FlowLook.TRIGGER.color));
        }
    }

    List<NodeChoice> choices(GraphPlace place) {
        if (place.pin() == null && place.wire() == null) return everything();
        fill(place.pin() != null ? place.pin() : place.wire().from());
        List<NodeChoice> fitting = new ArrayList<>();
        for (NodeChoice choice : choices) {
            if (place.wire() != null && choice.id().startsWith("when:")) continue;
            NodeChoice fits = fitting(choice, place);
            if (fits != null) fitting.add(fits);
        }
        return fitting;
    }

    List<NodeChoice> everything() {
        fill(null);
        for (FlowLook look : List.of(FlowLook.FRAME, FlowLook.NOTE)) {
            String id = look == FlowLook.FRAME ? FRAME : NOTE;
            choices.add(NodeChoice.of(id, FlowText.tr("node." + id), category("organize")).withIcon(look, look.color).withKeywords(FlowText.str("words." + id)));
        }
        return choices;
    }

    /** The nodes that turn what one pin gives into what the other takes. */
    List<NodeChoice> between(GraphPlace place) {
        fill(place.wire().from());
        List<NodeChoice> result = new ArrayList<>();
        for (NodeChoice choice : choices) {
            FlowNode node = nodes.get(choice.id());
            FlowNodeType type = FlowNodes.of(node.type());
            boolean turns = choice.id().startsWith("when:") || type.category() == FlowNodeType.Category.TEXT
                    || node.type().equals(FlowNodes.COMPARE);
            if (turns && fitting(choice, place) != null) result.add(choice);
        }
        return result;
    }

    /** The choice with the pin it would use, or null when it has none for the place. */
    @Nullable
    private NodeChoice fitting(NodeChoice choice, GraphPlace place) {
        int id = editor.flow().nextId();
        List<FlowNode> all = new ArrayList<>(editor.flow().nodes());
        FlowNode node = nodes.get(choice.id()).withId(id);
        all.add(node);
        Flow flow = editor.flow().with(all, editor.flow().wires());
        FlowContext context = editor.context();
        if (place.wire() != null) {
            GraphWire wire = place.wire();
            Flow without = FlowEditing.without(flow, new FlowWire(wire.from().node(), wire.from().pin(), wire.to().node(), wire.to().pin()));
            FlowWire in = FlowEditor.fitting(without, context, wire.from(), id);
            if (in == null) return null;
            // The second end is asked with the first one in place, which may have given the node its type.
            return FlowEditor.fitting(FlowEditing.connect(without, context, in), context, wire.to(), id) == null ? null : choice;
        }
        FlowWire wire = FlowEditor.fitting(flow, context, place.pin(), id);
        if (wire == null) return null;
        FlowPin own = new com.radaeli.aeronauticsflybyinstruments.io.flow.FlowGraph(flow, context)
                .pin(id, place.pin().output() ? wire.in() : wire.out(), !place.pin().output());
        if (own == null || own.type() == FlowType.FLOW || !node.type().equals(FlowNodes.DEVICE)) return choice;
        return choice.withDetail(Component.literal("\u2192 " + FlowText.pin(node, own, context)));
    }

    @Nullable
    FlowNode node(String id, GraphPlace place) {
        fill(place.pin() != null ? place.pin() : place.wire() == null ? null : place.wire().from());
        FlowNode node = nodes.get(id);
        if (node == null || !node.type().equals(FlowNodes.DEVICE) || place.pin() == null) return node;
        // Pulled from a value, so the value is what it is told.
        FlowPin from = editor.graph().pin(place.pin().node(), place.pin().pin(), place.pin().output());
        return from != null && from.type() != FlowType.FLOW ? node.with("redstone", null) : node;
    }
}
