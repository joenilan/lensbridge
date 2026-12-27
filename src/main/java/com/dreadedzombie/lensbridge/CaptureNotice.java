package com.dreadedzombie.lensbridge;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * What the player sees while an AI works the camera (owner, 2026-12-03: a window that sat still on their own view,
 * while shots were taken from a hidden camera, looked like a frozen, broken game, and gave no sign of any shot).
 *
 * <p>From the first AI tool call until the AI has been quiet for {@link #SESSION_MS}:
 * <ul>
 * <li>a banner across the top: "Lensbridge is shooting, please don't touch the game", the current tool, how many
 * shots so far and the stop key;</li>
 * <li>the window shows what the AI's camera sees, live (when it uses one; config {@code showCameraView});</li>
 * <li>every picture taken flashes in the bottom right corner for a few seconds: a small copy of the shot itself;</li>
 * <li>a capture that takes over the game for longer ({@link #CARD_AFTER_MS}) gets the full "don't touch" card, with
 * the latest frame in it, the seconds and frames so far;</li>
 * <li>at the end, "Lensbridge: done, you can play".</li>
 * </ul>
 * The player's own Alt+R recordings show none of it.
 *
 * <p>None of it reaches the captured files: GameRendererMixin calls {@link #afterFrame} once the frame (world and
 * HUD) is finished. If there is anything to show, the finished frame is first copied to a clean target, and only then
 * is the overlay drawn over the main target in a second GUI pass. {@link Capture#grabImage} reads the clean copy
 * whenever the last frame had the overlay on it. During a stealth capture MinecraftMixin presents such frames instead
 * of the held copy of the player's last frame, because a held, unchanging picture is exactly what looked frozen.
 *
 * <p>26.x: GUI drawing is split into extraction ({@link GuiGraphicsExtractor} fills the GUI render state) and a
 * render pass ({@code GuiRenderer.render()}, which resets the state when done), and the window is a swapchain surface
 * that is blitted and presented every frame. The second pass is hooked just before {@code GuiRenderer.endFrame()} in
 * {@code GameRenderer.render()}, so the overlay is on the main target before Minecraft blits it to the surface.
 */
public final class CaptureNotice {
    /** The full card only for captures longer than this, so a single quick screenshot doesn't flash it. */
    private static final long CARD_AFTER_MS = 600;
    /** The AI counts as working until it has made no tool call for this long. */
    private static final long SESSION_MS = 15_000;
    private static final long DONE_FOR_MS = 3500;
    /** How long a shot stays in the corner, and how long its white flash lasts. */
    private static final long SHOT_FOR_MS = 6000;
    private static final long FLASH_MS = 500;

    private static final Identifier SHOT_ID = Identifier.fromNamespaceAndPath("lensbridge", "last_shot");

    /** The tool being run (set by BridgeServer.call). */
    public static volatile @Nullable String task;
    /** The last AI tool call, started or finished (System.currentTimeMillis). */
    private static volatile long lastCall;
    private static volatile int callsRunning;
    private static volatile int frames;
    private static volatile int shots;
    private static volatile long lastShotAt;
    private static volatile @Nullable String lastShotTask;

    private static long busySince;
    private static boolean sessionShown;
    private static long doneUntil;
    private static int sessionShots;

    private static @Nullable TextureTarget clean;
    private static int shotW;
    private static int shotH;
    /** The last finished frame had the overlay drawn on it: grabs must read {@link #clean}. Render thread. */
    private static boolean lastFrameCovered;

    private CaptureNotice() {
    }

    /** An AI tool call starts (BridgeServer.call). Any thread. */
    public static void callStarted(String tool) {
        lastCall = System.currentTimeMillis();
        synchronized (CaptureNotice.class) {
            callsRunning++;
        }
    }

    /** An AI tool call has finished. Any thread. */
    public static void callEnded() {
        lastCall = System.currentTimeMillis();
        synchronized (CaptureNotice.class) {
            callsRunning = Math.max(0, callsRunning - 1);
        }
    }

    /**
     * A frame is being captured from {@code target} (Capture.grabImage, render thread): count it. Its picture comes
     * to {@link #shotImage} once read back.
     */
    public static void grabbed(Minecraft mc, RenderTarget target) {
        frames++;
        if (Recorder.running()) {
            return;   // the player's own recording, or a real-time one: no corner picture
        }
        shots++;
        lastShotAt = System.currentTimeMillis();
        lastShotTask = task;
    }

    /** The target captures should read: the clean copy when the overlay covers the main one. Render thread. */
    public static RenderTarget captureTarget(Minecraft mc) {
        return lastFrameCovered && clean != null && clean.width == mc.gameRenderer.mainRenderTarget().width
                && clean.height == mc.gameRenderer.mainRenderTarget().height ? clean : mc.gameRenderer.mainRenderTarget();
    }

    /** The overlay is on the frame being presented. Render thread. */
    public static boolean covering() {
        return lastFrameCovered;
    }

    /** An AI is working the game right now (tool calls within the last {@link #SESSION_MS}, or a capture). */
    public static boolean session() {
        if (!Lensbridge.config().captureNotice) {
            return false;
        }
        return callsRunning > 0 || aiCapturing() || System.currentTimeMillis() - lastCall < SESSION_MS;
    }

    /** The window should show the AI's camera live rather than the player's still view. */
    public static boolean showCameraView() {
        return Lensbridge.config().showCameraView && session();
    }

    /** Frames must keep coming (Dynamic FPS draws 1 a second in the background): the overlay is up. Any thread. */
    public static boolean wantsFrames() {
        return session() || System.currentTimeMillis() < doneUntil;
    }

    /** An AI capture that the player should keep their hands off: not their own Alt+R recording. */
    private static boolean aiCapturing() {
        return Capture.busy() && !Recorder.running();
    }

    /**
     * End of GameRenderer.render, after the GUI pass. Decides what to show, keeps a clean copy of the frame and draws
     * the overlay with {@code drawGui}, which runs a second GUI pass over the main target. Render thread.
     */
    public static void afterFrame(Minecraft mc, java.util.function.Consumer<java.util.function.Consumer<GuiGraphicsExtractor>> drawGui) {
        lastFrameCovered = false;
        if (!Lensbridge.config().captureNotice || mc.level == null) {
            sessionShown = false;
            busySince = 0;
            return;
        }
        long now = System.currentTimeMillis();
        boolean busy = aiCapturing();
        boolean session = session();
        if (busy) {
            if (busySince == 0) {
                busySince = now;
                frames = 0;
            }
        } else {
            busySince = 0;
        }
        if (session) {
            if (!sessionShown) {
                sessionShown = true;
                sessionShots = shots;
                probed = "";
            }
        } else if (sessionShown) {
            sessionShown = false;
            doneUntil = now + DONE_FOR_MS;
        }
        boolean card = busy && now - busySince >= CARD_AFTER_MS;
        boolean done = !session && now < doneUntil;
        if (!card && !session && !done) {
            return;
        }
        if (!copyClean(mc)) {
            return;   // without a clean copy the overlay would end up in the capture: leave it out
        }
        lastFrameCovered = true;
        long seconds = card ? (now - busySince) / 1000 : 0;
        int sessionCount = shots - sessionShots;
        drawGui.accept(g -> {
            if (card) {
                drawCard(mc, g, seconds);
            } else if (session) {
                drawBanner(mc, g, now, sessionCount);
                drawShot(mc, g, now);
            } else {
                drawDone(mc, g);
            }
        });
        String phase = card ? (seconds >= 2 ? "card" : "")
                : session ? (sessionCount > 0 && now - lastShotAt > FLASH_MS ? "banner" + Math.min(sessionCount, 3) : "")
                : "done";
        probe(mc, phase);
    }

    // ---- self-check -------------------------------------------------------------------------------------------

    /**
     * Self-check, in any game: while a folder {@code <game>/lensbridge/notice-check} exists, what the window shows
     * (overlay and all) is saved there once per phase and session. It reads the game's own picture, nothing else.
     */
    private static String probed = "";
    private static long probeLooked;
    private static boolean probeOn;

    private static void probe(Minecraft mc, String phase) {
        long now = System.currentTimeMillis();
        if (now - probeLooked > 1000) {
            probeLooked = now;
            probeOn = java.nio.file.Files.isDirectory(probeDir(mc));
        }
        if (!probeOn || phase.isEmpty() || probed.contains("|" + phase)) {
            return;
        }
        probed += "|" + phase;
        java.nio.file.Path out = probeDir(mc).resolve("notice_" + phase + "_" + now + ".png");
        net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), img -> {
            try (img) {
                img.writeToFile(out);
            } catch (Exception e) {
                Lensbridge.LOGGER.warn("notice check failed", e);
            }
        });
    }

    private static java.nio.file.Path probeDir(Minecraft mc) {
        return mc.gameDirectory.toPath().resolve(Lensbridge.config().captureDir).resolve("notice-check");
    }

    // ---- pictures ---------------------------------------------------------------------------------------------

    private static boolean copyClean(Minecraft mc) {
        RenderTarget main = mc.gameRenderer.mainRenderTarget();
        if (main.getColorTexture() == null) {
            return false;
        }
        try {
            if (clean == null) {
                // 26.x: a target is made with its formats; colour only, in the main target's format so the copy fits
                clean = new TextureTarget("lensbridge clean frame", main.width, main.height, main.getColorTexture().getFormat(), null);
            } else if (clean.width != main.width || clean.height != main.height) {
                clean.resize(main.width, main.height);
            }
            clean.copyColorFrom(main);
            return true;
        } catch (RuntimeException e) {
            Lensbridge.LOGGER.warn("Capture notice: couldn't keep a clean copy of the frame, not showing the notice", e);
            return false;
        }
    }

    /** Width of the corner picture's texture; its height follows the frame. */
    private static final int THUMB_W = 480;
    private static @Nullable DynamicTexture shotTexture;
    private static long lastThumb;

    /**
     * A captured frame (Capture.grabImage, off the render thread): a small copy becomes the corner picture. At most
     * four a second, so long sequences cost next to nothing.
     */
    public static void shotImage(com.mojang.blaze3d.platform.NativeImage full) {
        if (Recorder.running() || !Lensbridge.config().captureNotice || full.getWidth() <= 0 || full.getHeight() <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastThumb < 250) {
            return;
        }
        lastThumb = now;
        int th = Math.max(1, Math.round(THUMB_W * (float) full.getHeight() / full.getWidth()));
        com.mojang.blaze3d.platform.NativeImage small = new com.mojang.blaze3d.platform.NativeImage(THUMB_W, th, false);
        try {
            // 26.x: Screenshot.takeScreenshot already makes every pixel opaque, so the sky needs no alpha fix here
            full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), small);
        } catch (RuntimeException e) {
            small.close();
            Lensbridge.LOGGER.debug("Capture notice: couldn't make the corner picture", e);
            return;
        }
        Game.run(() -> {
            Minecraft mc = Game.mc();
            if (shotTexture != null && shotTexture.getPixels() != null && shotTexture.getPixels().getHeight() == th) {
                shotTexture.setPixels(small);
                shotTexture.upload();
            } else {
                if (shotTexture != null) {
                    mc.getTextureManager().release(SHOT_ID);
                }
                shotTexture = new DynamicTexture(() -> "lensbridge last shot", small);
                mc.getTextureManager().register(SHOT_ID, shotTexture);
            }
            shotW = THUMB_W;
            shotH = th;
        });
    }

    // ---- drawing ----------------------------------------------------------------------------------------------

    private static String what() {
        String t = task;
        return t == null ? "camera" : t.replace('_', ' ');
    }

    /** A slow pulse, so the overlay is plainly alive and never mistaken for a frozen picture. */
    private static float pulse() {
        return 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 250.0);
    }

    private static void drawBanner(Minecraft mc, GuiGraphicsExtractor g, long now, int count) {
        int w = g.guiWidth();
        Font font = mc.font;
        g.fill(0, 0, w, 34, 0xD0101418);
        g.fill(0, 34, w, 35, 0xFFE04040);
        int red = 0xFF000000 | ((int) (0xFF * pulse()) << 16) | 0x2020;
        Component title = Component.literal("● Lensbridge is shooting: please don't touch the game");
        g.pose().pushMatrix();
        g.pose().translate(w / 2f, 5);
        g.pose().scale(1.4f, 1.4f);
        g.centeredText(font, title, 0, 0, red);
        g.pose().popMatrix();
        String sub = "Working: " + what() + "  ·  " + count + " shot" + (count == 1 ? "" : "s") + " so far  ·  not frozen  ·  Alt+Backspace stops it";
        g.centeredText(font, Component.literal(sub), w / 2, 22, 0xFFC8D0D8);
    }

    /** The last shot, small, bottom right, with a white flash when it was just taken. */
    private static void drawShot(Minecraft mc, GuiGraphicsExtractor g, long now) {
        long age = now - lastShotAt;
        if (shotTexture == null || shotW <= 0 || age > SHOT_FOR_MS) {
            return;
        }
        int sw = g.guiWidth();
        int sh = g.guiHeight();
        int w = Math.round(sw * 0.28f);
        int h = Math.round(w * (float) shotH / shotW);
        int x = sw - w - 8;
        int y = sh - h - 48;   // above the hotbar
        int border = age < FLASH_MS ? 3 : 1;
        int edge = age < FLASH_MS ? 0xFFFFFFFF : 0xFFE04040;
        g.fill(x - border, y - border, x + w + border, y + h + border, edge);
        blitFrame(g, x, y, w, h);
        if (age < FLASH_MS) {
            int a = (int) (0xC0 * (1f - age / (float) FLASH_MS));
            g.fill(x, y, x + w, y + h, (a << 24) | 0xFFFFFF);
        }
        g.fill(x, y + h - 11, x + w, y + h, 0xB0000000);
        String t = lastShotTask == null ? "shot" : lastShotTask.replace('_', ' ');
        String label = mc.font.plainSubstrByWidth("Shot taken: " + t + "  ·  " + (age / 1000) + " s ago", w - 6);
        g.text(mc.font, label, x + 3, y + h - 10, 0xFFFFFFFF, false);
    }

    /**
     * The corner picture (a small, fully opaque copy of the last captured frame).
     */
    private static void blitFrame(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.blit(RenderPipelines.GUI_TEXTURED, SHOT_ID, x, y, 0f, 0f, w, h, shotW, shotH, shotW, shotH);
    }

    private static void drawCard(Minecraft mc, GuiGraphicsExtractor g, long seconds) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        Font font = mc.font;
        g.fill(0, 0, w, h, 0xE0101418);
        int amber = 0xFF000000 | ((int) (0xFF * pulse()) << 16) | ((int) (0xC0 * pulse()) << 8) | 0x30;
        // the latest frame, so the player sees what is being filmed
        int pw = 0;
        int ph = 0;
        if (shotTexture != null && shotW > 0) {
            pw = Math.min(Math.round(w * 0.36f), 260);
            ph = Math.round(pw * (float) shotH / shotW);
        }
        int top = Math.max(8, h / 2 - (ph + 120) / 2);
        scaled(g, font, Component.literal("Lensbridge is filming"), w / 2, top, 3.0f, amber);
        scaled(g, font, Component.literal("Please don't touch the game."), w / 2, top + 32, 1.5f, 0xFFFFFFFF);
        scaled(g, font, Component.literal("It isn't frozen or broken: Lensbridge is taking pictures and gives it back when done."), w / 2, top + 50, 1.0f, 0xFFD0D8E0);
        int py = top + 64;
        if (ph > 0) {
            int px = w / 2 - pw / 2;
            g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, amber);
            blitFrame(g, px, py, pw, ph);
            py += ph + 6;
        }
        String progress = what() + "  ·  " + seconds + " s" + (frames > 0 ? "  ·  " + frames + " frame" + (frames == 1 ? "" : "s") : "");
        scaled(g, font, Component.literal(progress), w / 2, py, 1.0f, 0xFF9AD0FF);
        scaled(g, font, Component.literal("Alt+Backspace stops it now"), w / 2, py + 14, 1.0f, 0xFF808890);
    }

    private static void drawDone(Minecraft mc, GuiGraphicsExtractor g) {
        int w = g.guiWidth();
        Component text = Component.literal("Lensbridge: done shooting, you can play");
        g.fill(0, 0, w, 24, 0xD0102010);
        g.fill(0, 24, w, 25, 0xFF60D060);
        g.pose().pushMatrix();
        g.pose().translate(w / 2f, 6);
        g.pose().scale(1.4f, 1.4f);
        g.centeredText(mc.font, text, 0, 0, 0xFF80F080);
        g.pose().popMatrix();
    }

    private static void scaled(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        g.centeredText(font, text, 0, 0, color);
        g.pose().popMatrix();
    }
}
