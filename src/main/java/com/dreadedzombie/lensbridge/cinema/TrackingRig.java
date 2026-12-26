package com.dreadedzombie.lensbridge.cinema;

import java.util.function.Function;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Stateless camera geometry. Seeking, repeated renders and lens samples agree at the same time. */
public final class TrackingRig {
    private TrackingRig() {}

    /** Shorten the boom before a block enters the frame centre, then ease back out.
     * Query short sections so a diagonal move never scans a whole cube of terrain. */
    public static Vec3 clear(Vec3 aim, Vec3 requested, Function<AABB, Iterable<VoxelShape>> collisions) {
        Vec3 ray = requested.subtract(aim);
        double length = ray.length();
        if (length < .01) return requested;
        if (length > 64) throw new IllegalArgumentException("Keep obstacle-aware cameras within 64 blocks of the subject");
        Vec3 unit = ray.scale(1 / length);
        double limit = length;
        for (double start = 0; start < limit; start += 4) {
            double end = Math.min(length, start + 4);
            AABB section = new AABB(aim.add(unit.scale(start)), aim.add(unit.scale(end))).inflate(1.7, .95, 1.7);
            for (var shape : collisions.apply(section)) {
                for (var box : shape.toAabbs()) {
                    // Each sample caps the boom length. A nearby wall eases the rig inward
                    // even before a ray hits it. Use less vertical reach to avoid pulling
                    // the camera into a small animal whenever it approaches the ground.
                    for (double t = start; t < limit; t += .125) {
                        double s = Math.min(t, end);
                        double dx = gap(aim.x + unit.x * s, box.minX, box.maxX);
                        double dy = gap(aim.y + unit.y * s, box.minY, box.maxY);
                        double dz = gap(aim.z + unit.z * s, box.minZ, box.maxZ);
                        double y = dy + Math.max(0, dy - .30) * 1.2;
                        double distance = Math.sqrt(dx * dx + y * y + dz * dz);
                        if (distance < 1.7) {
                            double ease = CameraProgram.ease((distance - .30) / 1.4);
                            limit = Math.min(limit, s + (length - s) * ease);
                        }
                        if (s == end) break;
                    }
                }
            }
        }
        return limit == length ? requested : aim.add(unit.scale(limit));
    }

    private static double gap(double x, double min, double max) {
        return Math.max(0, Math.max(min - x, x - max));
    }

    /** Pan to place the subject on a horizontal third of the centre crop.
     * Keep its height fixed. Near directly overhead ease back toward centre. */
    public static Shot frame(Shot centered, int side, double widthOverHeight) {
        if (side == 0) return centered;
        double pitch = Math.toRadians(centered.pitch());
        double flat = Math.cos(pitch);
        double offset = widthOverHeight * Math.tan(Math.toRadians(centered.fov()) * .5) / 3;
        double pan = -side * Math.asin(Math.min(.96, offset / Math.hypot(1, offset) / Math.max(.001, flat)))
                * CameraProgram.ease(flat / .35);
        double tilt = Math.atan2(Math.sin(pitch), flat * Math.cos(pan));
        return new Shot(centered.pos(), (float)(centered.yaw() + Math.toDegrees(pan)),
                (float)Math.toDegrees(tilt), centered.roll(), centered.fov());
    }
}
