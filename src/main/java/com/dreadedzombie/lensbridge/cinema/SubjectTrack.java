package com.dreadedzombie.lensbridge.cinema;

import com.dreadedzombie.lensbridge.DirectorCamera;
import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.tools.SceneReplay;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** Resolve a cast member once. All methods touching entities run on the client thread. */
public final class SubjectTrack {
    private final ClientLevel level;
    private final LivingEntity entity;
    private final @Nullable LivingEntity partner;
    private final PairRig.Mode pairMode;
    private final boolean rack;
    private final double passAt;
    private final Vec3 anchor;
    private final boolean follow;
    private final boolean autofocus;
    private final boolean avoid;
    private final int framing;
    private final double aspect;

    private static boolean available(Entity e) {
        var player = Game.mc().player;
        return player != null && e instanceof LivingEntity && e.isAlive() && !e.isRemoved()
                && !e.isInvisibleTo(player) && !e.isSpectator() && e.distanceToSqr(player) <= 64 * 64;
    }

    private static Vec3 center(Entity e, float pt) {
        return e.getPosition(pt).add(0, e.getBbHeight() * .56, 0);
    }

    private static JsonArray coordinates(Vec3 p) {
        JsonArray a = new JsonArray();
        a.add(p.x); a.add(p.y); a.add(p.z);
        return a;
    }

    public static JsonArray subjects() {
        var mc = Game.mc();
        if (mc.level == null || mc.player == null) throw new IllegalStateException("Join a world first");
        List<Entity> nearby = new ArrayList<>();
        for (var e : mc.level.entitiesForRendering()) {
            if (available(e)) nearby.add(e);
        }
        nearby.sort(Comparator.comparingDouble(e -> e.distanceToSqr(mc.player)));
        JsonArray cast = new JsonArray();
        for (var e : nearby) {
            JsonObject info = new JsonObject();
            info.addProperty("entity", e.getId());
            info.addProperty("uuid", e.getUUID().toString());
            info.addProperty("self", e == mc.player);
            info.addProperty("name", e == mc.player ? "My character" : e.getName().getString());
            info.addProperty("distance", Math.round(e.distanceTo(mc.player) * 10) / 10.0);
            info.add("anchor", coordinates(center(e, 1)));
            cast.add(info);
            if (cast.size() == 64) break;
        }
        return cast;
    }

    private static LivingEntity resolve(ClientLevel level, JsonObject spec) {
        if (!spec.has("entity") || !spec.has("uuid"))
            throw new IllegalArgumentException("Choose a subject in this world first");
        Entity chosen = level.getEntity(spec.get("entity").getAsInt());
        if (!(chosen instanceof LivingEntity living) || !chosen.getUUID().toString().equals(spec.get("uuid").getAsString())
                || !available(chosen)) {
            throw new IllegalStateException("Subject unavailable. Refresh the subject list and choose again.");
        }
        return living;
    }

    public SubjectTrack(JsonObject spec) { this(spec, 0); }

    public SubjectTrack(JsonObject spec, double aspect) {
        this.aspect = aspect;
        avoid = spec.has("avoid") && spec.get("avoid").getAsBoolean();
        framing = switch (spec.has("framing") ? spec.get("framing").getAsString() : "center") {
            case "left" -> -1;
            case "right" -> 1;
            case "center" -> 0;
            default -> throw new IllegalArgumentException("Use left, center or right framing");
        };
        level = Game.mc().level;
        if (level == null) throw new IllegalStateException("Join a world first");
        entity = resolve(level, spec);
        if (spec.has("partner") && !spec.get("partner").isJsonObject())
            throw new IllegalArgumentException("Use a second subject from the subject list");
        partner = spec.has("partner") ? resolve(level, spec.getAsJsonObject("partner")) : null;
        if (partner == entity) throw new IllegalArgumentException("Choose two different subjects");
        if (partner == null && (spec.has("pairMode") || spec.has("passAt")))
            throw new IllegalArgumentException("Choose a second subject first");
        String pairing = spec.has("pairMode") ? spec.get("pairMode").getAsString() : "both";
        rack = pairing.equals("rack_a_to_b") || pairing.equals("rack_b_to_a");
        pairMode = PairRig.Mode.parse(rack ? pairing.substring(5) : pairing);
        passAt = spec.has("passAt") ? spec.get("passAt").getAsDouble() : .5;
        if (!(passAt >= .2 && passAt <= .8)) throw new IllegalArgumentException("Set passAt from 0.2 to 0.8");
        String mode = spec.has("mode") ? spec.get("mode").getAsString() : "aim";
        if (!mode.equals("aim") && !mode.equals("follow")) throw new IllegalArgumentException("Use aim or follow");
        follow = mode.equals("follow");
        autofocus = !spec.has("autofocus") || spec.get("autofocus").getAsBoolean();
        if (rack && !autofocus) throw new IllegalArgumentException("Rack focus needs autofocus.");
        if (follow && !spec.has("anchor")) throw new IllegalArgumentException("Follow needs the original subject anchor");
        if (spec.has("anchor")) {
            var a = spec.getAsJsonArray("anchor");
            if (a.size() != 3) throw new IllegalArgumentException("Invalid subject anchor");
            anchor = new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
            if (!(anchor.lengthSqr() <= 3 * 3e7 * 3e7)) throw new IllegalArgumentException("Invalid subject anchor");
        } else anchor = center(entity, 1);
    }

    public boolean self() { return entity == Game.mc().player || (partner != null && partner == Game.mc().player); }

    private PairRig.@Nullable Actor actor(LivingEntity member, float pt) {
        if (level.getEntity(member.getId()) != member || !available(member)) return null;
        return SceneReplay.actor(member, center(member, pt));
    }

