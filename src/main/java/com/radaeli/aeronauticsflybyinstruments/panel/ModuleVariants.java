package com.radaeli.aeronauticsflybyinstruments.panel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Catalog of module variants, pure data so the server, the screens and the tests share it. The ids and numbers are the
 * contract with the assets (docs/module-variants.md): never renumber one. Every module type lists its variants in the
 * order the picker shows them; the default is always first.
 */
public final class ModuleVariants {
    private ModuleVariants() {}

    public static final String DEFAULT = "default";

    private static final ModuleVariant STANDARD = new ModuleVariant(DEFAULT, 0, ModuleVariant.Kind.FINISH);
    private static final ModuleVariant BRASS = new ModuleVariant("brass", 1, ModuleVariant.Kind.FINISH);
    private static final ModuleVariant ANDESITE = new ModuleVariant("andesite", 2, ModuleVariant.Kind.FINISH);
    private static final ModuleVariant INDUSTRIAL = new ModuleVariant("industrial", 3, ModuleVariant.Kind.FINISH);
    private static final ModuleVariant JEWEL = shape("jewel", 10);
    private static final ModuleVariant ANNUNCIATOR = shape("annunciator", 11);
    private static final ModuleVariant HORN = shape("horn", 12);
    private static final ModuleVariant GUARDED = shape("guarded", 13);
    private static final ModuleVariant MUSHROOM = shape("mushroom", 14);
    private static final ModuleVariant CHICKEN_HEAD = shape("chicken_head", 15);
    private static final ModuleVariant NEEDLE = shape("needle", 16);

    /** Every variant by id, in number order. */
    private static final Map<String, ModuleVariant> ALL = new LinkedHashMap<>();
    private static final Map<String, List<ModuleVariant>> BY_TYPE = new LinkedHashMap<>();

    static {
        for (var variant : List.of(STANDARD, BRASS, ANDESITE, INDUSTRIAL, JEWEL, ANNUNCIATOR, HORN, GUARDED,
                MUSHROOM, CHICKEN_HEAD, NEEDLE)) {
            ALL.put(variant.id(), variant);
        }
        // Finishes of the small modules plus their own shape.
        small("lamp", JEWEL);
        small("lamp_2x1", ANNUNCIATOR);
        small("buzzer", HORN);
        small(PanelInputData.SWITCH, GUARDED);
        small(PanelInputData.BUTTON, MUSHROOM);
        small(PanelInputData.DIAL, CHICKEN_HEAD);
        small("gauge", NEEDLE);
        // FMS and the attitude indicators are iron already: no industrial finish, no shape.
        // The Aural Warning Module ships its standard look only for now (no Model button).
        BY_TYPE.put("aural_warning", List.of(STANDARD));
        // The altitude instruments ship their standard look only for now (no Model button).
        BY_TYPE.put(PanelCoordinates.ALTIMETER, List.of(STANDARD));
        BY_TYPE.put(PanelCoordinates.VERTICAL_SPEED_INDICATOR, List.of(STANDARD));
        BY_TYPE.put(PanelCoordinates.ALTIMETER_2X2, List.of(STANDARD, BRASS, ANDESITE));
        BY_TYPE.put(PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2, List.of(STANDARD, BRASS, ANDESITE));
        BY_TYPE.put(PanelCoordinates.TURN_COORDINATOR, List.of(STANDARD));
        BY_TYPE.put(PanelCoordinates.TURN_COORDINATOR_2X2, List.of(STANDARD, BRASS, ANDESITE));
        BY_TYPE.put(PanelCoordinates.EICAS_TILE, List.of(STANDARD, BRASS, ANDESITE));
        BY_TYPE.put("fms", List.of(STANDARD, BRASS, ANDESITE));
        BY_TYPE.put(PanelCoordinates.ATTITUDE_INDICATOR, List.of(STANDARD, BRASS, ANDESITE));
        BY_TYPE.put(PanelCoordinates.ATTITUDE_INDICATOR_3X3, List.of(STANDARD, BRASS, ANDESITE));
        BY_TYPE.put(PanelCoordinates.NAVIGATION_DISPLAY, List.of(STANDARD, BRASS, ANDESITE));
        BY_TYPE.put(PanelCoordinates.NAVIGATION_DISPLAY_3X3, List.of(STANDARD, BRASS, ANDESITE));
    }

    private static ModuleVariant shape(String id, int number) {
        return new ModuleVariant(id, number, ModuleVariant.Kind.SHAPE);
    }

    private static void small(String type, ModuleVariant shape) {
        BY_TYPE.put(type, List.of(STANDARD, BRASS, ANDESITE, INDUSTRIAL, shape));
    }

    /** Variants a module type offers, in display order; empty for a type that is not a module. */
    public static List<ModuleVariant> forType(String moduleType) {
        return BY_TYPE.getOrDefault(moduleType == null ? "" : moduleType, List.of());
    }

    /** Whether the module type offers this variant ({@link #DEFAULT} is valid for every module type). */
    public static boolean isValid(String moduleType, String id) {
        if (id == null) return false;
        return forType(moduleType).stream().anyMatch(variant -> variant.id().equals(id));
    }

    /** The variant to use: {@code id} when the type offers it, otherwise {@link #DEFAULT}. */
    public static String resolve(String moduleType, String id) {
        return isValid(moduleType, id) ? id : DEFAULT;
    }

    /** Value of the item predicate for this id; unknown ids count as the default (0). */
    public static int number(String id) {
        var variant = id == null ? null : ALL.get(id);
        return variant == null ? 0 : variant.number();
    }

    /** The variant with this id, whichever module it belongs to. */
    public static java.util.Optional<ModuleVariant> byId(String id) {
        return java.util.Optional.ofNullable(id == null ? null : ALL.get(id));
    }

    /** Every variant id of the catalog, whichever module offers it. */
    public static List<String> allIds() {
        return List.copyOf(ALL.keySet());
    }

    /** Whether a stored id is the default or absent. */
    public static boolean isDefault(String id) {
        return id == null || id.isEmpty() || DEFAULT.equals(id);
    }
}
