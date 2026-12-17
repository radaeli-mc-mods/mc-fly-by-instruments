package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * One change from the Turn Coordinator screen. {@code action} is {@code standard_rate} (the value is the rate in tenths
 * of a degree per second: 30 is 3.0), {@code display_auto}, {@code display_day}, {@code display_night} or
 * {@code refresh}. The token is the one the screen payload carried: it proves the screen was opened on this module
 * installation and not on a module that was removed and replaced since.
 */
public record TurnCoordinatorActionPayload(BlockPos position, int column, int row, UUID interactionToken,
                                           String action, int value) implements CustomPacketPayload {
    public static final Type<TurnCoordinatorActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "turn_coordinator_action"));
    public static final StreamCodec<ByteBuf, TurnCoordinatorActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                UUIDUtil.STREAM_CODEC.encode(buf, payload.interactionToken);
                ByteBufCodecs.stringUtf8(32).encode(buf, payload.action);
                ByteBufCodecs.VAR_INT.encode(buf, payload.value);
            },
            buf -> new TurnCoordinatorActionPayload(BlockPos.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    UUIDUtil.STREAM_CODEC.decode(buf), ByteBufCodecs.stringUtf8(32).decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf)));

    public TurnCoordinatorActionPayload {
        position = position.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
