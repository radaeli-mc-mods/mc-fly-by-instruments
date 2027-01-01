package com.radaeli.aeronauticsflybyinstruments.io;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** CC:Tweaked view of an I/O Manager: every port on its network, read and commanded by label. */
public final class IoManagerPeripheral implements IPeripheral {
    public static final String TYPE = "io_manager";

    private final IoManagerBlockEntity manager;

    public IoManagerPeripheral(IoManagerBlockEntity manager) {
        this.manager = manager;
    }

    @Override public String getType() { return TYPE; }
    @Override public Object getTarget() { return manager; }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof IoManagerPeripheral peripheral && peripheral.manager == manager;
    }

    @Override
    public void detach(IComputerAccess detached) {
        int id = detached.getID();
        if (manager.getLevel() instanceof ServerLevel level) {
            level.getServer().execute(() -> ports().forEach(port -> port.computerDetached(id)));
        }
    }

    /** Every port: name, block, position relative to the manager, output and channels. */
    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (IoPortBlockEntity port : ports()) {
            port.sample();
            BlockPos offset = port.getBlockPos().subtract(manager.getBlockPos());
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", port.portId().toString());
            entry.put("name", port.name());
            entry.put("block", IoLua.blockId(port));
            entry.put("x", offset.getX());
            entry.put("y", offset.getY());
            entry.put("z", offset.getZ());
            entry.put("output", IoLua.output(port));
            entry.put("channels", IoLua.channels(port));
            result.add(entry);
        }
        return result;
    }

    /** The value a label names; nil while its block cannot say. */
    @LuaFunction(mainThread = true)
    public Object read(String label) throws LuaException {
        var target = find(label);
        target.port().sample();
        var value = target.port().value(target.channel());
        return value == null ? null : value.value();
    }

    /** Drives the output of the port whose output carries this label. */
    @LuaFunction(mainThread = true)
    public void write(IComputerAccess computer, String label, int value) throws LuaException {
        IoPortPeripheral.check(value);
        var target = find(label);
        if (!target.channel().equals(IoPortBlockEntity.OUTPUT_CHANNEL)) {
            throw new LuaException("Not an output: put the label on the port's output");
        }
        if (!target.port().claimOutput(computer.getID(), value)) throw new LuaException(IoPortPeripheral.refusal(target.port()));
    }

    /** Gives the output a label names back to the port's screen value. */
    @LuaFunction(mainThread = true)
    public void release(String label) throws LuaException {
        find(label).port().releaseOutput();
    }

    private List<IoPortBlockEntity> ports() {
        return IoPortBlockEntity.networkPorts(manager.getLevel(), manager.getBlockPos());
    }

    private IoDirectory.Target<IoPortBlockEntity> find(String label) throws LuaException {
        var lookup = IoDirectory.of(ports()).find(label);
        if (lookup.status() == IoDirectory.Status.UNKNOWN) throw new LuaException("Unknown label: " + label);
        if (lookup.status() == IoDirectory.Status.AMBIGUOUS) {
            throw new LuaException("Ambiguous label, used by more than one port: " + label);
        }
        return lookup.target();
    }
}
