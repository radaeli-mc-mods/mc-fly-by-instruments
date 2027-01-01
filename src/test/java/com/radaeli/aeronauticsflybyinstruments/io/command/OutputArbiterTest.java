package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.radaeli.aeronauticsflybyinstruments.io.IoOutput;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OutputArbiterTest {
    private static final CommandOwner PC = CommandOwner.computer(1), OTHER_PC = CommandOwner.computer(2);
    private static final CommandOwner FLOW = new CommandOwner(CommandOwner.Kind.FLOW, UUID.randomUUID(), "Fuel");
    private static final CommandOwner OTHER_FLOW = new CommandOwner(CommandOwner.Kind.FLOW, UUID.randomUUID(), "Other");
    private static final CommandOwner PILOT = new CommandOwner(CommandOwner.Kind.AUTOPILOT, UUID.randomUUID(), "AP");
    private static final CommandOwner OTHER_PILOT = new CommandOwner(CommandOwner.Kind.AUTOPILOT, UUID.randomUUID(), "AP");

    private static boolean takes(CommandOwner who, CommandOwner holder) {
        var arbiter = new OutputArbiter();
        assertTrue(arbiter.claim(holder, 1.0, 0));
        return arbiter.claim(who, 2.0, 1);
    }

    /** The table of docs/io-flow-plan.md §3.4. */
    @Test
    void whoTakesAnOutputFromWhom() {
        assertTrue(takes(OTHER_PC, PC), "between computers the last one wins");
        assertFalse(takes(PC, FLOW));
        assertFalse(takes(PC, PILOT));
        assertFalse(takes(PC, CommandOwner.SCREEN));
        assertFalse(takes(FLOW, PC));
        assertFalse(takes(FLOW, OTHER_FLOW));
        assertFalse(takes(FLOW, PILOT));
        assertFalse(takes(FLOW, CommandOwner.SCREEN));
        assertTrue(takes(PILOT, PC));
        assertTrue(takes(PILOT, FLOW));
        assertFalse(takes(PILOT, OTHER_PILOT));
        assertFalse(takes(PILOT, CommandOwner.SCREEN));
        for (var holder : List.of(PC, FLOW, PILOT)) {
            assertTrue(takes(CommandOwner.SCREEN, holder));
            assertTrue(takes(holder, holder));
        }
    }

    @Test
    void aFlowLosesTheOutputWhenItStopsRenewing() {
        var arbiter = new OutputArbiter();
        arbiter.claim(FLOW, 1.0, 100);
        arbiter.claim(FLOW, 1.0, 105);
        assertFalse(arbiter.expire(114));
        assertTrue(arbiter.expire(115), "ten ticks after the last renewal");
        assertNull(arbiter.owner());
        assertFalse(arbiter.expire(116), "only once");
        arbiter.claim(PC, 1.0, 116);
        assertFalse(arbiter.expire(100_000), "a computer holds it until it disconnects");
    }

    @Test
    void whoWaitsTakesOverWithoutPassingThroughTheSafeValue() {
        var arbiter = new OutputArbiter();
        arbiter.claim(PILOT, 9.0, 10);
        assertFalse(arbiter.claim(FLOW, 4.0, 11));
        assertTrue(arbiter.release(PILOT));
        var next = arbiter.next(12);
        assertEquals(FLOW, next.owner());
        assertEquals(4.0, next.value());

        arbiter.claim(PILOT, 9.0, 20);
        arbiter.claim(FLOW, 4.0, 21);
        arbiter.release(PILOT);
        assertNull(arbiter.next(40), "a flow that stopped asking is not put back");
    }

    @Test
    void valuesAreTurnedIntoWhatTheCommandTakes() {
        var signal = new CommandSpec(CommandKind.HOLD, ChannelSpec.number("redstone", "", ValueRange.REDSTONE));
        var angle = new CommandSpec(CommandKind.HOLD, ChannelSpec.number("angle", "°", new ValueRange(-90, 90)));
        var flag = new CommandSpec(CommandKind.HOLD, ChannelSpec.flag("open"));
        var mode = new CommandSpec(CommandKind.SETTING, ChannelSpec.option("mode", List.of("a", "b")));
        assertEquals(new CommandValues.Converted(15.0, false), CommandValues.convert(signal, true, true));
        assertEquals(new CommandValues.Converted(1.0, false), CommandValues.convert(angle, true, false));
        assertEquals(new CommandValues.Converted(7.0, false), CommandValues.convert(signal, 7.4, true));
        assertEquals(new CommandValues.Converted(15.0, true), CommandValues.convert(signal, 99.0, true));
        assertEquals(new CommandValues.Converted(-90.0, true), CommandValues.convert(angle, -120.0, false));
        assertEquals(new CommandValues.Converted(true, false), CommandValues.convert(flag, 2.0, false));
        assertNull(CommandValues.convert(mode, "c", false));
        assertNull(CommandValues.convert(signal, "text", true));
        assertNull(CommandValues.convert(signal, Double.NaN, true));
        assertEquals(6.0, CommandValues.neutral(signal, 6));
        assertEquals(0.0, CommandValues.neutral(angle, 6));
    }

    @Test
    void anAverageLevelAlternatesTheTwoStepsAroundIt() {
        var output = new IoOutput();
        output.setEnabled(true);
        double total = 0;
        for (int tick = 0; tick < 100; tick++) {
            assertTrue(output.claimAverage(7.25));
            output.tick();
            assertTrue(output.value() == 7 || output.value() == 8, "" + output.value());
            total += output.value();
        }
        assertEquals(7.25, total / 100, 0.05);
        output.claimAverage(99);
        output.tick();
        assertEquals(15, output.value());
        output.claim(3);
        output.tick();
        assertEquals(3, output.value(), "a plain level stays put");
    }
}
