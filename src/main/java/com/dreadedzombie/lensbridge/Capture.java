package com.dreadedzombie.lensbridge;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import net.minecraft.client.Screenshot;

/**
 * Captures the game's own framebuffer (never the desktop) to PNG files, plus small inline previews.
 * All methods block and must be called OFF the client thread.
 */
public final class Capture {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private Capture() {
    }

    public static Path dir(String sub) {
        Path d = Game.mc().gameDirectory.toPath().resolve(Lensbridge.config().captureDir).resolve(sub);
        try {
            Files.createDirectories(d);
        } catch (IOException e) {
            throw new RuntimeException("Cannot create " + d, e);
        }
        return d;
    }

    public static String stamp() {
        return LocalDateTime.now().format(STAMP);
    }

    // ---------------------------------------------------------------- one capture at a time

    /**
     * Every capture sequence saves and restores the HUD setting and the director camera. Two at once (two thumbnail
     * batches, a thumbnail during a recording) restore each other's half-way state and mix frames between outputs, so
     * one lock is held around each sequence. Re-entrant: a sequence may call another (render -> grab).
     */
    private static final java.util.concurrent.locks.ReentrantLock LOCK = new java.util.concurrent.locks.ReentrantLock();
    private static final int LOCK_WAIT_SECONDS = 30;
    /**
     * What the caller asked for with {@code hide_player} (null: not said, use the config's default). Set by
     * BridgeServer.call for the duration of one tool call, on that call's thread; read when the capture lock is taken.
     */
    public static final ThreadLocal<Boolean> HIDE_PLAYER_REQUEST = new ThreadLocal<>();
    /** While a capture holds the lock: the player's own model (and hand) is left out of every frame. */
    private static volatile boolean hidePlayer;

    /** Set by the player's panic key: the running capture stops at its next frame grab. */
    private static volatile boolean abort;

