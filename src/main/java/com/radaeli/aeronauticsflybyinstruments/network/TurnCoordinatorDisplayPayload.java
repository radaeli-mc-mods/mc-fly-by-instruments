package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorFeed;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The live feed of one Turn Coordinator, sent to the players tracking its table about ten times a second while it
 * changes, and once a second otherwise. The client smooths between samples. NaN stands for a missing reading.
 *
 * @param column       origin cell of the module in its table (0-2)
 * @param status       {@link TurnCoordinatorFeed.Status} ordinal
 * @param turnRate     degrees per second, positive turning right
 * @param slip         degrees, positive when the lateral force points right (ball to the left)
 * @param standardRate the module's standard rate, degrees per second
 */
public record TurnCoordinatorDisplayPayload(BlockPos position, int column, int row, int status, float turnRate,
                                            float slip, float standardRate) implements CustomPacketPayload {
    public static final Type<TurnCoordinatorDisplayPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "turn_coordinator_display"));
    public static final StreamCodec<ByteBuf, TurnCoordinatorDisplayPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                ByteBufCodecs.VAR_INT.encode(buf, payload.status);
                ByteBufCodecs.FLOAT.encode(buf, payload.turnRate);
                ByteBufCodecs.FLOAT.encode(buf, payload.slip);
                ByteBufCodecs.FLOAT.encode(buf, payload.standardRate);
            },
            buf -> new TurnCoordinatorDisplayPayload(BlockPos.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf), ByteBufCodecs.FLOAT.decode(buf)));

    public TurnCoordinatorDisplayPayload {
        position = position.immutable();
    }

    public static TurnCoordinatorDisplayPayload of(BlockPos position, int column, int row,
                                                   TurnCoordinatorFeed.Sample sample) {
        return new TurnCoordinatorDisplayPayload(position, column, row, sample.status().ordinal(),
                (float) sample.turnRate(), (float) sample.slip(), (float) sample.standardRate());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
