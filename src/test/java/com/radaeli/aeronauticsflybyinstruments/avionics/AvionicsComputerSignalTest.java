package com.radaeli.aeronauticsflybyinstruments.avionics;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AvionicsComputerSignalTest {
    @Test
    void gpwsPublishesEveryAlertAndTheAggregateChannel() {
        var gpws = new AvionicsComputerBlockEntity(BlockPos.ZERO,
                ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        var signals = gpws.avionicsSignals();
        assertEquals(AlertChannel.values().length + 1,
                signals.stream().filter(signal -> signal.name().startsWith("gpws.")).count());
        assertTrue(signals.stream().anyMatch(signal -> signal.name().equals("gpws.any")));
        for (AlertChannel channel : AlertChannel.values())
            assertTrue(signals.stream().anyMatch(signal -> signal.name().equals("gpws." + channel.id())));
        var aggregate = signals.stream().filter(signal -> signal.name().equals("gpws.any")).findFirst().orElseThrow();
        assertEquals(ReadingStatus.UNAVAILABLE, aggregate.reading().status());
    }

    @Test
    void systemsAlertsArePublishedBesideTheGpwsAndUnavailableWithoutSources() {
        var computer = new AvionicsComputerBlockEntity(BlockPos.ZERO,
                ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        var signals = computer.avionicsSignals();
        for (var channel : com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.values()) {
            var signal = signals.stream().filter(s -> s.name().equals(channel.channel())).findFirst().orElseThrow();
            assertEquals(ReadingStatus.UNAVAILABLE, signal.reading().status());
        }
        var any = signals.stream().filter(s -> s.name().equals("system.any")).findFirst().orElseThrow();
        assertEquals(ReadingStatus.UNAVAILABLE, any.reading().status());
        assertTrue(signals.stream().noneMatch(s -> s.name().startsWith("system.probe:")));
    }

    @Test
    void lowAltitudeModeIsPublishedAsAnIndicationOutsideTheGpwsChannels() {
        var computer = new AvionicsComputerBlockEntity(BlockPos.ZERO,
                ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        assertEquals(0, lowAltitude(computer));
        assertTrue(computer.setLowAltitude(true));
        assertEquals(2, lowAltitude(computer));
    }

    private static Object lowAltitude(AvionicsComputerBlockEntity computer) {
        return computer.avionicsSignals().stream().filter(s -> s.name().equals("mode.low_altitude")).findFirst()
                .orElseThrow().reading().value().orElseThrow();
    }
}
