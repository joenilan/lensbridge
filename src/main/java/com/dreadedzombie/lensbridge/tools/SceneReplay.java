package com.dreadedzombie.lensbridge.tools;

import com.dreadedzombie.lensbridge.Capture;
import com.dreadedzombie.lensbridge.DirectorCamera;
import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.Inset;
import com.dreadedzombie.lensbridge.Policy;
import com.dreadedzombie.lensbridge.api.LensbridgeClient;
import com.dreadedzombie.lensbridge.cinema.DirectorSequence;
import com.dreadedzombie.lensbridge.cinema.PairRig;
import com.dreadedzombie.lensbridge.cinema.Props;
import com.dreadedzombie.lensbridge.cinema.ReplayRange;
import com.dreadedzombie.lensbridge.cinema.ReplayTimeMap;
import com.dreadedzombie.lensbridge.cinema.Solo;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleToIntFunction;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One bounded, world-local strip of extracted poses. The server is never rewound.
 * Only the client thread accesses render states. No fake entities enter a level.
 */
public final class SceneReplay {
    private static final int MAX_ACTORS = 24, MAX_POSES = 12000;
    private static @Nullable SceneReplay saved;
    private static @Nullable DirectorSequence owner;
    private static int generation;

    private final String id = UUID.randomUUID().toString();
    private final ClientLevel level;
    private final int fps, epoch;
    private final Set<UUID> cast = new HashSet<>();
    private final List<Map<UUID, Pose>> frames = new ArrayList<>();

    private record Pose(EntityRenderState state, int outline) {}
    private int poses, cursor;
    private DoubleToIntFunction timing = time -> 0;

    private SceneReplay(ClientLevel level, int fps) {
        this.level = level;
        this.fps = fps;
        this.epoch = generation;
    }

    /** Capture worker. A failed take never replaces the last good one. */
    static JsonObject record(int fps, double seconds) {
        if (fps < 1 || fps > 60 || !Double.isFinite(seconds) || seconds < .5 || seconds > 30
                || Math.round(seconds * fps) > 720 || Math.round(seconds * fps) < 2)
            throw new IllegalArgumentException("Record 0.5–30 seconds at 1–60 fps, 2–720 frames");
        int count = (int)Math.round(seconds * fps);
        if (Capture.busy()) throw new IllegalStateException("Finish the current capture first");
        Capture.lock();
        try {
            SceneReplay take = Game.call(() -> {
                Policy.requireCameras();
                var mc = Game.mc();
                if (mc.level == null || mc.player == null || DirectorCamera.active)
                    throw new IllegalStateException("Join a world and return to your view before recording");
                return new SceneReplay(mc.level, fps);
            });
            try (var clock = new ExportClock(take.level, null, fps, 1)) {
                clock.start();
                for (int i = 0; i < count; i++) {
                    Capture.checkCancelled();
                    clock.seek(i);
                    Game.run(take::sample);
                }
                clock.finish(count);
            }
            return Game.call(() -> {
                take.validate();
                if (take.cast.isEmpty()) throw new IllegalStateException("No visible mobs, items or projectiles within 32 blocks");
                saved = take;
                return take.info();
            });
        } finally {
            Capture.unlock();
        }
    }

    private void validate() {
        var mc = Game.mc();
        var server = mc.getSingleplayerServer();
        if (generation != epoch || mc.level != level || mc.player == null || server == null || server.isPublished())
            throw new IllegalStateException("Replay expired. Record again in private singleplayer.");
        Policy.requireCameras();
        Policy.requireControl("Scene replay");
    }

    private void sample() {
        validate();
        var mc = Game.mc();
        if (DirectorCamera.active) throw new IllegalStateException("Camera changed during recording");
        var dispatcher = mc.getEntityRenderDispatcher();
        var camera = dispatcher.camera;
        var picked = dispatcher.crosshairPickEntity;
        Map<UUID, Pose> frame = new LinkedHashMap<>();
        try {
            // Capture outside the original frustum too. Each extraction builds a fresh state.
            dispatcher.prepare(mc.gameRenderer.getMainCamera(), null);
            for (Entity e : level.entitiesForRendering()) {
                if (!(e instanceof Mob || e instanceof ItemEntity || e instanceof Projectile)
                        || e.isRemoved() || e.distanceToSqr(mc.player) > 32 * 32 || e.isInvisibleTo(mc.player)
                        || Props.isProp(e) || Solo.hides(e) || LensbridgeClient.isEntityHidden(e)) continue;
                cast.add(e.getUUID());
                if (cast.size() > MAX_ACTORS || ++poses > MAX_POSES)
                    throw new IllegalStateException("Replay limit: 24 actors or 12000 poses. Use a smaller set or shorter take.");
                var state = dispatcher.extractEntity(e, Rendering.forcedPartial);
                frame.put(e.getUUID(), new Pose(state, state.outlineColor));
            }
            frames.add(frame);
        } finally {
            dispatcher.prepare(camera, picked);
        }
    }

