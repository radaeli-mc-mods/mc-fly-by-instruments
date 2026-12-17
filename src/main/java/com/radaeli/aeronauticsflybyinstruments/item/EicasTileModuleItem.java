package com.radaeli.aeronauticsflybyinstruments.item;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * EICAS Screen Tile: a 1x1 tile of a systems screen. Tiles of one finish side by side fuse into one screen (see
 * {@code systems.eicas.EicasFusion}); the top-left tile holds the layout. A tile that was the master of a screen when
 * it was picked up carries the layout in the {@code eicas_layout} component and hands it to a screen without data
 * when it is placed as that screen's anchor.
 */
public final class EicasTileModuleItem extends Item {
    public EicasTileModuleItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return LampModuleItem.place(context, PanelCoordinates.EICAS_TILE);
    }
}
