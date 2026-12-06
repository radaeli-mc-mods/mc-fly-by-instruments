package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Arrays;
import java.util.List;

/** Option selectors of the Display Link screen. Client only. */
@OnlyIn(Dist.CLIENT)
final class DisplayConfigWidgets {
    private static final int WIDTH = 137;

    private DisplayConfigWidgets() {}

    /** A scroll selector storing the chosen index in {@code nbtKey}; index 0 is the default. */
    static void selection(ModularGuiLineBuilder builder, String nbtKey, String name, String... options) {
        List<Component> labels = Arrays.stream(options)
                .<Component>map(option -> Component.translatable(DisplayText.CONFIG_KEY + name + "." + option))
                .toList();
        builder.addSelectionScrollInput(0, WIDTH, (input, label) -> input.forOptions(labels)
                .titled(Component.translatable(DisplayText.CONFIG_KEY + name)), nbtKey);
    }

    /** The full text / numbers only selector every source offers. */
    static void format(ModularGuiLineBuilder builder) {
        selection(builder, DisplayText.FORMAT, "format", "full", "compact");
    }
}
