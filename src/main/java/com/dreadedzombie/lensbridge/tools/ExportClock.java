package com.dreadedzombie.lensbridge.tools;

import com.dreadedzombie.lensbridge.DirectorCamera;
import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.Policy;
import com.dreadedzombie.lensbridge.cinema.DirectorSequence;
import com.mojang.logging.LogUtils;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.permissions.Permissions;

/**
 * Only the capture worker waits. The integrated server broadcasts ordinary vanilla steps.
 * A step is complete when the server has simulated it AND the client has ticked particles.
 * Render waits and aperture samples spend no simulation time.
 */
public final class ExportClock implements AutoCloseable {
    // Written and sampled exclusively on the client thread. Never reset across captures.
    private static long particleTicks;
    public static void particleTick() { particleTicks++; }

    private final ClientLevel level;
    private final @Nullable DirectorSequence sequence;
    private final IntegratedServer server;
    private final int fps;
    private final int quarters;
    private long startWorld, startParticles;
    private int advanced;
    private boolean resume, stepping;
    private volatile boolean closed;

    ExportClock(ClientLevel level, @Nullable DirectorSequence sequence, int fps, double speed) {
        this.level = level;
        this.sequence = sequence;
        this.fps = fps;
        if (speed != -1 && speed != 0 && speed != .25 && speed != .5 && speed != 1 && speed != 2 && speed != 4) {
            throw new IllegalArgumentException("Choose Live (-1), still (0), 0.25, 0.5, 1, 2 or 4 for world speed");
        }
        quarters = (int)(speed * 4);
        if (speed < 0) {
            server = null;
            return;
        }
        Policy.requireControl("Director synchronized export");
        server = Game.call(() -> {
            var mc = Game.mc();
            var local = mc.getSingleplayerServer();
            if (mc.level != level || local == null || local.isPublished() || mc.player == null
                    || !mc.player.permissions().hasPermission(Permissions.COMMANDS_ADMIN)) {
                throw new IllegalStateException("Sync needs private singleplayer with /tick permission. Choose Live for other worlds.");
            }
            return local;
        });
    }

    private <T> T onServer(Supplier<T> work) {
        try {
            return server.submit(work).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new IllegalStateException("Export clock interrupted: " + cause, cause);
        }
    }

    void start() {
        if (server == null) return;
        onServer(() -> {
            var ticks = server.tickRateManager();
            if (closed || server.isPublished() || server.isPaused() || ticks.isSprinting() || ticks.isSteppingForward()) {
                throw new IllegalStateException("Resume the game and finish any other tick operation first");
            }
            resume = !ticks.isFrozen();
            if (resume) ticks.setFrozen(true);
            return true;
        });
        startParticles = awaitClient(-1);
        startWorld = onServer(() -> server.overworld().getGameTime());
        Rendering.forcedPartial = 1;
    }

    private long awaitClient(int expected) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        do {
            long seen = Game.call(() -> {
                var mc = Game.mc();
                if (mc.level != level || mc.getSingleplayerServer() != server || mc.isPaused()
                        || DirectorCamera.program != sequence || (sequence == null && DirectorCamera.active)) throw new IllegalStateException("Camera or world interrupted");
                var ticks = level.tickRateManager();
                if (expected >= 0 && (!ticks.isFrozen() || particleTicks > startParticles + expected)) {
                    throw new IllegalStateException("World clock changed during export");
                }
                if (!ticks.isFrozen() || ticks.runsNormally() || ticks.isSteppingForward()) return -1L;
                return particleTicks;
            });
            if (seen >= 0 && (expected < 0 || seen == startParticles + expected)) return seen;
            Game.sleep(10);
        } while (System.nanoTime() < deadline);
        throw new IllegalStateException("Client did not complete the requested world and particle steps");
    }

    // Sample at i/fps, including frame zero. At a tick boundary use the current pose (partial 1).
    // Between ticks advance to the next pose and interpolate back. No accumulated rounding error.
    void seek(int frame) {
        if (server == null) return;
        int numerator = frame * 5 * quarters;
        int target = (numerator + fps - 1) / fps;
        if (target > advanced) {
            int delta = target - advanced;
            onServer(() -> {
                var ticks = server.tickRateManager();
                if (closed || server.isPublished() || server.isPaused() || ticks.isSteppingForward()
                        || server.overworld().getGameTime() != startWorld + advanced || !ticks.stepGameIfPaused(delta)) {
                    throw new IllegalStateException("World clock changed during export");
                }
                stepping = true;
                return true;
            });
            awaitClient(target);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!onServer(() -> {
                var ticks = server.tickRateManager();
                if (ticks.isSteppingForward()) return false;
                if (!ticks.isFrozen() || server.overworld().getGameTime() != startWorld + target) {
                    throw new IllegalStateException("Server tick count did not match the export");
                }
                stepping = false;
                return true;
            })) {
                if (System.nanoTime() > deadline) throw new IllegalStateException("Server did not finish stepping");
                Game.sleep(10);
            }
            advanced = target;
        }
        Rendering.forcedPartial = numerator % fps == 0 ? 1 : (float)(numerator % fps) / fps;
    }

    void finish(int frames) {
        if (server == null) return;
        // Consume the final display interval too, so adjacent exports meet at the cut.
        seek(frames);
        long count = awaitClient(advanced) - startParticles;
        long elapsed = onServer(() -> server.overworld().getGameTime()) - startWorld;
        if (elapsed != advanced) throw new IllegalStateException("World clock changed at the cut");
        LogUtils.getLogger().info("Director sync: {} frames at {} fps, {}x, {} world ticks, {} particle ticks, restore {}",
                frames, fps, quarters / 4.0, elapsed, count, resume ? "running" : "frozen");
    }

    @Override public void close() {
        if (server == null) return;
        closed = true;
        Rendering.forcedPartial = -1;
        onServer(() -> {
            var ticks = server.tickRateManager();
            if (stepping && ticks.isSteppingForward()) ticks.stopStepping();
            if (resume && ticks.isFrozen()) ticks.setFrozen(false);
            return true;
        });
    }
}
