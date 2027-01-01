package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;
import com.radaeli.aeronauticsflybyinstruments.io.device.NoReading;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.*;
import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowTestHost.*;
import static org.junit.jupiter.api.Assertions.*;

class FlowRuntimeTest {
    private final FlowTestHost host = new FlowTestHost();

    private int port(Object... params) {
        return host.node(DEVICE, PORT, params);
    }

    /** First scene of the plan: a tank shown on a Nixie Tube. */
    @Test
    void aTankIsShownOnANixieTube() {
        int timer = host.node(INTERVAL, "ticks", 10), tank = host.node(DEVICE, TANK), remap = host.node(REMAP), nixie = port();
        host.wire(timer, THEN, nixie, RUN);
        host.wire(tank, "percent", remap, VALUE);
        host.wire(remap, RESULT, nixie, "redstone");
        host.read(TANK, "percent", 40);
        host.start().ticks(1);
        assertEquals(6.0, host.out(PORT, "redstone"));
        host.read(TANK, "percent", 100);
        host.ticks(9);
        assertEquals(6.0, host.out(PORT, "redstone"), "holds between two triggers");
        host.ticks(1);
        assertEquals(15.0, host.out(PORT, "redstone"));
    }

    /** Without a reading nothing is sent, and after a while the block goes to its safe value. */
    @Test
    void aLostReadingHoldsThenLetsGo() {
        int timer = host.node(INTERVAL, "ticks", 1), tank = host.node(DEVICE, TANK), port = port();
        host.wire(timer, THEN, port, RUN);
        host.wire(tank, "percent", port, "redstone");
        host.read(TANK, "percent", 9);
        host.start().ticks(3);
        host.read(TANK, "percent", NoReading.NO_TARGET);
        host.ticks(FlowRuntime.UNKNOWN_TICKS);
        assertEquals(9.0, host.out(PORT, "redstone"));
        host.ticks(2);
        assertNull(host.out(PORT, "redstone"));
        host.read(TANK, "percent", 4);
        host.ticks(1);
        assertEquals(4.0, host.out(PORT, "redstone"));
    }

    @Test
    void altitudeBelowTenFiresOncePerDescentWhateverItWobbles() {
        int trigger = host.node(CROSSED, TANK, "channel", "percent", "limit", 10, "margin", 2);
        int on = port("redstone", 15), off = port("redstone", 0);
        host.wire(trigger, THEN, on, RUN);
        host.wire(trigger, BACK, off, RUN);
        host.start();
        for (double level : new double[]{20, 11, 9.9, 10.2, 9.8, 11.9, 9, 5, 9, 12, 11, 20}) {
            host.read(TANK, "percent", level);
            host.ticks(1);
        }
        assertEquals(List.of("redstone=15.0", "redstone=0.0"), host.log);
    }

    @Test
    void aConditionThatAlreadyHoldsRunsWhenTheFlowStartsButNotAgainAfterAReload() {
        int trigger = host.node(CROSSED, TANK, "channel", "percent", "limit", 10), port = port("start", 1);
        host.wire(trigger, THEN, port, RUN);
        host.read(TANK, "percent", 3);
        host.start().ticks(5);
        host.restart(false);
        host.ticks(5);
        assertEquals(List.of("start=1.0"), host.log);
    }

    @Test
    void theOtherTriggers() {
        int range = host.node(RANGE, TANK, "channel", "percent", "min", 40, "max", 60, "margin", 5);
        int became = host.node(BECAME, TANK, "channel", "severity", "option", "low");
        int changed = host.node(CHANGED, TANK, "channel", "percent", "tolerance", 4);
        int lost = host.node(READING_LOST, TANK, "channel", "percent");
        int switched = host.node(SWITCHED, TANK, "channel", "valid", "when", "off");
        int redstone = host.node(MANAGER_REDSTONE, "level", 5);
        int start = host.node(ON_START);
        int[] triggers = {range, became, changed, lost, switched, redstone, start};
        host.read(TANK, "percent", 10);
        host.read(TANK, "severity", "ok");
        host.read(TANK, "valid", true);
        host.start().ticks(1);
        assertRan(start, triggers);
        host.read(TANK, "percent", 12);
        host.ticks(1);
        assertRan(0, triggers);
        host.read(TANK, "percent", 39);
        host.ticks(1);
        assertRan(changed, triggers);
        host.read(TANK, "percent", 42);
        host.ticks(1);
        assertRan(range, triggers);
        host.read(TANK, "percent", 38);
        host.ticks(1);
        assertRan(0, triggers);
        host.read(TANK, "severity", "low");
        host.ticks(1);
        assertRan(became, triggers);
        host.read(TANK, "valid", false);
        host.ticks(1);
        assertRan(switched, triggers);
        host.read(TANK, "percent", NoReading.FAILED);
        host.ticks(1);
        assertRan(lost, triggers);
        host.redstone = 7;
        host.ticks(1);
        assertRan(redstone, triggers);
    }

