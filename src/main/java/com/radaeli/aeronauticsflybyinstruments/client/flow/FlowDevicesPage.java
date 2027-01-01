package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.client.FbiTheme;
import com.radaeli.aeronauticsflybyinstruments.client.IoText;
import com.radaeli.aeronauticsflybyinstruments.io.IoLabels;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.network.FlowNetwork;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ScrollView;
import com.radaeli.ruilib.ui.SearchField;
import com.radaeli.ruilib.ui.SurfaceVariant;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContainer;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.radaeli.aeronauticsflybyinstruments.client.flow.FlowParts.*;

/** Everything on the network with its live readings, searchable; ports and their channels are named here. */
final class FlowDevicesPage extends UiContainer {
    private static final int LIST = 190, SEARCH = 16;

    private final FlowDesk desk;
    private final FlowEditor editor;
    private final SearchField search = new SearchField(FlowText.tr("devices.search"));
    private final ScrollView list = new ScrollView(1).setSurface(SurfaceVariant.PLAIN);
    private final ScrollView detail = new ScrollView(3).setSurface(SurfaceVariant.PLAIN);
    private String selected = "";

    FlowDevicesPage(FlowDesk desk, FlowEditor editor) {
        this.desk = desk;
        this.editor = editor;
        search.setMaxLength(48);
        search.setResponder(typed -> fillList());
        add(search);
        add(list);
        add(detail);
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        Bounds at = bounds();
        int left = Math.min(LIST, at.width() / 2);
        search.layout(font, theme, new Bounds(at.x() + 6, at.y() + 4, left, SEARCH));
        list.layout(font, theme, new Bounds(at.x() + 6, at.y() + SEARCH + 8, left, Math.max(0, at.height() - SEARCH - 12)));
        detail.layout(font, theme, new Bounds(at.x() + left + 18, at.y() + 4, Math.min(360, Math.max(0, at.width() - left - 24)), Math.max(0, at.height() - 8)));
    }

    boolean busy() {
        boolean[] typing = {false};
        detail.visitFocusable(part -> typing[0] |= part instanceof Entry && part.isFocused());
        return typing[0];
    }

    void rebuild() {
        fillList();
        fillDetail();
    }

    void select(DeviceInfo info) {
        selected = FlowNetwork.key(info.ref());
        detail.setScrollOffset(0);
        rebuild();
    }

    private static boolean matches(DeviceInfo info, String wanted) {
        String all = FlowText.device(info) + " " + FlowText.block(info) + " " + FlowText.deviceType(info.type()) + " " + String.join(" ", info.labels().values());
        return all.toLowerCase(Locale.ROOT).contains(wanted);
    }

    private void fillList() {
        for (UiComponent part : List.copyOf(list.children())) list.remove(part);
        String wanted = search.value().strip().toLowerCase(Locale.ROOT);
        List<DeviceInfo> shown = editor.devices().stream().filter(info -> matches(info, wanted))
                .sorted(Comparator.<DeviceInfo, Boolean>comparing(info -> info.name().isBlank()).thenComparing(FlowText::device, String.CASE_INSENSITIVE_ORDER)).toList();
        if (shown.stream().noneMatch(info -> FlowNetwork.key(info.ref()).equals(selected))) selected = shown.isEmpty() ? "" : FlowNetwork.key(shown.getFirst().ref());
        if (shown.isEmpty()) list.add(note(FlowText.tr(editor.devices().isEmpty() ? "devices.empty" : "devices.no_match")));
        for (DeviceInfo info : shown) {
            FlowLook look = FlowLook.device(info.type());
            String detail = FlowText.detail(info, editor.devices());
            list.add(new Line(Component.literal(FlowText.device(info)), () -> Component.literal(detail), () -> select(info))
                    .icon(look, look.color).selected(FlowNetwork.key(info.ref()).equals(selected)).tint(duplicated(info) ? FbiTheme.BRASS_BRIGHT : 0));
        }
        desk.relayout(list);
    }

    /** The label of a channel as the computer finds it; the same one twice reaches neither. */
    private Map<String, Integer> labels() {
        Map<String, Integer> times = new HashMap<>();
        for (DeviceInfo info : editor.devices()) for (String label : info.labels().values()) times.merge(IoLabels.key(label), 1, Integer::sum);
        return times;
    }

    private boolean duplicated(DeviceInfo info) {
        Map<String, Integer> times = labels();
        return info.labels().values().stream().anyMatch(label -> times.getOrDefault(IoLabels.key(label), 0) > 1);
    }

    private void fillDetail() {
        for (UiComponent part : List.copyOf(detail.children())) detail.remove(part);
        DeviceInfo info = editor.devices().stream().filter(each -> FlowNetwork.key(each.ref()).equals(selected)).findFirst().orElse(null);
        if (info != null) fill(info);
        desk.relayout(detail);
    }

    private void fill(DeviceInfo info) {
        boolean port = info.type().equals("io_port"), editable = !editor.readOnly();
        detail.add(heading(Component.literal(FlowText.device(info))));
        String kind = FlowText.deviceType(info.type());
        if (port || !kind.equals(FlowText.device(info))) detail.add(note(Component.literal(kind + (port && !info.host().isEmpty() ? " \u00B7 " + FlowText.block(info) : ""))));
        List<String> flows = new ArrayList<>();
        for (List<Flow> all : List.of(editor.document().flows(), editor.document().subflows())) {
            for (Flow flow : all) {
                if (flow.nodes().stream().anyMatch(node -> node.device() != null && info.equals(editor.context().device(node.device())))) flows.add(flow.name());
            }
        }
        detail.add(note(flows.isEmpty() ? FlowText.tr("devices.unused") : FlowText.tr("devices.used", String.join(", ", flows))));
        if (port) {
            Entry name = new Entry(FlowText.tr("devices.no_name"), info.name(), IoLabels.MAX_LENGTH, typed -> desk.rename(info, typed));
            name.setEnabled(editable);
            detail.add(new Pair(FlowText.tr("port_name"), name));
        }
        detail.add(button(FlowText.tr("show_in_world"), () -> desk.showInWorld(info)));
        if (duplicated(info)) detail.add(note(FlowText.tr("devices.duplicated")));
        detail.add(heading(FlowText.tr("readings")));
        if (port) detail.add(note(FlowText.tr("devices.labels_hint")));
        String device = FlowNetwork.key(info.ref());
        for (ChannelSpec spec : info.reads()) {
            Line line = new Line(Component.literal(IoText.channel(spec.id())), () -> {
                var now = editor.live(device + ">" + spec.id());
                return Component.literal(now == null || now.value() == null ? "\u2014" : FlowText.value(now.value(), spec));
            }, null).light(FlowLook.pin(com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType.of(spec.type())).color());
            if (!port) {
                detail.add(line);
                continue;
            }
            Entry label = new Entry(FlowText.tr("devices.no_label"), info.labels().getOrDefault(spec.id(), ""), IoLabels.MAX_LENGTH,
                    typed -> desk.label(info, spec.id(), typed));
            label.setEnabled(editable);
            detail.add(new Pair(line, label));
        }
        if (info.commands().isEmpty()) return;
        detail.add(heading(FlowText.tr("commands")));
        for (CommandSpec command : info.commands()) {
            detail.add(new Line(Component.literal(IoText.command(command.name())), () -> command.locked() && !info.assembly()
                    ? FlowText.tr("devices.locked") : Component.literal(FlowText.dataType(com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType.of(command.type()))), null));
        }
    }
}