    /** Take the capture lock (HTTP / worker threads only, never the client thread). Pair with {@link #unlock()}. */
    public static void lock() {
        try {
            if (!LOCK.tryLock(LOCK_WAIT_SECONDS, TimeUnit.SECONDS)) {
                // a clear error instead of hanging forever behind an hour-long recording
                throw new IllegalStateException("Another capture is running (a recording, a render or thumbnails) and didn't "
                        + "finish within " + LOCK_WAIT_SECONDS + " s. Wait for it, or stop it (Alt+R stops a recording; "
                        + "Alt+Backspace in game stops any capture), then try again.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for another capture to finish");
        }
        if (LOCK.getHoldCount() == 1) {
            abort = false;   // a new sequence: an earlier panic press doesn't apply to it
            Boolean asked = HIDE_PLAYER_REQUEST.get();
            hidePlayer = asked != null ? asked : Lensbridge.config().hidePlayerInCaptures;
        }
    }

    public static void unlock() {
        if (LOCK.isHeldByCurrentThread() && LOCK.getHoldCount() == 1) {
            hidePlayer = false;   // the sequence is over (finished, failed or stopped): the player shows again
        }
        LOCK.unlock();
    }

    /**
     * The local player is being kept out of the picture: their model with everything drawn on it (armour, held items,
     * cape, elytra, name tag, shoulder parrots) and its shadow, plus the first-person hand. Render thread.
     */
    public static boolean hidingPlayer() {
        return hidePlayer;
    }

    /** Release the hiding at once (panic key). Any thread. */
    public static void stopHidingPlayer() {
        hidePlayer = false;
    }

    /** A capture sequence (a recording, a render, screenshots, thumbnails) is running. Any thread. */
    public static boolean busy() {
        return LOCK.isLocked();
    }

    /** Panic key: make the capture that is running (if any) stop at its next frame. Any thread. */
    public static void abortRunning() {
        abort = true;
    }

    /** A file name from a tool argument: only [A-Za-z0-9_.-] and no leading dot, so "../" can't leave the captures folder. */
    public static String safeName(String name) {
        String s = name == null ? "" : name.replaceAll("[^A-Za-z0-9_.-]", "_").replaceAll("^\\.+", "");
        return s.isEmpty() ? "capture" : s;
    }

    private static volatile long lastGrab;

    /** After an idle spell the render pipeline may hand back a stale frame; warm it up first. */
    private static int warm(int settleFrames) {
        long now = System.currentTimeMillis();
        int s = now - lastGrab > 1500 ? Math.max(settleFrames, 12) : settleFrames;
        lastGrab = now;
        return s;
    }

    /** Grab the current frame to {@code file} (PNG). Waits {@code settleFrames} frames first. */
    public static Path grab(Path file, int settleFrames) {
        // same path as grabImage, so saved screenshots get its checks too (director frame drawn, terrain built)
        try (NativeImage img = grabImage(settleFrames)) {
            Files.createDirectories(file.getParent());
            img.writeToFile(file);
            return file;
        } catch (Exception e) {
            throw new RuntimeException("Screenshot failed: " + e.getMessage(), e);
        }
    }

    public static void checkCancelled() {
        if (abort && LOCK.isHeldByCurrentThread()) {
            throw new IllegalStateException("Capture stopped by the player (Alt+Backspace)");
        }
    }

    /** Grab the current frame as an image (caller must close it). Off-thread. */
    public static NativeImage grabImage(int settleFrames) {
        checkCancelled();
        boolean cold = System.currentTimeMillis() - lastGrab > 1500;   // first capture after a pause (warm() resets it)
        settleFrames = warm(settleFrames);
        // A capture meant to show the director camera must read a frame that was really drawn from it. Right after a
        // relaunch, a shader reload or with other mods hooking the frame, the last finished frame can still be the
        // player's own view (HUD and all), so wait until enough director frames have completed.
        boolean wantDirector = DirectorCamera.shown();
        long start = DirectorCamera.directorFrames;
        if (settleFrames > 0) {
            Game.waitFrames(settleFrames);
        }
        if (wantDirector && cold) {
            // first shot after a pause: give terrain that is still building (a teleport, a fresh camera spot) a moment.
            // Not for every capture: in some places (high in the sky) terrain never reports complete.
            Game.waitTerrain(2000);
        }
        if (wantDirector) {
            long need = start + Math.max(1, Math.min(2, settleFrames));
            int extra = 0;
            while (!(DirectorCamera.lastFrameDirector && DirectorCamera.directorFrames >= need) && extra < 240) {
                Game.waitFrames(1);
                extra++;
            }
            if (extra >= 240) {
                Lensbridge.LOGGER.warn("Capture: no frame was drawn from the director camera; the image may show the player's view");
            }
        }
        CompletableFuture<NativeImage> image = new CompletableFuture<>();
        // the clean copy when the "don't touch" card covers the window's picture (CaptureNotice)
        Game.run(() -> {
            RenderTarget target = CaptureNotice.captureTarget(Game.mc());
            Screenshot.takeScreenshot(target, image::complete);
            CaptureNotice.grabbed(Game.mc(), target);
        });
        NativeImage grabbed;
        try {
            grabbed = image.get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new RuntimeException("Frame grab failed: " + e.getMessage(), e);
        }
        CaptureNotice.shotImage(grabbed);   // the player sees each shot in a corner of the window
        return grabbed;
    }

    /** Start a streamed MP4 sized to the current window. */
    public static VideoStream stream(String name, int fps) {
        int[] size = Game.call(() -> new int[]{Game.mc().getMainRenderTarget().width, Game.mc().getMainRenderTarget().height});
        return new VideoStream(dir("videos").resolve(safeName(name) + ".mp4"), size[0], size[1], fps);
    }

    /** Pull {@code count} evenly spaced stills out of a finished video (for contact sheets). */
    public static List<Path> thumbnails(Path video, int totalFrames, int count) {
        Path dir = dir("frames").resolve(video.getFileName().toString().replace(".mp4", "") + "_thumbs");
        int step = Math.max(1, totalFrames / Math.max(1, count));
        List<String> cmd = List.of(Lensbridge.config().ffmpeg, "-y", "-loglevel", "error", "-i", video.toString(),
                "-vf", "select=not(mod(n\\," + step + ")),scale=640:-1", "-vsync", "vfr", "-frames:v", String.valueOf(count),
                dir.resolve("thumb_%02d.png").toString());
        try {
            Files.createDirectories(dir);
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            p.waitFor(2, TimeUnit.MINUTES);
            try (var files = Files.list(dir)) {
                return files.filter(f -> f.getFileName().toString().startsWith("thumb_")).sorted().toList();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        }
    }

    /** Grab with the HUD temporarily hidden (restores the previous setting). */
    public static Path grabClean(Path file, boolean hideHud, int settleFrames) {
        lock();
        Stealth.begin();
        try {
            return grabCleanInner(file, hideHud, settleFrames);
        } finally {
            Stealth.end();
            unlock();
        }
    }

    private static Path grabCleanInner(Path file, boolean hideHud, int settleFrames) {
        boolean before = Game.call(() -> Game.mc().options.hideGui);
        if (hideHud != before) {
            Game.run(() -> Game.mc().options.hideGui = hideHud);
        }
        try {
            return grab(file, Math.max(settleFrames, hideHud != before ? 2 : 0));
        } finally {
            if (hideHud != before) {
                Game.run(() -> Game.mc().options.hideGui = before);
            }
        }
    }

    /** Downscaled preview of a PNG for inline return (JPEG, base64). */
    public static String previewBase64(Path png, int maxEdge) {
        try {
            BufferedImage src = ImageIO.read(png.toFile());
            double k = Math.min(1.0D, (double) maxEdge / Math.max(src.getWidth(), src.getHeight()));
            int w = Math.max(1, (int) Math.round(src.getWidth() * k));
            int h = Math.max(1, (int) Math.round(src.getHeight() * k));
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(src, 0, 0, w, h, null);
            g.dispose();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(out, "jpg", bytes);
            return Base64.getEncoder().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            throw new RuntimeException("Could not read " + png, e);
        }
    }

    /** Contact sheet: up to {@code count} evenly spaced frames from a sequence, tiled into one preview. */
    public static Path contactSheet(List<Path> frames, int count, Path out) {
        try {
            List<BufferedImage> picks = new ArrayList<>();
            for (int i = 0; i < count && !frames.isEmpty(); i++) {
                int idx = (int) Math.round((double) i * (frames.size() - 1) / Math.max(1, count - 1));
                picks.add(ImageIO.read(frames.get(idx).toFile()));
            }
            int cols = (int) Math.ceil(Math.sqrt(picks.size()));
            int rows = (int) Math.ceil((double) picks.size() / cols);
            int tw = 480;
            int th = (int) Math.round(tw * (double) picks.get(0).getHeight() / picks.get(0).getWidth());
            BufferedImage sheet = new BufferedImage(cols * tw, rows * th, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = sheet.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            for (int i = 0; i < picks.size(); i++) {
                g.drawImage(picks.get(i), (i % cols) * tw, (i / cols) * th, tw, th, null);
            }
            g.dispose();
            ImageIO.write(sheet, "png", out.toFile());
            return out;
        } catch (IOException e) {
            throw new RuntimeException("Contact sheet failed", e);
        }
    }

    /**
     * A sheet of shots in a grid, each with a bar under it: the name in bold and a caption (its home, say) beside it.
     * For mod pages and listings. cols: shots per row.
     */
    public static Path labelledSheet(List<Path> shots, List<String> names, List<String> captions, int cols, Path out) {
        try {
            if (shots.isEmpty()) {
                throw new IllegalArgumentException("No shots for the sheet");
            }
            int c = Math.max(1, Math.min(cols, shots.size()));
            int rows = (int) Math.ceil((double) shots.size() / c);
            int tw = 640;
            BufferedImage first = ImageIO.read(shots.get(0).toFile());
            int th = (int) Math.round(tw * (double) first.getHeight() / first.getWidth());
            int bar = 64;
            int gap = 8;
            int w = c * tw + (c + 1) * gap;
            int h = rows * (th + bar) + (rows + 1) * gap;
            BufferedImage sheet = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = sheet.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new java.awt.Color(0x16, 0x18, 0x1d));
            g.fillRect(0, 0, w, h);
            java.awt.Font nameFont = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 26);
            java.awt.Font capFont = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 19);
            for (int i = 0; i < shots.size(); i++) {
                int x = gap + (i % c) * (tw + gap);
                int y = gap + (i / c) * (th + bar + gap);
                BufferedImage img = i == 0 ? first : ImageIO.read(shots.get(i).toFile());
                g.drawImage(img, x, y, tw, th, null);
                g.setColor(new java.awt.Color(0x24, 0x27, 0x2f));
                g.fillRect(x, y + th, tw, bar);
                String name = i < names.size() ? names.get(i) : "";
                String cap = i < captions.size() ? captions.get(i) : "";
                g.setColor(java.awt.Color.WHITE);
                g.setFont(nameFont);
                g.drawString(name, x + 16, y + th + 28);
                if (!cap.isBlank()) {
                    g.setColor(new java.awt.Color(0xb8, 0xbe, 0xca));
                    g.setFont(capFont);
                    g.drawString(cap, x + 16, y + th + 52);
                }
            }
            g.dispose();
            ImageIO.write(sheet, "png", out.toFile());
            return out;
        } catch (IOException e) {
            throw new RuntimeException("Labelled sheet failed", e);
        }
    }

