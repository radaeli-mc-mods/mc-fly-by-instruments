package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.PanelInputScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.network.PanelScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.minecraft.client.Minecraft;

public final class PanelClient {
    private PanelClient() { }
    public static void register(IEventBus bus) {
        bus.addListener(PanelClient::registerRenderers);
        bus.addListener(PanelClient::registerModels);
        bus.addListener(PanelClient::registerRenderBuffers);
        bus.addListener(ModuleConfigLabel::register);
    }
    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.MODULAR_TABLE_ENTITY.get(), ModularTableRenderer::new);
    }
    private static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(ModularTableRenderer.SWITCH_OFF);
        event.register(ModularTableRenderer.SWITCH_ON);
        event.register(ModularTableRenderer.SWITCH_LEVER);
        event.register(ModularTableRenderer.SWITCH_INDICATOR);
        event.register(ModularTableRenderer.BUTTON_HOUSING);
        event.register(ModularTableRenderer.BUTTON_CAP_OFF);
        event.register(ModularTableRenderer.BUTTON_CAP_ON);
        event.register(ModularTableRenderer.DIAL_HOUSING);
        event.register(ModularTableRenderer.DIAL_KNOB);
        event.register(ModularTableRenderer.GAUGE_HOUSING);
    }
    private static void registerRenderBuffers(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(LampModuleRenderer.EMISSIVE);
    }
    public static void open(PanelScreenPayload payload) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PanelScreen open && open.isFor(payload)) {
            open.accept(payload);
        } else if (minecraft.screen instanceof FrequencyPickerScreen picker
                && picker.parentScreen() instanceof PanelScreen open && open.isFor(payload)) {
            open.accept(payload);
        } else {
            minecraft.setScreen(new PanelScreen(payload));
        }
    }
    public static void openInput(PanelInputScreenPayload payload) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PanelInputScreen open && open.isFor(payload)) {
            open.accept(payload);
        } else if (minecraft.screen instanceof FrequencyPickerScreen picker
                && picker.parentScreen() instanceof PanelInputScreen open && open.isFor(payload)) {
            open.accept(payload);
        } else {
            minecraft.setScreen(new PanelInputScreen(payload));
        }
    }
}
