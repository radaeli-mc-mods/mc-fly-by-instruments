package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowArea;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowContext;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDocument;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowEditing;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowGraph;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowMigrations;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodeType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowPin;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowProblem;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowValidator;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowWire;
import com.radaeli.aeronauticsflybyinstruments.network.FlowLivePayload.Live;
import com.radaeli.aeronauticsflybyinstruments.network.FlowNetwork;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.UndoStack;
import com.radaeli.ruilib.ui.graph.GraphEdit;
import com.radaeli.ruilib.ui.graph.GraphFrame;
import com.radaeli.ruilib.ui.graph.GraphHandler;
import com.radaeli.ruilib.ui.graph.GraphNode;
import com.radaeli.ruilib.ui.graph.GraphNote;
import com.radaeli.ruilib.ui.graph.GraphPlace;
import com.radaeli.ruilib.ui.graph.GraphValue;
import com.radaeli.ruilib.ui.graph.GraphView;
import com.radaeli.ruilib.ui.graph.GraphWire;
import com.radaeli.ruilib.ui.graph.GraphWires;
import com.radaeli.ruilib.ui.graph.NodeChoice;
import com.radaeli.ruilib.ui.graph.PinRef;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;

/** The draft on the player's screen: what the canvas shows of it, and every change to it. Knows nothing of the network. */
final class FlowEditor implements GraphView, GraphHandler {
    /** What the screen does for the editor. */
    interface Host {
        /** The draft is another one; it has to reach the server. */
        void changed();

        void selectionChanged();

        void warn(Component message);

        /** Lets the player pick the device of a node. */
        void point(int node);

        void openFlow(String id);

        /** Asks for the name of a new variable, for a node that uses it. */
        void newVariable(int node);

        /** Offers what can go between two pins that do not fit. */
        void offer(List<NodeChoice> choices, double x, double y, java.util.function.Consumer<NodeChoice> chosen);

        List<ContextMenu.Item> menu(Set<Integer> ids);
    }

    static final String ALL = "_all", SHOWN = "_shown";
    private static final int FIRED_MILLIS = 350;

    private final Host host;
    private final UndoStack<FlowDocument> undo = new UndoStack<>();
    private FlowDocument document = FlowDocument.EMPTY;
    private FlowDocument applied = FlowDocument.EMPTY;
    private List<DeviceInfo> devices = List.of();
    private String flowId = "";
    private boolean readOnly;
    private int maxNodes = 128;
    private long revision;

    private FlowContext context = FlowContext.of(FlowDocument.EMPTY, List.of());
    private FlowGraph graph;
    private List<GraphWire> wires = List.of();
    private List<FlowProblem> problems = List.of();
    private final Set<Integer> drafts = new HashSet<>();
    private int changes;

    private final Map<String, Live> live = new HashMap<>();
    private final Map<String, Long> fired = new HashMap<>();
    private final Map<Integer, Long> ran = new HashMap<>();

    /** Shared, so that a copy goes from one Manager to another; the clipboard of the system takes it further. */
    private static FlowDocument copied;

    FlowEditor(Host host) {
        this.host = host;
        refresh();
    }

    // State

    FlowDocument document() { return document; }
    FlowDocument applied() { return applied; }
    FlowContext context() { return context; }
    FlowGraph graph() { return graph; }
    List<DeviceInfo> devices() { return devices; }
    List<FlowProblem> problems() { return problems; }
    int changes() { return changes; }
    String flowId() { return flowId; }
    boolean isDraft(int node) { return drafts.contains(node); }
    boolean isSubflow() { return document.subflow(flowId) != null; }
    @Nullable Live live(String key) { return live.get(key); }

    Flow flow() {
        Flow flow = FlowEditing.flow(document, flowId);
        return flow == null ? Flow.empty(flowId, "") : flow;
    }

    /** Another document, from the server. What was done before it can no longer be undone. */
    void load(FlowDocument draft, FlowDocument running, List<DeviceInfo> network, boolean editable, int most) {
        applied = running;
        document = draft.flows().isEmpty() ? draft.with(Flow.empty(FlowEditing.newId(), FlowText.str("first_flow"))) : draft;
        devices = List.copyOf(network);
        readOnly = !editable;
        maxNodes = most;
        undo.clear();
        if (FlowEditing.flow(document, flowId) == null) flowId = document.flows().getFirst().id();
        refresh();
    }

