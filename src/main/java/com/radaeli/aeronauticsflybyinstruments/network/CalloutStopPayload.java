package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cuts the callout {@code utterance} short (a more urgent one interrupts it, or the panel was silenced). */
public record CalloutStopPayload(int utterance) implements CustomPacketPayload {
    public static final Type<CalloutStopPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "callout_stop"));
    public static final StreamCodec<ByteBuf, CalloutStopPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CalloutStopPayload::utterance, CalloutStopPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
