package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The channels of a sensor with their values, listed once so that the description and the reading cannot differ. */
final class DevicePins {
    private final List<ChannelSpec> specs = new ArrayList<>();
    private final Map<String, DeviceValue> values = new LinkedHashMap<>();

    void number(String id, String unit, @Nullable ValueRange range, double value) {
        number(id, unit, range, DeviceValue.of(value));
    }

    void number(String id, String unit, @Nullable ValueRange range, DeviceValue value) {
        add(ChannelSpec.number(id, unit, range), value);
    }

    void flag(String id, boolean value) {
        flag(id, DeviceValue.of(value));
    }

    void flag(String id, DeviceValue value) {
        add(ChannelSpec.flag(id), value);
    }

    void option(String id, List<String> options, String value) {
        option(id, options, DeviceValue.of(value));
    }

    void option(String id, List<String> options, DeviceValue value) {
        add(ChannelSpec.option(id, options), value);
    }

    void text(String id, String value) {
        add(ChannelSpec.text(id), DeviceValue.of(value));
    }

    /** The channels every sensor has. {@code age} is null before the first measurement. */
    void common(boolean valid, List<String> statuses, String status, boolean operating, @Nullable Long age) {
        flag("valid", valid);
        option("status", statuses, status);
        flag("operating", operating);
        number("age", "ticks", null, age == null ? DeviceValue.none(NoReading.UNAVAILABLE) : DeviceValue.of((double) age));
    }

    private void add(ChannelSpec spec, DeviceValue value) {
        if (values.put(spec.id(), value) != null) throw new IllegalStateException("Channel listed twice: " + spec.id());
        specs.add(spec);
    }

    List<ChannelSpec> specs() {
        return List.copyOf(specs);
    }

    Map<String, DeviceValue> values() {
        return values;
    }
}
