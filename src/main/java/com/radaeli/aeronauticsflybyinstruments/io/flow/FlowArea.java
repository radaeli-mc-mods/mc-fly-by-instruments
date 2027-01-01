package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** A frame around nodes, or a note: nothing that runs. Its id is unique among nodes, frames and notes. */
public record FlowArea(int id, int x, int y, int width, int height, String text) {
    public static final Codec<FlowArea> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(FlowArea::id),
            Codec.INT.fieldOf("x").forGetter(FlowArea::x),
            Codec.INT.fieldOf("y").forGetter(FlowArea::y),
            Codec.INT.fieldOf("w").forGetter(FlowArea::width),
            Codec.INT.fieldOf("h").forGetter(FlowArea::height),
            Codec.STRING.optionalFieldOf("text", "").forGetter(FlowArea::text)).apply(i, FlowArea::new));
}
