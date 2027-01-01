package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;

/** A value the flows of a Manager share, kept through reloads. {@code initial} is text whatever the type. */
public record FlowVariable(String id, String name, FlowType type, String initial) {
    public static final Codec<FlowVariable> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(FlowVariable::id),
            Codec.STRING.fieldOf("name").forGetter(FlowVariable::name),
            Codec.STRING.xmap(FlowType::of, FlowType::id).fieldOf("type").forGetter(FlowVariable::type),
            Codec.STRING.optionalFieldOf("initial", "").forGetter(FlowVariable::initial)).apply(i, FlowVariable::new));

    public DeviceValue start() {
        return parse(initial);
    }

    /** A text as a value of this type; what does not read as a number is zero. */
    public DeviceValue parse(String text) {
        return switch (type) {
            case BOOL -> DeviceValue.of(Boolean.parseBoolean(text) || text.equals("1"));
            case NUMBER -> {
                try {
                    yield DeviceValue.of(Double.parseDouble(text.strip().replace(',', '.')));
                } catch (NumberFormatException blank) {
                    yield DeviceValue.of(0.0);
                }
            }
            default -> DeviceValue.of(text);
        };
    }

    /** The value as this type holds it, or null when it cannot. */
    public Object accept(Object value) {
        return switch (type) {
            case BOOL -> value instanceof Double number ? (Object) (number != 0) : value instanceof Boolean ? value : null;
            case NUMBER -> value instanceof Boolean flag ? (Object) (flag ? 1.0 : 0.0)
                    : value instanceof Double number && Double.isFinite(number) ? value : null;
            default -> value.toString();
        };
    }
}
