package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** An earlier state of the document. {@code time} is in milliseconds since 1970. */
public record FlowSnapshot(boolean applied, long time, String player, FlowDocument document) {
    public static final Codec<FlowSnapshot> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("applied").forGetter(FlowSnapshot::applied),
            Codec.LONG.fieldOf("time").forGetter(FlowSnapshot::time),
            Codec.STRING.fieldOf("player").forGetter(FlowSnapshot::player),
            FlowDocument.CODEC.fieldOf("document").forGetter(FlowSnapshot::document)).apply(i, FlowSnapshot::new));
}
