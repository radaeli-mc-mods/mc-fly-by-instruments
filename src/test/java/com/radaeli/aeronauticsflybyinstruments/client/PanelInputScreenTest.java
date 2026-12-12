package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.ConfigurePanelInputPayload;
import com.radaeli.aeronauticsflybyinstruments.network.PanelInputScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PanelInputScreenTest {
    @Test
    void switchChangesSendConfigImmediatelyWithModuleToken() {
        var sent = new ArrayList<ConfigurePanelInputPayload>();
        var payload = new PanelInputScreenPayload(BlockPos.ZERO, 0, 0, PanelInputData.SWITCH,
                new PanelInputData(), false, UUID.randomUUID());
        var screen = new PanelInputScreen(payload, sent::add);

        screen.chooseSwitchAction(PanelInputData.SwitchAction.GPWS_INHIBIT);
        screen.stepGpwsTarget(1);
        assertEquals(2, sent.size());
        assertEquals(PanelInputData.SwitchAction.GPWS_INHIBIT, sent.getLast().data().switchAction());
        assertEquals("terrain", sent.getLast().data().gpwsTarget());
        assertEquals(payload.interactionToken(), sent.getLast().interactionToken());
    }

    @Test
    void buttonAndDialSteppersClampAndSetFrequencies() {
        var sent = new ArrayList<ConfigurePanelInputPayload>();
        var buttonPayload = new PanelInputScreenPayload(BlockPos.ZERO, 1, 0, PanelInputData.BUTTON,
                new PanelInputData(), false, UUID.randomUUID());
        var buttonScreen = new PanelInputScreen(buttonPayload, sent::add);

        buttonScreen.chooseButtonAction(PanelInputData.ButtonAction.REDSTONE_LINK_PULSE);
        assertTrue(buttonScreen.build().hasLink());
        buttonScreen.setLinkFrequency(new ItemStack(Items.REDSTONE), new ItemStack(Items.LEVER));
        buttonScreen.stepPulseTicks(100);
        assertEquals(PanelInputData.MAX_PULSE_TICKS, sent.getLast().data().pulseTicks());
        assertTrue(sent.getLast().data().transmitsLink(PanelInputData.BUTTON));

        sent.clear();
        var dialPayload = new PanelInputScreenPayload(BlockPos.ZERO, 2, 0, PanelInputData.DIAL,
                new PanelInputData(), false, UUID.randomUUID());
        var dialScreen = new PanelInputScreen(dialPayload, sent::add);
        dialScreen.stepDialSteps(-100);
        assertEquals(PanelInputData.MIN_DIAL_STEPS, sent.getLast().data().dialSteps());
    }
}
