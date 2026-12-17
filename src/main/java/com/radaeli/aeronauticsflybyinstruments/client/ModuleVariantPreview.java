package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.panel.LampIndication;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the real model of a module variant in the GUI, through the same pieces the table renderer uses: the housing
 * and its moving parts (switch lever, button cap, dial knob), the lamp states, the gauge bar or needle, the attitude
 * lens and the FMS compass. Clipped by a scissor, depth tested, lit as 3D items; the lighting and the depth buffer
 * are put back before it returns so nothing leaks into the text and widgets drawn after.
 */
final class ModuleVariantPreview {
    private ModuleVariantPreview() {}

    private static final int LIGHT = LightTexture.FULL_BRIGHT, OVERLAY = OverlayTexture.NO_OVERLAY;
    /** Share of the half viewport the bounding sphere of the model fills. */
    private static final float FILL = 0.84f;

    private static LampModuleRenderer lamp, lamp2x1;

    private static LampModuleRenderer lamps(boolean wide) {
        if (lamp == null) {
            lamp = new LampModuleRenderer(ModBlocks.LAMP_MODULE.get());
            lamp2x1 = new LampModuleRenderer(ModBlocks.LAMP_MODULE_2X1.get());
        }
        return wide ? lamp2x1 : lamp;
    }

