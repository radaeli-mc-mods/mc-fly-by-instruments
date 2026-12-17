package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling.CasMessage;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * What one EICAS screen shows now, sent to the players tracking its table when it changes (at most at the scan
 * interval) and as a heartbeat. The layout is not in it: a client that sees a {@code revision} it does not hold asks
 * for the layout ({@link EicasLayoutRequestPayload}).
 *
 * @param column,row  origin cell of the master tile in the table at {@code position}
 * @param revision    revision of the layout these readings belong to
 * @param activePage  the page they belong to
 * @param computer    whether an Avionics Computer is on the network (false: the CAS shows NO COMPUTER)
 * @param readings    per widget index of the page, the readings of its sources in source order
 * @param cas         systems messages, sorted
 * @param gpws        active GPWS messages, sorted
 */
public record EicasReadingsPayload(BlockPos position, int column, int row, int revision, int activePage,
                                   boolean computer, List<List<EicasReading>> readings, List<CasMessage> cas,
                                   List<CasMessage> gpws) implements CustomPacketPayload {
    public static final Type<EicasReadingsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "eicas_readings"));
    public static final StreamCodec<ByteBuf, EicasReadingsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                ByteBufCodecs.VAR_INT.encode(buf, payload.revision);
                ByteBufCodecs.VAR_INT.encode(buf, payload.activePage);
                ByteBufCodecs.BOOL.encode(buf, payload.computer);
                EicasCodecs.READINGS.encode(buf, payload.readings);
                EicasCodecs.CAS_MESSAGES.encode(buf, payload.cas);
                EicasCodecs.CAS_MESSAGES.encode(buf, payload.gpws);
            },
            buf -> new EicasReadingsPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf),
                    EicasCodecs.READINGS.decode(buf), EicasCodecs.CAS_MESSAGES.decode(buf),
                    EicasCodecs.CAS_MESSAGES.decode(buf)));

    public EicasReadingsPayload {
        position = position.immutable();
        readings = readings.stream().map(List::copyOf).toList();
        cas = List.copyOf(cas);
        gpws = List.copyOf(gpws);
    }

    public static EicasReadingsPayload of(BlockPos position, int column, int row, EicasSampling.Sample sample) {
        return new EicasReadingsPayload(position, column, row, sample.revision(), sample.activePage(),
                sample.computer(), sample.readings(), sample.systems(), sample.gpws());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
