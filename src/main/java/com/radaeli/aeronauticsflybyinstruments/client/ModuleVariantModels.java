package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariantStacks;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the client finds the model of a module part for a variant (docs/module-variants.md). A variant keeps its own
 * copy of every part in {@code models/block/variants/<id>/<name>.json}; one the assets do not have yet falls back to
 * the standard {@code models/block/<name>.json}, so a missing variant asset never breaks loading or rendering.
 *
 * <p>Parts drawn as standalone models (switch, button, dial, gauge) are resolved with {@link #model}. Modules drawn
 * through their item (lamps, buzzer, FMS, attitude indicators) ask for {@link #stack}: the item model files carry
 * overrides on the {@code custom_model_data} and {@code aeronautics_fly_by_instruments:variant} predicates, the latter
 * answered by {@link #registerItemProperties}.
 */
public final class ModuleVariantModels {
    private ModuleVariantModels() {}

    /** Item predicate, the global variant number ({@link ModuleVariants#number}). */
    public static final ResourceLocation VARIANT_PREDICATE =
            ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID, "variant");

    // Names of the standalone parts the renderers draw (the same as models/block/<name>.json).
    public static final String SWITCH_OFF = "switch_module_1x1_off";
    public static final String SWITCH_ON = "switch_module_1x1_on";
    public static final String SWITCH_LEVER = "switch_module_1x1_lever";
    public static final String SWITCH_INDICATOR = "switch_module_1x1_indicator";
    public static final String BUTTON_HOUSING = "button_module_1x1_housing";
    public static final String BUTTON_CAP_OFF = "button_module_1x1_cap_off";
    public static final String BUTTON_CAP_ON = "button_module_1x1_cap_on";
    public static final String DIAL_HOUSING = "dial_module_1x1_housing";
    public static final String DIAL_KNOB = "dial_module_1x1_knob";
    public static final String GAUGE_HOUSING = "gauge_module_2x1";

    /**
     * Every part the renderers and the picker preview use, by module type. The item-drawn modules list the models
     * their item overrides point at, so a preview may also draw them as standalone models.
     */
    public static final Map<String, List<String>> PARTS = Map.ofEntries(
            Map.entry("lamp", List.of("lamp_module_1x1_off", "lamp_module_1x1_on", "lamp_module_1x1_amber_off",
                    "lamp_module_1x1_amber_on")),
            Map.entry("lamp_2x1", List.of("lamp_module_2x1_off", "lamp_module_2x1_on", "lamp_module_2x1_amber_off",
                    "lamp_module_2x1_amber_on")),
            Map.entry("buzzer", List.of("buzzer_module_1x1")),
            Map.entry("aural_warning", List.of("aural_warning_module_1x1", "aural_warning_module_1x1_speaking",
                    "aural_warning_module_1x1_flat", "aural_warning_module_1x1_flat_speaking")),
            Map.entry(PanelInputData.SWITCH, List.of(SWITCH_OFF, SWITCH_ON, SWITCH_LEVER, SWITCH_INDICATOR)),
            Map.entry(PanelInputData.BUTTON, List.of(BUTTON_HOUSING, BUTTON_CAP_OFF, BUTTON_CAP_ON)),
            Map.entry(PanelInputData.DIAL, List.of(DIAL_HOUSING, DIAL_KNOB)),
            Map.entry("gauge", List.of(GAUGE_HOUSING)),
            Map.entry("fms", List.of("fms_module_2x3")),
            Map.entry(PanelCoordinates.ATTITUDE_INDICATOR, List.of("attitude_indicator_desk", "attitude_indicator_wall")),
            Map.entry(PanelCoordinates.ATTITUDE_INDICATOR_3X3,
                    List.of("attitude_indicator_3x3_desk", "attitude_indicator_3x3_wall")),
            Map.entry(PanelCoordinates.NAVIGATION_DISPLAY,
                    List.of("navigation_display_desk", "navigation_display_wall")),
            Map.entry(PanelCoordinates.NAVIGATION_DISPLAY_3X3,
                    List.of("navigation_display_3x3_desk", "navigation_display_3x3_wall")),
            Map.entry(PanelCoordinates.ALTIMETER, List.of("altimeter_module_1x1", "altimeter_module_1x1_alert",
                    "altimeter_module_1x1_desk", "altimeter_module_1x1_desk_alert")),
            Map.entry(PanelCoordinates.VERTICAL_SPEED_INDICATOR, List.of("vertical_speed_indicator_module_1x1",
                    "vertical_speed_indicator_module_1x1_desk")),
            Map.entry(PanelCoordinates.ALTIMETER_2X2, List.of("altimeter_2x2_desk", "altimeter_2x2_desk_alert",
                    "altimeter_2x2_wall", "altimeter_2x2_wall_alert")),
            Map.entry(PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2, List.of("vertical_speed_indicator_2x2_desk",
                    "vertical_speed_indicator_2x2_wall")),
            Map.entry(PanelCoordinates.TURN_COORDINATOR, List.of("turn_coordinator_module_1x1",
                    "turn_coordinator_module_1x1_desk")),
            Map.entry(PanelCoordinates.TURN_COORDINATOR_2X2, List.of("turn_coordinator_2x2_desk",
                    "turn_coordinator_2x2_wall")),
            Map.entry(PanelCoordinates.EICAS_TILE, List.of("eicas_tile")));

    /** Variant models whose JSON exists, filled while the models are registered (reloaded with the resources). */
    private static volatile Set<ModelResourceLocation> available = Set.of();
    private static final Map<StackKey, ItemStack> STACKS = new ConcurrentHashMap<>();

    private record StackKey(Item item, String variant, int customModelData) {}

    // --- Resolution ------------------------------------------------------------------------

    /** Path of a model under {@code models/} / its id as a model: {@code block/variants/<id>/<name>} or {@code block/<name>}. */
    public static String modelPath(String variant, String name) {
        return ModuleVariants.isDefault(variant) ? "block/" + name : "block/variants/" + variant + "/" + name;
    }

    private static ModelResourceLocation standalone(String path) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID, path));
    }

    /** The standalone model of a part for this variant, falling back to the standard part when the variant has none. */
    public static ModelResourceLocation model(String variant, String name) {
        if (!ModuleVariants.isDefault(variant)) {
            var own = standalone(modelPath(variant, name));
            if (available.contains(own)) return own;
        }
        return standalone(modelPath(ModuleVariants.DEFAULT, name));
    }

    /** Whether the variant ships its own copy of the part (always true for the default). */
    public static boolean hasOwnModel(String variant, String name) {
        return ModuleVariants.isDefault(variant) || available.contains(standalone(modelPath(variant, name)));
    }

    /**
     * An item stack of a module item showing this variant (and a {@code custom_model_data} state, 0 for none), for
     * rendering only: do not hand it to the player. Stacks are cached.
     */
    public static ItemStack stack(Item item, String variant, int customModelData) {
        return STACKS.computeIfAbsent(new StackKey(item, ModuleVariants.isDefault(variant) ? ModuleVariants.DEFAULT : variant,
                customModelData), key -> {
            var stack = new ItemStack(key.item());
            ModuleVariantStacks.write(stack, key.variant());
            if (key.customModelData() > 0) stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(key.customModelData()));
            return stack;
        });
    }

    // --- Registration ----------------------------------------------------------------------

    /**
     * Registers the standard parts and every variant part whose JSON the resource packs hold. Missing variant assets
     * are skipped here, so they fall back silently instead of failing the model load.
     */
    static void registerModels(ModelEvent.RegisterAdditional event) {
        registerModels(event, Minecraft.getInstance().getResourceManager());
    }

    static void registerModels(ModelEvent.RegisterAdditional event, ResourceManager resources) {
        Set<ModelResourceLocation> found = ConcurrentHashMap.newKeySet();
        for (var entry : PARTS.entrySet()) {
            for (String name : entry.getValue()) {
                event.register(standalone(modelPath(ModuleVariants.DEFAULT, name)));
                for (var variant : ModuleVariants.forType(entry.getKey())) {
                    if (variant.isDefault()) continue;
                    var id = standalone(modelPath(variant.id(), name));
                    if (found.contains(id) || !exists(resources, variant.id(), name)) continue;
                    found.add(id);
                    event.register(id);
                }
            }
        }
        available = Set.copyOf(found);
    }

    /** Whether {@code models/block/variants/<variant>/<name>.json} exists in the loaded resources. */
    static boolean exists(ResourceManager resources, String variant, String name) {
        return resources.getResource(ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID,
                "models/" + modelPath(variant, name) + ".json")).isPresent();
    }

    /** Answers {@code aeronautics_fly_by_instruments:variant} on every module item with the variant number. */
    static void registerItemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var item : moduleItems()) {
                ItemProperties.register(item, VARIANT_PREDICATE, (stack, level, entity, seed) ->
                        ModuleVariants.number(stack.get(ModBlocks.MODULE_VARIANT.get())));
            }
            STACKS.clear();
        });
    }

    /** Every module item that can wear a variant. */
    public static List<Item> moduleItems() {
        return List.of(ModBlocks.LAMP_MODULE.get(), ModBlocks.LAMP_MODULE_2X1.get(), ModBlocks.BUZZER_MODULE.get(),
                ModBlocks.AURAL_WARNING_MODULE.get(),
                ModBlocks.SWITCH_MODULE.get(), ModBlocks.BUTTON_MODULE.get(), ModBlocks.DIAL_MODULE.get(),
                ModBlocks.GAUGE_MODULE.get(), ModBlocks.FMS_MODULE.get(), ModBlocks.ATTITUDE_INDICATOR_MODULE.get(),
                ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE.get(), ModBlocks.NAVIGATION_DISPLAY_MODULE.get(),
                ModBlocks.NAVIGATION_DISPLAY_3X3_MODULE.get(), ModBlocks.ALTIMETER_2X2_MODULE.get(),
                ModBlocks.VERTICAL_SPEED_INDICATOR_2X2_MODULE.get(), ModBlocks.TURN_COORDINATOR_2X2_MODULE.get(),
                ModBlocks.EICAS_SCREEN_TILE_MODULE.get());
    }
}
