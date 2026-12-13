package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

/**
 * One change from the Navigation Display screen. {@code action} is {@code mode} (value 0 rose, 1 map),
 * {@code orientation} (0 heading up, 1 north up), {@code range} (blocks), {@code cdi} (blocks per dot),
 * {@code fms} (the FMS to follow in {@code fms}, empty for the first one found), {@code display_auto},
 * {@code display_day}, {@code display_night} or {@code refresh}. The token is the one the screen payload carried:
 * it proves the screen was opened on this module installation and not on a module that was removed and replaced
 * since.
 */
public record NavDisplayActionPayload(BlockPos position, int column, int row, UUID interactionToken, String action,
                                      int value, Optional<UUID> fms) implements CustomPacketPayload {
    public static final Type<NavDisplayActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "nav_display_action"));
    public static final StreamCodec<ByteBuf, NavDisplayActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                UUIDUtil.STREAM_CODEC.encode(buf, payload.interactionToken);
                ByteBufCodecs.stringUtf8(32).encode(buf, payload.action);
                ByteBufCodecs.VAR_INT.encode(buf, payload.value);
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).encode(buf, payload.fms);
            },
            buf -> new NavDisplayActionPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), UUIDUtil.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.stringUtf8(32).decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).decode(buf)));

    public NavDisplayActionPayload {
        position = position.immutable();
        fms = fms == null ? Optional.empty() : fms;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
