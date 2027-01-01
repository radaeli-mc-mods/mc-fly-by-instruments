package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowProblem;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * The answer to an action.
 *
 * @param detail   who has the label already, or the number of devices that were switched on
 * @param problems what the server found when applying
 */
public record FlowResultPayload(BlockPos position, Kind kind, String detail, List<FlowProblem> problems) implements CustomPacketPayload {
    public enum Kind { APPLIED, REFUSED, NOT_YOUR_TURN, LABEL_TAKEN, GONE }

    public static final Type<FlowResultPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "flow_result"));
    public static final StreamCodec<ByteBuf, FlowResultPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FlowResultPayload::position,
            ByteBufCodecs.idMapper(i -> Kind.values()[i], Kind::ordinal), FlowResultPayload::kind,
            ByteBufCodecs.STRING_UTF8, FlowResultPayload::detail,
            FlowProblem.STREAM_CODEC.apply(ByteBufCodecs.list()), FlowResultPayload::problems, FlowResultPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
