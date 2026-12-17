package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Server state of one Turn Coordinator for its screen, sent when it opens and after each change. {@code position} is
 * the table that owns the module and {@code column}/{@code row} its origin cell in that table.
 *
 * @param status       {@code ok}, {@code degraded} (the unit's nose is near the vertical: slip only) or {@code no_data}
 * @param attitude     state of the Attitude Reference Unit link: {@code ok}, {@code no_network}, {@code none},
 *                     {@code other_vessel} or {@code stale}
 * @param turnRate     degrees per second, positive turning right, NaN without one
 * @param slip         degrees, positive when the lateral force points right, NaN without one
 * @param standardRate the standard rate, degrees per second
 * @param displayMode  {@code auto}, {@code day} or {@code night}
 * @param variant      the module's visual variant; {@code position}/{@code column}/{@code row} and
 *                     {@code interactionToken} are what SetModuleVariantPayload addresses
 */
public record TurnCoordinatorScreenPayload(BlockPos position, int column, int row, UUID interactionToken,
                                           String status, String attitude, double turnRate, double slip,
                                           double standardRate, String displayMode, String variant)
        implements CustomPacketPayload {
    public static final Type<TurnCoordinatorScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "turn_coordinator_screen"));
    public static final StreamCodec<ByteBuf, TurnCoordinatorScreenPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                UUIDUtil.STREAM_CODEC.encode(buf, payload.interactionToken);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.status);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.attitude);
                ByteBufCodecs.DOUBLE.encode(buf, payload.turnRate);
                ByteBufCodecs.DOUBLE.encode(buf, payload.slip);
                ByteBufCodecs.DOUBLE.encode(buf, payload.standardRate);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.displayMode);
                ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).encode(buf, payload.variant);
            },
            buf -> new TurnCoordinatorScreenPayload(BlockPos.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    UUIDUtil.STREAM_CODEC.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf), ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).decode(buf)));

    public TurnCoordinatorScreenPayload {
        position = position.immutable();
        variant = variant == null || variant.isEmpty() ? ModuleVariants.DEFAULT : variant;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
