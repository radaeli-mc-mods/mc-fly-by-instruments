package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.client.IoText;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowContext;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodeType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowParam;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowPin;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowProblem;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowVariable;
import com.radaeli.aeronauticsflybyinstruments.network.FlowNetwork;
import com.radaeli.ruilib.ui.graph.GraphCell;
import com.radaeli.ruilib.ui.graph.GraphField;
import com.radaeli.ruilib.ui.graph.GraphNode;
import com.radaeli.ruilib.ui.graph.GraphPin;
import com.radaeli.ruilib.ui.graph.GraphRow;
import com.radaeli.ruilib.ui.graph.GraphValue;
import com.radaeli.ruilib.ui.graph.PinRef;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.*;

/** What each node looks like on the canvas, and the fields that set it, which the inspector shares. */
final class FlowCards {
    /** Readings every sensor has, which say how it is and not what it measures. */
    private static final Set<String> PLAIN = Set.of("valid", "status", "operating", "age", "redstone_out", "redstone_in", "output", "comparator");
    private static final int READS = 3;
    static final int TEXT_LENGTH = 200;

    private final FlowEditor editor;
    private final FlowContext context;

    FlowCards(FlowEditor editor) {
        this.editor = editor;
        this.context = editor.context();
    }

    static int width(FlowNode node) {
        return switch (node.type()) {
            case DEVICE -> 176;
            case CROSSED, RANGE, SWITCHED, BECAME, CHANGED, READING_LOST, TEXT_IS, TEXT_JOIN, COMPARE, BY_OPTION, PULSE -> 160;
            case SEQUENCE -> 96;
            case INTERVAL, MANAGER_REDSTONE, REMAP, CONSTANT, SUBFLOW, GET, SET, ADD, STOPWATCH -> 144;
            default -> 128;
        };
    }

    private static Component text(String text) {
        return Component.literal(text);
    }

    private boolean wired(FlowNode node, FlowPin pin) {
        return pin.output() ? !editor.graph().outOf(node.id(), pin.id()).isEmpty() : editor.graph().into(node.id(), pin.id()) != null;
    }

    private GraphPin pin(FlowNode node, FlowPin pin) {
        return new GraphPin(pin.id(), text(FlowText.pin(node, pin, context)), FlowLook.pin(pin.type()), pin.missing());
    }

    GraphNode card(FlowNode node) {
        FlowLook look = FlowLook.of(node);
        String title = FlowText.title(node, context), subtitle = FlowText.subtitle(node, context);
        GraphNode.Builder card = GraphNode.at(node.id(), node.x(), node.y(), width(node))
                .title(text(title), text(subtitle.equals(title) ? "" : subtitle)).icon(look, look.color);
        List<FlowPin> pins = editor.graph().pins(node);
        for (FlowPin pin : pins) {
            if (header(node, pin) && !pin.output()) card.flowIn(new GraphPin(pin.id(), Component.empty(), FlowLook.FLOW, pin.missing()));
            if (header(node, pin) && pin.output()) card.flowOut(new GraphPin(pin.id(), Component.empty(), FlowLook.FLOW, pin.missing()));
        }
        rows(node, pins).forEach(card::row);
        state(node, card);
        return card.build();
    }

    /** What runs the node, and the one thing it runs after, are at the top. */
    private static boolean header(FlowNode node, FlowPin pin) {
        return pin.type() == FlowType.FLOW && (pin.output() ? pin.id().equals(THEN) : pin.id().equals(RUN)) && !edge(node);
    }

    private static boolean edge(FlowNode node) {
        return node.type().equals(SUBFLOW_IN) || node.type().equals(SUBFLOW_OUT) || node.type().equals(SUBFLOW);
    }

