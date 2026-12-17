package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class PanelInputDataTest {
    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());

    @Test
    void nbtRoundTripsAllFieldsAndClampsOutOfRangeValues() {
        PanelInputData data = new PanelInputData();
        data.setFrequencies(new SensorOutputConfig.FrequencyPair(new ItemStack(Items.LEVER), new ItemStack(Items.REDSTONE)));
        data.setSwitchAction(PanelInputData.SwitchAction.GPWS_INHIBIT);
        data.setSwitchOn(true);
        data.setInverted(true);
        data.setGpwsTarget("terrain");
        data.setButtonAction(PanelInputData.ButtonAction.REDSTONE_LINK_PULSE);
        data.setPulseTicks(999);
        data.setDialAction(PanelInputData.DialAction.LUA_INPUT);
        data.setDialSteps(12);
        data.setDialValue(99);

        assertEquals(PanelInputData.MAX_PULSE_TICKS, data.pulseTicks());
        assertEquals(12, data.dialValue());

        CompoundTag saved = data.save(REGISTRIES);
        PanelInputData restored = PanelInputData.load(saved, REGISTRIES);
        assertEquals(data, restored);
    }

    @Test
    void transmittedPowerFollowsModePolarityAndDialSteps() {
        PanelInputData data = new PanelInputData();
        data.setFrequencies(new SensorOutputConfig.FrequencyPair(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.LEVER)));

        assertTrue(data.transmitsLink(PanelInputData.SWITCH));
        assertEquals(0, data.transmittedPower(PanelInputData.SWITCH, false));
        data.setSwitchOn(true);
        assertEquals(15, data.transmittedPower(PanelInputData.SWITCH, false));
        data.setInverted(true);
        assertEquals(0, data.transmittedPower(PanelInputData.SWITCH, false));

        data.setButtonAction(PanelInputData.ButtonAction.REDSTONE_LINK_PULSE);
        assertTrue(data.transmitsLink(PanelInputData.BUTTON));
        assertEquals(0, data.transmittedPower(PanelInputData.BUTTON, false));
        assertEquals(15, data.transmittedPower(PanelInputData.BUTTON, true));

        data.setDialAction(PanelInputData.DialAction.REDSTONE_LINK);
        data.setDialSteps(3);
        data.setDialValue(0);
        assertEquals(0, data.transmittedPower(PanelInputData.DIAL, false));
        data.setDialValue(1);
        assertEquals(5, data.transmittedPower(PanelInputData.DIAL, false));
        data.setDialValue(3);
        assertEquals(15, data.transmittedPower(PanelInputData.DIAL, false));

        data.setDialAction(PanelInputData.DialAction.GPWS_SENSITIVITY);
        assertFalse(data.transmitsLink(PanelInputData.DIAL));
        assertEquals(2, data.effectiveDialSteps());
    }

    @Test
    void theNavigationDisplayActionsHaveTheirOwnShapeAndSurviveASave() {
        var data = new PanelInputData();
        data.setDialAction(PanelInputData.DialAction.ND_RANGE);
        assertFalse(data.transmitsLink(PanelInputData.DIAL));
        assertEquals(NavDisplayData.RANGES.size() - 1, data.effectiveDialSteps(), "One position per range");
        data.setDialValue(99);
        assertEquals(NavDisplayData.RANGES.size() - 1, data.dialValue(), "Clamped to the last range");
        data.setButtonAction(PanelInputData.ButtonAction.ND_TERRAIN);
        assertEquals(PanelInputData.ButtonAction.ND_TERRAIN,
                PanelInputData.load(data.save(REGISTRIES), REGISTRIES).buttonAction());
        data.setButtonAction(PanelInputData.ButtonAction.ND_MODE);
        var loaded = PanelInputData.load(data.save(REGISTRIES), REGISTRIES);
        assertEquals(PanelInputData.DialAction.ND_RANGE, loaded.dialAction());
        assertEquals(PanelInputData.ButtonAction.ND_MODE, loaded.buttonAction());
        assertEquals(NavDisplayData.RANGES.size() - 1, loaded.dialValue());
        assertEquals(0, loaded.transmittedPower(PanelInputData.BUTTON, true), "It is not a Redstone Link pulse");
    }

    @Test
    void theEicasPageActionsHaveOnePositionPerPageAndSurviveASave() {
        var data = new PanelInputData();
        data.setDialAction(PanelInputData.DialAction.EICAS_PAGE);
        assertFalse(data.transmitsLink(PanelInputData.DIAL));
        assertEquals(5, data.effectiveDialSteps(), "six pages, positions 0 to 5");
        data.setDialValue(99);
        assertEquals(5, data.dialValue());
        data.setButtonAction(PanelInputData.ButtonAction.EICAS_PAGE);
        var loaded = PanelInputData.load(data.save(REGISTRIES), REGISTRIES);
        assertEquals(PanelInputData.DialAction.EICAS_PAGE, loaded.dialAction());
        assertEquals(PanelInputData.ButtonAction.EICAS_PAGE, loaded.buttonAction());
        assertEquals(0, loaded.transmittedPower(PanelInputData.BUTTON, true), "It is not a Redstone Link pulse");
    }

    @Test
    void theSelectedAltitudeDialHasFortyOnePositionsAndSurvivesASave() {
        var data = new PanelInputData();
        data.setDialAction(PanelInputData.DialAction.SELECTED_ALTITUDE);
        assertFalse(data.transmitsLink(PanelInputData.DIAL));
        assertEquals(AltitudeModuleData.DIAL_STEPS, data.effectiveDialSteps());
        data.setDialValue(999);
        assertEquals(AltitudeModuleData.DIAL_STEPS, data.dialValue(), "Clamped to the last position");
        var loaded = PanelInputData.load(data.save(REGISTRIES), REGISTRIES);
        assertEquals(PanelInputData.DialAction.SELECTED_ALTITUDE, loaded.dialAction());
        assertEquals(AltitudeModuleData.DIAL_STEPS, loaded.dialValue());
    }
}
