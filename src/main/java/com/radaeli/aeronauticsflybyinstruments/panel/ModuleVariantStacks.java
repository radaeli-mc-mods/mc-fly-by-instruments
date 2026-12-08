package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import net.minecraft.world.item.ItemStack;

/**
 * Reads and writes the {@link ModBlocks#MODULE_VARIANT} component of a module item. The default look is stored as
 * no component at all, so stacks of it keep stacking with items that never had one.
 */
public final class ModuleVariantStacks {
    private ModuleVariantStacks() {}

    /** The variant a stack stands for: its component when the module type offers it, else the default. */
    public static String read(ItemStack stack, String moduleType) {
        if (stack == null || stack.isEmpty()) return ModuleVariants.DEFAULT;
        return ModuleVariants.resolve(moduleType, stack.get(ModBlocks.MODULE_VARIANT.get()));
    }

    /** The variant a stack stands for, whichever module it is (the stack's own type decides what is offered). */
    public static String read(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return ModuleVariants.DEFAULT;
        return TableInteraction.moduleType(stack).map(type -> read(stack, type)).orElse(ModuleVariants.DEFAULT);
    }

    /** Stores the variant, or clears the component for the default (and for one the type does not offer). */
    public static void write(ItemStack stack, String variant) {
        if (stack == null || stack.isEmpty()) return;
        String type = TableInteraction.moduleType(stack).orElse(null);
        if (type == null || ModuleVariants.isDefault(variant) || !ModuleVariants.isValid(type, variant)) {
            stack.remove(ModBlocks.MODULE_VARIANT.get());
        } else {
            stack.set(ModBlocks.MODULE_VARIANT.get(), variant);
        }
    }
}
