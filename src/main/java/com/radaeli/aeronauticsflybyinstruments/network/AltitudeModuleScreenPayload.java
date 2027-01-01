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
 * Server state of one Altimeter Module or Vertical Speed Indicator for its screen, sent when it opens and after each
 * change. {@code position} is the table that owns the module and {@code column}/{@code row} its origin cell in that
 * table.
 *
 * @param kind             {@code altimeter} or {@code vsi}
 * @param status           {@code ok} or {@code no_data} (no altitude)
 * @param attitude         state of the link to the sensor read (Attitude Reference Unit, Radar Altimeter in {@code agl}): {@code ok}, {@code no_network}, {@code none},
 *                         {@code other_vessel} or {@code stale}
 * @param altitude         blocks in the module's reference, NaN without one
 * @param verticalSpeed    blocks per second, positive climbing, NaN without one
 * @param reference        {@code sea}, {@code field}, {@code raw} or {@code agl}
 * @param fieldElevation   the Y the {@code field} reference counts from
 * @param selectedAltitude the altitude bug, in the module's reference
 * @param alertEnabled     whether the altitude alert is on
 * @param alert            {@code off}, {@code approaching} or {@code deviation}
 * @param unit             {@code bps} (blocks per second) or {@code bpm} (blocks per minute)
 * @param displayMode      {@code auto}, {@code day} or {@code night}
 * @param variant          the module's visual variant; {@code position}/{@code column}/{@code row} and
 *                         {@code interactionToken} are what SetModuleVariantPayload addresses
 */
public record AltitudeModuleScreenPayload(BlockPos position, int column, int row, UUID interactionToken, String kind,
                                          String status, String attitude, double altitude, double verticalSpeed,
                                          String reference, int fieldElevation, int selectedAltitude,
                                          boolean alertEnabled, String alert, String unit, String displayMode,
                                          String variant) implements CustomPacketPayload {
    public static final Type<AltitudeModuleScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "altitude_module_screen"));
    public static final StreamCodec<ByteBuf, AltitudeModuleScreenPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                UUIDUtil.STREAM_CODEC.encode(buf, payload.interactionToken);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.kind);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.status);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.attitude);
                ByteBufCodecs.DOUBLE.encode(buf, payload.altitude);
                ByteBufCodecs.DOUBLE.encode(buf, payload.verticalSpeed);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.reference);
                ByteBufCodecs.VAR_INT.encode(buf, payload.fieldElevation);
                ByteBufCodecs.VAR_INT.encode(buf, payload.selectedAltitude);
                ByteBufCodecs.BOOL.encode(buf, payload.alertEnabled);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.alert);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.unit);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.displayMode);
                ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).encode(buf, payload.variant);
            },
            buf -> new AltitudeModuleScreenPayload(BlockPos.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    UUIDUtil.STREAM_CODEC.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf), ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).decode(buf)));

    public AltitudeModuleScreenPayload {
        position = position.immutable();
        variant = variant == null || variant.isEmpty() ? ModuleVariants.DEFAULT : variant;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