    public DirectorSequence.@Nullable Frame track(DirectorSequence.Frame base, float pt, double progress) {
        if (Game.mc().level != level) return null;
        var first = actor(entity, pt);
        var second = partner == null ? null : actor(partner, pt);
        if (first == null || (partner != null && second == null)) return null;
        Vec3 aim = second == null ? first.center() :
                first.center().lerp(second.center(), rack ? .5 : pairMode.weight(progress, passAt));
        Shot shot = base.shot();
        Vec3 pos = follow ? shot.pos().add(aim.subtract(anchor)) : shot.pos();
        double d = pos.distanceTo(aim);
        if (d < .01 || Math.abs(pos.x) > 3e7 || Math.abs(pos.y) > 3e7 || Math.abs(pos.z) > 3e7) return null;
        if (avoid) {
            if (d > 64) return null;
            pos = TrackingRig.clear(aim, pos, box -> level.getBlockCollisionsFromContext(CollisionContext.empty(), box));
            d = pos.distanceTo(aim);
            if (d < .20) return null;
        }
        float[] angles = DirectorCamera.lookAt(pos, aim);
        Shot view = new Shot(pos, angles[0], angles[1], shot.roll(), shot.fov());
        if (second != null && (rack || pairMode == PairRig.Mode.BOTH)) {
            var window = Game.mc().getWindow();
            double nativeAspect = (double)window.getWidth() / Math.max(1, window.getHeight());
            view = PairRig.fit(view, first, second, nativeAspect, aspect);
            if (view == null) return null;
            if (rack) d = Exposure.focus(view, first.center(), second.center(), pairMode.weight(progress, passAt));
        } else if (framing != 0) {
            var window = Game.mc().getWindow();
            double nativeAspect = (double)window.getWidth() / Math.max(1, window.getHeight());
            view = TrackingRig.frame(view, framing, aspect == 0 ? nativeAspect : Math.min(aspect, nativeAspect));
            // Focus is measured along the new optical axis.
            d = aim.subtract(pos).dot(Vec3.directionFromRotation(view.pitch(), view.yaw()));
        }
        return new DirectorSequence.Frame(view, autofocus ? Math.clamp(d, .2, 512) : base.focus());
    }

    /** Return ordinary editable keys. The anchor is refreshed when generating a new move. */
    public JsonObject move(String style, double seconds, double radius, double bearing, boolean fit) {
        if (!Double.isFinite(seconds) || seconds < .5 || seconds > 30 || !Double.isFinite(bearing)
                || !Double.isFinite(radius) || radius < 1 || radius > 32) {
            throw new IllegalArgumentException("Use 0.5–30 seconds, a 1–32 block radius and a finite bearing");
        }
        int intervals = switch (style) {
            case "orbit" -> 8;
            case "arc" -> 4;
            case "rise", "push", "hold" -> 1;
            default -> throw new IllegalArgumentException("Unknown move");
        };
        Vec3 aim = center(entity, 1);
        if (partner != null) aim = aim.lerp(center(partner, 1), pairMode.weight(0, passAt));
        JsonArray keys = path(style, intervals, aim, seconds, radius, bearing);
        if (fit) {
            double safe = clearance(new DirectorSequence(keys), aim, radius, intervals);
            if (safe < radius) {
                radius = Math.floor(safe * 4) / 4;
                if (radius < 1) throw new IllegalArgumentException("No clear shot. Change the angle or move to an open area.");
                keys = path(style, intervals, aim, seconds, radius, bearing);
            }
        }
        JsonObject result = new JsonObject();
        result.add("keys", keys);
        result.add("anchor", coordinates(aim));
        result.addProperty("radius", radius);
        return result;
    }

    // Generated paths scale about the subject. Shortening all rays by the same fraction
    // preserves the shape, even between the spline keys. Never change user-edited keys.
    private double clearance(DirectorSequence path, Vec3 aim, double radius, int intervals) {
        int samples = Math.max(12, (int)Math.ceil(radius * intervals * 4));
        double limit = radius;
        for (int i = 0; i <= samples; i++) {
            Vec3 position = path.at(path.duration() * i / samples).shot().pos();
            Vec3 delta = position.subtract(aim);
            double distance = delta.length();
            Vec3 end = position.add(delta.scale(.30 / distance));
            HitResult hit = level.clip(new ClipContext(aim, end, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.BLOCK) {
                double clear = aim.distanceTo(hit.getLocation()) - .30;
                limit = Math.min(limit, radius * clear / distance);
            }
        }
        return limit;
    }

    private static JsonArray path(String style, int intervals, Vec3 aim, double seconds, double radius, double bearing) {
        JsonArray keys = new JsonArray();
        for (int i = 0; i <= intervals; i++) {
            double u = (double)i / intervals;
            double angle = Math.toRadians(bearing + (style.equals("orbit") ? 360 : style.equals("arc") ? 120 : 0) * u);
            double distance = radius * (style.equals("push") ? 1 - .54 * u : 1);
            double lift = style.equals("rise") ? radius * (.05 + u) : radius * .20;
            Vec3 pos = aim.add(-Math.sin(angle) * distance, lift, Math.cos(angle) * distance);
            float[] look = DirectorCamera.lookAt(pos, aim);
            var frame = new DirectorSequence.Frame(new Shot(pos, look[0], look[1], 0, 48), pos.distanceTo(aim));
            keys.add(DirectorSequence.key(frame, seconds * u, intervals > 1 ? "spline" : "smooth"));
        }
        return keys;
    }
}