    void update(FlowDocument running, List<DeviceInfo> network, boolean editable) {
        applied = running;
        devices = List.copyOf(network);
        readOnly = !editable;
        // A switch is thrown at once, in both.
        for (Flow flow : running.flows()) {
            Flow drawn = document.flow(flow.id());
            if (drawn != null && drawn.enabled() != flow.enabled()) document = document.with(drawn.enabled(flow.enabled()));
        }
        refresh();
    }

    void devices(List<DeviceInfo> network) {
        if (devices.equals(network)) return;
        devices = List.copyOf(network);
        refresh();
    }

    void show(String id) {
        if (id.equals(flowId) || FlowEditing.flow(document, id) == null) return;
        flowId = id;
        live.clear();
        fired.clear();
        refresh();
    }

    void live(boolean fresh, Map<String, Live> changed, List<String> firing, List<Integer> running) {
        if (fresh) live.clear();
        live.putAll(changed);
        long now = Util.getMillis();
        firing.forEach(pin -> fired.put(pin, now));
        running.forEach(node -> ran.put(node, now));
    }

    /** Everything worked out from the document, again. */
    private void refresh() {
        revision++;
        context = FlowContext.of(document, devices);
        Flow flow = flow();
        graph = new FlowGraph(flow, context);
        wires = flow.wires().stream().map(FlowEditor::wire).toList();
        problems = FlowValidator.check(context, maxNodes);
        compare();
    }

    /** What the draft has that does not run yet. Moving things around is not a change. */
    private void compare() {
        drafts.clear();
        changes = 0;
        for (List<Flow> all : List.of(document.flows(), document.subflows())) {
            for (Flow flow : all) {
                Flow running = FlowEditing.flow(applied, flow.id());
                Set<Integer> different = different(flow, running);
                changes += different.size();
                if (running != null) changes += (int) running.nodes().stream().filter(node -> flow.node(node.id()) == null).count();
                if (flow.id().equals(flowId)) drafts.addAll(different);
            }
        }
        for (Flow flow : applied.flows()) if (document.flow(flow.id()) == null) changes++;
        for (var variable : document.variables()) if (!variable.equals(applied.variable(variable.id()))) changes++;
    }

    private static Set<Integer> different(Flow flow, @Nullable Flow running) {
        Set<Integer> result = new HashSet<>();
        for (FlowNode node : flow.nodes()) {
            FlowNode before = running == null ? null : running.node(node.id());
            if (before == null || !node.runsLike(before) || !wired(flow, node.id()).equals(wired(running, node.id()))) result.add(node.id());
        }
        return result;
    }

    /** What comes in, and what runs next. Who reads a value does not change the node that gives it. */
    private static Set<FlowWire> wired(Flow flow, int node) {
        Set<FlowWire> result = new HashSet<>();
        for (FlowWire wire : flow.wires()) if (wire.to() == node) result.add(wire);
        return result;
    }

    private static GraphWire wire(FlowWire wire) {
        return new GraphWire(PinRef.output(wire.from(), wire.out()), PinRef.input(wire.to(), wire.in()));
    }

    private static FlowWire wire(GraphWire wire) {
        return new FlowWire(wire.from().node(), wire.from().pin(), wire.to().node(), wire.to().pin());
    }

    // What the canvas shows

    @Override public long revision() { return revision; }
    @Override public boolean readOnly() { return readOnly; }
    @Override public List<GraphWire> wires() { return wires; }

    @Override
    public List<GraphNode> nodes() {
        var cards = new FlowCards(this);
        return flow().nodes().stream().map(cards::card).toList();
    }

    @Override
    public List<GraphFrame> frames() {
        return flow().frames().stream().map(area -> new GraphFrame(area.id(), area.x(), area.y(), area.width(), area.height(),
                Component.literal(area.text()), FlowLook.FRAME.color)).toList();
    }

    @Override
    public List<GraphNote> notes() {
        return flow().notes().stream().map(area -> new GraphNote(area.id(), area.x(), area.y(), area.width(), area.height(),
                Component.literal(area.text()), GraphNote.PAPER)).toList();
    }

