package com.radaeli.aeronauticsflybyinstruments.avionics;

import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CC:Tweaked gateway of the whole avionics network: every sensor's reading with its role, the GPWS
 * functions and the few player controls. Individual sensors keep their own peripherals for custom
 * flows built around a single sensor.
 */
public final class AvionicsComputerPeripheral implements IPeripheral, PeripheralEvents.Computer {
    public static final String TYPE = "avionics_computer";
    public static final String ALERT_EVENT = "avionics_alert_changed";
    public static final String SENSORS_EVENT = "avionics_sensors_changed";
    public static final String STATUS_EVENT = "avionics_status_changed";
    public static final String CONFIGURATION_EVENT = "avionics_configuration_changed";
    public static final String GPWS_STATE_EVENT = "gpws_state_changed";
    public static final String GPWS_ALERT_EVENT = "gpws_alert_changed";
    public static final String SYSTEM_ALERT_EVENT = "system_alert_changed";
    public static final String CALLOUT_EVENT = "callout_played";

    private final AvionicsComputerBlockEntity computer;
    private final Set<IComputerAccess> computers = ConcurrentHashMap.newKeySet();

    public AvionicsComputerPeripheral(AvionicsComputerBlockEntity computer) { this.computer = computer; }

    @Override public String getType() { return TYPE; }
    @Override public Object getTarget() { return computer; }
    @Override public boolean equals(IPeripheral other) {
        return other instanceof AvionicsComputerPeripheral peripheral && peripheral.computer == computer;
    }
    @Override public void attach(IComputerAccess attached) { computers.add(attached); }
    @Override public void detach(IComputerAccess detached) { computers.remove(detached); }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getStatus() { return computer.statusSnapshot(); }

    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getSensors() { return describeSensors(computer.sensors()); }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getAlerts() {
        return describeAlerts(computer.evaluation().alerts(), computer.evaluation().reasons());
    }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getConfiguration() { return configurationSnapshot(); }

    @LuaFunction(mainThread = true)
    public boolean test() { return computer.startTest(); }

    @LuaFunction(mainThread = true)
    public boolean setSensitivity(String value) {
        return parse(GpwsSensitivity.class, value).map(computer::setSensitivity).orElse(false);
    }

    @LuaFunction(mainThread = true)
    public boolean setInhibited(String function, boolean inhibited) {
        if (function != null && "all".equalsIgnoreCase(function)) {
            return computer.setAllInhibited(inhibited);
        }
        return parse(AlertChannel.class, function).map(channel -> computer.setInhibited(channel, inhibited))
                .orElse(false);
    }

    /** Low altitude mode: DON'T SINK, TOO LOW, BANK ANGLE and the altitude callouts stay quiet while it is on. */
    @LuaFunction(mainThread = true)
    public boolean setLowAltitude(boolean enabled) { return computer.setLowAltitude(enabled); }

