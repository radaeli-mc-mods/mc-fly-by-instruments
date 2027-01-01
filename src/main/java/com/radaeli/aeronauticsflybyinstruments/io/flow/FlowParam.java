package com.radaeli.aeronauticsflybyinstruments.io.flow;

import java.util.List;

/**
 * A setting of a node that is not a pin.
 *
 * @param initial number or text it starts with
 * @param options the words it can be; empty for a number or a free text
 */
public record FlowParam(String id, Object initial, double min, double max, double step, List<String> options) {
    public static FlowParam number(String id, double initial, double min, double max, double step) {
        return new FlowParam(id, initial, min, max, step, List.of());
    }

    public static FlowParam choice(String id, String... options) {
        return new FlowParam(id, options[0], 0, 0, 1, List.of(options));
    }

    public static FlowParam text(String id, String initial) {
        return new FlowParam(id, initial, 0, 0, 1, List.of());
    }

    public boolean isNumber() {
        return initial instanceof Double;
    }

    public double number(FlowNode node) {
        return Math.clamp(node.number(id, (Double) initial), min, max);
    }

    public String text(FlowNode node) {
        String value = node.text(id, (String) initial);
        return options.isEmpty() || options.contains(value) ? value : (String) initial;
    }
}