    @Nullable
    String deviceKey(FlowNode node) {
        DeviceInfo info = context.device(node.device());
        return info == null ? null : FlowNetwork.key(info.ref());
    }

    /** What a pin has now: from the flow that runs, or for a reading, from the device whatever runs. */
    @Nullable
    Live now(PinRef ref) {
        FlowNode node = flow().node(ref.node());
        if (node == null) return null;
        FlowPin pin = graph.pin(ref.node(), ref.pin(), ref.output());
        if (!ref.output()) {
            FlowWire into = graph.into(ref.node(), ref.pin());
            return into == null ? null : now(PinRef.output(into.from(), into.out()));
        }
        if (!drafts.contains(ref.node())) {
            Live value = live.get(ref.node() + ">" + ref.pin());
            if (value != null) return value;
        }
        String device = deviceKey(node);
        if (device == null) return null;
        if (pin != null && pin.kind() == FlowPin.Kind.READ) return live.get(device + ">" + ref.pin());
        boolean watches = ref.pin().equals(FlowNodes.VALUE) && node.params().containsKey(FlowNodes.CHANNEL);
        return watches ? live.get(device + ">" + node.text(FlowNodes.CHANNEL, "")) : null;
    }

    /** What a pin's values mean: its own description, or for an input, that of what is connected. */
    @Nullable
    com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec spec(PinRef ref) {
        FlowPin pin = graph.pin(ref.node(), ref.pin(), ref.output());
        if (pin != null && pin.spec() != null) return pin.spec();
        FlowWire into = ref.output() ? null : graph.into(ref.node(), ref.pin());
        FlowPin from = into == null ? null : graph.pin(into.from(), into.out(), true);
        return from == null ? null : from.spec();
    }

    @Override
    public GraphValue value(PinRef ref) {
        FlowNode node = flow().node(ref.node());
        if (node == null) return GraphValue.NONE;
        if (ref.pin().equals(STILL)) {
            Live left = live.get("wait:" + node.id());
            return new GraphValue(Component.literal(left == null ? "\u2014" : FlowText.value(left.value(), null) + " " + FlowText.str("ticks")));
        }
        if (!ref.output() && !drafts.contains(ref.node())) {
            Live sent = live.get(ref.node() + "<" + ref.pin());
            if (sent != null && sent.status() != null) return sent(ref, sent);
        }
        if (node.device() != null && context.device(node.device()) == null) return GraphValue.missing(FlowText.tr("value.off_network"));
        Live now = now(ref);
        if (now == null) return GraphValue.missing(FlowText.tr(waiting(ref) ? "value.draft" : "value.none"));
        if (now.value() == null) return GraphValue.missing(FlowText.reason(now.missing()));
        return new GraphValue(Component.literal(FlowText.value(now.value(), spec(ref))));
    }

    private boolean waiting(PinRef ref) {
        if (!flow().enabled()) return false;
        FlowWire into = ref.output() ? null : graph.into(ref.node(), ref.pin());
        return drafts.contains(ref.node()) || into != null && drafts.contains(into.from());
    }

    /** What a command was last told, with what it was worked out to when the block takes less. */
    private GraphValue sent(PinRef ref, Live sent) {
        Component status = FlowText.status(sent.status(), sent.owner(), sent.ownerName());
        if (sent.status() == CommandResult.Status.OK) return new GraphValue(Component.literal(FlowText.value(sent.value(), spec(ref))));
        Live wanted = now(ref);
        String worked = wanted == null || wanted.value() == null ? "\u2014" : FlowText.value(wanted.value(), spec(ref));
        if (sent.status() == CommandResult.Status.LIMITED) {
            return new GraphValue(Component.literal(FlowText.value(sent.value(), spec(ref))), GraphValue.Tone.WARNING, FlowText.tr("value.limited", worked));
        }
        return new GraphValue(Component.literal(worked), GraphValue.Tone.ERROR, status);
    }

