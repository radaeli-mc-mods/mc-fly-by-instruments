package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * One change from the I/O Port screen: {@code name} ({@code text}), {@code label} ({@code channel}, {@code text}),
 * {@code enabled} ({@code value} 0 or 1), {@code manual} or {@code safe} ({@code value} 0..15), {@code owner} (1 takes the output over, 0 gives it back),
 * {@code direct} and {@code assembly} (0 or 1), {@code link} ({@code text} two item ids with a space between,
 * {@code -} for an empty slot), or
 * {@code refresh}.
 */
public record IoPortActionPayload(BlockPos position, String action, String channel, String text, int value)
        implements CustomPacketPayload {
    public static final Type<IoPortActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "io_port_action"));
    public static final StreamCodec<ByteBuf, IoPortActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, IoPortActionPayload::position,
            ByteBufCodecs.stringUtf8(16), IoPortActionPayload::action,
            ByteBufCodecs.stringUtf8(64), IoPortActionPayload::channel,
            ByteBufCodecs.stringUtf8(256), IoPortActionPayload::text,
            ByteBufCodecs.VAR_INT, IoPortActionPayload::value,
            IoPortActionPayload::new);

    public IoPortActionPayload {
        position = position.immutable();
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
