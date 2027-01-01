package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceRef;

/** The device of a node. {@code type} and {@code name} are what it was last time, to show when it is gone. */
public record FlowDevice(DeviceRef ref, String type, String name) {
    public static final Codec<FlowDevice> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(device -> device.ref.id()),
            BlockPos.CODEC.fieldOf("offset").forGetter(device -> device.ref.offset()),
            Codec.STRING.optionalFieldOf("type", "").forGetter(FlowDevice::type),
            Codec.STRING.optionalFieldOf("name", "").forGetter(FlowDevice::name)
    ).apply(i, (id, offset, type, name) -> new FlowDevice(new DeviceRef(id, offset), type, name)));
}
