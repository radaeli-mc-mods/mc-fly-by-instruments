package com.radaeli.aeronauticsflybyinstruments.item;

import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Physical 1x1 panel loudspeaker: speaks the network's callouts (see sound/CalloutEngine). */
public final class AuralWarningModuleItem extends Item {
    public AuralWarningModuleItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return LampModuleItem.place(context, ModularTableBlockEntity.AURAL_WARNING);
    }
}