    @Override
    public GraphWire.Look look(GraphWire wire) {
        FlowPin from = graph.pin(wire.from().node(), wire.from().pin(), true), to = graph.pin(wire.to().node(), wire.to().pin(), false);
        if (from == null || to == null || from.missing() || to.missing() || !from.type().fits(to.type())) return GraphWire.Look.ERROR;
        // The start of a new node is new; the wire into it too.
        if (drafts.contains(wire.to().node()) || drafts.contains(wire.from().node()) && from.type() == FlowType.FLOW) return GraphWire.Look.DRAFT;
        if (!flow().enabled()) return GraphWire.Look.DIM;
        if (from.type() == FlowType.FLOW) {
            Long at = fired.get(wire.from().node() + ">" + wire.from().pin());
            return at != null && Util.getMillis() - at < FIRED_MILLIS ? GraphWire.Look.FIRED : GraphWire.Look.LIT;
        }
        Live now = now(wire.from());
        return now == null || now.value() == null ? GraphWire.Look.DIM : GraphWire.Look.LIT;
    }

    // Rules

    @Override
    public Component refusal(PinRef from, PinRef to) {
        FlowWire wire = new FlowWire(from.node(), from.pin(), to.node(), to.pin());
        FlowGraph.Refusal reason = graph.refusal(wire);
        if (reason == FlowGraph.Refusal.TYPE) reason = FlowEditing.refusal(flow(), context, wire);
        if (reason == null) return null;
        if (reason != FlowGraph.Refusal.TYPE) return FlowText.tr("refusal." + reason.name().toLowerCase(java.util.Locale.ROOT));
        FlowType output = graph.pin(from.node(), from.pin(), true).type(), input = graph.pin(to.node(), to.pin(), false).type();
        if (output == FlowType.FLOW) return FlowText.tr("refusal.flow_to_data");
        if (input == FlowType.FLOW) return FlowText.tr("refusal.data_to_flow");
        return FlowText.tr("refusal.type", FlowText.dataType(output), FlowText.dataType(input));
    }

    /** A node that turns one type into the other goes between. */
    @Override
    public boolean refused(PinRef output, PinRef input, double screenX, double screenY) {
        FlowGraph.Refusal reason = FlowEditing.refusal(flow(), context, new FlowWire(output.node(), output.pin(), input.node(), input.pin()));
        if (reason != FlowGraph.Refusal.TYPE) return false;
        FlowNode from = flow().node(output.node()), to = flow().node(input.node());
        // The wire does not exist, which is all that is asked of it here: what fits both of its ends.
        var place = new GraphPlace((from.x() + to.x()) / 2 / 8 * 8 + 40, Math.max(from.y(), to.y()), null, new GraphWire(output, input), screenX, screenY);
        List<NodeChoice> fitting = new FlowPalette(this).between(place);
        if (fitting.isEmpty()) return false;
        host.offer(fitting, screenX, screenY, choice -> add(choice, place));
        return true;
    }

    // Changes

    /** One step to undo. {@code group} joins it to the ones before with the same. */
    void change(FlowDocument changed, @Nullable Object group) {
        if (readOnly || changed.equals(document)) return;
        undo.record(document, group);
        put(changed);
    }

    private void put(FlowDocument changed) {
        document = changed;
        if (FlowEditing.flow(document, flowId) == null) {
            flowId = document.flows().getFirst().id();
            host.openFlow(flowId);
        }
        refresh();
        host.changed();
    }

    void change(Flow changed, @Nullable Object group) {
        change(document.with(changed), group);
    }

    void change(FlowNode node, @Nullable Object group) {
        change(FlowEditing.with(flow(), node), group);
    }

    @Override public void undo() { if (undo.canUndo() && !readOnly) put(undo.undo(document)); }
    @Override public void redo() { if (undo.canRedo() && !readOnly) put(undo.redo(document)); }
    boolean canUndo() { return undo.canUndo(); }

