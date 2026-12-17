package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.radaeli.aeronauticsflybyinstruments.client.CreativeTabBanners;
import java.util.Collection;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sections in the mod's creative tab: after the grid is filled (tab switch or contents refresh) it is laid out with a
 * banner row before each section, and the banners are drawn over those rows after the slots. Other tabs are untouched.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin
        extends EffectRenderingInventoryScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private float scrollOffs;

    private CreativeModeInventoryScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory,
            Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "selectTab", at = @At("TAIL"))
    private void aeronauticsFlyByInstruments$sectionsOnSelect(CreativeModeTab tab, CallbackInfo callback) {
        aeronauticsFlyByInstruments$relayout();
    }

    @Inject(method = "refreshCurrentTabContents", at = @At("TAIL"))
    private void aeronauticsFlyByInstruments$sectionsOnRefresh(Collection<ItemStack> items, CallbackInfo callback) {
        aeronauticsFlyByInstruments$relayout();
    }

    private void aeronauticsFlyByInstruments$relayout() {
        CreativeTabBanners.relayout(selectedTab, menu.items);
        if (CreativeTabBanners.isOurTab(selectedTab)) menu.scrollTo(scrollOffs);
    }

    @Inject(method = "renderLabels", at = @At("TAIL"))
    private void aeronauticsFlyByInstruments$banners(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo callback) {
        CreativeTabBanners.render(graphics, font, selectedTab, mouseX - leftPos, mouseY - topPos);
    }
}