    private void state(FlowNode node, GraphNode.Builder card) {
        boolean gone = node.device() != null && context.device(node.device()) == null;
        if (node.type().equals(DEVICE)) {
            card.status(new GraphNode.Status(FlowLook.ONLINE, gone, FlowText.tr(gone ? "value.off_network" : "online")));
        }
        if (gone) card.state(GraphNode.State.MISSING);
        List<FlowProblem> problems = editor.problems(node.id());
        boolean blocked = !problems.isEmpty() && problems.getFirst().code().blocks;
        if (blocked && !gone) card.state(GraphNode.State.ERROR);
        if (gone || problems.stream().anyMatch(problem -> problem.code() == FlowProblem.Code.NO_DEVICE)) {
            card.footer(new GraphNode.Footer(FlowText.tr(gone ? "missing_point" : "choose_device"), GraphValue.Tone.WARNING, false,
                    editor.readOnly() ? null : "point"));
        } else if (!problems.isEmpty()) {
            card.footer(new GraphNode.Footer(text("\u26A0 " + FlowText.problem(problems.getFirst(), node)),
                    blocked ? GraphValue.Tone.ERROR : GraphValue.Tone.WARNING, false, null));
        } else if (editor.isDraft(node.id())) {
            card.footer(GraphNode.Footer.draft(FlowText.tr("not_applied")));
        }
    }

    // Rows

    private List<GraphRow> rows(FlowNode node, List<FlowPin> pins) {
        if (node.type().equals(DEVICE)) return device(node, pins);
        List<GraphRow> rows = new ArrayList<>();
        FlowNodeType type = com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.of(node.type());
        if (type == null) return rows;
        Set<String> done = new HashSet<>();
        if (type.trigger() && node.device() != null) {
            rows.add(new GraphRow(null, null, List.of(new GraphCell.Field(field(node, CHANNEL))), List.of(new GraphCell.Value(VALUE, true)), null));
        }
        switch (node.type()) {
            case INTERVAL -> rows.add(GraphRow.cells(List.of(new GraphCell.Field(field(node, "ticks"))),
                    List.of(new GraphCell.Text(FlowText.tr("seconds", FlowText.number(Math.round(type.param("ticks").number(node) * 5) / 100.0))))));
            case CROSSED -> {
                each(rows, node, pins, VALUE, done);
                merged(rows, node, pins, "limit", "when", done);
            }
            case COMPARE -> {
                each(rows, node, pins, "a", done);
                merged(rows, node, pins, "b", "op", done);
            }
            case REMAP -> {
                each(rows, node, pins, VALUE, done);
                span(rows, node, pins, "remap_from", "in_min", "in_max", done);
                span(rows, node, pins, "remap_to", "out_min", "out_max", done);
            }
            case RANGE -> {
                each(rows, node, pins, VALUE, done);
                rows.add(single(node, "when"));
                span(rows, node, pins, "range", "min", "max", done);
            }
            case LIMIT -> {
                each(rows, node, pins, VALUE, done);
                span(rows, node, pins, "range", "min", "max", done);
            }
            case SWITCHED -> {
                each(rows, node, pins, VALUE, done);
                rows.add(single(node, "when"));
            }
            case BECAME -> {
                each(rows, node, pins, VALUE, done);
                rows.add(options(node).isEmpty() ? GraphRow.cells(List.of(new GraphCell.Text(FlowText.tr("connect_option"))), List.of()) : single(node, OPTION));
            }
            case PULSE -> {
                rows.add(single(node, FlowEditor.DEVICE_FIELD));
                if (commands(node).size() > 1) rows.add(labelled(node, "command"));
            }
            case GET, SET, ADD -> rows.add(single(node, VARIABLE));
            case CONSTANT -> {
                rows.add(GraphRow.cells(List.of(new GraphCell.Field(field(node, TYPE))), List.of(new GraphCell.Field(field(node, "content")))));
            }
            case MANAGER_REDSTONE -> rows.add(labelled(node, "level"));
            case CHANGED -> {
                each(rows, node, pins, VALUE, done);
                rows.add(labelled(node, "tolerance"));
            }
            case TEXT_IS -> {
                each(rows, node, pins, VALUE, done);
                rows.add(GraphRow.cells(List.of(new GraphCell.Field(field(node, "op"))), List.of(new GraphCell.Field(field(node, "content")))));
            }
            case TEXT_JOIN -> rows.add(single(node, "content"));
            case AVERAGE -> {
                each(rows, node, pins, VALUE, done);
                rows.add(labelled(node, "window"));
            }
            case ROUND -> {
                each(rows, node, pins, VALUE, done);
                rows.add(GraphRow.cells(List.of(new GraphCell.Field(field(node, "op"))), List.of(new GraphCell.Field(field(node, "step")))));
            }
            case WAIT -> rows.add(GraphRow.cells(List.of(new GraphCell.Text(FlowText.tr("still"))), List.of(new GraphCell.Value(FlowEditor.STILL, true))));
            case SIGN, MATH, AGGREGATE, LOGIC -> rows.add(single(node, "op"));
            default -> {
            }
        }
        for (FlowPin pin : pins) if (!done.contains(side(pin))) row(rows, node, pin);
        if (type.grows() != null && type.rows(node) < type.grows().max() && !editor.readOnly()) {
            rows.add(GraphRow.action("grow", FlowText.tr("grow." + (node.type().equals(SEQUENCE) ? "step" : node.type().equals(IF) ? "condition" : "input"))));
        }
        if (node.type().equals(SUBFLOW) && context.document().subflow(node.text(FLOW, "")) != null) rows.add(GraphRow.action("open", FlowText.tr("open_subflow")));
        return rows;
    }

