package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * I/O Port screen state, sent when it opens and after each change.
 *
 * @param host   the host block's translation key, "" when there is no block behind the port
 * @param source the output's source by ordinal of {@code IoOutput.Source}
 * @param value  what the output drives now
 * @param control who commands the port, and what it may do besides its redstone
 * @param error  why the last change was refused ("" for none), with {@code errorArg} for the message
 */
public record IoPortScreenPayload(BlockPos position, String name, String host, List<IoChannelRow> channels,
                                  boolean enabled, int manual, int safe, int source, int value,
                                  Control control, String error, String errorArg)
        implements CustomPacketPayload {
    /**
     * @param owner        who has the output, by ordinal of {@code CommandOwner.Kind}, or -1
     * @param redstone     name of what redstone does to the block, "" when it does nothing
     * @param direct       direct commands allowed, of the {@code directCount} the block has
     * @param assembly     assembly commands allowed; {@code hasAssembly} when the block has some
     * @param linkFirst    id of the first frequency item, "" for none
     */
    public record Control(int owner, String ownerName, String redstone, boolean direct, int directCount,
                          boolean assembly, boolean hasAssembly, String linkFirst, String linkSecond) {
        static final StreamCodec<ByteBuf, Control> STREAM_CODEC = StreamCodec.of(
                (buf, c) -> {
                    buf.writeByte(c.owner);
                    ByteBufCodecs.STRING_UTF8.encode(buf, c.ownerName);
                    ByteBufCodecs.STRING_UTF8.encode(buf, c.redstone);
                    buf.writeBoolean(c.direct);
                    ByteBufCodecs.VAR_INT.encode(buf, c.directCount);
                    buf.writeBoolean(c.assembly);
                    buf.writeBoolean(c.hasAssembly);
                    ByteBufCodecs.STRING_UTF8.encode(buf, c.linkFirst);
                    ByteBufCodecs.STRING_UTF8.encode(buf, c.linkSecond);
                },
                buf -> new Control(buf.readByte(), ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                        buf.readBoolean(), ByteBufCodecs.VAR_INT.decode(buf), buf.readBoolean(), buf.readBoolean(),
                        ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf)));
    }

    public static final Type<IoPortScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "io_port_screen"));
    private static final StreamCodec<ByteBuf, List<IoChannelRow>> ROWS = IoChannelRow.STREAM_CODEC
            .apply(ByteBufCodecs.list(64));
    public static final StreamCodec<ByteBuf, IoPortScreenPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                BlockPos.STREAM_CODEC.encode(buf, p.position);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.name);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.host);
                ROWS.encode(buf, p.channels);
                ByteBufCodecs.BOOL.encode(buf, p.enabled);
                ByteBufCodecs.VAR_INT.encode(buf, p.manual);
                ByteBufCodecs.VAR_INT.encode(buf, p.safe);
                ByteBufCodecs.VAR_INT.encode(buf, p.source);
                ByteBufCodecs.VAR_INT.encode(buf, p.value);
                Control.STREAM_CODEC.encode(buf, p.control);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.error);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.errorArg);
            },
            buf -> new IoPortScreenPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ROWS.decode(buf), ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), Control.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf)));

    public IoPortScreenPayload {
        position = position.immutable();
        channels = List.copyOf(channels);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
