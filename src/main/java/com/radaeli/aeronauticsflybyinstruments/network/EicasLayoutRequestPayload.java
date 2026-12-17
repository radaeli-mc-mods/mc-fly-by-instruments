package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A client asks for the layout of a screen whose revision it does not hold. The server answers at most once a second. */
public record EicasLayoutRequestPayload(BlockPos position, int column, int row, int revision)
        implements CustomPacketPayload {
    public static final Type<EicasLayoutRequestPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "eicas_layout_request"));
    public static final StreamCodec<ByteBuf, EicasLayoutRequestPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                ByteBufCodecs.VAR_INT.encode(buf, payload.revision);
            },
            buf -> new EicasLayoutRequestPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf)));

    public EicasLayoutRequestPayload {
        position = position.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
