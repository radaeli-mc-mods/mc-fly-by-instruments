package com.radaeli.aeronauticsflybyinstruments.io.device;

import net.minecraft.core.BlockPos;

import java.util.UUID;

/** A device of a directory. {@code offset} is its position from the directory's origin. */
public record Device(String type, UUID id, BlockPos pos, BlockPos offset) {
    public DeviceRef ref() {
        return new DeviceRef(id, offset);
    }
}
