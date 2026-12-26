package com.dreadedzombie.lensbridge.cinema;

import com.dreadedzombie.lensbridge.DirectorCamera;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A shot list in seconds. A key's transition describes the move to its right. */
public final class DirectorSequence implements CameraProgram {
    public record Frame(Shot shot, double focus) {}
    private record Key(double time, String ease, Frame frame) {}
    private final List<Key> keys = new ArrayList<>();

    private final @Nullable SubjectTrack subject;
    private @Nullable DirectorTake take;
    private double lensX, lensY;

    public DirectorSequence(JsonArray input) {
        this(input, null);
    }

    public DirectorSequence(JsonArray input, @Nullable SubjectTrack subject) {
        this.subject = subject;
        if (input.isEmpty() || input.size() > 128) {
            throw new IllegalArgumentException("Use 1 to 128 keys");
        }
        double previous = -1;
        for (var element : input) {
            JsonObject k = element.getAsJsonObject();
            double time = number(k, "time", 0, 0, 300);
            if ((keys.isEmpty() && time != 0) || time <= previous) {
                throw new IllegalArgumentException("Key times must start at zero and increase");
            }
            previous = time;
            String ease = k.has("ease") ? k.get("ease").getAsString() : "smooth";
            if (!List.of("smooth", "linear", "in", "out", "cut", "spline").contains(ease)) {
                throw new IllegalArgumentException("Unknown transition");
            }
            Vec3 p = new Vec3(number(k,"x",Double.NaN,-3e7,3e7), number(k,"y",Double.NaN,-3e7,3e7),
                    number(k,"z",Double.NaN,-3e7,3e7));
            Shot shot = new Shot(p, (float) number(k,"yaw",0,-1e7,1e7), (float) number(k,"pitch",0,-90,90),
                    (float) number(k,"roll",0,-180,180), (float) number(k,"fov",70,10,150));
            keys.add(new Key(time, ease, new Frame(shot, number(k,"focus",6,.2,512))));
        }
    }

    private static double number(JsonObject k, String field, double fallback, double min, double max) {
        double n = k.has(field) ? k.get(field).getAsDouble() : fallback;
        if (!Double.isFinite(n) || n < min || n > max) {
            throw new IllegalArgumentException("Invalid keyframe " + field);
        }
        return n;
    }

    public double duration() { return keys.getLast().time; }
    public String describe() { return "Director Mode · " + keys.size() + " keys"; }

    public static JsonObject key(Frame frame, double time, String ease) {
        Shot s = frame.shot;
        JsonObject key = new JsonObject();
        key.addProperty("time", Math.round(time * 100) / 100.0);
        key.addProperty("ease", ease);
        key.addProperty("x", s.pos().x);
        key.addProperty("y", s.pos().y);
        key.addProperty("z", s.pos().z);
        key.addProperty("yaw", s.yaw());
        key.addProperty("pitch", s.pitch());
        key.addProperty("roll", s.roll());
        key.addProperty("fov", s.fov());
        key.addProperty("focus", frame.focus);
        return key;
    }

    public void record(DirectorTake take) { this.take = take; }

    public void sampleLens(double x, double y) {
        lensX = x;
        lensY = y;
    }

    public @Nullable Shot eval(double t, float partialTick, @Nullable Shot previous) {
        Frame base = at(t);
        Frame frame = subject == null ? base : subject.track(base, partialTick);
        if (frame == null) return null;
        if (take != null) take.sample(t, frame);
        Shot shot = frame.shot;
        if (lensX == 0 && lensY == 0) return shot;
        Vec3 forward = Vec3.directionFromRotation(shot.pitch(), shot.yaw());
        Vec3 side = Vec3.directionFromRotation(0, shot.yaw() + 90);
        Vec3 origin = shot.pos().add(side.scale(lensX)).add(side.cross(forward).scale(lensY));
        float[] angles = DirectorCamera.lookAt(origin, shot.pos().add(forward.scale(frame.focus)));
        return new Shot(origin, angles[0], angles[1], shot.roll(), shot.fov());
    }

    private static float angle(float a, float b, double u) {
        return (float) (a + (((b - a) % 360 + 540) % 360 - 180) * u);
    }

    public Frame at(double time) {
        if (!Double.isFinite(time)) throw new IllegalArgumentException("Invalid playhead");
        if (time <= 0) return keys.getFirst().frame;
        if (time >= duration()) return keys.getLast().frame;
        int i = 0;
        while (keys.get(i + 1).time <= time) i++;
        Key a = keys.get(i), b = keys.get(i + 1);
        double u = (time - a.time) / (b.time - a.time);
        if (a.ease.equals("cut")) return a.frame;
        u = switch (a.ease) {
            case "smooth" -> CameraProgram.ease(u);
            case "in" -> u * u;
            case "out" -> u * (2 - u);
            default -> u;
        };
        Shot s = a.frame.shot, e = b.frame.shot;
        Vec3 pos = s.pos().lerp(e.pos(), u);
        if (a.ease.equals("spline")) {
            // Prevent a cut from pulling adjacent splines towards an unrelated scene.
            Vec3 p0 = i == 0 || keys.get(i - 1).ease.equals("cut") ? s.pos() : keys.get(i - 1).frame.shot.pos();
            Vec3 p3 = i + 2 == keys.size() || b.ease.equals("cut") ? e.pos() : keys.get(i + 2).frame.shot.pos();
            pos = CameraPath.catmull(p0, s.pos(), e.pos(), p3, u);
        }
        Shot shot = new Shot(pos, angle(s.yaw(),e.yaw(),u), (float)(s.pitch() + (e.pitch()-s.pitch()) * u),
                angle(s.roll(),e.roll(),u), (float)(s.fov() + (e.fov()-s.fov()) * u));
        return new Frame(shot, a.frame.focus + (b.frame.focus - a.frame.focus) * u);
    }
}
