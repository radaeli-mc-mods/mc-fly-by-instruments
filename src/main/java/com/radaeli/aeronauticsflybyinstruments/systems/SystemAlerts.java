package com.radaeli.aeronauticsflybyinstruments.systems;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Systems alerts of the Avionics Computer, apart from the GPWS: Overstress from the Stressometers, and one alert per
 * System Probe label (grouped into Low Fluid and Low Energy). Pure: the computer gathers the sources, this decides.
 */
public final class SystemAlerts {
    private SystemAlerts() {}

    public enum State {
        INACTIVE, ACTIVE,
        /** No source of this kind on the network. */
        UNAVAILABLE,
        /** The player switched the alert off on the Avionics Computer. */
        INHIBITED;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** One channel: its state and severity (0, 2 or 3). */
    public record ChannelState(State state, int severity) {
        public static final ChannelState NO_SOURCE = new ChannelState(State.UNAVAILABLE, 0);

        public boolean usable() { return state != State.UNAVAILABLE; }
    }

    /**
     * An active alert as the pilot reads it.
     *
     * @param id      {@code overstress} or {@code probe:<label>}
     * @param label   the probe label; empty for Overstress
     * @param channel the group it belongs to
     */
    public record Alert(String id, String label, SystemAlertChannel channel, int severity) {}

    /**
     * @param channels one state per {@link SystemAlertChannel}
     * @param labels   severity of every probe label on the network (0 when quiet), for lamps and the gauge
     * @param alerts   the active ones, warnings first, then by name
     */
    public record Evaluation(Map<SystemAlertChannel, ChannelState> channels, Map<String, Integer> labels,
                             List<Alert> alerts) {
        public static final Evaluation EMPTY = evaluate(List.of(), Set.of());

        public Evaluation {
            channels = Map.copyOf(channels);
            labels = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(labels));
            alerts = List.copyOf(alerts);
        }

        public int maximum() {
            return channels.values().stream().mapToInt(ChannelState::severity).max().orElse(0);
        }

        public boolean anyUsable() {
            return channels.values().stream().anyMatch(ChannelState::usable);
        }

        /** {@code none} without any source, else {@code normal}, {@code caution} or {@code warning}. */
        public String level() {
            if (!anyUsable()) return "none";
            return switch (maximum()) {
                case 3 -> "warning";
                case 2 -> "caution";
                default -> "normal";
            };
        }

        public ChannelState channel(SystemAlertChannel channel) {
            return channels.getOrDefault(channel, ChannelState.NO_SOURCE);
        }
    }

    public static Evaluation evaluate(List<SystemSource> sources, Set<SystemAlertChannel> inhibited) {
        EnumMap<SystemAlertChannel, Integer> worst = new EnumMap<>(SystemAlertChannel.class);
        Map<String, Integer> labels = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, SystemAlertChannel> labelChannels = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (SystemSource source : sources) {
            if (source.probe() && !source.label().isBlank()) labels.putIfAbsent(source.label(), 0);
            SystemAlertChannel channel = source.channel();
            if (channel == null || !source.ok()) continue;
            int severity = inhibited.contains(channel) ? 0 : source.severity();
            worst.merge(channel, severity, Math::max);
            if (source.probe() && !source.label().isBlank()) {
                labels.merge(source.label(), severity, Math::max);
                labelChannels.putIfAbsent(source.label(), channel);
            }
        }
        EnumMap<SystemAlertChannel, ChannelState> channels = new EnumMap<>(SystemAlertChannel.class);
        for (SystemAlertChannel channel : SystemAlertChannel.values()) {
            Integer severity = worst.get(channel);
            if (severity == null) channels.put(channel, ChannelState.NO_SOURCE);
            else if (inhibited.contains(channel)) channels.put(channel, new ChannelState(State.INHIBITED, 0));
            else channels.put(channel, new ChannelState(severity > 0 ? State.ACTIVE : State.INACTIVE, severity));
        }
        List<Alert> alerts = new ArrayList<>();
        ChannelState overstress = channels.get(SystemAlertChannel.OVERSTRESS);
        if (overstress.state() == State.ACTIVE) {
            alerts.add(new Alert(SystemAlertChannel.OVERSTRESS.id(), "", SystemAlertChannel.OVERSTRESS,
                    overstress.severity()));
        }
        labels.forEach((label, severity) -> {
            if (severity > 0) alerts.add(new Alert("probe:" + label, label, labelChannels.get(label), severity));
        });
        alerts.sort(Comparator.comparingInt(Alert::severity).reversed()
                .thenComparing(alert -> alert.channel() != SystemAlertChannel.OVERSTRESS)
                .thenComparing(Alert::label, String.CASE_INSENSITIVE_ORDER));
        return new Evaluation(channels, labels, alerts);
    }

    /** Severity name as the API and the screens give it: {@code none}, {@code caution} or {@code warning}. */
    public static String severityId(int severity) {
        return severity >= 3 ? "warning" : severity >= 2 ? "caution" : "none";
    }
}
