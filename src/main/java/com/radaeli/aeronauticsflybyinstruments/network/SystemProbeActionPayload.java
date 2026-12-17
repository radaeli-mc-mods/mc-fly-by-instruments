package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * One change from the System Probe screen: {@code label} (with {@code text}), {@code mode} ({@code text}: auto, fluid
 * energy or items), {@code filter} ({@code text}: up to 9 item ids joined by commas), {@code thresholds} ({@code first} caution, {@code second} warning), {@code inverted} ({@code first} 0
 * or 1) or {@code refresh}.
 */
public record SystemProbeActionPayload(BlockPos position, String action, String text, int first, int second)
        implements CustomPacketPayload {
    public static final Type<SystemProbeActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "system_probe_action"));
    public static final StreamCodec<ByteBuf, SystemProbeActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SystemProbeActionPayload::position,
            ByteBufCodecs.stringUtf8(32), SystemProbeActionPayload::action,
            ByteBufCodecs.stringUtf8(512), SystemProbeActionPayload::text,
            ByteBufCodecs.VAR_INT, SystemProbeActionPayload::first,
            ByteBufCodecs.VAR_INT, SystemProbeActionPayload::second,
            SystemProbeActionPayload::new);

    public SystemProbeActionPayload {
        position = position.immutable();
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
