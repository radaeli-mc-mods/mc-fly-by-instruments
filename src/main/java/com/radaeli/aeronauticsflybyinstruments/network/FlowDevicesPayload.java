package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** The devices of the network after one of them changed. {@code holding} while part of the network is not loaded. */
public record FlowDevicesPayload(BlockPos position, boolean holding, List<DeviceInfo> devices) implements CustomPacketPayload {
    public static final Type<FlowDevicesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "flow_devices"));
    public static final StreamCodec<ByteBuf, FlowDevicesPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FlowDevicesPayload::position, ByteBufCodecs.BOOL, FlowDevicesPayload::holding,
            FlowStatePayload.DEVICES, FlowDevicesPayload::devices, FlowDevicesPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
