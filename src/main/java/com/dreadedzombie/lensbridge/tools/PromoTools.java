package com.dreadedzombie.lensbridge.tools;

import com.dreadedzombie.lensbridge.Capture;
import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.Lensbridge;
import com.dreadedzombie.lensbridge.mcp.BridgeServer;
import com.dreadedzombie.lensbridge.mcp.Tool;
import com.dreadedzombie.lensbridge.mcp.Tool.Result;
import com.dreadedzombie.lensbridge.mcp.Tool.Schema;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Promo studio workflow tools: labelled comparison sheets, multi-clip reel stitching with crossfades and captions,
 * and reusable JSON shot lists so an entire mod gallery can be shot or re-shot in one call.
 */
public final class PromoTools {
    private static final Pattern DURATION_RE = Pattern.compile("Duration:\\s*(\\d+):(\\d+):(\\d+(?:\\.\\d+)?)");
    private static final Pattern VIDEO_SIZE_RE = Pattern.compile("Video:.*?(\\d{2,5})x(\\d{2,5})");

    private PromoTools() {
    }

    public static void registerAll(BridgeServer s) {
        s.register(new Tool("compare_sheet", "Combine 2-12 captured screenshots into one labelled side-by-side or grid "
                + "comparison PNG (with optional title header and uniform aspect-ratio crop) in captures/promo/.",
                new Schema().req("shots", "array", "List of {path, label?, caption?} objects (or plain path strings). "
                                + "Paths may be full capture paths or relative to the captures folder.")
                        .prop("title", "string", "Optional header title bar across the top of the sheet")
                        .prop("columns", "integer", "Panels per row (default: count up to 3, 2 for 4, 3 for 5-6, else 4)")
                        .prop("aspect", "string", "Optional uniform aspect crop for every panel, e.g. '16:9', '1:1', '4:3'")
                        .prop("tile_width", "integer", "Width of each panel in pixels (default 800, 320-1920)")
                        .prop("name", "string", "Output name without .png (default compare_<timestamp>)")
                        .prop("preview_size", "integer", "Longest edge of the returned preview (default from config)")
                        .build(),
                a -> {
                    JsonArray raw = a.arr("shots");
                    if (raw.size() < 2 || raw.size() > 12) {
                        throw new IllegalArgumentException("compare_sheet needs between 2 and 12 shots (got " + raw.size() + ")");
                    }
                    List<Path> paths = new ArrayList<>();
                    List<String> labels = new ArrayList<>();
                    List<String> captions = new ArrayList<>();
                    for (JsonElement el : raw) {
                        if (el.isJsonPrimitive()) {
                            Path p = resolveCaptureFile(el.getAsString());
                            paths.add(p);
                            labels.add(stripExt(p.getFileName().toString()));
                            captions.add("");
                        } else {
                            JsonObject o = el.getAsJsonObject();
                            if (!o.has("path")) {
                                throw new IllegalArgumentException("Each shot needs a 'path'");
                            }
                            Path p = resolveCaptureFile(o.get("path").getAsString());
                            paths.add(p);
                            labels.add(o.has("label") ? o.get("label").getAsString() : stripExt(p.getFileName().toString()));
                            captions.add(o.has("caption") ? o.get("caption").getAsString() : "");
                        }
                    }
                    int defCols = paths.size() <= 3 ? paths.size() : (paths.size() == 4 ? 2 : (paths.size() <= 6 ? 3 : 4));
                    int cols = Math.max(1, a.i("columns", defCols));
                    int tileWidth = a.i("tile_width", 800);
                    String name = Capture.safeName(a.str("name", "compare_" + Capture.stamp()));
                    Path out = Capture.dir("promo").resolve(name + ".png");
                    Capture.compareSheet(paths, labels, captions, a.str("title", ""), cols, tileWidth, a.str("aspect", ""), out);
                    int preview = a.i("preview_size", Lensbridge.config().previewMaxEdge);
                    return Result.text("Saved comparison sheet (" + paths.size() + " panels) -> " + out).addImage(out, preview);
                }));

        s.register(new Tool("reel_stitch", "Stitch 1 or more MP4 clips into a single promo reel (MP4) using ffmpeg, with "
                + "optional crossfades, per-clip lower-third captions, trims, and optional size-targeted GIF export.",
                new Schema().req("clips", "array", "List of {path, caption?, trim_start?, duration?} objects (or plain path strings)")
                        .prop("fade_seconds", "number", "Crossfade duration between clips in seconds (default 0.35; 0 = hard cuts)")
                        .prop("fps", "integer", "Output fps (default 30, 10-60)")
                        .prop("width", "integer", "Output width (default: match first clip, else 1280)")
                        .prop("height", "integer", "Output height (default: match first clip, else 720)")
                        .prop("name", "string", "Output name without .mp4 (default reel_<timestamp>)")
                        .prop("gif", "boolean", "Also export an optimized palette GIF (default false)")
                        .prop("gif_width", "integer", "GIF width in pixels (default 640)")
                        .prop("max_mb", "number", "When gif=true, shrink scale/fps if needed to keep GIF under this size in MB")
                        .build(),
                PromoTools::runReelStitch));

        s.register(new Tool("shotlist_run", "Run a reusable JSON shot list to shoot (or re-shoot) an entire promo gallery "
                + "in one call. Steps can reference earlier outputs with '@<step_id>' in compare/reel steps.",
                new Schema().prop("file", "string", "Path to a .lensbridge-shots.json file (relative to captures/ or game dir)")
                        .prop("steps", "array", "Inline list of step objects: [{id?, action|tool, ...}]. "
                                + "Actions: scene, camera, tripod, screenshot, orbit, path, program, record, "
                                + "stage_build, stage_shoot, stage_clear, compare, reel, wait, command, restore, exit_camera.")
                        .prop("save_as", "string", "Optional name to save inline steps to captures/shotlists/<name>.lensbridge-shots.json")
                        .prop("only", "array", "Optional list of step ids to run (skips other steps)")
                        .prop("prefix", "string", "Optional filename prefix prepended to step output names")
                        .prop("stop_on_error", "boolean", "Stop immediately if a step fails (default true)")
                        .prop("restore_at_end", "boolean", "Call exit_camera + restore after the shot list finishes (default false)")
                        .build(),
                PromoTools::runShotlist));
    }

