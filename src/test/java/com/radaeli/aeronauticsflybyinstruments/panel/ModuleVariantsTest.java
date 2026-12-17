package com.radaeli.aeronauticsflybyinstruments.panel;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The variant catalog is a contract with the assets (docs/module-variants.md): ids, numbers and per-type lists. */
class ModuleVariantsTest {
    private static List<String> ids(String type) {
        return ModuleVariants.forType(type).stream().map(ModuleVariant::id).toList();
    }

    @Test
    void numbersAreTheFixedGlobalOnes() {
        var expected = Map.ofEntries(Map.entry("default", 0), Map.entry("brass", 1), Map.entry("andesite", 2),
                Map.entry("industrial", 3), Map.entry("jewel", 10), Map.entry("annunciator", 11),
                Map.entry("horn", 12), Map.entry("guarded", 13), Map.entry("mushroom", 14),
                Map.entry("chicken_head", 15), Map.entry("needle", 16));
        expected.forEach((id, number) -> assertEquals(number, ModuleVariants.number(id), id));
        assertEquals(expected.keySet(), new HashSet<>(ModuleVariants.allIds()));
        assertEquals(0, ModuleVariants.number(null));
        assertEquals(0, ModuleVariants.number("unknown"), "An unknown id counts as the default");
    }

    @Test
    void everyModuleTypeHasItsCatalogInDisplayOrder() {
        assertEquals(List.of("default", "brass", "andesite", "industrial", "jewel"), ids("lamp"));
        assertEquals(List.of("default", "brass", "andesite", "industrial", "annunciator"), ids("lamp_2x1"));
        assertEquals(List.of("default", "brass", "andesite", "industrial", "horn"), ids("buzzer"));
        assertEquals(List.of("default", "brass", "andesite", "industrial", "guarded"), ids("switch"));
        assertEquals(List.of("default", "brass", "andesite", "industrial", "mushroom"), ids("button"));
        assertEquals(List.of("default", "brass", "andesite", "industrial", "chicken_head"), ids("dial"));
        assertEquals(List.of("default", "brass", "andesite", "industrial", "needle"), ids("gauge"));
        // FMS and the attitude indicators are iron already: no industrial finish.
        assertEquals(List.of("default", "brass", "andesite"), ids("fms"));
        assertEquals(List.of("default", "brass", "andesite"), ids("attitude_indicator"));
        assertEquals(List.of("default", "brass", "andesite"), ids("attitude_indicator_3x3"));
        assertEquals(List.of("default"), ids("altimeter"));
        assertEquals(List.of("default"), ids("vertical_speed_indicator"));
        assertEquals(List.of("default", "brass", "andesite"), ids("altimeter_2x2"));
        assertEquals(List.of("default", "brass", "andesite"), ids("vertical_speed_indicator_2x2"));
        assertEquals(List.of("default"), ids("turn_coordinator"));
        assertEquals(List.of("default", "brass", "andesite"), ids("turn_coordinator_2x2"));
    }

    @Test
    void theCatalogCoversEveryMountableType() {
        for (String type : ModuleRotation.TYPES) {
            var variants = ModuleVariants.forType(type);
            assertFalse(variants.isEmpty(), type);
            assertEquals(ModuleVariants.DEFAULT, variants.getFirst().id(), type + " lists the default first");
            assertTrue(variants.getFirst().isDefault());
            assertEquals(variants.size(), variants.stream().map(ModuleVariant::id).distinct().count(), type);
        }
        assertTrue(ModuleVariants.forType("nothing").isEmpty());
        assertTrue(ModuleVariants.forType(null).isEmpty());
    }

    @Test
    void shapesAreAtMostOneToATypeAndNumberedFromTen() {
        for (String type : ModuleRotation.TYPES) {
            long shapes = ModuleVariants.forType(type).stream()
                    .filter(variant -> variant.kind() == ModuleVariant.Kind.SHAPE).count();
            assertTrue(shapes <= 1, type);
            for (var variant : ModuleVariants.forType(type)) {
                assertEquals(variant.kind() == ModuleVariant.Kind.SHAPE, variant.number() >= 10, variant.id());
            }
        }
    }

    @Test
    void validationAcceptsOnlyWhatTheTypeOffers() {
        assertTrue(ModuleVariants.isValid("lamp", "jewel"));
        assertTrue(ModuleVariants.isValid("lamp", "default"));
        assertFalse(ModuleVariants.isValid("lamp", "annunciator"), "The shape of another module");
        assertFalse(ModuleVariants.isValid("fms", "industrial"));
        assertFalse(ModuleVariants.isValid("attitude_indicator", "needle"));
        assertFalse(ModuleVariants.isValid("lamp", null));
        assertFalse(ModuleVariants.isValid("lamp", ""));
        assertFalse(ModuleVariants.isValid("lamp", "Jewel"), "Ids are exact");
        assertFalse(ModuleVariants.isValid("unknown", "default"));
    }

    @Test
    void resolveFallsBackToTheDefault() {
        assertEquals("brass", ModuleVariants.resolve("fms", "brass"));
        assertEquals("default", ModuleVariants.resolve("fms", "industrial"));
        assertEquals("default", ModuleVariants.resolve("fms", null));
        assertEquals("default", ModuleVariants.resolve("fms", ""));
        assertEquals("default", ModuleVariants.resolve("unknown", "brass"));
    }

    @Test
    void translationKeysArePerVariantNotPerType() {
        assertEquals("variant.aeronautics_fly_by_instruments.chicken_head",
                ModuleVariants.byId("chicken_head").orElseThrow().translationKey());
        assertEquals(ModuleVariants.forType("lamp").get(1).translationKey(),
                ModuleVariants.forType("buzzer").get(1).translationKey());
        assertTrue(ModuleVariants.isDefault(null));
        assertTrue(ModuleVariants.isDefault(""));
        assertTrue(ModuleVariants.isDefault("default"));
        assertFalse(ModuleVariants.isDefault("brass"));
    }
}
