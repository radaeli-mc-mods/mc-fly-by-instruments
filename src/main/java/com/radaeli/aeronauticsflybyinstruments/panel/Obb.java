package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** An oriented box: centre, three unit axes and the half size along each. Overlap by the separating axis test. */
public record Obb(Vec3 centre, Vec3[] axes, double[] half) {

    public static Obb of(AABB box) {
        return new Obb(box.getCenter(), new Vec3[]{new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)},
                new double[]{box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2});
    }

    /** {@code box} (level coordinates of the resting panel) as the tilted frame draws it, shrunk by {@code margin}. */
    public static Obb of(AABB box, PanelTiltFrame frame, double margin) {
        var axes = new Vec3[]{frame.applyDirection(new Vec3(1, 0, 0)), frame.applyDirection(new Vec3(0, 1, 0)),
                frame.applyDirection(new Vec3(0, 0, 1))};
        return new Obb(frame.apply(box.getCenter()), axes, new double[]{
                Math.max(0, box.getXsize() / 2 - margin), Math.max(0, box.getYsize() / 2 - margin),
                Math.max(0, box.getZsize() / 2 - margin)});
    }

    /** The level-aligned box around this one. */
    public AABB bounds() {
        double ex = 0, ey = 0, ez = 0;
        for (int i = 0; i < 3; i++) {
            ex += Math.abs(axes[i].x) * half[i];
            ey += Math.abs(axes[i].y) * half[i];
            ez += Math.abs(axes[i].z) * half[i];
        }
        return new AABB(centre.x - ex, centre.y - ey, centre.z - ez, centre.x + ex, centre.y + ey, centre.z + ez);
    }

    private double radius(Vec3 axis) {
        double radius = 0;
        for (int i = 0; i < 3; i++) radius += Math.abs(axes[i].dot(axis)) * half[i];
        return radius;
    }

    /** Whether the two boxes share volume (touching faces do not count). */
    public boolean overlaps(Obb other) {
        Vec3 between = other.centre.subtract(centre);
        Vec3[] candidates = new Vec3[15];
        int count = 0;
        for (int i = 0; i < 3; i++) {
            candidates[count++] = axes[i];
            candidates[count++] = other.axes[i];
            for (int j = 0; j < 3; j++) candidates[count++] = axes[i].cross(other.axes[j]);
        }
        for (Vec3 axis : candidates) {
            double length = axis.length();
            if (length < 1e-9) continue;
            Vec3 unit = axis.scale(1 / length);
            if (Math.abs(between.dot(unit)) >= radius(unit) + other.radius(unit) - 1e-9) return false;
        }
        return true;
    }
}
