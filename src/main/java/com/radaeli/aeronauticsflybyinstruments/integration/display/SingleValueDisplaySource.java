package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** A one-line reading with Create's label box and the full / numbers only selector. */
abstract class SingleValueDisplaySource extends SingleLineDisplaySource {
    @Override protected boolean allowsLabeling(DisplayLinkContext context) { return true; }

    @Override public int getPassiveRefreshTicks() { return DisplayText.REFRESH_TICKS; }

    static boolean compact(DisplayLinkContext context) {
        return context.sourceConfig().getInt(DisplayText.FORMAT) == 1;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
                                         boolean isFirstLine) {
        super.initConfigurationWidgets(context, builder, isFirstLine);
        if (!isFirstLine) DisplayConfigWidgets.format(builder);
    }
}
