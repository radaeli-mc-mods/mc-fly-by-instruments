package com.radaeli.aeronauticsflybyinstruments.item;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Altimeter Module or Vertical Speed Indicator: instruments of the cockpit panel (1x1 or 2x2). Both read the nearest Attitude
 * Reference Unit of the table's aircraft through the cable network; the altimeter shows the altitude in a reference the
 * player chooses (sea level, a field or raw) with an altitude bug and its alert, the indicator the vertical speed. A
 * right-click on the installed module opens its screen. They share settings, feed and screen.
 */
public final class AltitudeModuleItem extends Item {
    private final String moduleType;

    public AltitudeModuleItem(Properties properties, String moduleType) {
        super(properties.stacksTo(1));
        if (!PanelCoordinates.isAltitudeModule(moduleType)) {
            throw new IllegalArgumentException("Not an altitude module: " + moduleType);
        }
        this.moduleType = moduleType;
    }

    /** Any altitude module type, see {@link PanelCoordinates#isAltitudeModule}. */
    public String moduleType() { return moduleType; }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return LampModuleItem.place(context, moduleType);
    }
}
