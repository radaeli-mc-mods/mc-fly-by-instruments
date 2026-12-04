package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The player turned the module in their hand (quarter turns, see ModuleRotation). */
public record SetModuleRotationPayload(String moduleType, int rotation) implements CustomPacketPayload {
    public static final Type<SetModuleRotationPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID, "set_module_rotation"));
    public static final StreamCodec<ByteBuf, SetModuleRotationPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), SetModuleRotationPayload::moduleType,
            ByteBufCodecs.VAR_INT, SetModuleRotationPayload::rotation,
            SetModuleRotationPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
