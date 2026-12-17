package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A quick change of a screen, from its header or the editor's buttons; it needs no token (the player only has to
 * reach the table). {@link Action#PAGE}: {@code value} is the page index; {@link Action#AUTO_PAGE}: 0 or 1;
 * {@link Action#MODE}: the ordinal of {@code EicasScreenData.DisplayMode} (0 auto, 1 day, 2 night);
 * {@link Action#TURN}: +1 a quarter clockwise, -1 counter-clockwise (the server then reopens the editor).
 */
public record EicasActionPayload(BlockPos position, int column, int row, Action action, int value)
        implements CustomPacketPayload {
    public enum Action {
        PAGE, AUTO_PAGE, MODE, TURN; // append only: the action goes on the wire by ordinal

        public static Action of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : PAGE;
        }
    }

    public static final Type<EicasActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "eicas_action"));
    public static final StreamCodec<ByteBuf, EicasActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                ByteBufCodecs.VAR_INT.encode(buf, payload.action.ordinal());
                ByteBufCodecs.VAR_INT.encode(buf, payload.value);
            },
            buf -> new EicasActionPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), Action.of(ByteBufCodecs.VAR_INT.decode(buf)),
                    ByteBufCodecs.VAR_INT.decode(buf)));

    public EicasActionPayload {
        position = position.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