    private void assertRan(int expected, int[] triggers) {
        for (int trigger : triggers) assertEquals(trigger == expected, host.runtime.ranWithin("" + trigger, 1), host.nodes.get(trigger - 1).type());
    }

    @Test
    void aSequenceRunsInOrderAndAWaitGoesOnAfterAReload() {
        int start = host.node(ON_START), sequence = host.node(SEQUENCE, "count", 3);
        int first = port("redstone", 1), wait = host.node(WAIT, "ticks", 40), last = port("redstone", 3), second = port("redstone", 2);
        host.wire(start, THEN, sequence, RUN);
        host.wire(sequence, "then_1", first, RUN);
        host.wire(first, THEN, wait, RUN);
        host.wire(wait, THEN, last, RUN);
        host.wire(sequence, "then_2", second, RUN);
        host.start().ticks(30);
        assertEquals(List.of("redstone=1.0", "redstone=2.0"), host.log);
        host.restart(true);
        host.ticks(1);
        host.log.clear();
        host.ticks(20);
        host.restart(false);
        assertEquals(20, host.runtime.waiting("" + wait));
        host.ticks(1);
        host.log.clear();
        host.ticks(18);
        assertEquals(List.of(), host.log, "starting again does not restart the wait");
        host.ticks(1);
        assertEquals(List.of("redstone=3.0"), host.log);
    }

    @Test
    void anIfTakesOneWayAndAnUnknownNeither() {
        int timer = host.node(INTERVAL, "ticks", 1), tank = host.node(DEVICE, TANK);
        int low = host.node(COMPARE, "op", "less", "b", 20), mid = host.node(COMPARE, "op", "between", "b", 20, "c", 80);
        int when = host.node(IF, "count", 2, NO_READING, "yes");
        int a = port("redstone", 1), b = port("redstone", 2), c = port("redstone", 3), d = port("redstone", 4);
        host.wire(timer, THEN, when, RUN);
        host.wire(tank, "percent", low, "a");
        host.wire(tank, "percent", mid, "a");
        host.wire(low, RESULT, when, "if_1");
        host.wire(mid, RESULT, when, "if_2");
        host.wire(when, "then_1", a, RUN);
        host.wire(when, "then_2", b, RUN);
        host.wire(when, ELSE, c, RUN);
        host.wire(when, NO_READING, d, RUN);
        host.start();
        for (Object[] pair : new Object[][]{{10, 1.0}, {50, 2.0}, {90, 3.0}, {NoReading.NO_TARGET, 4.0}}) {
            host.read(TANK, "percent", pair[0]);
            host.ticks(1);
            assertEquals(pair[1], host.out(PORT, "redstone"), "at " + pair[0]);
        }
    }

    @Test
    void aRepeatGoesAroundAndAVariableIsReadAfterItChanges() {
        host.declared.add(new FlowVariable("v", "Sum", FlowType.NUMBER, "0"));
        host.setVariable("v", 0.0);
        int start = host.node(ON_START), repeat = host.node(REPEAT, "count", 4), add = host.node(ADD, VARIABLE, "v");
        int get = host.node(GET, VARIABLE, "v"), port = port();
        host.wire(start, THEN, repeat, RUN);
        host.wire(repeat, BODY, add, RUN);
        host.wire(repeat, "index", add, "amount");
        host.wire(repeat, DONE, port, RUN);
        host.wire(get, VALUE, port, "redstone");
        host.start().ticks(1);
        assertEquals(10.0, host.out(PORT, "redstone"), "1 + 2 + 3 + 4");
    }

    /** The loop over what a scanner sees: one question per turn, and the contacts that are not there are left out. */
    @Test
    void aRepeatAsksAScannerAboutEachContact() {
        host.contacts = List.of(5.0, 9.0, 20.0);
        host.declared.add(new FlowVariable("v", "Sum", FlowType.NUMBER, "0"));
        host.setVariable("v", 0.0);
        int start = host.node(ON_START), repeat = host.node(REPEAT, "count", 6), scanner = host.node(DEVICE, FlowTestHost.SCANNER);
        int add = host.node(ADD, VARIABLE, "v");
        host.wire(start, THEN, repeat, RUN);
        host.wire(repeat, "index", scanner, FlowPin.INPUT + "contact");
        host.wire(repeat, BODY, add, RUN);
        host.wire(scanner, "contact_distance", add, "amount");
        host.start().ticks(1);
        assertEquals(34.0, host.variable("v").value());
    }

