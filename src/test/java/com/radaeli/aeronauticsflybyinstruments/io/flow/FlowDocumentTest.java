package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowProblem.Code;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.*;
import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowTestHost.*;
import static org.junit.jupiter.api.Assertions.*;

class FlowDocumentTest {
    private final FlowTestHost host = new FlowTestHost();

    /** This file never changes: every later version has to read it. */
    @Test
    void aSavedDocumentOfFormatOneIsRead() {
        var json = JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/flows/format-1.json")));
        var document = FlowMigrations.read(JsonOps.INSTANCE, json);
        Flow flow = document.flow("main");
        assertEquals(5, flow.nodes().size());
        assertEquals(3, flow.wires().size());
        assertEquals("Fuel", flow.node(2).device().name());
        assertEquals(10, flow.node(1).number("ticks", 0));
        assertEquals(new FlowNode.Seen("redstone", false, FlowType.NUMBER), flow.node(4).seen().getFirst());
        assertEquals("Panel", flow.frames().getFirst().text());
        assertEquals("ever", flow.node(5).text("what", ""), "a node from a newer version is kept");
        var tag = FlowDocument.CODEC.encodeStart(NbtOps.INSTANCE, document).getOrThrow();
        assertEquals(document, FlowMigrations.read(NbtOps.INSTANCE, tag));
        var written = FlowDocument.CODEC.encodeStart(JsonOps.INSTANCE, document).getOrThrow();
        assertEquals(document, FlowMigrations.read(JsonOps.INSTANCE, written));
        assertEquals(8, flow.nextId());
    }

    private Set<Code> codes() {
        return FlowValidator.check(host.context(), 128).stream().map(FlowProblem::code).collect(Collectors.toSet());
    }

    @Test
    void problemsThatBlock() {
        int timer = host.node(INTERVAL), a = host.node(MATH, "b", 1), b = host.node(MATH, "b", 1), port = host.node(DEVICE, PORT);
        host.wire(a, RESULT, b, "a");
        host.wire(b, RESULT, a, "a");
        assertTrue(codes().contains(Code.LOOP));
        host.wires.clear();
        host.wire(timer, THEN, port, RUN);
        host.wire(timer, THEN, a, RUN);
        assertTrue(codes().contains(Code.TWO_NEXT));
        host.wires.clear();
        int not = host.node(NOT);
        host.wire(a, RESULT, not, VALUE);
        assertTrue(codes().contains(Code.WRONG_TYPE), "a number is not a yes or no");
        host.wires.clear();
        host.node(GET, VARIABLE, "gone");
        host.node(SUBFLOW, FLOW, "gone");
        assertTrue(codes().containsAll(List.of(Code.NO_VARIABLE, Code.NO_SUBFLOW)));
        host.nodes.clear();
        host.subflows.add(new Flow("s", "S", true, List.of(new FlowNode(1, SUBFLOW, 0, 0).with(FLOW, "s")), List.of(), List.of(), List.of(), List.of()));
        assertTrue(codes().contains(Code.SUBFLOW_LOOP));
        host.subflows.clear();
        for (int i = 0; i < 129; i++) host.node(ON_START);
        assertTrue(codes().contains(Code.TOO_MANY_NODES));
    }

    @Test
    void problemsThatWarn() {
        int timer = host.node(INTERVAL), port = host.node(DEVICE, PORT, "redstone", 3), again = host.node(DEVICE, PORT, "redstone", 4, "assemble", 1);
        assertEquals(Set.of(Code.NOTHING_NEXT, Code.NEVER_RUNS, Code.LOCKED), codes());
        host.wire(timer, THEN, port, RUN);
        host.wire(port, THEN, again, RUN);
        assertEquals(Set.of(Code.TWO_WRITES, Code.LOCKED), codes());
        host.nodes.set(again - 1, new FlowNode(again, DEVICE, 0, 0).withDevice(SECOND));
        assertEquals(Set.of(Code.NOTHING_TO_DO), codes());
        host.wire(port, "gone", again, "redstone");
        assertEquals(Set.of(Code.PIN_MISSING), codes());
        host.nodes.add(new FlowNode(9, DEVICE, 0, 0));
        host.nodes.add(new FlowNode(10, "from_the_future", 0, 0));
        assertEquals(Set.of(Code.PIN_MISSING, Code.NO_DEVICE, Code.UNKNOWN_TYPE), codes());
    }