    private static String side(FlowPin pin) {
        return (pin.output() ? ">" : "<") + pin.id();
    }

    @Nullable
    private static FlowPin find(List<FlowPin> pins, String id) {
        for (FlowPin pin : pins) if (!pin.output() && pin.id().equals(id)) return pin;
        return null;
    }

    private void each(List<GraphRow> rows, FlowNode node, List<FlowPin> pins, String id, Set<String> done) {
        FlowPin pin = find(pins, id);
        if (pin == null) return;
        row(rows, node, pin);
        done.add(side(pin));
    }

    private void row(List<GraphRow> rows, FlowNode node, FlowPin pin) {
        if (header(node, pin)) return;
        GraphPin shown = pin(node, pin);
        // What a trigger that reads its device measured is in its first row already.
        if (pin.output() && pin.id().equals(VALUE) && node.device() != null && !node.type().equals(DEVICE)) {
            rows.add(new GraphRow(null, shown, List.of(), List.of(new GraphCell.Text(shown.label())), null));
        } else if (pin.output()) {
            rows.add(GraphRow.output(shown));
        } else {
            GraphField field = wired(node, pin) || pin.missing() ? null : field(node, pin);
            rows.add(field == null ? GraphRow.input(shown) : GraphRow.input(shown, field));
        }
    }

    /** An input with a setting where its name would be: "above 30". */
    private void merged(List<GraphRow> rows, FlowNode node, List<FlowPin> pins, String id, String param, Set<String> done) {
        FlowPin pin = find(pins, id);
        if (pin == null) return;
        GraphCell value = wired(node, pin) ? new GraphCell.Value(id, false) : new GraphCell.Field(field(node, pin));
        rows.add(new GraphRow(pin(node, pin), null, List.of(new GraphCell.Field(field(node, param))), List.of(value), null));
        done.add(side(pin));
    }

    /** Two limits on one line while neither has a wire; with one, or opened, they are two inputs. */
    private void span(List<GraphRow> rows, FlowNode node, List<FlowPin> pins, String label, String low, String high, Set<String> done) {
        FlowPin from = find(pins, low), to = find(pins, high);
        if (from == null || to == null || wired(node, from) || wired(node, to) || node.params().containsKey(FlowEditor.ALL)) {
            each(rows, node, pins, low, done);
            each(rows, node, pins, high, done);
            return;
        }
        rows.add(GraphRow.cells(List.of(new GraphCell.Text(FlowText.tr("span." + label))), List.of(new GraphCell.Field(field(node, from)),
                new GraphCell.Text(FlowText.tr("span.to")), new GraphCell.Field(field(node, to)))));
        done.add(side(from));
        done.add(side(to));
    }

    private GraphRow single(FlowNode node, String param) {
        return GraphRow.cells(List.of(new GraphCell.Field(field(node, param))), List.of());
    }

