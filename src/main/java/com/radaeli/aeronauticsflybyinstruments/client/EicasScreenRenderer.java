package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLayout;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Draws an EICAS screen from its master tile (docs/eicas-plan.md §6.3): the carcass (the lone tile's block model, or
 * the fused 9-slice of {@link EicasFrameMesh} for 2+ cells) and the display on the lens, in the flat unlit pass of the
 * other displays ({@link DisplayRenderTypes}). The other tiles of a fused screen draw nothing.
 *
 * <p>The carcass is laid in the panel frame and never turns: a screen of w x h cells is always w x h on the table.
 * Only the display turns, by the master's quarter turns ({@link #quarterTurns}), the same turn every display module
 * gets ({@link PanelCoordinates#moduleTurn}: the view on floor tables plus the Wrench turns); at 90 and 270 degrees the
 * slot grid swaps width and height ({@link EicasLayout#slots(int, int, int)}).
 */
public final class EicasScreenRenderer {
    /** Display height over the lens, model units: just above the carcass top (2). */
    static final float LENS_Y = 2.02f;
    private static final ResourceLocation FRAME = texture("eicas_frame");

    private EicasScreenRenderer() {}

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID, "block/" + name);
    }

    /** Frame texture of a finish: block/variants/&lt;id&gt;/eicas_frame, block/eicas_frame for the default. */
    static ResourceLocation frameTexture(String variant) {
        if (variant == null || variant.isEmpty() || ModuleVariants.DEFAULT.equals(variant)) return FRAME;
        return texture("variants/" + variant + "/eicas_frame");
    }

    /** Quarter turns (0..3) of a screen's display: the master's module turn on this table, rounded to 90 degrees. */
    public static int quarterTurns(net.minecraft.core.Direction facing, PanelGrid.Module master) {
        return com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel.quarterTurns(facing, master);
    }

    /**
     * @param poses     in the table's panel frame (after the table renderer's {@code orient}): blocks, panel face up
     * @param column    master cell column in the master's table (the screen grows to +column and +row)
     * @param row       master cell row
     * @param loneStack the tile's item stack asking for its table model (custom_model_data 1, with the variant), used
     *                  only by a 1x1 screen
     * @param view      what to show; null draws the carcass with a dark lens (nothing received yet)
     * @param mode      the screen's display mode; AUTO follows {@code worldNight}
     */
    public static void render(Level level, PoseStack poses, MultiBufferSource buffers, int light, int overlay,
                              int column, int row, int cellsW, int cellsH, String variant, int quarterTurns,
                              ItemStack loneStack, EicasView view, EicasScreenData.DisplayMode mode,
                              float partialTick) {
        int cx = EicasFrameMesh.carcass(cellsW), cz = EicasFrameMesh.carcass(cellsH);
        poses.pushPose();
        // Centre of the cell rectangle on the panel surface, then model units with (8, 0, 8) on that centre.
        poses.translate((column + cellsW / 2.0) / PanelGrid.SIZE - 0.5, PanelCoordinates.SURFACE,
                (row + cellsH / 2.0) / PanelGrid.SIZE - 0.5);
        if (cellsW == 1 && cellsH == 1) {
            var items = Minecraft.getInstance().getItemRenderer();
            var model = items.getModel(loneStack, level, null, 0);
            items.renderModelLists(model, loneStack, light, overlay, poses, buffers.getBuffer(Sheets.solidBlockSheet()));
        }
        poses.scale(1 / 16f, 1 / 16f, 1 / 16f);
        poses.translate(8 - cx / 2f, 0, 8 - cz / 2f);
        if (cellsW > 1 || cellsH > 1) carcass(poses, buffers, light, overlay, cellsW, cellsH, variant);
        float[] lens = EicasFrameMesh.lens(cellsW, cellsH);
        display(poses, buffers, lens, cellsW, cellsH, quarterTurns, view, night(mode, level, partialTick));
        poses.popPose();
    }

    static float night(EicasScreenData.DisplayMode mode, Level level, float partialTick) {
        if (mode == EicasScreenData.DisplayMode.DAY) return 0;
        if (mode == EicasScreenData.DisplayMode.NIGHT) return 1;
        return AttitudeDisplayRenderer.night(level, partialTick);
    }

    /** New CAS messages blink at 2 Hz. */
    static boolean blink() {
        return System.currentTimeMillis() / 250 % 2 == 0;
    }

    private static void carcass(PoseStack poses, MultiBufferSource buffers, int light, int overlay, int cellsW,
                                int cellsH, String variant) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(frameTexture(variant));
        VertexConsumer buffer = buffers.getBuffer(Sheets.solidBlockSheet());
        var pose = poses.last();
        for (var face : EicasFrameMesh.faces(cellsW, cellsH)) {
            float[][] corners = EicasFrameMesh.corners(face);
            float[] n = EicasFrameMesh.normal(face.side());
            int shade = Math.round(255 * EicasFrameMesh.shade(face.side()));
            float[][] uv = EicasFrameMesh.uv(face);
            for (int i = 0; i < 4; i++) {
                buffer.addVertex(pose, corners[i][0], corners[i][1], corners[i][2])
                        .setColor(shade, shade, shade, 255)
                        .setUv(sprite.getU(uv[i][0] / EicasFrameMesh.ATLAS), sprite.getV(uv[i][1] / EicasFrameMesh.ATLAS))
                        .setOverlay(overlay == 0 ? OverlayTexture.NO_OVERLAY : overlay)
                        .setLight(light)
                        .setNormal(pose, n[0], n[1], n[2]);
            }
        }
    }

    /** The display on the lens, turned about its centre by the screen's quarter turns. */
    private static void display(PoseStack poses, MultiBufferSource buffers, float[] lens, int cellsW, int cellsH,
                                int quarterTurns, EicasView view, float night) {
        if (DisplayRenderTypes.skip()) return;
        boolean sideways = (quarterTurns & 1) == 1;
        float lw = lens[2] - lens[0], lh = lens[3] - lens[1];
        var frame = EicasDisplayLayout.Frame.ofUnits(sideways ? lh : lw, sideways ? lw : lh);
        var slots = EicasLayout.slots(cellsW, cellsH, quarterTurns);
        poses.pushPose();
        poses.translate((lens[0] + lens[2]) / 2, LENS_Y, (lens[1] + lens[3]) / 2);
        poses.mulPose(Axis.YP.rotationDegrees(90f * quarterTurns));
        var pose = poses.last();
        var buffer = DisplayRenderTypes.begin(buffers);
        float unit = 1 / EicasDisplayLayout.DP_PER_UNIT;
        AttitudeDisplayLayout.Canvas canvas = (color, xy, count) -> {
            int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
            for (int i = 1; i < count - 1; i += 2) {
                vertex(buffer, pose, xy, 0, unit, r, g, b);
                vertex(buffer, pose, xy, i, unit, r, g, b);
                vertex(buffer, pose, xy, i + 1, unit, r, g, b);
                vertex(buffer, pose, xy, Math.min(i + 2, count - 1), unit, r, g, b);
            }
        };
        if (view == null) {
            AttitudeDisplayLayout.rect(canvas, EicasDisplayLayout.BEZEL, -frame.width() / 2, -frame.height() / 2,
                    frame.width() / 2, frame.height() / 2);
        } else {
            EicasDisplayLayout.build(canvas, frame, view.content(slots.width(), slots.height()), night, blink());
        }
        buffer.end();
        poses.popPose();
    }

    /** Layout x right, y up (screen top toward -Z). */
    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float[] xy, int index, float unit, int r,
                               int g, int b) {
        buffer.addVertex(pose, xy[index * 2] * unit, 0, -xy[index * 2 + 1] * unit).setColor(r, g, b, 255);
    }
}
