package com.radaeli.aeronauticsflybyinstruments.systems;

import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CC:Tweaked view of one System Probe: its reading and its settings. Events: {@code system_probe_reading} when the level
 * moves by 1% or the status changes, {@code system_probe_configuration} after a settings change.
 */
public final class SystemProbePeripheral implements IPeripheral, PeripheralEvents.Probe {
    public static final String TYPE = "system_probe";
    public static final String READING_EVENT = "system_probe_reading";
    public static final String CONFIGURATION_EVENT = "system_probe_configuration";

    private final SystemProbeBlockEntity probe;
    private final Set<IComputerAccess> computers = ConcurrentHashMap.newKeySet();

    public SystemProbePeripheral(SystemProbeBlockEntity probe) { this.probe = probe; }

    @Override public String getType() { return TYPE; }
    @Override public Object getTarget() { return probe; }
    @Override public boolean equals(IPeripheral other) {
        return other instanceof SystemProbePeripheral peripheral && peripheral.probe == probe;
    }
    @Override public void attach(IComputerAccess attached) { computers.add(attached); }
    @Override public void detach(IComputerAccess detached) { computers.remove(detached); }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getReading() { return describeReading(probe); }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getConfiguration() { return describeConfiguration(probe.config()); }

    @LuaFunction(mainThread = true)
    public boolean setLabel(String label) throws LuaException {
        String clean = SystemProbeConfig.sanitizeLabel(label);
        if (label != null && !label.isBlank() && clean.isEmpty()) throw new LuaException("Invalid label");
        return probe.applyConfig(probe.config().withLabel(clean));
    }

    @LuaFunction(mainThread = true)
    public boolean setMode(String mode) throws LuaException {
        for (SystemProbeConfig.Mode value : SystemProbeConfig.Mode.values()) {
            if (value.id().equalsIgnoreCase(mode)) return probe.applyConfig(probe.config().withMode(value));
        }
        throw new LuaException("Mode must be auto, fluid, energy or items");
    }

    /** Which item types the items mode counts: a list of up to 9 item ids, empty for every item. */
    @LuaFunction(mainThread = true)
    public boolean setItemFilter(Map<?, ?> items) throws LuaException {
        java.util.List<net.minecraft.resources.ResourceLocation> filter = new java.util.ArrayList<>();
        for (int index = 1; index <= items.size(); index++) {
            Object value = items.get((double) index);
            if (value == null) value = items.get(index);
            net.minecraft.resources.ResourceLocation id = value instanceof String text
                    ? net.minecraft.resources.ResourceLocation.tryParse(text) : null;
            if (id == null || !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id)) {
                throw new LuaException("Entry " + index + " is not an item id");
            }
            filter.add(id);
        }
        if (filter.size() > SystemProbeConfig.MAX_FILTER) {
            throw new LuaException("At most " + SystemProbeConfig.MAX_FILTER + " items");
        }
        return probe.applyConfig(probe.config().withFilter(filter));
    }

    @LuaFunction(mainThread = true)
    public boolean setThresholds(int caution, int warning) throws LuaException {
        SystemProbeConfig updated = probe.config().withThresholds(caution, warning);
        if (!updated.valid()) {
            throw new LuaException(probe.config().inverted()
                    ? "Thresholds must satisfy 0 <= caution < warning <= 100"
                    : "Thresholds must satisfy 0 <= warning < caution <= 100");
        }
        return probe.applyConfig(updated);
    }

    @LuaFunction(mainThread = true)
    public boolean setInverted(boolean inverted) {
        return probe.applyConfig(probe.config().withInverted(inverted));
    }

    @Override
    public void publishReading() { publish(READING_EVENT, describeReading(probe)); }

    @Override
    public void publishConfiguration() { publish(CONFIGURATION_EVENT, describeConfiguration(probe.config())); }

    private void publish(String event, Object snapshot) {
        for (IComputerAccess attached : computers) attached.queueEvent(event, attached.getAttachmentName(), snapshot);
    }

    public static Map<String, Object> describeReading(SystemProbeBlockEntity probe) {
        SystemProbeReading reading = probe.reading();
        Map<String, Object> result = new HashMap<>();
        result.put("label", probe.label());
        result.put("status", reading.status().id());
        result.put("kind", reading.kind().id());
        result.put("unit", reading.kind().unit());
        result.put("gameTime", reading.gameTime());
        if (reading.ok()) {
            result.put("amount", reading.displayAmount());
            result.put("capacity", reading.displayCapacity());
            result.put("ratio", reading.ratio());
            result.put("percent", reading.ratio() * 100.0);
        }
        result.put("severity", SystemAlerts.severityId(probe.severity()));
        result.put("redstone", probe.outputPower());
        return Map.copyOf(result);
    }

    public static Map<String, Object> describeConfiguration(SystemProbeConfig config) {
        return Map.of("label", config.label(), "mode", config.mode().id(), "caution", config.cautionPercent(),
                "warning", config.warningPercent(), "inverted", config.inverted(),
                "filter", config.filter().stream().map(net.minecraft.resources.ResourceLocation::toString).toList());
    }
}
