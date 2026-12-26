package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The open I/O Manager screen asking for the ports again. */
public record IoManagerRefreshPayload(BlockPos position) implements CustomPacketPayload {
    public static final Type<IoManagerRefreshPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "io_manager_refresh"));
    public static final StreamCodec<ByteBuf, IoManagerRefreshPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, IoManagerRefreshPayload::position, IoManagerRefreshPayload::new);

    public IoManagerRefreshPayload {
        position = position.immutable();
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
