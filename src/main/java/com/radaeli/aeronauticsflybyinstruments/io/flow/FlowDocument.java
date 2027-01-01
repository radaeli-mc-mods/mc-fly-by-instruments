package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/** Everything the flows of an I/O Manager are, as saved and sent. Immutable. */
public record FlowDocument(int format, List<Flow> flows, List<Flow> subflows, List<FlowVariable> variables) {
    public static final int FORMAT = 1;
    public static final FlowDocument EMPTY = new FlowDocument(FORMAT, List.of(), List.of(), List.of());

    public static final Codec<FlowDocument> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("format").forGetter(FlowDocument::format),
            Flow.CODEC.listOf().optionalFieldOf("flows", List.of()).forGetter(FlowDocument::flows),
            Flow.CODEC.listOf().optionalFieldOf("subflows", List.of()).forGetter(FlowDocument::subflows),
            FlowVariable.CODEC.listOf().optionalFieldOf("variables", List.of()).forGetter(FlowDocument::variables)
    ).apply(i, FlowDocument::new));

    public FlowDocument {
        flows = List.copyOf(flows);
        subflows = List.copyOf(subflows);
        variables = List.copyOf(variables);
    }

    @Nullable
    public Flow flow(String id) {
        for (Flow flow : flows) if (flow.id().equals(id)) return flow;
        return null;
    }

    @Nullable
    public Flow subflow(String id) {
        for (Flow flow : subflows) if (flow.id().equals(id)) return flow;
        return null;
    }

    @Nullable
    public FlowVariable variable(String id) {
        for (FlowVariable variable : variables) if (variable.id().equals(id)) return variable;
        return null;
    }

    /** Puts a flow or a subflow in place of the one with its id, or after the last flow when there is none. */
    public FlowDocument with(Flow changed) {
        if (subflow(changed.id()) != null) return withSubflows(replaced(subflows, changed));
        return withFlows(replaced(flows, changed));
    }

    private static List<Flow> replaced(List<Flow> all, Flow changed) {
        List<Flow> result = new ArrayList<>(all);
        for (int i = 0; i < result.size(); i++) {
            if (result.get(i).id().equals(changed.id())) {
                result.set(i, changed);
                return result;
            }
        }
        result.add(changed);
        return result;
    }

    public FlowDocument withFlows(List<Flow> changed) {
        return new FlowDocument(format, changed, subflows, variables);
    }

    public FlowDocument withSubflows(List<Flow> changed) {
        return new FlowDocument(format, flows, changed, variables);
    }

    public FlowDocument withVariables(List<FlowVariable> changed) {
        return new FlowDocument(format, flows, subflows, changed);
    }

    public int nodeCount() {
        return flows.stream().mapToInt(flow -> flow.nodes().size()).sum()
                + subflows.stream().mapToInt(flow -> flow.nodes().size()).sum();
    }

    public boolean isEmpty() {
        return flows.stream().allMatch(Flow::isEmpty) && subflows.isEmpty() && variables.isEmpty();
    }
}
