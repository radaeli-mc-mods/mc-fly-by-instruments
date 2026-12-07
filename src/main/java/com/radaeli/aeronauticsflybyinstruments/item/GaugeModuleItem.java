package com.radaeli.aeronauticsflybyinstruments.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** A two-cell systems gauge: turning it with the mouse wheel lays it across or along the rows. */
public final class GaugeModuleItem extends Item {
    public GaugeModuleItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return LampModuleItem.place(context, "gauge");
    }
}
