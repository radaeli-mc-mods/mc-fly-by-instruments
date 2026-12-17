package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/**
 * Opens the editor of one screen (Sneak + R-Click on any of its tiles).
 *
 * @param position   the table that holds the master tile
 * @param column,row origin cell of the master tile in that table
 * @param token      installation token of the master tile: the edit must carry it back
 * @param layout     the stored layout ({@code EicasScreenData.EMPTY} when the screen has none yet)
 * @param slotsW,slotsH the slot grid of the screen after its rotation: what the editor edits
 * @param cellsW,cellsH size of the screen in cells
 * @param variant    finish of the tiles ({@code default}, {@code brass}, {@code andesite})
 * @param limits     the server's limits (the editor stops at them instead of being refused)
 * @param sources    the sources the widgets may follow, as the cable network offers them now
 */
public record EicasScreenPayload(BlockPos position, int column, int row, UUID token, EicasScreenData layout,
                                 int slotsW, int slotsH, int cellsW, int cellsH, String variant,
                                 EicasScreenData.Limits limits, List<Source> sources) implements CustomPacketPayload {
    /**
     * One source option ({@code GaugeModuleLogic.Option}) with where it is. {@code key} is what a widget stores
     * ({@code probe:Label}, {@code stress:x,y,z}, {@code speed:x,y,z}); {@code label} is blank for kinetic gauges;
     * {@code kind} is fluid, energy, items, stress or speed; {@code status} is {@code ok}, {@code no_data}, ...
     * {@code positioned} says whether {@code x, y, z} (relative to the table at {@code position}; for a probe, the
     * first one with that label) mean anything.
     */
    public record Source(String key, String label, String kind, String status, boolean positioned, int x, int y,
                         int z) {
        public Source {
            key = key == null ? "" : key;
            label = label == null ? "" : label;
            kind = kind == null ? "" : kind;
            status = status == null ? "" : status;
        }
    }

    private static final StreamCodec<ByteBuf, Source> SOURCE = StreamCodec.of(
            (buf, source) -> {
                ByteBufCodecs.stringUtf8(64).encode(buf, source.key);
                ByteBufCodecs.stringUtf8(64).encode(buf, source.label);
                ByteBufCodecs.stringUtf8(16).encode(buf, source.kind);
                ByteBufCodecs.stringUtf8(16).encode(buf, source.status);
                ByteBufCodecs.BOOL.encode(buf, source.positioned);
                ByteBufCodecs.VAR_INT.encode(buf, source.x);
                ByteBufCodecs.VAR_INT.encode(buf, source.y);
                ByteBufCodecs.VAR_INT.encode(buf, source.z);
            },
            buf -> new Source(ByteBufCodecs.stringUtf8(64).decode(buf), ByteBufCodecs.stringUtf8(64).decode(buf),
                    ByteBufCodecs.stringUtf8(16).decode(buf), ByteBufCodecs.stringUtf8(16).decode(buf),
                    ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf)));

    public static final Type<EicasScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "eicas_screen"));
    public static final StreamCodec<ByteBuf, EicasScreenPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                UUIDUtil.STREAM_CODEC.encode(buf, payload.token);
                EicasCodecs.LAYOUT.encode(buf, payload.layout);
                ByteBufCodecs.VAR_INT.encode(buf, payload.slotsW);
                ByteBufCodecs.VAR_INT.encode(buf, payload.slotsH);
                ByteBufCodecs.VAR_INT.encode(buf, payload.cellsW);
                ByteBufCodecs.VAR_INT.encode(buf, payload.cellsH);
                ByteBufCodecs.stringUtf8(32).encode(buf, payload.variant);
                ByteBufCodecs.VAR_INT.encode(buf, payload.limits.maxScreenCells());
                ByteBufCodecs.VAR_INT.encode(buf, payload.limits.maxPages());
                ByteBufCodecs.VAR_INT.encode(buf, payload.limits.maxWidgetsPerPage());
                SOURCE.apply(ByteBufCodecs.list(256)).encode(buf, payload.sources);
            },
            buf -> new EicasScreenPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), UUIDUtil.STREAM_CODEC.decode(buf),
                    EicasCodecs.LAYOUT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.stringUtf8(32).decode(buf),
                    new EicasScreenData.Limits(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                            ByteBufCodecs.VAR_INT.decode(buf)),
                    SOURCE.apply(ByteBufCodecs.list(256)).decode(buf)));

    public EicasScreenPayload {
        position = position.immutable();
        variant = variant == null ? "default" : variant;
        sources = List.copyOf(sources);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