    @LuaFunction(mainThread = true)
    public Object getInhibited(Optional<String> function) throws LuaException {
        if (function.isEmpty()) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (AlertChannel channel : AlertChannel.values()) {
                if (GpwsConfiguration.inhibitable(channel)) {
                    result.put(channel.id(), computer.configuration().inhibited(channel));
                }
            }
            return Map.copyOf(result);
        }
        String target = function.get();
        if ("all".equalsIgnoreCase(target)) {
            for (AlertChannel channel : AlertChannel.values()) {
                if (GpwsConfiguration.inhibitable(channel) && !computer.configuration().inhibited(channel)) {
                    return false;
                }
            }
            return true;
        }
        AlertChannel channel = parse(AlertChannel.class, target)
                .orElseThrow(() -> new LuaException("Unknown GPWS function: " + target));
        return computer.configuration().inhibited(channel);
    }

    /**
     * Aircraft systems: {@code state} ({@code none}, {@code normal}, {@code caution}, {@code warning}), the alert
     * groups with their state and severity, the active alerts by name, and every source with its reading.
     */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getSystems() { return describeSystems(computer); }

    /** Switches a systems alert group ({@code overstress}, {@code low_fluid}, {@code low_energy}, {@code low_items} or {@code all}). */
    @LuaFunction(mainThread = true)
    public boolean setSystemInhibited(String alert, boolean inhibited) throws LuaException {
        if (alert != null && "all".equalsIgnoreCase(alert)) {
            boolean changed = false;
            for (var channel : com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.values()) {
                changed |= computer.setSystemInhibited(channel, inhibited);
            }
            return changed;
        }
        var channel = com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.byId(alert)
                .orElseThrow(() -> new LuaException("Unknown systems alert: " + alert));
        return computer.setSystemInhibited(channel, inhibited);
    }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getSystemInhibited() {
        Map<String, Object> result = new LinkedHashMap<>();
        for (var channel : com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.values()) {
            result.put(channel.id(), computer.systemInhibited(channel));
        }
        return Map.copyOf(result);
    }

    /**
     * Queues one callout of the catalog ({@code pull_up}, {@code altitude_50}, {@code minimums}, ...) through the
     * network's speaking Aural Warning Module, with the lowest priority. False when there is no such module or the
     * queue is full.
     */
    @LuaFunction(mainThread = true)
    public boolean playCallout(String name) throws LuaException {
        var callout = com.radaeli.aeronauticsflybyinstruments.sound.Callout.byId(name)
                .orElseThrow(() -> new LuaException("Unknown callout: " + name));
        return computer.requestCallout(callout);
    }

    @Override
    public void publishCalloutPlayed(String callout) {
        for (IComputerAccess attached : computers) {
            attached.queueEvent(CALLOUT_EVENT, attached.getAttachmentName(), callout);
        }
    }

    @Override
    public void publishSystemAlertChanged(String alertId, String previousSeverity, String currentSeverity) {
        for (IComputerAccess attached : computers) {
            attached.queueEvent(SYSTEM_ALERT_EVENT, attached.getAttachmentName(), alertId, previousSeverity,
                    currentSeverity);
        }
    }

    public static Map<String, Object> describeSystems(AvionicsComputerBlockEntity computer) {
        var evaluation = computer.systemEvaluation();
        Map<String, Object> result = new HashMap<>();
        result.put("state", evaluation.level());
        Map<String, Object> groups = new HashMap<>();
        for (var channel : com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.values()) {
            var state = evaluation.channel(channel);
            groups.put(channel.id(), Map.of("state", state.state().id(),
                    "severity", com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts.severityId(state.severity())));
        }
        result.put("groups", Map.copyOf(groups));
        List<Map<String, Object>> alerts = new ArrayList<>();
        for (var alert : evaluation.alerts()) {
            alerts.add(Map.of("id", alert.id(), "label", alert.label(), "group", alert.channel().id(),
                    "severity", com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts.severityId(alert.severity())));
        }
        result.put("alerts", List.copyOf(alerts));
        List<Map<String, Object>> sources = new ArrayList<>();
        for (var source : computer.systemSources()) sources.add(describeSource(source));
        result.put("sources", List.copyOf(sources));
        return Map.copyOf(result);
    }

    public static Map<String, Object> describeSource(com.radaeli.aeronauticsflybyinstruments.systems.SystemSource source) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("type", source.type());
        if (!source.label().isEmpty()) entry.put("label", source.label());
        entry.put("x", source.x());
        entry.put("y", source.y());
        entry.put("z", source.z());
        entry.put("status", source.status());
        entry.put("kind", source.kind());
        entry.put("unit", source.unit());
        if (Double.isFinite(source.ratio())) entry.put("ratio", source.ratio());
        if (Double.isFinite(source.value())) entry.put("value", source.value());
        if (Double.isFinite(source.capacity())) entry.put("capacity", source.capacity());
        entry.put("severity", com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts.severityId(source.severity()));
        return Map.copyOf(entry);
    }

    @Override
    public void publishAlertsChanged(Map<AlertChannel, AlertReading> changed, Map<AlertChannel, String> reasons) {
        publish(ALERT_EVENT, describeAlerts(changed, reasons));
    }

    @Override
    public void publishSensorsChanged() {
        publish(SENSORS_EVENT, describeSensors(computer.sensors()));
    }

    @Override
    public void publishStatusChanged() {
        publish(STATUS_EVENT, computer.statusSnapshot());
    }

    @Override
    public void publishConfigurationChanged() {
        publish(CONFIGURATION_EVENT, configurationSnapshot());
    }

    @Override
    public void publishGpwsStateChanged(String previousState, String currentState) {
        for (IComputerAccess attached : computers) {
            attached.queueEvent(GPWS_STATE_EVENT, attached.getAttachmentName(), previousState, currentState);
        }
    }

    @Override
    public void publishGpwsAlertChanged(String functionId, String previousSeverity, String currentSeverity) {
        for (IComputerAccess attached : computers) {
            attached.queueEvent(GPWS_ALERT_EVENT, attached.getAttachmentName(),
                    functionId, previousSeverity, currentSeverity);
        }
    }

    public Map<String, Object> configurationSnapshot() {
        List<String> inhibited = computer.configuration().inhibitedChannels().stream()
                .map(AlertChannel::id).sorted().toList();
        List<String> systems = computer.systemInhibitedChannels().stream()
                .map(com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel::id).sorted().toList();
        return Map.of("sensitivity", lower(computer.configuration().sensitivity()), "inhibited", inhibited,
                "systemInhibited", systems, "lowAltitude", computer.configuration().lowAltitude());
    }

    private void publish(String event, Object snapshot) {
        for (IComputerAccess attached : computers) {
            attached.queueEvent(event, attached.getAttachmentName(), snapshot);
        }
    }

    public static Map<String, Object> describeAlerts(Map<AlertChannel, AlertReading> alerts,
                                                     Map<AlertChannel, String> reasons) {
        Map<String, Object> result = new HashMap<>();
        alerts.forEach((channel, reading) -> result.put(channel.id(), describe(reading, reasons.get(channel))));
        return Map.copyOf(result);
    }

    public static Map<String, Object> describe(AlertReading reading, String reason) {
        Map<String, Object> result = new HashMap<>();
        result.put("state", lower(reading.state()));
        result.put("severity", lower(reading.severity()));
        result.put("gameTime", reading.gameTime());
        if (reason != null) result.put("reason", reason);
        return Map.copyOf(result);
    }

    public static List<Map<String, Object>> describeSensors(List<AvionicsSensor> sensors) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (AvionicsSensor sensor : sensors) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("type", sensor.type());
            entry.put("role", sensor.role());
            entry.put("x", sensor.x());
            entry.put("y", sensor.y());
            entry.put("z", sensor.z());
            entry.put("status", sensor.status());
            entry.put("unit", sensor.unit());
            sensor.value().ifPresent(value -> entry.put("value", value));
            if (!sensor.issue().isEmpty()) entry.put("issue", sensor.issue());
            result.add(Map.copyOf(entry));
        }
        return List.copyOf(result);
    }

    public static boolean alertStateChanged(AlertReading previous, AlertReading updated) {
        return AlertReading.stateChanged(previous, updated);
    }

    private static <E extends Enum<E>> java.util.Optional<E> parse(Class<E> type, String value) {
        if (value == null) return java.util.Optional.empty();
        try {
            return java.util.Optional.of(Enum.valueOf(type, value.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return java.util.Optional.empty();
        }
    }

    private static String lower(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
}
