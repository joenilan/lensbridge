package com.dreadedzombie.lensbridge.tools;

import com.dreadedzombie.lensbridge.DirectorCamera;
import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.Policy;
import com.dreadedzombie.lensbridge.cinema.Atmosphere;
import com.dreadedzombie.lensbridge.cinema.Effects;
import com.dreadedzombie.lensbridge.cinema.DirectorSequence;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.attribute.EnvironmentAttribute;
import static net.minecraft.world.attribute.EnvironmentAttributes.*;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.timeline.Timeline;
import net.minecraft.world.timeline.Timelines;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** Render-only clock. Never set level time, weather, game rules or the player's camera probe. */
public final class StudioSky implements ClockInstance {
    private static final ThreadLocal<StudioSky> RENDER = new ThreadLocal<>();
    private static volatile @Nullable StudioSky pending;
    public final ClientLevel level;
    private final DirectorSequence owner;
    private final @Nullable Atmosphere track;
    private final @Nullable Effects effects;
    private double outputTime;
    private final Timeline daylight;
    private final Map<EnvironmentAttribute<?>,Object> values = new IdentityHashMap<>();
    public Atmosphere.Sky sky;
    public double weatherTicks;

    private StudioSky(ClientLevel level, DirectorSequence owner, @Nullable Atmosphere track, @Nullable Effects effects) {
        this.level = level;
        this.owner = owner;
        this.track = track;
        this.effects = effects;
        this.sky = track == null ? new Atmosphere.Sky(0,0,0,1) : track.at(0);
        daylight = level.registryAccess().lookupOrThrow(Registries.TIMELINE).getValueOrThrow(Timelines.OVERWORLD_DAY);
    }

    public long totalTicks() { return sky.day(); }
    public float partialTick() { return 0; }
    public float rate() { return 0; }
    public boolean isPaused() { return true; }

    static void begin(ClientLevel level, DirectorSequence sequence, @Nullable Atmosphere track, @Nullable Effects effects) {
        var server = Game.mc().getSingleplayerServer();
        Policy.requireControl("Studio atmosphere");
        if (server == null || server.isPublished() || level.dimension() != Level.OVERWORLD)
            throw new IllegalStateException("Sky and effects need a private singleplayer Overworld.");
        pending = new StudioSky(level,sequence,track,effects);
    }

    static void seek(DirectorSequence sequence, double seconds) {
        var s = pending;
        if (s == null || s.owner != sequence) return;
        s.outputTime = seconds;
        if (s.track != null) s.sky = s.track.at(sequence.duration() == 0 ? 0 : seconds/sequence.duration());
        s.weatherTicks = seconds*20;
        s.values.clear();
    }

    static void end(DirectorSequence sequence) {
        if (pending != null && pending.owner == sequence) pending = null;
    }

    /** Scope getters to renderer callbacks, including shader uniforms. Never affect server or client ticks. */
    public static void render(Runnable draw) {
        StudioSky s = pending;
        if (s == null || DirectorCamera.program != s.owner || DirectorCamera.manualTime == null
                || !DirectorCamera.shown() || Game.mc().level != s.level || RENDER.get() != null) {
            draw.run();
            return;
        }
        RENDER.set(s);
        try { draw.run(); } finally { RENDER.remove(); }
    }

    public static @Nullable StudioSky current() {
        var s = pending == null ? null : RENDER.get();
        return s == null || s.track == null ? null : s;
    }

    static @Nullable StudioSky effectsScope() {
        var s = pending == null ? null : RENDER.get();
        return s == null || s.effects == null ? null : s;
    }

    void sampleEffects(Effects.Sink sink) {
        if (effects != null) effects.sample(outputTime,owner.duration(),sink);
    }

    public Object visual(EnvironmentAttribute<?> key, Object original) {
        if (key != SKY_COLOR && key != CLOUD_COLOR && key != FOG_COLOR && key != SUN_ANGLE && key != MOON_ANGLE
                && key != STAR_ANGLE && key != STAR_BRIGHTNESS && key != SUNRISE_SUNSET_COLOR
                && key != SKY_LIGHT_FACTOR && key != SKY_LIGHT_COLOR) return original;
        return values.computeIfAbsent(key, this::sample);
    }

    private <T> Object sample(EnvironmentAttribute<T> key) {
        var camera = Game.mc().gameRenderer.mainCamera();
        T base = level.dimensionType().attributes().applyModifier(key,key.defaultValue());
        base = level.getBiome(camera.blockPosition()).value().getAttributes().applyModifier(key,base);
        T value = daylight.attributes().contains(key)
                ? daylight.createTrackSampler(key, clock -> this).applyTimeBased(base,sky.day()) : base;
        float rain = sky.rain();
        if (key == SKY_LIGHT_FACTOR) return (Float)value * sky.light() * (1-.48f*rain);
        if (key == STAR_BRIGHTNESS) return (Float)value * (1-rain);
        if (key == SKY_COLOR || key == FOG_COLOR) {
            var c = new Vector3f((Vector3fc)value);
            float grey = (.3f*c.x+.59f*c.y+.11f*c.z)*.69f;
            return c.lerp(new Vector3f(grey,grey,grey),rain);
        }
        return value;
    }
}
