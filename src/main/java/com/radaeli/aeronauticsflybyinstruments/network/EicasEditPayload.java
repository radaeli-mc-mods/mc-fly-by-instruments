package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * "Apply" of the editor: the whole layout of the screen mastered at {@code column}/{@code row}. The server checks the
 * reach, the token of the screen payload the editor was opened with and {@code EicasScreenData.validate}, then answers
 * with an {@link EicasEditResultPayload}.
 */
public record EicasEditPayload(BlockPos position, int column, int row, UUID token, EicasScreenData layout)
        implements CustomPacketPayload {
    public static final Type<EicasEditPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "eicas_edit"));
    public static final StreamCodec<ByteBuf, EicasEditPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                UUIDUtil.STREAM_CODEC.encode(buf, payload.token);
                EicasCodecs.LAYOUT.encode(buf, payload.layout);
            },
            buf -> new EicasEditPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), UUIDUtil.STREAM_CODEC.decode(buf),
                    EicasCodecs.LAYOUT.decode(buf)));

    public EicasEditPayload {
        position = position.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
