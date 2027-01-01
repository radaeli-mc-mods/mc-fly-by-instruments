package com.radaeli.aeronauticsflybyinstruments.io.flow;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.BiFunction;

/**
 * What a type of node has. The same description serves the editor and the server.
 *
 * @param grows how many numbered rows it has, or null when it does not grow
 */
public record FlowNodeType(String id, Category category, List<FlowParam> params, @Nullable FlowParam grows,
                           BiFunction<FlowNode, FlowContext, List<FlowPin>> pins) {
    public enum Category { TRIGGER, DEVICE, MATH, LOGIC, CONTROL, VARIABLE, TEXT, SUBFLOW }

    public boolean trigger() {
        return category == Category.TRIGGER;
    }

    @Nullable
    public FlowParam param(String name) {
        if (grows != null && grows.id().equals(name)) return grows;
        for (FlowParam param : params) if (param.id().equals(name)) return param;
        return null;
    }

    public int rows(FlowNode node) {
        return grows == null ? 0 : (int) grows.number(node);
    }
}