    @Override
    public void edit(GraphEdit edit) {
        Flow flow = flow();
        switch (edit) {
            case GraphEdit.Move move -> change(moved(flow, move.positions()), edit.group());
            case GraphEdit.Resize size -> change(resized(flow, List.of(size)), edit.group());
            case GraphEdit.Arrange arrange -> change(resized(moved(flow, arrange.positions()), arrange.sizes()), null);
            case GraphEdit.SetText set -> change(flow.withAreas(
                    flow.frames().stream().map(area -> area.id() == set.id() ? text(area, set.text()) : area).toList(),
                    flow.notes().stream().map(area -> area.id() == set.id() ? text(area, set.text()) : area).toList()), null);
            case GraphEdit.Delete delete -> delete(delete.ids());
            case GraphEdit.Connect connect -> change(FlowEditing.connect(flow, context, wire(connect.wire())), null);
            case GraphEdit.Reconnect reconnect ->
                    change(FlowEditing.connect(FlowEditing.without(flow, wire(reconnect.old())), context, wire(reconnect.wire())), null);
            case GraphEdit.Disconnect disconnect -> change(FlowEditing.without(flow, wire(disconnect.wire())), null);
            case GraphEdit.SetNumber set -> set(set.node(), set.field(), set.value(), edit.group());
            case GraphEdit.SetFieldText set -> set(set.node(), set.field(), set.text(), null);
            case GraphEdit.SetChoice set -> choose(set.node(), set.field(), set.value());
            case GraphEdit.RowAction action -> act(flow.node(action.node()), action.action());
        }
    }

    private static FlowArea text(FlowArea area, String text) {
        return new FlowArea(area.id(), area.x(), area.y(), area.width(), area.height(), text);
    }

    private static Flow moved(Flow flow, List<GraphEdit.Position> positions) {
        Map<Integer, GraphEdit.Position> to = new HashMap<>();
        positions.forEach(position -> to.put(position.id(), position));
        java.util.function.Function<FlowArea, FlowArea> move = area -> {
            var at = to.get(area.id());
            return at == null ? area : new FlowArea(area.id(), at.x(), at.y(), area.width(), area.height(), area.text());
        };
        return flow.with(flow.nodes().stream().map(node -> to.containsKey(node.id()) ? node.at(to.get(node.id()).x(), to.get(node.id()).y()) : node).toList(),
                flow.wires()).withAreas(flow.frames().stream().map(move).toList(), flow.notes().stream().map(move).toList());
    }

    private static Flow resized(Flow flow, List<GraphEdit.Resize> sizes) {
        Map<Integer, GraphEdit.Resize> to = new HashMap<>();
        sizes.forEach(size -> to.put(size.id(), size));
        java.util.function.Function<FlowArea, FlowArea> size = area -> {
            var wanted = to.get(area.id());
            return wanted == null ? area : new FlowArea(area.id(), area.x(), area.y(), wanted.width(), wanted.height(), area.text());
        };
        return flow.withAreas(flow.frames().stream().map(size).toList(), flow.notes().stream().map(size).toList());
    }

    /** What ran before a deleted node runs what came after it. The edges of a subflow stay: its pins are on them. */
    void delete(Set<Integer> wanted) {
        Flow flow = flow();
        Set<Integer> ids = new HashSet<>(wanted);
        flow.nodes().stream().filter(node -> node.type().equals(FlowNodes.SUBFLOW_IN) || node.type().equals(FlowNodes.SUBFLOW_OUT))
                .forEach(node -> ids.remove(node.id()));
        if (ids.isEmpty()) return;
        List<GraphWire> bridges = GraphWires.bridges(wires, ids, each -> graph.isFlow(wire(each)));
        List<FlowWire> kept = new ArrayList<>(GraphWires.without(wires, ids).stream().map(FlowEditor::wire).toList());
        bridges.forEach(each -> kept.add(wire(each)));
        change(flow.with(flow.nodes().stream().filter(node -> !ids.contains(node.id())).toList(), kept)
                .withAreas(flow.frames().stream().filter(area -> !ids.contains(area.id())).toList(),
                        flow.notes().stream().filter(area -> !ids.contains(area.id())).toList()), null);
    }

    void set(int id, String field, @Nullable Object value, @Nullable Object group) {
        FlowNode node = flow().node(id);
        if (node == null) return;
        FlowNodeType type = FlowNodes.of(node.type());
        Flow flow = FlowEditing.with(flow(), node.with(field, value));
        if (type != null && type.grows() != null && type.grows().id().equals(field)) flow = trimmed(flow, id);
        change(flow, group);
    }

    /** A node with fewer rows lets go of the wires of the ones it lost. */
    private Flow trimmed(Flow flow, int id) {
        var now = new FlowGraph(flow, context);
        return flow.with(flow.nodes(), flow.wires().stream().filter(wire -> {
            FlowPin pin = wire.from() == id ? now.pin(id, wire.out(), true) : wire.to() == id ? now.pin(id, wire.in(), false) : null;
            return pin == null || !pin.missing();
        }).toList());
    }