    // ------------------------------------------------------------------ reel_stitch

    private record ClipSpec(Path path, String caption, double trimStart, double duration, double probedDur, int w, int h) {
    }

    private static Result runReelStitch(Tool.Args a) {
        JsonArray raw = a.arr("clips");
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("reel_stitch needs at least 1 clip");
        }
        List<ClipSpec> clips = new ArrayList<>();
        for (JsonElement el : raw) {
            Path p;
            String caption = "";
            double trimStart = 0;
            double reqDur = -1;
            if (el.isJsonPrimitive()) {
                p = resolveCaptureFile(el.getAsString());
            } else {
                JsonObject o = el.getAsJsonObject();
                if (!o.has("path")) {
                    throw new IllegalArgumentException("Each clip needs a 'path'");
                }
                p = resolveCaptureFile(o.get("path").getAsString());
                caption = o.has("caption") ? o.get("caption").getAsString() : "";
                trimStart = o.has("trim_start") ? Math.max(0, o.get("trim_start").getAsDouble()) : 0;
                reqDur = o.has("duration") ? o.get("duration").getAsDouble() : -1;
            }
            double[] meta = probeVideo(p);
            double avail = Math.max(0.1, meta[0] - trimStart);
            double dur = reqDur > 0 ? Math.min(avail, reqDur) : avail;
            clips.add(new ClipSpec(p, caption, trimStart, dur, meta[0], (int) meta[1], (int) meta[2]));
        }
        int fps = Math.max(10, Math.min(60, a.i("fps", 30)));
        int defW = clips.get(0).w() > 0 ? clips.get(0).w() : 1280;
        int defH = clips.get(0).h() > 0 ? clips.get(0).h() : 720;
        int width = even(Math.max(160, a.i("width", defW)));
        int height = even(Math.max(90, a.i("height", defH)));
        double fade = Math.max(0, a.num("fade_seconds", 0.35));
        String name = Capture.safeName(a.str("name", "reel_" + Capture.stamp()));
        Path outMp4 = Capture.dir("videos").resolve(name + ".mp4");
        List<Path> tempOverlays = new ArrayList<>();
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add(Lensbridge.config().ffmpeg);
            cmd.addAll(List.of("-y", "-loglevel", "error"));
            // video inputs 0..N-1
            for (ClipSpec c : clips) {
                if (c.trimStart() > 0.001) {
                    cmd.addAll(List.of("-ss", String.format(Locale.ROOT, "%.3f", c.trimStart())));
                }
                cmd.addAll(List.of("-t", String.format(Locale.ROOT, "%.3f", c.duration()), "-i", c.path().toString()));
            }
            // optional overlay PNG inputs N..
            int[] overlayIdx = new int[clips.size()];
            int nextInput = clips.size();
            Path tmpDir = Capture.dir("frames").resolve("_reel_tmp");
            for (int i = 0; i < clips.size(); i++) {
                if (!clips.get(i).caption().isBlank()) {
                    Path ov = tmpDir.resolve(name + "_cap_" + i + ".png");
                    Capture.renderCaptionOverlay(clips.get(i).caption(), width, height, ov);
                    tempOverlays.add(ov);
                    cmd.addAll(List.of("-loop", "1", "-t", String.format(Locale.ROOT, "%.3f", clips.get(i).duration()),
                            "-i", ov.toString()));
                    overlayIdx[i] = nextInput++;
                } else {
                    overlayIdx[i] = -1;
                }
            }
            StringBuilder fc = new StringBuilder();
            for (int i = 0; i < clips.size(); i++) {
                fc.append(String.format(Locale.ROOT,
                        "[%d:v]scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2:color=black,"
                                + "fps=%d,format=yuv420p,setsar=1,settb=AVTB,setpts=PTS-STARTPTS[v%d];",
                        i, width, height, width, height, fps, i));
                if (overlayIdx[i] >= 0) {
                    fc.append(String.format(Locale.ROOT,
                            "[v%d][%d:v]overlay=0:0:shortest=1,format=yuv420p,settb=AVTB[c%d];",
                            i, overlayIdx[i], i));
                } else {
                    fc.append(String.format(Locale.ROOT, "[v%d]copy[c%d];", i, i));
                }
            }
            String finalLabel;
            double totalSeconds;
            if (clips.size() == 1) {
                finalLabel = "c0";
                totalSeconds = clips.get(0).duration();
            } else if (fade <= 0.001) {
                for (int i = 0; i < clips.size(); i++) {
                    fc.append("[c").append(i).append(']');
                }
                fc.append("concat=n=").append(clips.size()).append(":v=1:a=0[outv]");
                finalLabel = "outv";
                totalSeconds = clips.stream().mapToDouble(ClipSpec::duration).sum();
            } else {
                String cur = "c0";
                double acc = clips.get(0).duration();
                for (int i = 1; i < clips.size(); i++) {
                    double dPrev = clips.get(i - 1).duration();
                    double dNext = clips.get(i).duration();
                    double f = Math.min(fade, Math.min(dPrev * 0.4, dNext * 0.4));
                    double offset = Math.max(0.05, acc - f);
                    String nextLabel = (i == clips.size() - 1) ? "outv" : ("x" + i);
                    fc.append(String.format(Locale.ROOT,
                            "[%s][c%d]xfade=transition=fade:duration=%.3f:offset=%.3f[%s];",
                            cur, i, f, offset, nextLabel));
                    cur = nextLabel;
                    acc = offset + dNext;
                }
                finalLabel = cur;
                totalSeconds = acc;
            }
            String filter = fc.toString();
            if (filter.endsWith(";")) {
                filter = filter.substring(0, filter.length() - 1);
            }
            cmd.addAll(List.of("-filter_complex", filter, "-map", "[" + finalLabel + "]",
                    "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "17", "-preset", "fast",
                    "-movflags", "+faststart", outMp4.toString()));
            runFfmpeg(cmd, "reel_stitch");

