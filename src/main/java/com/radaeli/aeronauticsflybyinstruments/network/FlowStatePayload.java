package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDocument;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * The flows of a Manager, sent when its screen opens and whenever a document, the history or the editor changes.
 *
 * @param reason  what it is for
 * @param mine    whether this player may edit; {@code editor} has the name of who does otherwise
 * @param maxNodes what the server allows
 */
public record FlowStatePayload(BlockPos position, Reason reason, FlowDocument applied, FlowDocument draft, boolean mine,
                               String editor, int maxNodes, List<Past> history, List<DeviceInfo> devices)
        implements CustomPacketPayload {
    public enum Reason {
        /** Opens the screen. */
        OPEN,
        /** The draft is another one now: discarded, restored, or changed by someone else. */
        DRAFT,
        /** Something else changed; an open draft stays as it is on the player's screen. */
        UPDATE
    }

    /** An entry of the history. {@code time} is in milliseconds since 1970. */
    public record Past(boolean applied, long time, String player, int nodes) {
        static final StreamCodec<ByteBuf, Past> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Past::applied, ByteBufCodecs.VAR_LONG, Past::time,
                ByteBufCodecs.STRING_UTF8, Past::player, ByteBufCodecs.VAR_INT, Past::nodes, Past::new);
    }

    public static final int MAX_DEVICES = 256;
    static final StreamCodec<ByteBuf, FlowDocument> DOCUMENT = ByteBufCodecs.fromCodec(FlowDocument.CODEC);
    static final StreamCodec<ByteBuf, List<DeviceInfo>> DEVICES = DeviceInfo.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_DEVICES));

    public static final Type<FlowStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "flow_state"));
    public static final StreamCodec<ByteBuf, FlowStatePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                BlockPos.STREAM_CODEC.encode(buf, p.position);
                buf.writeByte(p.reason.ordinal());
                DOCUMENT.encode(buf, p.applied);
                DOCUMENT.encode(buf, p.draft);
                buf.writeBoolean(p.mine);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.editor);
                ByteBufCodecs.VAR_INT.encode(buf, p.maxNodes);
                Past.STREAM_CODEC.apply(ByteBufCodecs.list(64)).encode(buf, p.history);
                DEVICES.encode(buf, p.devices);
            },
            buf -> new FlowStatePayload(BlockPos.STREAM_CODEC.decode(buf), Reason.values()[buf.readByte()], DOCUMENT.decode(buf),
                    DOCUMENT.decode(buf), buf.readBoolean(), ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    Past.STREAM_CODEC.apply(ByteBufCodecs.list(64)).decode(buf), DEVICES.decode(buf)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
