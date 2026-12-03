package com.dreadedzombie.lensbridge;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The "don't touch, Lensbridge is filming" card (owner, 2026-12-03: a capture that takes over the window looked like
 * a frozen, broken game).
 *
 * <p>While an AI capture runs (any sequence holding the capture lock, except the player's own Alt+R recording), the
 * window shows a dark card over the camera's view: what is being filmed, for how long so far, how many frames, and the
 * stop key. When it ends, a short "done, you can play" banner.
 *
 * <p>It never reaches the captured files: GameRendererMixin calls {@link #afterFrame} once the frame (world and HUD) is
 * finished. If there is anything to show, the finished frame is first copied to a clean target, and only then is the
 * card drawn over the main target in a second GUI pass. {@link Capture#grabImage} reads the clean copy whenever the
 * last frame had the card on it. MinecraftMixin presents the frame even during a stealth capture while the card is up,
 * because a held, unchanging picture is exactly what looked frozen.
 */
public final class CaptureNotice {
    /** Show the card only for captures that last longer than this, so a single quick screenshot doesn't flash it. */
    private static final long SHOW_AFTER_MS = 600;
    private static final long DONE_FOR_MS = 3500;

    /** The tool that is capturing, for the card (set by BridgeServer.call). */
    public static volatile @Nullable String task;
    private static volatile int frames;
    private static long busySince;
    private static boolean shown;
    private static long doneUntil;

    private static @Nullable TextureTarget clean;
    /** The last finished frame had the card drawn on it: grabs must read {@link #clean}. Render thread. */
    private static boolean lastFrameCovered;

    private CaptureNotice() {
    }

    /** One more frame was captured (any thread). */
    public static void frameTaken() {
        frames++;
    }

    /** The target captures should read: the clean copy when the card covers the main one. Render thread. */
    public static RenderTarget captureTarget(Minecraft mc) {
        return lastFrameCovered && clean != null && clean.width == mc.getMainRenderTarget().width
                && clean.height == mc.getMainRenderTarget().height ? clean : mc.getMainRenderTarget();
    }

    /** The card (or the done banner) is on the frame being presented. Render thread. */
    public static boolean covering() {
        return lastFrameCovered;
    }

    /** An AI capture that the player should keep their hands off: not their own Alt+R recording. */
    private static boolean aiCapturing() {
        return Capture.busy() && !Recorder.running();
    }

    /**
     * End of GameRenderer.render, after the GUI pass. Decides what to show, keeps a clean copy of the frame and draws
     * the card or banner with {@code drawGui}, which runs a second GUI pass over the main target. Render thread.
     */
    public static void afterFrame(Minecraft mc, java.util.function.Consumer<java.util.function.Consumer<GuiGraphics>> drawGui) {
        lastFrameCovered = false;
        if (!Lensbridge.config().captureNotice || mc.level == null) {
            shown = false;
            busySince = 0;
            return;
        }
        long now = System.currentTimeMillis();
        boolean busy = aiCapturing();
        if (busy) {
            if (busySince == 0) {
                busySince = now;
                frames = 0;
                probed = "";
            }
        } else {
            if (shown) {
                doneUntil = now + DONE_FOR_MS;
            }
            shown = false;
            busySince = 0;
        }
        boolean card = busy && now - busySince >= SHOW_AFTER_MS;
        boolean done = !busy && now < doneUntil;
        if (!card && !done) {
            return;
        }
        if (card) {
            shown = true;
        }
        if (!copyClean(mc)) {
            return;   // without a clean copy the card would end up in the capture: leave it out
        }
        lastFrameCovered = true;
        long seconds = (now - (card ? busySince : now)) / 1000;
        drawGui.accept(g -> {
            if (card) {
                drawCard(mc, g, seconds);
            } else {
                drawDone(mc, g);
            }
        });
        probe(mc, card, seconds);
    }

    /** Development check only (-Dlensbridge.noticeProbe=<dir>): save what the window shows, card and all, once per phase. */
    private static String probed = "";

    private static void probe(Minecraft mc, boolean card, long seconds) {
        String dir = System.getProperty("lensbridge.noticeProbe");
        String phase = card ? (seconds >= 2 ? "card" : "") : "done";
        if (dir == null || phase.isEmpty() || phase.equals(probed)) {
            return;
        }
        probed = phase;
        net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget(), img -> {
            try (img) {
                java.nio.file.Path out = java.nio.file.Path.of(dir, "notice_" + phase + "_" + System.currentTimeMillis() + ".png");
                java.nio.file.Files.createDirectories(out.getParent());
                img.writeToFile(out);
            } catch (Exception e) {
                Lensbridge.LOGGER.warn("notice probe failed", e);
            }
        });
    }

    private static boolean copyClean(Minecraft mc) {
        RenderTarget main = mc.getMainRenderTarget();
        if (main.getColorTexture() == null) {
            return false;
        }
        try {
            if (clean == null) {
                clean = new TextureTarget("lensbridge clean frame", main.width, main.height, false);
            } else if (clean.width != main.width || clean.height != main.height) {
                clean.resize(main.width, main.height);
            }
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main.getColorTexture(), clean.getColorTexture(),
                    0, 0, 0, 0, 0, main.width, main.height);
            return true;
        } catch (RuntimeException e) {
            Lensbridge.LOGGER.warn("Capture notice: couldn't keep a clean copy of the frame, not showing the notice", e);
            return false;
        }
    }

    private static void drawCard(Minecraft mc, GuiGraphics g, long seconds) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        Font font = mc.font;
        g.fill(0, 0, w, h, 0xD8101418);
        int cy = h / 2;
        // a slow pulse on the title, so it's plainly alive and not a frozen picture
        float pulse = 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 300.0);
        int amber = 0xFF000000 | ((int) (0xFF * pulse) << 16) | ((int) (0xC0 * pulse) << 8) | 0x30;
        scaled(g, font, Component.literal("Lensbridge is filming"), w / 2, cy - 46, 3.0f, amber);
        scaled(g, font, Component.literal("Please don't touch the game."), w / 2, cy - 8, 1.5f, 0xFFFFFFFF);
        scaled(g, font, Component.literal("It isn't frozen or broken: Lensbridge is taking pictures and gives it back when done."), w / 2, cy + 12, 1.0f, 0xFFD0D8E0);
        String what = task == null ? "capture" : task.replace('_', ' ');
        String progress = what + "  ·  " + seconds + " s" + (frames > 0 ? "  ·  " + frames + " frame" + (frames == 1 ? "" : "s") : "");
        scaled(g, font, Component.literal(progress), w / 2, cy + 30, 1.0f, 0xFF9AD0FF);
        scaled(g, font, Component.literal("Alt+Backspace stops it now"), w / 2, cy + 50, 1.0f, 0xFF808890);
    }

    private static void drawDone(Minecraft mc, GuiGraphics g) {
        int w = g.guiWidth();
        Component text = Component.literal("Lensbridge: done filming, you can play");
        int tw = mc.font.width(text);
        g.fill(w / 2 - tw / 2 - 8, 6, w / 2 + tw / 2 + 8, 22, 0xC0102010);
        g.drawCenteredString(mc.font, text, w / 2, 10, 0xFF80F080);
    }

    private static void scaled(GuiGraphics g, Font font, Component text, int cx, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        g.drawCenteredString(font, text, 0, 0, color);
        g.pose().popMatrix();
    }
}
