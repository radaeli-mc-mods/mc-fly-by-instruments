package com.radaeli.aeronauticsflybyinstruments.io.axis;

import com.mojang.serialization.JsonOps;
import com.radaeli.aeronauticsflybyinstruments.io.axis.AxisOutput.Axis;
import com.radaeli.aeronauticsflybyinstruments.io.axis.AxisOutput.Signal;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceRef;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceSample;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AxisOutputTest {
    private static AxisOutput line(Signal signal, boolean reversed, double min, double neutral, double max) {
        return new AxisOutput(Axis.ROLL, new DeviceRef(new UUID(1, 2), new BlockPos(1, 2, 3)), "position", signal, reversed, min, neutral, max);
    }

    @Test
    void aLevelGoesFromEndToEndThroughItsNeutral() {
        var centred = line(Signal.LEVEL, false, 0, 7, 15);
        assertEquals(7.0, centred.value(0, 0));
        assertEquals(15.0, centred.value(1, 0));
        assertEquals(0.0, centred.value(-1, 0));
        assertEquals(3.5, centred.value(-0.5, 0));
        assertEquals(15.0, centred.value(9, 0), "never past the end");
        assertEquals(7.0, centred.value(Double.NaN, 0), "no number is no movement");
        assertEquals(0.0, line(Signal.LEVEL, true, 0, 7, 15).value(1, 0));
    }

    @Test
    void twoOpposedLinesTakeTurns() {
        var right = line(Signal.HALF, false, 0, 0, 15);
        var left = line(Signal.HALF, true, 0, 0, 15);
        assertEquals(7.5, right.value(0.5, 0));
        assertEquals(0.0, left.value(0.5, 0));
        assertEquals(15.0, left.value(-1, 0));
    }

    @Test
    void aKeyIsDownForItsShareOfTheTime() {
        var key = line(Signal.PULSED, false, 0, 0, 0);
        for (double share : new double[]{0, 0.1, 0.5, 1}) {
            int down = 0;
            for (int tick = 0; tick < 200; tick++) if ((Boolean) key.value(share, tick)) down++;
            assertEquals(Math.round(share * 200), down);
        }
        assertFalse((Boolean) line(Signal.SWITCH, false, 0, 0, 0).value(0.5, 0));
        assertTrue((Boolean) line(Signal.SWITCH, false, 0, 0, 0).value(0.6, 0));
    }

    @Test
    void thePilotTakesAControlByUsingItOrMovingIt() {
        var watch = new PilotWatch();
        var lever = line(Signal.LEVEL, false, 0, 7, 15);
        var there = DeviceSample.of(Map.of("position", DeviceValue.of(7.0)));
        assertFalse(watch.took(lever, there), "nothing was sent yet");
        watch.sent(lever, 7.4);
        assertFalse(watch.took(lever, there), "a lever moves in steps");
        assertTrue(watch.took(lever, DeviceSample.of(Map.of("position", DeviceValue.of(12.0)))));
        assertTrue(watch.took(lever, DeviceSample.of(Map.of("in_use", DeviceValue.of(true)))));
        watch.forget();
        assertFalse(watch.took(lever, DeviceSample.of(Map.of("position", DeviceValue.of(12.0)))));
    }

    @Test
    void aLineIsSaved() {
        var line = line(Signal.PULSED, true, 0, 3, 15);
        var saved = AxisOutput.CODEC.encodeStart(JsonOps.INSTANCE, line).getOrThrow();
        assertEquals(line, AxisOutput.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }
}
