package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.AuralWarningData;
import com.radaeli.aeronauticsflybyinstruments.sound.Callout;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Aural Warning Module screen state: the table that holds it, its origin cell, its settings, the minimums a linked
 * Minimums dial gives now ({@code -1} without one) and whether it speaks for the network ({@code status}:
 * {@code speaking}, {@code standby} when another module speaks, {@code no_computer}).
 */
public record AuralWarningScreenPayload(BlockPos position, int column, int row, AuralWarningData data,
                                        int dialMinimums, String status) implements CustomPacketPayload {
    public static final Type<AuralWarningScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "aural_warning_screen"));
    public static final StreamCodec<ByteBuf, AuralWarningScreenPayload> STREAM_CODEC = StreamCodec.of(
            AuralWarningScreenPayload::encode, AuralWarningScreenPayload::decode);

    public AuralWarningScreenPayload {
        position = position.immutable();
        data = data == null ? new AuralWarningData() : data.copy();
        status = status == null ? "" : status;
    }

    /** The marks as bits in {@link Callout#ALTITUDE_MARKS} order. */
    static int marksMask(AuralWarningData data) {
        int mask = 0;
        for (int index = 0; index < Callout.ALTITUDE_MARKS.size(); index++) {
            if (data.mark(Callout.ALTITUDE_MARKS.get(index))) mask |= 1 << index;
        }
        return mask;
    }

    private static void encode(ByteBuf buf, AuralWarningScreenPayload p) {
        BlockPos.STREAM_CODEC.encode(buf, p.position);
        ByteBufCodecs.VAR_INT.encode(buf, p.column);
        ByteBufCodecs.VAR_INT.encode(buf, p.row);
        ByteBufCodecs.VAR_INT.encode(buf, p.data.volume());
        ByteBufCodecs.VAR_INT.encode(buf, p.data.range());
        ByteBufCodecs.VAR_INT.encode(buf, marksMask(p.data));
        ByteBufCodecs.VAR_INT.encode(buf, p.data.minimums());
        buf.writeBoolean(p.data.minimumsFromDial());
        buf.writeBoolean(p.data.gpws());
        buf.writeBoolean(p.data.bankAngle());
        buf.writeBoolean(p.data.systemsChime());
        buf.writeInt(p.dialMinimums);
        ByteBufCodecs.stringUtf8(32).encode(buf, p.status);
    }

    private static AuralWarningScreenPayload decode(ByteBuf buf) {
        BlockPos position = BlockPos.STREAM_CODEC.decode(buf);
        int column = ByteBufCodecs.VAR_INT.decode(buf), row = ByteBufCodecs.VAR_INT.decode(buf);
        AuralWarningData data = new AuralWarningData();
        data.setVolume(ByteBufCodecs.VAR_INT.decode(buf));
        data.setRange(ByteBufCodecs.VAR_INT.decode(buf));
        int mask = ByteBufCodecs.VAR_INT.decode(buf);
        for (int index = 0; index < Callout.ALTITUDE_MARKS.size(); index++) {
            data.setMark(Callout.ALTITUDE_MARKS.get(index), (mask & (1 << index)) != 0);
        }
        data.setMinimums(ByteBufCodecs.VAR_INT.decode(buf));
        data.setMinimumsFromDial(buf.readBoolean());
        data.setGpws(buf.readBoolean());
        data.setBankAngle(buf.readBoolean());
        data.setSystemsChime(buf.readBoolean());
        int dialMinimums = buf.readInt();
        String status = ByteBufCodecs.stringUtf8(32).decode(buf);
        return new AuralWarningScreenPayload(position, column, row, data, dialMinimums, status);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
