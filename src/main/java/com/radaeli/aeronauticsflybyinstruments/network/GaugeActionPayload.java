package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** One change from the Gauge Module screen: {@code source} (with the new key) or {@code refresh}. */
public record GaugeActionPayload(BlockPos position, int column, int row, String action, String source)
        implements CustomPacketPayload {
    public static final Type<GaugeActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "gauge_action"));
    public static final StreamCodec<ByteBuf, GaugeActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, GaugeActionPayload::position,
            ByteBufCodecs.VAR_INT, GaugeActionPayload::column,
            ByteBufCodecs.VAR_INT, GaugeActionPayload::row,
            ByteBufCodecs.stringUtf8(32), GaugeActionPayload::action,
            ByteBufCodecs.stringUtf8(128), GaugeActionPayload::source,
            GaugeActionPayload::new);

    public GaugeActionPayload {
        position = position.immutable();
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
