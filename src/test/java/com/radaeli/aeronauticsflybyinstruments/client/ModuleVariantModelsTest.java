package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.panel.ModuleRotation;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The pure side of the client model lookup: names, fallback and the parts every module draws. */
class ModuleVariantModelsTest {
    @Test
    void modelPathsFollowTheAssetContract() {
        assertEquals("block/dial_module_1x1_knob", ModuleVariantModels.modelPath("default", "dial_module_1x1_knob"));
        assertEquals("block/variants/chicken_head/dial_module_1x1_knob",
                ModuleVariantModels.modelPath("chicken_head", "dial_module_1x1_knob"));
        assertEquals("block/dial_module_1x1_knob", ModuleVariantModels.modelPath(null, "dial_module_1x1_knob"));
    }

    @Test
    void aVariantWithoutItsOwnModelFallsBackToTheStandardPart() {
        var standard = ModuleVariantModels.model("default", ModuleVariantModels.SWITCH_LEVER);
        assertEquals("aeronautics_fly_by_instruments:block/switch_module_1x1_lever", standard.id().toString());
        // Nothing is registered in a unit test, so every variant resolves to the standard part.
        assertEquals(standard, ModuleVariantModels.model("guarded", ModuleVariantModels.SWITCH_LEVER));
        assertEquals(standard, ModuleVariantModels.model("no_such_look", ModuleVariantModels.SWITCH_LEVER));
        assertTrue(ModuleVariantModels.hasOwnModel("default", ModuleVariantModels.SWITCH_LEVER));
        assertFalse(ModuleVariantModels.hasOwnModel("guarded", ModuleVariantModels.SWITCH_LEVER));
    }

    @Test
    void everyCatalogTypeListsThePartsItsRendererDraws() {
        for (String type : ModuleRotation.TYPES) {
            assertFalse(ModuleVariantModels.PARTS.getOrDefault(type, List.of()).isEmpty(), type);
            assertFalse(ModuleVariants.forType(type).isEmpty(), type);
        }
        assertEquals("aeronautics_fly_by_instruments:variant", ModuleVariantModels.VARIANT_PREDICATE.toString());
    }

    @Test
    void theNeedleIsDrawnOnlyWhenItsHousingExists() {
        assertFalse(GaugeModuleRenderer.needle("needle"), "No needle housing model is loaded in a unit test");
        assertFalse(GaugeModuleRenderer.needle("default"));
        var low = new GaugeModuleLogic.Display("ok", "stress", "x", 0f, 1);
        var high = new GaugeModuleLogic.Display("ok", "stress", "x", 1f, 1);
        assertEquals(GaugeModuleRenderer.NEEDLE_MIN_DEGREES, GaugeModuleRenderer.needleAngle(low));
        assertEquals(GaugeModuleRenderer.NEEDLE_MAX_DEGREES, GaugeModuleRenderer.needleAngle(high));
    }
}
