package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.radaeli.aeronauticsflybyinstruments.client.CreativeTabBanners;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the creative tab banners in step with the scroll: the grid row shown at the top. */
@Mixin(CreativeModeInventoryScreen.ItemPickerMenu.class)
public abstract class ItemPickerMenuMixin {
    @Shadow
    protected abstract int getRowIndexForScroll(float scrollOffs);

    @Inject(method = "scrollTo", at = @At("HEAD"))
    private void aeronauticsFlyByInstruments$trackTopRow(float pos, CallbackInfo callback) {
        CreativeTabBanners.topRow = getRowIndexForScroll(pos);
    }
}
