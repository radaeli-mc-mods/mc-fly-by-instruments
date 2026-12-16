package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * Draws {@link AltimeterDisplayLayout} or {@link VsiDisplayLayout} on the lens of the Altimeter Module or the Vertical
 * Speed Indicator, in one flat unlit pass like the Navigation Display: it reads as a lit display in any light and
 * shader, and nothing in it can fight the lens for depth.
 *
 * <p>Four lenses ({@link Lens}), the same 48 DP layout on each: flat ones face up with screen up toward -Z (the table
 * turns display instruments so that the top of the screen points away from the pilot), upright ones (the desk wedges
 * of floor tables) face +Z with screen up toward +Y. Placements: blockbench/altimeter-module-1x1 (flat glass block,
 * desk wedge) and blockbench/altimeter-module-2x2 (the Attitude Indicator's plate and wedge).
 */
final class AltitudeDisplayRenderer {
    /** Lens centre on X, model units. */
    static final float CENTER = 8;

    enum Kind { ALTIMETER, VSI }

    /** Where the screen is drawn and how big: model units, and the layout frame (the 2x2 adds its extras). */
    enum Lens {
        /** 1x1 on wall and ceiling tables: top of the glass block, 4 x 4 at y 2, centred on X/Z 8. */
        FLAT_1X1(4, false, 2.02f, 8, AltimeterDisplayLayout.Frame.COMPACT),
        /** 1x1 desk wedge on floor tables: south face of the upright screen block, 4 x 4 at z 10, centre y 3. */
        DESK_1X1(4, true, 10.02f, 3, AltimeterDisplayLayout.Frame.COMPACT),
        /** 2x2 plate on wall and ceiling tables: 8 x 8 at y 3, as AttitudeDisplayRenderer's plate. */
        PLATE_2X2(8, false, 3.02f, 8, AltimeterDisplayLayout.Frame.DETAILED),
        /** 2x2 desk wedge on floor tables: 8 x 8 at z 13, centre y 7, as AttitudeDisplayRenderer.Lens.SQUARE. */
        DESK_2X2(8, true, 13.02f, 7, AltimeterDisplayLayout.Frame.DETAILED);

        /** Model units per layout unit: the 48 DP layout (12 layout units) on the lens. */
        final float scale;
        final boolean upright;
        /** How far over the lens face the screen is drawn: y of a flat lens, z of an upright one. */
        final float face;
        /** Lens centre on the other axis: z of a flat lens, y of an upright one. */
        final float centre;
        final AltimeterDisplayLayout.Frame frame;

        Lens(float size, boolean upright, float face, float centre, AltimeterDisplayLayout.Frame frame) {
            this.scale = size / (2 * AttitudeDisplayLayout.HALF);
            this.upright = upright;
            this.face = face;
            this.centre = centre;
            this.frame = frame;
        }

        /** Lens of a module type on a table: the desk wedges stand on floor tables only. */
        static Lens of(String moduleType, boolean floor) {
            boolean big = com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.isAltitudeModule2x2(moduleType);
            return big ? (floor ? DESK_2X2 : PLATE_2X2) : (floor ? DESK_1X1 : FLAT_1X1);
        }
    }

    private AltitudeDisplayRenderer() {}

    /**
     * @param poses positioned at the module origin, in blocks, turned like the housing
     * @param night 0 by day to 1 at night ({@link #night})
     */
    static void render(PoseStack poses, MultiBufferSource buffers, Kind kind, Lens lens, AltitudeDisplayState state,
                       float night, boolean alertLit) {
        if (DisplayRenderTypes.skip()) return;
        poses.pushPose();
        poses.scale(1 / 16f, 1 / 16f, 1 / 16f);
        var pose = poses.last();
        var buffer = DisplayRenderTypes.begin(buffers);
        AttitudeDisplayLayout.Canvas canvas = (color, xy, count) -> emit(buffer, pose, lens, color, xy, count);
        if (kind == Kind.ALTIMETER) AltimeterDisplayLayout.build(canvas, state, night, alertLit, lens.frame);
        else VsiDisplayLayout.build(canvas, state, night, lens.frame);
        buffer.end();
        poses.popPose();
    }

    /** Same night factor as the Attitude Indicator, so the displays of a panel always match. */
    static float night(net.minecraft.world.level.Level level, float partialTick) {
        return AttitudeDisplayRenderer.night(level, partialTick);
    }

    private static void emit(VertexConsumer buffer, PoseStack.Pose pose, Lens lens, int color, float[] xy, int count) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        // Fan of quads around point 0: a triangle becomes a quad with a repeated corner.
        for (int i = 1; i < count - 1; i += 2) {
            vertex(buffer, pose, lens, r, g, b, xy, 0);
            vertex(buffer, pose, lens, r, g, b, xy, i);
            vertex(buffer, pose, lens, r, g, b, xy, i + 1);
            vertex(buffer, pose, lens, r, g, b, xy, Math.min(i + 2, count - 1));
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Lens lens, int r, int g, int b, float[] xy,
                               int index) {
        float x = xy[index * 2] * lens.scale, y = xy[index * 2 + 1] * lens.scale;
        if (lens.upright) buffer.addVertex(pose, CENTER + x, lens.centre + y, lens.face).setColor(r, g, b, 255);
        else buffer.addVertex(pose, CENTER + x, lens.face, lens.centre - y).setColor(r, g, b, 255);
    }
}
