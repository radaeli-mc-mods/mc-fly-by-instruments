package com.radaeli.aeronauticsflybyinstruments;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;

/**
 * The sections of the mod's creative tab, in order. {@link ModCreativeTabs} fills the tab from this list and the client
 * draws a banner over an empty row before each section ({@code client.CreativeTabBanners}).
 */
public final class CreativeTabSections {
    /** One section: its id names the banner title ({@code itemGroup.<mod>.section.<id>}) and lists its items. */
    public record Section(String id, List<Supplier<? extends ItemLike>> items) {
        public String titleKey() {
            return "itemGroup." + AeronauticsFlyByInstruments.MOD_ID + ".section." + id;
        }

        public boolean contains(Item item) {
            for (var entry : items) if (entry.get().asItem() == item) return true;
            return false;
        }
    }

    public static final List<Section> SECTIONS = List.of(
            new Section("sensors", List.of(ModBlocks.RADAR_ALTIMETER_ITEM, ModBlocks.TERRAIN_SCANNER_ITEM,
                    ModBlocks.TERRAIN_SCANNER_ADVANCED_ITEM, ModBlocks.ATTITUDE_REFERENCE_UNIT_ITEM,
                    ModBlocks.SYSTEM_PROBE_ITEM, ModBlocks.IO_PORT_ITEM, ModBlocks.IO_MANAGER_ITEM)),
            // The avionics suite is craftable; the Network Bridge is Experimental and creative-only.
            new Section("table_wiring", List.of(ModBlocks.MODULAR_TABLE_BASE_ITEM, ModBlocks.COPYCAT_MODULAR_TABLE_ITEM,
                    ModBlocks.TABLE_HOLDER_ITEM, ModBlocks.AVIONICS_WIRE, ModBlocks.WIRE_CONNECTOR_ITEM,
                    ModBlocks.WIRE_SUPPORT_ITEM, ModBlocks.NETWORK_BRIDGE_ITEM, ModBlocks.AVIONICS_COMPUTER_ITEM)),
            // Each instrument next to its big version (small, then big).
            new Section("flight_instruments", List.of(ModBlocks.FMS_MODULE, ModBlocks.FMS_NAVIGATOR,
                    ModBlocks.ATTITUDE_INDICATOR_MODULE, ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE,
                    ModBlocks.NAVIGATION_DISPLAY_MODULE, ModBlocks.NAVIGATION_DISPLAY_3X3_MODULE,
                    ModBlocks.ALTIMETER_MODULE, ModBlocks.ALTIMETER_2X2_MODULE,
                    ModBlocks.VERTICAL_SPEED_INDICATOR_MODULE, ModBlocks.VERTICAL_SPEED_INDICATOR_2X2_MODULE,
                    ModBlocks.TURN_COORDINATOR_MODULE, ModBlocks.TURN_COORDINATOR_2X2_MODULE)),
            new Section("warnings", List.of(ModBlocks.LAMP_MODULE, ModBlocks.LAMP_MODULE_2X1, ModBlocks.BUZZER_MODULE,
                    ModBlocks.AURAL_WARNING_MODULE)),
            new Section("controls", List.of(ModBlocks.SWITCH_MODULE, ModBlocks.BUTTON_MODULE, ModBlocks.DIAL_MODULE,
                    ModBlocks.GAUGE_MODULE, ModBlocks.EICAS_SCREEN_TILE_MODULE)));

    private CreativeTabSections() {}
}
