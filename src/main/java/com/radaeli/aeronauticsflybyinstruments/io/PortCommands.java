package com.radaeli.aeronauticsflybyinstruments.io;

import com.mojang.logging.LogUtils;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoContext;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandKind;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandValues;
import com.radaeli.aeronauticsflybyinstruments.io.command.DirectCatalog;
import com.radaeli.aeronauticsflybyinstruments.io.command.DirectCommand;
import com.radaeli.aeronauticsflybyinstruments.io.command.OutputArbiter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The commands of a port that do not go through its redstone output: those of the block it sits on and its Redstone
 * Link. Each one has its own owner. A setting goes back to what it was when it is let go; a held value falls to its
 * neutral one. Off until the player allows them, and commands that assemble need a second yes.
 */
public final class PortCommands {
    /** The Redstone Link transmitter of the port. */
    public static final String LINK = "link";
    /** After a reload, how long whoever gave a command has to give it again before the block is restored. */
    private static final int RESUME_TICKS = 60;
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final class Held {
        private final OutputArbiter arbiter = new OutputArbiter();
        /** What a setting was before; null for a held value. */
        @Nullable private Object previous;
        @Nullable private Object applied;
        private long resumeUntil = -1;
    }

    private final IoPortBlockEntity port;
    private final PortLink link;
    private final Map<String, Held> held = new LinkedHashMap<>();
    private final java.util.Set<String> failed = new java.util.HashSet<>();
    private boolean enabled;
    private boolean assembly;
    private boolean loaded;

    PortCommands(IoPortBlockEntity port) {
        this.port = port;
        this.link = new PortLink(port);
    }

    public boolean enabled() { return enabled; }
    /** Whether commands that assemble or disassemble are allowed here. */
    public boolean assembly() { return assembly; }
    public Item linkItem(int slot) { return link.item(slot); }

    void setEnabled(boolean on) {
        enabled = on;
        if (on) return;
        assembly = false;
        releaseAll();
    }

    void setAssembly(boolean allowed) {
        assembly = allowed && enabled;
    }

    void setLinkItem(int slot, Item item) {
        letGo(LINK);
        link.setItem(slot, item);
    }

    /** What the block accepts now, whether or not the player allowed it yet. */
    public List<CommandSpec> specs() {
        return commands().stream().map(DirectCommand::spec).toList();
    }

    private List<DirectCommand> commands() {
        List<DirectCommand> result = new ArrayList<>();
        IoContext host = port.hostContext();
        if (host != null) {
            try {
                result.addAll(DirectCatalog.of(host));
            } catch (RuntimeException | LinkageError failure) {
                failed("catalog", failure);
            }
        }
        if (link.configured()) {
            result.add(new DirectCommand(new CommandSpec(CommandKind.HOLD, ChannelSpec.number(LINK, "", ValueRange.REDSTONE)),
                    () -> (double) link.strength(), value -> link.send((int) Math.round((Double) value)), true));
        }
        return result;
    }

    @Nullable
    private DirectCommand find(String id) {
        for (DirectCommand command : commands()) {
            if (command.spec().id().equals(id)) return command;
        }
        return null;
    }

    @Nullable
    public CommandOwner owner(String id) {
        Held entry = held.get(id);
        return entry == null ? null : entry.arbiter.owner();
    }

    CommandResult send(CommandOwner who, String id, Object value, long now) {
        if (!enabled && !id.equals(LINK)) return CommandResult.refused(CommandResult.Status.OFF);
        DirectCommand command = find(id);
        if (command == null) return CommandResult.refused(CommandResult.Status.UNAVAILABLE);
        if (command.spec().locked() && !assembly) return CommandResult.refused(CommandResult.Status.LOCKED);
        var converted = CommandValues.convert(command.spec(), value, command.whole());
        if (converted == null) return CommandResult.refused(CommandResult.Status.UNAVAILABLE);
        try {
            if (command.spec().kind() == CommandKind.EVENT) {
                command.apply().accept(converted.value());
                return CommandResult.sent(converted.value(), converted.limited());
            }
            Held entry = held.computeIfAbsent(id, ignored -> new Held());
            if (!entry.arbiter.claim(who, value, now)) return CommandResult.owned(entry.arbiter.owner());
            entry.resumeUntil = -1;
            if (entry.previous == null && command.spec().kind() == CommandKind.SETTING) {
                entry.previous = command.current().get();
                port.setChanged();
            }
            // Only a change is written: a Throttle Lever plays its sound and sends a packet on every write.
            if (!converted.value().equals(entry.applied) || !same(command.current().get(), converted.value())) {
                entry.applied = converted.value();
                command.apply().accept(converted.value());
                port.setChanged();
            }
            return CommandResult.sent(converted.value(), converted.limited());
        } catch (RuntimeException | LinkageError failure) {
            failed(id, failure);
            return CommandResult.refused(CommandResult.Status.FAILED);
        }
    }

