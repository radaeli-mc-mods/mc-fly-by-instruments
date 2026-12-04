package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Host screen contract for {@link FrequencyPickerScreen}. */
interface FrequencyPickerHost {
    Screen parentScreen();
    String channelLabel();
    SensorOutputConfig.FrequencyPair frequencies();
    boolean selected(boolean first);
    void selectSlot(boolean first);
    void clearSlot(boolean first);
    void pick(ItemStack stack);
    void dropFrequency(boolean first, ItemStack stack);
    String linkStatusKey();
    List<ItemStack> inventory();
}
