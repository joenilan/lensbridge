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

    // Half-open frame intervals. Each shot owns its interpolation, local time and tracking.
    public record Transition(String type, double previousTime, double progress) {}
    private record Clip(double start, double end, DirectorSequence move, String type, int span, int fps) {
        @Nullable Transition transition(double time) {
            if (span == 0) return null;
            // N frames inside the new shot. The final frame lands exactly on the new view.
            double phase = (time - start) * fps + 1;
            if (phase >= span - 1e-8) return null;
            if (type.equals("black") || type.equals("white")) {
                int middle = span / 2;
                phase = phase <= middle ? phase / (2 * middle) : .5 + (phase - middle) / (2 * (span - middle));
            } else phase /= span;
            return new Transition(type, Math.nextDown(start), phase);
        }

        double local(double time) {
            return Math.clamp((time - start) / (end - start), 0, 1) * move.duration();
        }
    }
    private final List<Clip> clips = new ArrayList<>();
    private final @Nullable SubjectTrack subject;
    private final ColorGrade grade;
    private @Nullable DirectorTake take;
    private double lensX, lensY;

    public DirectorSequence(JsonArray input) {
        this(input, null);
    }

    public DirectorSequence(JsonArray input, @Nullable SubjectTrack subject) {
        this(input, subject, ColorGrade.CLEAR);
    }

    public DirectorSequence(JsonArray input, @Nullable SubjectTrack subject, ColorGrade grade) {
        this.grade = grade;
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

    /** Build on the client thread so subject IDs are resolved in one world snapshot. */
    public DirectorSequence(JsonArray shots, int fps) { this(shots, fps, 0); }

    public DirectorSequence(JsonArray shots, int fps, double aspect) {
        subject = null;
        grade = ColorGrade.CLEAR;
        if (shots.isEmpty() || shots.size() > 24 || fps < 1 || fps > 60) {
            throw new IllegalArgumentException("Use 1–24 shots and 1–60 fps");
        }
        int offset = 0;
        for (var shot : shots) {
            var doc = shot.getAsJsonObject();
            double frames = number(doc, "frames", Double.NaN, 1, 7200);
            if (frames != Math.floor(frames) || offset + frames > Math.min(7200, 300 * fps)) {
                throw new IllegalArgumentException("Use whole frames, at most 7200 frames and 300 seconds in total");
            }
            if (!doc.has("keys") || doc.has("shots")) throw new IllegalArgumentException("Each shot needs a key list");
            SubjectTrack track = doc.has("subject") ? new SubjectTrack(doc.getAsJsonObject("subject"), aspect) : null;
            var move = new DirectorSequence(doc.getAsJsonArray("keys"), track, ColorGrade.read(doc));
            String type = "cut";
            int span = 0;
            if (doc.has("transition")) {
                if (offset == 0 || !doc.get("transition").isJsonObject())
                    throw new IllegalArgumentException("Only shots after the first take a transition object");
                var edit = doc.getAsJsonObject("transition");
                type = edit.has("type") ? edit.get("type").getAsString() : "";
                if (!List.of("dissolve", "black", "white", "glide").contains(type))
                    throw new IllegalArgumentException("Use dissolve, black, white or glide, or omit transition for a cut");
                double length = number(edit, "frames", Double.NaN, 2, frames);
                if (length != Math.floor(length)) throw new IllegalArgumentException("Use whole transition frames");
                span = (int)length;
            }
            clips.add(new Clip((double)offset / fps, (offset + frames) / fps, move, type, span, fps));
            offset += (int)frames;
        }
    }

    private Clip clip(double time) {
        for (var clip : clips) if (time < clip.end) return clip;
        return clips.getLast();
    }

    public @Nullable Transition transition(double time) {
        return clips.isEmpty() ? null : clip(time).transition(time);
    }

    /** No ray may see through a cut, including one inside a retimed film clip. */
    public double exposureTime(double start, double offset) {
        if (offset == 0) return start;
        double limit = 300;
        if (clips.isEmpty()) {
            limit = Math.min(limit, nextCut(start));
        } else {
            var c = clip(start);
            limit = c.end;
            double localCut = c.move.nextCut(c.local(start));
            if (Double.isFinite(localCut))
                limit = c.start + (c.end-c.start)*(localCut/c.move.duration());
        }
        return Math.max(start, Math.min(start+offset, limit-1e-9));
    }

    private double nextCut(double start) {
        for (int i=1; i<keys.size(); i++)
            if (keys.get(i).time > start && keys.get(i-1).ease.equals("cut")) return keys.get(i).time;
        return Double.POSITIVE_INFINITY;
    }

    public ColorGrade grade(double time) {
        if (clips.isEmpty()) return grade;
        var clip = clip(time);
        var edit = clip.transition(time);
        if (edit == null || !edit.type.equals("glide")) return clip.move.grade;
        return clip(edit.previousTime).move.grade.towards(clip.move.grade, CameraProgram.ease(edit.progress));
    }

    public boolean filmsSelf() {
        if (subject != null && subject.self()) return true;
        for (var clip : clips) if (clip.move.filmsSelf()) return true;
        return false;
    }

    public double duration() { return clips.isEmpty() ? keys.getLast().time : clips.getLast().end; }
    public String describe() {
        return "Director Mode · " + (clips.isEmpty() ? keys.size() + " keys" : clips.size() + " shots");
    }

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
        if (!clips.isEmpty()) {
            var clip = clip(t);
            clip.move.sampleLens(lensX, lensY);
            // Even a single-key hold has a duration once it is in a film.
            double progress = Math.clamp((t-clip.start)/(clip.end-clip.start), 0, 1);
            Shot current = clip.move.evaluateMove(clip.local(t), partialTick, progress);
            var edit = clip.transition(t);
            if (current == null || edit == null || !edit.type.equals("glide")) return current;
            Shot before = eval(edit.previousTime, partialTick, null);
            return before == null ? null : glide(before, current, edit.progress);
        }
        return evaluateMove(t, partialTick, duration() == 0 ? 0 : Math.clamp(t/duration(), 0, 1));
    }

    private @Nullable Shot evaluateMove(double t, float partialTick, double progress) {
        Frame base = at(t);
        Frame frame = subject == null ? base : subject.track(base, partialTick, progress);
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

    private static Shot glide(Shot a, Shot b, double progress) {
        double u = CameraProgram.ease(progress);
        return new Shot(a.pos().lerp(b.pos(), u), angle(a.yaw(), b.yaw(), u),
                (float)(a.pitch() + (b.pitch() - a.pitch()) * u), angle(a.roll(), b.roll(), u),
                (float)(a.fov() + (b.fov() - a.fov()) * u));
    }

    private static float angle(float a, float b, double u) {
        return (float) (a + (((b - a) % 360 + 540) % 360 - 180) * u);
    }

    public Frame at(double time) {
        if (!Double.isFinite(time)) throw new IllegalArgumentException("Invalid playhead");
        if (!clips.isEmpty()) {
            var clip = clip(time);
            Frame current = clip.move.at(clip.local(time));
            var edit = clip.transition(time);
            if (edit == null || !edit.type.equals("glide")) return current;
            Frame before = at(edit.previousTime);
            return new Frame(glide(before.shot, current.shot, edit.progress),
                    before.focus + (current.focus - before.focus) * CameraProgram.ease(edit.progress));
        }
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
