package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;

/**
 * Outline of the blocks an EICAS source reads (docs/eicas-plan.md §7, divergence 4): the editor sets it while the
 * mouse is over a source in its list, and the world draws a brass box round each block, through walls (the wiring
 * view's line pass, no depth test). Holding Alt in the editor hides it to look at the outline.
 */
public final class EicasSourceHighlight {
    private static final int COLOR = 0xFFF7CB6C;
    private static List<BlockPos> blocks = List.of();

    private EicasSourceHighlight() {}

    static void show(List<BlockPos> value) { blocks = value == null ? List.of() : List.copyOf(value); }

    static void clear() { blocks = List.of(); }

    static List<BlockPos> shown() { return blocks; }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (blocks.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var minecraft = Minecraft.getInstance();
        var camera = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(-camera.x, -camera.y, -camera.z);
        var buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(WiringViewRenderTypes.LINES);
        for (BlockPos pos : blocks) box(lines, poses.last(), pos);
        buffers.endBatch(WiringViewRenderTypes.LINES);
        poses.popPose();
    }

    private static void box(VertexConsumer lines, PoseStack.Pose pose, BlockPos pos) {
        float g = 0.02f;
        float x0 = pos.getX() - g, y0 = pos.getY() - g, z0 = pos.getZ() - g;
        float x1 = pos.getX() + 1 + g, y1 = pos.getY() + 1 + g, z1 = pos.getZ() + 1 + g;
        float[][] c = {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1},
                {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) {
            float[] a = c[e[0]], b = c[e[1]];
            float nx = b[0] - a[0], ny = b[1] - a[1], nz = b[2] - a[2];
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            lines.addVertex(pose, a[0], a[1], a[2]).setColor(COLOR).setNormal(pose, nx / len, ny / len, nz / len);
            lines.addVertex(pose, b[0], b[1], b[2]).setColor(COLOR).setNormal(pose, nx / len, ny / len, nz / len);
        }
    }
}