    /**
     * Draws the viewport content. The caller has already drawn the frame and the background; {@code seconds} is a
     * running clock for the demo animations.
     */
    static void render(GuiGraphics graphics, ModuleVariantPickerLayout.Rect view, String type, String variant,
                       ModuleVariantPreviewSpec.State state, ModuleVariantCamera camera, double seconds) {
        if (view.width() <= 2 || view.height() <= 2) return;
        var minecraft = Minecraft.getInstance();
        var bounds = ModuleVariantPreviewSpec.bounds(type, state.wedge);
        float scale = FILL * Math.min(view.width(), view.height()) / 2f / bounds.radius();

        // The background and the frame go out first, then everything below happens inside the scissor.
        graphics.flush();
        graphics.enableScissor(view.x0(), view.y0(), view.x1(), view.y1());
        var poses = graphics.pose();
        poses.pushPose();
        // The y flip of GUI space, as the vanilla item renderer does; z 150 keeps the model in front of the background.
        poses.translate((view.x0() + view.x1()) / 2f, (view.y0() + view.y1()) / 2f, 150);
        poses.scale(scale, -scale, scale);
        poses.mulPose(Axis.XP.rotationDegrees(camera.pitch()));
        poses.mulPose(Axis.YP.rotationDegrees(camera.yaw()));
        poses.translate(-bounds.centerX() / 16f, -bounds.centerY() / 16f, -bounds.centerZ() / 16f);

        Lighting.setupFor3DItems();
        RenderSystem.enableDepthTest();
        var buffers = minecraft.renderBuffers().bufferSource();
        // No shader pack applies in a GUI: the displays keep their flat pass here.
        DisplayRenderTypes.guiPreview(() -> draw(type, variant, state, seconds, poses, buffers));
        // End the batch here, inside the scissor and with the depth test on (GuiGraphics.flush switches it off).
        buffers.endBatch();
        // The model's depth must not hide what is drawn next: clear it inside the scissor only.
        RenderSystem.clear(com.mojang.blaze3d.platform.GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        poses.popPose();
        Lighting.setupForFlatItems();
        graphics.disableScissor();
        RenderSystem.enableDepthTest();
    }

    /** Draws the module at the pose's origin: the model frame, in blocks, as the table renderer does after its mount. */
    private static void draw(String type, String variant, ModuleVariantPreviewSpec.State state, double seconds,
                             PoseStack poses, MultiBufferSource buffers) {
        var minecraft = Minecraft.getInstance();
        switch (type) {
            case "lamp", "lamp_2x1" -> lamps("lamp_2x1".equals(type)).render(variant, state.on ? 15 : 0,
                    state.amber ? LampIndication.Color.AMBER : LampIndication.Color.RED, minecraft.level, poses,
                    buffers, LIGHT, OVERLAY);
            case "buzzer" -> item(ModuleVariantModels.stack(ModBlocks.BUZZER_MODULE.get(), variant, 0), poses,
                    buffers.getBuffer(Sheets.cutoutBlockSheet()));
            case "aural_warning" -> item(ModuleVariantModels.stack(ModBlocks.AURAL_WARNING_MODULE.get(), variant, 0),
                    poses, buffers.getBuffer(Sheets.cutoutBlockSheet()));
            case "fms" -> {
                item(ModuleVariantModels.stack(ModBlocks.FMS_MODULE.get(), variant, 0), poses,
                        buffers.getBuffer(Sheets.solidBlockSheet()));
                FmsCompassRenderer.render(poses, buffers, 1f, ModuleVariantPreviewSpec.compassHeading(seconds),
                        ModuleVariantPreviewSpec.COMPASS_BEARING, 1f);
            }
            case PanelCoordinates.ATTITUDE_INDICATOR, PanelCoordinates.ATTITUDE_INDICATOR_3X3 -> {
                var module = PanelCoordinates.ATTITUDE_INDICATOR_3X3.equals(type)
                        ? ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE.get() : ModBlocks.ATTITUDE_INDICATOR_MODULE.get();
                // Item model states by custom model data: 2 the wedge of a floor table, 1 the flat plate.
                item(ModuleVariantModels.stack(module, variant, state.wedge ? 2 : 1), poses,
                        buffers.getBuffer(Sheets.solidBlockSheet()));
                AttitudeDisplayRenderer.render(poses, buffers, AttitudeDisplayRenderer.Lens.of(type), state.wedge,
                        AttitudeDisplayMock.sample(seconds), 0);
            }
            case PanelCoordinates.NAVIGATION_DISPLAY, PanelCoordinates.NAVIGATION_DISPLAY_3X3 -> {
                var module = PanelCoordinates.NAVIGATION_DISPLAY_3X3.equals(type)
                        ? ModBlocks.NAVIGATION_DISPLAY_3X3_MODULE.get() : ModBlocks.NAVIGATION_DISPLAY_MODULE.get();
                item(ModuleVariantModels.stack(module, variant, state.wedge ? 2 : 1), poses,
                        buffers.getBuffer(Sheets.solidBlockSheet()));
                NavDisplayRenderer.render(poses, buffers, NavDisplayRenderer.Lens.of(type), state.wedge,
                        NavDisplayState.NO_DATA, 0);
            }
            case PanelCoordinates.ALTIMETER, PanelCoordinates.VERTICAL_SPEED_INDICATOR,
                    PanelCoordinates.ALTIMETER_2X2, PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2 -> {
                // The desk wedge of a floor table or the flat housing / plate of the others, with a live demo screen.
                item(ModularTableRenderer.altitudeStack(type, state.wedge, variant, false), poses,
                        buffers.getBuffer(Sheets.solidBlockSheet()));
                AltitudeDisplayRenderer.render(poses, buffers, ModularTableRenderer.altitudeKind(type),
                        AltitudeDisplayRenderer.Lens.of(type, state.wedge), ModuleVariantPreviewSpec.altitudeDemo(seconds),
                        0, false);
            }
            case PanelCoordinates.TURN_COORDINATOR, PanelCoordinates.TURN_COORDINATOR_2X2 -> {
                item(ModularTableRenderer.turnStack(type, state.wedge, variant), poses,
                        buffers.getBuffer(Sheets.solidBlockSheet()));
                TurnCoordinatorDisplayRenderer.render(poses, buffers,
                        TurnCoordinatorDisplayRenderer.Lens.of(PanelCoordinates.isTurnCoordinator2x2(type), state.wedge),
                        ModuleVariantPreviewSpec.turnDemo(seconds), 0);
            }
            case PanelCoordinates.EICAS_TILE -> {
                // The renderer lays the tile on its cell: undo that to stand it at the origin of the model frame.
                poses.pushPose();
                poses.translate(1 / 3.0, -PanelCoordinates.SURFACE, 1 / 3.0);
                EicasScreenRenderer.render(minecraft.level, poses, buffers, LIGHT, OVERLAY, 0, 0, 1, 1, variant, 0,
                        ModuleVariantModels.stack(ModBlocks.EICAS_SCREEN_TILE_MODULE.get(), variant, 1),
                        ModuleVariantPreviewSpec.eicasDemo(seconds),
                        com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.DisplayMode.AUTO, 0);
                poses.popPose();
            }
            case PanelInputData.SWITCH -> {
                standalone(variant, state.on ? ModuleVariantModels.SWITCH_ON : ModuleVariantModels.SWITCH_OFF, poses,
                        buffers);
                if (state.on) {
                    poses.pushPose();
                    // The same nudge the table gives the glow so both lips float off the housing.
                    poses.translate(0.5f, 0.002f, 0.5f);
                    poses.scale(1, 1, 1 + 0.002f / (2 / 16f));
                    poses.translate(-0.5f, 0, -0.5f);
                    emissive(variant, ModuleVariantModels.SWITCH_INDICATOR, poses, buffers);
                    poses.popPose();
                }
                poses.pushPose();
                ModularTableRenderer.tiltLever(poses, state.on);
                standalone(variant, ModuleVariantModels.SWITCH_LEVER, poses, buffers);
                poses.popPose();
            }
            case PanelInputData.BUTTON -> {
                standalone(variant, ModuleVariantModels.BUTTON_HOUSING, poses, buffers);
                poses.pushPose();
                if (state.on) poses.translate(0, -1.0 / 16.0, 0);
                standalone(variant, state.on ? ModuleVariantModels.BUTTON_CAP_ON : ModuleVariantModels.BUTTON_CAP_OFF,
                        poses, buffers);
                poses.popPose();
            }
            case PanelInputData.DIAL -> {
                standalone(variant, ModuleVariantModels.DIAL_HOUSING, poses, buffers);
                poses.pushPose();
                ModularTableRenderer.turnKnob(poses, ModuleVariantPreviewSpec.dialFraction(seconds));
                standalone(variant, ModuleVariantModels.DIAL_KNOB, poses, buffers);
                poses.popPose();
            }
            case "gauge" -> {
                standalone(variant, ModuleVariantModels.GAUGE_HOUSING, poses, buffers);
                float ratio = ModuleVariantPreviewSpec.gaugeRatio(seconds);
                GaugeModuleRenderer.render(poses, buffers, new GaugeModuleLogic.Display("ok", "stress", "", ratio,
                        ModuleVariantPreviewSpec.gaugeSeverity(ratio)), variant);
            }
            default -> { }
        }
    }

    /** The module item of a type, wearing the variant, for the 16 px icon of the list rows. */
    static ItemStack iconStack(String type, String variant) {
        var item = switch (type) {
            case "lamp" -> ModBlocks.LAMP_MODULE.get();
            case "lamp_2x1" -> ModBlocks.LAMP_MODULE_2X1.get();
            case "buzzer" -> ModBlocks.BUZZER_MODULE.get();
            case "aural_warning" -> ModBlocks.AURAL_WARNING_MODULE.get();
            case "fms" -> ModBlocks.FMS_MODULE.get();
            case PanelCoordinates.ATTITUDE_INDICATOR -> ModBlocks.ATTITUDE_INDICATOR_MODULE.get();
            case PanelCoordinates.ATTITUDE_INDICATOR_3X3 -> ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE.get();
            case PanelCoordinates.NAVIGATION_DISPLAY -> ModBlocks.NAVIGATION_DISPLAY_MODULE.get();
            case PanelCoordinates.NAVIGATION_DISPLAY_3X3 -> ModBlocks.NAVIGATION_DISPLAY_3X3_MODULE.get();
            case PanelInputData.SWITCH -> ModBlocks.SWITCH_MODULE.get();
            case PanelInputData.BUTTON -> ModBlocks.BUTTON_MODULE.get();
            case PanelInputData.DIAL -> ModBlocks.DIAL_MODULE.get();
            case "gauge" -> ModBlocks.GAUGE_MODULE.get();
            case PanelCoordinates.EICAS_TILE -> ModBlocks.EICAS_SCREEN_TILE_MODULE.get();
            default -> null;
        };
        return item == null ? ItemStack.EMPTY : ModuleVariantModels.stack(item, variant, 0);
    }

    /** A module drawn through its item model: raw quads, so the item's display transforms never shift it. */
    private static void item(ItemStack stack, PoseStack poses, com.mojang.blaze3d.vertex.VertexConsumer consumer) {
        var minecraft = Minecraft.getInstance();
        var items = minecraft.getItemRenderer();
        var model = items.getModel(stack, minecraft.level, null, 0);
        items.renderModelLists(model, stack, LIGHT, OVERLAY, poses, consumer);
    }

    /** A standalone part, the variant's own or the standard one it falls back to. */
    private static void standalone(String variant, String part, PoseStack poses, MultiBufferSource buffers) {
        var minecraft = Minecraft.getInstance();
        var model = minecraft.getModelManager().getModel(ModuleVariantModels.model(variant, part));
        minecraft.getBlockRenderer().getModelRenderer().renderModel(poses.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model, 1f, 1f, 1f, LIGHT, OVERLAY);
    }

    private static void emissive(String variant, String part, PoseStack poses, MultiBufferSource buffers) {
        var model = Minecraft.getInstance().getModelManager().getModel(ModuleVariantModels.model(variant, part));
        var out = buffers.getBuffer(LampRenderTypes.EMISSIVE);
        ModularTableRenderer.forEachQuad(model, quad -> out.putBulkData(poses.last(), quad, 1f, 1f, 1f, 1f,
                LightTexture.FULL_BRIGHT, OVERLAY));
    }
}
