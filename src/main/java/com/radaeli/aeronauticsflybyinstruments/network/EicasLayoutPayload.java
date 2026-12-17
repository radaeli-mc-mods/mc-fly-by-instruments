package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The complete layout of the screen mastered at {@code column}/{@code row}, the answer to a layout request. */
public record EicasLayoutPayload(BlockPos position, int column, int row, EicasScreenData layout)
        implements CustomPacketPayload {
    public static final Type<EicasLayoutPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "eicas_layout"));
    public static final StreamCodec<ByteBuf, EicasLayoutPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                EicasCodecs.LAYOUT.encode(buf, payload.layout);
            },
            buf -> new EicasLayoutPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), EicasCodecs.LAYOUT.decode(buf)));

    public EicasLayoutPayload {
        position = position.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
