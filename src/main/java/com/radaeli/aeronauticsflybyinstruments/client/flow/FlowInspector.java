package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.client.FbiTheme;
import com.radaeli.aeronauticsflybyinstruments.io.IoLabels;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowEditing;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowPin;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowProblem;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowVariable;
import com.radaeli.aeronauticsflybyinstruments.network.FlowStatePayload;
import com.radaeli.ruilib.ui.Button;
import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.ScrollView;
import com.radaeli.ruilib.ui.SurfaceVariant;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.graph.GraphField;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.radaeli.aeronauticsflybyinstruments.client.flow.FlowParts.*;

/** The panel on the right: the selected node, the problems, the variables or the history. */
final class FlowInspector extends com.radaeli.ruilib.ui.UiContainer {
    enum Page { NODE, PROBLEMS, VARIABLES, HISTORY }

    private final ScrollView scroll = new ScrollView(3).setSurface(SurfaceVariant.PLAIN);
    private final FlowDesk desk;
    private final FlowEditor editor;
    private Page page = Page.NODE;
    private final List<UiComponent> parts = new ArrayList<>();

    FlowInspector(FlowDesk desk, FlowEditor editor) {
        this.desk = desk;
        this.editor = editor;
        add(scroll);
    }

    @Override
    protected com.radaeli.ruilib.ui.UiSize measureIntrinsic(net.minecraft.client.gui.Font font, com.radaeli.ruilib.ui.UiTheme theme, int maxWidth, int maxHeight) {
        return new com.radaeli.ruilib.ui.UiSize(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(net.minecraft.client.gui.Font font, com.radaeli.ruilib.ui.UiTheme theme) {
        scroll.layout(font, theme, bounds());
    }

    Page page() {
        return page;
    }

    void page(Page wanted) {
        page = wanted;
        scroll.setScrollOffset(0);
        rebuild();
    }

    /** False while the player types here: what is being typed must not go away. */
    boolean busy() {
        boolean[] typing = {false};
        visitFocusable(part -> typing[0] |= part instanceof Entry && part.isFocused());
        return typing[0];
    }

    void rebuild() {
        for (UiComponent part : List.copyOf(scroll.children())) scroll.remove(part);
        parts.clear();
        switch (page) {
            case NODE -> node();
            case PROBLEMS -> problems();
            case VARIABLES -> variables();
            case HISTORY -> history();
        }
        parts.forEach(scroll::add);
        desk.relayout(scroll);
    }

    private void put(UiComponent part) {
        parts.add(part);
    }

    private Component text(String text) {
        return Component.literal(text);
    }

    private boolean editable() {
        return !editor.readOnly();
    }

    private void entry(Component label, String value, int length, Consumer<String> done) {
        Entry entry = new Entry(Component.empty(), value, length, done);
        entry.setEnabled(editable());
        put(new Pair(label, entry));
    }

    /** The control of a field of a node, the same field the node shows. */
    private UiComponent control(int node, GraphField field) {
        UiComponent control;
        if (!field.options().isEmpty()) {
            Button[] button = new Button[1];
            button[0] = button(field.shown(), () -> {
                List<ContextMenu.Item> items = new ArrayList<>();
                for (GraphField.Option option : field.options()) {
                    items.add(ContextMenu.Item.action(option.label(), () -> editor.choose(node, field.id(), option.value())));
                }
                desk.menu(button[0].bounds(), items);
            });
            control = button[0];
        } else if (field.text() != null) {
            control = new Entry(Component.empty(), field.text(), field.maxLength(), typed -> editor.set(node, field.id(), typed, null));
        } else {
            String shown = field.number() == null ? "" : java.math.BigDecimal.valueOf(field.number()).stripTrailingZeros().toPlainString();
            control = new Entry(text("\u2014"), shown, 16, typed -> {
                Double value = typed.isBlank() ? null : field.parse(typed);
                if (value != null || typed.isBlank() && field.clearable()) editor.set(node, field.id(), value, null);
                else rebuild();
            });
        }
        control.setEnabled(editable());
        return control;
    }

    // The selected node

    private void node() {
        var selected = desk.selected();
        FlowNode node = selected.size() == 1 ? editor.flow().node(selected.iterator().next()) : null;
        if (node == null) {
            flow();
            return;
        }
        FlowCards cards = new FlowCards(editor);
        put(heading(text(FlowText.title(node, editor.context()))));
        put(note(FlowText.has("help." + node.type()) ? FlowText.tr("help." + node.type()) : FlowText.tr("unknown_node")));
        for (FlowProblem problem : editor.problems(node.id())) {
            put(new com.radaeli.ruilib.ui.Label(text("\u26A0 " + FlowText.problem(problem, node)), problem.code().blocks ? FbiTheme.REDSTONE : FbiTheme.BRASS_BRIGHT)
                    .setOverflow(com.radaeli.ruilib.ui.UiText.Overflow.WRAP, 4));
        }
        boolean edge = node.type().equals(FlowNodes.SUBFLOW_IN) || node.type().equals(FlowNodes.SUBFLOW_OUT);
        if (edge) {
            ports(node.type().equals(FlowNodes.SUBFLOW_OUT));
            return;
        }
        entry(FlowText.tr("node_name"), node.text(FlowNode.TITLE, ""), 48, typed -> editor.set(node.id(), FlowNode.TITLE, typed.isBlank() ? null : typed.strip(), null));
        DeviceInfo info = editor.context().device(node.device());
        if (node.type().equals(FlowNodes.DEVICE)) device(node, info);
        for (String setting : FlowCards.settings(node)) {
            put(new Pair(text(setting.equals(FlowEditor.DEVICE_FIELD) ? FlowText.str("device") : FlowText.param(node, setting)), control(node.id(), cards.field(node, setting))));
        }
        pins(node, cards);
    }

    private void device(FlowNode node, DeviceInfo info) {
        if (info != null && info.type().equals("io_port")) {
            entry(FlowText.tr("port_name"), info.name(), IoLabels.MAX_LENGTH, typed -> desk.rename(info, typed));
        }
        Button point = button(FlowText.tr(info == null ? "point" : "point_other"), () -> desk.point(node.id()));
        point.setEnabled(editable());
        put(point);
        if (info != null) put(button(FlowText.tr("show_in_world"), () -> desk.showInWorld(info)));
    }

    private void pins(FlowNode node, FlowCards cards) {
        List<FlowPin> pins = editor.graph().pins(node).stream().filter(pin -> pin.type() != FlowType.FLOW).toList();
        List<FlowPin> inputs = pins.stream().filter(pin -> !pin.output()).toList(), outputs = pins.stream().filter(FlowPin::output).toList();
        boolean device = node.type().equals(FlowNodes.DEVICE);
        if (!inputs.isEmpty()) put(heading(FlowText.tr(device ? "commands" : "inputs")));
        for (FlowPin pin : inputs) {
            Component name = text(FlowText.pin(node, pin, editor.context()));
            boolean wired = editor.graph().into(node.id(), pin.id()) != null;
            GraphField field = wired || pin.missing() ? null : cards.field(node, pin);
            if (field == null) put(new Line(name, () -> editor.value(FlowCards.ref(node, pin)).text(), null));
            else put(new Pair(name, control(node.id(), field)));
        }
        if (outputs.isEmpty()) return;
        put(heading(FlowText.tr(device ? "readings" : "outputs")));
        if (device) put(note(FlowText.tr("readings_hint")));
        List<FlowPin> usual = FlowCards.usual(pins);
        for (FlowPin pin : outputs) {
            boolean always = !device || usual.contains(pin) || !editor.graph().outOf(node.id(), pin.id()).isEmpty();
            boolean on = always || FlowCards.pinned(node, pin);
            Runnable toggle = device && !always && editable() ? () -> editor.change(FlowCards.pin(editor.flow().node(node.id()), pin, !on), null) : null;
            put(new Line(text(FlowText.pin(node, pin, editor.context())), () -> editor.value(FlowCards.ref(node, pin)).text(), toggle)
                    .light(device ? on ? FlowLook.pin(pin.type()).color() : 1 : 0));
        }
    }

    // The flow, when nothing is selected

    private void flow() {
        Flow flow = editor.flow();
        boolean inside = editor.isSubflow();
        put(heading(FlowText.tr(inside ? "subflow" : "flow")));
        entry(FlowText.tr("name"), flow.name(), 48, typed -> {
            if (!typed.isBlank()) editor.change(editor.flow().named(typed.strip()), null);
        });
        put(note(FlowText.tr(desk.selected().size() > 1 ? "several_selected" : "nothing_selected", desk.selected().size())));
        put(button(FlowText.tr("shortcuts"), desk::shortcuts));
        if (inside) {
            ports(false);
            ports(true);
        }
    }

    /** The pins of the subflow itself. */
    private void ports(boolean output) {
        Flow flow = editor.flow();
        put(heading(FlowText.tr(output ? "ports_out" : "ports_in")));
        for (Flow.Port port : flow.ports()) {
            if (port.output() != output) continue;
            Entry entry = new Entry(Component.empty(), port.name(), 32, typed -> {
                if (!typed.isBlank()) editor.change(editor.flow().withPorts(editor.flow().ports().stream().map(each -> each.id().equals(port.id())
                        ? new Flow.Port(port.id(), typed.strip(), output, port.type()) : each).toList()), null);
            });
            entry.setEnabled(editable());
            put(new Pair(text(FlowText.dataType(port.type())), entry));
        }
        if (!editable()) return;
        Button[] add = new Button[1];
        add[0] = button(FlowText.tr("add_port"), () -> {
            List<ContextMenu.Item> items = new ArrayList<>();
            for (FlowType type : List.of(FlowType.FLOW, FlowType.NUMBER, FlowType.BOOL, FlowType.OPTION, FlowType.TEXT)) {
                items.add(ContextMenu.Item.action(text(FlowText.dataType(type)), () -> {
                    List<Flow.Port> ports = new ArrayList<>(editor.flow().ports());
                    ports.add(new Flow.Port("p" + FlowEditing.newId(), FlowText.dataType(type), output, type));
                    editor.change(editor.flow().withPorts(ports), null);
                }));
            }
            desk.menu(add[0].bounds(), items);
        });
        put(add[0]);
        if (flow.ports().stream().anyMatch(port -> port.output() == output)) {
            Button[] remove = new Button[1];
            remove[0] = button(FlowText.tr("remove_port"), () -> desk.menu(remove[0].bounds(), editor.flow().ports().stream()
                    .filter(port -> port.output() == output).map(port -> ContextMenu.Item.action(text(port.name()), () -> editor.removePort(port.id()))).toList()));
            put(remove[0]);
        }
    }

    // The other pages

    private void problems() {
        put(heading(FlowText.tr("page.problems")));
        if (editor.problems().isEmpty()) {
            put(note(FlowText.tr("no_problems")));
            return;
        }
        for (FlowProblem problem : editor.problems()) {
            Flow flow = FlowEditing.flow(editor.document(), problem.flow());
            FlowNode node = flow == null ? null : flow.node(problem.node());
            String where = node == null ? flow == null ? "" : flow.name() : FlowText.title(node, editor.context());
            String words = FlowText.problem(problem, node);
            Line line = new Line(text(where), () -> Component.empty(), () -> desk.goTo(problem)).icon(FlowLook.WARNING, problem.code().blocks ? FbiTheme.REDSTONE : FbiTheme.BRASS_BRIGHT);
            line.tooltip(text(words));
            put(line);
            put(note(text(words)));
        }
    }

    private void variables() {
        put(heading(FlowText.tr("page.variables")));
        put(note(FlowText.tr("variables_hint")));
        for (FlowVariable variable : editor.document().variables()) {
            put(new Line(text(variable.name()), () -> {
                var now = editor.live("variable:" + variable.id());
                return now == null || now.value() == null ? text(FlowText.dataType(variable.type())) : text(FlowText.value(now.value(), null));
            }, null).tint(FbiTheme.BRASS_LIGHT));
            entry(FlowText.tr("name"), variable.name(), 32, typed -> {
                if (!typed.isBlank()) editor.variable(new FlowVariable(variable.id(), typed.strip(), variable.type(), variable.initial()));
            });
            entry(FlowText.tr("variable.initial"), variable.initial(), 64, typed ->
                    editor.variable(new FlowVariable(variable.id(), variable.name(), variable.type(), typed)));
            if (!editable()) continue;
            if (editor.applied().variable(variable.id()) != null) put(button(FlowText.tr("variable.reset"), () -> desk.resetVariable(variable)));
            put(button(FlowText.tr("variable.delete"), () -> editor.removeVariable(variable.id())));
        }
        if (editable()) put(button(FlowText.tr("variable.new"), () -> desk.newVariable(0)));
    }

    private void history() {
        put(heading(FlowText.tr("page.history")));
        put(note(FlowText.tr("history_hint")));
        List<FlowStatePayload.Past> history = desk.history();
        if (history.isEmpty()) put(note(FlowText.tr("history_empty")));
        boolean running = false;
        for (int i = 0; i < history.size(); i++) {
            FlowStatePayload.Past past = history.get(i);
            int index = i;
            put(new Line(FlowText.tr(!past.applied() ? "history.draft" : running ? "history.applied" : "history.running"), () -> text(ago(past.time())), null)
                    .tint(past.applied() ? FbiTheme.BRASS_LIGHT : 0));
            running |= past.applied();
            put(note(FlowText.tr("history.by", past.player(), past.nodes())));
            Button restore = button(FlowText.tr("history.restore"), () -> desk.restore(index));
            restore.setEnabled(editable());
            put(restore);
        }
    }

    private static String ago(long time) {
        long minutes = Math.max(0, (System.currentTimeMillis() - time) / 60_000);
        if (minutes < 1) return FlowText.str("ago.now");
        if (minutes < 60) return FlowText.str("ago.minutes", minutes);
        return minutes < 48 * 60 ? FlowText.str("ago.hours", minutes / 60) : FlowText.str("ago.days", minutes / 1440);
    }
}
