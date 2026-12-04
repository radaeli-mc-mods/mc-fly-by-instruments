package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig.Channel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Redstone Link frequency picker opened from any host screen's Link slots: the pair's two slots
 * on top, the player's inventory and hotbar below. Clicking an item copies it (never consumed)
 * into the armed slot, dragging it onto a slot puts it there; changes apply at once through the
 * host screen, which this one returns to.
 */
public final class FrequencyPickerScreen extends HudScreen {
    private static final String GUI = SensorOutputConfigScreen.GUI;
    private static final int WIDTH = 9 * (HudPanel.SLOT + 1) + 2 * HudPanel.PAD + 2;
    private static final int HOTBAR = 9;

    private final FrequencyPickerHost host;

    FrequencyPickerScreen(SensorOutputConfigScreen parent, Channel channel) {
        this(new SensorHost(parent, channel));
    }

    FrequencyPickerScreen(FrequencyPickerHost host) {
        super(Component.translatable(GUI + "picker"));
        this.host = host;
    }

    Screen parentScreen() {
        return host.parentScreen();
    }

    @Override
    protected HudPanel build() {
        var pair = host.frequencies();
        String slotTooltip = tr(GUI + "picker_slot_tooltip");
        HudPanel panel = new HudPanel(WIDTH)
                .header(tr(GUI + "picker"), host.channelLabel())
                .items(tr(GUI + "link"), List.of(
                        new HudPanel.Slot(pair.first(), SensorOutputConfigScreen.FIRST_FREQUENCY_COLOR,
                                host.selected(true), () -> host.selectSlot(true),
                                () -> host.clearSlot(true), slotTooltip,
                                stack -> host.dropFrequency(true, stack)),
                        new HudPanel.Slot(pair.second(), SensorOutputConfigScreen.SECOND_FREQUENCY_COLOR,
                                host.selected(false), () -> host.selectSlot(false),
                                () -> host.clearSlot(false), slotTooltip,
                                stack -> host.dropFrequency(false, stack))),
                        tr(host.linkStatusKey()), HudPanel.palette().mutedText());
        panel.tooltip(tr(GUI + "frequency_picker_tooltip"));

        List<ItemStack> items = host.inventory();
        panel.section(tr(GUI + "inventory"));
        panel.grid(slots(items, HOTBAR, items.size()), 9);
        panel.grid(slots(items, 0, Math.min(HOTBAR, items.size())), 9);
        panel.buttons(List.of(tr(GUI + "done")), List.of(this::onClose));
        return panel;
    }

    private List<HudPanel.Slot> slots(List<ItemStack> items, int from, int to) {
        List<HudPanel.Slot> result = new ArrayList<>();
        for (int index = from; index < to; index++) {
            ItemStack stack = items.get(index).copyWithCount(1);
            result.add(new HudPanel.Slot(stack, 0, false, stack.isEmpty() ? null : () -> host.pick(stack),
                    null, ""));
        }
        return result;
    }

    /** ESC and Done go back to the host screen, not out of the game menu. */
    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(host.parentScreen());
    }

    private record SensorHost(SensorOutputConfigScreen parent, Channel channel) implements FrequencyPickerHost {
        @Override public Screen parentScreen() { return parent; }
        @Override public String channelLabel() { return parent.channelLabel(channel); }
        @Override public SensorOutputConfig.FrequencyPair frequencies() { return parent.config().frequencies(channel); }
        @Override public boolean selected(boolean first) { return parent.selected(channel, first); }
        @Override public void selectSlot(boolean first) { parent.selectSlot(channel, first); }
        @Override public void clearSlot(boolean first) { parent.clearSlot(channel, first); }
        @Override public void pick(ItemStack stack) { parent.pick(channel, stack); }
        @Override public void dropFrequency(boolean first, ItemStack stack) { parent.dropFrequency(channel, first, stack); }
        @Override public String linkStatusKey() { return parent.linkStatusKey(channel); }
        @Override public List<ItemStack> inventory() { return parent.inventory(); }
    }
}
