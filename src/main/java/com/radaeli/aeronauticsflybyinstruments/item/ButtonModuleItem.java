package com.radaeli.aeronauticsflybyinstruments.item;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Physical 1x1 pushbutton module for the Modular Table. */
public final class ButtonModuleItem extends Item {
    public ButtonModuleItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return LampModuleItem.place(context, PanelInputData.BUTTON, 1, 1);
    }
}
