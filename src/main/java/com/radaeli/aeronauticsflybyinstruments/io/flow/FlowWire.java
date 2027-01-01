package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

/** A connection, from an output to an input. Pins go by name, so a new pin never breaks a saved flow. */
public record FlowWire(int from, String out, int to, String in) {
    /** {@code 2:percent>3:value}. Pin names never hold a {@code >}. */
    public static final Codec<FlowWire> CODEC = Codec.STRING.comapFlatMap(FlowWire::parse, FlowWire::toString);

    private static DataResult<FlowWire> parse(String text) {
        String[] ends = text.split(">", 2);
        if (ends.length == 2) {
            String[] from = ends[0].split(":", 2), to = ends[1].split(":", 2);
            try {
                if (from.length == 2 && to.length == 2) {
                    return DataResult.success(new FlowWire(Integer.parseInt(from[0]), from[1], Integer.parseInt(to[0]), to[1]));
                }
            } catch (NumberFormatException ignored) {
                // Reported below.
            }
        }
        return DataResult.error(() -> "Not a wire: " + text);
    }

    @Override
    public String toString() {
        return from + ":" + out + ">" + to + ":" + in;
    }
}
