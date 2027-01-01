package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/** Every type of node, with its pins and settings. What each one does is in {@link FlowRuntime} and {@link FlowValues}. */
public final class FlowNodes {
    public static final String INTERVAL = "interval", ON_START = "on_start", CHANGED = "changed", CROSSED = "crossed",
            RANGE = "range", SWITCHED = "switched", BECAME = "became", READING_LOST = "reading_lost",
            MANAGER_REDSTONE = "manager_redstone";
    public static final String DEVICE = "device";
    public static final String CONSTANT = "constant", MATH = "math", AGGREGATE = "aggregate", REMAP = "remap", LIMIT = "limit",
            ROUND = "round", ABSOLUTE = "absolute", SIGN = "sign", ANGLE = "angle_difference", SMOOTH = "smooth",
            AVERAGE = "average", STOPWATCH = "stopwatch";
    public static final String COMPARE = "compare", LOGIC = "logic", NOT = "not", IF = "if", CHOOSE = "choose",
            BY_OPTION = "by_option", FALLBACK = "fallback";
    public static final String SEQUENCE = "sequence", WAIT = "wait", PULSE = "pulse", REPEAT = "repeat";
    public static final String GET = "variable_get", SET = "variable_set", ADD = "variable_add";
    public static final String TEXT_IS = "text_is", TEXT_NUMBER = "text_number", TEXT_JOIN = "text_join";
    public static final String SUBFLOW = "subflow", SUBFLOW_IN = "subflow_in", SUBFLOW_OUT = "subflow_out";

    /** Settings several types share: the channel a trigger watches, the variable, the subflow, the options of a wire. */
    public static final String CHANNEL = "channel", VARIABLE = "variable", FLOW = "flow", OPTIONS = "options",
            OPTIONS_OF = "options_of", TYPE = "type", OPTION = "option";
    public static final String RUN = "run", THEN = "then", BACK = "back", VALUE = "value", RESULT = "result", ELSE = "else",
            NO_READING = "no_reading", OTHER = "other", BODY = "body", DONE = "done";
    /** Most times a Repeat goes around. */
    public static final int MAX_REPEAT = 64;

    private static final Map<String, FlowNodeType> TYPES = new LinkedHashMap<>();
    private static final FlowParam GAP = FlowParam.number("gap", 0, 0, 12000, 1);

    private FlowNodes() {
    }

    @Nullable
    public static FlowNodeType of(String id) {
        return TYPES.get(id);
    }

    public static Collection<FlowNodeType> all() {
        return TYPES.values();
    }

    private static void add(String id, FlowNodeType.Category category, List<FlowParam> params, @Nullable FlowParam grows,
                            BiFunction<FlowNode, FlowContext, List<FlowPin>> pins) {
        TYPES.put(id, new FlowNodeType(id, category, params, grows, pins));
    }

    private static void add(String id, FlowNodeType.Category category, List<FlowParam> params, FlowPin... pins) {
        List<FlowPin> fixed = List.of(pins);
        add(id, category, params, null, (node, context) -> fixed);
    }

    private static FlowPin run() {
        return FlowPin.flow(RUN, false);
    }

    private static FlowPin then() {
        return FlowPin.flow(THEN, true);
    }

    private static FlowPin number(String id, @Nullable Double fallback) {
        return FlowPin.in(id, FlowType.NUMBER, fallback);
    }

    private static FlowPin result() {
        return FlowPin.out(RESULT, FlowType.NUMBER);
    }

    /** The letters of the growing inputs: a, b, c... */
    public static String letter(int index) {
        return String.valueOf((char) ('a' + index));
    }

    private static FlowType typeOf(FlowNode node) {
        FlowType type = FlowType.of(TYPES.get(node.type()).param(TYPE).text(node));
        return type == FlowType.ANY ? FlowType.NUMBER : type;
    }

