package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.UUID;

/**
 * The id a device keeps through reloads, assembly and schematics: the port's own, or one attached to the block entity
 * the first time the device enters a directory. A copy of the block carries the same id; nothing renames either one.
 */
public final class DeviceIds {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, AeronauticsFlyByInstruments.MOD_ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<UUID>> DEVICE_ID =
            ATTACHMENTS.register("device_id", () -> AttachmentType.builder(UUID::randomUUID).serialize(UUIDUtil.CODEC).build());

    private DeviceIds() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }

    /** Gives the device an id if it has none yet. Server thread only. */
    public static UUID of(BlockEntity entity) {
        if (entity instanceof IoPortBlockEntity port) return port.portId();
        if (!entity.hasData(DEVICE_ID)) entity.setData(DEVICE_ID, UUID.randomUUID());
        return entity.getData(DEVICE_ID);
    }
}