    private GraphRow labelled(FlowNode node, String param) {
        return GraphRow.cells(List.of(new GraphCell.Text(text(FlowText.param(node, param)))), List.of(new GraphCell.Field(field(node, param))));
    }

    /** Whether the player asked for the pin to be on the node. */
    static boolean pinned(FlowNode node, FlowPin pin) {
        return List.of(node.text(FlowEditor.SHOWN, "").split(",")).contains(side(pin));
    }

    static FlowNode pin(FlowNode node, FlowPin pin, boolean on) {
        List<String> all = new ArrayList<>(List.of(node.text(FlowEditor.SHOWN, "").split(",")));
        all.removeIf(each -> each.isEmpty() || each.equals(side(pin)));
        if (on) all.add(side(pin));
        return node.with(FlowEditor.SHOWN, all.isEmpty() ? null : String.join(",", all));
    }

    /** What is in use and what matters most; the rest is a click away. */
    private List<GraphRow> device(FlowNode node, List<FlowPin> pins) {
        boolean all = node.params().containsKey(FlowEditor.ALL);
        List<FlowPin> usual = new ArrayList<>(usual(pins));
        // A node that is only read from has no use for its commands.
        boolean read = false, told = false;
        for (FlowPin pin : pins) {
            if (pin.type() != FlowType.FLOW && pin.output() && wired(node, pin)) read = true;
            if (!pin.output() && (wired(node, pin) || node.params().containsKey(pin.id()))) told = true;
        }
        if (read && !told) usual.removeIf(pin -> pin.kind() == FlowPin.Kind.COMMAND);
        List<GraphRow> rows = new ArrayList<>();
        int hidden = 0;
        for (FlowPin pin : pins) {
            if (pin.type() == FlowType.FLOW && !pin.missing()) continue;
            boolean used = pin.missing() || wired(node, pin) || !pin.output() && node.params().containsKey(pin.id());
            if (all || used || usual.contains(pin) || pinned(node, pin)) row(rows, node, pin);
            else hidden++;
        }
        if (hidden > 0) rows.add(GraphRow.action("all", FlowText.tr("more", hidden)));
        else if (all) rows.add(GraphRow.action("all", FlowText.tr("less")));
        return rows;
    }

    static List<FlowPin> usual(List<FlowPin> pins) {
        List<FlowPin> result = new ArrayList<>();
        boolean redstone = false;
        for (FlowPin pin : pins) {
            if (pin.kind() == FlowPin.Kind.COMMAND && pin.command() != null && pin.id().equals(CommandSpec.REDSTONE)) {
                result.add(pin);
                redstone = true;
            }
        }
        // A block that redstone does nothing to shows what else can be told to it.
        for (FlowPin pin : pins) {
            if (!redstone && pin.kind() == FlowPin.Kind.COMMAND && pin.command() != null && !pin.command().locked() && result.size() < 2) result.add(pin);
        }
        for (FlowPin pin : pins) if (pin.kind() == FlowPin.Kind.QUESTION) result.add(pin);
        List<FlowPin> reads = pins.stream().filter(pin -> pin.kind() == FlowPin.Kind.READ && !pin.missing()).toList();
        List<FlowPin> own = reads.stream().filter(pin -> !PLAIN.contains(pin.id())).toList();
        result.addAll((own.isEmpty() ? reads : own).stream().limit(READS).toList());
        return result;
    }

    // Fields

    private static List<GraphField.Option> yesNo(boolean none) {
        List<GraphField.Option> options = new ArrayList<>(List.of(new GraphField.Option("1", text(FlowText.yes(true))),
                new GraphField.Option("0", text(FlowText.yes(false)))));
        if (none) options.add(new GraphField.Option(null, FlowText.tr("leave_alone")));
        return options;
    }

