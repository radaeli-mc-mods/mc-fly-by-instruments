package com.radaeli.aeronauticsflybyinstruments.io.axis;

import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.command.Commanders;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceDirectory;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The controls of an aircraft as an autopilot sees them: axes on one side, commands of devices on the other. It knows
 * nothing of flows; who {@code owner} is decides what it takes from whom. Server thread only.
 */
public final class AxisMap {
    private final List<AxisOutput> outputs;
    private final CommandOwner owner;
    private final PilotWatch pilot = new PilotWatch();

    public AxisMap(List<AxisOutput> outputs, CommandOwner owner) {
        this.outputs = List.copyOf(outputs);
        this.owner = owner;
    }

    /**
     * Gives every line of the map its command for this tick. An axis that is not in {@code axes} is left to whoever
     * has it. Call it every tick: the outputs are let go by themselves soon after it stops.
     */
    public Map<AxisOutput, CommandResult> drive(Level level, DeviceDirectory directory, Map<AxisOutput.Axis, Double> axes) {
        Map<AxisOutput, CommandResult> results = new HashMap<>();
        for (AxisOutput output : outputs) {
            Double position = axes.get(output.axis());
            if (position == null) continue;
            var device = directory.find(output.device()).device();
            if (device == null) {
                results.put(output, CommandResult.refused(CommandResult.Status.UNAVAILABLE));
                continue;
            }
            CommandResult result = Commanders.send(level, device, owner, output.command(), output.value(position, level.getGameTime()));
            results.put(output, result);
            if (result.accepted()) pilot.sent(output, result.sent());
        }
        return results;
    }

    /** The first line whose control the pilot has in hand, or null: what an autopilot disconnects for. */
    public AxisOutput intervention(Level level, DeviceDirectory directory) {
        for (AxisOutput output : outputs) {
            var device = directory.find(output.device()).device();
            if (device != null && pilot.took(output, directory.sample(level, device))) return output;
        }
        return null;
    }

    /** Lets every output go at once, back to the flow or the value that was there. */
    public void release(Level level, DeviceDirectory directory) {
        pilot.forget();
        for (AxisOutput output : outputs) {
            var device = directory.find(output.device()).device();
            if (device != null) Commanders.release(level, device, owner, output.command());
        }
    }
}
