package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.TiltedTables;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Aiming at a tilted table. Its resting cell has no outline (nothing to pick there), so after the game picks, the
 * view ray (GameRendererPickMixin, after every pick) is taken into each tilted panel's resting frame (out of a Sable sublevel first) and clipped against the
 * table's resting shape. A nearer hit replaces the game's pick with a hit at the resting location: every click,
 * module ghost, rotation preview and wrench action then works on a tilted panel exactly as on a flat one, server
 * checks included. The table renderer draws the outline in the tilted pose.
 */
final class TiltPicking {
    private TiltPicking() {}

    static void refine(float partialTick) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var player = minecraft.player;
        var camera = minecraft.getCameraEntity();
        if (level == null || player == null || camera == null || minecraft.gameMode == null) return;
        var tables = TiltedTables.tilted();
        if (tables.isEmpty()) return;
        double reach = player.blockInteractionRange();
        Vec3 eye = camera.getEyePosition(partialTick);
        Vec3 end = eye.add(camera.getViewVector(partialTick).scale(reach));
        double best = distance(minecraft.hitResult, eye, reach, partialTick);
        BlockHitResult picked = null;
        double now = level.getGameTime() + partialTick;
        for (ModularTableBlockEntity table : tables) {
            if (table.getLevel() != level) continue;
            var pos = table.getBlockPos();
            var state = table.getBlockState();
            var subLevel = Sable.HELPER.getContainingClient((net.minecraft.core.Vec3i) pos);
            Vec3 from = eye, to = end;
            if (subLevel != null) {
                var pose = subLevel.renderPose(partialTick);
                from = pose.transformPositionInverse(eye);
                to = pose.transformPositionInverse(end);
            }
            var frame = table.tiltState().frame(state.getValue(ModularTableBaseBlock.FACING), pos, now);
            Vec3 a = frame.inverse(from), b = frame.inverse(to);
            var hit = ModularTableBaseBlock.flatShape(state, level, pos).clip(a, b, pos);
            if (hit == null || hit.getType() == HitResult.Type.MISS) continue;
            double along = hit.getLocation().distanceTo(a) / a.distanceTo(b) * reach;
            if (along < best) {
                best = along;
                picked = hit;
            }
        }
        if (picked != null) {
            minecraft.hitResult = picked;
            minecraft.crosshairPickEntity = null;
        }
    }

    /** How far from the eye the game's pick landed, in blocks (block hits in a sublevel are in its coordinates). */
    private static double distance(@Nullable HitResult hit, Vec3 eye, double reach, float partialTick) {
        if (hit == null || hit.getType() == HitResult.Type.MISS) return reach;
        Vec3 location = hit.getLocation();
        if (hit instanceof BlockHitResult block) {
            var subLevel = Sable.HELPER.getContainingClient((net.minecraft.core.Vec3i) block.getBlockPos());
            if (subLevel != null) location = subLevel.renderPose(partialTick).transformPosition(location);
        }
        return location.distanceTo(eye);
    }

    /**
     * The outline of a tilted table the player aims at, in the table renderer's tilted pose (block frame of the
     * table): its resting shape, as the game outlines a flat one.
     */
    static void outline(ModularTableBlockEntity table, PoseStack poses, MultiBufferSource buffers) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(table.getBlockPos())
                || table.getLevel() == null) return;
        var shape = ModularTableBaseBlock.flatShape(table.getBlockState(), table.getLevel(), table.getBlockPos());
        var lines = buffers.getBuffer(RenderType.lines());
        var pose = poses.last();
        shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> {
            float dx = (float) (x1 - x0), dy = (float) (y1 - y0), dz = (float) (z1 - z0);
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            dx /= length;
            dy /= length;
            dz /= length;
            lines.addVertex(pose, (float) x0, (float) y0, (float) z0).setColor(0, 0, 0, 0.4f).setNormal(pose, dx, dy, dz);
            lines.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(0, 0, 0, 0.4f).setNormal(pose, dx, dy, dz);
        });
    }
}
