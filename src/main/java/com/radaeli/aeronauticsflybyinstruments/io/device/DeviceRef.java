package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * How a device is remembered: its id and where it stood from the origin of the directory. The id finds it; the position
 * only decides between copies with the same id (two docked aircraft built from one schematic).
 */
public record DeviceRef(UUID id, BlockPos offset) {
    public static final Codec<DeviceRef> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(DeviceRef::id),
            BlockPos.CODEC.fieldOf("offset").forGetter(DeviceRef::offset)).apply(instance, DeviceRef::new));

    public enum Status { FOUND, MISSING, AMBIGUOUS }

    /**
     * {@code device} is null unless found. Its {@link Device#ref()} is the reference to keep from then on: the
     * position changes when the aircraft was mirrored or the device moved.
     */
    public record Match(Status status, @Nullable Device device) {
    }

    public Match find(List<Device> devices) {
        List<Device> same = devices.stream().filter(device -> device.id().equals(id)).toList();
        if (same.isEmpty()) return new Match(Status.MISSING, null);
        if (same.size() == 1) return new Match(Status.FOUND, same.getFirst());
        return same.stream().filter(device -> device.offset().equals(offset)).findFirst()
                .map(device -> new Match(Status.FOUND, device)).orElse(new Match(Status.AMBIGUOUS, null));
    }
}
