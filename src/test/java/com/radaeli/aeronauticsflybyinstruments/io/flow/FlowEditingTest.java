package com.radaeli.aeronauticsflybyinstruments.io.flow;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.*;
import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowTestHost.*;
import static org.junit.jupiter.api.Assertions.*;

class FlowEditingTest {
    private final FlowTestHost host = new FlowTestHost();

    private Flow connect(Flow flow, int from, String out, int to, String in) {
        return FlowEditing.connect(flow, host.context(), new FlowWire(from, out, to, in));
    }

    private Flow flow() {
        return host.document().flows().getFirst();
    }

    @Test
    void whatAlreadyRunsSomethingGetsASequence() {
        int timer = host.node(INTERVAL), a = host.node(DEVICE, PORT), b = host.node(DEVICE, SECOND), c = host.node(WAIT);
        Flow flow = connect(flow(), timer, THEN, a, RUN);
        flow = connect(flow, timer, THEN, b, RUN);
        FlowNode sequence = flow.nodes().getLast();
        assertEquals(SEQUENCE, sequence.type());
        assertEquals(Set.of(new FlowWire(timer, THEN, sequence.id(), RUN), new FlowWire(sequence.id(), "then_1", a, RUN),
                new FlowWire(sequence.id(), "then_2", b, RUN)), Set.copyOf(flow.wires()));
        flow = connect(flow, timer, THEN, c, RUN);
        assertEquals(5, flow.nodes().size(), "the same sequence grows");
        assertEquals(3, flow.node(sequence.id()).number("count", 0));
        assertTrue(flow.wires().contains(new FlowWire(sequence.id(), "then_3", c, RUN)));
        assertEquals(1, new FlowGraph(flow, host.context()).outOf(timer, THEN).size());
    }

    @Test
    void aValueTakesThePlaceOfTheOneBeforeAndFillsTheRemap() {
        int tank = host.node(DEVICE, TANK), remap = host.node(REMAP), port = host.node(DEVICE, PORT);
        Flow flow = connect(flow(), tank, "percent", remap, VALUE);
        flow = connect(flow, remap, RESULT, port, "redstone");
        assertEquals(100, flow.node(remap).number("in_max", 0));
        assertEquals(15, flow.node(remap).number("out_max", 0));
        flow = connect(flow, tank, "percent", port, "redstone");
        assertEquals(2, flow.wires().size());
        // What the player set stays.
        FlowNode set = flow.node(remap).with("in_max", 40);
        assertEquals(40, connect(FlowEditing.with(flow, set), tank, "percent", remap, VALUE).node(remap).number("in_max", 0));
    }

    @Test
    void chooseTakesTheTypeOfWhatItIsGiven() {
        int text = host.node(CONSTANT, TYPE, "text"), choose = host.node(CHOOSE), number = host.node(CONSTANT, "content", "4");
        assertNull(FlowEditing.refusal(flow(), host.context(), new FlowWire(text, RESULT, choose, "yes")));
        Flow flow = connect(flow(), text, RESULT, choose, "yes");
        assertEquals("text", flow.node(choose).text(TYPE, ""));
        assertEquals(1, flow.wires().size());
        // The constant is free to change, and the choice is not any more.
        flow = connect(flow, number, RESULT, choose, "no");
        assertEquals("text", flow.node(choose).text(TYPE, ""));
        assertEquals("text", flow.node(number).text(TYPE, ""));
    }

    @Test
    void aCopyBringsWhatItUsesAndFindsItsDevice() {
        host.declared.add(new FlowVariable("v", "Count", FlowType.NUMBER, "0"));
        int timer = host.node(INTERVAL), port = host.node(DEVICE, PORT, "redstone", 3), add = host.node(ADD, VARIABLE, "v");
        host.wire(timer, THEN, port, RUN);
        host.wire(port, THEN, add, RUN);
        FlowDocument clip = FlowEditing.clip(host.document(), "main", List.of(port, add));
        assertEquals(1, clip.flows().getFirst().wires().size());
        assertEquals(1, clip.variables().size());
        var empty = new FlowDocument(1, List.of(Flow.empty("other", "Other")), List.of(), List.of());
        var pasted = FlowEditing.paste(empty, "other", clip, 80, 40, host.context().devices());
        assertEquals(2, pasted.ids().size());
        assertEquals("v", pasted.document().variables().getFirst().id());
        assertEquals(80, pasted.document().flow("other").nodes().stream().mapToInt(FlowNode::x).min().orElse(0));
        var twice = FlowEditing.paste(pasted.document(), "other", clip, 0, 0, host.context().devices());
        assertEquals(4, twice.document().flow("other").nodes().size());
        assertEquals(1, twice.document().variables().size());
    }

    @Test
    void aGroupRunsLikeWhatItReplaces() {
        int timer = host.node(INTERVAL, "ticks", 1), tank = host.node(DEVICE, TANK), remap = host.node(REMAP), port = host.node(DEVICE, PORT);
        host.wire(timer, THEN, port, RUN);
        host.wire(tank, "percent", remap, VALUE);
        host.wire(remap, RESULT, port, "redstone");
        FlowDocument grouped = FlowEditing.group(host.document(), "main", List.of(remap, port), "sub", "Shown", host.context().devices(),
                (node, pin) -> pin.name());
        assertNotNull(grouped);
        Flow subflow = grouped.subflow("sub");
        assertEquals(List.of(FlowType.FLOW, FlowType.NUMBER), subflow.ports().stream().map(Flow.Port::type).sorted().toList());
        assertEquals(3, grouped.flow("main").nodes().size());
        var context = FlowContext.of(grouped, host.context().devices());
        assertTrue(FlowValidator.check(context, 128).stream().noneMatch(problem -> problem.code().blocks));
        assertEquals(4, FlowPlan.of(grouped.flow("main"), grouped).size());
        // Going out and back in while running is not possible.
        host.wires.clear();
        int first = host.node(WAIT), middle = host.node(WAIT), last = host.node(WAIT);
        host.wire(first, THEN, middle, RUN);
        host.wire(middle, THEN, last, RUN);
        assertNull(FlowEditing.group(host.document(), "main", List.of(first, last), "sub", "S", host.context().devices(), (node, pin) -> ""));
    }

    @Test
    void thePinsInUseAreRemembered() {
        int tank = host.node(DEVICE, TANK), port = host.node(DEVICE, PORT);
        host.wire(tank, "percent", port, "redstone");
        FlowDocument document = FlowEditing.remembering(host.document(), host.context().devices());
        assertEquals(List.of(new FlowNode.Seen("percent", true, FlowType.NUMBER)), document.flows().getFirst().node(tank).seen());
        assertEquals(document, FlowEditing.remembering(document, List.of()), "kept while the devices are away");
    }
}
