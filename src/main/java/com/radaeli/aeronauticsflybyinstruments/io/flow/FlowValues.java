package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;
import com.radaeli.aeronauticsflybyinstruments.io.device.NoReading;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Works out what the nodes give. Each output is worked out once until {@link #forget}. An input without a reading makes
 * the result one without a reading too, for the same reason; it is never taken for zero.
 */
final class FlowValues {
    private static final Pattern NUMBER = Pattern.compile("[-+]?\\d+(?:[.,]\\d+)?");

    private final FlowHost host;
    private final FlowState state;
    private final Map<FlowPlan.Step, Map<String, DeviceValue>> known = new HashMap<>();
    private long now;
    /** Looking for the screen: nothing a node remembers changes. */
    private boolean looking;

    FlowValues(FlowHost host, FlowState state) {
        this.host = host;
        this.state = state;
    }

    void begin(long tick) {
        now = tick;
        known.clear();
    }

    void forget() {
        known.clear();
    }

    void looking(boolean on) {
        looking = on;
        known.clear();
    }

    DeviceValue input(FlowPlan.Step step, String pin) {
        FlowPlan.End source = step.inputs.get(pin);
        if (source != null) return output(source.step(), source.pin());
        Object typed = step.node.params().get(pin);
        if (typed != null) return new DeviceValue(typed, null);
        FlowNodeType type = FlowNodes.of(step.type());
        if (type != null && !type.id().equals(FlowNodes.DEVICE)) {
            for (FlowPin each : type.pins().apply(step.node, NOTHING)) {
                if (!each.output() && each.id().equals(pin) && each.fallback() != null) return new DeviceValue(each.fallback(), null);
            }
        }
        return DeviceValue.none(NoReading.NOT_CONNECTED);
    }

    /** Defaults of pins do not depend on devices. */
    private static final FlowContext NOTHING = FlowContext.of(FlowDocument.EMPTY, java.util.List.of());

    DeviceValue output(FlowPlan.Step step, String pin) {
        Map<String, DeviceValue> values = known.computeIfAbsent(step, ignored -> new HashMap<>());
        DeviceValue value = values.get(pin);
        if (value == null) {
            try {
                value = work(step, pin);
            } catch (RuntimeException broken) {
                value = DeviceValue.none(NoReading.FAILED);
            }
            values.put(pin, value);
        }
        return value;
    }

    /** What a trigger looks at: its own device's channel, or its wire. */
    DeviceValue watched(FlowPlan.Step step) {
        if (step.node.device() == null) return input(step, FlowNodes.VALUE);
        return host.sample(step.node.device()).value(step.node.text(FlowNodes.CHANNEL, ""));
    }

    static Double number(DeviceValue value) {
        return value.value() instanceof Double number ? number : value.value() instanceof Boolean flag ? (flag ? 1.0 : 0.0) : null;
    }

    static Boolean flag(DeviceValue value) {
        return value.value() instanceof Boolean flag ? flag : value.value() instanceof Double number ? (Boolean) (number != 0) : null;
    }

    private static DeviceValue lacking(DeviceValue value) {
        return value.available() ? DeviceValue.none(NoReading.FAILED) : value;
    }

    private DeviceValue work(FlowPlan.Step step, String pin) {
        FlowNode node = step.node;
        return switch (step.type()) {
            case FlowNodes.DEVICE -> device(step, pin);
            case FlowNodes.INTERVAL, FlowNodes.ON_START -> DeviceValue.none(NoReading.NO_CHANNEL);
            case FlowNodes.MANAGER_REDSTONE -> DeviceValue.of((double) host.redstone());
            case FlowNodes.CROSSED, FlowNodes.RANGE, FlowNodes.SWITCHED, FlowNodes.BECAME, FlowNodes.CHANGED -> watched(step);
            case FlowNodes.CONSTANT -> constant(node);
            case FlowNodes.MATH -> math(step, setting(node, "op"));
            case FlowNodes.AGGREGATE -> aggregate(step, setting(node, "op"));
            case FlowNodes.REMAP -> remap(step);
            case FlowNodes.LIMIT -> limit(step);
            case FlowNodes.ROUND -> round(step);
            case FlowNodes.ABSOLUTE -> map(step, Math::abs);
            case FlowNodes.SIGN -> map(step, setting(node, "op").equals("sign") ? Math::signum : value -> value == 0 ? 0 : -value);
            case FlowNodes.ANGLE -> two(step, "a", "b", (a, b) -> DeviceValue.of(angle(a, b)));
            case FlowNodes.SMOOTH -> smooth(step);
            case FlowNodes.AVERAGE -> average(step);
            case FlowNodes.STOPWATCH -> {
                var memory = state.of(step.path);
                Double ticks = memory.number("ticks");
                yield pin.equals("running") ? DeviceValue.of(memory.number("running") != null)
                        : DeviceValue.of(ticks == null ? 0 : ticks / 20);
            }
            case FlowNodes.COMPARE -> compare(step);
            case FlowNodes.LOGIC -> logic(step, setting(node, "op"));
            case FlowNodes.NOT -> {
                Boolean flag = flag(input(step, FlowNodes.VALUE));
                yield flag == null ? lacking(input(step, FlowNodes.VALUE)) : DeviceValue.of(!flag);
            }
            case FlowNodes.CHOOSE -> {
                Boolean flag = flag(input(step, "if"));
                yield flag == null ? lacking(input(step, "if")) : typed(node, input(step, flag ? "yes" : "no"));
            }
            case FlowNodes.FALLBACK -> {
                DeviceValue first = input(step, FlowNodes.VALUE);
                yield typed(node, first.available() ? first : input(step, "reserve"));
            }
            case FlowNodes.REPEAT -> {
                Double index = state.of(step.path).number("index");
                yield index == null ? DeviceValue.none(NoReading.UNAVAILABLE) : DeviceValue.of(index);
            }
            case FlowNodes.GET -> host.variable(node.text(FlowNodes.VARIABLE, ""));
            case FlowNodes.TEXT_IS -> textIs(step);
            case FlowNodes.TEXT_NUMBER -> {
                DeviceValue text = input(step, FlowNodes.VALUE);
                if (!text.available()) yield text;
                Matcher found = NUMBER.matcher(text.value().toString());
                yield found.find() ? DeviceValue.of(Double.parseDouble(found.group().replace(',', '.')))
                        : DeviceValue.none(NoReading.NO_TARGET);
            }
            case FlowNodes.TEXT_JOIN -> join(step);
            default -> DeviceValue.none(NoReading.NO_CHANNEL);
        };
    }

    static String setting(FlowNode node, String name) {
        return FlowNodes.of(node.type()).param(name).text(node);
    }

    static double amount(FlowNode node, String name) {
        return FlowNodes.of(node.type()).param(name).number(node);
    }

    private DeviceValue device(FlowPlan.Step step, String pin) {
        if (step.node.device() == null) return DeviceValue.none(NoReading.OFF_NETWORK);
        Map<String, Double> questions = new HashMap<>();
        for (String name : step.inputs.keySet()) if (name.startsWith(FlowPin.INPUT)) ask(step, name, questions);
        for (String name : step.node.params().keySet()) if (name.startsWith(FlowPin.INPUT)) ask(step, name, questions);
        return host.sample(step.node.device()).with(questions).value(pin);
    }

    private void ask(FlowPlan.Step step, String pin, Map<String, Double> questions) {
        Double number = number(input(step, pin));
        // Asking for what is not known finds nothing, instead of quietly asking for the first one.
        questions.put(pin.substring(1), number == null ? Double.MAX_VALUE : number);
    }

    private static DeviceValue constant(FlowNode node) {
        Object content = node.params().get("content");
        FlowType type = FlowType.of(setting(node, FlowNodes.TYPE));
        if (type == FlowType.TEXT) return DeviceValue.of(content == null ? "" : content.toString());
        double number = 0;
        if (content instanceof Double plain) number = plain;
        else if (content != null) {
            try {
                number = Double.parseDouble(content.toString());
            } catch (NumberFormatException word) {
                number = Boolean.parseBoolean(content.toString()) ? 1 : 0;
            }
        }
        return type == FlowType.BOOL ? DeviceValue.of(number != 0) : DeviceValue.of(number);
    }

    /** A value as the type the node is set to, so that a yes chosen as a number is a 1. */
    private static DeviceValue typed(FlowNode node, DeviceValue value) {
        if (!value.available()) return value;
        return switch (FlowType.of(setting(node, FlowNodes.TYPE))) {
            case BOOL -> flag(value) == null ? lacking(value) : DeviceValue.of(flag(value));
            case TEXT -> DeviceValue.of(text(value));
            default -> number(value) == null ? lacking(value) : DeviceValue.of(number(value));
        };
    }

    private static String text(DeviceValue value) {
        return new IoValue("", "", value.value()).format();
    }

    private interface Two {
        DeviceValue of(double a, double b);
    }

    private DeviceValue two(FlowPlan.Step step, String first, String second, Two work) {
        DeviceValue a = input(step, first), b = input(step, second);
        Double x = number(a), y = number(b);
        return x == null ? lacking(a) : y == null ? lacking(b) : work.of(x, y);
    }

    private DeviceValue map(FlowPlan.Step step, DoubleUnaryOperator work) {
        DeviceValue value = input(step, FlowNodes.VALUE);
        Double number = number(value);
        return number == null ? lacking(value) : DeviceValue.of(work.applyAsDouble(number));
    }

    private DeviceValue math(FlowPlan.Step step, String op) {
        double total = 0;
        for (int i = 0; i < FlowNodes.of(step.type()).rows(step.node); i++) {
            DeviceValue value = input(step, FlowNodes.letter(i));
            Double number = number(value);
            if (number == null) return lacking(value);
            if (i == 0) {
                total = number;
                continue;
            }
            if (number == 0 && (op.equals("divide") || op.equals("modulo"))) return DeviceValue.none(NoReading.DIVISION_BY_ZERO);
            total = switch (op) {
                case "subtract" -> total - number;
                case "multiply" -> total * number;
                case "divide" -> total / number;
                // Like a clock: the remainder of a negative heading is still between 0 and 360.
                case "modulo" -> total - number * Math.floor(total / number);
                case "power" -> Math.pow(total, number);
                default -> total + number;
            };
        }
        return DeviceValue.of(total);
    }

    /** Takes the inputs that have a reading, so that one broken sensor of three does not stop the other two. */
    private DeviceValue aggregate(FlowPlan.Step step, String op) {
        double total = 0;
        int count = 0;
        DeviceValue missing = null;
        for (int i = 0; i < FlowNodes.of(step.type()).rows(step.node); i++) {
            DeviceValue value = input(step, FlowNodes.letter(i));
            Double number = number(value);
            if (number == null) {
                if (missing == null) missing = lacking(value);
                continue;
            }
            total = count == 0 ? number : switch (op) {
                case "min" -> Math.min(total, number);
                case "max" -> Math.max(total, number);
                default -> total + number;
            };
            count++;
        }
        if (count == 0) return missing;
        return DeviceValue.of(op.equals("mean") ? total / count : total);
    }

    private DeviceValue remap(FlowPlan.Step step) {
        double[] ends = new double[4];
        String[] pins = {"in_min", "in_max", "out_min", "out_max"};
        DeviceValue value = input(step, FlowNodes.VALUE);
        Double number = number(value);
        if (number == null) return lacking(value);
        for (int i = 0; i < 4; i++) {
            DeviceValue end = input(step, pins[i]);
            Double each = number(end);
            if (each == null) return lacking(end);
            ends[i] = each;
        }
        if (ends[0] == ends[1]) return DeviceValue.none(NoReading.DIVISION_BY_ZERO);
        double along = (number - ends[0]) / (ends[1] - ends[0]);
        if (setting(step.node, "clamp").equals("yes")) along = Math.clamp(along, 0, 1);
        return DeviceValue.of(ends[2] + along * (ends[3] - ends[2]));
    }

    private DeviceValue limit(FlowPlan.Step step) {
        return two(step, "min", "max", (min, max) ->
                map(step, value -> Math.max(Math.min(min, max), Math.min(Math.max(min, max), value))));
    }

    private DeviceValue round(FlowPlan.Step step) {
        double size = amount(step.node, "step");
        String op = setting(step.node, "op");
        return map(step, value -> {
            double steps = value / size;
            double whole = op.equals("down") ? Math.floor(steps + 1e-9) : op.equals("up") ? Math.ceil(steps - 1e-9) : Math.floor(steps + 0.5);
            return Math.round(whole * size * 1e6) / 1e6;
        });
    }

    /** From b to a the short way around, over -180 up to 180. */
    static double angle(double a, double b) {
        double turn = (a - b) % 360;
        return turn > 180 ? turn - 360 : turn <= -180 ? turn + 360 : turn;
    }

    private DeviceValue smooth(FlowPlan.Step step) {
        DeviceValue value = input(step, FlowNodes.VALUE), limit = input(step, "rate");
        Double target = number(value), rate = number(limit);
        if (target == null) return lacking(value);
        if (rate == null) return lacking(limit);
        var memory = state.of(step.path);
        Double last = memory.number(FlowNodes.VALUE);
        if (last == null) last = target;
        if (looking) return DeviceValue.of(last);
        long elapsed = memory.at < 0 ? 0 : now - memory.at;
        double most = Math.abs(rate) * elapsed / 20;
        double next = last + Math.clamp(target - last, -most, most);
        memory.at = now;
        memory.put(FlowNodes.VALUE, next);
        return DeviceValue.of(next);
    }

    private DeviceValue average(FlowPlan.Step step) {
        DeviceValue value = input(step, FlowNodes.VALUE);
        Double number = number(value);
        var samples = state.of(step.path).samples;
        if (!looking) {
            long oldest = now - (long) amount(step.node, "window");
            for (Iterator<double[]> i = samples.iterator(); i.hasNext() && i.next()[0] <= oldest; ) i.remove();
            if (number != null && (samples.isEmpty() || samples.getLast()[0] != now)) samples.add(new double[]{now, number});
        }
        if (samples.isEmpty()) return number == null ? lacking(value) : value;
        return DeviceValue.of(samples.stream().mapToDouble(sample -> sample[1]).average().orElse(0));
    }

    private DeviceValue compare(FlowPlan.Step step) {
        double tolerance = amount(step.node, "tolerance");
        String op = setting(step.node, "op");
        return two(step, "a", "b", (a, b) -> switch (op) {
            case "greater" -> DeviceValue.of(a > b + tolerance);
            case "greater_equal" -> DeviceValue.of(a >= b - tolerance);
            case "less" -> DeviceValue.of(a < b - tolerance);
            case "less_equal" -> DeviceValue.of(a <= b + tolerance);
            case "equal" -> DeviceValue.of(Math.abs(a - b) <= tolerance);
            case "different" -> DeviceValue.of(Math.abs(a - b) > tolerance);
            default -> {
                DeviceValue end = input(step, "c");
                Double c = number(end);
                yield c == null ? lacking(end)
                        : DeviceValue.of(a >= Math.min(b, c) - tolerance && a <= Math.max(b, c) + tolerance);
            }
        });
    }

    /** An And with a No is a no, and an Or with a Yes a yes, even when another input has no reading. */
    private DeviceValue logic(FlowPlan.Step step, String op) {
        int yes = 0, no = 0;
        DeviceValue missing = null;
        for (int i = 0; i < FlowNodes.of(step.type()).rows(step.node); i++) {
            DeviceValue value = input(step, FlowNodes.letter(i));
            Boolean flag = flag(value);
            if (flag == null) missing = missing == null ? lacking(value) : missing;
            else if (flag) yes++;
            else no++;
        }
        if (op.equals("and") && no > 0) return DeviceValue.of(false);
        if (op.equals("or") && yes > 0) return DeviceValue.of(true);
        if (missing != null) return missing;
        return DeviceValue.of(op.equals("and") || op.equals("xor") && yes % 2 == 1);
    }

    private DeviceValue textIs(FlowPlan.Step step) {
        DeviceValue value = input(step, FlowNodes.VALUE);
        if (!value.available()) return value;
        String text = value.value().toString(), op = setting(step.node, "op");
        for (String each : setting(step.node, "content").split(",")) {
            String wanted = each.strip();
            if (wanted.isEmpty()) continue;
            boolean found = switch (op) {
                case "contains" -> text.toLowerCase(java.util.Locale.ROOT).contains(wanted.toLowerCase(java.util.Locale.ROOT));
                case "starts" -> text.toLowerCase(java.util.Locale.ROOT).startsWith(wanted.toLowerCase(java.util.Locale.ROOT));
                default -> wanted.startsWith("#") ? host.tagged(text, wanted.substring(1))
                        : text.equalsIgnoreCase(wanted) || text.equals("minecraft:" + wanted);
            };
            if (found) return DeviceValue.of(true);
        }
        return DeviceValue.of(false);
    }

    private DeviceValue join(FlowPlan.Step step) {
        String text = setting(step.node, "content");
        int decimals = (int) amount(step.node, "decimals");
        for (int i = 0; i < FlowNodes.of(step.type()).rows(step.node); i++) {
            DeviceValue value = input(step, FlowNodes.letter(i));
            String shown = !value.available() ? "--" : value.value() instanceof Double number
                    ? String.format(java.util.Locale.ROOT, "%." + decimals + "f", number) : value.value().toString();
            text = text.replace("{" + FlowNodes.letter(i) + "}", shown);
        }
        return DeviceValue.of(text);
    }
}
