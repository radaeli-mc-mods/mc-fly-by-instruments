package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** One channel of a port as the screens show it: the value read and the player's label ("" for none). */
public record IoChannelRow(IoValue value, String label) {
    private static final int NONE = 0;
    private static final int NUMBER = 1;
    private static final int FLAG = 2;
    private static final int TEXT = 3;
    /** Longer texts (a sign's line) are cut: the row holds one line anyway. */
    private static final int MAX_TEXT = 256;

    public static final StreamCodec<ByteBuf, IoChannelRow> STREAM_CODEC = StreamCodec.of(
            (buf, row) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, row.value.channel());
                ByteBufCodecs.STRING_UTF8.encode(buf, row.value.unit());
                Object value = row.value.value();
                if (value instanceof Double number) {
                    buf.writeByte(NUMBER);
                    buf.writeDouble(number);
                } else if (value instanceof Boolean flag) {
                    buf.writeByte(FLAG);
                    buf.writeBoolean(flag);
                } else if (value instanceof String text) {
                    buf.writeByte(TEXT);
                    ByteBufCodecs.STRING_UTF8.encode(buf, text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text);
                } else {
                    buf.writeByte(NONE);
                }
                ByteBufCodecs.STRING_UTF8.encode(buf, row.label);
            },
            buf -> {
                String channel = ByteBufCodecs.STRING_UTF8.decode(buf);
                String unit = ByteBufCodecs.STRING_UTF8.decode(buf);
                Object value = switch (buf.readByte()) {
                    case NUMBER -> buf.readDouble();
                    case FLAG -> buf.readBoolean();
                    case TEXT -> ByteBufCodecs.STRING_UTF8.decode(buf);
                    default -> null;
                };
                return new IoChannelRow(new IoValue(channel, unit, value), ByteBufCodecs.STRING_UTF8.decode(buf));
            });
}
