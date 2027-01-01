package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;

/**
 * One graph. As a subflow it is the inside of a node, and {@code ports} are the pins of that node.
 *
 * @param id fixed for the life of the flow; its name can change
 */
public record Flow(String id, String name, boolean enabled, List<FlowNode> nodes, List<FlowWire> wires,
                   List<FlowArea> frames, List<FlowArea> notes, List<Port> ports) {
    public record Port(String id, String name, boolean output, FlowType type) {
        static final Codec<Port> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Port::id),
                Codec.STRING.fieldOf("name").forGetter(Port::name),
                Codec.BOOL.fieldOf("output").forGetter(Port::output),
                Codec.STRING.xmap(FlowType::of, FlowType::id).fieldOf("type").forGetter(Port::type)).apply(i, Port::new));
    }

    public static final Codec<Flow> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Flow::id),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Flow::name),
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Flow::enabled),
            FlowNode.CODEC.listOf().optionalFieldOf("nodes", List.of()).forGetter(Flow::nodes),
            FlowWire.CODEC.listOf().optionalFieldOf("wires", List.of()).forGetter(Flow::wires),
            FlowArea.CODEC.listOf().optionalFieldOf("frames", List.of()).forGetter(Flow::frames),
            FlowArea.CODEC.listOf().optionalFieldOf("notes", List.of()).forGetter(Flow::notes),
            Port.CODEC.listOf().optionalFieldOf("ports", List.of()).forGetter(Flow::ports)).apply(i, Flow::new));

    public Flow {
        nodes = List.copyOf(nodes);
        wires = List.copyOf(wires);
        frames = List.copyOf(frames);
        notes = List.copyOf(notes);
        ports = List.copyOf(ports);
    }

    public static Flow empty(String id, String name) {
        return new Flow(id, name, true, List.of(), List.of(), List.of(), List.of(), List.of());
    }

    @Nullable
    public FlowNode node(int nodeId) {
        for (FlowNode node : nodes) if (node.id() == nodeId) return node;
        return null;
    }

    public Flow with(List<FlowNode> newNodes, List<FlowWire> newWires) {
        return new Flow(id, name, enabled, newNodes, newWires, frames, notes, ports);
    }

    public Flow withAreas(List<FlowArea> newFrames, List<FlowArea> newNotes) {
        return new Flow(id, name, enabled, nodes, wires, newFrames, newNotes, ports);
    }

    public Flow withPorts(List<Port> newPorts) {
        return new Flow(id, name, enabled, nodes, wires, frames, notes, newPorts);
    }

    public Flow named(String newName) {
        return new Flow(id, newName, enabled, nodes, wires, frames, notes, ports);
    }

    public Flow enabled(boolean on) {
        return new Flow(id, name, on, nodes, wires, frames, notes, ports);
    }

    public int nextId() {
        return Stream.of(nodes.stream().map(FlowNode::id), frames.stream().map(FlowArea::id), notes.stream().map(FlowArea::id))
                .flatMap(ids -> ids).max(Integer::compare).orElse(0) + 1;
    }

    public boolean isEmpty() {
        return nodes.isEmpty() && frames.isEmpty() && notes.isEmpty();
    }
}
