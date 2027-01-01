package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.client.IoText;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.device.NoReading;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowContext;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDevice;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowPin;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowProblem;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowVariable;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import javax.annotation.Nullable;
import java.util.Locale;

/** The words of the flow editor. */
final class FlowText {
    static final String KEY = "gui.aeronautics_fly_by_instruments.flow.";

    private FlowText() {
    }

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    static String str(String key, Object... args) {
        return I18n.get(KEY + key, args);
    }

    static boolean has(String key) {
        return I18n.exists(KEY + key);
    }

    // Devices

    static String deviceType(String type) {
        return has("device." + type) ? str("device." + type) : type;
    }

    /** What the block is: the one a port is on, or the device itself. */
    static String block(DeviceInfo info) {
        return info.host().isEmpty() ? deviceType(info.type()) : I18n.get(info.host());
    }

    /**
     * Where it is, for a nameless block that has a twin; else empty. On a table, the cell; in the world, how far from
     * the Manager it is, along the axes that tell the twins apart.
     */
    static String where(DeviceInfo info, java.util.List<DeviceInfo> all) {
        if (!info.name().isBlank()) return "";
        var twins = all.stream().filter(each -> !each.ref().equals(info.ref()) && each.name().isBlank()
                && each.type().equals(info.type()) && each.host().equals(info.host())).toList();
        if (twins.isEmpty()) return "";
        var offset = info.ref().offset();
        java.util.List<String> axes = new java.util.ArrayList<>();
        for (var axis : net.minecraft.core.Direction.Axis.values()) {
            if (twins.stream().anyMatch(each -> each.ref().offset().get(axis) != offset.get(axis))) axes.add(axis.getName() + " " + offset.get(axis));
        }
        String from = String.join(", ", axes);
        if (info.place().isEmpty()) return from;
        String cell = str("device_cell", (Object[]) info.place().split(", "));
        return twins.stream().anyMatch(each -> each.place().equals(info.place())) ? cell + " (" + from + ")" : cell;
    }

    /** What to tell it from the others by: the block when it has a name, or the place when it has a twin. */
    static String detail(DeviceInfo info, java.util.List<DeviceInfo> all) {
        return info.name().isBlank() ? where(info, all) : block(info);
    }

    /** Its name, with the place when it has a twin. */
    static String deviceAt(DeviceInfo info, java.util.List<DeviceInfo> all) {
        String where = where(info, all);
        return where.isEmpty() ? device(info) : device(info) + " \u00b7 " + where;
    }

    static String device(DeviceInfo info) {
        return info.name().isBlank() ? block(info) : info.name();
    }

    static String device(FlowContext context, FlowDevice device) {
        DeviceInfo info = context.device(device);
        if (info != null) return device(info);
        return device.name().isBlank() ? deviceType(device.type()) : device.name();
    }

    // Nodes

    static String type(String type) {
        return has("node." + type) ? str("node." + type) : type;
    }

    static String title(FlowNode node, FlowContext context) {
        String given = node.text(FlowNode.TITLE, "");
        if (!given.isEmpty()) return given;
        if (node.type().equals(FlowNodes.DEVICE) && node.device() != null) return device(context, node.device());
        if (node.type().equals(FlowNodes.SUBFLOW)) {
            Flow inside = context.document().subflow(node.text(FlowNodes.FLOW, ""));
            if (inside != null) return inside.name();
        }
        return type(node.type());
    }

    static String subtitle(FlowNode node, FlowContext context) {
        boolean renamed = !node.text(FlowNode.TITLE, "").isEmpty();
        if (node.type().equals(FlowNodes.DEVICE)) {
            DeviceInfo info = context.device(node.device());
            if (info == null) return node.device() == null ? "" : deviceType(node.device().type());
            String where = where(info, context.devices());
            return !where.isEmpty() ? where : renamed && !info.name().isBlank() ? info.name() : block(info);
        }
        if (node.device() != null) return device(context, node.device());
        if (renamed) return type(node.type());
        return has("hint." + node.type()) ? str("hint." + node.type()) : "";
    }

