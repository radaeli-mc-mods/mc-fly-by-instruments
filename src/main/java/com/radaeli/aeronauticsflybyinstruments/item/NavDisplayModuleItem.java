package com.radaeli.aeronauticsflybyinstruments.item;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Navigation display (HSI / map) in one of two sizes: 2x2 or 3x3 cells of a table, or across joined tables. The
 * display shows the heading of the nearest Attitude Reference Unit and, from an FMS on the panel or the cable
 * network, the course, cross-track deviation, distance and ETA to the selected waypoint. A right-click opens its
 * screen. Both sizes share settings, feed and screen; only the housing and the lens differ.
 */
public final class NavDisplayModuleItem extends Item {
    private final String moduleType;

    public NavDisplayModuleItem(Properties properties) {
        this(properties, PanelCoordinates.NAVIGATION_DISPLAY);
    }

    public NavDisplayModuleItem(Properties properties, String moduleType) {
        super(properties.stacksTo(1));
        if (!PanelCoordinates.isNavDisplay(moduleType)) {
            throw new IllegalArgumentException("Not a navigation display module: " + moduleType);
        }
        this.moduleType = moduleType;
    }

    /** {@link PanelCoordinates#NAVIGATION_DISPLAY} or {@link PanelCoordinates#NAVIGATION_DISPLAY_3X3}. */
    public String moduleType() { return moduleType; }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return LampModuleItem.place(context, moduleType);
    }
}