    /** What a trigger watches: a wire, or a channel of its own device. {@code type} is the wire's. */
    private static BiFunction<FlowNode, FlowContext, List<FlowPin>> watching(FlowType type, FlowPin... rest) {
        return (node, context) -> {
            List<FlowPin> pins = new ArrayList<>();
            if (node.device() == null) pins.add(FlowPin.in(VALUE, type, null));
            pins.addAll(Arrays.asList(rest));
            if (node.device() != null && !node.type().equals(READING_LOST)) {
                DeviceInfo info = context.device(node.device());
                ChannelSpec spec = info == null ? null : info.read(node.text(CHANNEL, ""));
                pins.add(spec == null ? FlowPin.out(VALUE, type == FlowType.ANY ? FlowType.NUMBER : type) : FlowPin.out(VALUE, spec));
            }
            return pins;
        };
    }

    static {
        var trigger = FlowNodeType.Category.TRIGGER;
        FlowPin back = FlowPin.flow(BACK, true);
        add(INTERVAL, trigger, List.of(FlowParam.number("ticks", 20, 1, 1200, 1)), then());
        add(ON_START, trigger, List.of(), then());
        add(CROSSED, trigger, List.of(FlowParam.choice("when", "below", "above"), FlowParam.number("margin", 1, 0, 1e6, 1), GAP),
                null, watching(FlowType.NUMBER, then(), back, number("limit", 10.0)));
        add(RANGE, trigger, List.of(FlowParam.choice("when", "inside", "outside"), FlowParam.number("margin", 1, 0, 1e6, 1), GAP),
                null, watching(FlowType.NUMBER, then(), back, number("min", 0.0), number("max", 10.0)));
        add(SWITCHED, trigger, List.of(FlowParam.choice("when", "on", "off"), GAP), null, watching(FlowType.BOOL, then(), back));
        add(BECAME, trigger, List.of(FlowParam.text(OPTION, ""), GAP), null, watching(FlowType.OPTION, then(), back));
        add(CHANGED, trigger, List.of(FlowParam.number("tolerance", 0, 0, 1e6, 1), GAP), null, watching(FlowType.ANY, then()));
        add(READING_LOST, trigger, List.of(GAP), null, watching(FlowType.ANY, then(), back));
        add(MANAGER_REDSTONE, trigger, List.of(FlowParam.number("level", 1, 1, 15, 1)), then(), back,
                FlowPin.out("strength", ChannelSpec.number("strength", "", ValueRange.REDSTONE)));

        add(DEVICE, FlowNodeType.Category.DEVICE, List.of(), null, (node, context) -> {
            DeviceInfo info = context.device(node.device());
            if (info == null) return List.of();
            List<FlowPin> pins = new ArrayList<>();
            if (!info.commands().isEmpty()) {
                pins.add(run());
                pins.add(then());
            }
            info.commands().forEach(command -> pins.add(FlowPin.command(command)));
            info.questions().forEach(question -> pins.add(FlowPin.question(question)));
            info.reads().forEach(read -> pins.add(FlowPin.read(read)));
            return pins;
        });

        var math = FlowNodeType.Category.MATH;
        FlowParam type = FlowParam.choice(TYPE, "number", "bool", "text");
        add(CONSTANT, math, List.of(type, FlowParam.text("content", "")), null,
                (node, context) -> List.of(FlowPin.out(RESULT, typeOf(node))));
        FlowParam terms = FlowParam.number("count", 2, 2, 8, 1);
        add(MATH, math, List.of(FlowParam.choice("op", "add", "subtract", "multiply", "divide", "modulo", "power")), terms,
                (node, context) -> letters(node, FlowType.NUMBER, FlowType.NUMBER));
        add(AGGREGATE, math, List.of(FlowParam.choice("op", "min", "max", "mean")), terms,
                (node, context) -> letters(node, FlowType.NUMBER, FlowType.NUMBER));
        add(REMAP, math, List.of(FlowParam.choice("clamp", "yes", "no")), number(VALUE, null), number("in_min", 0.0),
                number("in_max", 100.0), number("out_min", 0.0), number("out_max", 15.0), result());
        add(LIMIT, math, List.of(), number(VALUE, null), number("min", 0.0), number("max", 15.0), result());
        add(ROUND, math, List.of(FlowParam.choice("op", "nearest", "down", "up"), FlowParam.number("step", 1, 0.001, 1e6, 1)),
                number(VALUE, null), result());
        add(ABSOLUTE, math, List.of(), number(VALUE, null), result());
        add(SIGN, math, List.of(FlowParam.choice("op", "negate", "sign")), number(VALUE, null), result());
        add(ANGLE, math, List.of(), number("a", null), number("b", null),
                FlowPin.out(RESULT, ChannelSpec.number(RESULT, "°", new ValueRange(-180, 180))));
        add(SMOOTH, math, List.of(), number(VALUE, null), number("rate", 5.0), result());
        add(AVERAGE, math, List.of(FlowParam.number("window", 20, 2, 1200, 1)), number(VALUE, null), result());
        add(STOPWATCH, math, List.of(), FlowPin.flow("start", false), FlowPin.flow("stop", false), FlowPin.flow("reset", false),
                FlowPin.out("seconds", ChannelSpec.number("seconds", "s", null)), FlowPin.out("running", FlowType.BOOL));

        var logic = FlowNodeType.Category.LOGIC;
        add(COMPARE, logic, List.of(FlowParam.choice("op", "greater", "greater_equal", "less", "less_equal", "equal", "different", "between"),
                FlowParam.number("tolerance", 0, 0, 1e6, 1)), null, (node, context) -> {
            List<FlowPin> pins = new ArrayList<>(List.of(number("a", null), number("b", 0.0)));
            if (node.text("op", "").equals("between")) pins.add(number("c", 10.0));
            pins.add(FlowPin.out(RESULT, FlowType.BOOL));
            return pins;
        });
        add(LOGIC, logic, List.of(FlowParam.choice("op", "and", "or", "xor")), terms,
                (node, context) -> letters(node, FlowType.BOOL, FlowType.BOOL));
        add(NOT, logic, List.of(), FlowPin.in(VALUE, FlowType.BOOL, null), FlowPin.out(RESULT, FlowType.BOOL));
        add(IF, logic, List.of(FlowParam.choice(NO_READING, "no", "yes")), FlowParam.number("count", 1, 1, 8, 1), (node, context) -> {
            List<FlowPin> pins = new ArrayList<>(List.of(run()));
            for (int i = 1; i <= TYPES.get(IF).rows(node); i++) {
                pins.add(FlowPin.in("if_" + i, FlowType.BOOL, null));
                pins.add(FlowPin.flow("then_" + i, true));
            }
            pins.add(FlowPin.flow(ELSE, true));
            if (node.text(NO_READING, "no").equals("yes")) pins.add(FlowPin.flow(NO_READING, true));
            return pins;
        });
        add(CHOOSE, logic, List.of(type), null, (node, context) -> List.of(FlowPin.in("if", FlowType.BOOL, null),
                FlowPin.in("yes", typeOf(node), null), FlowPin.in("no", typeOf(node), null), FlowPin.out(RESULT, typeOf(node))));
        add(BY_OPTION, logic, List.of(FlowParam.text(OPTIONS, ""), FlowParam.text(OPTIONS_OF, "")), null, (node, context) -> {
            List<FlowPin> pins = new ArrayList<>(List.of(run(), FlowPin.in(VALUE, FlowType.OPTION, null)));
            for (String option : options(node)) pins.add(FlowPin.flow("is_" + option, true));
            pins.add(FlowPin.flow(OTHER, true));
            return pins;
        });
        add(FALLBACK, logic, List.of(type), null, (node, context) -> List.of(FlowPin.in(VALUE, typeOf(node), null),
                FlowPin.in("reserve", typeOf(node), null), FlowPin.out(RESULT, typeOf(node))));

        var control = FlowNodeType.Category.CONTROL;
        add(SEQUENCE, control, List.of(), FlowParam.number("count", 2, 2, 8, 1), (node, context) -> {
            List<FlowPin> pins = new ArrayList<>(List.of(run()));
            for (int i = 1; i <= TYPES.get(SEQUENCE).rows(node); i++) pins.add(FlowPin.flow("then_" + i, true));
            return pins;
        });
        add(WAIT, control, List.of(FlowParam.choice("again", "ignore", "restart")), run(), then(), number("ticks", 20.0));
        add(PULSE, control, List.of(FlowParam.text("command", "redstone")), run(), then(), number("strength", 15.0), number("ticks", 4.0));
        add(REPEAT, control, List.of(), run(), FlowPin.flow(BODY, true), FlowPin.flow(DONE, true), number("count", 4.0),
                FlowPin.out("index", FlowType.NUMBER));

        var variable = FlowNodeType.Category.VARIABLE;
        List<FlowParam> named = List.of(FlowParam.text(VARIABLE, ""));
        add(GET, variable, named, null, (node, context) -> List.of(FlowPin.out(VALUE, variableType(node, context))));
        add(SET, variable, named, null, (node, context) ->
                List.of(run(), then(), FlowPin.in(VALUE, variableType(node, context), null)));
        add(ADD, variable, named, run(), then(), number("amount", 1.0));

        var text = FlowNodeType.Category.TEXT;
        add(TEXT_IS, text, List.of(FlowParam.choice("op", "is", "contains", "starts"), FlowParam.text("content", "")),
                FlowPin.in(VALUE, FlowType.TEXT, null), FlowPin.out(RESULT, FlowType.BOOL));
        add(TEXT_NUMBER, text, List.of(), FlowPin.in(VALUE, FlowType.TEXT, null), result());
        add(TEXT_JOIN, text, List.of(FlowParam.text("content", "{a}"), FlowParam.number("decimals", 0, 0, 3, 1)),
                FlowParam.number("count", 1, 1, 8, 1), (node, context) -> letters(node, FlowType.ANY, FlowType.TEXT));

        var subflow = FlowNodeType.Category.SUBFLOW;
        add(SUBFLOW, subflow, List.of(FlowParam.text(FLOW, "")), null, (node, context) -> {
            Flow inside = context.document().subflow(node.text(FLOW, ""));
            return inside == null ? List.of() : inside.ports().stream().map(port -> port(port, port.output())).toList();
        });
        add(SUBFLOW_IN, subflow, List.of(FlowParam.text(FLOW, "")), null, (node, context) -> ports(node, context, false));
        add(SUBFLOW_OUT, subflow, List.of(FlowParam.text(FLOW, "")), null, (node, context) -> ports(node, context, true));
    }

