package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Something asked of the flows of a Manager.
 *
 * @param target what it is about: a flow, a variable, or the id of a device
 * @param text   a new name, or the value of a variable
 * @param value  an index of the history, or 0 or 1
 */
public record FlowActionPayload(BlockPos position, Action action, String target, String text, int value) implements CustomPacketPayload {
    public enum Action {
        /** Still here; {@code target} is the flow being looked at. Asks for the editing turn when it is free. */
        KEEP,
        CLOSE, APPLY, DISCARD, RESTORE, ENABLE, VARIABLE,
        /** Names a port. {@code target} is its id. */
        NAME,
        /** Names a channel of a port. {@code target} is the id, a space and the channel. */
        LABEL
    }

    public static final Type<FlowActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "flow_action"));
    public static final StreamCodec<ByteBuf, FlowActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FlowActionPayload::position,
            ByteBufCodecs.idMapper(i -> Action.values()[Math.clamp(i, 0, Action.values().length - 1)], Action::ordinal), FlowActionPayload::action,
            ByteBufCodecs.stringUtf8(256), FlowActionPayload::target, ByteBufCodecs.stringUtf8(256), FlowActionPayload::text,
            ByteBufCodecs.VAR_INT, FlowActionPayload::value, FlowActionPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