    /** What an input without a wire is set to on the node, or null for one that only takes a wire. */
    @Nullable
    GraphField field(FlowNode node, FlowPin pin) {
        Object value = node.params().get(pin.id());
        boolean command = pin.kind() == FlowPin.Kind.COMMAND;
        // The first input of what changes a value is there for the wire.
        if (pin.kind() == FlowPin.Kind.NODE && pin.id().equals(VALUE) && !node.type().equals(SET)) return null;
        Component none = Component.literal("\u2014");
        switch (pin.type()) {
            case NUMBER -> {
                Double now = value instanceof Double number ? number : value == null && pin.fallback() instanceof Double fallback ? fallback : null;
                var range = pin.spec() == null ? null : pin.spec().range();
                double min = range == null ? -1e6 : range.min(), max = range == null ? 1e6 : range.max();
                var field = GraphField.number(pin.id(), now == null ? none : text(FlowText.value(now, pin.spec())), now, min, max);
                if (command || range != null || node.type().equals(WAIT) || node.type().equals(PULSE)) field = field.withStepper(1);
                return pin.fallback() == null ? field.withClear() : field;
            }
            case BOOL -> {
                Component shown = value == null ? none : text(FlowText.yes(!value.equals(0.0) && !value.equals("false")));
                return GraphField.choice(pin.id(), shown, yesNo(true));
            }
            case OPTION -> {
                if (pin.options().isEmpty()) return null;
                List<GraphField.Option> options = new ArrayList<>();
                for (String word : pin.options()) options.add(new GraphField.Option(word, text(FlowText.option(pin.spec().id(), word))));
                options.add(new GraphField.Option(null, FlowText.tr("leave_alone")));
                return GraphField.choice(pin.id(), value == null ? none : text(FlowText.option(pin.spec().id(), value.toString())), options);
            }
            case TEXT -> {
                String now = value == null ? "" : value.toString();
                return GraphField.text(pin.id(), now.isEmpty() ? none : text(now), now, TEXT_LENGTH);
            }
            default -> {
                return null;
            }
        }
    }

    private List<CommandSpec> commands(FlowNode node) {
        DeviceInfo info = context.device(node.device());
        return info == null ? List.of() : info.commands().stream().filter(command -> command.type() == ValueType.NUMBER || command.type() == ValueType.BOOL).toList();
    }

    /** The readings a trigger can wait on. */
    static List<ChannelSpec> watchable(FlowNode node, DeviceInfo info) {
        return info.reads().stream().filter(spec -> switch (node.type()) {
            case CROSSED, RANGE -> spec.type() == ValueType.NUMBER;
            case SWITCHED -> spec.type() == ValueType.BOOL;
            case BECAME -> spec.type() == ValueType.OPTION;
            default -> true;
        }).toList();
    }

    private static GraphField choice(String id, String shown, List<GraphField.Option> options) {
        return options.isEmpty() ? GraphField.choice(id, text(shown), List.of(new GraphField.Option(null, FlowText.tr("none_here"))))
                : GraphField.choice(id, text(shown), options);
    }