    private static boolean same(Object a, Object b) {
        if (a instanceof Double x && b instanceof Double y) return Math.abs(x - y) < 1e-3;
        return a.equals(b);
    }

    void release(CommandOwner who, String id) {
        Held entry = held.get(id);
        if (entry != null && entry.arbiter.release(who)) letGo(id);
    }

    void tick(long now) {
        if (held.isEmpty()) return;
        for (String id : List.copyOf(held.keySet())) {
            Held entry = held.get(id);
            if (loaded && entry.arbiter.owner() == null && entry.resumeUntil < 0) entry.resumeUntil = now + RESUME_TICKS;
            if (entry.arbiter.expire(now) || entry.resumeUntil >= 0 && now > entry.resumeUntil) letGo(id);
        }
        loaded = false;
    }

    /** Nobody has the command now: whoever was waiting takes it, or the block goes back. */
    private void letGo(String id) {
        Held entry = held.get(id);
        if (entry == null) return;
        long now = port.getLevel() == null ? 0 : port.getLevel().getGameTime();
        var next = entry.arbiter.next(now);
        if (next != null && send(next.owner(), id, next.value(), now).accepted()) return;
        held.remove(id);
        port.setChanged();
        DirectCommand command = find(id);
        if (command == null) return;
        try {
            if (command.released() != null) command.released().run();
            else command.apply().accept(entry.previous != null ? entry.previous
                    : CommandValues.neutral(command.spec(), port.output().safe()));
        } catch (RuntimeException | LinkageError failure) {
            failed(id, failure);
        }
    }

    /** Puts every block back, for a port that is switched off or taken away. */
    void releaseAll() {
        for (String id : List.copyOf(held.keySet())) {
            held.get(id).arbiter.clear();
            letGo(id);
        }
        link.leave();
    }

    void unloaded() {
        link.leave();
    }

    private void failed(String id, Throwable failure) {
        if (failed.add(id)) LOGGER.warn("Command {} failed at {}", id, port.getBlockPos(), failure);
    }

    void save(CompoundTag tag) {
        CompoundTag saved = new CompoundTag();
        saved.putBoolean("Enabled", enabled);
        saved.putBoolean("Assembly", assembly);
        link.save(saved);
        CompoundTag entries = new CompoundTag();
        held.forEach((id, entry) -> {
            CompoundTag one = new CompoundTag();
            if (entry.previous instanceof Double number) one.putDouble("Previous", number);
            else if (entry.previous instanceof Boolean flag) one.putByte("Previous", (byte) (flag ? 1 : 0));
            else if (entry.previous instanceof String text) one.putString("Previous", text);
            entries.put(id, one);
        });
        saved.put("Held", entries);
        tag.put("Direct", saved);
    }

    void load(CompoundTag tag) {
        CompoundTag saved = tag.getCompound("Direct");
        enabled = saved.getBoolean("Enabled");
        assembly = saved.getBoolean("Assembly") && enabled;
        link.load(saved);
        held.clear();
        CompoundTag entries = saved.getCompound("Held");
        for (String id : entries.getAllKeys()) {
            Held entry = new Held();
            CompoundTag one = entries.getCompound(id);
            entry.previous = switch (one.getTagType("Previous")) {
                case Tag.TAG_DOUBLE -> one.getDouble("Previous");
                case Tag.TAG_BYTE -> one.getBoolean("Previous");
                case Tag.TAG_STRING -> one.getString("Previous");
                default -> null;
            };
            held.put(id, entry);
        }
        loaded = !held.isEmpty();
    }

    /** The owner of each command someone holds, for the screens. */
    public Map<String, CommandOwner> owners() {
        Map<String, CommandOwner> result = new HashMap<>();
        held.forEach((id, entry) -> {
            if (entry.arbiter.owner() != null) result.put(id, entry.arbiter.owner());
        });
        return result;
    }
}
