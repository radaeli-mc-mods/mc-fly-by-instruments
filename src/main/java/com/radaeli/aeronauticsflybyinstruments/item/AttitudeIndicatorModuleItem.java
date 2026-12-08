package com.radaeli.aeronauticsflybyinstruments.item;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Attitude indicator (artificial horizon) in one of two sizes: 2x2 or 3x3 cells of a table, or across joined
 * tables. The display shows the nearest Attitude Reference Unit and the lowest Radar Altimeter on the table's cable
 * network; a right-click opens its screen. Both sizes share settings, feed and screen; only the housing and the lens
 * differ.
 */
public final class AttitudeIndicatorModuleItem extends Item {
    private final String moduleType;

    public AttitudeIndicatorModuleItem(Properties properties) {
        this(properties, PanelCoordinates.ATTITUDE_INDICATOR);
    }

    public AttitudeIndicatorModuleItem(Properties properties, String moduleType) {
        super(properties.stacksTo(1));
        if (!PanelCoordinates.isAttitudeIndicator(moduleType)) {
            throw new IllegalArgumentException("Not an attitude indicator module: " + moduleType);
        }
        this.moduleType = moduleType;
    }

    /** {@link PanelCoordinates#ATTITUDE_INDICATOR} or {@link PanelCoordinates#ATTITUDE_INDICATOR_3X3}. */
    public String moduleType() { return moduleType; }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return LampModuleItem.place(context, moduleType);
    }
}