    /** A setting of a node. */
    GraphField field(FlowNode node, String id) {
        DeviceInfo info = context.device(node.device());
        switch (id) {
            case FlowEditor.DEVICE_FIELD -> {
                return choice(id, node.device() == null ? FlowText.str("choose_device_short") : FlowText.device(context, node.device()),
                        deviceOptions(node));
            }
            case CHANNEL -> {
                String channel = node.text(CHANNEL, "");
                return choice(id, channel.isEmpty() ? "\u2014" : FlowText.channel(info, channel), info == null ? List.of() : watchable(node, info).stream()
                        .map(spec -> new GraphField.Option(spec.id(), text(FlowText.channel(info, spec.id())))).toList());
            }
            case VARIABLE -> {
                List<GraphField.Option> options = new ArrayList<>();
                for (FlowVariable variable : context.document().variables()) {
                    if (!node.type().equals(ADD) || variable.type() == FlowType.NUMBER) options.add(new GraphField.Option(variable.id(), text(variable.name())));
                }
                options.add(new GraphField.Option(FlowEditor.NEW, FlowText.tr("variable.new")));
                return choice(id, FlowText.variable(context.document().variable(node.text(VARIABLE, ""))), options);
            }
            case OPTION -> {
                String of = node.text(OPTIONS_OF, ""), now = node.text(OPTION, "");
                return choice(id, now.isEmpty() ? "\u2014" : FlowText.option(of, now), options(node).stream()
                        .map(word -> new GraphField.Option(word, text(FlowText.option(of, word)))).toList());
            }
            case "command" -> {
                String now = node.text("command", "redstone");
                String shown = commands(node).stream().filter(command -> command.id().equals(now)).findFirst().map(command -> IoText.command(command.name()))
                        .orElse(IoText.command("signal"));
                return choice(id, shown, commands(node).stream().map(command ->
                        new GraphField.Option(command.id(), text(IoText.command(command.name())))).toList());
            }
            case FLOW -> {
                Flow inside = context.document().subflow(node.text(FLOW, ""));
                return choice(id, inside == null ? "\u2014" : inside.name(), context.document().subflows().stream()
                        .map(flow -> new GraphField.Option(flow.id(), text(flow.name()))).toList());
            }
            case "content" -> {
                if (node.type().equals(CONSTANT)) return constant(node);
            }
            default -> {
            }
        }
        FlowParam param = com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.of(node.type()).param(id);
        if (!param.options().isEmpty()) {
            return choice(id, FlowText.choice(id, param.text(node)), param.options().stream()
                    .map(word -> new GraphField.Option(word, text(FlowText.choice(id, word)))).toList());
        }
        if (param.isNumber()) {
            double now = param.number(node);
            String unit = id.equals("ticks") || id.equals("gap") || id.equals("window") ? " " + FlowText.str("ticks") : "";
            var field = GraphField.number(id, text(FlowText.number(now) + unit), now, param.min(), param.max());
            return param.max() <= 12000 ? field.withStepper(param.step()) : field;
        }
        String now = param.text(node);
        return GraphField.text(id, text(now.isEmpty() ? "\u2014" : now), now, TEXT_LENGTH);
    }

    private GraphField constant(FlowNode node) {
        Object content = node.params().get("content");
        String type = com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.of(CONSTANT).param(TYPE).text(node);
        if (type.equals("text")) {
            String now = content == null ? "" : content.toString();
            return GraphField.text("content", text(now.isEmpty() ? "\u2014" : now), now, TEXT_LENGTH);
        }
        double now = content instanceof Double number ? number : 0;
        if (type.equals("bool")) return GraphField.choice("content", text(FlowText.yes(now != 0)), yesNo(false));
        return GraphField.number("content", text(FlowText.number(now)), now, -1e9, 1e9);
    }

    /** The devices that can stand in the node, by name. */
    private List<GraphField.Option> deviceOptions(FlowNode node) {
        return pointable(node, context.devices()).stream().map(info ->
                new GraphField.Option(FlowNetwork.key(info.ref()), text(FlowText.device(info)))).toList();
    }

    static List<DeviceInfo> pointable(FlowNode node, List<DeviceInfo> devices) {
        return devices.stream().filter(info -> node.type().equals(DEVICE) || (node.type().equals(PULSE) ? !info.commands().isEmpty()
                : !watchable(node, info).isEmpty())).toList();
    }

    /** The settings that are not on the node, or that are easier to read with their name. */
    static List<String> settings(FlowNode node) {
        FlowNodeType type = com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.of(node.type());
        if (type == null) return List.of();
        List<String> result = new ArrayList<>();
        if (type.trigger() && node.device() != null) result.addAll(List.of(FlowEditor.DEVICE_FIELD, CHANNEL));
        if (node.type().equals(PULSE)) result.add(FlowEditor.DEVICE_FIELD);
        for (FlowParam param : type.params()) if (!param.id().equals(OPTIONS) && !param.id().equals(OPTIONS_OF) && !(edge(node) && param.id().equals(FLOW))) result.add(param.id());
        if (type.grows() != null) result.add(type.grows().id());
        return result;
    }

    static PinRef ref(FlowNode node, FlowPin pin) {
        return new PinRef(node.id(), pin.id(), pin.output());
    }
}
