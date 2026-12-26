package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModDisplaySourcesTest {
    private static void assertBound(BlockEntityType<?> type, DisplaySource source) {
        assertTrue(DisplaySource.BY_BLOCK_ENTITY.get(type).contains(source), () -> "Not bound: " + source.getName());
    }

    @Test
    void everyInstrumentOffersItsSource() {
        assertBound(ModBlocks.AVIONICS_COMPUTER_ENTITY.get(), ModDisplaySources.GPWS_STATUS.get());
        assertBound(ModBlocks.RADAR_ALTIMETER_ENTITY.get(), ModDisplaySources.RADAR_ALTIMETER.get());
        assertBound(ModBlocks.ATTITUDE_REFERENCE_UNIT_ENTITY.get(), ModDisplaySources.ATTITUDE.get());
        assertBound(ModBlocks.TERRAIN_SCANNER_ENTITY.get(), ModDisplaySources.TERRAIN_SCANNER.get());
        assertBound(ModBlocks.MODULAR_TABLE_ENTITY.get(), ModDisplaySources.FMS.get());
        assertBound(ModBlocks.AVIONICS_COMPUTER_ENTITY.get(), ModDisplaySources.SYSTEMS_STATUS.get());
        assertBound(ModBlocks.SYSTEM_PROBE_ENTITY.get(), ModDisplaySources.SYSTEM_PROBE.get());
        assertBound(ModBlocks.IO_PORT_ENTITY.get(), ModDisplaySources.IO_PORT.get());
    }

    @Test
    void sourceNamesAreTranslatedInBothLanguages() {
        for (var holder : ModDisplaySources.SOURCES.getEntries()) {
            for (String language : new String[]{"en_us", "pt_br"}) {
                assertFalse(RenderedText.of(language).text(holder.get().getName()).isBlank(), holder.getId().toString());
            }
        }
        assertEquals(8, ModDisplaySources.SOURCES.getEntries().size());
    }

    @Test
    void aDisplayLinkIsPlacedAgainstATableInsteadOfPressingItsModules() {
        var module = new TableInteraction.Target(0, 0, null, true);
        var bareHand = TableInteraction.claimsClick(ItemStack.EMPTY, module);
        var displayLink = TableInteraction.claimsClick(AllBlocks.DISPLAY_LINK.asStack(), module);
        assertTrue(bareHand);
        assertFalse(displayLink);
    }
}
