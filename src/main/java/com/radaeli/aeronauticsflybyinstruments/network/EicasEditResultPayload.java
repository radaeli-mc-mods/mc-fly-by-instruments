package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's answer to an {@link EicasEditPayload}: the layout it stored (revision moved), or the reason it
 * refused, with the layout it still holds.
 *
 * @param accepted whether the edit was stored
 * @param reason   why not, empty when accepted (a validation message, or {@code reach}, {@code token}, {@code screen})
 * @param layout   the layout the server holds now
 */
public record EicasEditResultPayload(BlockPos position, int column, int row, boolean accepted, String reason,
                                     EicasScreenData layout) implements CustomPacketPayload {
    public static final Type<EicasEditResultPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "eicas_edit_result"));
    public static final StreamCodec<ByteBuf, EicasEditResultPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                ByteBufCodecs.BOOL.encode(buf, payload.accepted);
                ByteBufCodecs.stringUtf8(160).encode(buf, payload.reason);
                EicasCodecs.LAYOUT.encode(buf, payload.layout);
            },
            buf -> new EicasEditResultPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.stringUtf8(160).decode(buf), EicasCodecs.LAYOUT.decode(buf)));

    public EicasEditResultPayload {
        position = position.immutable();
        reason = reason == null ? "" : reason;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