    /** Parse an aspect ratio string such as "16:9", "1:1", "9:16", "21:9", "4:3", or "square". */
    public static double parseAspect(String aspect) {
        if (aspect == null || aspect.isBlank()) {
            throw new IllegalArgumentException("Aspect ratio cannot be blank");
        }
        String s = aspect.trim().toLowerCase(java.util.Locale.ROOT);
        s = switch (s) {
            case "square" -> "1:1";
            case "widescreen", "wide" -> "16:9";
            case "ultrawide", "cinema" -> "21:9";
            case "vertical", "portrait", "shorts", "reels" -> "9:16";
            case "classic" -> "4:3";
            default -> s;
        };
        String[] parts = s.split("[:/x]");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Aspect ratio must look like '16:9', '1:1', '9:16', '21:9' or '4:3' (got '" + aspect + "')");
        }
        try {
            double w = Double.parseDouble(parts[0].trim());
            double h = Double.parseDouble(parts[1].trim());
            if (!(w > 0 && h > 0)) {
                throw new IllegalArgumentException("Aspect ratio values must be positive: '" + aspect + "'");
            }
            return w / h;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid aspect ratio '" + aspect + "'");
        }
    }

    /** Centre-crop an image in memory to {@code targetRatio} (width / height). */
    public static BufferedImage cropImage(BufferedImage src, double targetRatio) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        double cur = (double) sw / sh;
        int cw;
        int ch;
        if (Math.abs(cur - targetRatio) < 0.002) {
            return src;
        } else if (cur > targetRatio) {
            ch = sh;
            cw = Math.max(1, (int) Math.round(sh * targetRatio));
        } else {
            cw = sw;
            ch = Math.max(1, (int) Math.round(sw / targetRatio));
        }
        if (cw > 2 && (cw & 1) == 1) {
            cw--;
        }
        if (ch > 2 && (ch & 1) == 1) {
            ch--;
        }
        int x = Math.max(0, (sw - cw) / 2);
        int y = Math.max(0, (sh - ch) / 2);
        BufferedImage out = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, cw, ch, x, y, x + cw, y + ch, null);
        g.dispose();
        return out;
    }

    /** Centre-crop a saved PNG in-place to the requested aspect ratio. Returns the new "WxH" size. */
    public static String cropAspect(Path png, String aspect) {
        double ratio = parseAspect(aspect);
        try {
            BufferedImage src = ImageIO.read(png.toFile());
            if (src == null) {
                throw new IOException("Unreadable image: " + png);
            }
            BufferedImage cropped = cropImage(src, ratio);
            if (cropped != src) {
                ImageIO.write(cropped, "png", png.toFile());
            }
            return cropped.getWidth() + "x" + cropped.getHeight();
        } catch (IOException e) {
            throw new RuntimeException("Aspect crop failed for " + png + ": " + e.getMessage(), e);
        }
    }

    /**
     * Studio comparison sheet: tiles 2-8 shots into a clean labelled comparison PNG with optional title header and
     * uniform aspect-ratio framing.
     */
    public static Path compareSheet(List<Path> shots, List<String> labels, List<String> captions, String title,
                                    int cols, int tileWidth, String aspect, Path out) {
        try {
            if (shots.isEmpty()) {
                throw new IllegalArgumentException("No shots for compare_sheet");
            }
            List<BufferedImage> imgs = new ArrayList<>(shots.size());
            for (Path p : shots) {
                BufferedImage img = ImageIO.read(p.toFile());
                if (img == null) {
                    throw new IllegalArgumentException("Could not read image: " + p);
                }
                imgs.add(img);
            }
            double ratio = (aspect != null && !aspect.isBlank())
                    ? parseAspect(aspect)
                    : (double) imgs.get(0).getWidth() / Math.max(1, imgs.get(0).getHeight());
            int c = Math.max(1, Math.min(cols, shots.size()));
            int rows = (int) Math.ceil((double) shots.size() / c);
            int tw = Math.max(320, Math.min(1920, tileWidth));
            int th = Math.max(160, (int) Math.round(tw / ratio));
            boolean hasTitle = title != null && !title.isBlank();
            boolean hasLabels = labels.stream().anyMatch(s -> s != null && !s.isBlank());
            boolean hasCaps = captions.stream().anyMatch(s -> s != null && !s.isBlank());
            int header = hasTitle ? 60 : 0;
            int bar = hasCaps ? 68 : (hasLabels ? 44 : 0);
            int gap = 14;
            int w = c * tw + (c + 1) * gap;
            int h = header + rows * (th + bar) + (rows + 1) * gap;
            BufferedImage sheet = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = sheet.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new java.awt.Color(0x13, 0x15, 0x1a));
            g.fillRect(0, 0, w, h);
            if (hasTitle) {
                g.setColor(new java.awt.Color(0x1b, 0x1f, 0x28));
                g.fillRect(0, 0, w, header);
                g.setColor(new java.awt.Color(0x2e, 0x35, 0x45));
                g.fillRect(0, header - 1, w, 1);
                g.setColor(java.awt.Color.WHITE);
                g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 25));
                g.drawString(fitText(g, title, w - gap * 2), gap, 39);
            }
            java.awt.Font labelFont = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 22);
            java.awt.Font capFont = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 17);
            for (int i = 0; i < imgs.size(); i++) {
                int x = gap + (i % c) * (tw + gap);
                int y = header + gap + (i / c) * (th + bar + gap);
                BufferedImage cropped = cropImage(imgs.get(i), ratio);
                g.drawImage(cropped, x, y, tw, th, null);
                if (bar > 0) {
                    g.setColor(new java.awt.Color(0x1f, 0x23, 0x2d));
                    g.fillRect(x, y + th, tw, bar);
                    String label = i < labels.size() && labels.get(i) != null ? labels.get(i) : "";
                    String cap = i < captions.size() && captions.get(i) != null ? captions.get(i) : "";
                    if (!label.isBlank()) {
                        g.setColor(java.awt.Color.WHITE);
                        g.setFont(labelFont);
                        g.drawString(fitText(g, label, tw - 28), x + 14, y + th + 28);
                    }
                    if (!cap.isBlank()) {
                        g.setColor(new java.awt.Color(0xa9, 0xb2, 0xc3));
                        g.setFont(capFont);
                        g.drawString(fitText(g, cap, tw - 28), x + 14, y + th + 53);
                    }
                }
                g.setColor(new java.awt.Color(0x2f, 0x36, 0x46));
                g.drawRect(x, y, tw - 1, th + bar - 1);
            }
            g.dispose();
            Files.createDirectories(out.getParent());
            ImageIO.write(sheet, "png", out.toFile());
            return out;
        } catch (IOException e) {
            throw new RuntimeException("Compare sheet failed: " + e.getMessage(), e);
        }
    }

    /** Render a transparent PNG lower-third caption pill for video overlays (works on any ffmpeg build). */
    public static Path renderCaptionOverlay(String text, int width, int height, Path out) {
        try {
            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int fontSize = Math.max(18, Math.min(40, height / 24));
            java.awt.Font font = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, fontSize);
            g.setFont(font);
            String fitted = fitText(g, text, (int) (width * 0.84));
            var fm = g.getFontMetrics();
            int padX = Math.max(18, fontSize);
            int padY = Math.max(10, fontSize / 2);
            int boxW = fm.stringWidth(fitted) + padX * 2;
            int boxH = fm.getHeight() + padY * 2;
            int bx = Math.max(24, width / 32);
            int by = height - boxH - Math.max(24, height / 22);
            g.setColor(new java.awt.Color(15, 18, 24, 195));
            g.fillRoundRect(bx, by, boxW, boxH, 14, 14);
            g.setColor(new java.awt.Color(255, 255, 255, 48));
            g.drawRoundRect(bx, by, boxW, boxH, 14, 14);
            g.setColor(java.awt.Color.WHITE);
            g.drawString(fitted, bx + padX, by + padY + fm.getAscent());
            g.dispose();
            Files.createDirectories(out.getParent());
            ImageIO.write(img, "png", out.toFile());
            return out;
        } catch (IOException e) {
            throw new RuntimeException("Caption overlay failed: " + e.getMessage(), e);
        }
    }

    private static String fitText(Graphics2D g, String text, int maxPx) {
        var fm = g.getFontMetrics();
        if (fm.stringWidth(text) <= maxPx) {
            return text;
        }
        String ell = "...";
        int limit = Math.max(0, maxPx - fm.stringWidth(ell));
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end)) > limit) {
            end--;
        }
        return text.substring(0, end) + ell;
    }

    /** Encode a numbered PNG sequence (frame_00000.png ...) with ffmpeg. Returns the output file. */
    public static Path encode(Path frameDir, int fps, Path out, boolean gif) {
        List<String> cmd = new ArrayList<>(List.of(Lensbridge.config().ffmpeg, "-y", "-loglevel", "error",
                "-framerate", String.valueOf(fps), "-i", frameDir.resolve("frame_%05d.png").toString()));
        if (gif) {
            cmd.addAll(List.of("-vf", "fps=" + Math.min(fps, 20) + ",scale=640:-1:flags=lanczos,split[a][b];[a]palettegen[p];[b][p]paletteuse"));
        } else {
            cmd.addAll(List.of("-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "16", "-preset", "slow",
                    "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2"));
        }
        cmd.add(out.toString());
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String log = new String(p.getInputStream().readAllBytes());
            if (!p.waitFor(10, TimeUnit.MINUTES) || p.exitValue() != 0) {
                throw new RuntimeException("ffmpeg failed: " + log);
            }
            return out;
        } catch (IOException e) {
            throw new RuntimeException("ffmpeg not found (set \"ffmpeg\" in config/lensbridge.json): " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while encoding", e);
        }
    }
}
