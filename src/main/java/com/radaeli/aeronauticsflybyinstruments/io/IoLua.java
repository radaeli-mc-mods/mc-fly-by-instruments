package com.radaeli.aeronauticsflybyinstruments.io;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The Lua tables of the I/O peripherals. */
final class IoLua {
    private IoLua() {
    }

    static Map<String, Object> channel(IoPortBlockEntity port, IoValue value) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("channel", value.channel());
        result.put("label", port.label(value.channel()));
        result.put("unit", value.unit());
        result.put("available", value.available());
        if (value.available()) result.put("value", value.value());
        return result;
    }

    static List<Map<String, Object>> channels(IoPortBlockEntity port) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (IoValue value : port.values()) result.add(channel(port, value));
        return result;
    }

    static Map<String, Object> output(IoPortBlockEntity port) {
        var output = port.output();
        return Map.of("enabled", output.enabled(), "value", port.outputPower(),
                "source", output.source().name().toLowerCase(java.util.Locale.ROOT),
                "manual", output.manual(), "safe", output.safe());
    }

    /** Null, which Lua sees as nil, when nobody has the output. */
    static Map<String, Object> owner(CommandOwner owner) {
        return owner == null ? null
                : Map.of("kind", owner.kind().name().toLowerCase(java.util.Locale.ROOT), "name", owner.name());
    }

    static String blockId(IoPortBlockEntity port) {
        BlockState host = port.hostState();
        return host == null || host.isAir() ? "" : BuiltInRegistries.BLOCK.getKey(host.getBlock()).toString();
    }
}