    /** What a Wait still has to wait. */
    static final String STILL = "#still";
    static final String DEVICE_FIELD = "#device", NEW = "#new";

    void choose(int id, String field, @Nullable String value) {
        FlowNode node = flow().node(id);
        if (node == null) return;
        if (field.equals(DEVICE_FIELD)) {
            devices.stream().filter(info -> FlowNetwork.key(info.ref()).equals(value)).findFirst().ifPresent(info -> pointTo(node, info));
            return;
        }
        if (field.equals(FlowNodes.VARIABLE) && NEW.equals(value)) {
            host.newVariable(id);
            return;
        }
        if (field.equals(FlowNodes.CHANNEL)) {
            change(watching(node, context.device(node.device()), value), null);
            return;
        }
        FlowPin pin = graph.pin(id, field, false);
        boolean flag = value != null && (pin != null && pin.type() == FlowType.BOOL || field.equals("content"));
        Flow flow = FlowEditing.with(flow(), node.with(field, flag ? (Object) Double.valueOf(value) : value));
        // Wires that fit the old type are of no use to the new one.
        if (field.equals(FlowNodes.TYPE)) {
            FlowNode retyped = flow.node(id);
            if (retyped.type().equals(FlowNodes.CONSTANT)) flow = FlowEditing.with(flow, retyped.with("content", null));
            var now = new FlowGraph(flow, context);
            flow = flow.with(flow.nodes(), flow.wires().stream().filter(wire -> {
                FlowPin from = now.pin(wire.from(), wire.out(), true), to = now.pin(wire.to(), wire.in(), false);
                return wire.from() != id && wire.to() != id || from != null && to != null && from.type().fits(to.type());
            }).toList());
        }
        change(flow, null);
    }

    private static FlowNode watching(FlowNode node, @Nullable DeviceInfo info, String channel) {
        FlowNode changed = node.with(FlowNodes.CHANNEL, channel);
        var spec = info == null ? null : info.read(channel);
        return spec == null || spec.options().isEmpty() || !node.type().equals(FlowNodes.BECAME) ? changed : FlowEditing.optionsOf(changed, spec);
    }

    /** Points a node to a device. Every node of this document that lost the same device goes along. */
    void pointTo(FlowNode node, DeviceInfo info) {
        var lost = node.device();
        boolean gone = lost != null && context.device(lost) == null;
        FlowDocument changed = document;
        if (gone) {
            for (List<Flow> all : List.of(document.flows(), document.subflows())) {
                for (Flow flow : all) {
                    changed = changed.with(flow.with(flow.nodes().stream().map(each -> lost.equals(each.device())
                            || each.device() != null && each.device().ref().equals(lost.ref()) ? FlowEditing.pointed(each, info) : each).toList(), flow.wires()));
                }
            }
        }
        FlowNode pointed = FlowEditing.pointed(node, info);
        // The name of an example says what to look for, and is of no use once it is found.
        if (lost == null) pointed = pointed.with(FlowNode.TITLE, null);
        FlowNodeType type = FlowNodes.of(node.type());
        if (type != null && type.trigger() && info.read(node.text(FlowNodes.CHANNEL, "")) == null) {
            pointed = watching(pointed, info, FlowCards.watchable(pointed, info).stream().findFirst().map(spec -> spec.id()).orElse(""));
        }
        if (node.type().equals(FlowNodes.PULSE) && info.commands().stream().noneMatch(command -> command.id().equals(node.text("command", "redstone")))
                && !info.commands().isEmpty()) {
            pointed = pointed.with("command", info.commands().getFirst().id());
        }
        Flow flow = FlowEditing.flow(changed, flowId);
        change(changed.with(FlowEditing.with(flow, pointed)), null);
    }

    private void act(FlowNode node, String action) {
        if (node == null) return;
        switch (action) {
            case "all" -> change(node.with(ALL, node.params().containsKey(ALL) ? null : "yes"), null);
            case "grow" -> {
                FlowNodeType type = FlowNodes.of(node.type());
                change(node.with(type.grows().id(), type.rows(node) + 1), null);
            }
            case "point" -> host.point(node.id());
            case "open" -> host.openFlow(node.text(FlowNodes.FLOW, ""));
            case "variable" -> host.newVariable(node.id());
            default -> {
            }
        }
    }

