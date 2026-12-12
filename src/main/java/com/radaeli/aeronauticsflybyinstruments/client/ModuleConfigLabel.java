package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.LampIndication;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Floating label beside the crosshair while a Create wrench points at a lamp or buzzer (plan
 * §5.4): the current indication and the next one the scroll would pick, or the buzzer's volume.
 * Same panel language as the screens, smaller (visual guide §12).
 */
public final class ModuleConfigLabel {
    private static final float SCALE = 0.85f;
    private static final int WIDTH = 150;
    private static final String KEY = "gui.aeronautics_fly_by_instruments.panel.";

    private ModuleConfigLabel() {}

    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID,
                "module_config_label"), ModuleConfigLabel::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.screen != null || minecraft.options.hideGui
                || !ModularTableBaseBlock.isCreateWrench(player.getMainHandItem())
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || !(player.level().getBlockEntity(hit.getBlockPos()) instanceof ModularTableBlockEntity table)) return;
        var placed = TableInteraction.target(table, hit.getDirection(), hit.getLocation()).module();
        if (placed == null) return;
        var module = placed.module();
        var owner = placed.owner();
        if (PanelInputData.isInputType(module.type())) {
            var data = owner.inputDataAt(module.column(), module.row()).orElseGet(PanelInputData::new);
            HudPanel panel = new HudPanel(WIDTH);
            String name = Component.translatable(KEY + "module." + module.type()).getString();
            String hint = PanelInputData.DIAL.equals(module.type())
                    ? Component.translatable(KEY + "scroll_hint").getString() : "";
            panel.header(name, hint);
            switch (module.type()) {
                case PanelInputData.SWITCH -> {
                    panel.row(Component.translatable("gui.aeronautics_fly_by_instruments.panel_input.mode").getString(),
                            Component.translatable("gui.aeronautics_fly_by_instruments.panel_input.switch."
                                    + data.switchAction().name().toLowerCase(java.util.Locale.ROOT)).getString());
                    panel.row(Component.translatable("gui.aeronautics_fly_by_instruments.panel_input.state").getString(),
                            Component.translatable(KEY + (data.switchOn() ? "state_on" : "state_off")).getString());
                }
                case PanelInputData.BUTTON -> panel.row(
                        Component.translatable("gui.aeronautics_fly_by_instruments.panel_input.action").getString(),
                        Component.translatable("gui.aeronautics_fly_by_instruments.panel_input.button."
                                + data.buttonAction().name().toLowerCase(java.util.Locale.ROOT)).getString());
                case PanelInputData.DIAL -> {
                    panel.row(Component.translatable("gui.aeronautics_fly_by_instruments.panel_input.mode").getString(),
                            Component.translatable("gui.aeronautics_fly_by_instruments.panel_input.dial."
                                    + data.dialAction().name().toLowerCase(java.util.Locale.ROOT)).getString());
                    panel.row(Component.translatable("gui.aeronautics_fly_by_instruments.panel_input.value").getString(),
                            data.dialValue() + " / " + data.effectiveDialSteps());
                }
                default -> { }
            }
            drawPanel(graphics, minecraft, panel);
            return;
        }
        if (module.type().equals(ModularTableBlockEntity.GAUGE)) {
            var display = owner.gaugeDisplayAt(module.column(), module.row());
            HudPanel panel = new HudPanel(WIDTH);
            panel.header(Component.translatable(KEY + "module.gauge").getString(), GaugeScreen.reading(display));
            panel.row(Component.translatable(GaugeScreen.KEY + "source").getString(), GaugeScreen.sourceName(display));
            drawPanel(graphics, minecraft, panel);
            return;
        }
        if (module.type().equals(ModularTableBlockEntity.AURAL_WARNING)) {
            var data = owner.auralWarningAt(module.column(), module.row()).orElse(null);
            if (data == null) return;
            HudPanel panel = new HudPanel(WIDTH);
            panel.header(Component.translatable(KEY + "module.aural_warning").getString(), "");
            panel.row(Component.translatable(KEY + "volume").getString(), data.volume() + "%");
            panel.row(Component.translatable(AuralWarningScreen.KEY + "minimums").getString(),
                    AuralWarningScreen.minimumsLabel(owner.effectiveMinimums(data)));
            drawPanel(graphics, minecraft, panel);
            return;
        }
        if (!PanelInputHandler.configurable(placed)) return;
        boolean buzzer = module.type().equals("buzzer");
        String current = owner.indication(module);

        HudPanel panel = new HudPanel(WIDTH);
        String name = Component.translatable(KEY + "module." + module.type()).getString();
        LampIndication.Color accent = buzzer ? LampIndication.color(current, 0) : owner.lampColor(module);
        panel.accent(accent == LampIndication.Color.RED
                ? HudPanel.palette().error() : HudPanel.palette().warning());
        panel.header(name, Component.translatable(KEY + "scroll_hint").getString());
        panel.choice(PanelScreen.indicationLabel(current), "", true, true, null);
        String next = LampIndication.next(buzzer ? "buzzer" : "lamp", current, 1);
        if (!next.equals(current)) panel.choice(PanelScreen.indicationLabel(next), "", false, true, null);
        if (buzzer) panel.row(Component.translatable(KEY + "volume").getString(), module.buzzerVolume() + "%");
        drawPanel(graphics, minecraft, panel);
    }

    private static void drawPanel(GuiGraphics graphics, Minecraft minecraft, HudPanel panel) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.scale(SCALE, SCALE, 1);
        int x = Math.round((graphics.guiWidth() / 2f + 12) / SCALE);
        int y = Math.round((graphics.guiHeight() / 2f - panel.height() * SCALE / 2) / SCALE);
        panel.draw(graphics, minecraft.font, x, y, -1, -1, null);
        pose.popPose();
    }
}