    /** Inside, what comes in leaves the entry node, and what goes out enters the exit node. */
    private static List<FlowPin> ports(FlowNode node, FlowContext context, boolean output) {
        Flow inside = context.document().subflow(node.text(FLOW, ""));
        return inside == null ? List.of() : inside.ports().stream().filter(port -> port.output() == output)
                .map(port -> port(port, !output)).toList();
    }

    private static FlowPin port(Flow.Port port, boolean output) {
        FlowPin pin = port.type() == FlowType.FLOW ? FlowPin.flow(port.id(), output)
                : output ? FlowPin.out(port.id(), port.type()) : FlowPin.in(port.id(), port.type(), null);
        return pin.named(port.name());
    }

    private static List<FlowPin> letters(FlowNode node, FlowType inputs, FlowType output) {
        List<FlowPin> pins = new ArrayList<>();
        for (int i = 0; i < TYPES.get(node.type()).rows(node); i++) pins.add(FlowPin.in(letter(i), inputs, null));
        pins.add(FlowPin.out(RESULT, output));
        return pins;
    }

    static FlowType variableType(FlowNode node, FlowContext context) {
        FlowVariable variable = context.document().variable(node.text(VARIABLE, ""));
        return variable == null ? FlowType.NUMBER : variable.type();
    }

    public static List<String> options(FlowNode node) {
        String all = node.text(OPTIONS, "");
        return all.isEmpty() ? List.of() : List.of(all.split(","));
    }
}
