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
 * One change from the Altimeter Module / Vertical Speed Indicator screen. {@code action} is {@code reference} (value
 * 0 sea level, 1 field, 2 raw), {@code field_elevation} (a Y), {@code field_here} (the field becomes the aircraft's
 * current Y: zero on the runway; the value is ignored), {@code selected_altitude} (blocks, in the module's
 * reference), {@code alert} (0 off, 1 on), {@code unit} (0 blocks per second, 1 per minute), {@code display_auto},
 * {@code display_day}, {@code display_night} or {@code refresh}. The token is the one the screen payload carried: it
 * proves the screen was opened on this module installation and not on a module that was removed and replaced since.
 */
public record AltitudeModuleActionPayload(BlockPos position, int column, int row, UUID interactionToken,
                                          String action, int value) implements CustomPacketPayload {
    public static final Type<AltitudeModuleActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "altitude_module_action"));
    public static final StreamCodec<ByteBuf, AltitudeModuleActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                UUIDUtil.STREAM_CODEC.encode(buf, payload.interactionToken);
                ByteBufCodecs.stringUtf8(32).encode(buf, payload.action);
                ByteBufCodecs.VAR_INT.encode(buf, payload.value);
            },
            buf -> new AltitudeModuleActionPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), UUIDUtil.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.stringUtf8(32).decode(buf), ByteBufCodecs.VAR_INT.decode(buf)));

    public AltitudeModuleActionPayload {
        position = position.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
