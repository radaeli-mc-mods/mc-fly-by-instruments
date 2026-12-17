package com.radaeli.aeronauticsflybyinstruments;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AeronauticsFlyByInstruments.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> AERONAUTICS_FLY_BY_INSTRUMENTS =
            TABS.register("aeronautics_fly_by_instruments", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.aeronautics_fly_by_instruments"))
                    .icon(() -> new ItemStack(ModBlocks.AVIONICS_COMPUTER_ITEM.get()))
                    .displayItems((parameters, output) -> {
                        // Delivered sensors (redstone + CC:Tweaked) come first.
                        output.accept(ModBlocks.RADAR_ALTIMETER_ITEM);
                        output.accept(ModBlocks.TERRAIN_SCANNER_ITEM);
                        output.accept(ModBlocks.TERRAIN_SCANNER_ADVANCED_ITEM);
                        output.accept(ModBlocks.ATTITUDE_REFERENCE_UNIT_ITEM);
                        output.accept(ModBlocks.SYSTEM_PROBE_ITEM);
                        // The avionics suite is craftable; the Network Bridge is Experimental and creative-only.
                        output.accept(ModBlocks.MODULAR_TABLE_BASE_ITEM);
                        output.accept(ModBlocks.COPYCAT_MODULAR_TABLE_ITEM);
                        output.accept(ModBlocks.TABLE_HOLDER_ITEM);
                        output.accept(ModBlocks.AVIONICS_WIRE);
                        output.accept(ModBlocks.WIRE_CONNECTOR_ITEM);
                        output.accept(ModBlocks.WIRE_SUPPORT_ITEM);
                        output.accept(ModBlocks.NETWORK_BRIDGE_ITEM);
                        output.accept(ModBlocks.AVIONICS_COMPUTER_ITEM);
                        output.accept(ModBlocks.LAMP_MODULE);
                        output.accept(ModBlocks.LAMP_MODULE_2X1);
                        output.accept(ModBlocks.BUZZER_MODULE);
                        output.accept(ModBlocks.AURAL_WARNING_MODULE);
                        output.accept(ModBlocks.FMS_MODULE);
                        output.accept(ModBlocks.FMS_NAVIGATOR);
                        output.accept(ModBlocks.ATTITUDE_INDICATOR_MODULE);
                        output.accept(ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE);
                        output.accept(ModBlocks.NAVIGATION_DISPLAY_MODULE);
                        output.accept(ModBlocks.NAVIGATION_DISPLAY_3X3_MODULE);
                        output.accept(ModBlocks.ALTIMETER_MODULE);
                        output.accept(ModBlocks.VERTICAL_SPEED_INDICATOR_MODULE);
                        output.accept(ModBlocks.ALTIMETER_2X2_MODULE);
                        output.accept(ModBlocks.VERTICAL_SPEED_INDICATOR_2X2_MODULE);
                        output.accept(ModBlocks.TURN_COORDINATOR_MODULE);
                        output.accept(ModBlocks.TURN_COORDINATOR_2X2_MODULE);
                        output.accept(ModBlocks.SWITCH_MODULE);
                        output.accept(ModBlocks.BUTTON_MODULE);
                        output.accept(ModBlocks.DIAL_MODULE);
                        output.accept(ModBlocks.GAUGE_MODULE);
                    })
                    .build());

    private ModCreativeTabs() {}
}
