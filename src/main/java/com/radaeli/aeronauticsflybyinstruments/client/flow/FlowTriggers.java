package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowEditing;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.*;

/** Triggers that come ready for what a device measures: the named ones of the catalog §5.2, and those every reading has. */
final class FlowTriggers {
    /** @param name ends the key of its text */
    record Ready(String name, FlowNode node) {
    }

    private static final List<Ready> SCANNER = List.of(
            new Ready("obstacle", crossed("nearest", "below", 32, 2)),
            new Ready("clear", lost("nearest")));
    private static final List<Ready> GAUGE = List.of(
            new Ready("rpm_above", crossed("rpm_abs", "above", 64, 1)),
            new Ready("rpm_below", crossed("rpm_abs", "below", 64, 1)),
            new Ready("stopped", crossed("rpm_abs", "below", 1, 0)),
            new Ready("reversed", crossed("rpm", "below", 0, 0)));

    private static final Map<String, List<Ready>> NAMED = Map.ofEntries(
            Map.entry("radar_altimeter", List.of(
                    new Ready("agl_below", crossed("altitude", "below", 10, 1)),
                    new Ready("agl_above", crossed("altitude", "above", 30, 1)),
                    new Ready("ground_lost", lost("altitude")))),
            Map.entry("terrain_scanner", SCANNER),
            Map.entry("terrain_scanner_advanced", SCANNER),
            Map.entry("attitude_reference_unit", List.of(
                    new Ready("bank", range("roll", "outside", -30, 30, 2)),
                    new Ready("nose_above", crossed("pitch", "above", 15, 1)),
                    new Ready("nose_below", crossed("pitch", "below", -15, 1)),
                    new Ready("climbing", crossed("vertical_speed", "above", 5, 1)),
                    new Ready("descending", crossed("vertical_speed", "below", -5, 1)),
                    new Ready("altitude", crossed("altitude", "above", 100, 2)),
                    new Ready("heading", range("heading", "inside", 80, 100, 2)),
                    new Ready("reference_lost", lost("pitch")))),
            Map.entry("system_probe", List.of(
                    new Ready("level_below", crossed("percent", "below", 20, 2)),
                    new Ready("level_above", crossed("percent", "above", 80, 2)),
                    new Ready("emptied", crossed("percent", "below", 0.5, 0.5)),
                    new Ready("filled", crossed("percent", "above", 99.5, 0.5)),
                    new Ready("severity", changed("severity")))),
            Map.entry("velocity_sensor", List.of(
                    new Ready("speed_above", crossed("speed", "above", 10, 0.5)),
                    new Ready("speed_below", crossed("speed", "below", 10, 0.5)),
                    new Ready("stopped", range("speed", "inside", -0.1, 0.1, 0.1)),
                    new Ready("reversed", crossed("speed", "below", 0, 0.1)))),
            Map.entry("create_speedometer", GAUGE),
            Map.entry("create_stressometer", List.of(
                    new Ready("overstressed", switched("overstressed", "on")),
                    new Ready("stress_above", crossed("stress_percent", "above", 90, 2)),
                    new Ready("relieved", switched("overstressed", "off")))),
            Map.entry("avionics_computer", List.of(
                    new Ready("phase", changed("flight_phase")),
                    new Ready("pull_up", switched("gpws_pull_up", "on")),
                    new Ready("gpws", switched("gpws_active", "on")),
                    new Ready("system_alert", switched("system_active", "on")))),
            Map.entry("fms", List.of(
                    new Ready("waypoint_near", crossed("distance", "below", 50, 2)),
                    new Ready("waypoint_changed", changed("waypoint")),
                    new Ready("arrived", crossed("distance", "below", 8, 4)))),
            Map.entry("flight_deck_switch", List.of(
                    new Ready("on", switched("switch_on", "on")),
                    new Ready("off", switched("switch_on", "off")))),
            Map.entry("flight_deck_button", List.of(new Ready("pressed", switched("pressed", "on")))),
            Map.entry("flight_deck_dial", List.of(new Ready("turned", changed("dial_position")))));

    private FlowTriggers() {
    }

    private static FlowNode watching(String type, String channel) {
        return new FlowNode(0, type, 0, 0).with(CHANNEL, channel);
    }

    private static FlowNode crossed(String channel, String when, double limit, double margin) {
        return watching(CROSSED, channel).with("when", when).with("limit", limit).with("margin", margin);
    }

    private static FlowNode range(String channel, String when, double min, double max, double margin) {
        return watching(RANGE, channel).with("when", when).with("min", min).with("max", max).with("margin", margin);
    }

    private static FlowNode switched(String channel, String when) {
        return watching(SWITCHED, channel).with("when", when);
    }

    private static FlowNode changed(String channel) {
        return watching(CHANGED, channel);
    }

    private static FlowNode lost(String channel) {
        return watching(READING_LOST, channel);
    }

    /** The named ones of a device, for the channels it has now. */
    static List<Ready> named(DeviceInfo info) {
        return NAMED.getOrDefault(info.type(), List.of()).stream().filter(ready -> info.read(ready.node().text(CHANNEL, "")) != null)
                .map(ready -> new Ready(info.type() + "." + ready.name(), ready.node().withDevice(info.asDevice()))).toList();
    }

    /**
     * What can be waited for in a reading. The limits start at the value it has now.
     *
     * @param now the value of the moment, or null
     */
    static List<Ready> of(ChannelSpec spec, @Nullable Object now) {
        List<Ready> result = new ArrayList<>();
        double value = now instanceof Double number ? Math.abs(number) >= 10 ? Math.rint(number) : Math.rint(number * 10) / 10 : 10;
        double margin = spec.range() != null && spec.range().max() - spec.range().min() <= 20 ? 0 : 1;
        switch (spec.type()) {
            case NUMBER -> {
                result.add(new Ready("below", crossed(spec.id(), "below", value, margin)));
                result.add(new Ready("above", crossed(spec.id(), "above", value, margin)));
                result.add(new Ready("inside", range(spec.id(), "inside", value, value + 10, margin)));
            }
            case BOOL -> {
                result.add(new Ready("on", switched(spec.id(), "on")));
                result.add(new Ready("off", switched(spec.id(), "off")));
            }
            case OPTION -> result.add(new Ready("became", FlowEditing.optionsOf(watching(BECAME, spec.id()), spec)));
            default -> {
            }
        }
        if (spec.type() != ValueType.BOOL) result.add(new Ready("changed", changed(spec.id())));
        result.add(new Ready("lost", lost(spec.id())));
        return result;
    }
}
