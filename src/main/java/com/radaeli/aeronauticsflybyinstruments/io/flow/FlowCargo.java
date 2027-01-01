package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import javax.annotation.Nullable;

/** The flows an I/O Manager carries as an item. */
public record FlowCargo(FlowDocument applied, FlowDocument draft) {
    /** Most bytes an item holds: it is sent along with every inventory it is in. */
    private static final int MAX_BYTES = 256 * 1024;
    public static final Codec<FlowCargo> CODEC = RecordCodecBuilder.create(i -> i.group(
            FlowDocument.CODEC.fieldOf("applied").forGetter(FlowCargo::applied),
            FlowDocument.CODEC.fieldOf("draft").forGetter(FlowCargo::draft)).apply(i, FlowCargo::new));
    public static final StreamCodec<ByteBuf, FlowCargo> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** Null when there is nothing to carry. Without room for both, the draft stays behind. */
    @Nullable
    static FlowCargo of(FlowDocument applied, FlowDocument draft) {
        if (applied.isEmpty() && draft.isEmpty()) return null;
        var both = new FlowCargo(applied, draft);
        if (both.bytes() <= MAX_BYTES) return both;
        var alone = new FlowCargo(applied, applied);
        return alone.bytes() <= MAX_BYTES ? alone : null;
    }

    private int bytes() {
        return CODEC.encodeStart(NbtOps.INSTANCE, this).result().map(tag -> tag.sizeInBytes()).orElse(Integer.MAX_VALUE);
    }

    public int nodes() {
        return applied.isEmpty() ? draft.nodeCount() : applied.nodeCount();
    }
}
