package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceContext;
import com.radaeli.aeronauticsflybyinstruments.io.device.TableModules;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleCommands;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The lamps and buzzers of a table. Let go, each shows again what the player set it to indicate. */
final class ModuleCommander implements Commander {
    private static final List<CommandSpec> LAMP = List.of(
            new CommandSpec("lit", CommandKind.HOLD, ChannelSpec.flag(ModuleCommands.LIT), false),
            new CommandSpec("color", CommandKind.HOLD, ChannelSpec.option(ModuleCommands.COLOR, List.of("amber", "red")), false),
            new CommandSpec("blink", CommandKind.HOLD, ChannelSpec.option(ModuleCommands.BLINK, List.of("solid", "slow", "fast")), false));
    private static final List<CommandSpec> BUZZER = List.of(
            new CommandSpec("sound", CommandKind.HOLD, ChannelSpec.flag(ModuleCommands.SOUND), false),
            new CommandSpec("tone", CommandKind.HOLD, ChannelSpec.option(ModuleCommands.TONE, List.of("caution", "warning")), false));

    private static ModularTableBlockEntity table(DeviceContext context) {
        return (ModularTableBlockEntity) context.entity();
    }

    @Override
    public List<CommandSpec> commands(DeviceContext context) {
        return ModularTableBlockEntity.isLampModule(TableModules.of(context)) ? LAMP : BUZZER;
    }

    @Override
    public CommandResult send(DeviceContext context, CommandOwner who, String id, Object value) {
        CommandSpec spec = commands(context).stream().filter(each -> each.id().equals(id)).findFirst().orElse(null);
        if (spec == null) return CommandResult.refused(CommandResult.Status.UNAVAILABLE);
        var converted = CommandValues.convert(spec, value, false);
        if (converted == null) return CommandResult.refused(CommandResult.Status.FAILED);
        var module = TableModules.of(context);
        return table(context).commandModule(module, id, converted.value(), who) ? CommandResult.sent(converted.value(), false)
                : CommandResult.owned(table(context).moduleOwner(module, id));
    }

    @Override
    public void release(DeviceContext context, CommandOwner who, String id) {
        table(context).releaseModule(TableModules.of(context), id, who);
    }

    @Nullable
    @Override
    public CommandOwner owner(DeviceContext context, String id) {
        return table(context).moduleOwner(TableModules.of(context), id);
    }
}