    /** An example names a block the network may not have. */
    @Test
    void aNodeWithoutItsDeviceIsOnlyAsked() {
        int timer = host.node(INTERVAL);
        host.nodes.add(new FlowNode(9, DEVICE, 0, 0).with("redstone", 15.0)
                .withSeen(List.of(new FlowNode.Seen("redstone", false, FlowType.NUMBER), new FlowNode.Seen(RUN, false, FlowType.FLOW))));
        host.wire(timer, THEN, 9, RUN);
        assertEquals(Set.of(Code.NO_DEVICE), codes());
    }

    @Test
    void whatMayBeConnected() {
        int timer = host.node(INTERVAL), port = host.node(DEVICE, PORT), a = host.node(MATH), b = host.node(MATH), tank = host.node(DEVICE, TANK);
        int text = host.node(TEXT_IS), sequence = host.node(SEQUENCE);
        host.wire(a, RESULT, b, "a");
        host.wire(port, THEN, sequence, RUN);
        var graph = new FlowGraph(host.document().flows().getFirst(), host.context());
        assertNull(graph.refusal(new FlowWire(timer, THEN, port, RUN)));
        assertNull(graph.refusal(new FlowWire(tank, "valid", port, "redstone")), "a yes is a signal");
        assertNull(graph.refusal(new FlowWire(port, "percent", port, "redstone")), "a port may use what it reads");
        assertEquals(FlowGraph.Refusal.TYPE, graph.refusal(new FlowWire(timer, THEN, a, "a")));
        assertEquals(FlowGraph.Refusal.TYPE, graph.refusal(new FlowWire(a, RESULT, text, VALUE)));
        assertEquals(FlowGraph.Refusal.CYCLE, graph.refusal(new FlowWire(b, RESULT, a, "a")));
        assertEquals(FlowGraph.Refusal.SAME_NODE, graph.refusal(new FlowWire(a, RESULT, a, "b")));
        assertEquals(FlowGraph.Refusal.CYCLE, graph.refusal(new FlowWire(sequence, "then_1", port, RUN)));
        assertEquals(FlowGraph.Refusal.MISSING, graph.refusal(new FlowWire(a, "nothing", b, "b")));
    }

    @Test
    void aNodeWhoseDeviceIsGoneKeepsThePinsItUsed() {
        int tank = host.node(DEVICE, TANK), port = host.node(DEVICE, PORT);
        host.wire(tank, "severity", port, "redstone");
        Flow flow = host.document().flows().getFirst();
        FlowNode seen = new FlowGraph(flow, host.context()).remembering(flow.node(tank));
        host.nodes.set(tank - 1, seen);
        flow = host.document().flows().getFirst();
        var alone = new FlowGraph(flow, FlowContext.of(host.document(), List.of())).pins(flow.node(tank));
        assertEquals(1, alone.size());
        assertTrue(alone.getFirst().missing());
        assertEquals(FlowType.OPTION, alone.getFirst().type());
    }

    @Test
    void everyTypeDescribesItsPins() {
        for (FlowNodeType type : FlowNodes.all()) {
            var pins = type.pins().apply(new FlowNode(1, type.id(), 0, 0), FlowContext.of(FlowDocument.EMPTY, List.of()));
            for (boolean output : new boolean[]{true, false}) {
                var ids = pins.stream().filter(pin -> pin.output() == output).map(FlowPin::id).toList();
                assertEquals(ids.size(), Set.copyOf(ids).size(), type.id() + " repeats a pin: " + ids);
            }
            for (FlowPin pin : pins) {
                assertNull(type.param(pin.id()), type.id() + " has a pin and a setting called " + pin.id());
            }
        }
    }
}
