package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleFeed;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The live feed of one Altimeter Module or Vertical Speed Indicator, sent to the players tracking its table about ten
 * times a second while it changes, and once a second otherwise. The client smooths between samples. NaN stands for a
 * missing reading.
 *
 * @param column        origin cell of the module in its table (0-2)
 * @param status        {@link AltitudeModuleFeed.Status} ordinal
 * @param altitude      blocks, in the module's reference
 * @param verticalSpeed blocks per second, positive climbing
 * @param reference     {@code AltitudeModuleData.Reference} ordinal (sea, field, raw, agl)
 * @param alert         {@code AltitudeAlert.Phase} ordinal (off, approaching, deviation)
 * @param unit          {@code AltitudeModuleData.Unit} ordinal (blocks per second, per minute)
 */
public record AltitudeDisplayPayload(BlockPos position, int column, int row, int status, float altitude,
                                     float verticalSpeed, int reference, int selectedAltitude, int alert, int unit)
        implements CustomPacketPayload {
    public static final Type<AltitudeDisplayPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "altitude_display"));
    public static final StreamCodec<ByteBuf, AltitudeDisplayPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                ByteBufCodecs.VAR_INT.encode(buf, payload.status);
                ByteBufCodecs.FLOAT.encode(buf, payload.altitude);
                ByteBufCodecs.FLOAT.encode(buf, payload.verticalSpeed);
                ByteBufCodecs.VAR_INT.encode(buf, payload.reference);
                ByteBufCodecs.VAR_INT.encode(buf, payload.selectedAltitude);
                ByteBufCodecs.VAR_INT.encode(buf, payload.alert);
                ByteBufCodecs.VAR_INT.encode(buf, payload.unit);
            },
            buf -> new AltitudeDisplayPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf), ByteBufCodecs.FLOAT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf)));

    public AltitudeDisplayPayload {
        position = position.immutable();
    }

    public static AltitudeDisplayPayload of(BlockPos position, int column, int row, AltitudeModuleFeed.Sample sample) {
        return new AltitudeDisplayPayload(position, column, row, sample.status().ordinal(), (float) sample.altitude(),
                (float) sample.verticalSpeed(), sample.reference().ordinal(), sample.selectedAltitude(),
                sample.alert().ordinal(), sample.unit().ordinal());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