    @Test
    void aPulseEndsByItselfAndTheBlockGoesBackToWhatTheFlowHeld() {
        int start = host.node(ON_START), hold = port("redstone", 3), pulse = host.node(PULSE, PORT, "strength", 15, "ticks", 5);
        int after = host.node(DEVICE, SECOND, "redstone", 1);
        host.wire(start, THEN, hold, RUN);
        host.wire(hold, THEN, pulse, RUN);
        host.wire(pulse, THEN, after, RUN);
        host.start().ticks(5);
        assertEquals(15.0, host.out(PORT, "redstone"));
        assertNull(host.out(SECOND, "redstone"));
        host.ticks(1);
        assertEquals(3.0, host.out(PORT, "redstone"));
        assertEquals(1.0, host.out(SECOND, "redstone"));
    }

    @Test
    void applyingAChangeKeepsTheOutputsStillInUseAndLetsTheOthersGo() {
        int start = host.node(ON_START), a = port("redstone", 7), b = host.node(DEVICE, SECOND, "redstone", 9);
        host.wire(start, THEN, a, RUN);
        host.wire(a, THEN, b, RUN);
        host.start().ticks(2);
        host.nodes.removeLast();
        host.nodes.set(0, host.nodes.getFirst().withId(1));
        host.log.clear();
        host.restart(true);
        assertEquals(List.of("redstone released"), host.log);
        assertEquals(7.0, host.out(PORT, "redstone"), "never passes through the safe value");
        host.runtime.stop();
        assertNull(host.out(PORT, "redstone"));
    }

    private DeviceValue value(String type, Object... params) {
        int id = host.node(type, params);
        host.start().ticks(1);
        return host.result(id);
    }

    @Test
    void arithmetic() {
        assertEquals(DeviceValue.of(5), value(MATH, "a", 2, "b", 3));
        assertEquals(DeviceValue.of(24), value(MATH, "op", "multiply", "count", 3, "a", 2, "b", 3, "c", 4));
        assertEquals(DeviceValue.of(350), value(MATH, "op", "modulo", "a", -10, "b", 360));
        assertEquals(DeviceValue.none(NoReading.DIVISION_BY_ZERO), value(MATH, "op", "divide", "a", 1, "b", 0));
        assertEquals(DeviceValue.none(NoReading.NOT_CONNECTED), value(MATH, "a", 1));
        assertEquals(DeviceValue.of(4), value(AGGREGATE, "op", "mean", "count", 3, "a", 2, "b", 6), "the two it has");
        assertEquals(DeviceValue.of(15), value(REMAP, "value", 130));
        assertEquals(DeviceValue.of(19.5), value(REMAP, "value", 130, "clamp", "no"));
        assertEquals(DeviceValue.of(0), value(REMAP, "value", 100, "out_min", 15, "out_max", 0), "a range may run backwards");
        assertEquals(DeviceValue.of(1.5), value(ROUND, "value", 1.6, "step", 0.5));
        assertEquals(DeviceValue.of(20), value(ANGLE, "a", 10, "b", 350));
        assertEquals(DeviceValue.of(-20), value(ANGLE, "a", 350, "b", 10));
        assertEquals(DeviceValue.of(180), value(ANGLE, "a", 180, "b", 0));
        assertEquals(DeviceValue.of(7), value(FALLBACK, "reserve", 7));
        assertEquals(DeviceValue.of(true), value(LOGIC, "op", "or", "a", 1), "a yes is enough");
        assertEquals(DeviceValue.of(false), value(LOGIC, "a", 0), "a no is enough");
        assertEquals(DeviceValue.none(NoReading.NOT_CONNECTED), value(LOGIC, "a", 1));
        assertEquals(DeviceValue.of(true), value(COMPARE, "op", "equal", "a", 10, "b", 10.4, "tolerance", 0.5));
        assertEquals(DeviceValue.of(2), value(CHOOSE, "if", 0, "yes", 1, "no", 2));
        assertEquals(DeviceValue.of(true), value(TEXT_IS, "value", "minecraft:oak_planks", "content", "stone, #minecraft:planks"));
        assertEquals(DeviceValue.of(-12.5), value(TEXT_NUMBER, "value", "about -12,5 m"));
        assertEquals(DeviceValue.of("Fuel 42% --"), value(TEXT_JOIN, "count", 2, "a", 42.3, "content", "Fuel {a}% {b}"));
    }

