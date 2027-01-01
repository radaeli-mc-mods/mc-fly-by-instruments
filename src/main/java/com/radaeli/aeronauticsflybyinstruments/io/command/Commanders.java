package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.device.Device;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceContext;
import com.radaeli.aeronauticsflybyinstruments.io.device.TableModules;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/** The commands of the devices of a directory. A device that only measures has none. Server thread only. */
public final class Commanders {
    private static final Map<String, Commander> BY_TYPE = Map.of(
            IoPortBlockEntity.TYPE, new PortCommander(),
            TableModules.LAMP, new ModuleCommander(),
            TableModules.BUZZER, new ModuleCommander());

    private Commanders() {
    }

    @Nullable
    private static Commander of(Device device) {
        return BY_TYPE.get(device.type());
    }

    public static List<CommandSpec> commands(Level level, Device device) {
        Commander commander = of(device);
        DeviceContext context = commander == null ? null : DeviceContext.of(level, device);
        return context == null ? List.of() : commander.commands(context);
    }

    public static CommandResult send(Level level, Device device, CommandOwner who, String id, Object value) {
        Commander commander = of(device);
        DeviceContext context = commander == null ? null : DeviceContext.of(level, device);
        return context == null ? CommandResult.refused(CommandResult.Status.UNAVAILABLE)
                : commander.send(context, who, id, value);
    }

    public static void release(Level level, Device device, CommandOwner who, String id) {
        Commander commander = of(device);
        DeviceContext context = commander == null ? null : DeviceContext.of(level, device);
        if (context != null) commander.release(context, who, id);
    }

    @Nullable
    public static CommandOwner owner(Level level, Device device, String id) {
        Commander commander = of(device);
        DeviceContext context = commander == null ? null : DeviceContext.of(level, device);
        return context == null ? null : commander.owner(context, id);
    }
}
