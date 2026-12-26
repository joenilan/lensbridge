package com.dreadedzombie.lensbridge.cinema;

import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Composition depends only on the current shot and poses, even when scrubbing in reverse. */
public final class PairRig {
    private PairRig() {}

    public record Actor(Vec3 center, double width, double height) {}

    public enum Mode {
        BOTH, A_TO_B, B_TO_A;

        public static Mode parse(String value) {
            return switch (value) {
                case "both" -> BOTH;
                case "a_to_b" -> A_TO_B;
                case "b_to_a" -> B_TO_A;
                default -> throw new IllegalArgumentException("Choose both, a_to_b or b_to_a for pairMode");
            };
        }

        public double weight(double progress, double passAt) {
            if (this == BOTH) return .5;
            // Smooth endpoints keep camera velocity continuous when the handoff starts and ends.
            double t = Math.clamp((progress-passAt)/.36 + .5, 0, 1);
            double u = t*t*(3-2*t);
            return this == A_TO_B ? u : 1-u;
        }
    }

    /** Keep both bounding boxes in the inner 80% of the final centre crop.
     * The authored vertical field of view is the tightest allowed lens. */
    public static @Nullable Shot fit(Shot view, Actor a, Actor b, double nativeAspect, double crop) {
        double aspect = crop > 0 ? crop : nativeAspect;
        double halfX = .80 * Math.min(nativeAspect, aspect);
        double halfY = .80 * Math.min(1, nativeAspect / aspect);
        Vec3 forward = Vec3.directionFromRotation(view.pitch(), view.yaw());
        Vec3 right = Vec3.directionFromRotation(0, view.yaw() + 90);
        Vec3 up = right.cross(forward);
        double roll = Math.toRadians(view.roll());
        double c = Math.abs(Math.cos(roll)), s = Math.abs(Math.sin(roll));
        double tangent = Math.tan(Math.toRadians(view.fov()) * .5);
        for (Actor actor : new Actor[]{a,b}) {
            Vec3 delta = actor.center.subtract(view.pos());
            for (int i = 0; i < 8; i++) {
                Vec3 corner = delta.add(((i & 1)-.5)*actor.width, (((i>>1)&1)-.56)*actor.height,
                        ((i>>2)-.5)*actor.width);
                double depth = corner.dot(forward);
                if (depth <= .12) return null;
                double x = Math.abs(corner.dot(right)), y = Math.abs(corner.dot(up));
                // Bound either roll direction, including renderers with inverted roll signs.
                tangent = Math.max(tangent, Math.max((c*x+s*y)/halfX,(s*x+c*y)/halfY)/depth);
            }
        }
        double fov = 2*Math.toDegrees(Math.atan(tangent));
        if (!Double.isFinite(fov) || fov > 150.00001) return null;
        return new Shot(view.pos(), view.yaw(), view.pitch(), view.roll(), (float)fov);
    }
}