    static String pin(FlowNode node, FlowPin pin, FlowContext context) {
        if (pin.kind() == FlowPin.Kind.COMMAND) return IoText.command(pin.name());
        if (pin.kind() != FlowPin.Kind.NODE) {
            DeviceInfo info = context.device(node.device());
            String label = info == null ? null : info.labels().get(pin.name());
            return label == null || label.isBlank() ? IoText.channel(pin.name()) : label;
        }
        String id = pin.id(), type = node.type();
        if (!pin.name().equals(id)) return pin.name();
        if (type.equals(FlowNodes.BY_OPTION) && id.startsWith("is_")) return option(node.text(FlowNodes.OPTIONS_OF, ""), id.substring(3));
        if (id.length() == 1 && id.charAt(0) >= 'a' && id.charAt(0) <= 'h') return id.toUpperCase(Locale.ROOT);
        if (has("pin." + type + "." + id)) return str("pin." + type + "." + id);
        if (id.startsWith("then_")) return type.equals(FlowNodes.IF) ? "" : id.substring(5);
        if (id.startsWith("if_")) return str(id.equals("if_1") ? "pin.if" : "pin.or_if");
        return has("pin." + id) ? str("pin." + id) : id;
    }

    static String channel(DeviceInfo info, String channel) {
        String label = info == null ? null : info.labels().get(channel);
        return label == null || label.isBlank() ? IoText.channel(channel) : label;
    }

    static String dataType(FlowType type) {
        return str("type." + type.id());
    }

    /** A word of an option channel. */
    static String option(String channel, String word) {
        String key = IoText.KEY + "option." + channel + "." + word;
        return I18n.exists(key) ? I18n.get(key) : word.replace('_', ' ');
    }

    /** A word of a setting of a node. */
    static String choice(String param, String word) {
        return has("choice." + param + "." + word) ? str("choice." + param + "." + word) : word;
    }

    static String param(FlowNode node, String param) {
        if (has("param." + node.type() + "." + param)) return str("param." + node.type() + "." + param);
        return has("param." + param) ? str("param." + param) : param;
    }

    // Values

    static String yes(boolean flag) {
        return I18n.get(IoText.KEY + (flag ? "yes" : "no"));
    }

    static String number(double number) {
        double size = Math.abs(number);
        // What moves all the time is read at a glance, so large numbers lose what does not matter.
        double shown = size >= 1000 ? Math.rint(number) : size >= 100 ? Math.rint(number * 10) / 10 : number;
        return new IoValue("", "", shown).format();
    }

    /** @param of where the value comes from, for its unit and the names of its options; may be null */
    static String value(Object value, @Nullable ChannelSpec of) {
        if (value instanceof Boolean flag) return yes(flag);
        if (value instanceof Double number) return number(number) + (of == null || of.unit().isEmpty() ? "" : " " + of.unit());
        String text = String.valueOf(value);
        if (text.isBlank()) return "\u2014";
        return of != null && !of.options().isEmpty() ? option(of.id(), text) : text;
    }

    static Component reason(@Nullable NoReading reason) {
        return reason == null ? tr("value.none") : Component.translatable(IoText.KEY + "no_reading." + reason.id());
    }

    static Component status(CommandResult.Status status, @Nullable CommandOwner.Kind owner, String name) {
        if (status == CommandResult.Status.OWNED && owner != null) return tr("status.owned", IoText.owner(owner.ordinal(), name));
        return tr("status." + status.name().toLowerCase(Locale.ROOT));
    }

    static String problem(FlowProblem problem, FlowNode node) {
        String detail = problem.detail();
        if (!detail.isEmpty()) {
            detail = switch (problem.code()) {
                case PIN_MISSING -> detail.startsWith(FlowPin.INPUT) ? IoText.channel(detail.substring(1)) : IoText.command(detail);
                case TWO_WRITES, LOCKED -> IoText.command(detail);
                case NOT_CONNECTED, WRONG_TYPE -> node == null ? detail : pin(node, FlowPin.in(detail, FlowType.NUMBER, null),
                        FlowContext.of(com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDocument.EMPTY, java.util.List.of()));
                default -> detail;
            };
        }
        return str("problem." + problem.code().name().toLowerCase(Locale.ROOT), detail);
    }

    static String variable(FlowVariable variable) {
        return variable == null ? str("variable.pick") : variable.name();
    }
}
