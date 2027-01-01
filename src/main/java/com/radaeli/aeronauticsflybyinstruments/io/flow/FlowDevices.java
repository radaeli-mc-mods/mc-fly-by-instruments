package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.Commanders;
import com.radaeli.aeronauticsflybyinstruments.io.device.Device;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceDirectory;
import com.radaeli.aeronauticsflybyinstruments.io.device.TableModules;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Describes the devices of a network for the editor and the checks. Server thread only. */
public final class FlowDevices {
    private FlowDevices() {
    }

    public static List<DeviceInfo> describe(Level level, DeviceDirectory directory) {
        List<DeviceInfo> result = new ArrayList<>();
        for (Device device : directory.devices()) result.add(describe(level, directory, device));
        return result;
    }

    public static DeviceInfo describe(Level level, DeviceDirectory directory, Device device) {
        List<ChannelSpec> reads = directory.reads(level, device), questions = directory.inputs(level, device);
        List<CommandSpec> commands = Commanders.commands(level, device);
        BlockEntity entity = level.hasChunkAt(device.pos()) ? level.getBlockEntity(device.pos()) : null;
        if (entity instanceof IoPortBlockEntity port) {
            var host = port.hostState();
            return new DeviceInfo(device.ref(), device.type(), port.name(), host == null || host.isAir() ? ""
                    : host.getBlock().getDescriptionId(), "", reads, questions, commands, port.publishedLabels(),
                    port.output().enabled(), port.commands().enabled(), port.commands().assembly());
        }
        String name = entity instanceof SystemProbeBlockEntity probe ? probe.config().label() : "";
        return new DeviceInfo(device.ref(), device.type(), name, "", TableModules.cell(entity, device), reads, questions, commands, Map.of(), true, true, false);
    }
}
