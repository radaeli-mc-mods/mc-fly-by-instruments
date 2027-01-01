package com.radaeli.aeronauticsflybyinstruments.io.axis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceRef;

/**
 * One line of the map of controls: an axis, the command of a device that moves it, and how the one becomes the other.
 * An axis is a number from -1 to 1. Pure.
 *
 * @param reversed turns the axis around
 * @param min      what the command gets at the end of the axis that is least
 * @param neutral  what it gets with the axis at rest
 * @param max      what it gets at the other end
 */
public record AxisOutput(Axis axis, DeviceRef device, String command, Signal signal, boolean reversed,
                         double min, double neutral, double max) {
    public enum Axis { PITCH, ROLL, YAW, THROTTLE, LIFT, STRAFE }

    public enum Signal {
        /** From {@code min} through {@code neutral} to {@code max}: a throttle, a wheel, an analog transmission. */
        LEVEL,
        /** Only the positive half of the axis, the other half belongs to another line: one of two opposed blocks. */
        HALF,
        /** On for a share of the time as large as the positive half: one of two keys. */
        PULSED,
        /** On past the middle of the positive half: a lock, a landing gear. */
        SWITCH
    }

    /** Ticks of one on and off of a pulsed line: a tenth of the axis is two ticks. */
    static final int PULSE_PERIOD = 20;

    public static final Codec<AxisOutput> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.xmap(Axis::valueOf, Axis::name).fieldOf("axis").forGetter(AxisOutput::axis),
            DeviceRef.CODEC.fieldOf("device").forGetter(AxisOutput::device),
            Codec.STRING.fieldOf("command").forGetter(AxisOutput::command),
            Codec.STRING.xmap(Signal::valueOf, Signal::name).fieldOf("signal").forGetter(AxisOutput::signal),
            Codec.BOOL.optionalFieldOf("reversed", false).forGetter(AxisOutput::reversed),
            Codec.DOUBLE.fieldOf("min").forGetter(AxisOutput::min),
            Codec.DOUBLE.fieldOf("neutral").forGetter(AxisOutput::neutral),
            Codec.DOUBLE.fieldOf("max").forGetter(AxisOutput::max)).apply(i, AxisOutput::new));

    /** What to send for the axis at {@code position}, in the tick {@code now}: a number, or on and off. */
    public Object value(double position, long now) {
        double wanted = Double.isFinite(position) ? Math.clamp(reversed ? -position : position, -1, 1) : 0;
        double half = Math.max(0, wanted);
        return switch (signal) {
            case LEVEL -> wanted < 0 ? neutral + (neutral - min) * wanted : neutral + (max - neutral) * wanted;
            case HALF -> neutral + (max - neutral) * half;
            case PULSED -> Math.floorMod(now, (long) PULSE_PERIOD) < Math.round(half * PULSE_PERIOD);
            case SWITCH -> wanted > 0.5;
        };
    }
}
