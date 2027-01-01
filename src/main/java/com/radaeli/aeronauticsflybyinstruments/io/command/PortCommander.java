package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceContext;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** The I/O Port: its redstone first, then what its block takes without it. */
final class PortCommander implements Commander {
    @Override
    public List<CommandSpec> commands(DeviceContext context) {
        var port = (IoPortBlockEntity) context.entity();
        List<CommandSpec> result = new ArrayList<>();
        CommandSpec redstone = port.redstoneCommand();
        if (redstone != null) result.add(redstone);
        result.addAll(port.commands().specs());
        return result;
    }

    @Override
    public CommandResult send(DeviceContext context, CommandOwner who, String id, Object value) {
        return ((IoPortBlockEntity) context.entity()).command(who, id, value);
    }

    @Override
    public void release(DeviceContext context, CommandOwner who, String id) {
        ((IoPortBlockEntity) context.entity()).releaseCommand(who, id);
    }

    @Nullable
    @Override
    public CommandOwner owner(DeviceContext context, String id) {
        var port = (IoPortBlockEntity) context.entity();
        return id.equals(CommandSpec.REDSTONE) ? port.outputOwner() : port.commands().owner(id);
    }
}