    /** Folds or opens nodes; if any is open, all are folded. */
    void fold(Collection<Integer> ids) {
        Flow flow = flow();
        boolean open = ids.stream().map(flow::node).anyMatch(node -> node != null && node.params().containsKey(ALL));
        change(flow.with(flow.nodes().stream().map(node -> ids.contains(node.id()) ? node.with(ALL, open ? null : "yes") : node).toList(), flow.wires()), null);
    }

    void variable(com.radaeli.aeronauticsflybyinstruments.io.flow.FlowVariable changed) {
        var all = new ArrayList<>(document.variables());
        all.replaceAll(each -> each.id().equals(changed.id()) ? changed : each);
        if (document.variable(changed.id()) == null) all.add(changed);
        change(document.withVariables(all), null);
    }

    void removeVariable(String id) {
        change(document.withVariables(document.variables().stream().filter(each -> !each.id().equals(id)).toList()), null);
    }

    /** Takes a pin off the subflow, inside and wherever it is used. */
    void removePort(String id) {
        Flow subflow = flow();
        FlowDocument changed = document;
        for (List<Flow> all : List.of(document.flows(), document.subflows())) {
            for (Flow flow : all) {
                Set<Integer> holders = new HashSet<>();
                for (FlowNode node : flow.nodes()) if (node.text(FlowNodes.FLOW, "").equals(subflow.id())) holders.add(node.id());
                if (holders.isEmpty()) continue;
                changed = changed.with(flow.with(flow.nodes(), flow.wires().stream().filter(wire ->
                        !(holders.contains(wire.from()) && wire.out().equals(id) || holders.contains(wire.to()) && wire.in().equals(id))).toList()));
            }
        }
        Flow now = changed.subflow(subflow.id());
        change(changed.with(now.withPorts(now.ports().stream().filter(port -> !port.id().equals(id)).toList())), null);
    }

    // New nodes

    @Override
    public List<NodeChoice> choices(GraphPlace place) {
        return new FlowPalette(this).choices(place);
    }

    @Override
    public OptionalInt add(NodeChoice choice, GraphPlace place) {
        if (readOnly) return OptionalInt.empty();
        Flow flow = flow();
        int id = flow.nextId();
        if (choice.id().equals(FlowPalette.FRAME) || choice.id().equals(FlowPalette.NOTE)) {
            boolean frame = choice.id().equals(FlowPalette.FRAME);
            List<FlowArea> areas = new ArrayList<>(frame ? flow.frames() : flow.notes());
            areas.add(new FlowArea(id, place.x(), place.y(), frame ? 240 : 144, frame ? 144 : 48, FlowText.str(frame ? "new_frame" : "new_note")));
            change(frame ? flow.withAreas(areas, flow.notes()) : flow.withAreas(flow.frames(), areas), null);
            return OptionalInt.of(id);
        }
        FlowNode node = new FlowPalette(this).node(choice.id(), place);
        if (node == null) return OptionalInt.empty();
        int width = FlowCards.width(node);
        int x = place.wire() != null ? place.x() - width / 2 : place.pin() != null && !place.pin().output() ? place.x() - width : place.x();
        node = node.withId(id).at(x / 8 * 8, place.pin() != null ? place.y() - 16 : place.y());
        List<FlowNode> nodes = new ArrayList<>(flow.nodes());
        nodes.add(node);
        Flow with = flow.with(nodes, flow.wires());
        if (place.wire() != null) {
            FlowWire old = wire(place.wire());
            with = FlowEditing.without(with, old);
            with = join(with, new PinRef(old.from(), old.out(), true), id);
            with = join(with, new PinRef(old.to(), old.in(), false), id);
        } else if (place.pin() != null) {
            with = join(with, place.pin(), id);
        }
        FlowDocument before = document;
        change(with, null);
        if (before == document) return OptionalInt.empty();
        boolean variable = node.params().containsKey(FlowNodes.VARIABLE) && node.text(FlowNodes.VARIABLE, "").isEmpty();
        if (variable) host.newVariable(id);
        return OptionalInt.of(id);
    }