    private JsonObject info() {
        var result = new JsonObject();
        result.addProperty("id", id);
        result.addProperty("fps", fps);
        result.addProperty("frames", frames.size());
        result.addProperty("actors", cast.size());
        result.addProperty("poses", poses);
        return result;
    }

    static JsonObject status() {
        if (saved == null) return new JsonObject();
        saved.validate();
        return saved.info();
    }

    public static void clear() {
        if (owner != null && owner == DirectorCamera.program) DirectorCamera.release();
        owner = null;
        saved = null;
        generation++;
    }

    static void discard(String id) {
        if (Capture.busy()) throw new IllegalStateException("Finish the current capture first");
        require(id);
        clear();
    }

    private static SceneReplay require(String id) {
        if (saved == null || !saved.id.equals(id)) throw new IllegalStateException("Replay unavailable. Refresh or record a scene.");
        saved.validate();
        return saved;
    }

    static void begin(DirectorSequence sequence, String id, @Nullable Integer start, boolean backwards,
                      double lastTime, boolean preview, @Nullable JsonArray timeMap, int outputFps, boolean shutter) {
        var take = require(id);
        int first = start == null ? (backwards ? take.frames.size() - 1 : 0) : start;
        if (timeMap == null) {
            // Validate every output frame start. A partial final exposure may hold the last pose.
            new ReplayRange(take.frames.size(), take.fps, first, backwards, preview).index(lastTime);
            take.timing = new ReplayRange(take.frames.size(), take.fps, first, backwards, true)::index;
        } else {
            var map = new ReplayTimeMap(timeMap, take.frames.size(), outputFps);
            map.source(lastTime, shutter);
            take.timing = t -> map.source(t, shutter);
        }
        take.cursor = take.timing.applyAsInt(0);
        owner = sequence;
    }

    static void seek(DirectorSequence sequence, double time) {
        if (owner == sequence && saved != null) {
            saved.validate();
            saved.cursor = saved.timing.applyAsInt(time);
        }
    }

    static void end(DirectorSequence sequence) {
        if (owner == sequence) owner = null;
    }

    private static boolean active() {
        return saved != null && owner != null && DirectorCamera.program == owner
                && DirectorCamera.manualTime != null && Game.mc().level == saved.level && DirectorCamera.shown()
                && !Inset.thisFrame && !Inset.fullFrame;
    }

    public static boolean replaces(Entity entity) {
        return active() && saved.cast.contains(entity.getUUID());
    }

    public static PairRig.@Nullable Actor actor(Entity entity, Vec3 live) {
        if (!active()) return new PairRig.Actor(live, entity.getBbWidth(), entity.getBbHeight());
        var pose = saved.frames.get(saved.cursor).get(entity.getUUID());
        if (pose == null) return null;
        var state = pose.state();
        return new PairRig.Actor(new Vec3(state.x, state.y + state.boundingBoxHeight * .56, state.z),
                state.boundingBoxWidth, state.boundingBoxHeight);
    }

    public static void append(LevelRenderState state, boolean showOutlines) {
        if (!active()) return;
        var take = saved;
        for (var entry : take.frames.get(take.cursor).entrySet()) {
            var live = take.level.getEntity(entry.getKey());
            if (live != null && (Solo.hides(live) || LensbridgeClient.isEntityHidden(live))) continue;
            var pose = entry.getValue();
            var actor = pose.state();
            // The old renderer may reset the submitted outline color in place.
            actor.outlineColor = showOutlines ? pose.outline() : 0;
            state.haveGlowingEntities |= actor.appearsGlowing();
            state.entityRenderStates.add(actor);
        }
    }
}
