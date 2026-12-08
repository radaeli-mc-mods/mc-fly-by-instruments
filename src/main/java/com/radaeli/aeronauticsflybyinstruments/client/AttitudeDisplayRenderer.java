package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

/**
 * Draws {@link AttitudeDisplayLayout} on the lens of the Attitude Indicator, in one flat unlit pass like the FMS
 * compass: it reads as a lit display in any light and shader, stays crisp at any distance, and nothing in it can
 * fight the lens for depth. No allocation per frame beyond the layout's own clip objects.
 *
 * <p>The layout is authored 12 units tall; each module size is a {@link Lens}: where its lens sits on the model and
 * how many model units one layout unit is. Two lens placements per size (guide §9): the wedge's upright lens faces
 * +Z, screen up is +Y; the plate's lens faces up (y 3, centre X/Z 8) with screen up toward -Z, as on the FMS.
 */
final class AttitudeDisplayRenderer {
    /** Unlit flat colour, no depth write, offset over the lens to avoid z-fighting (same state as the compass). */
    private static final RenderType FLAT = RenderType.create("aeronautics_fly_by_instruments_attitude_display",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 8192, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setLayeringState(RenderStateShard.POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false));

    /** Lens plane in model units: centres, and how far over the lens face it is drawn. */
    static final float CENTER = 8, WEDGE_CENTER_Y = 7, LENS_FACE_WEDGE = 13.02f, LENS_FACE_PLATE = 3.02f;
    /** Model lens (8 units) over the layout's lens (12 units). */
    static final float LENS = 8, SCALE = LENS / (2 * AttitudeDisplayLayout.HALF);

    /**
     * One size of the module: the layout frame it draws, how tall its lens is on the model (the scale follows), and
     * where the wedge's upright lens is. The plate's lens is always on y 3, centred on X/Z 8.
     */
    enum Lens {
        /** 2x2: 8 x 8 lens; wedge lens face at z 13, centre Y 7. */
        SQUARE(AttitudeDisplayLayout.Frame.SQUARE, LENS, WEDGE_CENTER_Y, LENS_FACE_WEDGE),
        /** 3x3: 12 x 10 lens; wedge lens face at z 15, centre Y 6 (the screen stands on the table). */
        WIDE(AttitudeDisplayLayout.Frame.WIDE, 10, 6, 15.02f);

        final AttitudeDisplayLayout.Frame frame;
        /** Model units per layout unit. */
        final float scale;
        final float wedgeCentreY, wedgeFace;

        Lens(AttitudeDisplayLayout.Frame frame, float modelHeight, float wedgeCentreY, float wedgeFace) {
            this.frame = frame;
            this.scale = modelHeight / (2 * frame.halfHeight());
            this.wedgeCentreY = wedgeCentreY;
            this.wedgeFace = wedgeFace;
        }

        /** Lens of a module type: the 3x3 indicator draws the wide one. */
        static Lens of(String moduleType) {
            return com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ATTITUDE_INDICATOR_3X3
                    .equals(moduleType) ? WIDE : SQUARE;
        }
    }

    private AttitudeDisplayRenderer() {}

    /**
     * @param poses positioned at the module origin, in blocks
     * @param wedge true for the upright wedge (floor tables), false for the flat plate (wall and ceiling tables)
     * @param night 0 by day to 1 at night ({@link #night}): the display darkens its colours instead of its light
     */
    static void render(PoseStack poses, MultiBufferSource buffers, boolean wedge, AttitudeDisplayState state,
                       float night) {
        render(poses, buffers, Lens.SQUARE, wedge, state, night);
    }

    /** As above, on the lens of the given module size. */
    static void render(PoseStack poses, MultiBufferSource buffers, Lens lens, boolean wedge, AttitudeDisplayState state,
                       float night) {
        poses.pushPose();
        poses.scale(1 / 16f, 1 / 16f, 1 / 16f);
        var pose = poses.last();
        // Ponder's buffer never shows the custom flat type (checked in the Ponder harness); a stock one does.
        var buffer = buffers.getBuffer(buffers instanceof SuperRenderTypeBuffer ? RenderType.gui() : FLAT);
        AttitudeDisplayLayout.build((color, xy, count) -> emit(buffer, pose, lens, wedge, color, xy, count), state,
                night, lens.frame);
        poses.popPose();
    }

    /**
     * How much of the night palette to use: from the sky darkening (1 in full daylight, 0.2 at midnight; rain and
     * thunder darken it too), and always night in dimensions without a sky, where a daylight screen would glare.
     */
    static float night(net.minecraft.world.level.Level level, float partialTick) {
        if (level == null) return 0;
        if (!level.dimensionType().hasSkyLight()) return 1;
        if (!(level instanceof net.minecraft.client.multiplayer.ClientLevel client)) return 0;
        return Math.max(0, Math.min(1, (1 - client.getSkyDarken(partialTick)) / 0.8f));
    }

    private static void emit(VertexConsumer buffer, PoseStack.Pose pose, Lens lens, boolean wedge, int color, float[] xy,
                             int count) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        // Fan of quads around point 0: a triangle becomes a quad with a repeated corner.
        for (int i = 1; i < count - 1; i += 2) {
            vertex(buffer, pose, lens, wedge, r, g, b, xy, 0);
            vertex(buffer, pose, lens, wedge, r, g, b, xy, i);
            vertex(buffer, pose, lens, wedge, r, g, b, xy, i + 1);
            vertex(buffer, pose, lens, wedge, r, g, b, xy, Math.min(i + 2, count - 1));
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Lens lens, boolean wedge, int r, int g,
                               int b, float[] xy, int index) {
        float x = xy[index * 2] * lens.scale, y = xy[index * 2 + 1] * lens.scale;
        if (wedge) buffer.addVertex(pose, CENTER + x, lens.wedgeCentreY + y, lens.wedgeFace).setColor(r, g, b, 255);
        else buffer.addVertex(pose, CENTER + x, LENS_FACE_PLATE, CENTER - y).setColor(r, g, b, 255);
    }
}
