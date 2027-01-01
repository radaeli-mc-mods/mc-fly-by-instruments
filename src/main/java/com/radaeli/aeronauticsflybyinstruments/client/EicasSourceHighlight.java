package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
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

    /** When it goes out by itself, in milliseconds; 0 while a screen looks after it. */
    private static long until;

    public static void show(List<BlockPos> value) {
        blocks = value == null ? List.of() : List.copyOf(value);
        until = 0;
    }

    /** Stays for a while after the screen is closed. */
    public static void showFor(BlockPos pos, int seconds) {
        show(List.of(pos));
        until = net.minecraft.Util.getMillis() + seconds * 1000L;
    }

    public static void clear() { blocks = List.of(); }

    static List<BlockPos> shown() { return blocks; }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (blocks.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (until > 0 && net.minecraft.Util.getMillis() > until) {
            clear();
            return;
        }
        var minecraft = Minecraft.getInstance();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(-camera.x, -camera.y, -camera.z);
        var buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(WiringViewRenderTypes.LINES);
        for (BlockPos pos : blocks) box(lines, poses.last(), pos, partialTick);
        buffers.endBatch(WiringViewRenderTypes.LINES);
        poses.popPose();
    }

    /** On an aircraft the block is drawn where the aircraft is, turned with it. */
    private static void box(VertexConsumer lines, PoseStack.Pose pose, BlockPos pos, float partialTick) {
        double g = 0.02;
        var subLevel = WireSpace.containing(pos);
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            corners[i] = WireSpace.toWorld(subLevel, new Vec3(pos.getX() + ((i & 1) == 0 ? -g : 1 + g), pos.getY() + ((i & 2) == 0 ? -g : 1 + g),
                    pos.getZ() + ((i & 4) == 0 ? -g : 1 + g)), partialTick);
        }
        for (int i = 0; i < 8; i++) {
            for (int axis = 1; axis < 8; axis <<= 1) {
                if ((i & axis) != 0) continue;
                Vec3 a = corners[i], b = corners[i | axis], n = b.subtract(a).normalize();
                lines.addVertex(pose, (float) a.x, (float) a.y, (float) a.z).setColor(COLOR).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
                lines.addVertex(pose, (float) b.x, (float) b.y, (float) b.z).setColor(COLOR).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
            }
        }
    }
}
