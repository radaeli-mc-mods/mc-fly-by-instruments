package com.radaeli.aeronauticsflybyinstruments.item;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Turn Coordinator: a round instrument of the cockpit panel (1x1 or 2x2). It reads the nearest Attitude Reference Unit
 * of the table's aircraft through the cable network and shows the turn rate with a miniature aircraft and the slip with
 * an inclinometer ball. A right-click on the installed module opens its screen (standard rate, display palette).
 */
public final class TurnCoordinatorModuleItem extends Item {
    private final String moduleType;

    public TurnCoordinatorModuleItem(Properties properties, String moduleType) {
        super(properties.stacksTo(1));
        if (!PanelCoordinates.isTurnCoordinator(moduleType)) {
            throw new IllegalArgumentException("Not a turn coordinator: " + moduleType);
        }
        this.moduleType = moduleType;
    }

    /** Either Turn Coordinator type, see {@link PanelCoordinates#isTurnCoordinator}. */
    public String moduleType() { return moduleType; }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return LampModuleItem.place(context, moduleType);
    }
}
