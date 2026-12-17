package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * System Probe screen state, sent when it opens and after each change.
 *
 * @param label          the player's label ({@code ""} for the default)
 * @param effectiveLabel what the alert is called now
 * @param status         {@code ok}, {@code no_target} or {@code unavailable}
 * @param kind           {@code fluid}, {@code energy}, {@code items} or {@code none}
 * @param severity       0, 2 or 3 by the probe's own thresholds
 * @param filter         the item ids the items mode counts, joined by commas (empty: every item)
 */
public record SystemProbeScreenPayload(BlockPos position, String label, String effectiveLabel, String mode,
                                       int caution, int warning, boolean inverted, String status, String kind,
                                       long amount, long capacity, int severity, int redstone,
                                       String filter)
        implements CustomPacketPayload {
    public static final Type<SystemProbeScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "system_probe_screen"));
    public static final StreamCodec<ByteBuf, SystemProbeScreenPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                BlockPos.STREAM_CODEC.encode(buf, p.position);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.label);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.effectiveLabel);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.mode);
                ByteBufCodecs.VAR_INT.encode(buf, p.caution);
                ByteBufCodecs.VAR_INT.encode(buf, p.warning);
                ByteBufCodecs.BOOL.encode(buf, p.inverted);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.status);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.kind);
                ByteBufCodecs.VAR_LONG.encode(buf, p.amount);
                ByteBufCodecs.VAR_LONG.encode(buf, p.capacity);
                ByteBufCodecs.VAR_INT.encode(buf, p.severity);
                ByteBufCodecs.VAR_INT.encode(buf, p.redstone);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.filter);
            },
            buf -> new SystemProbeScreenPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_LONG.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf)));

    public SystemProbeScreenPayload {
        position = position.immutable();
    }

    public java.util.List<String> filterIds() {
        return filter.isEmpty() ? java.util.List.of() : java.util.List.of(filter.split(","));
    }

    public double ratio() {
        return status.equals("ok") && capacity > 0 ? Math.min(1.0, (double) amount / capacity) : Double.NaN;
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
