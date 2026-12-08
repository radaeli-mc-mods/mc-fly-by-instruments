package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Gauge Module screen state: the table that holds it, its origin cell, what it follows ({@code source}, a
 * {@link GaugeModuleLogic} key), what it shows, the sources it may follow and its visual {@code variant}.
 * A gauge has no per-module token: {@link SetModuleVariantPayload} for it is checked against the table's own.
 */
public record GaugeScreenPayload(BlockPos position, int column, int row, String source,
                                 List<GaugeModuleLogic.Option> options, GaugeModuleLogic.Display display,
                                 String variant, java.util.UUID moduleToken)
        implements CustomPacketPayload {
    public static final Type<GaugeScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "gauge_screen"));
    public static final StreamCodec<ByteBuf, GaugeScreenPayload> STREAM_CODEC = StreamCodec.of(
            GaugeScreenPayload::encode, GaugeScreenPayload::decode);
    private static final int MAX_OPTIONS = 64;

    public GaugeScreenPayload(BlockPos position, int column, int row, String source,
                              List<GaugeModuleLogic.Option> options, GaugeModuleLogic.Display display) {
        this(position, column, row, source, options, display, ModuleVariants.DEFAULT, new java.util.UUID(0, 0));
    }

    public GaugeScreenPayload {
        position = position.immutable();
        source = source == null ? "" : source;
        options = List.copyOf(options);
        variant = variant == null || variant.isEmpty() ? ModuleVariants.DEFAULT : variant;
        moduleToken = moduleToken == null ? new java.util.UUID(0, 0) : moduleToken;
    }

    private static void encode(ByteBuf buf, GaugeScreenPayload p) {
        BlockPos.STREAM_CODEC.encode(buf, p.position);
        ByteBufCodecs.VAR_INT.encode(buf, p.column);
        ByteBufCodecs.VAR_INT.encode(buf, p.row);
        ByteBufCodecs.STRING_UTF8.encode(buf, p.source);
        int count = Math.min(MAX_OPTIONS, p.options.size());
        ByteBufCodecs.VAR_INT.encode(buf, count);
        for (GaugeModuleLogic.Option option : p.options.subList(0, count)) {
            ByteBufCodecs.STRING_UTF8.encode(buf, option.key());
            ByteBufCodecs.STRING_UTF8.encode(buf, option.label());
            ByteBufCodecs.STRING_UTF8.encode(buf, option.kind());
            ByteBufCodecs.STRING_UTF8.encode(buf, option.status());
        }
        ByteBufCodecs.STRING_UTF8.encode(buf, p.display.status());
        ByteBufCodecs.STRING_UTF8.encode(buf, p.display.kind());
        ByteBufCodecs.STRING_UTF8.encode(buf, p.display.label());
        buf.writeFloat(p.display.ratio());
        ByteBufCodecs.VAR_INT.encode(buf, p.display.severity());
        ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).encode(buf, p.variant);
        buf.writeLong(p.moduleToken.getMostSignificantBits());
        buf.writeLong(p.moduleToken.getLeastSignificantBits());
    }

    private static GaugeScreenPayload decode(ByteBuf buf) {
        BlockPos position = BlockPos.STREAM_CODEC.decode(buf);
        int column = ByteBufCodecs.VAR_INT.decode(buf), row = ByteBufCodecs.VAR_INT.decode(buf);
        String source = ByteBufCodecs.STRING_UTF8.decode(buf);
        int count = Math.min(MAX_OPTIONS, ByteBufCodecs.VAR_INT.decode(buf));
        List<GaugeModuleLogic.Option> options = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            options.add(new GaugeModuleLogic.Option(ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf)));
        }
        var display = new GaugeModuleLogic.Display(ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), buf.readFloat(),
                ByteBufCodecs.VAR_INT.decode(buf));
        String variant = ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).decode(buf);
        var token = new java.util.UUID(buf.readLong(), buf.readLong());
        return new GaugeScreenPayload(position, column, row, source, options, display, variant, token);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