    /** Connects a pin to the pin of a new node that suits it best. */
    private Flow join(Flow flow, PinRef pin, int node) {
        FlowWire wire = fitting(flow, context, pin, node);
        return wire == null ? flow : FlowEditing.connect(flow, context, wire);
    }

    @Nullable
    static FlowWire fitting(Flow flow, FlowContext context, PinRef pin, int node) {
        var graph = new FlowGraph(flow, context);
        FlowPin mine = graph.pin(pin.node(), pin.pin(), pin.output());
        if (mine == null) return null;
        FlowWire second = null;
        for (FlowPin each : graph.pins(flow.node(node))) {
            if (each.output() == pin.output()) continue;
            FlowWire wire = pin.output() ? new FlowWire(pin.node(), pin.pin(), node, each.id()) : new FlowWire(node, each.id(), pin.node(), pin.pin());
            if (FlowEditing.refusal(flow, context, wire) != null) continue;
            FlowType out = pin.output() ? mine.type() : each.type(), in = pin.output() ? each.type() : mine.type();
            // A yes counts as a number, but a pin made for a yes comes first.
            if (out == in || in == FlowType.ANY) return wire;
            if (second == null) second = wire;
        }
        return second;
    }

    @Override
    public OptionalInt frame(Bounds area) {
        Flow flow = flow();
        int id = flow.nextId();
        List<FlowArea> frames = new ArrayList<>(flow.frames());
        frames.add(new FlowArea(id, area.x(), area.y(), area.width(), area.height(), FlowText.str("new_frame")));
        change(flow.withAreas(frames, flow.notes()), null);
        return OptionalInt.of(id);
    }

    // Copies

    @Override
    public void copy(Set<Integer> ids) {
        copied = FlowEditing.clip(FlowEditing.remembering(document, devices), flowId, ids);
        setClipboard(copied);
    }

    static void setClipboard(FlowDocument clip) {
        FlowDocument.CODEC.encodeStart(JsonOps.INSTANCE, clip).result().ifPresent(json ->
                net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(json.toString()));
    }

    /** What was copied: text from another game counts, and anything else on the clipboard does not. */
    @Nullable
    static FlowDocument clipboard() {
        String text = net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard();
        FlowDocument read = parse(text);
        return read == null ? copied : read;
    }

    @Nullable
    static FlowDocument parse(String text) {
        if (text == null || !text.strip().startsWith("{") || !text.contains("\"flows\"") || text.length() > 1_000_000) return null;
        try {
            FlowDocument read = FlowMigrations.read(JsonOps.INSTANCE, JsonParser.parseString(text));
            return read.flows().isEmpty() || read.flows().getFirst().isEmpty() ? null : read;
        } catch (RuntimeException notAFlow) {
            return null;
        }
    }

    @Override
    public Set<Integer> paste(int x, int y) {
        FlowDocument clip = clipboard();
        if (clip == null) {
            host.warn(FlowText.tr("nothing_copied"));
            return Set.of();
        }
        return insert(clip, x, y);
    }

    Set<Integer> insert(FlowDocument clip, int x, int y) {
        if (readOnly) return Set.of();
        var pasted = FlowEditing.paste(document, flowId, clip, x, y, devices);
        change(pasted.document(), null);
        return pasted.ids();
    }

    @Override
    public Set<Integer> duplicate(Set<Integer> ids) {
        FlowDocument clip = FlowEditing.clip(document, flowId, ids);
        Flow part = clip.flows().getFirst();
        if (part.isEmpty()) return Set.of();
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
        return insert(clip, left + 24, top + 24);
    }

    // The rest goes to the screen

    @Override public List<ContextMenu.Item> menu(Set<Integer> ids) { return host.menu(ids); }
    @Override public void selectionChanged() { host.selectionChanged(); }

    /** Problems of a node, the ones that block first. */
    List<FlowProblem> problems(int node) {
        return problems.stream().filter(problem -> problem.node() == node && problem.flow().equals(flowId)).toList();
    }

    boolean sameFlow(FlowProblem problem) {
        return Objects.equals(problem.flow(), flowId);
    }
}
