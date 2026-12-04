package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The player's saved quarter turns for one module type, sent on login. */
public record SyncModuleRotationPayload(String moduleType, int rotation) implements CustomPacketPayload {
    public static final Type<SyncModuleRotationPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID, "sync_module_rotation"));
    public static final StreamCodec<ByteBuf, SyncModuleRotationPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), SyncModuleRotationPayload::moduleType,
            ByteBufCodecs.VAR_INT, SyncModuleRotationPayload::rotation,
            SyncModuleRotationPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