            int totalFrames = Math.max(1, (int) Math.round(totalSeconds * fps));
            StringBuilder msg = new StringBuilder(String.format(Locale.ROOT,
                    "Stitched %d clip(s) -> %s (%.1fs, %dx%d @ %d fps",
                    clips.size(), outMp4, totalSeconds, width, height, fps));
            if (clips.size() > 1) {
                msg.append(fade > 0.001 ? String.format(Locale.ROOT, ", %.2fs crossfades)", fade) : ", hard cuts)");
            } else {
                msg.append(')');
            }
            if (a.bool("gif", false)) {
                Path gifOut = Capture.dir("videos").resolve(name + ".gif");
                int gifW = Math.max(240, a.i("gif_width", 640));
                double maxMb = a.num("max_mb", 0);
                double gifMb = makeGif(outMp4, gifOut, Math.min(fps, 20), gifW, maxMb);
                msg.append(String.format(Locale.ROOT, " + GIF %s (%.2f MB)", gifOut, gifMb));
            }
            // publish event for Agentlink subscribers
            JsonObject ev = new JsonObject();
            ev.addProperty("file", outMp4.toString());
            ev.addProperty("name", outMp4.getFileName().toString());
            ev.addProperty("frames", totalFrames);
            ev.addProperty("fps", fps);
            ev.addProperty("seconds", Math.round(totalSeconds * 100.0) / 100.0);
            ev.addProperty("width", width);
            ev.addProperty("height", height);
            com.dreadedzombie.lensbridge.mcp.AgentlinkSupport.publish("lensbridge.video_saved", ev);

