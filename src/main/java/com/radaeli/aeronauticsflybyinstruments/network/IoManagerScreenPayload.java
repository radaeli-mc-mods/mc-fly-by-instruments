package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** The ports of the manager's network, sent when its screen opens and on each refresh. */
public record IoManagerScreenPayload(BlockPos position, List<Port> ports) implements CustomPacketPayload {
    /** Ports one screen lists; a craft with more shows the first ones. */
    public static final int MAX_PORTS = 64;

    /**
     * @param host  the host block's translation key, "" when there is no block behind the port
     * @param value what the port's output drives now
     */
    public record Port(BlockPos position, String name, String host, boolean enabled, int value,
                       List<IoChannelRow> channels) {
        private static final StreamCodec<ByteBuf, List<IoChannelRow>> ROWS = IoChannelRow.STREAM_CODEC
                .apply(ByteBufCodecs.list(64));
        static final StreamCodec<ByteBuf, Port> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    BlockPos.STREAM_CODEC.encode(buf, p.position);
                    ByteBufCodecs.STRING_UTF8.encode(buf, p.name);
                    ByteBufCodecs.STRING_UTF8.encode(buf, p.host);
                    ByteBufCodecs.BOOL.encode(buf, p.enabled);
                    ByteBufCodecs.VAR_INT.encode(buf, p.value);
                    ROWS.encode(buf, p.channels);
                },
                buf -> new Port(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                        ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.BOOL.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf), ROWS.decode(buf)));

        public Port {
            position = position.immutable();
            channels = List.copyOf(channels);
        }
    }

    public static final Type<IoManagerScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "io_manager_screen"));
    public static final StreamCodec<ByteBuf, IoManagerScreenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, IoManagerScreenPayload::position,
            Port.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PORTS)), IoManagerScreenPayload::ports,
            IoManagerScreenPayload::new);

    public IoManagerScreenPayload {
        position = position.immutable();
        ports = List.copyOf(ports);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