    @Test
    void valuesOverTime() {
        int timer = host.node(INTERVAL, "ticks", 1), tank = host.node(DEVICE, TANK);
        int smooth = host.node(SMOOTH, "rate", 20), average = host.node(AVERAGE, "window", 4), watch = host.node(STOPWATCH);
        int a = port(), b = host.node(DEVICE, SECOND), start = host.node(ON_START);
        host.wire(tank, "percent", smooth, VALUE);
        host.wire(tank, "percent", average, VALUE);
        host.wire(timer, THEN, a, RUN);
        host.wire(a, THEN, b, RUN);
        host.wire(smooth, RESULT, a, "redstone");
        host.wire(average, RESULT, b, "redstone");
        host.wire(start, THEN, watch, "start");
        host.read(TANK, "percent", 0);
        host.start().ticks(4);
        host.read(TANK, "percent", 10);
        host.ticks(2);
        assertEquals(2.0, host.out(PORT, "redstone"), "one a tick");
        assertEquals(5.0, host.out(SECOND, "redstone"));
        host.ticks(20);
        assertEquals(10.0, host.out(PORT, "redstone"));
        host.runtime.looking(true);
        assertEquals(DeviceValue.of(25 / 20.0), host.runtime.look("" + watch, "seconds"));
        host.runtime.looking(false);
    }

    @Test
    void aSubflowRunsAsIfItsNodesWereThere() {
        var inside = new Flow("sub", "Half", true, List.of(
                new FlowNode(1, SUBFLOW_IN, 0, 0).with(FLOW, "sub"),
                new FlowNode(2, MATH, 0, 0).with("op", "multiply"),
                new FlowNode(3, DEVICE, 0, 0).withDevice(SECOND).with("redstone", 2),
                new FlowNode(4, SUBFLOW_OUT, 0, 0).with(FLOW, "sub")),
                List.of(new FlowWire(1, "go", 3, RUN), new FlowWire(3, THEN, 4, "gone"), new FlowWire(1, "x", 2, "a"),
                        new FlowWire(1, "by", 2, "b"), new FlowWire(2, RESULT, 4, "half")),
                List.of(), List.of(), List.of(new Flow.Port("go", "Go", false, FlowType.FLOW), new Flow.Port("x", "Value", false, FlowType.NUMBER),
                new Flow.Port("by", "By", false, FlowType.NUMBER), new Flow.Port("gone", "Then", true, FlowType.FLOW),
                new Flow.Port("half", "Result", true, FlowType.NUMBER)));
        host.subflows.add(inside);
        int start = host.node(ON_START), tank = host.node(DEVICE, TANK), sub = host.node(SUBFLOW, FLOW, "sub", "by", 0.5), port = port();
        host.wire(start, THEN, sub, "go");
        host.wire(tank, "percent", sub, "x");
        host.wire(sub, "gone", port, RUN);
        host.wire(sub, "half", port, "redstone");
        host.read(TANK, "percent", 12);
        assertEquals(List.of(), FlowValidator.check(host.context(), 128));
        host.start().ticks(1);
        assertEquals(2.0, host.out(SECOND, "redstone"));
        assertEquals(6.0, host.out(PORT, "redstone"));
        host.runtime.looking(true);
        assertEquals(DeviceValue.of(6), host.runtime.look("" + sub, "half"));
        String place = host.runtime.plan().place("sub");
        assertEquals(sub + "/", place);
        assertEquals(DeviceValue.of(12), host.runtime.look(place + 1, "x"), "what comes in is seen inside");
        assertEquals(DeviceValue.of(0.5), host.runtime.look(place + 1, "by"), "typed on the node too");
        assertEquals(DeviceValue.of(6), host.runtime.look(place + 2, RESULT));
        assertTrue(host.runtime.ranWithin(place + 3, 5));
    }

    @Test
    void theLimitOfStepsStopsTheRunNotTheGame() {
        int timer = host.node(INTERVAL, "ticks", 1), repeat = host.node(REPEAT, "count", 64), port = port("start", 1);
        host.wire(timer, THEN, repeat, RUN);
        host.wire(repeat, BODY, port, RUN);
        host.limit = 20;
        host.start().ticks(1);
        assertTrue(host.runtime.stoppedWithin(1));
        assertEquals(9, host.log.size());
    }

    /** The largest flow allowed, run every tick: it has to cost next to nothing beside the 50 ms of a tick. */
    @Test
    void aFullFlowEveryTickIsCheap() {
        int timer = host.node(INTERVAL, "ticks", 1), tank = host.node(DEVICE, TANK), last = tank, run = timer;
        String out = "percent";
        for (int i = 0; i < 60; i++) {
            int math = host.node(MATH, "b", 1);
            host.wire(last, out, math, "a");
            out = RESULT;
            last = math;
            int port = port();
            host.wire(run, THEN, port, RUN);
            host.wire(math, RESULT, port, "redstone");
            run = port;
        }
        host.read(TANK, "percent", 1);
        host.start().ticks(2000);
        long start = System.nanoTime();
        host.ticks(2000);
        double each = (System.nanoTime() - start) / 2000 / 1e6;
        assertEquals(61.0, host.out(PORT, "redstone"));
        assertTrue(each < 2, "ms a tick: " + each);
        System.out.println("Flow of " + host.nodes.size() + " nodes: " + each + " ms a tick");
    }
}
