package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Client debug commands to calibrate the instrument displays under shader packs ({@link DisplayPass}), alongside the
 * calibration screen. Temporary: they become client and Avionics Computer settings. Nothing here is saved.
 *
 * <ul>
 *   <li>{@code /fbi_display pass auto|flat|lightning|beacon}: which pass the displays draw in</li>
 *   <li>{@code /fbi_display brightness [day|night] <0.05..2>}: colour multiplier of the lightning and beacon
 *       passes, by day and by night (both without {@code day}/{@code night}); it follows the sky light between them</li>
 *   <li>{@code /fbi_display gamma <0.5..3>}: exponent on each colour channel of those passes, before the
 *       brightness (contrast; about 2.2 for packs that tonemap a linear colour)</li>
 *   <li>{@code /fbi_display status}: Iris, shader pack, pass in effect and brightness</li>
 * </ul>
 */
public final class DisplayDebugCommands {
    private DisplayDebugCommands() {}

    public static void register(RegisterClientCommandsEvent event) {
        var root = Commands.literal("fbi_display")
                .then(Commands.literal("status").executes(DisplayDebugCommands::status))
                .then(Commands.literal("brightness")
                        .executes(DisplayDebugCommands::status)
                        .then(brightness("value", value -> {
                            DisplayPass.setDayBrightness(value);
                            DisplayPass.setNightBrightness(value);
                        }))
                        .then(Commands.literal("day").then(brightness("value", DisplayPass::setDayBrightness)))
                        .then(Commands.literal("night").then(brightness("value", DisplayPass::setNightBrightness))));
        root.then(Commands.literal("gamma")
                .executes(DisplayDebugCommands::status)
                .then(Commands.argument("value", FloatArgumentType.floatArg(
                                DisplayPass.MIN_GAMMA, DisplayPass.MAX_GAMMA))
                        .executes(context -> {
                            DisplayPass.setGamma(FloatArgumentType.getFloat(context, "value"));
                            return status(context);
                        })));
        var pass = Commands.literal("pass").executes(DisplayDebugCommands::status);
        for (DisplayPass.Mode mode : DisplayPass.Mode.values()) {
            pass.then(Commands.literal(mode.id()).executes(context -> {
                DisplayPass.setMode(mode);
                return status(context);
            }));
        }
        event.getDispatcher().register(root.then(pass));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Float> brightness(
            String name, java.util.function.Consumer<Float> apply) {
        return Commands.argument(name, FloatArgumentType.floatArg(DisplayPass.MIN_BRIGHTNESS, DisplayPass.MAX_BRIGHTNESS))
                .executes(context -> {
                    apply.accept(FloatArgumentType.getFloat(context, name));
                    return status(context);
                });
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        boolean packInUse = ShaderCompat.packInUse();
        var level = net.minecraft.client.Minecraft.getInstance().level;
        boolean end = level != null && level.dimension() == net.minecraft.world.level.Level.END;
        var pass = DisplayPass.resolve(DisplayPass.mode(), packInUse, end);
        float daylight = DisplayRenderTypes.daylight();
        String text = String.format(Locale.ROOT,
                "Displays: pass %s (%s), brightness %.2f (day %.2f, night %.2f, daylight %.0f%%), gamma %.2f%s"
                        + " | Iris %s, shader pack %s, unwrap %s",
                DisplayPass.mode().id(), pass.name().toLowerCase(Locale.ROOT), DisplayPass.brightness(daylight),
                DisplayPass.dayBrightness(), DisplayPass.nightBrightness(), daylight * 100, DisplayPass.gamma(),
                pass == DisplayPass.Pass.FLAT ? " (not on flat)" : "", ShaderCompat.irisLoaded() ? "loaded" : "absent",
                packInUse ? "on" : "off", ShaderCompat.canUnwrap() ? "ok" : "unavailable");
        context.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
