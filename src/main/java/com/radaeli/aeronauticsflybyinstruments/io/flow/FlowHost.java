package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.radaeli.aeronauticsflybyinstruments.io.command.CommandKind;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceSample;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;

import javax.annotation.Nullable;

/** The world as a running flow sees it: an I/O Manager, or a test. */
public interface FlowHost {
    /** The device read at this tick. Never null: a device that is gone has no readings. */
    DeviceSample sample(FlowDevice device);

    /** What the command is on the device now, or null when it has none by this name. */
    @Nullable
    CommandKind kind(FlowDevice device, String command);

    CommandResult send(FlowDevice device, String command, Object value);

    void release(FlowDevice device, String command);

    /** The redstone signal at the Manager. */
    int redstone();

    DeviceValue variable(String id);

    void setVariable(String id, Object value);

    /** Whether a block or item id belongs to a tag, both as text. */
    boolean tagged(String id, String tag);

    /** Takes one step of what the Manager may run in a tick; false when there are none left. */
    boolean spend();
}
