package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDocument;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The whole draft, sent by whoever has the editing turn. */
public record FlowDraftPayload(BlockPos position, FlowDocument draft) implements CustomPacketPayload {
    public static final Type<FlowDraftPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "flow_draft"));
    public static final StreamCodec<ByteBuf, FlowDraftPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FlowDraftPayload::position, FlowStatePayload.DOCUMENT, FlowDraftPayload::draft,
            FlowDraftPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
