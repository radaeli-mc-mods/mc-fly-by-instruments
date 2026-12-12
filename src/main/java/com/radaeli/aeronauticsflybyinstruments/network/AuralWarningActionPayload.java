package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * One change from the Aural Warning Module screen: {@code volume}, {@code range} and {@code minimums} (new value),
 * {@code mark} (the height to toggle), {@code minimums_dial}, {@code gpws}, {@code bank_angle} and {@code systems}
 * (0 off, 1 on), or {@code test} (speak a sample from this module).
 */
public record AuralWarningActionPayload(BlockPos position, int column, int row, String action, int value)
        implements CustomPacketPayload {
    public static final Type<AuralWarningActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "aural_warning_action"));
    public static final StreamCodec<ByteBuf, AuralWarningActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, AuralWarningActionPayload::position,
            ByteBufCodecs.VAR_INT, AuralWarningActionPayload::column,
            ByteBufCodecs.VAR_INT, AuralWarningActionPayload::row,
            ByteBufCodecs.stringUtf8(32), AuralWarningActionPayload::action,
            ByteBufCodecs.VAR_INT, AuralWarningActionPayload::value,
            AuralWarningActionPayload::new);

    public AuralWarningActionPayload {
        position = position.immutable();
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
