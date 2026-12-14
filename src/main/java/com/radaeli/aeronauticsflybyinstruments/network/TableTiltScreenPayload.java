package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Opens (or answers) the tilt screen of the Table Holder at {@code holder}: the steepest tilt the server allows and,
 * after a request, its verdict ({@code PanelTiltCheck.Result} id; empty when the screen just opens).
 */
public record TableTiltScreenPayload(BlockPos holder, int maxDegrees, String outcome) implements CustomPacketPayload {
    public static final Type<TableTiltScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "table_tilt_screen"));
    public static final StreamCodec<ByteBuf, TableTiltScreenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TableTiltScreenPayload::holder,
            ByteBufCodecs.VAR_INT, TableTiltScreenPayload::maxDegrees,
            ByteBufCodecs.stringUtf8(32), TableTiltScreenPayload::outcome,
            TableTiltScreenPayload::new);

    public TableTiltScreenPayload {
        holder = holder.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
