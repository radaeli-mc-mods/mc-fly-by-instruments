package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

/**
 * The fill bar of a Gauge Module, drawn on its lens as a lit display (guide §9.4): unlit flat colour, so it reads in
 * any light, in one pass above the lens. Brass while normal, amber at caution, red at warning; the empty part of the
 * lens stays dark, and a source that cannot be read shows a dim dashed strip.
 */
final class GaugeModuleRenderer {
    private static final RenderType FLAT = RenderType.create("aeronautics_fly_by_instruments_gauge_bar",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1024, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setLayeringState(RenderStateShard.POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false));

    // Lens of gauge_module_2x1 (model units): X 4..12, Z 7..9, top at Y 2.
    static final float LENS_WEST = 4, LENS_EAST = 12, LENS_NORTH = 7, LENS_SOUTH = 9, SURFACE = 2.02f;
    /** Palette colours with a function (guide §6, §9.4): brass, caution amber, warning redstone. */
    static final int NORMAL = 0xE4B763, CAUTION = 0xFFEB8C, WARNING = 0xFD0000, NO_DATA = 0x5A5A5A;

    private GaugeModuleRenderer() {}

    static int color(GaugeModuleLogic.Display display) {
        if (!display.ok()) return NO_DATA;
        return display.severity() >= 3 ? WARNING : display.severity() >= 2 ? CAUTION : NORMAL;
    }

    /** Length of the lit part of the bar, in model units. */
    static float barLength(GaugeModuleLogic.Display display) {
        return display.ok() ? (LENS_EAST - LENS_WEST) * display.ratio() : 0;
    }

    /**
     * @param poses positioned at the module origin (the model's own frame, in blocks), already turned
     */
    static void render(PoseStack poses, MultiBufferSource buffers, GaugeModuleLogic.Display display) {
        poses.pushPose();
        poses.scale(1 / 16f, 1 / 16f, 1 / 16f);
        var pose = poses.last();
        var flat = buffers.getBuffer(FLAT);
        int color = color(display);
        if (!display.ok()) {
            // No reading: three dim dashes across the lens, like "---" on a display.
            for (int dash = 0; dash < 3; dash++) {
                float west = LENS_WEST + 1 + dash * 2.25f;
                quad(flat, pose, west, 7.75f, west + 1.5f, 8.25f, color, 200);
            }
        } else {
            float length = barLength(display);
            if (length > 0.01f) quad(flat, pose, LENS_WEST, LENS_NORTH, LENS_WEST + length, LENS_SOUTH, color, 255);
            // Quarter marks over the empty part keep the scale readable.
            for (int mark = 1; mark < 4; mark++) {
                float x = LENS_WEST + mark * 2;
                if (x > LENS_WEST + length) quad(flat, pose, x - 0.1f, LENS_NORTH, x + 0.1f, LENS_NORTH + 0.6f,
                        0x949188, 200);
            }
        }
        poses.popPose();
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, float x0, float z0, float x1, float z1,
                             int color, int alpha) {
        int r = color >> 16 & 0xFF, g = color >> 8 & 0xFF, b = color & 0xFF;
        buffer.addVertex(pose, x0, SURFACE, z0).setColor(r, g, b, alpha);
        buffer.addVertex(pose, x0, SURFACE, z1).setColor(r, g, b, alpha);
        buffer.addVertex(pose, x1, SURFACE, z1).setColor(r, g, b, alpha);
        buffer.addVertex(pose, x1, SURFACE, z0).setColor(r, g, b, alpha);
    }
}
