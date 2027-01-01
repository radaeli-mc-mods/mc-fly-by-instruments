package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import javax.annotation.Nullable;

/**
 * A node of a flow. Its type is a word, so a node of a newer version is kept as it is.
 *
 * @param params numbers and texts by name. A name starting with {@link #VIEW} only changes how the node looks. An input
 *               without a wire takes the param with the name of its pin
 * @param seen   pins in use the last time the device was there, so they can be drawn without it
 */
public record FlowNode(int id, String type, int x, int y, Map<String, Object> params, @Nullable FlowDevice device,
                       List<Seen> seen) {
    public static final String VIEW = "_";
    /** The name the player gave the node. */
    public static final String TITLE = "_title";

    /** A pin as text: {@code >percent:number} for an output, {@code <redstone:number} for an input. */
    public record Seen(String pin, boolean output, FlowType type) {
        private static final Codec<Seen> CODEC = Codec.STRING.xmap(Seen::parse, Seen::format);

        private static Seen parse(String text) {
            int colon = text.lastIndexOf(':');
            return new Seen(text.substring(Math.min(1, text.length()), Math.max(Math.min(1, text.length()), colon < 0 ? text.length() : colon)),
                    text.startsWith(">"), FlowType.of(text.substring(colon + 1)));
        }

        private String format() {
            return (output ? ">" : "<") + pin + ":" + type.id();
        }
    }

    private static final Codec<Object> VALUE = Codec.either(Codec.DOUBLE, Codec.STRING).xmap(
            either -> either.map(number -> (Object) number, text -> text),
            value -> value instanceof Double number ? Either.left(number) : Either.right(value.toString()));

    public static final Codec<FlowNode> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(FlowNode::id),
            Codec.STRING.fieldOf("type").forGetter(FlowNode::type),
            Codec.INT.fieldOf("x").forGetter(FlowNode::x),
            Codec.INT.fieldOf("y").forGetter(FlowNode::y),
            Codec.unboundedMap(Codec.STRING, VALUE).optionalFieldOf("params", Map.of()).forGetter(FlowNode::params),
            FlowDevice.CODEC.optionalFieldOf("device").forGetter(node -> Optional.ofNullable(node.device)),
            Seen.CODEC.listOf().optionalFieldOf("seen", List.of()).forGetter(FlowNode::seen)
    ).apply(i, (id, type, x, y, params, device, seen) -> new FlowNode(id, type, x, y, params, device.orElse(null), seen)));

    public FlowNode {
        params = Collections.unmodifiableMap(new TreeMap<>(params));
        seen = List.copyOf(seen);
    }

    public FlowNode(int id, String type, int x, int y) {
        this(id, type, x, y, Map.of(), null, List.of());
    }

    public FlowNode at(int newX, int newY) {
        return new FlowNode(id, type, newX, newY, params, device, seen);
    }

    public FlowNode withId(int newId) {
        return new FlowNode(newId, type, x, y, params, device, seen);
    }

    /** A null value takes the param away. */
    public FlowNode with(String name, @Nullable Object value) {
        Map<String, Object> changed = new TreeMap<>(params);
        if (value == null) changed.remove(name);
        else changed.put(name, value instanceof Number number ? (Object) number.doubleValue() : value.toString());
        return new FlowNode(id, type, x, y, changed, device, seen);
    }

    public FlowNode withDevice(@Nullable FlowDevice changed) {
        return new FlowNode(id, type, x, y, params, changed, seen);
    }

    public FlowNode withSeen(List<Seen> pins) {
        return new FlowNode(id, type, x, y, params, device, pins);
    }

    public double number(String name, double otherwise) {
        return params.get(name) instanceof Double number && Double.isFinite(number) ? number : otherwise;
    }

    public String text(String name, String otherwise) {
        return params.get(name) instanceof String text ? text : otherwise;
    }

    /** Whether both run the same, wherever they are on screen. */
    public boolean runsLike(FlowNode other) {
        return type.equals(other.type) && run(params).equals(run(other.params))
                && (device == null ? other.device == null : other.device != null && device.ref().id().equals(other.device.ref().id()));
    }

    private static Map<String, Object> run(Map<String, Object> params) {
        Map<String, Object> result = new TreeMap<>(params);
        result.keySet().removeIf(name -> name.startsWith(VIEW));
        return result;
    }
}
