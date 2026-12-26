package com.radaeli.aeronauticsflybyinstruments.avionics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The only player settings of the GPWS function: one global sensitivity, per-function inhibits and low altitude mode.
 * Envelopes are fixed, as on a certified GPWS (docs/avionics-computer-plan.md).
 *
 * <p>An inhibit has two independent sources: manual (computer screen or Lua) and cockpit toggle switches. A function
 * is inhibited while either holds it, so turning a switch off never arms what was silenced by hand.</p>
 *
 * <p>Low altitude mode is for flying low on purpose: while it is on, the functions of {@link #LOW_ALTITUDE_INHIBITS}
 * are inhibited. It has the same two sources as an inhibit.</p>
 */
public final class GpwsConfiguration {
    /** What low altitude mode switches off; PULL UP, TERRAIN and SINK RATE stay. */
    public static final Set<AlertChannel> LOW_ALTITUDE_INHIBITS =
            Set.of(AlertChannel.DONT_SINK, AlertChannel.TOO_LOW, AlertChannel.BANK_ANGLE);

    private boolean lowAltitude;
    private boolean switchLowAltitude;
    private GpwsSensitivity sensitivity = GpwsSensitivity.NORMAL;
    private final EnumSet<AlertChannel> inhibited = EnumSet.noneOf(AlertChannel.class);
    private final EnumSet<AlertChannel> switchInhibited = EnumSet.noneOf(AlertChannel.class);

    public GpwsSensitivity sensitivity() { return sensitivity; }
    public boolean inhibited(AlertChannel channel) {
        return inhibited.contains(channel) || switchInhibited.contains(channel)
                || lowAltitude() && LOW_ALTITUDE_INHIBITS.contains(channel);
    }

    public boolean lowAltitude() { return lowAltitude || switchLowAltitude; }

    /** Manual setting. Turning the mode off by hand also overrides a switch that is holding it. */
    public boolean setLowAltitude(boolean value) {
        boolean before = lowAltitude();
        lowAltitude = value;
        if (!value) switchLowAltitude = false;
        return before != lowAltitude();
    }

    /** Toggle switch setting; leaves the manual setting untouched. */
    public boolean setSwitchLowAltitude(boolean value) {
        boolean before = lowAltitude();
        switchLowAltitude = value;
        return before != lowAltitude();
    }

    public Set<AlertChannel> inhibitedChannels() {
        EnumSet<AlertChannel> effective = EnumSet.copyOf(inhibited);
        effective.addAll(switchInhibited);
        if (lowAltitude()) effective.addAll(LOW_ALTITUDE_INHIBITS);
        return Set.copyOf(effective);
    }

    public boolean setSensitivity(GpwsSensitivity updated) {
        if (updated == null || sensitivity == updated) return false;
        sensitivity = updated;
        return true;
    }

    /** GPWS INOP reports the system's own health and can never be inhibited. */
    public static boolean inhibitable(AlertChannel channel) {
        return channel != null && channel != AlertChannel.SENSOR_FAIL;
    }

    /** Manual setting. Arming by hand also overrides a switch that is holding the function. */
    public boolean setInhibited(AlertChannel channel, boolean value) {
        if (!inhibitable(channel)) return false;
        if (value) return inhibited.add(channel);
        return inhibited.remove(channel) | switchInhibited.remove(channel);
    }

    /** Toggle switch setting; leaves the manual inhibit untouched. */
    public boolean setSwitchInhibited(AlertChannel channel, boolean value) {
        if (!inhibitable(channel)) return false;
        return value ? switchInhibited.add(channel) : switchInhibited.remove(channel);
    }

    public GpwsRule rule(AlertChannel channel, FlightPhase phase) {
        return envelope(channel, phase);
    }

    public void save(CompoundTag tag) {
        tag.putString("Sensitivity", sensitivity.name());
        tag.put("Inhibited", names(inhibited));
        tag.put("SwitchInhibited", names(switchInhibited));
        tag.putBoolean("LowAltitude", lowAltitude);
        tag.putBoolean("SwitchLowAltitude", switchLowAltitude);
    }

    private static ListTag names(Set<AlertChannel> channels) {
        ListTag list = new ListTag();
        channels.forEach(channel -> list.add(StringTag.valueOf(channel.name())));
        return list;
    }

    /** Settings of the old GPWS Computer (profiles, modes, rule overrides) are dropped on purpose. */
    public static GpwsConfiguration load(CompoundTag tag) {
        GpwsConfiguration configuration = new GpwsConfiguration();
        parse(GpwsSensitivity.class, tag.getString("Sensitivity")).ifPresent(configuration::setSensitivity);
        ListTag list = tag.getList("Inhibited", Tag.TAG_STRING);
        for (int index = 0; index < list.size(); index++) {
            parse(AlertChannel.class, list.getString(index)).ifPresent(channel -> configuration.setInhibited(channel, true));
        }
        ListTag switches = tag.getList("SwitchInhibited", Tag.TAG_STRING);
        for (int index = 0; index < switches.size(); index++) {
            parse(AlertChannel.class, switches.getString(index))
                    .ifPresent(channel -> configuration.setSwitchInhibited(channel, true));
        }
        configuration.setLowAltitude(tag.getBoolean("LowAltitude"));
        configuration.setSwitchLowAltitude(tag.getBoolean("SwitchLowAltitude"));
        return configuration;
    }

    private static <E extends Enum<E>> Optional<E> parse(Class<E> type, String value) {
        try {
            return Optional.of(Enum.valueOf(type, value.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    /** Fixed envelope per function and internal flight phase, in blocks, blocks/s, seconds and degrees. */
    public static GpwsRule envelope(AlertChannel channel, FlightPhase phase) {
        double caution = 0;
        double warning = 0;
        double secondary = 0;
        switch (channel) {
            // Seconds until the aircraft reaches the contact at its current closing speed. Landing short of a
            // runway is not a hazard, so the approach envelope is much tighter.
            case TERRAIN -> caution = phase == FlightPhase.APPROACH ? 5 : 20;
            case PULL_UP -> {
                warning = phase == FlightPhase.APPROACH ? 3 : 10; // Seconds to a contact in the central forward cone.
                secondary = 2;    // Seconds to ground during descent.
            }
            case SINK_RATE -> { caution = 6; warning = 12; }
            case DONT_SINK -> warning = 4; // Blocks lost from a recent takeoff/climb peak.
            case TOO_LOW -> {
                caution = phase == FlightPhase.APPROACH ? 3 : 8;
                warning = phase == FlightPhase.APPROACH ? 1 : 3;
            }
            case BANK_ANGLE -> { caution = 30; warning = 45; }
            case SENSOR_FAIL -> { }
        }
        return new GpwsRule(caution, warning, secondary, 10, 2);
    }
}
