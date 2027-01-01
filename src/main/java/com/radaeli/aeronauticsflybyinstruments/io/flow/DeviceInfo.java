package com.radaeli.aeronauticsflybyinstruments.io.flow;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandKind;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceRef;

/**
 * A device as the server describes it to the editor.
 *
 * @param name   given by the player, "" when none
 * @param host   translation key of the block it measures or commands, "" when that is the device itself
 * @param place  where it is on its table, as "column, row"; "" for a block of its own
 * @param labels the player's names of its channels
 * @param output whether its redstone output is on; true for what has no such switch
 * @param direct whether commands without redstone are allowed
 * @param assembly whether commands that move blocks are allowed
 */
public record DeviceInfo(DeviceRef ref, String type, String name, String host, String place, List<ChannelSpec> reads,
                         List<ChannelSpec> questions, List<CommandSpec> commands, Map<String, String> labels,
                         boolean output, boolean direct, boolean assembly) {
    private static final StreamCodec<ByteBuf, ChannelSpec> CHANNEL = StreamCodec.of(
            (buf, spec) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, spec.id());
                buf.writeByte(spec.type().ordinal());
                ByteBufCodecs.STRING_UTF8.encode(buf, spec.unit());
                buf.writeBoolean(spec.range() != null);
                if (spec.range() != null) {
                    buf.writeDouble(spec.range().min());
                    buf.writeDouble(spec.range().max());
                }
                strings(buf, spec.options());
            },
            buf -> new ChannelSpec(ByteBufCodecs.STRING_UTF8.decode(buf), ValueType.values()[buf.readByte()],
                    ByteBufCodecs.STRING_UTF8.decode(buf), buf.readBoolean() ? new ValueRange(buf.readDouble(), buf.readDouble()) : null,
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(256)).decode(buf)));

    private static void strings(ByteBuf buf, List<String> all) {
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(256)).encode(buf, all);
    }

    private static final StreamCodec<ByteBuf, CommandSpec> COMMAND = StreamCodec.of(
            (buf, spec) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, spec.name());
                buf.writeByte(spec.kind().ordinal());
                CHANNEL.encode(buf, spec.value());
                buf.writeBoolean(spec.locked());
            },
            buf -> new CommandSpec(ByteBufCodecs.STRING_UTF8.decode(buf), CommandKind.values()[buf.readByte()],
                    CHANNEL.decode(buf), buf.readBoolean()));

    public static final StreamCodec<ByteBuf, DeviceInfo> STREAM_CODEC = StreamCodec.of(
            (buf, info) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, info.ref.id());
                BlockPos.STREAM_CODEC.encode(buf, info.ref.offset());
                ByteBufCodecs.STRING_UTF8.encode(buf, info.type);
                ByteBufCodecs.STRING_UTF8.encode(buf, info.name);
                ByteBufCodecs.STRING_UTF8.encode(buf, info.host);
                ByteBufCodecs.STRING_UTF8.encode(buf, info.place);
                CHANNEL.apply(ByteBufCodecs.list(512)).encode(buf, info.reads);
                CHANNEL.apply(ByteBufCodecs.list(16)).encode(buf, info.questions);
                COMMAND.apply(ByteBufCodecs.list(512)).encode(buf, info.commands);
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8, 512).encode(buf, new HashMap<>(info.labels));
                buf.writeByte((info.output ? 1 : 0) | (info.direct ? 2 : 0) | (info.assembly ? 4 : 0));
            },
            buf -> {
                var ref = new DeviceRef(UUIDUtil.STREAM_CODEC.decode(buf), BlockPos.STREAM_CODEC.decode(buf));
                String type = ByteBufCodecs.STRING_UTF8.decode(buf), name = ByteBufCodecs.STRING_UTF8.decode(buf),
                        host = ByteBufCodecs.STRING_UTF8.decode(buf), place = ByteBufCodecs.STRING_UTF8.decode(buf);
                var reads = CHANNEL.apply(ByteBufCodecs.list(512)).decode(buf);
                var questions = CHANNEL.apply(ByteBufCodecs.list(16)).decode(buf);
                var commands = COMMAND.apply(ByteBufCodecs.list(512)).decode(buf);
                var labels = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8, 512).decode(buf);
                int switches = buf.readByte();
                return new DeviceInfo(ref, type, name, host, place, reads, questions, commands, labels,
                        (switches & 1) != 0, (switches & 2) != 0, (switches & 4) != 0);
            });

    public DeviceInfo {
        reads = List.copyOf(reads);
        questions = List.copyOf(questions);
        commands = List.copyOf(commands);
        labels = Map.copyOf(labels);
    }

    public FlowDevice asDevice() {
        return new FlowDevice(ref, type, name);
    }

    public ChannelSpec read(String channel) {
        for (ChannelSpec spec : reads) if (spec.id().equals(channel)) return spec;
        return null;
    }
}