            List<Path> thumbs = Capture.thumbnails(outMp4, totalFrames, Math.min(9, Math.max(4, clips.size() * 2)));
            Result res = Result.text(msg.toString());
            if (!thumbs.isEmpty()) {
                Path sheet = Capture.contactSheet(thumbs, thumbs.size(), Capture.dir("frames").resolve(name + "_sheet.png"));
                res.addImage(sheet, Lensbridge.config().previewMaxEdge);
            }
            return res;
        } finally {
            for (Path ov : tempOverlays) {
                try {
                    Files.deleteIfExists(ov);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static double makeGif(Path mp4, Path gifOut, int startFps, int startWidth, double maxMb) {
        int fps = Math.max(6, startFps);
        int w = even(Math.max(240, startWidth));
        for (int attempt = 0; attempt < 5; attempt++) {
            String vf = "fps=" + fps + ",scale=" + w + ":-1:flags=lanczos,split[a][b];[a]palettegen=stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=3";
            runFfmpeg(List.of(Lensbridge.config().ffmpeg, "-y", "-loglevel", "error", "-i", mp4.toString(),
                    "-vf", vf, gifOut.toString()), "reel_stitch GIF");
            try {
                double mb = Files.size(gifOut) / (1024.0 * 1024.0);
                if (maxMb <= 0 || mb <= maxMb || attempt == 4) {
                    return mb;
                }
                double shrink = Math.max(0.65, Math.min(0.85, Math.sqrt(maxMb / mb)));
                w = even(Math.max(240, (int) Math.round(w * shrink)));
                if (attempt >= 1 && fps > 10) {
                    fps = Math.max(10, fps - 3);
                }
            } catch (IOException e) {
                throw new RuntimeException("Could not read GIF size: " + gifOut, e);
            }
        }
        return 0;
    }

    /** Probe duration (seconds), width, height via ffmpeg -i stderr (works without ffprobe). */
    private static double[] probeVideo(Path mp4) {
        try {
            Process p = new ProcessBuilder(Lensbridge.config().ffmpeg, "-i", mp4.toString())
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            p.waitFor(30, TimeUnit.SECONDS);
            double dur = 0;
            Matcher dm = DURATION_RE.matcher(out);
            if (dm.find()) {
                dur = Integer.parseInt(dm.group(1)) * 3600.0 + Integer.parseInt(dm.group(2)) * 60.0
                        + Double.parseDouble(dm.group(3));
            }
            int w = 0;
            int h = 0;
            Matcher sm = VIDEO_SIZE_RE.matcher(out);
            if (sm.find()) {
                w = Integer.parseInt(sm.group(1));
                h = Integer.parseInt(sm.group(2));
            }
            if (dur <= 0) {
                throw new IllegalArgumentException("Could not determine video duration for " + mp4);
            }
            return new double[] {dur, w, h};
        } catch (IOException e) {
            throw new RuntimeException("ffmpeg not found (set \"ffmpeg\" in config/lensbridge.json): " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while probing " + mp4);
        }
    }

    private static void runFfmpeg(List<String> cmd, String label) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String log = new String(p.getInputStream().readAllBytes());
            if (!p.waitFor(10, TimeUnit.MINUTES) || p.exitValue() != 0) {
                throw new RuntimeException(label + " ffmpeg failed: " + log);
            }
        } catch (IOException e) {
            throw new RuntimeException("ffmpeg not found (set \"ffmpeg\" in config/lensbridge.json): " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted during " + label);
        }
    }

    // ------------------------------------------------------------------ shotlist_run

    private static Result runShotlist(Tool.Args a) {
        JsonArray steps;
        String sourceDesc;
        if (a.has("file")) {
            Path file = resolveShotlistFile(a.str("file"));
            try {
                JsonElement root = JsonParser.parseString(Files.readString(file));
                if (root.isJsonArray()) {
                    steps = root.getAsJsonArray();
                } else if (root.isJsonObject() && root.getAsJsonObject().has("steps")) {
                    steps = root.getAsJsonObject().getAsJsonArray("steps");
                } else {
                    throw new IllegalArgumentException("Shot list file must be a JSON array or an object with a 'steps' array");
                }
                sourceDesc = file.toString();
            } catch (IOException e) {
                throw new RuntimeException("Could not read shot list " + file + ": " + e.getMessage(), e);
            }
        } else if (a.has("steps")) {
            steps = a.arr("steps");
            sourceDesc = "inline (" + steps.size() + " steps)";
            if (a.has("save_as")) {
                String saveName = Capture.safeName(a.str("save_as"));
                if (!saveName.endsWith(".lensbridge-shots.json")) {
                    saveName = saveName + ".lensbridge-shots.json";
                }
                Path out = Capture.dir("shotlists").resolve(saveName);
                JsonObject doc = new JsonObject();
                doc.add("steps", steps);
                try {
                    Files.writeString(out, new GsonBuilder().setPrettyPrinting().create().toJson(doc));
                    sourceDesc = out.toString();
                } catch (IOException e) {
                    throw new RuntimeException("Could not save shot list to " + out, e);
                }
            }
        } else {
            throw new IllegalArgumentException("shotlist_run requires either 'file' or 'steps'");
        }

        Set<String> only = new LinkedHashSet<>();
        if (a.has("only")) {
            a.arr("only").forEach(e -> only.add(e.getAsString()));
        }
        String prefix = a.str("prefix", "");
        boolean stopOnError = a.bool("stop_on_error", true);
        boolean restoreAtEnd = a.bool("restore_at_end", false);
        Boolean outerHidePlayer = Capture.HIDE_PLAYER_REQUEST.get();

        BridgeServer srv = Lensbridge.server();
        Map<String, String> outputs = new LinkedHashMap<>();
        StringBuilder report = new StringBuilder("Shot list: " + sourceDesc + "\n");
        Path lastPng = null;
        int ran = 0;
        int failed = 0;

        try {
            for (int idx = 0; idx < steps.size(); idx++) {
                JsonObject step = steps.get(idx).getAsJsonObject();
                String stepId = step.has("id") ? step.get("id").getAsString()
                        : (step.has("name") && !step.has("action") ? step.get("name").getAsString() : "step_" + (idx + 1));
                if (!only.isEmpty() && !only.contains(stepId)) {
                    continue;
                }
                String toolName = resolveStepTool(step);
                if ("shotlist_run".equals(toolName)) {
                    throw new IllegalArgumentException("Step '" + stepId + "': nested shotlist_run is not allowed");
                }
                Tool tool = srv.tools().get(toolName);
                if (tool == null) {
                    throw new IllegalArgumentException("Step '" + stepId + "': unknown tool/action '" + toolName + "'");
                }
                JsonObject stepArgs = buildStepArgs(step, toolName, outputs, prefix, outerHidePlayer);
                Result res = BridgeServer.call(tool, stepArgs);
                JsonObject raw = res.toJson();
                boolean err = raw.has("isError") && raw.get("isError").getAsBoolean();
                String text = extractText(raw);
                ran++;
                if (err) {
                    failed++;
                    report.append(String.format(Locale.ROOT, "  [ERR] %s (%s): %s%n", stepId, toolName, text));
                    if (stopOnError) {
                        break;
                    }
                } else {
                    String captured = extractSavedPath(text);
                    if (captured != null) {
                        outputs.put(stepId, captured);
                        if (captured.endsWith(".png")) {
                            Path candidate = Path.of(captured);
                            if (Files.isRegularFile(candidate)) {
                                lastPng = candidate;
                            }
                        }
                    }
                    String firstLine = text.contains("\n") ? text.substring(0, text.indexOf('\n')) : text;
                    report.append(String.format(Locale.ROOT, "  [OK]  %s (%s): %s%n", stepId, toolName, firstLine));
                }
            }
        } finally {
            if (restoreAtEnd) {
                Tool exit = srv.tools().get("exit_camera");
                Tool restore = srv.tools().get("restore");
                if (exit != null) {
                    BridgeServer.call(exit, new JsonObject());
                }
                if (restore != null) {
                    BridgeServer.call(restore, new JsonObject());
                }
            }
        }
        report.append(String.format(Locale.ROOT, "Finished: %d run, %d failed, %d saved outputs.", ran, failed, outputs.size()));
        Result out = failed > 0 ? Result.error(report.toString()) : Result.text(report.toString());
        if (lastPng != null) {
            out.addImage(lastPng, Lensbridge.config().previewMaxEdge);
        }
        return out;
    }

    private static String resolveStepTool(JsonObject step) {
        if (step.has("tool")) {
            return step.get("tool").getAsString();
        }
        String action = step.has("action") ? step.get("action").getAsString().toLowerCase(Locale.ROOT) : "";
        return switch (action) {
            case "camera" -> step.has("tx") || (step.has("args") && step.getAsJsonObject("args").has("tx"))
                    ? "camera_look_at" : "camera_set";
            case "tripod" -> "tripod_view";
            case "orbit" -> "capture_orbit";
            case "path" -> "capture_path";
            case "program" -> "capture_program";
            case "compare" -> "compare_sheet";
            case "reel" -> "reel_stitch";
            case "scene", "screenshot", "record", "stage_build", "stage_shoot", "stage_clear",
                    "wait", "command", "restore", "exit_camera", "window_size", "hud" -> action;
            default -> throw new IllegalArgumentException("Step needs 'action' or 'tool' (got '" + action + "')");
        };
    }

    private static JsonObject buildStepArgs(JsonObject step, String toolName, Map<String, String> outputs,
                                            String prefix, Boolean outerHidePlayer) {
        JsonObject src = step.has("args") && step.get("args").isJsonObject()
                ? step.getAsJsonObject("args").deepCopy()
                : copyWithoutMeta(step);
        JsonObject resolved = substituteRefs(src, outputs).getAsJsonObject();
        if (!prefix.isBlank() && resolved.has("name") && resolved.get("name").isJsonPrimitive()
                && isNamedOutputTool(toolName)) {
            String cur = resolved.get("name").getAsString();
            if (!cur.startsWith(prefix)) {
                resolved.addProperty("name", prefix + cur);
            }
        }
        if (outerHidePlayer != null && !resolved.has("hide_player")) {
            resolved.addProperty("hide_player", outerHidePlayer);
        }
        return resolved;
    }

    private static boolean isNamedOutputTool(String toolName) {
        return switch (toolName) {
            case "screenshot", "capture_orbit", "capture_path", "capture_program", "record",
                    "compare_sheet", "reel_stitch" -> true;
            default -> false;
        };
    }

    private static JsonObject copyWithoutMeta(JsonObject step) {
        JsonObject o = new JsonObject();
        for (var e : step.entrySet()) {
            String k = e.getKey();
            if (k.equals("id") || k.equals("action") || k.equals("tool") || k.equals("args")) {
                continue;
            }
            o.add(k, e.getValue().deepCopy());
        }
        return o;
    }

    private static JsonElement substituteRefs(JsonElement el, Map<String, String> outputs) {
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            String s = el.getAsString();
            if (s.startsWith("@")) {
                String key = s.substring(1);
                if (!outputs.containsKey(key)) {
                    throw new IllegalArgumentException("Unknown shot reference '" + s + "' (no earlier step '" + key + "' produced a file)");
                }
                return new com.google.gson.JsonPrimitive(outputs.get(key));
            }
            return el;
        }
        if (el.isJsonArray()) {
            JsonArray arr = new JsonArray();
            for (JsonElement item : el.getAsJsonArray()) {
                arr.add(substituteRefs(item, outputs));
            }
            return arr;
        }
        if (el.isJsonObject()) {
            JsonObject out = new JsonObject();
            for (var e : el.getAsJsonObject().entrySet()) {
                out.add(e.getKey(), substituteRefs(e.getValue(), outputs));
            }
            return out;
        }
        return el;
    }

    private static String extractText(JsonObject raw) {
        StringBuilder sb = new StringBuilder();
        if (raw.has("content") && raw.get("content").isJsonArray()) {
            for (JsonElement el : raw.getAsJsonArray("content")) {
                if (el.isJsonObject() && "text".equals(el.getAsJsonObject().get("type").getAsString())) {
                    if (!sb.isEmpty()) {
                        sb.append('\n');
                    }
                    sb.append(el.getAsJsonObject().get("text").getAsString());
                }
            }
        }
        return sb.toString();
    }

    private static String extractSavedPath(String text) {
        String rawRoot = Capture.dir("").toString();
        String normRoot = Capture.dir("").toAbsolutePath().normalize().toString();
        String match = text.contains(normRoot) ? normRoot : (text.contains(rawRoot) ? rawRoot : null);
        if (match == null) {
            return null;
        }
        int idx = text.indexOf(match);
        int end = idx + match.length();
        while (end < text.length()) {
            char ch = text.charAt(end);
            if (Character.isWhitespace(ch) || ch == ')' || ch == ',' || ch == '"' || ch == '\'') {
                break;
            }
            end++;
        }
        return Path.of(text.substring(idx, end)).toAbsolutePath().normalize().toString();
    }

    // ------------------------------------------------------------------ path helpers

    private static Path resolveCaptureFile(String raw) {
        Path root = Capture.dir("").toAbsolutePath().normalize();
        Path p = Path.of(raw);
        Path target = (p.isAbsolute() ? p : root.resolve(p)).toAbsolutePath().normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Path must stay inside the Lensbridge captures folder (" + root + "): " + raw);
        }
        if (!Files.isRegularFile(target)) {
            throw new IllegalArgumentException("Capture file not found: " + target);
        }
        return target;
    }

    private static Path resolveShotlistFile(String raw) {
        Path captures = Capture.dir("").toAbsolutePath().normalize();
        Path gameDir = Game.mc().gameDirectory.toPath().toAbsolutePath().normalize();
        Path p = Path.of(raw);
        Path target;
        if (p.isAbsolute()) {
            target = p.normalize();
        } else {
            Path inShotlists = captures.resolve("shotlists").resolve(p).normalize();
            Path inCaptures = captures.resolve(p).normalize();
            Path inGame = gameDir.resolve(p).normalize();
            target = Files.isRegularFile(inShotlists) ? inShotlists
                    : (Files.isRegularFile(inCaptures) ? inCaptures : inGame);
        }
        if (!target.startsWith(captures) && !target.startsWith(gameDir)) {
            throw new IllegalArgumentException("Shot list path must stay inside the game or captures folder: " + raw);
        }
        if (!Files.isRegularFile(target)) {
            throw new IllegalArgumentException("Shot list file not found: " + target);
        }
        return target;
    }

    private static String stripExt(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static int even(int v) {
        return (v & 1) == 1 ? v - 1 : v;
    }
}
