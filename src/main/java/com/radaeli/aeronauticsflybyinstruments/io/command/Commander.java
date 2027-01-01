package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceContext;

import javax.annotation.Nullable;
import java.util.List;

/** How one type of device takes commands. Server thread only. */
public interface Commander {
    /** What it accepts now, whether or not the player has switched it on. */
    List<CommandSpec> commands(DeviceContext context);

    CommandResult send(DeviceContext context, CommandOwner who, String id, Object value);

    void release(DeviceContext context, CommandOwner who, String id);

    @Nullable
    CommandOwner owner(DeviceContext context, String id);
}
