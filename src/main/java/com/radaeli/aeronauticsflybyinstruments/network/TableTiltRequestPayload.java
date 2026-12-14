package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The tilt the screen asks for the panel carried by the holder at {@code holder}: the disc vector in degrees. */
public record TableTiltRequestPayload(BlockPos holder, int x, int y) implements CustomPacketPayload {
    public static final Type<TableTiltRequestPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "table_tilt_request"));
    public static final StreamCodec<ByteBuf, TableTiltRequestPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TableTiltRequestPayload::holder,
            ByteBufCodecs.VAR_INT, TableTiltRequestPayload::x,
            ByteBufCodecs.VAR_INT, TableTiltRequestPayload::y,
            TableTiltRequestPayload::new);

    public TableTiltRequestPayload {
        holder = holder.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
