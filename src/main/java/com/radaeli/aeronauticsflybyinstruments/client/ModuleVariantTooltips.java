package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariantStacks;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** A module item that wears a variant other than the standard one says so under its name. */
final class ModuleVariantTooltips {
    private ModuleVariantTooltips() {}

    static final String KEY = "tooltip." + AeronauticsFlyByInstruments.MOD_ID + ".module_variant";

    static void register() {
        NeoForge.EVENT_BUS.addListener(ModuleVariantTooltips::onTooltip);
    }

    private static void onTooltip(ItemTooltipEvent event) {
        var line = line(event.getItemStack());
        if (line != null && !event.getToolTip().isEmpty()) event.getToolTip().add(1, line);
    }

    /** The "Model: ..." line of a stack, or null for a plain item or the standard variant. */
    static Component line(ItemStack stack) {
        if (!TableInteraction.isModule(stack)) return null;
        String id = ModuleVariantStacks.read(stack);
        if (ModuleVariants.isDefault(id)) return null;
        var variant = ModuleVariants.byId(id).orElse(null);
        if (variant == null) return null;
        return Component.translatable(KEY, Component.translatable(variant.translationKey())
                .withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.GRAY);
    }
}
