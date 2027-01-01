package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;
import com.radaeli.aeronauticsflybyinstruments.io.device.NoReading;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What changed in the values of a flow since the last one sent, and what ran meanwhile.
 *
 * @param changed by {@code node>pin} for what a node gives, {@code node<pin} for what a command was last sent, {@code wait:node} for
 *                the ticks a Wait has left, {@code id@position>channel} for a device, and {@code variable:id}
 * @param fired   the {@code node>pin} that ran something
 * @param ran     the nodes that ran
 * @param stopped the limit of steps cut a run short
 */
public record FlowLivePayload(BlockPos position, String flow, boolean fresh, Map<String, Live> changed, List<String> fired,
                              List<Integer> ran, boolean stopped) implements CustomPacketPayload {
    /**
     * A value, or the reason there is none, and for a command what became of it.
     *
     * @param status null for anything but a command
     * @param owner  who has the output, when that is why a command was refused; null otherwise
     */
    public record Live(@Nullable Object value, @Nullable NoReading missing, @Nullable CommandResult.Status status,
                       @Nullable CommandOwner.Kind owner, String ownerName) {
        public static Live of(DeviceValue value) {
            return new Live(value.value(), value.missing(), null, null, "");
        }

        public static Live of(CommandResult result) {
            return new Live(result.sent(), null, result.status(), result.owner() == null ? null : result.owner().kind(),
                    result.owner() == null ? "" : result.owner().name());
        }

        private static final StreamCodec<ByteBuf, Live> STREAM_CODEC = StreamCodec.of(
                (buf, live) -> {
                    switch (live.value) {
                        case null -> buf.writeByte(0);
                        case Double number -> {
                            buf.writeByte(1);
                            buf.writeDouble(number);
                        }
                        case Boolean flag -> buf.writeByte(flag ? 3 : 2);
                        default -> {
                            buf.writeByte(4);
                            String text = live.value.toString();
                            ByteBufCodecs.STRING_UTF8.encode(buf, text.length() > 256 ? text.substring(0, 256) : text);
                        }
                    }
                    buf.writeByte(live.missing == null ? -1 : live.missing.ordinal());
                    buf.writeByte(live.status == null ? -1 : live.status.ordinal());
                    buf.writeByte(live.owner == null ? -1 : live.owner.ordinal());
                    if (live.owner != null) ByteBufCodecs.STRING_UTF8.encode(buf, live.ownerName);
                },
                buf -> {
                    Object value = switch (buf.readByte()) {
                        case 1 -> (Object) buf.readDouble();
                        case 2 -> false;
                        case 3 -> true;
                        case 4 -> ByteBufCodecs.STRING_UTF8.decode(buf);
                        default -> null;
                    };
                    int missing = buf.readByte(), status = buf.readByte(), owner = buf.readByte();
                    return new Live(value, missing < 0 ? null : NoReading.values()[missing],
                            status < 0 ? null : CommandResult.Status.values()[status],
                            owner < 0 ? null : CommandOwner.Kind.values()[owner], owner < 0 ? "" : ByteBufCodecs.STRING_UTF8.decode(buf));
                });
    }

    public static final Type<FlowLivePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "flow_live"));
    public static final StreamCodec<ByteBuf, FlowLivePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                BlockPos.STREAM_CODEC.encode(buf, p.position);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.flow);
                buf.writeBoolean(p.fresh);
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, Live.STREAM_CODEC).encode(buf, new HashMap<>(p.changed));
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, p.fired);
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).encode(buf, p.ran);
                buf.writeBoolean(p.stopped);
            },
            buf -> new FlowLivePayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), buf.readBoolean(),
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, Live.STREAM_CODEC).decode(buf),
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf),
                    ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).decode(buf), buf.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
