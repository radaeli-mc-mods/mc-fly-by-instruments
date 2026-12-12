package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * One callout to speak from the Aural Warning Module at {@code column}/{@code row} of the table at {@code position}
 * (block coordinates, inside the sublevel when the table is on an aircraft: the client follows it). The client applies
 * {@code volume} (0-100) and {@code range} (blocks) from the player's own world position. {@code utterance} names it for
 * a later {@link CalloutStopPayload}. Sent once per utterance, only to players in range.
 */
public record CalloutPlayPayload(BlockPos position, int column, int row, String callout, int volume, int range,
                                 int utterance) implements CustomPacketPayload {
    public static final Type<CalloutPlayPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "callout_play"));
    public static final StreamCodec<ByteBuf, CalloutPlayPayload> STREAM_CODEC = StreamCodec.of(
            CalloutPlayPayload::encode, CalloutPlayPayload::decode);

    public CalloutPlayPayload {
        position = position.immutable();
    }

    private static void encode(ByteBuf buf, CalloutPlayPayload p) {
        BlockPos.STREAM_CODEC.encode(buf, p.position);
        ByteBufCodecs.VAR_INT.encode(buf, p.column);
        ByteBufCodecs.VAR_INT.encode(buf, p.row);
        ByteBufCodecs.stringUtf8(64).encode(buf, p.callout);
        ByteBufCodecs.VAR_INT.encode(buf, p.volume);
        ByteBufCodecs.VAR_INT.encode(buf, p.range);
        ByteBufCodecs.VAR_INT.encode(buf, p.utterance);
    }

    private static CalloutPlayPayload decode(ByteBuf buf) {
        return new CalloutPlayPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.stringUtf8(64).decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf));
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
