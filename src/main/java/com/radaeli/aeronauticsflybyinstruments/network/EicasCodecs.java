package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling.CasMessage;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

/** Wire pieces shared by the EICAS payloads (docs/eicas-plan.md §6.2). */
final class EicasCodecs {
    private EicasCodecs() {}

    /**
     * What a client accepts when it decodes a layout: the widest the config allows. The server's own limits are
     * enforced by {@code EicasScreenData.validate}, on edits.
     */
    static final EicasScreenData.Limits WIRE_LIMITS = new EicasScreenData.Limits(6, 6, 64);

    /** A layout as its NBT (the same {@code save}/{@code load} as the table's). */
    static final StreamCodec<ByteBuf, EicasScreenData> LAYOUT = ByteBufCodecs.COMPOUND_TAG
            .map(tag -> EicasScreenData.load(tag, WIRE_LIMITS), EicasScreenData::save);

    static final StreamCodec<ByteBuf, EicasReading> READING = StreamCodec.of(
            (buf, reading) -> {
                ByteBufCodecs.stringUtf8(16).encode(buf, reading.status());
                ByteBufCodecs.stringUtf8(16).encode(buf, reading.kind());
                ByteBufCodecs.stringUtf8(64).encode(buf, reading.label());
                ByteBufCodecs.FLOAT.encode(buf, reading.ratio());
                ByteBufCodecs.DOUBLE.encode(buf, reading.value());
                ByteBufCodecs.DOUBLE.encode(buf, reading.capacity());
                ByteBufCodecs.stringUtf8(16).encode(buf, reading.unit());
                ByteBufCodecs.VAR_INT.encode(buf, reading.severity());
            },
            buf -> new EicasReading(ByteBufCodecs.stringUtf8(16).decode(buf), ByteBufCodecs.stringUtf8(16).decode(buf),
                    ByteBufCodecs.stringUtf8(64).decode(buf), ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf), ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.stringUtf8(16).decode(buf), ByteBufCodecs.VAR_INT.decode(buf)));

    /** Readings per widget index of the page, then per source. */
    static final StreamCodec<ByteBuf, List<List<EicasReading>>> READINGS =
            READING.apply(ByteBufCodecs.list(8)).apply(ByteBufCodecs.list(64));

    static final StreamCodec<ByteBuf, CasMessage> CAS_MESSAGE = StreamCodec.of(
            (buf, message) -> {
                ByteBufCodecs.stringUtf8(48).encode(buf, message.text());
                ByteBufCodecs.VAR_INT.encode(buf, message.severity());
                ByteBufCodecs.BOOL.encode(buf, message.acknowledged());
            },
            buf -> new CasMessage(ByteBufCodecs.stringUtf8(48).decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf)));

    static final StreamCodec<ByteBuf, List<CasMessage>> CAS_MESSAGES = CAS_MESSAGE.apply(ByteBufCodecs.list(64));
}
