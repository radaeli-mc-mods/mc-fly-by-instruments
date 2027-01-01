package com.radaeli.aeronauticsflybyinstruments.io;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemReadings;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IoLogicTest {
    @Test
    void theOutputStaysOffUntilEnabled() {
        IoOutput output = new IoOutput();
        output.setManual(12);
        assertEquals(0, output.value());
        assertFalse(output.claim(5), "a program cannot take an output that is off");
        assertFalse(output.pulse(15, 4));
        output.setEnabled(true);
        assertEquals(12, output.value());
        output.setManual(99);
        assertEquals(IoOutput.MAX, output.value());
    }

    @Test
    void aProgramOverridesTheScreenAndFallsToTheSafeValueWhenItsComputerLeaves() {
        IoOutput output = new IoOutput();
        output.setEnabled(true);
        output.setManual(3);
        output.setSafe(7);
        assertTrue(output.claim(11));
        assertEquals(11, output.value());
        output.release();
        assertEquals(3, output.value());
        output.claim(11);
        output.detach();
        assertEquals(7, output.value());
        assertEquals(IoOutput.Source.SAFE, output.source());
    }

    @Test
    void aPulseEndsByItself() {
        IoOutput output = new IoOutput();
        output.setEnabled(true);
        output.setManual(2);
        assertTrue(output.pulse(15, 2));
        assertEquals(15, output.value());
        output.tick();
        assertEquals(15, output.value());
        output.tick();
        assertEquals(2, output.value());
    }

    @Test
    void aReloadedProgramOutputComesBackSafe() {
        IoOutput output = new IoOutput();
        output.restore(true, 4, 9, IoOutput.Source.PROGRAM);
        assertEquals(9, output.value());
    }

    @Test
    void labelsAreCleanedAndComparedWithoutCase() {
        assertEquals("Helm", IoLabels.clean("  §Helm\u0007 "));
        assertEquals(IoLabels.MAX_LENGTH, IoLabels.clean("x".repeat(80)).length());
        assertEquals("", IoLabels.clean(null));
        assertEquals(IoLabels.key("HELM"), IoLabels.key("helm "));
    }

    @Test
    void theDirectoryRefusesToGuessBetweenTwoPortsWithOneLabel() {
        IoDirectory<String> directory = new IoDirectory<>();
        directory.add("left", Map.of("angle", "Helm", "rpm", "Shaft"));
        assertEquals(IoDirectory.Status.OK, directory.find("helm").status());
        assertEquals("left", directory.find("HELM").target().port());
        directory.add("right", Map.of("output", "helm"));
        assertEquals(IoDirectory.Status.AMBIGUOUS, directory.find("Helm").status());
        assertEquals(IoDirectory.Status.UNKNOWN, directory.find("flaps").status());
        assertEquals(1, directory.duplicates().size());
    }

    @Test
    void mountEntriesAreReadAndRefused() {
        assertEquals(new IoMounts.Mount(3, null), IoMounts.Mount.parse("3"));
        assertEquals(new IoMounts.Mount(4, Direction.DOWN), IoMounts.Mount.parse("4d"));
        assertEquals(new IoMounts.Mount(2, Direction.WEST), IoMounts.Mount.parse("2w"));
        assertNull(IoMounts.Mount.parse("x"));
        assertNull(IoMounts.Mount.parse("1q"));
        assertNull(IoMounts.Mount.parse(""));
    }

    @Test
    void channelsWithAScaleFillABar() {
        assertEquals(1.0, IoRanges.scale("redstone_in", 15, Map.of()).ratio(), 1e-9);
        assertEquals(0.5, IoRanges.scale("angle", 0, Map.of("angle_limit", 45.0)).ratio(), 1e-9);
        assertEquals(0.25, IoRanges.scale("angle", -270, Map.of()).ratio(), 1e-9);
        assertEquals(0.5, IoRanges.scale("rpm", -128, Map.of()).ratio(), 1e-9);
        assertEquals(0.5, IoRanges.scale("level", 15, Map.of("level_min", 10.0, "level_max", 20.0)).ratio(), 1e-9);
        assertEquals(0.5, IoRanges.scale("tilt_x", 0, Map.of("tilt_max", 45.0)).ratio(), 1e-9);
        assertEquals(1.0, IoRanges.scale("tilt_y", 45, Map.of("tilt_max", 45.0)).ratio(), 1e-9);
        assertEquals(0.0, IoRanges.scale("tilt", 0, Map.of("tilt_max", 45.0)).ratio(), 1e-9);
        assertNull(IoRanges.scale("altitude", 100, Map.of()));
        assertNull(IoRanges.scale("speed", 3, Map.of()), "no full scale reported");
    }

    @Test
    void aGaugeAndTheEicasFollowAPortByItsLabel() {
        SystemSource helm = SystemSource.io("Helm", 1, 0, 0, 30, 0.75, 45, "°");
        String key = GaugeModuleLogic.key(helm);
        assertEquals("io:Helm", key);
        assertTrue(GaugeModuleLogic.validKey(key));
        assertFalse(GaugeModuleLogic.validKey("io:"));
        assertTrue(GaugeModuleLogic.sameKey(key, "io:helm"));
        assertEquals("Helm", GaugeModuleLogic.options(List.of(helm)).getFirst().label());

        EicasReading reading = SystemReadings.resolve("io:HELM", List.of(helm));
        assertEquals("ok", reading.status());
        assertEquals(SystemSource.IO, reading.kind());
        assertEquals(30, reading.value(), 1e-9);
        assertEquals(0.75f, reading.ratio(), 1e-6f);
        assertEquals("°", reading.unit());

        SystemSource twin = SystemSource.io("helm", 2, 0, 0, 1, Double.NaN, Double.NaN, "");
        assertEquals("no_data", SystemReadings.resolve(key, List.of(helm, twin)).status());
        assertEquals("no_source", SystemReadings.resolve("io:flaps", List.of(helm)).status());
    }
}
