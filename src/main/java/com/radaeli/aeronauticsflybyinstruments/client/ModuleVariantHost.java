package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.SetModuleVariantPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Host screen contract for {@link ModuleVariantPickerScreen} (the same pattern as {@link FrequencyPickerHost}): the
 * screen of one installed module opens the picker, which reads the module type and the variant it wears from the
 * host, applies every pick at once through {@link #chooseVariant}, and returns to {@link #parentScreen()}.
 *
 * <p>The server answers a change by sending the host's screen payload again, so a host must keep accepting it while
 * the picker is open (see {@code PanelClient.open}, {@code FmsClient.openOrUpdate}, ...).
 */
interface ModuleVariantHost {
    /** The screen to go back to (the host itself for the module screens). */
    Screen parentScreen();

    /** Module type of the catalog ({@code lamp}, {@code gauge}, ...), which decides the variants offered. */
    String moduleType();

    /** Name of the module for the title plate. */
    String moduleName();

    /** The variant id the module wears according to the last payload the server sent. */
    String variant();

    /** Asks the server to give the module this variant. */
    void chooseVariant(String variant);

    /** The "Model: <name>" button is offered when the module type has more than one look. */
    static boolean offered(String moduleType) {
        return ModuleVariants.forType(moduleType).size() > 1;
    }

    /** Translated name of a variant id, falling back to the standard one for an id the catalog does not know. */
    static Component name(String variant) {
        return Component.translatable(ModuleVariants.byId(variant).orElse(ModuleVariants.byId(ModuleVariants.DEFAULT)
                .orElseThrow()).translationKey());
    }

    /** Label of the button that opens the picker: "Model: <current name>". */
    static String buttonLabel(String variant) {
        return Component.translatable(ModuleVariantPickerScreen.KEY + "button", name(variant)).getString();
    }

    /**
     * The request for a pick: {@code ownerPos}, {@code column}, {@code row} locate the module in the table that owns it
     * (what the screen payloads carry) and {@code token} is the installation token the screen was opened with.
     */
    static SetModuleVariantPayload request(BlockPos ownerPos, int column, int row, String variant, UUID token) {
        return new SetModuleVariantPayload(ownerPos, column, row, variant, token);
    }

    /** Sends a request unless the module type does not offer the variant (the server would ignore it anyway). */
    static void send(Consumer<SetModuleVariantPayload> sender, String moduleType, SetModuleVariantPayload request) {
        if (ModuleVariants.isValid(moduleType, request.variant())) sender.accept(request);
    }
}
