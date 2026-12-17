package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.PanelInputScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.network.PanelScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SetModuleVariantPayload;
import com.radaeli.aeronauticsflybyinstruments.network.GaugeScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleRotation;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** The host contract and the picks of the model picker, without a window. */
class ModuleVariantPickerScreenTest {
    private static final UUID TOKEN = UUID.randomUUID();
    private static final BlockPos OWNER = new BlockPos(5, 70, -9);

    private static final class FakeHost implements ModuleVariantHost {
        final String type;
        String variant;
        final List<String> chosen = new ArrayList<>();

        FakeHost(String type, String variant) {
            this.type = type;
            this.variant = variant;
        }

        @Override public Screen parentScreen() { return null; }
        @Override public String moduleType() { return type; }
        @Override public String moduleName() { return type; }
        @Override public String variant() { return variant; }
        @Override public void chooseVariant(String next) { chosen.add(next); }
    }

    @Test
    void theModelButtonIsOfferedOnlyWhenTheModuleHasMoreThanOneLook() {
        for (String type : ModuleRotation.TYPES) {
            // The Aural Warning Module ships its standard look only until its final model brings finishes.
            if (type.equals("aural_warning")) continue;
            // The altitude instruments ship their standard look only until their finishes arrive.
            if (type.equals("altimeter") || type.equals("vertical_speed_indicator")
                    || type.equals("turn_coordinator")) continue;
            assertTrue(ModuleVariantHost.offered(type), type + " has finishes");
        }
        assertFalse(ModuleVariantHost.offered("aural_warning"));
        assertFalse(ModuleVariantHost.offered("altimeter"));
        assertFalse(ModuleVariantHost.offered("vertical_speed_indicator"));
        assertFalse(ModuleVariantHost.offered("turn_coordinator"), "the 1x1 ships its standard look only");
        assertTrue(ModuleVariantHost.offered("turn_coordinator_2x2"));
        assertFalse(ModuleVariantHost.offered("avionics_computer"));
        assertFalse(ModuleVariantHost.offered(""));
        assertFalse(ModuleVariantHost.offered(null));
    }

    @Test
    void theButtonNamesTheCurrentLook() {
        // No language is loaded in a unit test, so the label is the key of the button; the name is its argument.
        assertTrue(ModuleVariantHost.buttonLabel("brass").contains("module_variant.button"));
        assertEquals("variant.aeronautics_fly_by_instruments.brass", ModuleVariantHost.name("brass").getString());
        assertEquals("variant.aeronautics_fly_by_instruments.default",
                ModuleVariantHost.name("no_such_look").getString());
    }

    @Test
    void thePickerOpensOnTheModulesVariantAndOffersTheTypesList() {
        var screen = new ModuleVariantPickerScreen(new FakeHost("switch", "guarded"));
        assertEquals("guarded", screen.selected());
        assertEquals("default", new ModuleVariantPickerScreen(new FakeHost("fms", "industrial")).selected(),
                "a look the type does not offer opens on the standard one");
    }

    @Test
    void aPickUpdatesTheSelectionAtOnceAndAsksTheHostOnce() {
        var host = new FakeHost("lamp", "default");
        var screen = new ModuleVariantPickerScreen(host);
        screen.select("jewel");
        screen.select("jewel");
        assertEquals("jewel", screen.selected());
        assertEquals(List.of("jewel"), host.chosen);
        screen.select("horn");
        screen.select(null);
        assertEquals("jewel", screen.selected(), "a look of another module is refused");
        assertEquals(List.of("jewel"), host.chosen);
    }

    @Test
    void anUnknownLookIsNeverSent() {
        var sent = new ArrayList<SetModuleVariantPayload>();
        ModuleVariantHost.send(sent::add, "fms", ModuleVariantHost.request(OWNER, 1, 2, "industrial", TOKEN));
        assertTrue(sent.isEmpty());
        ModuleVariantHost.send(sent::add, "fms", ModuleVariantHost.request(OWNER, 1, 2, "brass", TOKEN));
        assertEquals(1, sent.size());
    }

    @Test
    void thePanelScreenAddressesTheOwnerCellNotThePanelFrame() {
        var payload = new PanelScreenPayload(new BlockPos(1, 2, 3), 4, 5, "lamp", "caution", 100, "ok", false, 1, 0, "",
                TOKEN, ItemStack.EMPTY, ItemStack.EMPTY, 1, "red", List.of(), "brass", OWNER, 1, 2);
        var sent = new ArrayList<SetModuleVariantPayload>();
        var screen = new PanelScreen(payload, ignored -> { }, () -> { });
        screen.variantSender = sent::add;
        assertTrue(screen.hasModelButton());
        assertEquals("brass", screen.variant());
        screen.chooseVariant("jewel");
        assertEquals(1, sent.size());
        var request = sent.getFirst();
        assertEquals(OWNER, request.ownerPos());
        assertEquals(1, request.localColumn());
        assertEquals(2, request.localRow());
        assertEquals("jewel", request.variant());
        assertEquals(TOKEN, request.moduleToken());
    }

    @Test
    void theGeneralPanelHasNoModelButton() {
        var general = new PanelScreenPayload(BlockPos.ZERO, -1, -1, "", "", 0, "ok", false, 0, 0, "", TOKEN,
                ItemStack.EMPTY, ItemStack.EMPTY, 1, "red", List.of());
        assertFalse(new PanelScreen(general, ignored -> { }, () -> { }).hasModelButton());
    }

    @Test
    void theInputScreenAddressesTheOwnerCell() {
        var payload = new PanelInputScreenPayload(new BlockPos(1, 2, 3), 0, 0, PanelInputData.SWITCH,
                new PanelInputData(), false, TOKEN, "default", OWNER, 2, 1);
        var sent = new ArrayList<SetModuleVariantPayload>();
        var screen = new PanelInputScreen(payload, ignored -> { });
        screen.variantSender = sent::add;
        assertTrue(screen.hasModelButton());
        screen.chooseVariant("guarded");
        assertEquals(new SetModuleVariantPayload(OWNER, 2, 1, "guarded", TOKEN), sent.getFirst());
    }

    @Test
    void theGaugeScreenUsesItsOwnTableAndModuleToken() {
        var payload = new GaugeScreenPayload(OWNER, 1, 0, "", List.of(), GaugeModuleLogic.Display.NO_SOURCE, "default",
                TOKEN);
        var sent = new ArrayList<SetModuleVariantPayload>();
        var screen = new GaugeScreen(payload, ignored -> { });
        screen.variantSender = sent::add;
        assertTrue(screen.hasModelButton());
        screen.chooseVariant("needle");
        assertEquals(new SetModuleVariantPayload(OWNER, 1, 0, "needle", TOKEN), sent.getFirst());
        assertTrue(ModuleVariants.isValid("gauge", "needle"));
    }

    @Test
    void theAttitudeScreenAddressesItsOriginCellWithTheModuleToken() {
        var payload = new com.radaeli.aeronauticsflybyinstruments.network.AttitudeIndicatorScreenPayload(OWNER, 1, 2,
                TOKEN, "ok", "ok", "ok", 0, 0, 0, true, "ok", 0, true, "auto", "andesite");
        var sent = new ArrayList<SetModuleVariantPayload>();
        var screen = new AttitudeIndicatorScreen(payload, ignored -> { });
        screen.variantSender = sent::add;
        assertTrue(screen.hasModelButton());
        assertEquals("andesite", screen.variant());
        screen.chooseVariant("brass");
        assertEquals(new SetModuleVariantPayload(OWNER, 1, 2, "brass", TOKEN), sent.getFirst());
    }
}
