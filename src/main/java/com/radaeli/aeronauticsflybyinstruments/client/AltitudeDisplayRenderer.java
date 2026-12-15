package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * Draws {@link AltimeterDisplayLayout} or {@link VsiDisplayLayout} on the lens of the Altimeter Module or the Vertical
 * Speed Indicator, in one flat unlit pass like the Navigation Display: it reads as a lit display in any light and
 * shader, and nothing in it can fight the lens for depth.
 *
 * <p>The lens is the top of the housing's glass block (blockbench/altimeter-module-1x1): 4 x 4 model units at y 2,
 * centred on X/Z 8, with screen up toward -Z, as on the Navigation Display plate. One model for every mount; the
 * table turns display instruments so that the top of the screen points away from the pilot.
 */
final class AltitudeDisplayRenderer {
    /** Lens centre and how far over the lens face the screen is drawn, model units. */
    static final float CENTER = 8, LENS_FACE = 2.02f;
    /** Model units per layout unit: the 48 DP layout (12 layout units) on the 4-unit lens. */
    static final float SCALE = 4 / (2 * AttitudeDisplayLayout.HALF);

    enum Kind { ALTIMETER, VSI }

    private AltitudeDisplayRenderer() {}

    /**
     * @param poses positioned at the module origin, in blocks, turned like the housing
     * @param night 0 by day to 1 at night ({@link #night})
     */
    static void render(PoseStack poses, MultiBufferSource buffers, Kind kind, AltitudeDisplayState state, float night,
                       boolean alertLit) {
        if (DisplayRenderTypes.skip()) return;
        poses.pushPose();
        poses.scale(1 / 16f, 1 / 16f, 1 / 16f);
        var pose = poses.last();
        var buffer = DisplayRenderTypes.begin(buffers);
        AttitudeDisplayLayout.Canvas canvas = (color, xy, count) -> emit(buffer, pose, color, xy, count);
        if (kind == Kind.ALTIMETER) AltimeterDisplayLayout.build(canvas, state, night, alertLit);
        else VsiDisplayLayout.build(canvas, state, night);
        buffer.end();
        poses.popPose();
    }

    /** Same night factor as the Attitude Indicator, so the displays of a panel always match. */
    static float night(net.minecraft.world.level.Level level, float partialTick) {
        return AttitudeDisplayRenderer.night(level, partialTick);
    }

    private static void emit(VertexConsumer buffer, PoseStack.Pose pose, int color, float[] xy, int count) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        // Fan of quads around point 0: a triangle becomes a quad with a repeated corner.
        for (int i = 1; i < count - 1; i += 2) {
            vertex(buffer, pose, r, g, b, xy, 0);
            vertex(buffer, pose, r, g, b, xy, i);
            vertex(buffer, pose, r, g, b, xy, i + 1);
            vertex(buffer, pose, r, g, b, xy, Math.min(i + 2, count - 1));
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, int r, int g, int b, float[] xy, int index) {
        float x = xy[index * 2] * SCALE, y = xy[index * 2 + 1] * SCALE;
        buffer.addVertex(pose, CENTER + x, LENS_FACE, CENTER - y).setColor(r, g, b, 255);
    }
}
